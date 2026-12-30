@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.king.novels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 外观页 —— 照参考项目 legado-with-MD3 的 ThemeConfigScreen 逐组搬过来：
 * 顶部一张主题预览卡 → 主题模式三连胶囊 → 主题色盘 → 纯黑深色 → 主题管理 →
 * 视觉风格（圆角/扁平/卡片不透明度/分隔线）→ 字体背景与纸色 →
 * 主界面（系统栏与底部导航）→ 阅读页（背景图/蒙版/护眼色）→ 3D 书架 → 容器设置（恢复默认）。
 *
 * 参考里属于它自己引擎的东西（Miuix / COUI / Mochi 皮肤、毛玻璃模糊、切换桌面图标、
 * 多栏布局、封面取色）我们这端没有对应实现，不摆进来充数；
 * 留下的每一行都真的写进 Prefs / Skin，改完立刻能看到。
 */
@Composable
fun ThemeBody(onOpenDock: () -> Unit = {}) {
    var st by remember { mutableStateOf(loadSettings()) }
    var fontPath by remember { mutableStateOf(Prefs.get("userFont", "")) }
    var fontSheet by remember { mutableStateOf(false) }
    var bgTick by remember { mutableStateOf(0) }
    var deskPath by remember { mutableStateOf(Prefs.get("deskBg", "")) }
    var pickerOpen by remember { mutableStateOf(false) }
    var packsOpen by remember { mutableStateOf(false) }
    var resetOpen by remember { mutableStateOf(false) }
    var packTick by remember { mutableStateOf(0) }
    var namingName by remember { mutableStateOf<String?>(null) }
    var packMenu by remember { mutableStateOf<Pair<String, String>?>(null) }
    var renameTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var importAsk by remember { mutableStateOf(false) }

    fun put(s: ReaderSettings) {
        st = s
        saveSettings(s)
    }

    // ── 一、手机预览（照参考「外观」页顶那张） ────────────────
    ApPhonePreview()

    // ── 二、主题模式：三枚胶囊（跟随系统 / 浅色 / 深色） ─────
    ApModeRow(Skin.mode) { v ->
        Skin.applyMode(v)
        // 深色模式时自动开启护眼（阅读页夜间纸色本身不再叠暖罩）
        if (Prefs.get("eyeAuto", "false").toBoolean() && v == "dark" && !st.eyeCare) {
            put(st.copy(eyeCare = true))
        }
    }

    // ── 三、主题色轮（动态取色 / 草野 / 柠檬 / 黑白 / …） ────
    ApPaletteRow { key ->
        if (key == "custom") pickerOpen = true else Skin.chooseAccent(key)
    }

    // ── 四、主题风格（点开是浮在行下面那张下拉卡，照参考） ────
    var styleMenu by remember { mutableStateOf(false) }
    var styleRowH by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxWidth()) {
        ApStyleRow(
            apStyleName(Skin.styleKey),
            Modifier.onGloballyPositioned { styleRowH = it.size.height }
        ) { styleMenu = true }
        if (styleMenu) {
            ApStyleMenu(Skin.styleKey, styleRowH, { styleMenu = false }) { key ->
                Skin.chooseStyle(key)
                styleMenu = false
            }
        }
    }

    // 自定义颜色：一支色的十二种现成选法，深色下自动提亮
    ApNavRow("自定义颜色", value = Skin.customAccent.uppercase()) { pickerOpen = true }

    // 纯黑深色模式
    ApSwitchRow("纯黑深色模式", Skin.pureBlack) { Skin.applyPureBlack(it) }

    // 主题管理（含导入导出完整主题包）
    ApNavRow("主题管理", desc = "管理、导入导出完整主题包", value = "${packs().size} 套") {
        packsOpen = true
        packTick++
    }

    // ── 五、容器与卡片 ────────────────────────────────────
    MdSection("容器与卡片") {
        MdSliderItem(
            "卡片背景不透明度", Skin.cardAlpha * 100f, 55f..100f,
            "${(Skin.cardAlpha * 100).toInt()}", "%",
            desc = "越低纸色越透出来", step = 5f
        ) { Skin.applyCardAlpha(it / 100f) }
        MdSwitchItem(
            "设置分组圆角", Skin.sectionCorner,
            desc = "关掉后用直角外轮廓"
        ) { Skin.applySectionCorner(it) }
        MdSwitchItem(
            "显示分隔线", Skin.showDivider,
            desc = "组内每行之间那条细线"
        ) { Skin.applyShowDivider(it) }
        MdSwitchItem(
            "扁平化界面", Skin.flat,
            desc = "直角、去边线；和上面那两项互不冲突，取自各的开关"
        ) { Skin.applyFlat(it) }
    }

    // ── 四、字体、背景与纸色 ──────────────────────────────
    MdSection("字体、背景与图标") {
        MdItem(
            "字体设置",
            desc = if (fontPath.isBlank()) "内置四款；可导入 ttf / otf" else "已导入字体文件，可随时切换",
            value = fontName(st.fontFamily)
        ) { fontSheet = true }
        MdSliderItem(
            "字体大小", st.fontSize, 14f..30f,
            "${st.fontSize.toInt()}", "sp",
            desc = "正文字号；行距、字距在阅读界面调", step = 1f
        ) { put(st.copy(fontSize = it)) }
    }

    // 纸色：全站底色
    MdSection("纸色") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                apPapers.forEach { (key, name) ->
                    MdStyleCard(name, apPaperSwatch(key), Jin.ink, Skin.paperKey == key) {
                        Skin.choosePaper(key)
                    }
                }
            }
        }
    }

    // 背景图本身归「阅读界面 · 背景」那一层按主题管：这里只剩压成灰调的处理
    MdSection("背景图处理") {
        MdSliderItem(
            "去色", st.bgGray, 0f..1f, "${(st.bgGray * 100).toInt()}", "%",
            desc = "把彩图压成灰调；背景图在阅读界面里调", step = 0.05f
        ) { put(st.copy(bgGray = it)) }
    }

    // ── 六、主界面 ────────────────────────────────────────
    // 全局的「隐藏状态栏 / 隐藏导航栏」只在「设置 · 阅读界面」留一处，
    // 这里不再挂一份反相的「显示状态栏 / 显示导航栏」，免得同一个开关两处入口
    MdSection("主界面") {
        // 底部那条导航栏自己的样式，单独一页（三级页）
        MdItem(
            "导航栏",
            desc = if (Prefs.get("navDockFloat", "true").toBoolean()) "现在用悬浮胶囊"
            else "现在是一条通栏",
            value = "设置"
        ) {
            AppLog.i("theme", "打开导航栏设置页")
            onOpenDock()
        }
    }

    // ── 七、阅读页 ────────────────────────────────────────
    MdSection("阅读页") {
        MdSwitchItem(
            "上下翻页按钮", st.navButtons,
            desc = "阅读页右侧浮出两枚上下箭头，不点屏幕也能翻"
        ) { put(st.copy(navButtons = it)) }
        MdSwitchItem(
            "自带 CSS 样式", st.cssEnabled,
            desc = if (st.cssEnabled) "已启用，下面的样式表覆盖正文排版" else "关闭时正文按字体/行距/颜色等设置项走"
        ) { put(st.copy(cssEnabled = it)) }
        if (st.cssEnabled) {
            OutlinedTextField(
                value = st.cssSource, onValueChange = { v -> put(st.copy(cssSource = v)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                    .heightIn(min = 130.dp),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontSize = 13.sp, color = Jin.ink, fontFamily = FontFamily.Monospace
                ),
                placeholder = {
                    Text(
                        "body {\n  font-size: 18px;\n  line-height: 1.9;\n  color: #2B2B2B;\n  text-align: justify;\n}",
                        fontSize = 12.sp, color = Jin.inkFaint
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Default)
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MdTonalButton("套用示例") {
                    put(st.copy(cssSource = "body {\n  font-size: 18px;\n  line-height: 1.9;\n  letter-spacing: 0;\n  font-weight: normal;\n  color: #2B2B2B;\n  text-align: justify;\n  text-indent: 2;\n  margin-bottom: 0.3;\n}"))
                    AppLog.i("css", "套用示例样式表")
                }
                MdTonalButton("清空") { put(st.copy(cssSource = "")) }
            }
            Text(
                "认得：font-size / line-height / letter-spacing / font-weight / color / text-align / text-indent / margin-bottom；不认的属性忽略。插图需解析器支持，本端暂不抽取。",
                fontSize = 12.sp, color = Jin.inkSoft,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
    }

    // ── 八、护眼模式 ──────────────────────────────────────
    MdSection("护眼模式") {
        MdSwitchItem(
            "启用护眼模式", Skin.warm,
            desc = "全站盖一层暖色，降蓝光"
        ) { Skin.applyWarm(it) }
        MdSwitchItem(
            "阅读页护眼", st.eyeCare, desc = "阅读页的暖色蒙版，强度在阅读界面里调"
        ) { put(st.copy(eyeCare = it)) }
        var auto by remember { mutableStateOf(Prefs.get("eyeAuto", "false").toBoolean()) }
        MdSwitchItem(
            "深色模式时自动开启", auto,
            desc = "切到深色时自动把阅读页护眼打开"
        ) { v ->
            auto = v
            Prefs.put("eyeAuto", v.toString())
            AppLog.i("theme", "深色自动护眼 = $v")
        }
    }

    // ── 九、3D 书架（不动建模，只换素材） ────────────────
    MdSection("3D 书架") {
        MdItem(
            "书架背景",
            desc = if (deskPath.isBlank()) "现在用默认那张（奶油色墙面 + 隔板）" else "现在用你自己传的那张",
            value = if (deskPath.isBlank()) "默认" else "更换"
        ) {
            pickThemeImage("desk") { p ->
                if (p != null) {
                    deskPath = p
                    Prefs.put("deskBg", p)
                    DeskBg.version += 1
                    AppLog.i("desk", "3D 书架背景 = $p")
                }
            }
        }
        if (deskPath.isNotBlank()) {
            MdItem("恢复默认背景", value = "恢复") {
                Prefs.put("deskBg", "")
                deskPath = ""
                DeskBg.version += 1
                AppLog.i("desk", "3D 书架背景恢复默认")
            }
        }
        val list = listOf(
            "parrot" to "金刚鹦鹉", "budgie" to "虎皮鹦鹉", "cockatiel" to "玄凤鹦鹉",
            "lovebird" to "桃脸牡丹", "white" to "白文鸟", "canary" to "金丝雀",
            "hamster" to "三线仓鼠", "goldham" to "金丝熊", "glider" to "蜜袋鼯",
            "chinchilla" to "龙猫", "plant" to "绿植秋千"
        )
        val cur0 = Prefs.get("deskEntry", "parrot")
        var entry by remember { mutableStateOf(if (list.any { it.first == cur0 }) cur0 else "parrot") }
        MdChoice(
            "右上角挂的摆件", list.map { it.second },
            list.indexOfFirst { it.first == entry }.coerceAtLeast(0)
        ) { i ->
            entry = list[i].first
            Prefs.put("deskEntry", entry)
            AppLog.i("desk", "右上角摆件 = $entry")
        }
    }

    // ── 十、容器设置 ──────────────────────────────────────
    MdSection("容器设置") {

        MdItem(
            "恢复默认主题配置",
            desc = "只还原外观页这些开关（主题色、纸色、模式、圆角、透明度、护眼），已存的主题包和封面不动",
            value = "恢复"
        ) { resetOpen = true }
        Text(
            "烬读天下 3.40.0 · 外观",
            fontSize = 11.sp, color = Jin.inkFaint,
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp)
        )
    }

    Spacer(Modifier.height(6.dp))

    // ── 弹层：字体 ────────────────────────────────────────
    if (fontSheet) {
        val builtin = listOf("serif", "sans", "mono", "kai")
        MdSheet(title = "正文字体", onDismiss = { fontSheet = false }) {
            builtin.forEach { key ->
                FontRow(fontName(key), key, st.fontFamily == key) {
                    put(st.copy(fontFamily = key))
                    fontSheet = false
                    AppLog.i("font", "正文字体 → $key")
                }
            }
            if (fontPath.isNotBlank()) {
                FontRow(userFontName(), "user", st.fontFamily == "user") {
                    put(st.copy(fontFamily = "user"))
                    fontSheet = false
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MdTonalButton(if (fontPath.isBlank()) "导入字体文件" else "换一个字体文件") {
                    importUserFont { ok ->
                        if (!ok) {
                            AppLog.i("font", "选字体取消/失败")
                        } else {
                            fontPath = Prefs.get("userFont", "")
                            put(st.copy(fontFamily = "user"))
                            fontSheet = false
                        }
                    }
                }
                if (fontPath.isNotBlank()) {
                    MdOutlinedButton("删除导入的字体") {
                        Prefs.put("userFont", "")
                        Prefs.put("userFontName", "")
                        fontPath = ""
                        if (st.fontFamily == "user") put(st.copy(fontFamily = "serif"))
                        AppLog.i("font", "清除自定义字体")
                    }
                }
            }
        }
    }

    // ── 弹层：自定义主题色 ────────────────────────────────
    if (pickerOpen) {
        MdDialog(title = "自定义主题色", onDismiss = { pickerOpen = false }, content = {
            Text("选一支当主题色；深色下会自动提亮，免得糊在夜纸上。", fontSize = 12.sp, color = Jin.inkSoft)
            Spacer(Modifier.height(12.dp))
            apCustomPalette.chunked(6).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    row.forEach { (name, hex) ->
                        val c = runCatching { Color(0xFF000000 or hex.removePrefix("#").toLong(16)) }
                            .getOrDefault(Color.Gray)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(c)
                                    .then(
                                        if (Skin.accentKey == "custom" &&
                                            Skin.customAccent.equals(hex, ignoreCase = true)
                                        ) Modifier.border(2.dp, Jin.ink.copy(alpha = 0.55f), CircleShape)
                                        else Modifier
                                    )
                                    .clickable {
                                        Skin.chooseCustomAccent(hex)
                                        pickerOpen = false
                                    }
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(name, fontSize = 10.sp, color = Jin.inkSoft)
                        }
                    }
                    repeat(6 - row.size) { Spacer(Modifier.size(36.dp)) }
                }
            }
        })
    }

    // ── 弹层：主题管理 ────────────────────────────────────
    if (packsOpen) {
        val list = packs()
        MdSheet(title = "主题管理", onDismiss = { packsOpen = false }) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MdTonalButton("把当前外观存成一套") {
                    namingName = "外观 ${list.size + 1}"
                    packsOpen = false
                }
                MdTextButton("导入") {
                    importAsk = true
                    packsOpen = false
                }
            }
            Text(
                "点一条就套用；长按一条能改名、导出、删除",
                fontSize = 11.sp, color = Jin.inkFaint,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )
            if (list.isEmpty()) {
                MdEmpty("还没有存过主题包")
                Spacer(Modifier.height(36.dp))
            } else {
                // 存的套数没上限：这里必须能滚，不然三四套就被手势条切成半截
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState())
                ) {
                    list.forEachIndexed { i, p ->
                        if (i > 0) Box(
                            Modifier.fillMaxWidth().padding(start = 20.dp).height(1.dp)
                                .background(Jin.hairline)
                        )
                        Row(
                            Modifier.fillMaxWidth().combinedClickable(
                                onClick = {
                                    applyPack(p)
                                    packsOpen = false
                                    AppLog.i("theme", "套用主题包 ${p.first}")
                                },
                                onLongClick = {
                                    packMenu = p
                                    packsOpen = false
                                    AppLog.i("theme", "长按主题包 ${p.first} → 弹层")
                                }
                            ).padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.first, fontSize = 15.sp, color = Jin.ink)
                                Text(packSummary(p.second), fontSize = 11.sp, color = Jin.inkSoft)
                            }
                            Text("套用", fontSize = 12.sp, color = Jin.inkSoft)
                        }
                    }
                }
                Spacer(Modifier.height(36.dp))
            }
        }
    }

    // ── 弹窗：给新存的外观起名 ────────────────────────────
    val nn0 = namingName
    if (nn0 != null) {
        var nn by remember(nn0) { mutableStateOf(nn0) }
        MdDialog(
            title = "存成一套外观",
            onDismiss = { namingName = null; packsOpen = true },
            buttons = {
                MdTextButton("取消") { namingName = null; packsOpen = true }
                Spacer(Modifier.width(6.dp))
                MdFilledButton("保存") {
                    val nm = nn.trim().ifBlank { "外观 ${packs().size + 1}" }
                    savePack(nm)
                    packTick++
                    AppLog.i("theme", "保存主题包 $nm")
                    namingName = null
                    packsOpen = true
                }
            },
            content = {
                Text("给这套外观起个名字；同名会覆盖原来那套。", fontSize = 12.sp, color = Jin.inkSoft)
                Spacer(Modifier.height(10.dp))
                MdSearchField(nn, "例如：夜读暖纸", { nn = it })
            }
        )
    }
    // ── 弹层：长按一套主题包（套用 / 改名 / 导出 / 删除）───
    val pm = packMenu
    if (pm != null) {
        MdSheet(title = pm.first, onDismiss = { packMenu = null }) {
            Text(
                packSummary(pm.second), fontSize = 11.sp, color = Jin.inkFaint,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )
            MdItem(title = "套用到当前外观", desc = "把这套配置立刻用上", chevron = false) {
                applyPack(pm)
                packMenu = null
                AppLog.i("theme", "套用主题包 ${pm.first}")
            }
            MdItem(title = "重命名", desc = "只改名字，配置不动", chevron = false) {
                renameTarget = pm
                packMenu = null
            }
            MdItem(title = "导出这套外观", desc = "存成 .txt，换机或备份用", chevron = false) {
                val ok = saveTextFile("主题包-${pm.first}.txt", pm.first + "\u0001" + pm.second) { done ->
                    AppLog.i("theme", if (done) "导出主题包 ${pm.first}" else "导出主题包失败 ${pm.first}")
                }
                packMenu = null
                AppLog.i("theme", "导出请求 ${pm.first}（$ok）")
            }
            MdItem(title = "删除这套外观", desc = "只删这一套，当前外观不变", chevron = false) {
                deletePack(pm.first)
                packTick++
                packMenu = null
                AppLog.i("theme", "删除主题包 ${pm.first}")
            }
        }
    }

    // ── 弹窗：重命名主题包 ────────────────────────────────
    val rt = renameTarget
    if (rt != null) {
        var rn by remember(rt.first) { mutableStateOf(rt.first) }
        MdDialog(
            title = "重命名主题包",
            onDismiss = { renameTarget = null },
            buttons = {
                MdTextButton("取消") { renameTarget = null }
                Spacer(Modifier.width(6.dp))
                MdFilledButton("保存") {
                    val v = rn.trim()
                    if (v.isNotBlank() && v != rt.first) {
                        renamePack(rt.first, v)
                        packTick++
                        AppLog.i("theme", "主题包改名 ${rt.first} → $v")
                    }
                    renameTarget = null
                }
            },
            content = {
                Text("只换名字，里面的配色与样式不动。", fontSize = 12.sp, color = Jin.inkSoft)
                Spacer(Modifier.height(10.dp))
                MdSearchField(rn, "例如：夜读暖纸", { rn = it })
            }
        )
    }

    // ── 弹窗：导入主题包 ──────────────────────────────────
    if (importAsk) {
        MdDialog(
            title = "导入主题包",
            onDismiss = { importAsk = false },
            buttons = {
                MdTextButton("取消") { importAsk = false }
                Spacer(Modifier.width(6.dp))
                MdFilledButton("选文件") {
                    importAsk = false
                    pickTextFile { t ->
                        if (t == null) {
                            AppLog.i("theme", "导入主题包：没选文件")
                        } else {
                            val n = importPacks(t.text)
                            packTick++
                            packsOpen = n > 0
                            AppLog.i("theme", "导入主题包 ${t.fileName} → $n 套")
                        }
                    }
                }
            },
            content = {
                Text(
                    "选一个从「导出这套外观」存下来的 .txt；同名的那套会被覆盖。",
                    fontSize = 12.sp, color = Jin.inkSoft
                )
            }
        )
    }

    // ── 弹窗：恢复默认外观 ────────────────────────────────
    if (resetOpen) {
        MdDialog(
            title = "恢复默认主题配置？",
            onDismiss = { resetOpen = false },
            buttons = {
                MdTextButton("取消") { resetOpen = false }
                Spacer(Modifier.width(6.dp))
                MdFilledButton("恢复") {
                    resetAppearance()
                    resetOpen = false
                    AppLog.i("theme", "恢复默认外观配置")
                }
            },
            content = {
                Text(
                    "外观会回到：跟随系统 · 朱红 · 纸白 · 圆角 · 不透明 · 有分隔线 · 无护眼。\n存过的主题包与书封不动。",
                    fontSize = 13.sp, color = Jin.inkSoft
                )
            }
        )
    }
}

