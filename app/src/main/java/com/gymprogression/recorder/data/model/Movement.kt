package com.gymprogression.recorder.data.model

/**
 * Whether an exercise is a compound or an isolation movement.
 *
 * Compound movements work several muscle groups and move two or more main joints at once
 * (squat: hip, knee and ankle; bench press: shoulder and elbow). Isolation movements mostly move
 * one joint (curl: elbow; leg extension: knee). Estimated one-rep max and the Overall Strength
 * Index only use compound movements.
 */
enum class Movement(val label: String) {
    COMPOUND("Compound"),
    ISOLATION("Isolation"),
    ;

    companion object {
        fun fromName(value: String?): Movement = entries.firstOrNull { it.name == value } ?: ISOLATION

        /** Words that mark a single-joint movement. Checked first, so "leg press calf raise" is isolation. */
        private val isolationWords = listOf(
            "curl", "fly", "flye", "flyes", "raise", "raises", "extension", "extensions", "kickback",
            "pushdown", "pressdown", "crunch", "shrug", "crossover", "pec deck", "skull crusher",
            "skullcrusher", "wrist", "calf", "calves", "adduction", "abduction", "sit-up", "situp",
            "plank", "twist", "side bend", "pullover",
        )

        /** Words that mark a movement across two or more main joints. */
        private val compoundWords = listOf(
            "press", "squat", "deadlift", "row", "pull-up", "pullup", "chin-up", "chinup", "pulldown",
            "lunge", "dip", "push-up", "pushup", "clean", "snatch", "jerk", "thrust", "step-up", "step up",
            "swing", "good morning", "carry", "burpee", "thruster", "face pull", "muscle up",
        )

        /** Muscles that help in almost everything, so they don't make a movement compound on their own. */
        private val stabilisers = setOf(Muscle.FOREARMS, Muscle.ABDOMINALS, Muscle.NECK, Muscle.CALVES)

        /**
         * Best guess from the exercise name, then from its muscles: the name decides when it has a
         * tell-tale word; otherwise an exercise is compound when its muscles span two or more
         * muscle groups (ignoring stabilisers such as forearms and abs).
         */
        fun classify(name: String, primary: List<Muscle>, secondary: List<Muscle>): Movement {
            val words = " " + name.lowercase().replace(Regex("[^a-z0-9-]+"), " ") + " "
            // Whole words only, allowing plurals such as "rows", "presses" and "squats".
            fun has(word: String) = Regex("\\s${Regex.escape(word)}(s|es)?\\s").containsMatchIn(words)
            if (isolationWords.any(::has)) return ISOLATION
            if (compoundWords.any(::has)) return COMPOUND
            val groups = (primary + secondary).filterNot { it in stabilisers }.map { it.group }.distinct()
            return if (groups.size >= 2) COMPOUND else ISOLATION
        }
    }
}
