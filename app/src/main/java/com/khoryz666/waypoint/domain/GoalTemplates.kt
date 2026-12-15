package com.khoryz666.waypoint.domain

/** Goal types used for local finish-line and step suggestions. No AI and no network needed. */
enum class GoalType(val domain: Domain) {
    GAME(Domain.PROJECT),
    EXERCISE(Domain.EXERCISE),
    READING(Domain.READING),
    WRITING(Domain.PROJECT),
    STUDY(Domain.FUNDAMENTAL),
    MATH(Domain.MATH),
    PROJECT(Domain.PROJECT),
}

/** Local templates by goal type/keywords (02 FindGoal, 03 FirstSteps). */
object GoalTemplates {
    fun typeFor(text: String): GoalType {
        val lower = text.lowercase()
        return when {
            matches(lower, GAME_WORDS) -> GoalType.GAME
            matches(lower, EXERCISE_WORDS) -> GoalType.EXERCISE
            matches(lower, MATH_WORDS) -> GoalType.MATH
            matches(lower, WRITING_WORDS) -> GoalType.WRITING
            matches(lower, READING_WORDS) -> GoalType.READING
            matches(lower, STUDY_WORDS) -> GoalType.STUDY
            matches(lower, PROJECT_WORDS) -> GoalType.PROJECT
            else -> GoalType.PROJECT
        }
    }

    fun domainFor(text: String): Domain = typeFor(text).domain

    fun finishLines(idea: String, lang: Lang = Lang.EN): List<String> = when (typeFor(idea)) {
        GoalType.GAME -> listOf(
            lang.t("Publish one small game"),
            lang.t("Finish three game tutorials"),
            lang.t("Draw ten game characters"),
        )
        GoalType.EXERCISE -> listOf(
            lang.t("Run 5 km without stopping"),
            lang.t("Exercise three times a week for a month"),
            lang.t("Do 20 push-ups in one go"),
        )
        GoalType.READING -> listOf(
            lang.t("Finish one book"),
            lang.t("Read 20 pages a day for two weeks"),
            lang.t("Finish a book and write a page about it"),
        )
        GoalType.WRITING -> listOf(
            lang.t("Finish the first draft"),
            lang.t("Write 1,000 words"),
            lang.t("Publish one short piece"),
        )
        GoalType.STUDY -> listOf(
            lang.t("Pass the exam"),
            lang.t("Finish one course"),
            lang.t("Learn 50 new words"),
        )
        GoalType.MATH -> listOf(
            lang.t("Solve one full practice paper"),
            lang.t("Master the first three chapters"),
            lang.t("Do 20 problems without notes"),
        )
        GoalType.PROJECT -> listOf(
            lang.t("Finish the first working version"),
            lang.t("Ship one small project"),
            lang.t("Complete the plan and share it"),
        )
    }

    fun steps(idea: String, lang: Lang = Lang.EN): List<StepPlan> = when (typeFor(idea)) {
        GoalType.GAME -> listOf(
            StepPlan(lang.t("Install the game engine"), lang.t("it opens"), lang.t("dinner"), lang.t("At the desk"), 25),
            StepPlan(lang.t("Put a square on the screen"), lang.t("a screenshot"), lang.t("dinner"), lang.t("At the desk"), 25),
            StepPlan(lang.t("Move it with the arrow keys"), lang.t("a 5-second clip"), lang.t("dinner"), lang.t("At the desk"), 25),
        )
        GoalType.EXERCISE -> listOf(
            StepPlan(lang.t("Warm up for five minutes"), lang.t("a check on your watch"), lang.t("waking up"), lang.t("At home"), 10),
            StepPlan(lang.t("Walk or jog for 20 minutes"), lang.t("the distance on your phone"), lang.t("after work"), lang.t("Outside"), 20),
            StepPlan(lang.t("Stretch for five minutes"), lang.t("how your legs feel"), lang.t("after the walk"), lang.t("At home"), 10),
        )
        GoalType.READING -> listOf(
            StepPlan(lang.t("Pick the book and set a bookmark"), lang.t("the book on your desk"), lang.t("dinner"), lang.t("At the desk"), 10),
            StepPlan(lang.t("Read 20 pages"), lang.t("the new bookmark page"), lang.t("dinner"), lang.t("At the desk"), 25),
            StepPlan(lang.t("Write three lines about what you read"), lang.t("three written lines"), lang.t("dinner"), lang.t("At the desk"), 10),
        )
        GoalType.WRITING -> listOf(
            StepPlan(lang.t("Open the draft and write the title"), lang.t("a saved file"), lang.t("dinner"), lang.t("At the desk"), 15),
            StepPlan(lang.t("Write one paragraph without editing"), lang.t("100 new words"), lang.t("dinner"), lang.t("At the desk"), 25),
            StepPlan(lang.t("Read it once and fix one sentence"), lang.t("the edited paragraph"), lang.t("dinner"), lang.t("At the desk"), 10),
        )
        GoalType.STUDY -> listOf(
            StepPlan(lang.t("Set up your notes for chapter one"), lang.t("one page of notes"), lang.t("dinner"), lang.t("At the desk"), 15),
            StepPlan(lang.t("Study one short chapter"), lang.t("five key points written down"), lang.t("dinner"), lang.t("At the desk"), 25),
            StepPlan(lang.t("Test yourself from memory"), lang.t("ten recalled points"), lang.t("dinner"), lang.t("At the desk"), 10),
        )
        GoalType.MATH -> listOf(
            StepPlan(lang.t("List the formulas for chapter one"), lang.t("one sheet of formulas"), lang.t("dinner"), lang.t("At the desk"), 15),
            StepPlan(lang.t("Work through five problems"), lang.t("five worked solutions"), lang.t("dinner"), lang.t("At the desk"), 25),
            StepPlan(lang.t("Check one wrong answer by hand"), lang.t("the corrected answer"), lang.t("dinner"), lang.t("At the desk"), 10),
        )
        GoalType.PROJECT -> listOf(
            StepPlan(lang.t("Write the smallest next result"), lang.t("one sentence on paper"), lang.t("dinner"), lang.t("At the desk"), 10),
            StepPlan(lang.t("Do the first 25-minute piece"), lang.t("a saved file"), lang.t("dinner"), lang.t("At the desk"), 25),
            StepPlan(lang.t("Show it to one person"), lang.t("their reply"), lang.t("dinner"), lang.t("At the desk"), 15),
        )
    }

    private fun matches(lower: String, words: Set<String>): Boolean {
        val tokens = lower.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
        return words.any { word ->
            if (word.all { it.code < 128 }) word in tokens else lower.contains(word)
        }
    }

    private val GAME_WORDS = setOf("game", "games", "gamedev", "unity", "godot")
    private val EXERCISE_WORDS = setOf(
        "exercise", "workout", "run", "running", "jog", "jogging", "gym", "swim", "swimming",
        "walk", "walking", "pushup", "pushups", "yoga", "bike", "cycling", "fit", "fitness", "healthy",
    )
    private val MATH_WORDS = setOf("math", "maths", "algebra", "calculus", "geometry", "equation", "equations")
    private val WRITING_WORDS = setOf("write", "writing", "essay", "blog", "article", "journal", "draft")
    private val READING_WORDS = setOf("read", "reading", "book", "books", "novel", "novels", "chapter")
    private val STUDY_WORDS = setOf(
        "study", "learn", "learning", "course", "language", "exam", "vocabulary", "vocab",
        "spanish", "french", "japanese", "korean", "english",
    )
    private val PROJECT_WORDS = setOf(
        "project", "app", "website", "build", "code", "coding", "program", "startup", "business",
    )
}