/* ─────────────── 外观页顶部四块（照参考 App 的「外观」） ─────────────── */

/**
 * 手机预览：细边框的一台手机 —— 顶上一道状态栏、中间一块卡片带角标、
 * 底部一条容器 + 一枚主色圆点。跟着主题色和深浅色实时变。
 */
@Composable
private fun ApPhonePreview() {
    Box(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.width(160.dp).height(228.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Jin.paper)
                .border(1.dp, Jin.ember.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
        ) {
            // 状态栏：一条灰胶囊
            Box(
                Modifier.padding(start = 14.dp, top = 12.dp).size(width = 46.dp, height = 12.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Jin.ink.copy(alpha = 0.28f))
            )
            // 主卡片 + 右上角主色角标
            Box(
                Modifier.padding(start = 14.dp, top = 34.dp).size(width = 62.dp, height = 92.dp)
                    .clip(RoundedCornerShape(13.dp)).background(Jin.ink.copy(alpha = 0.14f))
            ) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(width = 20.dp, height = 11.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Jin.ember.copy(alpha = 0.80f))
                )
            }
            // 底部导航区 + 主色圆点
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(48.dp)
                    .background(Jin.ink.copy(alpha = 0.07f))
            ) {
                Box(
                    Modifier.align(Alignment.Center).size(22.dp).clip(CircleShape)
                        .background(Jin.ember.copy(alpha = 0.85f))
                )
            }
        }
    }
}

