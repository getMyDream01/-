package com.king.novels

import org.jsoup.nodes.Element
import org.jsoup.select.QueryParser
import java.util.IdentityHashMap

/**
 * 书籍 CSS 规则索引（移植自 Lumi `util/epub/EpubCssIndex.kt`）。
 * 只服务阅读器真正关心的一小撮声明，不做完整 CSS 级联还原：同名声明按
 * 「后出现者胜、`!important` 优先」的近似规则取值；原书颜色/字体/绝对定位不进我方段模型。
 */
internal data class EpubCssDeclaration(
    val name: String,
    val value: String,
    val important: Boolean
)

internal data class EpubCssRule(
    val selector: String,
    /** 按书写顺序保留：`background` 简写与 `background-image` 互相覆盖时顺序就是语义。 */
    val declarations: List<EpubCssDeclaration>,
    val sourcePath: String
)

/** 元素命中的背景图声明（`background-image` 或 `background` 简写里的 url）。 */
internal data class EpubCssBackground(
    val url: String,
    val size: String?,
    val position: String?,
    val repeat: String?,
    /** 声明所在样式表路径：`url(...)` 相对它解析。 */
    val sourcePath: String
)

private fun EpubCssDeclaration.isBackground(): Boolean =
    name == "background" || name == "background-image"

internal class EpubCssIndex(internal val rules: List<EpubCssRule>) {
    val isEmpty: Boolean get() = rules.isEmpty()
    internal val readerSelectors by lazy {
        ReaderBookStyles.Selectors(rules)
    }

    /** 书籍样式表里是否有背景图声明（没有就不必为装饰还原解析章节）。 */
    val hasBackgroundImageRules: Boolean =
        rules.any { rule -> rule.declarations.any { it.isBackground() && firstUrl(it.value) != null } }

    /** 书籍样式表里是否有宽度声明（没有就不必为尺寸还原解析章节）。 */
    val hasWidthRules: Boolean = rules.any { rule -> rule.declarations.any { it.name == "width" } }

    /** 命中选择器的元素上该声明的最终取值（`!important` 优先，其次取最后一条）。 */
    fun declaration(element: Element, property: String): String? {
        var value: String? = null
        var valueIsImportant = false
        for (rule in rules) {
            if (!matches(rule, element)) continue
            for (declaration in rule.declarations) {
                if (declaration.name != property) continue
                if (valueIsImportant && !declaration.important) continue
                value = declaration.value
                valueIsImportant = declaration.important
            }
        }
        return value
    }

    /** 元素上生效的背景图；纯色底与渐变不算（阅读器排版只还原背景图）。 */
    fun background(element: Element): EpubCssBackground? {
        var winner: String? = null
        var winnerPath: String? = null
        var winnerIsImportant = false
        rules.forEach ruleLoop@{ rule ->
            if (!matches(rule, element)) return@ruleLoop
            rule.declarations.forEach declarationLoop@{ declaration ->
                if (!declaration.isBackground()) return@declarationLoop
                // 后出现的声明覆盖先前的；已生效的 !important 只被 !important 覆盖。
                if (winner != null && winnerIsImportant && !declaration.important) {
                    return@declarationLoop
                }
                winner = declaration.value
                winnerIsImportant = declaration.important
                winnerPath = rule.sourcePath
            }
        }
        val url = firstUrl(winner) ?: return null
        return EpubCssBackground(
            url = url,
            size = declaration(element, BACKGROUND_SIZE),
            position = declaration(element, BACKGROUND_POSITION),
            repeat = declaration(element, BACKGROUND_REPEAT),
            sourcePath = winnerPath.orEmpty()
        )
    }

    /** 元素命中的宽度声明（原样返回，交给调用方换算）。 */
    fun widthDeclaration(element: Element): String? = declaration(element, "width")

