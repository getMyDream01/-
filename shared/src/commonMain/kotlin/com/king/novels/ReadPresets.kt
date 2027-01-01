package com.king.novels

/**
 * 内置阅读主题（预置几套，长按可改、可复制，但不许删）。
 *
 * 一套 = 一整套阅读设置的快照：纸色、日/夜背景图、字号、行距、四边边距、
 * 正文与标题颜色、标题字号。用户在「阅读界面 → 背景样式」里点一下就整套换过去，
 * 之后长按这套主题就能在里面改字号/边距……改完写回这套（ReadThemes.refresh）。
 *
 * 跟内置纸样（素纸/青简/旧书/月白/松烟）的区别：纸样只换纸底与墨色、排版不动；
 * 预置是「带手工纸底图 + 配好字号边距」的整套，名字也不能跟纸样撞（撞了面板里
 * 会出现两格同名、两格同时高亮）。
 *
 * 背景图打包在 assets/themes/ 下，路径写成 asset:themes/xxx.jpg ——
 * loadImageAt 第一次用时解到 cache，之后直接读文件。
 */
object ReadPresets {

    private const val SEED = "readPresetSeed"
    private const val VERSION = "v2"

    /** 上一版误跟纸样重名的那几套（素纸/青简/旧书/松烟）：迁移时清掉，不留重名格子 */
    private val stale = listOf("p_su", "p_qing", "p_jiu", "p_song")

    private data class P(val id: String, val name: String, val kv: Map<String, String>)

    /**
     * 两套带手工纸底的预置：日夜各一张图，字号边距按纸面纹理配好。
     * 不跟纸样重名的原因见文件头。
     */
    private val items: List<P> = listOf(
        /** 宣纸：米白宣纸底图，正文字号 19、行距 1.9，边距上下 10/14、左右 8 */
        P(
            "p_xuan", "宣纸",
            mapOf(
                "theme" to "day",
                "readPaper" to "suzhi",
                "bgDay" to "asset:themes/su_day.jpg",
                "bgNight" to "asset:themes/su_night.jpg",
                "bgGray" to "0", "bgDim" to "0",
                "bgDayColor" to "", "bgNightColor" to "",
                "fontSize" to "19", "lineHeight" to "1.9",
                "padTop" to "10", "padBottom" to "14", "padLeft" to "8", "padRight" to "8",
                "bodyColor" to "ink", "titleColor" to "ink",
                "titleSize" to "22", "titleWeight" to "500",
                "headerOn" to "false", "footerOn" to "true"
            )
        ),
        /** 青笺：淡青灰纸底图 + 绿系墨色，字号 18、行距 2.0，边距宽一些 */
        P(
            "p_jian", "青笺",
            mapOf(
                "theme" to "day",
                "readPaper" to "qingjian",
                "bgDay" to "asset:themes/qing_day.jpg",
                "bgNight" to "asset:themes/qing_night.jpg",
                "bgGray" to "0", "bgDim" to "0",
                "bgDayColor" to "", "bgNightColor" to "",
                "fontSize" to "18", "lineHeight" to "2.0",
                "padTop" to "12", "padBottom" to "16", "padLeft" to "10", "padRight" to "10",
                "bodyColor" to "green", "titleColor" to "green",
                "titleSize" to "21", "titleWeight" to "400",
                "headerOn" to "true", "footerOn" to "true"
            )
        )
    )

    /** 首启播种：清掉重名的旧预置，再补缺的那几套；用户删过的（预置删不掉）不会重复长回来 */
    fun seed() {
        if (Prefs.get(SEED, "") == VERSION) return
        val have = ReadThemes.list().map { it.id }
        // 清掉上一版重名的预置：它们的名字与纸样一样，留在面板里就是两格同名
        stale.filter { it in have }.forEach { ReadThemes.dropRaw(it) }
        val now = ReadThemes.list().map { it.id }.toSet()
        var added = 0
        items.forEach { p ->
            if (p.id !in now) {
                ReadThemes.addRaw(p.id, p.name, p.kv)
                added++
            }
        }
        Prefs.put(SEED, VERSION)
        AppLog.i("theme", "预置阅读主题播种：新增 $added 套 / 共 ${items.size} 套")
    }
}