/** 三枚模式胶囊：跟随系统 / 浅色 / 深色（参考里是并排三枚全圆胶囊，选中的填主题色） */
@Composable
private fun ApModeRow(selected: String, onSelect: (String) -> Unit) {
    val items = listOf("auto" to "跟随系统", "light" to "浅色", "dark" to "深色")
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (key, name) ->
            val on = selected == key
            val bg = if (on) Jin.ember else Jin.ink.copy(alpha = 0.07f)
            Row(
                Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(999.dp)).background(bg)
                    .clickable { onSelect(key) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                ApModeGlyph(key, if (on) Jin.white else Jin.inkSoft, bg)
                Spacer(Modifier.width(6.dp))
                Text(name, fontSize = 14.sp, maxLines = 1, color = if (on) Jin.white else Jin.ink)
            }
        }
    }
}

/** 模式小图标：跟随系统 = 明暗对半的圆、浅色 = 太阳、深色 = 月亮 */
@Composable
private fun ApModeGlyph(key: String, color: Color, bg: Color) {
    Canvas(Modifier.size(18.dp)) {
        val w = size.width
        val c = Offset(w / 2f, w / 2f)
        val r = w * 0.42f
        when (key) {
            "light" -> {
                drawCircle(color, radius = r * 0.50f, center = c)
                for (i in 0 until 8) {
                    val a = i * 45f * PI.toFloat() / 180f
                    drawLine(
                        color,
                        Offset(c.x + cos(a) * r * 0.82f, c.y + sin(a) * r * 0.82f),
                        Offset(c.x + cos(a) * r * 1.30f, c.y + sin(a) * r * 1.30f),
                        strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round
                    )
                }
            }
            "dark" -> {
                // 月亮：实心圆挖掉右上偏移的一刀，留出清楚的月牙
                drawCircle(color, radius = r * 1.02f, center = Offset(c.x - r * 0.10f, c.y + r * 0.06f))
                drawCircle(
                    bg, radius = r * 0.92f,
                    center = Offset(c.x + r * 0.72f, c.y - r * 0.58f)
                )
            }
            else -> {
                // 跟随系统：外圈 + 左半实心、右半空心
                drawCircle(color.copy(alpha = 0.30f), radius = r, center = c)
                drawArc(
                    color, 90f, 180f, true,
                    topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2)
                )
                drawCircle(
                    color, radius = r, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())
                )
            }
        }
    }
}

