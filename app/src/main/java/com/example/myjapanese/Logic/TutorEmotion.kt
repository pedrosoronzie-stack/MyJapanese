package com.example.myjapanese.Logic

/** How the tutor feels. The AI picks one for each reply and the orb face changes to match. */
enum class TutorEmotion(val tag: String, val face: String) {
    NEUTRAL("neutral", "( •ᴗ• )"),
    HAPPY("happy", "( ^‿^ )"),
    LAUGHING("laughing", "( ≧▽≦ )"),
    EXCITED("excited", "( ★‿★ )"),
    PROUD("proud", "( ᵔᴗᵔ )"),
    DISAPPOINTED("disappointed", "( -_- )"),
    SAD("sad", "( ╥﹏╥ )"),
    SURPRISED("surprised", "( °o° )"),
    CONFUSED("confused", "( •~• )");

    companion object {
        /** All tags, for telling the AI which ones it may use. */
        val allTags: String get() = entries.joinToString(", ") { it.tag }

        fun fromTag(raw: String?): TutorEmotion {
            val key = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.tag == key } ?: NEUTRAL
        }
    }
}