    /**
     * Append rules declared inside the XHTML document after linked stylesheets.
     * Inline chapter styles follow linked CSS in document order and therefore
     * must be considered last for the approximate cascade used by this index.
     */
    fun plus(documentRules: EpubCssIndex): EpubCssIndex =
        if (documentRules.rules.isEmpty()) this
        else EpubCssIndex(rules + documentRules.rules)

    private fun matches(rule: EpubCssRule, element: Element): Boolean =
        runCatching { element.`is`(rule.selector) }.getOrDefault(false)

    companion object {
        private const val BACKGROUND = "background"
        private const val BACKGROUND_IMAGE = "background-image"
        private const val BACKGROUND_SIZE = "background-size"
        private const val BACKGROUND_POSITION = "background-position"
        private const val BACKGROUND_REPEAT = "background-repeat"

        val EMPTY = EpubCssIndex(emptyList())

        private val URL_REGEX = Regex("""url\(\s*(["']?)([^"')]+)\1\s*\)""", RegexOption.IGNORE_CASE)
        private val FULL_WIDTH_REGEX = Regex("""^(100(\.0+)?%|100(\.0+)?vw)$""", RegexOption.IGNORE_CASE)
        private val IMPORT_REGEX = Regex(
            """@import\s+(?:url\(\s*)?["']?([^"')\s;]+)["']?\s*\)?[^;]*;""",
            RegexOption.IGNORE_CASE
        )

        /** 解析若干样式表（按链接顺序传入）为一个索引。 */
        fun parse(stylesheets: List<Pair<String, String>>): EpubCssIndex {
            if (stylesheets.isEmpty()) return EMPTY
            val rules = mutableListOf<EpubCssRule>()
            stylesheets.forEach { (path, text) -> collectRules(text, path, rules) }
            return EpubCssIndex(rules)
        }

        /** 取出样式表里的 `@import` 目标（一层，交给调用方读取）。 */
        fun imports(cssText: String): List<String> =
            IMPORT_REGEX.findAll(stripComments(cssText)).map { it.groupValues[1].trim() }.toList()

        fun firstUrl(value: String?): String? {
            val declaration = value?.trim().orEmpty()
            if (declaration.isEmpty()) return null
            if (declaration.startsWith("none", ignoreCase = true)) return null
            return URL_REGEX.find(declaration)?.groupValues?.get(2)?.trim()?.takeIf { it.isNotEmpty() }
        }

        fun urls(value: String): Sequence<String> = URL_REGEX.findAll(value)
            .map { it.groupValues[2].trim() }.filter(String::isNotEmpty)

        fun isFullWidthValue(value: String?): Boolean =
            FULL_WIDTH_REGEX.matches(value?.trim()?.lowercase().orEmpty())

        fun parseDeclarations(body: String): List<EpubCssDeclaration> {
            val declarations = mutableListOf<EpubCssDeclaration>()
            splitTopLevel(body, ';').forEach { declaration ->
                val separator = topLevelIndexOf(declaration, ':')
                if (separator <= 0) return@forEach
                val name = declaration.substring(0, separator).trim().lowercase()
                if (name.isEmpty()) return@forEach
                var value = declaration.substring(separator + 1).trim()
                if (value.isEmpty()) return@forEach
                var important = false
                if (value.endsWith("!important", ignoreCase = true)) {
                    value = value.dropLast("!important".length).trim()
                    important = true
                }
                declarations += EpubCssDeclaration(name = name, value = value, important = important)
            }
            return declarations
        }

        private fun collectRules(cssText: String, sourcePath: String, out: MutableList<EpubCssRule>) {
            parseInto(stripComments(cssText), sourcePath, out)
        }

        private fun parseInto(css: String, sourcePath: String, out: MutableList<EpubCssRule>) {
            var index = 0
            while (index < css.length) {
                val brace = topLevelIndexOf(css, '{', index)
                if (brace < 0) return
                // `@import url(...);`、`@charset "...";` 这类没有块的 at-rule 必须先跳过，
                // 否则它的前导会被当成下一条规则的选择器，把整条规则一起吞掉。
                val semicolon = topLevelIndexOf(css, ';', index)
                if (semicolon in 0 until brace) {
                    index = semicolon + 1
                    continue
                }
                val strayClose = topLevelIndexOf(css, '}', index)
                if (strayClose in index until brace) {
                    index = strayClose + 1
                    continue
                }
                val prelude = css.substring(index, brace).trim()
                val close = matchingBrace(css, brace)
                if (close < 0) return
                val body = css.substring(brace + 1, close)
                if (prelude.startsWith("@")) {
                    val lower = prelude.lowercase()
                    // 条件组（@media/@supports）里的规则拍平进主表；打印样式与阅读器无关。
                    if ((lower.startsWith("@media") || lower.startsWith("@supports")) &&
                        !lower.startsWith("@media print")
                    ) {
                        parseInto(body, sourcePath, out)
                    }
                } else if (prelude.isNotEmpty()) {
                    val declarations = parseDeclarations(body)
                    if (declarations.isNotEmpty()) {
                        splitTopLevel(prelude, ',').forEach { selector ->
                            if (selector.isNotBlank()) {
                                out += EpubCssRule(
                                    selector = selector,
                                    declarations = declarations,
                                    sourcePath = sourcePath
                                )
                            }
                        }
                    }
                }
                index = close + 1
            }
        }

        private fun stripComments(css: String): String {
            if (!css.contains("/*")) return css
            return css.replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), " ")
        }

        private fun matchingBrace(text: String, openIndex: Int): Int {
            var depth = 0
            var index = openIndex
            var quote: Char? = null
            while (index < text.length) {
                val character = text[index]
                when {
                    quote != null -> if (character == quote) quote = null
                    character == '"' || character == '\'' -> quote = character
                    character == '{' -> depth++
                    character == '}' -> {
                        depth--
                        if (depth == 0) return index
                    }
                }
                index++
            }
            return -1
        }

        private fun splitTopLevel(text: String, separator: Char): List<String> {
            val parts = mutableListOf<String>()
            var depth = 0
            var quote: Char? = null
            var start = 0
            text.forEachIndexed { index, character ->
                when {
                    quote != null -> if (character == quote) quote = null
                    character == '"' || character == '\'' -> quote = character
                    character == '(' || character == '[' -> depth++
                    character == ')' || character == ']' -> if (depth > 0) depth--
                    character == separator && depth == 0 -> {
                        parts += text.substring(start, index).trim()
                        start = index + 1
                    }
                }
            }
            parts += text.substring(start).trim()
            return parts.filter(String::isNotEmpty)
        }

        private fun topLevelIndexOf(text: String, target: Char, from: Int = 0): Int {
            var depth = 0
            var quote: Char? = null
            for (index in from until text.length) {
                val character = text[index]
                when {
                    quote != null -> if (character == quote) quote = null
                    character == '"' || character == '\'' -> quote = character
                    character == '(' || character == '[' -> depth++
                    character == ')' || character == ']' -> if (depth > 0) depth--
                    character == target && depth == 0 -> return index
                }
            }
            return -1
        }
    }
}