/** 主题色轮：一颗颗圆角方块里画「主色 + 淡一档」两半圆，选中的加圈和对勾 */
@Composable
private fun ApPaletteRow(onPick: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AppPalettes.forEach { p ->
            val main = when {
                p.key == "custom" -> Skin.customColor
                p.dynamic -> dynamicAccent(if (Skin.dark) p.night else p.day)
                else -> if (Skin.dark) p.night else p.day
            }
            val alt = mixColor(main, if (Skin.dark) Color(0xFF000000) else Jin.paper, 0.42f)
            ApPaletteTile(p.name, main, alt, Skin.accentKey == p.key) { onPick(p.key) }
        }
    }
}

@Composable
private fun ApPaletteTile(name: String, main: Color, alt: Color, selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(86.dp).clickable { onClick() }
    ) {
        Box(
            Modifier.size(86.dp).clip(RoundedCornerShape(22.dp))
                .background(Jin.ink.copy(alpha = 0.06f))
                .then(
                    if (selected) Modifier.border(2.dp, Jin.ember, RoundedCornerShape(22.dp)) else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(56.dp)) {
                val r = size.minDimension / 2f
                val tl = Offset(size.width / 2f - r, size.height / 2f - r)
                val sz = Size(r * 2, r * 2)
                drawArc(main, 90f, 180f, true, topLeft = tl, size = sz)
                drawArc(alt, 270f, 180f, true, topLeft = tl, size = sz)
            }
            if (selected) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(Jin.ember),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Jin.white, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            name, fontSize = 12.sp, maxLines = 1,
            color = if (selected) Jin.ink else Jin.inkSoft,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
        )
    }
}

