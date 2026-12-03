#!/usr/bin/env python3
"""
Offline evaluation of the handwriting models (single model vs. voting) on YOUR labelled samples.

Samples: a folder of PNG images, one handwriting sample each, named  <expected char>_<anything>.png
  e.g.  あ_pedro_finger_01.png   ア_stylus_03.png      (dark ink on light background, any size)
To test false acceptance, add wrong-on-purpose samples with --impostor: each image is also graded against
a different, random kana (should be rejected).

Usage:
  pip install onnxruntime numpy pillow
  python3 tools/evaluate_models.py --manifest app/src/main/assets/models/ensemble.json \
      --assets app/src/main/assets --samples my_samples/ [--impostor]

It reports, for each model alone and for the voting result: accuracy (correct samples accepted),
false rejections (correct but not accepted), false acceptances (wrong accepted), and latency.
It mirrors the app's rules (same preprocessing and the same thresholds from ensemble.json).
"""
import argparse, glob, json, os, random, time
import numpy as np
from PIL import Image
import onnxruntime as ort

EQ = {"へ":"ヘ","ヘ":"へ","り":"リ","リ":"り","ロ":"口","エ":"工","ニ":"二","カ":"力","タ":"夕","ハ":"八","ミ":"三","え":"之","ト":"卜"}

def load_labels(path, fmt):
    t = open(path, encoding="utf-8").read()
    if fmt == "lines": return [l.strip() for l in t.splitlines() if l.strip()]
    d = json.loads(t)
    if fmt == "list": return d
    out = [""] * len(d)
    for i, o in enumerate(d): out[o.get("index", i)] = o["char"]
    return out

def to_mask(path):
    g = np.asarray(Image.open(path).convert("L"), dtype=np.float32)
    ink = g < (g.max() + g.min()) / 2 if g.mean() > (g.max() + g.min()) / 2 else g > (g.max() + g.min()) / 2
    ys, xs = np.nonzero(ink)
    return ink[ys.min():ys.max()+1, xs.min():xs.max()+1] if len(ys) else None

def prep(mask, size, pad, mode, mean, std):
    h, w = mask.shape; side = int(max(h, w) * pad) + 2
    cv = np.zeros((side, side), bool); oy, ox = (side-h)//2, (side-w)//2; cv[oy:oy+h, ox:ox+w] = mask
    im = Image.fromarray((~cv * 255).astype(np.uint8)).resize((size, size), Image.BILINEAR)
    a = np.asarray(im, dtype=np.float32)
    a = {"RAW_255": a, "UNIT": a/255, "UNIT_INVERTED": 1 - a/255}[mode]
    return ((a - mean) / std)[None, None].astype(np.float32)

def softmax(z):
    z = z - z.max(); e = np.exp(z); return e / e.sum()

def multi_flag(m):
    h, w = m.shape
    if w / h > 2.3: return True
    for occ in (m.any(0), m.any(1)):
        n = len(occ); i = 0
        while i < n:
            if not occ[i]:
                j = i
                while j < n and not occ[j]: j += 1
                if i > 0 and j < n and (j-i)/n >= 0.08 and min(i/n, (n-j)/n) >= 0.25: return True
                i = j
            else: i += 1
    return False

def forms_of(exp, extra):
    f = {exp}
    if exp in EQ: f.add(EQ[exp])
    f.update(extra.get(exp, []))
    return f

def decide(p, exp, labels, idx, mask, th, extra={}):
    kana = [i for i, c in enumerate(labels) if c and 0x3040 <= ord(c[0]) <= 0x30FF]
    top = max(kana, key=lambda i: p[i]); tc, tp = labels[top], p[top]
    fs = forms_of(exp, extra)
    pe = sum(p[idx[x]] for x in fs if x in idx)
    top_ok = tc in fs
    multi = multi_flag(mask); need = th["multiAcceptP"] if multi else th["acceptP"]
    if top_ok and pe >= need: return "ACCEPT", tc
    if multi: return "RETRY", tc
    if top_ok or pe >= th["nearMissP"] or tp < th["unreadableP"]: return "RETRY", tc
    return "WRONG", tc

