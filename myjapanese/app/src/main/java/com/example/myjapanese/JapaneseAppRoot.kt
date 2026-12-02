package com.example.myjapanese

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myjapanese.Data.CharacterMasteryStore
import com.example.myjapanese.Data.LanguagePreferenceStore
import com.example.myjapanese.Data.QuizRecordStore
import com.example.myjapanese.Data.charactersFor
import com.example.myjapanese.Data.findConversationLesson
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.QuizMode
import com.example.myjapanese.Model.QuizRecord
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Screen.CharacterStudyScreen
import com.example.myjapanese.Screen.DrawPracticeScreen
import com.example.myjapanese.Screen.DrawQuizScreen
import com.example.myjapanese.Screen.TypeQuizScreen
import com.example.myjapanese.Screen.ConversationHubScreen
import com.example.myjapanese.Screen.ConversationLessonScreen
import com.example.myjapanese.Screen.LanguagePickerScreen
import com.example.myjapanese.Screen.LocalLearningLanguage
import com.example.myjapanese.Screen.LiveTutorScreen
import com.example.myjapanese.Screen.MainMenuScreen
import com.example.myjapanese.Screen.ProficiencyScreen
import com.example.myjapanese.Screen.QuizRecordsScreen
import com.example.myjapanese.Screen.ScriptHubScreen
import com.example.myjapanese.Screen.ScriptQuizScreen

private sealed class ScreenState(val depth: Int) {
    data object Menu : ScreenState(0)
    data class ScriptHub(val script: ScriptType) : ScreenState(1)
    data class CharacterStudy(val script: ScriptType, val startIndex: Int) : ScreenState(2)
    data class Quiz(val script: ScriptType, val drawMode: Boolean = false) : ScreenState(2)
    data class TypeQuiz(val script: ScriptType) : ScreenState(2)
    data class DrawPractice(val script: ScriptType) : ScreenState(2)
    data object ComprehensiveExam : ScreenState(1)
    data object Records : ScreenState(1)
    data class LiveTutor(val script: ScriptType?) : ScreenState(if (script == null) 1 else 2)
    data object Proficiency : ScreenState(1)
    data object ConversationHub : ScreenState(1)
    data class ConversationLesson(val lessonId: String) : ScreenState(2)
    data class ConversationRoleplay(val lessonId: String) : ScreenState(3)
}

/**
 * Top of the app. Every time the app opens it first asks which language to learn,
 * then shows that language's course. The choice survives screen rotation, and the last
 * pick is remembered so it can be highlighted on the picker next time.
 */
@Composable
fun JapaneseAppRoot(
    onSpeak: (String) -> Unit,
    onLanguageChanged: (LearningLanguage) -> Unit = {}
) {
    val context = LocalContext.current
    val languageStore = remember(context) { LanguagePreferenceStore(context) }
    var lastLanguage by remember { mutableStateOf(languageStore.lastLanguage()) }
    var languageName by rememberSaveable { mutableStateOf<String?>(null) }
    var pickerOpen by rememberSaveable { mutableStateOf(true) }
    val language = LearningLanguage.fromName(languageName)

    LaunchedEffect(language) {
        language?.let(onLanguageChanged)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 6.dp)
    ) {
        Crossfade(
            targetState = if (pickerOpen) null else language,
            animationSpec = tween(260),
            label = "language_switch"
        ) { activeLanguage ->
            if (activeLanguage == null) {
                // Opened from the menu: back / Cancel returns to the current course
                BackHandler(enabled = language != null) { pickerOpen = false }
                LanguagePickerScreen(
                    lastLanguage = language ?: lastLanguage,
                    onPick = { picked ->
                        onSpeak("")
                        languageStore.save(picked)
                        lastLanguage = picked
                        languageName = picked.name
                        pickerOpen = false
                    },
                    onCancel = if (language != null) ({ pickerOpen = false }) else null
                )
            } else {
                CompositionLocalProvider(LocalLearningLanguage provides activeLanguage) {
                    key(activeLanguage) {
                        LanguageCourseRoot(
                            language = activeLanguage,
                            onSpeak = onSpeak,
                            onChangeLanguage = {
                                onSpeak("")
                                pickerOpen = true
                            }
                        )
                    }
                }
            }
        }
    }
}