/** 主题风格那一行：标题在上、当前风格名在下（强调色），点开是下拉卡 */
@Composable
private fun ApStyleRow(value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 4.dp, vertical = 16.dp)) {
        Text("主题风格", fontSize = 16.sp, color = Jin.ink)
        Spacer(Modifier.height(3.dp))
        Text(value, fontSize = 13.sp, color = Jin.ember)
    }
}

private val apStyles = listOf(
    "material" to "Material Design",
    "miuix" to "Miuix",
    "mochi" to "Mochi",
    "coui" to "COUI",
    "oxygenx" to "OxygenX"
)

private fun apStyleName(k: String) = apStyles.firstOrNull { it.first == k }?.second ?: "Material Design"

/**
 * 风格下拉：贴着那一行下面浮出一张小卡（参考里就是这样一个浮层，不是底部面板）。
 * 只有 Material Design 这套真的接上了；另外四种先灰显、点不动，不假装生效。
 */
@Composable
private fun ApStyleMenu(current: String, offsetY: Int, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(0, offsetY),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Column(
            Modifier.width(250.dp)
                .shadow(18.dp, RoundedCornerShape(16.dp), clip = false)
                .clip(RoundedCornerShape(16.dp))
                .background(Jin.card)
        ) {
            apStyles.forEachIndexed { i, (key, name) ->
                val ready = key == "material"
                val on = current == key
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Jin.hairline))
                Row(
                    Modifier.fillMaxWidth().height(52.dp)
                        .clickable(enabled = ready) { onPick(key) }
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        name, fontSize = 16.sp, maxLines = 1, modifier = Modifier.weight(1f),
                        color = if (ready) Jin.ink else Jin.inkFaint
                    )
                    if (on) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Jin.ember, modifier = Modifier.size(19.dp))
                    } else if (!ready) {
                        Text("未实现", fontSize = 11.sp, color = Jin.inkFaint)
                    }
                }
            }
        }
    }
}