/**
 * 阅读排版子集（移植自 Lumi `util/parser/ReaderBookStyles.kt`）。
 * 只保留影响重排的声明；原书颜色、字体、绝对定位不覆盖用户纸色与排版设置。
 */
internal class ReaderBookStyles(index: EpubCssIndex, private val chapterPath: String) {
    private data class Value(val text: String, val path: String, val priority: Int)
    private val byElement = IdentityHashMap<Element, Map<String, Value>>()
    private val sheet = index.readerSelectors
    private val simpleResults = HashMap<String, Map<String, Value>>()

    private fun resolve(element: Element): Map<String, Value> {
        val inline = element.attr("style")
        val key = if (inline.isEmpty() && !element.hasAttr("id") && sheet.canShare(element)) {
            element.normalName() + ":" + element.className()
        } else null
        if (key != null) simpleResults[key]?.let { return it }
        var result: MutableMap<String, Value>? = null
        fun apply(declarations: List<EpubCssDeclaration>, path: String, specificity: Int) {
            declarations.forEach { d ->
                if (d.name !in properties) return@forEach
                val name = if (d.name == "background-image") "background" else d.name
                val priority = specificity + if (d.important) 1_000_000 else 0
                if ((result?.get(name)?.priority ?: -1) <= priority) {
                    val values = result ?: hashMapOf<String, Value>().also { result = it }
                    values[name] = Value(d.value, path, priority)
                }
            }
        }
        sheet.matching(element) { rule, specificity -> apply(rule.declarations, rule.sourcePath, specificity) }
        if (inline.isNotBlank()) apply(EpubCssIndex.parseDeclarations(inline), chapterPath, 100_000)
        val values = result ?: emptyMap()
        if (key != null) simpleResults[key] = values
        return values
    }