/** One language's whole course: menu, script hubs, quizzes, tutor, conversation. Progress is saved per language. */
@Composable
private fun LanguageCourseRoot(
    language: LearningLanguage,
    onSpeak: (String) -> Unit,
    onChangeLanguage: () -> Unit
) {
    val context = LocalContext.current
    val recordStore = remember(context, language) { QuizRecordStore(context, language) }
    val masteryStore = remember(context, language) { CharacterMasteryStore(context, language) }

    val quizRecords = remember(recordStore) {
        mutableStateListOf<QuizRecord>().apply { addAll(recordStore.loadRecords()) }
    }
    val masteryMap = remember(masteryStore) {
        mutableStateMapOf<String, CharacterStats>().apply { putAll(masteryStore.loadAll()) }
    }
    var nextRecordId by remember {
        mutableIntStateOf((quizRecords.maxOfOrNull { it.id } ?: 0) + 1)
    }
    var hasUnsavedMastery by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf<ScreenState>(ScreenState.Menu) }

    fun flushMasteryIfNeeded() {
        if (hasUnsavedMastery) {
            masteryStore.saveAll(masteryMap)
            hasUnsavedMastery = false
        }
    }

    fun stopSpeaking() {
        onSpeak("")
    }

    DisposableEffect(Unit) {
        onDispose {
            stopSpeaking()
            flushMasteryIfNeeded()
        }
    }

    BackHandler(enabled = screen !is ScreenState.Menu) {
        stopSpeaking()
        flushMasteryIfNeeded()
        screen = when (val current = screen) {
            is ScreenState.Menu -> ScreenState.Menu
            is ScreenState.ScriptHub -> ScreenState.Menu
            is ScreenState.ComprehensiveExam -> ScreenState.Menu
            is ScreenState.Records -> ScreenState.Menu
            is ScreenState.LiveTutor -> current.script?.let { ScreenState.ScriptHub(it) } ?: ScreenState.Menu
            is ScreenState.Proficiency -> ScreenState.Menu
            is ScreenState.ConversationHub -> ScreenState.Menu
            is ScreenState.ConversationLesson -> ScreenState.ConversationHub
            is ScreenState.ConversationRoleplay -> ScreenState.ConversationLesson(current.lessonId)
            is ScreenState.CharacterStudy -> ScreenState.ScriptHub(current.script)
            is ScreenState.Quiz -> ScreenState.ScriptHub(current.script)
            is ScreenState.TypeQuiz -> ScreenState.ScriptHub(current.script)
            is ScreenState.DrawPractice -> ScreenState.ScriptHub(current.script)
        }
    }

    fun recordAttempt(char: String, isCorrect: Boolean, elapsedMs: Long, isExam: Boolean): MasteryTier? {
        val activeSessionId = nextRecordId
        val prev = masteryMap[char] ?: CharacterStats(char)
        val oldTier = prev.tier
        val isNewSession = isCorrect && prev.lastSessionId != activeSessionId
        val isNewExamSession = isExam && prev.lastExamSessionId != activeSessionId

        val updated = prev.copy(
            attempts = prev.attempts + 1,
            correct = prev.correct + if (isCorrect) 1 else 0,
            currentStreak = if (isCorrect) prev.currentStreak + 1 else 0,
            totalCorrectResponseMs = prev.totalCorrectResponseMs + if (isCorrect) elapsedMs else 0L,
            distinctSessionsCorrect = prev.distinctSessionsCorrect + if (isNewSession) 1 else 0,
            lastSessionId = if (isCorrect) activeSessionId else prev.lastSessionId,
            examAttempts = prev.examAttempts + if (isExam) 1 else 0,
            examCorrect = prev.examCorrect + if (isExam && isCorrect) 1 else 0,
            examDistinctSessions = prev.examDistinctSessions + if (isNewExamSession) 1 else 0,
            lastExamSessionId = if (isExam) activeSessionId else prev.lastExamSessionId
        )
        masteryMap[char] = updated
        hasUnsavedMastery = true

        val newTier = updated.tier
        return if (newTier.ordinal > oldTier.ordinal) newTier else null
    }

    fun saveFinishedQuiz(label: String, accent: Color, score: Int, total: Int) {
        val pct = if (total > 0) ((score.toFloat() / total) * 100f).toInt() else 0
        quizRecords.add(
            0,
            QuizRecord(
                id = nextRecordId++,
                label = label,
                accent = accent,
                score = score,
                total = total,
                accuracyPercent = pct
            )
        )
        recordStore.saveRecords(quizRecords)
        masteryStore.saveAll(masteryMap)
        hasUnsavedMastery = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                val isForward = targetState.depth >= initialState.depth
                val slideOffset: (Int) -> Int = { fullWidth ->
                    if (isForward) (fullWidth * 0.22f).toInt() else -(fullWidth * 0.22f).toInt()
                }
                val exitOffset: (Int) -> Int = { fullWidth ->
                    if (isForward) -(fullWidth * 0.14f).toInt() else (fullWidth * 0.14f).toInt()
                }
                (slideInHorizontally(
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    initialOffsetX = slideOffset
                ) + fadeIn(tween(240))) togetherWith (slideOutHorizontally(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    targetOffsetX = exitOffset
                ) + fadeOut(tween(180)))
            },
            label = "screen_nav"
        ) { current ->
            when (current) {
                is ScreenState.Menu -> {
                    MainMenuScreen(
                        totalQuizzesTaken = quizRecords.size,
                        masteryMap = masteryMap,
                        onSelectScript = { script ->
                            flushMasteryIfNeeded()
                            screen = ScreenState.ScriptHub(script)
                        },
                        onStartComprehensiveExam = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.ComprehensiveExam
                        },
                        onOpenRecords = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.Records
                        },
                        onOpenLiveTutor = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.LiveTutor(null)
                        },
                        onOpenProficiency = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.Proficiency
                        },
                        onOpenConversation = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.ConversationHub
                        },
                        onChangeLanguage = {
                            stopSpeaking()
                            flushMasteryIfNeeded()
                            onChangeLanguage()
                        }
                    )
                }

                is ScreenState.ScriptHub -> {
                    ScriptHubScreen(
                        script = current.script,
                        masteryMap = masteryMap,
                        onBack = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.Menu
                        },
                        onPickCharacter = { idx ->
                            flushMasteryIfNeeded()
                            screen = ScreenState.CharacterStudy(current.script, idx)
                        },
                        onStartQuiz = { drawMode ->
                            flushMasteryIfNeeded()
                            screen = ScreenState.Quiz(current.script, drawMode)
                        },
                        onOpenRecords = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.Records
                        },
                        onOpenTutor = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.LiveTutor(current.script)
                        },
                        onStartTypeQuiz = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.TypeQuiz(current.script)
                        },
                        onStartDrawPractice = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.DrawPractice(current.script)
                        }
                    )
                }

                is ScreenState.TypeQuiz -> {
                    TypeQuizScreen(
                        script = current.script,
                        onBack = {
                            flushMasteryIfNeeded()
                            screen = ScreenState.ScriptHub(current.script)
                        },
                        onRecordCharAttempt = { char, isCorrect, elapsedMs ->
                            recordAttempt(char, isCorrect, elapsedMs, isExam = false)
                        },
                        onSaveRecord = { label, accent, score, total ->
                            saveFinishedQuiz(label, accent, score, total)
                        }
                    )
                }

                is ScreenState.DrawPractice -> {
                    DrawPracticeScreen(
                        script = current.script,
                        onBack = { screen = ScreenState.ScriptHub(current.script) }
                    )
                }

                is ScreenState.CharacterStudy -> {
                    CharacterStudyScreen(
                        script = current.script,
                        items = charactersFor(current.script),
                        initialIndex = current.startIndex,
                        masteryMap = masteryMap,
                        onBack = {
                            stopSpeaking()
                            flushMasteryIfNeeded()
                            screen = ScreenState.ScriptHub(current.script)
                        },
                        onSpeak = onSpeak
                    )
                }

                is ScreenState.Quiz -> {
                    if (current.drawMode) {
                        DrawQuizScreen(
                            script = current.script,
                            masteryMap = masteryMap,
                            onBack = {
                                stopSpeaking()
                                flushMasteryIfNeeded()
                                screen = ScreenState.ScriptHub(current.script)
                            },
                            onRecordCharAttempt = { char, isCorrect, elapsedMs ->
                                recordAttempt(char, isCorrect, elapsedMs, isExam = false)
                            },
                            onSaveRecord = { label, accent, score, total ->
                                saveFinishedQuiz(label, accent, score, total)
                            }
                        )
                    } else {
                        ScriptQuizScreen(
                            mode = QuizMode.PROGRESSIVE,
                            script = current.script,
                            masteryMap = masteryMap,
                            onBack = {
                                stopSpeaking()
                                flushMasteryIfNeeded()
                                screen = ScreenState.ScriptHub(current.script)
                            },
                            onSpeak = onSpeak,
                            onRecordCharAttempt = { char, isCorrect, elapsedMs ->
                                recordAttempt(char, isCorrect, elapsedMs, isExam = false)
                            },
                            onSaveRecord = { label, accent, score, total ->
                                val pct = if (total > 0) ((score.toFloat() / total) * 100f).toInt() else 0
                                quizRecords.add(
                                    0,
                                    QuizRecord(
                                        id = nextRecordId++,
                                        label = label,
                                        accent = accent,
                                        score = score,
                                        total = total,
                                        accuracyPercent = pct
                                    )
                                )
                                recordStore.saveRecords(quizRecords)
                                masteryStore.saveAll(masteryMap)
                                hasUnsavedMastery = false
                            }
                        )
                    }
                }

                is ScreenState.ComprehensiveExam -> {
                    ScriptQuizScreen(
                        mode = QuizMode.COMPREHENSIVE_EXAM,
                        script = language.examScripts.first(),
                        masteryMap = masteryMap,
                        onBack = {
                            stopSpeaking()
                            flushMasteryIfNeeded()
                            screen = ScreenState.Menu
                        },
                        onSpeak = onSpeak,
                        onRecordCharAttempt = { char, isCorrect, elapsedMs ->
                            recordAttempt(char, isCorrect, elapsedMs, isExam = true)
                        },
                        onSaveRecord = { label, accent, score, total ->
                            val pct = if (total > 0) ((score.toFloat() / total) * 100f).toInt() else 0
                            quizRecords.add(
                                0,
                                QuizRecord(
                                    id = nextRecordId++,
                                    label = label,
                                    accent = accent,
                                    score = score,
                                    total = total,
                                    accuracyPercent = pct
                                )
                            )
                            recordStore.saveRecords(quizRecords)
                            masteryStore.saveAll(masteryMap)
                            hasUnsavedMastery = false
                        }
                    )
                }

                is ScreenState.Records -> {
                    QuizRecordsScreen(
                        records = quizRecords,
                        onBack = { screen = ScreenState.Menu },
                        onClearRecords = {
                            quizRecords.clear()
                            recordStore.clearRecords()
                        }
                    )
                }

                is ScreenState.Proficiency -> {
                    ProficiencyScreen(
                        masteryMap = masteryMap,
                        quizRecords = quizRecords,
                        onBack = { screen = ScreenState.Menu }
                    )
                }

                is ScreenState.ConversationHub -> {
                    ConversationHubScreen(
                        masteryMap = masteryMap,
                        onBack = { screen = ScreenState.Menu },
                        onOpenLesson = { id -> screen = ScreenState.ConversationLesson(id) }
                    )
                }

                is ScreenState.ConversationLesson -> {
                    val lesson = findConversationLesson(current.lessonId, language)
                    if (lesson != null) {
                        ConversationLessonScreen(
                            lesson = lesson,
                            masteryMap = masteryMap,
                            onBack = {
                                stopSpeaking()
                                flushMasteryIfNeeded()
                                screen = ScreenState.ConversationHub
                            },
                            onSpeak = onSpeak,
                            onStopSpeaking = { stopSpeaking() },
                            onRecordPhraseAttempt = { id, isCorrect, elapsedMs ->
                                recordAttempt(id, isCorrect, elapsedMs, isExam = false)
                            },
                            onSaveRecord = { label, accent, score, total ->
                                saveFinishedQuiz(label, accent, score, total)
                            },
                            onOpenRoleplay = {
                                stopSpeaking()
                                flushMasteryIfNeeded()
                                screen = ScreenState.ConversationRoleplay(lesson.id)
                            }
                        )
                    }
                }

                is ScreenState.ConversationRoleplay -> {
                    val lesson = findConversationLesson(current.lessonId, language)
                    if (lesson != null) {
                        LiveTutorScreen(
                            activeScript = null,
                            focusItem = null,
                            focusTier = null,
                            masteryMap = masteryMap,
                            quizRecords = quizRecords,
                            onBack = {
                                stopSpeaking()
                                screen = ScreenState.ConversationLesson(lesson.id)
                            },
                            onSpeak = onSpeak,
                            onStopSpeaking = { stopSpeaking() },
                            lesson = lesson
                        )
                    }
                }

                is ScreenState.LiveTutor -> {
                    LiveTutorScreen(
                        activeScript = current.script,
                        focusItem = null,
                        focusTier = null,
                        masteryMap = masteryMap,
                        quizRecords = quizRecords,
                        onBack = {
                            stopSpeaking()
                            screen = current.script?.let { ScreenState.ScriptHub(it) } ?: ScreenState.Menu
                        },
                        onSpeak = onSpeak,
                        onStopSpeaking = { stopSpeaking() }
                    )
                }
            }
        }
    }
}