/** 外观页的大行：标题 +（可选）说明 + 右侧值/箭头 */
@Composable
private fun ApNavRow(title: String, desc: String? = null, value: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = Jin.ink)
            if (desc != null) {
                Spacer(Modifier.height(3.dp))
                Text(desc, fontSize = 12.sp, color = Jin.inkSoft.copy(alpha = 0.85f))
            }
        }
        if (value != null) {
            Text(value, fontSize = 13.sp, color = Jin.ember, modifier = Modifier.padding(end = 4.dp))
        }
        Icon(
            Icons.Default.KeyboardArrowRight, contentDescription = null,
            tint = Jin.inkSoft, modifier = Modifier.size(20.dp)
        )
    }
}

/** 外观页的开关大行（没有说明，照参考就那么一行） */
@Composable
private fun ApSwitchRow(title: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onToggle(!checked) }
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 16.sp, color = Jin.ink, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle(it) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Jin.white,
                checkedTrackColor = Jin.ember,
                uncheckedThumbColor = Color(0xFFD8D2C6),
                uncheckedTrackColor = Jin.hairline.copy(alpha = 0.55f),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

/* ───────────────────────── 小件 ───────────────────────── */

/**
 * 主题预览卡：照 ThemeCard 的比例（128×256）画一台手机：
 * 上面一条灰条、一本书的色块、底部一条容器 + 主题色圆点。
 */