    operator fun get(element: Element, name: String): String? =
        byElement.getOrPut(element) { resolve(element) }[name]?.text?.trim()?.lowercase()

    fun background(element: Element): Pair<String, String>? {
        val value = byElement.getOrPut(element) { resolve(element) }["background"] ?: return null
        return EpubCssIndex.firstUrl(value.text)?.let { value.path to it }
    }

    /** Compile once per shared set of linked sheets. Only contextual selectors need
     * matching against ancestors; a book's thousands of identical p tags share a result. */
    class Selectors(rules: List<EpubCssRule>) {
        private val byTag = mutableMapOf<String, MutableList<Rule>>()
        private val other = mutableListOf<Rule>()
        private val contextualTags = mutableSetOf<String>()

        private class Rule(val css: EpubCssRule, val order: Int) {
            private val selector = css.selector.trim()
            val simple = SIMPLE.matches(selector)
            val last = selector.substringAfterLast(' ').substringAfterLast('>')
            val tag = TAG.find(last)?.value?.lowercase().orEmpty()
            val id = ID.find(selector)?.groupValues?.get(1)
            val classes = CLASS.findAll(selector).map { it.groupValues[1] }.toList()
            val weight = (if (id != null) 10000 else 0) + classes.size * 100 +
                (if (tag.isEmpty()) 0 else 1)
            private val evaluator = if (simple) null else runCatching { QueryParser.parse(selector) }.getOrNull()
            fun matches(e: Element): Boolean {
                if (simple) return (id == null || e.id() == id) && classes.all(e::hasClass)
                val compiled = evaluator ?: return false
                return runCatching { e.`is`(compiled) }.getOrDefault(false)
            }
        }

        init {
            rules.forEachIndexed { index, rule ->
                if (rule.declarations.none { it.name in properties }) return@forEachIndexed
                val r = Rule(rule, index)
                if (!r.simple) contextualTags += r.tag
                if (r.tag.isEmpty()) other.add(r)
                else byTag.getOrPut(r.tag) { mutableListOf() }.add(r)
            }
        }

        fun canShare(e: Element) = "" !in contextualTags && e.normalName() !in contextualTags

        fun matching(element: Element, apply: (EpubCssRule, Int) -> Unit) {
            val tagged = byTag[element.normalName()].orEmpty()
            var a = 0
            var b = 0
            while (a < tagged.size || b < other.size) {
                val rule = if (b == other.size || a < tagged.size && tagged[a].order < other[b].order)
                    tagged[a++] else other[b++]
                if (rule.matches(element)) apply(rule.css, rule.weight)
            }
        }
    }

    companion object {
        private val properties = setOf("width", "max-width", "height", "display", "visibility",
            "float", "clear", "text-align", "font-size", "font-style", "font-weight", "text-decoration",
            "background-image", "background", "background-size", "border-top", "border-top-style")
        private val SIMPLE = Regex("""(?:[a-zA-Z][\w-]*|\*)?(?:[.#][\w-]+)*""")
        private val TAG = Regex("""^[a-zA-Z][\w-]*""")
        private val ID = Regex("""#([\w-]+)""")
        private val CLASS = Regex("""\.([\w-]+)""")
    }
}
