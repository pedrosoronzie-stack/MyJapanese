# Multi-model handwriting voting

Models are listed in `app/src/main/assets/models/ensemble.json` (currently one: LT8, a ResNet trained on ETL data).

## Adding a model
1. Get a model that can be verified: ONNX, one grayscale input, class scores as output, plus its label list.
2. Copy the `.onnx` and labels file into `app/src/main/assets/models/`.
3. Add an entry to `ensemble.json` (id, model, labels, labelsFormat `lt8` | `list` | `lines`, inputSize,
   inputMode `RAW_255` | `UNIT` | `UNIT_INVERTED`, mean/std, output `logits` | `probs`, thresholds).
4. Run `python3 tools/evaluate_models.py ...` on real samples (see the script header) and compare the model alone
   against the vote BEFORE shipping. Tune that model's `acceptP`/`nearMissP` from the results.

## Rules
- 1 model: its verdict. 2 models: both must accept. 3+: strict majority (2 of 3) must accept AND the average
  probability on the expected character must be >= 0.5.
- "Wrong" needs a majority that agree on the same other character; otherwise the answer is "try again".
- Models run one after another; the rest are skipped once the outcome can't change.
- A model that is missing or fails to load is skipped (the app keeps working with the others).

## Caution
Models trained on the same data (e.g. ETL) tend to make the same mistakes, so their votes are not independent.
Prefer a model trained on different data, and check the vote actually beats the best single model on your samples.

## KanjiDNN v3 (gaiseras/kanjiDNN, Apache-2.0) - added but DISABLED
Files are bundled and listed in `ensemble.json` with `"enabled": false`. Set it to `true` to try 2-model voting
(both models must agree). Verified: input `image` [batch,1,64,64], output `logits` [batch,3181] (last class REJECT),
ink = 1.0 on 0.0 background, 10% margin. It has small-kana classes (ぇ, っ, ゃ ...) that look identical to the
normal kana once cropped, so those are listed as `equivalents`.
On simulated handwriting it was weaker than lt8 alone on kana, so two-model voting rejected more correct writing.
Re-check on real samples with `tools/evaluate_models.py` before enabling (it prints single-model vs vote results).
Removing `kanjidnn_v3.onnx` and its classes file saves about 12 MB in the APK.

## Current setup: cascade (strategy "cascade" in ensemble.json)
1. lt8 judges first. Clearly right -> pass. Clearly another character -> wrong. Scribble / several characters -> try again.
   None of these ever run KanjiDNN.
2. Only when lt8 is CONFUSED (close to the right character but not sure) does KanjiDNN v3 verify:
   it confirms -> pass; anything else -> try again (never a "wrong" from the verifier alone).
KanjiDNN loads lazily the first time it is needed. Set "strategy": "vote" to go back to majority voting.
Simulated results (correct writing accepted, lt8 alone -> cascade): thin strokes 90.2% -> 95.1%, IPA font 97.8% -> 98.9%,
bold font 96.7% -> 97.3%; wrong characters accepted 1 -> 0 of 184; scribbles accepted 0 of 160.
