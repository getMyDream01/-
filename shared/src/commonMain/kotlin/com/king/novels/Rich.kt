package com.king.novels

import kotlinx.serialization.Serializable

/**
 * 章内富文本元素（图片、批注/段评）。
 * 纯文本兜底仍在 [RChap.body]；这里挂结构化补充，渲染层按需消费，缺省为空不影响现有纯文本排版。
 */

/** 章内一张图；rel 为相对章目录的 zip 条目名，按章目录规范化后按需从 epub 取字节。 */
@Serializable
data class RichImage(val rel: String, val alt: String = "")

/** 一条批注楼层：昵称/点赞/评论文字，可选附多张批注图。 */
@Serializable
data class NoteComment(
    val user: String,
    val likes: String,
    val text: String,
    val images: List<RichImage> = emptyList(),
)

/** 一组段评（对应正文里的一个批注标记），含标题与楼层列表。 */
@Serializable
data class NoteGroup(
    val id: String,
    val title: String,
    val comments: List<NoteComment>,
)

/** 一章的富文本补充：普通正文插图清单 + 批注组列表。 */
@Serializable
data class ChapterRich(
    val images: List<RichImage> = emptyList(),
    val notes: List<NoteGroup> = emptyList(),
)

/** 段级对齐方式（与 Compose 解耦，渲染层再映射到 TextAlign）。 */
@Serializable
enum class ParaAlign { START, CENTER, END }

/**
 * 段级样式：对齐/首行缩进/粗/斜/引用缩进。纯文本兜底段用默认值，
 * 只有 epub 等保留了 HTML 语义的解析链路才会产出非默认样式。
 */
@Serializable
data class ParaStyle(
    val align: ParaAlign = ParaAlign.START,
    val indent: Boolean = true,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val quote: Boolean = false,
)

/**
 * 段内一个样式区间：按 [TextPara.text] 的字符偏移标记粗/斜/链接。
 * 纯文本兜底段为空列表；只有 epub 等保留了 HTML 内联标签的解析链路才产出区间。
 */
@Serializable
data class RichRun(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val link: String? = null,
    /** 上标样式（脚注/段评锚点标记），渲染层按 Superscript 缩小抬高。 */
    val sup: Boolean = false,
)

/**
 * 富文本段。解析层按 HTML 段切出；渲染层逐条映射。
 * 纯文本链路（txt/mobi/html/fb2/旧缓存）缺省回退为纯 [TextPara] 兜底，行为不变。
 */
@Serializable
sealed interface RichPara {

    /** 文本段：文字 + 段级样式 + 段内样式区间。 */
    @Serializable
    data class TextPara(
        val text: String,
        val style: ParaStyle = ParaStyle(),
        val runs: List<RichRun> = emptyList(),
    ) : RichPara

    /** 图片段：独立成行，引用一张章内插图（位置由解析层按段序保留）。 */
    @Serializable
    data class ImagePara(val image: RichImage) : RichPara
}