@Composable
private fun ThemePreviewCard() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.width(96.dp).height(192.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Jin.paper)
                .border(1.dp, Jin.ember, RoundedCornerShape(14.dp))
        ) {
            // 顶部标题条
            Box(
                Modifier.padding(start = 10.dp, top = 10.dp).size(width = 38.dp, height = 9.dp)
                    .clip(RoundedCornerShape(5.dp)).background(Jin.inkSoft.copy(alpha = 0.55f))
            )
            // 书封面块
            Box(
                Modifier.padding(start = 10.dp, top = 26.dp).size(width = 44.dp, height = 62.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Jin.ember.copy(alpha = 0.16f))
            ) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(width = 13.dp, height = 9.dp)
                        .clip(RoundedCornerShape(3.dp)).background(Jin.ember)
                )
            }
            // 正文示意线
            Column(Modifier.padding(start = 10.dp, top = 96.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier.size(width = if (i == 3) 44.dp else 68.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp)).background(Jin.ink.copy(alpha = 0.28f))
                    )
                }
            }
            // 底部容器与主题色圆点
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(30.dp)
                    .background(Jin.card)
            ) {
                Box(
                    Modifier.align(Alignment.Center).size(16.dp).clip(CircleShape).background(Jin.ember)
                )
            }
        }
    }
}