def vote(ops, total):
    need = total if total <= 2 else total // 2 + 1
    acc = [o for o in ops if o[0] == "ACCEPT"]; wr = [o for o in ops if o[0] == "WRONG"]
    avg = np.mean([o[2] for o in ops])
    if len(acc) >= need and avg >= 0.5: return "ACCEPT"
    for ch in {o[1] for o in wr}:
        if sum(1 for o in wr if o[1] == ch) >= need: return "WRONG"
    return "RETRY"

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", required=True); ap.add_argument("--assets", required=True)
    ap.add_argument("--samples", required=True); ap.add_argument("--impostor", action="store_true")
    a = ap.parse_args()
    specs = [m for m in json.load(open(a.manifest))["models"] if m.get("enabled", True)]
    models = []
    for m in specs:
        try:
            sess = ort.InferenceSession(os.path.join(a.assets, m["model"]), providers=["CPUExecutionProvider"])
            labels = load_labels(os.path.join(a.assets, m["labels"]), m.get("labelsFormat", "lt8"))
            models.append((m, sess, labels, {c: i for i, c in enumerate(labels)}))
        except Exception as e:
            print("skipping", m["id"], "->", e)
    files = sorted(glob.glob(os.path.join(a.samples, "*.png")))
    kana = sorted({os.path.basename(f).split("_")[0] for f in files})
    stats = {k: dict(n=0, ok=0, rej=0, fa=0, fa_n=0, t=0.0) for k in [m[0]["id"] for m in models] + ["VOTE"]}
    for f in files:
        exp = os.path.basename(f).split("_")[0]; mask = to_mask(f)
        if mask is None: continue
        cases = [(exp, True)] + ([(random.choice([k for k in kana if k != exp]), False)] if a.impostor and len(kana) > 1 else [])
        for asked, genuine in cases:
            ops = []
            for m, sess, labels, idx in models:
                if asked not in idx: continue
                t0 = time.time()
                x = prep(mask, m.get("inputSize", 128), m.get("padFactor", 1.25), m.get("inputMode", "RAW_255"), m.get("mean", 0), m.get("std", 1))
                out = sess.run(None, {sess.get_inputs()[0].name: x})[0][0].astype(np.float64)
                p = out if m.get("output") == "probs" else softmax(out)
                th = {k: m.get(k, d) for k, d in dict(acceptP=.5, multiAcceptP=.85, unreadableP=.3, nearMissP=.2).items()}
                extra = m.get("equivalents", {})
                v, tc = decide(p, asked, labels, idx, mask, th, extra)
                pe = sum(p[idx[x]] for x in forms_of(asked, extra) if x in idx)
                ops.append((v, tc, pe)); s = stats[m["id"]]; s["t"] += time.time() - t0
                s["n" if genuine else "fa_n"] += 1
                if genuine: s["ok" if v == "ACCEPT" else "rej"] += 1
                elif v == "ACCEPT": s["fa"] += 1
            if len(ops) > 1:
                v = vote(ops, len(ops)); s = stats["VOTE"]
                s["n" if genuine else "fa_n"] += 1
                if genuine: s["ok" if v == "ACCEPT" else "rej"] += 1
                elif v == "ACCEPT": s["fa"] += 1
    print(f"{'config':10} {'correct samples':>16} {'accepted':>9} {'false reject':>13} {'false accept':>13} {'ms/sample':>10}")
    for k, s in stats.items():
        if s["n"] == 0: continue
        fa = f"{s['fa']}/{s['fa_n']}" if s["fa_n"] else "n/a"
        print(f"{k:10} {s['n']:>16} {100*s['ok']/s['n']:>8.1f}% {100*s['rej']/s['n']:>12.1f}% {fa:>13} {1000*s['t']/s['n']:>10.1f}")

if __name__ == "__main__":
    main()
