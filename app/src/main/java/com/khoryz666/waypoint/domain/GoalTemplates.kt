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
            lang.t("Publish one small game", "发布一个小游戏"),
            lang.t("Finish three game tutorials", "完成三个游戏教程"),
            lang.t("Draw ten game characters", "画十个游戏角色"),
        )
        GoalType.EXERCISE -> listOf(
            lang.t("Run 5 km without stopping", "连续跑完 5 公里"),
            lang.t("Exercise three times a week for a month", "每周锻炼三次，坚持一个月"),
            lang.t("Do 20 push-ups in one go", "一次做 20 个俯卧撑"),
        )
        GoalType.READING -> listOf(
            lang.t("Finish one book", "读完一本书"),
            lang.t("Read 20 pages a day for two weeks", "每天读 20 页，坚持两周"),
            lang.t("Finish a book and write a page about it", "读完一本书并写一页笔记"),
        )
        GoalType.WRITING -> listOf(
            lang.t("Finish the first draft", "完成初稿"),
            lang.t("Write 1,000 words", "写 1000 字"),
            lang.t("Publish one short piece", "发布一篇短文"),
        )
        GoalType.STUDY -> listOf(
            lang.t("Pass the exam", "通过考试"),
            lang.t("Finish one course", "完成一门课程"),
            lang.t("Learn 50 new words", "学会 50 个新词"),
        )
        GoalType.MATH -> listOf(
            lang.t("Solve one full practice paper", "做完一套完整练习"),
            lang.t("Master the first three chapters", "掌握前三章"),
            lang.t("Do 20 problems without notes", "不看笔记做 20 道题"),
        )
        GoalType.PROJECT -> listOf(
            lang.t("Finish the first working version", "完成第一个可用版本"),
            lang.t("Ship one small project", "交付一个小项目"),
            lang.t("Complete the plan and share it", "完成计划并分享"),
        )
    }

    fun steps(idea: String, lang: Lang = Lang.EN): List<StepPlan> = when (typeFor(idea)) {
        GoalType.GAME -> listOf(
            StepPlan(lang.t("Install the game engine", "安装游戏引擎"), lang.t("it opens", "能打开"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 25),
            StepPlan(lang.t("Put a square on the screen", "在屏幕上放一个方块"), lang.t("a screenshot", "一张截图"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 25),
            StepPlan(lang.t("Move it with the arrow keys", "用方向键移动它"), lang.t("a 5-second clip", "一段 5 秒视频"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 25),
        )
        GoalType.EXERCISE -> listOf(
            StepPlan(lang.t("Warm up for five minutes", "热身五分钟"), lang.t("a check on your watch", "手表上的记录"), lang.t("waking up", "起床后"), lang.t("At home", "在家"), 10),
            StepPlan(lang.t("Walk or jog for 20 minutes", "快走或慢跑 20 分钟"), lang.t("the distance on your phone", "手机上的距离记录"), lang.t("after work", "下班后"), lang.t("Outside", "户外"), 20),
            StepPlan(lang.t("Stretch for five minutes", "拉伸五分钟"), lang.t("how your legs feel", "腿部放松的感觉"), lang.t("after the walk", "走完之后"), lang.t("At home", "在家"), 10),
        )
        GoalType.READING -> listOf(
            StepPlan(lang.t("Pick the book and set a bookmark", "选书并夹好书签"), lang.t("the book on your desk", "桌上的那本书"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 10),
            StepPlan(lang.t("Read 20 pages", "读 20 页"), lang.t("the new bookmark page", "书签的新页码"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 25),
            StepPlan(lang.t("Write three lines about what you read", "写下三行读书笔记"), lang.t("three written lines", "三行写下的字"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 10),
        )
        GoalType.WRITING -> listOf(
            StepPlan(lang.t("Open the draft and write the title", "打开草稿并写下标题"), lang.t("a saved file", "保存好的文件"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 15),
            StepPlan(lang.t("Write one paragraph without editing", "写一段话，先不修改"), lang.t("100 new words", "新增 100 字"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 25),
            StepPlan(lang.t("Read it once and fix one sentence", "读一遍并改一句话"), lang.t("the edited paragraph", "修改后的段落"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 10),
        )
        GoalType.STUDY -> listOf(
            StepPlan(lang.t("Set up your notes for chapter one", "准备第一章的笔记"), lang.t("one page of notes", "一页笔记"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 15),
            StepPlan(lang.t("Study one short chapter", "学习一小节内容"), lang.t("five key points written down", "写下五个要点"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 25),
            StepPlan(lang.t("Test yourself from memory", "凭记忆自测"), lang.t("ten recalled points", "回忆出十点"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 10),
        )
        GoalType.MATH -> listOf(
            StepPlan(lang.t("List the formulas for chapter one", "列出第一章的公式"), lang.t("one sheet of formulas", "一页公式"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 15),
            StepPlan(lang.t("Work through five problems", "做完五道题"), lang.t("five worked solutions", "五道题的解题过程"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 25),
            StepPlan(lang.t("Check one wrong answer by hand", "手算检查一道错题"), lang.t("the corrected answer", "改正后的答案"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 10),
        )
        GoalType.PROJECT -> listOf(
            StepPlan(lang.t("Write the smallest next result", "写下最小的下一步结果"), lang.t("one sentence on paper", "纸上的一句话"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 10),
            StepPlan(lang.t("Do the first 25-minute piece", "完成第一个 25 分钟的小块"), lang.t("a saved file", "保存好的文件"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 25),
            StepPlan(lang.t("Show it to one person", "给一个人看"), lang.t("their reply", "对方的回复"), lang.t("dinner", "晚饭后"), lang.t("At the desk", "书桌前"), 15),
        )
    }

    private fun matches(lower: String, words: Set<String>): Boolean {
        val tokens = lower.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
        return words.any { word ->
            if (word.all { it.code < 128 }) word in tokens else lower.contains(word)
        }
    }

    private val GAME_WORDS = setOf("game", "games", "gamedev", "unity", "godot", "游戏", "做游戏")
    private val EXERCISE_WORDS = setOf(
        "exercise", "workout", "run", "running", "jog", "jogging", "gym", "swim", "swimming",
        "walk", "walking", "pushup", "pushups", "yoga", "bike", "cycling", "fit", "fitness", "healthy",
        "运动", "跑步", "健身", "锻炼", "健康",
    )
    private val MATH_WORDS = setOf("math", "maths", "algebra", "calculus", "geometry", "equation", "equations", "数学")
    private val WRITING_WORDS = setOf("write", "writing", "essay", "blog", "article", "journal", "draft", "写作", "文章", "写")
    private val READING_WORDS = setOf("read", "reading", "book", "books", "novel", "novels", "chapter", "阅读", "读书", "书")
    private val STUDY_WORDS = setOf(
        "study", "learn", "learning", "course", "language", "exam", "vocabulary", "vocab",
        "spanish", "french", "japanese", "korean", "english", "学习", "课程", "考试", "单词", "英语",
    )
    private val PROJECT_WORDS = setOf(
        "project", "app", "website", "build", "code", "coding", "program", "startup", "business",
        "项目", "编程", "网站", "应用",
    )
}