/** 三连胶囊：跟随系统 / 浅色 / 深色（参考 ThemeModeSelector 的 connected buttons） */
@Composable
private fun ModePills(selected: String, onSelect: (String) -> Unit) {
    val items = listOf("auto" to "跟随系统", "light" to "浅色", "dark" to "深色")
    Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEachIndexed { i, (key, name) ->
            val on = selected == key
            val shape = when (i) {
                0 -> RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                2 -> RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 22.dp, bottomEnd = 22.dp)
                else -> RoundedCornerShape(8.dp)
            }
            Box(
                Modifier.weight(if (i == 0) 1.2f else 1f).height(44.dp).clip(shape)
                    .background(if (on) Jin.ember else Jin.paper)
                    .then(if (on) Modifier else Modifier.border(1.dp, Jin.hairline, shape))
                    .clickable { onSelect(key) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    name, fontSize = 13.sp,
                    color = if (on) Jin.white else Jin.ink,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun FontRow(name: String, key: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            name, fontSize = 17.sp, color = Jin.ink, modifier = Modifier.weight(1f),
            fontFamily = when (key) {
                "sans" -> FontFamily.SansSerif
                "mono" -> FontFamily.Monospace
                else -> FontFamily.Serif
            }
        )
        if (selected) {
            Text("✓", fontSize = 16.sp, color = Jin.ember, fontWeight = FontWeight.Medium)
        }
    }
}

/* ───────────────────────── 配色与文案 ───────────────────────── */

private val apAccents = listOf(
    "ember" to "朱红", "indigo" to "靛青", "pine" to "松绿", "gold" to "秋金"
)

private val apPapers = listOf(
    "paper" to "纸白", "moon" to "月白", "sepia" to "暖纸"
)

private val apCustomPalette = listOf(
    "朱红" to "#A63F2B", "枫红" to "#C0492F", "赭石" to "#8C5A3B",
    "秋金" to "#9A7420", "琥珀" to "#B0801F", "松绿" to "#3E6B4F",
    "苔青" to "#5A7D5A", "靛青" to "#2F4E75", "群青" to "#2B3F7A",
    "藕荷" to "#7A5570", "墨黑" to "#3A3733", "灰蓝" to "#4A6068"
)

private fun apAccentDot(key: String): Color = when (key) {
    "indigo" -> Color(0xFF2F4E75)
    "pine" -> Color(0xFF3E6B4F)
    "gold" -> Color(0xFF9A7420)
    else -> Color(0xFFA63F2B)
}

private fun apPaperSwatch(key: String): Color = when (key) {
    "moon" -> Color(0xFFF2F3F0)
    "sepia" -> Color(0xFFEFE3CE)
    else -> Color(0xFFF6F1E7)
}

private fun apModeName(m: String) = when (m) {
    "auto" -> "跟随系统"
    "dark" -> "深色"
    else -> "浅色"
}

private fun apAccentName(k: String) = when (k) {
    "indigo" -> "靛青"
    "pine" -> "松绿"
    "gold" -> "秋金"
    "custom" -> "自定义"
    else -> "朱红"
}

private fun apPaperName(k: String) = when (k) {
    "moon" -> "月白"
    "sepia" -> "暖纸"
    else -> "纸白"
}

/* ───────────────────────── 主题包 ───────────────────────── */

private fun packs(): List<Pair<String, String>> {
    val raw = Prefs.get("themePacks", "")
    if (raw.isBlank()) return emptyList()
    return raw.split("\n").mapNotNull { line ->
        val i = line.indexOf('\u0001')
        if (i <= 0) null else line.substring(0, i) to line.substring(i + 1)
    }
}

private fun savePack(name: String) {
    val csv = listOf(
        Skin.mode, Skin.accentKey, Skin.customAccent, Skin.paperKey,
        Skin.pureBlack.toString(), Skin.flat.toString(), Skin.cardAlpha.toString(),
        Skin.showDivider.toString(), Skin.sectionCorner.toString(), Skin.warm.toString()
    ).joinToString(",")
    val list = packs().filter { it.first != name } + (name to csv)
    Prefs.put("themePacks", list.joinToString("\n") { it.first + "\u0001" + it.second })
}

private fun deletePack(name: String) {
    val list = packs().filter { it.first != name }
    Prefs.put("themePacks", list.joinToString("\n") { it.first + "\u0001" + it.second })
}

/** 改一个主题包的名字：配置原样搬过去，新名字若撞上旧的就一起并成一款 */
private fun renamePack(old: String, new: String) {
    val list = packs()
    val csv = list.firstOrNull { it.first == old }?.second ?: return
    val body = list.filterNot { it.first == old || it.first == new } + (new to csv)
    Prefs.put("themePacks", body.joinToString("\n") { it.first + "\u0001" + it.second })
}

/** 读回导出的主题包文本：一行一套（名字\u0001配置），配置不够十项的行丢掉 */
private fun importPacks(raw: String): Int {
    val incoming = raw.split("\n").map { it.trim() }.filter { it.isNotBlank() }.mapNotNull { line ->
        val i = line.indexOf('\u0001')
        if (i <= 0) null else line.substring(0, i).trim() to line.substring(i + 1).trim()
    }.filter { (n, csv) -> n.isNotBlank() && csv.split(",").size >= 10 }
    if (incoming.isEmpty()) return 0
    val cur = packs().filterNot { c -> incoming.any { it.first == c.first } }
    val merged = cur + incoming
    Prefs.put("themePacks", merged.joinToString("\n") { it.first + "\u0001" + it.second })
    return incoming.size
}

private fun applyPack(p: Pair<String, String>) {
    val f = p.second.split(",")
    if (f.size < 10) return
    Skin.applyMode(f[0])
    Skin.chooseCustomAccent(f[2])
    Skin.chooseAccent(f[1])
    Skin.choosePaper(f[3])
    Skin.applyPureBlack(f[4].toBoolean())
    Skin.applyFlat(f[5].toBoolean())
    Skin.applyCardAlpha(f[6].toFloatOrNull() ?: 1f)
    Skin.applyShowDivider(f[7].toBoolean())
    Skin.applySectionCorner(f[8].toBoolean())
    Skin.applyWarm(f[9].toBoolean())
}

private fun packSummary(csv: String): String {
    val f = csv.split(",")
    if (f.size < 10) return "配置已损坏"
    return "${apModeName(f[0])} · ${apAccentName(f[1])} · ${apPaperName(f[3])}" +
        if (f[4].toBoolean()) " · 纯黑" else ""
}

/** 恢复默认外观：只动外观这一页的键，主题包与封面不动 */
private fun resetAppearance() {
    Skin.applyMode("auto")
    Skin.chooseAccent("ember")
    Skin.choosePaper("paper")
    Skin.applyPureBlack(false)
    Skin.applyFlat(false)
    Skin.applyCardAlpha(1f)
    Skin.applyShowDivider(true)
    Skin.applySectionCorner(true)
    Skin.applyWarm(false)
    Prefs.put("eyeAuto", "false")
}

