package com.ningshingche.app.ui.reader

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.ningshingche.app.ui.editorial.Hairline
import com.ningshingche.app.ui.editorial.LocalEditorialTokens
import com.ningshingche.app.ui.editorial.ShimmerPlaceholder
import com.ningshingche.app.ui.editorial.SocialEmbedPlayer
import com.ningshingche.app.ui.theme.textSize
import com.ningshingche.app.ui.theme.leading
import com.ningshingche.app.ui.theme.LocalAppFont
import com.ningshingche.app.ui.theme.MekholiFont
import java.util.regex.Pattern
import com.ningshingche.app.ui.i18n.t
import com.ningshingche.app.ui.i18n.tNow

/**
 * Semantic block model representing parsed WYSIWYG HTML content.
 */
sealed interface HtmlBlock {
    data class Paragraph(val text: String, val align: TextAlign = TextAlign.Start) : HtmlBlock
    data class Heading(val level: Int, val text: String) : HtmlBlock
    data class Blockquote(val text: String) : HtmlBlock
    data class ListItem(val number: Int?, val text: String, val level: Int = 0) : HtmlBlock
    data class Image(val url: String, val alt: String = "") : HtmlBlock
    data class Caption(val text: String) : HtmlBlock
    data class CodeBlock(val code: String) : HtmlBlock
    data class Table(val rows: List<List<TableCell>>, val headerRows: Int) : HtmlBlock
    data class VideoEmbed(val url: String, val isFile: Boolean = false) : HtmlBlock
    data object Divider : HtmlBlock
}

/** One cell of a parsed table; [html] is inline HTML for the cell body. */
data class TableCell(
    val html: String,
    val header: Boolean = false,
    val colspan: Int = 1,
    val align: TextAlign = TextAlign.Start
)

// ---------------------------------------------------------------------------
// Minimal tolerant HTML tree parser
//
// Articles are authored in the Visual Weaver WYSIWYG editor, whose output
// uses tables (<table class="visual-weaver-table">), captioned figures,
// YouTube/Vimeo iframe embeds, citation reference lists and inline styles.
// The previous regex block splitter silently dropped tables, embeds and
// captions, so parsing is now a small tag-stack tree walk instead.
// ---------------------------------------------------------------------------

private class HtmlNode(
    val tag: String,
    val attrs: Map<String, String> = emptyMap(),
    val children: MutableList<Any> = mutableListOf() // HtmlNode | String (raw text)
) {
    fun attr(name: String): String = attrs[name].orEmpty()
    fun hasClass(cls: String): Boolean = attr("class").split(Regex("\\s+")).contains(cls)
    fun textContent(): String = buildString {
        fun walk(n: HtmlNode) {
            for (c in n.children) when (c) {
                is String -> append(c)
                is HtmlNode -> walk(c)
            }
        }
        walk(this@HtmlNode)
    }
    fun findDescendant(tag: String): HtmlNode? {
        for (c in children) {
            if (c is HtmlNode) {
                if (c.tag == tag) return c
                c.findDescendant(tag)?.let { return it }
            }
        }
        return null
    }
    fun hasBlockDescendant(): Boolean {
        for (c in children) {
            if (c is HtmlNode && (c.tag in BLOCK_TAGS || c.hasBlockDescendant())) return true
        }
        return false
    }
}

private val BLOCK_TAGS = setOf(
    "p", "div", "section", "article", "main", "header", "footer", "address", "nav", "aside",
    "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "ul", "ol", "li", "table", "pre", "hr",
    "figure", "figcaption", "details", "summary", "form", "fieldset", "math"
)
private val VOID_TAGS = setOf(
    "area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "source", "track", "wbr"
)
private val HTML_TOKEN = Pattern.compile("(?s)<!--.*?-->|<![^>]*>|<[^>]+>|[^<]+")
private val TAG_PARSE = Pattern.compile("(?s)^<(/?)\\s*([a-zA-Z][a-zA-Z0-9]*)([^>]*?)(/?)>$")
private val ATTR_PARSE = Pattern.compile(
    """([a-zA-Z][a-zA-Z0-9_-]*)(?:\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'`=<>]+)))?"""
)

private fun parseTagAttrs(src: String): Map<String, String> {
    val attrs = mutableMapOf<String, String>()
    val m = ATTR_PARSE.matcher(src)
    while (m.find()) {
        val name = m.group(1)?.lowercase() ?: continue
        val value = m.group(2) ?: m.group(3) ?: m.group(4) ?: ""
        attrs[name] = decodeHtmlEntities(value)
    }
    return attrs
}

private fun parseHtmlTree(html: String): HtmlNode {
    val root = HtmlNode("#root")
    val stack = mutableListOf(root)
    val m = HTML_TOKEN.matcher(html)
    while (m.find()) {
        val tok = m.group()
        if (tok.startsWith("<!--") || tok.startsWith("<!")) continue
        if (tok.startsWith("<")) {
            val tm = TAG_PARSE.matcher(tok)
            if (!tm.matches()) {
                stack.last().children.add(tok)
                continue
            }
            val closing = tm.group(1) == "/"
            val tag = tm.group(2).lowercase()
            if (closing) {
                val idx = stack.indexOfLast { it.tag == tag }
                if (idx > 0) while (stack.size > idx) stack.removeAt(stack.lastIndex)
                continue
            }
            val attrSrc = tm.group(3).orEmpty()
            val node = HtmlNode(tag, parseTagAttrs(attrSrc))
            stack.last().children.add(node)
            val selfClose = tm.group(4) == "/" || attrSrc.trimEnd().endsWith("/")
            if (tag !in VOID_TAGS && !selfClose) stack.add(node)
        } else {
            stack.last().children.add(tok)
        }
    }
    return root
}

private fun escapeHtmlText(s: String): String =
    s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun serializeNode(node: HtmlNode): String = buildString {
    append("<").append(node.tag)
    for ((k, v) in node.attrs) {
        append(" ").append(k).append("=\"").append(v.replace("\"", "&quot;")).append("\"")
    }
    append(">")
    append(serializeChildren(node.children))
    if (node.tag !in VOID_TAGS) append("</").append(node.tag).append(">")
}

private fun serializeChildren(children: List<Any>): String = buildString {
    for (c in children) when (c) {
        is String -> append(escapeHtmlText(c))
        is HtmlNode -> append(serializeNode(c))
    }
}

/** Serializes flow content, putting a blank line between stacked blocks. */
private fun serializeFlow(children: List<Any>): String {
    val parts = mutableListOf<String>()
    val inline = StringBuilder()
    fun flushInline() {
        if (inline.isNotBlank()) {
            parts.add(inline.toString())
            inline.setLength(0)
        }
    }
    for (c in children) {
        when (c) {
            is String -> inline.append(escapeHtmlText(c))
            is HtmlNode -> when {
                c.tag == "br" -> inline.append("<br>")
                c.tag == "img" -> inline.append(serializeNode(c))
                c.tag in BLOCK_TAGS -> {
                    flushInline()
                    val inner = serializeFlow(c.children)
                    if (inner.isNotBlank()) parts.add(inner)
                }
                else -> inline.append(serializeNode(c))
            }
        }
    }
    flushInline()
    return parts.joinToString("<br><br>")
}

private fun parseStyle(style: String): Map<String, String> {
    if (style.isBlank()) return emptyMap()
    val out = mutableMapOf<String, String>()
    for (decl in style.split(";")) {
        val idx = decl.indexOf(":")
        if (idx > 0) out[decl.substring(0, idx).trim().lowercase()] = decl.substring(idx + 1).trim()
    }
    return out
}

private fun alignOf(node: HtmlNode): TextAlign {
    val value = (parseStyle(node.attr("style"))["text-align"] ?: node.attr("align"))
        .trim().lowercase()
    return when (value) {
        "center" -> TextAlign.Center
        "right", "end" -> TextAlign.Right
        "justify", "both" -> TextAlign.Justify
        else -> TextAlign.Start
    }
}

/**
 * Parses WYSIWYG HTML into structured blocks.
 */
object HtmlArticleParser {

    fun parse(html: String): List<HtmlBlock> {
        if (html.isBlank()) return emptyList()
        val root = parseHtmlTree(html)
        val blocks = mutableListOf<HtmlBlock>()
        walkChildren(root.children, blocks)
        if (blocks.isEmpty()) {
            val text = decodeHtmlEntities(root.textContent())
            for (p in text.split(Regex("\\n\\n+"))) {
                val trimmed = p.trim()
                if (trimmed.isNotBlank()) blocks.add(HtmlBlock.Paragraph(escapeHtmlText(trimmed)))
            }
        }
        return blocks
    }

    private fun walkChildren(children: List<Any>, out: MutableList<HtmlBlock>) {
        val inline = StringBuilder()
        fun flushInline() {
            val html = inline.toString()
            inline.setLength(0)
            if (cleanInlineHtml(html).isNotBlank()) out.add(HtmlBlock.Paragraph(html.trim()))
        }
        for (child in children) {
            when (child) {
                is String -> inline.append(escapeHtmlText(child))
                is HtmlNode -> when (child.tag) {
                    "script", "style", "head", "noscript", "template", "title", "meta", "link" -> Unit
                    "img" -> { flushInline(); addImage(child, out) }
                    "iframe" -> { flushInline(); addIframe(child, out) }
                    "video" -> { flushInline(); addVideoFile(child, out) }
                    "br" -> inline.append("<br>")
                    "hr" -> { flushInline(); out.add(HtmlBlock.Divider) }
                    "pre" -> {
                        flushInline()
                        val code = decodeHtmlEntities(child.textContent()).trim('\n')
                        if (code.isNotBlank()) out.add(HtmlBlock.CodeBlock(code))
                    }
                    "table" -> { flushInline(); addTable(child, out) }
                    "figure" -> { flushInline(); addFigure(child, out) }
                    "ul", "ol" -> { flushInline(); addList(child, out, level = 0) }
                    "li" -> { flushInline(); addListItem(child, null, 0, out) }
                    "blockquote" -> {
                        flushInline()
                        val inner = serializeFlow(child.children)
                        if (cleanInlineHtml(inner).isNotBlank()) out.add(HtmlBlock.Blockquote(inner))
                    }
                    "h1", "h2", "h3", "h4", "h5", "h6" -> {
                        flushInline()
                        val inner = serializeChildren(child.children)
                        if (cleanInlineHtml(inner).isNotBlank()) {
                            out.add(HtmlBlock.Heading(child.tag[1].digitToInt(), inner))
                        }
                    }
                    "figcaption" -> {
                        flushInline()
                        val inner = serializeChildren(child.children)
                        if (cleanInlineHtml(inner).isNotBlank()) out.add(HtmlBlock.Caption(inner))
                    }
                    "math" -> { flushInline(); addMath(child, out) }
                    "p", "div", "section", "article", "main", "header", "footer", "details",
                    "summary", "form", "fieldset", "address", "nav", "aside", "html", "body" -> {
                        when {
                            child.hasClass("visual-weaver-video-wrap") -> {
                                flushInline(); addVideoFromWrap(child, out)
                            }
                            child.hasBlockDescendant() -> {
                                flushInline(); walkChildren(child.children, out)
                            }
                            else -> { flushInline(); addParagraph(child, out) }
                        }
                    }
                    else -> {
                        if (child.tag in BLOCK_TAGS || child.hasBlockDescendant()) {
                            flushInline(); walkChildren(child.children, out)
                        } else {
                            inline.append(serializeNode(child))
                        }
                    }
                }
            }
        }
        flushInline()
    }

    /** A paragraph-like block, splitting out any images/embeds inside it. */
    private fun addParagraph(node: HtmlNode, out: MutableList<HtmlBlock>) {
        val align = alignOf(node)
        val inline = StringBuilder()
        fun flushInline() {
            val html = inline.toString()
            inline.setLength(0)
            if (cleanInlineHtml(html).isNotBlank()) {
                out.add(HtmlBlock.Paragraph(html.trim(), align))
            }
        }
        for (c in node.children) {
            when (c) {
                is String -> inline.append(escapeHtmlText(c))
                is HtmlNode -> when (c.tag) {
                    "img" -> { flushInline(); addImage(c, out) }
                    "iframe" -> { flushInline(); addIframe(c, out) }
                    "video" -> { flushInline(); addVideoFile(c, out) }
                    "br" -> inline.append("<br>")
                    "script", "style" -> Unit
                    else -> inline.append(serializeNode(c))
                }
            }
        }
        flushInline()
    }

    private fun addImage(node: HtmlNode, out: MutableList<HtmlBlock>) {
        val src = node.attr("src").trim()
        if (src.isNotBlank()) out.add(HtmlBlock.Image(url = src, alt = node.attr("alt")))
    }

    private fun addIframe(node: HtmlNode, out: MutableList<HtmlBlock>) {
        val src = node.attr("src").trim()
        if (src.startsWith("http://") || src.startsWith("https://")) {
            out.add(HtmlBlock.VideoEmbed(url = src, isFile = false))
        }
    }

    private fun addVideoFile(node: HtmlNode, out: MutableList<HtmlBlock>) {
        val src = node.attr("src").ifBlank { node.findDescendant("source")?.attr("src").orEmpty() }.trim()
        if (src.isNotBlank()) out.add(HtmlBlock.VideoEmbed(url = src, isFile = true))
    }

    private fun addVideoFromWrap(wrap: HtmlNode, out: MutableList<HtmlBlock>) {
        val iframe = wrap.findDescendant("iframe")
        val video = wrap.findDescendant("video")
        when {
            iframe != null -> addIframe(iframe, out)
            video != null -> addVideoFile(video, out)
        }
    }

    private fun addFigure(node: HtmlNode, out: MutableList<HtmlBlock>) {
        val iframe = node.findDescendant("iframe")
        val video = node.findDescendant("video")
        val img = node.findDescendant("img")
        when {
            iframe != null -> addIframe(iframe, out)
            video != null -> addVideoFile(video, out)
            img != null -> addImage(img, out)
        }
        val caption = node.findDescendant("figcaption")
        if (caption != null) {
            val inner = serializeChildren(caption.children)
            if (cleanInlineHtml(inner).isNotBlank()) out.add(HtmlBlock.Caption(inner))
        }
    }

    private fun addList(node: HtmlNode, out: MutableList<HtmlBlock>, level: Int) {
        val ordered = node.tag == "ol"
        var nextNumber = 1
        for (c in node.children) {
            if (c is HtmlNode && c.tag == "li") {
                val number = if (ordered) {
                    val value = c.attr("value").toIntOrNull()?.takeIf { it > 0 }
                    val resolved = value ?: nextNumber
                    nextNumber = resolved + 1
                    resolved
                } else {
                    null
                }
                addListItem(c, number, level, out)
            }
        }
    }

    private fun addListItem(
        li: HtmlNode,
        number: Int?,
        level: Int,
        out: MutableList<HtmlBlock>
    ) {
        val own = li.children.filter { it !is HtmlNode || (it.tag != "ul" && it.tag != "ol") }
        val html = serializeFlow(own)
        if (cleanInlineHtml(html).isNotBlank()) {
            out.add(HtmlBlock.ListItem(number = number, text = html, level = level))
        }
        for (c in li.children) {
            if (c is HtmlNode && (c.tag == "ul" || c.tag == "ol")) addList(c, out, level + 1)
        }
    }

    private fun addTable(node: HtmlNode, out: MutableList<HtmlBlock>) {
        val captionNode = node.children.filterIsInstance<HtmlNode>().firstOrNull { it.tag == "caption" }
        if (captionNode != null) {
            val inner = serializeChildren(captionNode.children)
            if (cleanInlineHtml(inner).isNotBlank()) out.add(HtmlBlock.Caption(inner))
        }
        val rowNodes = mutableListOf<Pair<HtmlNode, Boolean>>()
        fun collect(parent: HtmlNode, inThead: Boolean) {
            for (c in parent.children) {
                if (c !is HtmlNode) continue
                when (c.tag) {
                    "tr" -> rowNodes.add(c to inThead)
                    "thead" -> collect(c, true)
                    "tbody", "tfoot" -> collect(c, inThead)
                    "table" -> Unit // a nested table stays inside its cell
                    else -> Unit
                }
            }
        }
        collect(node, false)
        val rows = rowNodes.mapNotNull { (tr, inThead) ->
            val cells = tr.children.filterIsInstance<HtmlNode>()
                .filter { it.tag == "th" || it.tag == "td" }
            if (cells.isEmpty()) null else cells.map { cell ->
                TableCell(
                    html = serializeFlow(cell.children),
                    header = cell.tag == "th" || inThead,
                    colspan = cell.attr("colspan").toIntOrNull()?.coerceIn(1, 12) ?: 1,
                    align = alignOf(cell)
                )
            }
        }.filter { row ->
            row.any { cleanInlineHtml(it.html).isNotBlank() || it.html.contains("<img") }
        }
        if (rows.isEmpty()) return
        val headerRows = rows.takeWhile { row -> row.all { it.header } }.size
        out.add(HtmlBlock.Table(rows = rows, headerRows = headerRows))
    }

    private fun addMath(node: HtmlNode, out: MutableList<HtmlBlock>) {
        fun findAnnotation(n: HtmlNode): HtmlNode? {
            for (c in n.children) {
                if (c is HtmlNode) {
                    if (c.tag == "annotation" && c.attr("encoding").contains("tex")) return c
                    findAnnotation(c)?.let { return it }
                }
            }
            return null
        }
        val tex = findAnnotation(node)?.textContent()?.trim()
            ?.ifBlank { null }
            ?: decodeHtmlEntities(node.textContent()).trim()
        if (tex.isNotBlank()) {
            // No math typesetter on device: keep the formula readable as code.
            out.add(HtmlBlock.Paragraph("<code>${escapeHtmlText(tex)}</code>"))
        }
    }

    fun cleanInlineHtml(html: String): String = html
        .replace(Regex("(?s)<[^>]+>"), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("\\s+"), " ")
        .trim()
}

// ---------------------------------------------------------------------------
// HTML entities
// ---------------------------------------------------------------------------

private val NAMED_ENTITIES = mapOf(
    "nbsp" to "\u00A0", "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'",
    "hellip" to "\u2026", "mdash" to "\u2014", "ndash" to "\u2013",
    "lsquo" to "\u2018", "rsquo" to "\u2019", "ldquo" to "\u201C", "rdquo" to "\u201D",
    "copy" to "\u00A9", "reg" to "\u00AE", "trade" to "\u2122", "deg" to "\u00B0",
    "middot" to "\u00B7", "laquo" to "\u00AB", "raquo" to "\u00BB", "bull" to "\u2022",
    "dagger" to "\u2020", "Dagger" to "\u2021", "permil" to "\u2030",
    "prime" to "\u2032", "Prime" to "\u2033", "euro" to "\u20AC", "pound" to "\u00A3",
    "yen" to "\u00A5", "cent" to "\u00A2", "sect" to "\u00A7", "para" to "\u00B6",
    "micro" to "\u00B5", "times" to "\u00D7", "divide" to "\u00F7", "minus" to "\u2212",
    "plusmn" to "\u00B1", "frac12" to "\u00BD", "frac14" to "\u00BC", "frac34" to "\u00BE",
    "sup1" to "\u00B9", "sup2" to "\u00B2", "sup3" to "\u00B3", "ordm" to "\u00BA",
    "ordf" to "\u00AA", "iexcl" to "\u00A1", "iquest" to "\u00BF", "szlig" to "\u00DF",
    "alpha" to "\u03B1", "beta" to "\u03B2", "gamma" to "\u03B3", "delta" to "\u03B4",
    "pi" to "\u03C0", "sigma" to "\u03C3", "omega" to "\u03C9",
    "infin" to "\u221E", "ne" to "\u2260", "le" to "\u2264", "ge" to "\u2265",
    "larr" to "\u2190", "uarr" to "\u2191", "rarr" to "\u2192", "darr" to "\u2193",
    "harr" to "\u2194", "check" to "\u2713", "cross" to "\u2717", "star" to "\u2605"
)

private val ENTITY_PATTERN = Pattern.compile("&(#\\d+|#[xX][0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);")

private fun decodeHtmlEntities(s: String): String {
    if (!s.contains("&")) return s
    val m = ENTITY_PATTERN.matcher(s)
    val sb = StringBuffer()
    while (m.find()) {
        val body = m.group(1)
        val replacement: String? = when {
            body.startsWith("#x") || body.startsWith("#X") ->
                body.substring(2).toIntOrNull(16)?.let { if (it in 0..0x10FFFF) String(Character.toChars(it)) else null }
            body.startsWith("#") ->
                body.substring(1).toIntOrNull()?.let { if (it in 0..0x10FFFF) String(Character.toChars(it)) else null }
            else -> NAMED_ENTITIES[body]
        }
        m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(replacement ?: m.group()))
    }
    m.appendTail(sb)
    return sb.toString()
}

// ---------------------------------------------------------------------------
// Inline styles: a small stack-based builder, so nested formatting
// (<b><i>…</i></b>, colours, superscript citation markers) survives.
// ---------------------------------------------------------------------------

private fun parseCssColor(raw: String): Color? {
    val v = raw.trim().lowercase()
    if (v.isEmpty()) return null
    if (v.startsWith("#")) {
        val hex = v.substring(1).filter { it in '0'..'9' || it in 'a'..'f' }
        return try {
            when (hex.length) {
                3 -> Color(
                    red = hex[0].toString().repeat(2).toInt(16),
                    green = hex[1].toString().repeat(2).toInt(16),
                    blue = hex[2].toString().repeat(2).toInt(16)
                )
                6 -> Color(
                    red = hex.substring(0, 2).toInt(16),
                    green = hex.substring(2, 4).toInt(16),
                    blue = hex.substring(4, 6).toInt(16)
                )
                8 -> Color( // CSS #RRGGBBAA
                    red = hex.substring(0, 2).toInt(16),
                    green = hex.substring(2, 4).toInt(16),
                    blue = hex.substring(4, 6).toInt(16),
                    alpha = hex.substring(6, 8).toInt(16)
                )
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }
    if (v.startsWith("rgb")) {
        val parts = v.substringAfter("(").substringBefore(")").split(",").map { it.trim() }
        if (parts.size < 3) return null
        val rgb = parts.take(3).mapNotNull { p ->
            if (p.endsWith("%")) p.dropLast(1).toFloatOrNull()?.let { (it * 255f / 100f).toInt() }
            else p.toFloatOrNull()?.toInt()
        }
        if (rgb.size != 3) return null
        val alpha = parts.getOrNull(3)?.let { a ->
            if (a.endsWith("%")) a.dropLast(1).toFloatOrNull()?.let { it / 100f } else a.toFloatOrNull()
        } ?: 1f
        return Color(red = rgb[0], green = rgb[1], blue = rgb[2], alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt())
    }
    return NAMED_COLORS[v]
}

private val NAMED_COLORS = mapOf(
    "black" to Color.Black, "white" to Color.White, "red" to Color(0xFFFF0000),
    "green" to Color(0xFF008000), "blue" to Color(0xFF0000FF), "yellow" to Color(0xFFFFFF00),
    "orange" to Color(0xFFFFA500), "purple" to Color(0xFF800080), "pink" to Color(0xFFFFC0CB),
    "gray" to Color(0xFF808080), "grey" to Color(0xFF808080), "brown" to Color(0xFFA52A2A),
    "cyan" to Color(0xFF00FFFF), "aqua" to Color(0xFF00FFFF), "magenta" to Color(0xFFFF00FF),
    "fuchsia" to Color(0xFFFF00FF), "lime" to Color(0xFF00FF00), "navy" to Color(0xFF000080),
    "teal" to Color(0xFF008080), "maroon" to Color(0xFF800000), "olive" to Color(0xFF808000),
    "silver" to Color(0xFFC0C0C0), "gold" to Color(0xFFFFD700), "transparent" to Color.Transparent
)

private fun parseCssFontSizeSp(raw: String): Float? {
    val v = raw.trim().lowercase()
    return when (v) {
        "xx-small" -> 10f
        "x-small" -> 11f
        "small" -> 13f
        "medium" -> 16f
        "large" -> 19f
        "x-large" -> 23f
        "xx-large" -> 28f
        else -> {
            val number = v.takeWhile { it in '0'..'9' || it == '.' }.toFloatOrNull() ?: return null
            val sp = when {
                v.endsWith("px") -> number * 0.62f
                v.endsWith("pt") -> number * 1.15f
                v.endsWith("rem") -> number * 16f
                v.endsWith("em") -> number * 16f
                v.endsWith("%") -> number / 100f * 16f
                else -> number
            }
            minOf(sp, 40f).coerceAtLeast(8f)
        }
    }
}

/** Builds the span delta described by a `style="…"` attribute, if any. */
private fun styleForSpan(style: Map<String, String>): SpanStyle? {
    var color: Color? = null
    var background: Color? = null
    var weight: FontWeight? = null
    var italic: FontStyle? = null
    var decoration: TextDecoration? = null
    var fontSize: Float? = null
    style["color"]?.let { parseCssColor(it)?.let { c -> color = c } }
    (style["background-color"] ?: style["background"])?.let { raw ->
        parseCssColor(raw.split(" ").firstOrNull().orEmpty())?.let { c -> background = c }
    }
    when (style["font-weight"]?.trim()?.lowercase()) {
        "bold", "bolder", "600", "700", "800", "900" -> weight = FontWeight.Bold
        "500" -> weight = FontWeight.Medium
        "normal", "400" -> weight = FontWeight.Normal
    }
    val fontStyle = style["font-style"]?.trim()?.lowercase()
    if (fontStyle == "italic" || fontStyle == "oblique") italic = FontStyle.Italic
    val deco = (style["text-decoration"] ?: style["text-decoration-line"]).orEmpty().lowercase()
    decoration = when {
        deco.contains("underline") && deco.contains("line-through") ->
            TextDecoration.Underline + TextDecoration.LineThrough
        deco.contains("underline") -> TextDecoration.Underline
        deco.contains("line-through") -> TextDecoration.LineThrough
        else -> null
    }
    style["font-size"]?.let { parseCssFontSizeSp(it)?.let { s -> fontSize = s } }
    return if (
        color == null && background == null && weight == null &&
        italic == null && decoration == null && fontSize == null
    ) {
        null
    } else {
        SpanStyle(
            color = color ?: Color.Unspecified,
            background = background ?: Color.Unspecified,
            fontWeight = weight,
            fontStyle = italic,
            fontSize = fontSize?.let { textSize(it) } ?: TextUnit.Unspecified,
            textDecoration = decoration
        )
    }
}

/** Builds the span delta described by a legacy `<font>` tag's attributes. */
private fun styleForFont(attrs: Map<String, String>): SpanStyle? {
    val color = attrs["color"]?.let { parseCssColor(it) }
    val sizeSp = attrs["size"]?.toIntOrNull()?.let { size ->
        listOf(10f, 12f, 14f, 16f, 19f, 23f, 28f).getOrElse(size - 1) { 16f }
    }
    return if (color == null && sizeSp == null) null else SpanStyle(
        color = color ?: Color.Unspecified,
        fontSize = sizeSp?.let { textSize(it) } ?: TextUnit.Unspecified
    )
}

private class InlineFrame(
    val tag: String,
    val style: SpanStyle?,
    val start: Int,
    var linkHref: String? = null,
    val skipText: Boolean = false
)

/**
 * Builds an AnnotatedString from HTML inline tags (bold, italic, links,
 * colours, superscript citations, …), keeping nested formatting intact.
 */
fun buildHtmlAnnotatedString(
    html: String,
    accentColor: Color,
    textColor: Color,
    fontFamily: FontFamily = MekholiFont
): Pair<AnnotatedString, List<Pair<IntRange, String>>> {
    val links = mutableListOf<Pair<IntRange, String>>()
    val builder = AnnotatedString.Builder()
    val frames = mutableListOf<InlineFrame>()

    fun skipActive() = frames.any { it.skipText }

    fun closeFrame(frame: InlineFrame) {
        val end = builder.length
        if (end <= frame.start) return
        val href = frame.linkHref
        if (href != null) {
            // Internal anchors (Visual Weaver citation markers point at the
            // references list) stay plain text markers: a Url link to "#…"
            // would just fail to open anything useful in the app.
            val internal = href.startsWith("#")
            val linkStyle = if (internal) {
                SpanStyle(color = accentColor, fontWeight = FontWeight.SemiBold)
            } else {
                SpanStyle(
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline
                )
            }
            builder.addStyle(linkStyle, frame.start, end)
            if (internal) {
                builder.addStringAnnotation("ANCHOR", href, frame.start, end)
            } else {
                builder.addStringAnnotation("URL", href, frame.start, end)
                val linkAnnotation = LinkAnnotation.Url(
                    url = href,
                    styles = TextLinkStyles(style = linkStyle)
                )
                builder.addLink(linkAnnotation, frame.start, end)
                links.add(IntRange(frame.start, end) to href)
            }
        } else if (frame.style != null) {
            builder.addStyle(frame.style, frame.start, end)
        }
    }

    fun popTo(tag: String) {
        val idx = frames.indexOfLast { it.tag == tag }
        if (idx < 0) return
        while (frames.size > idx) closeFrame(frames.removeAt(frames.lastIndex))
    }

    fun push(tag: String, style: SpanStyle? = null, href: String? = null, skip: Boolean = false) {
        frames.add(InlineFrame(tag, style, builder.length, href, skip))
    }

    val tokenPattern = Pattern.compile("(?s)<(/?)([a-zA-Z][a-zA-Z0-9]*)([^>]*)>|([^<]+)")
    val m = tokenPattern.matcher(html)
    while (m.find()) {
        val text = m.group(4)
        if (text != null) {
            if (skipActive()) continue
            var decoded = decodeHtmlEntities(text).replace(Regex("\\s+"), " ")
            if (builder.length == 0) decoded = decoded.trimStart(' ')
            if (decoded.isNotEmpty()) builder.append(decoded)
            continue
        }
        val closing = m.group(1) == "/"
        val tag = m.group(2).lowercase()
        if (closing) {
            popTo(tag)
            continue
        }
        when (tag) {
            "br" -> if (!skipActive()) builder.append("\n")
            "img" -> Unit // the block walker owns images; inline ones drop out
            "b", "strong" -> push(tag, SpanStyle(fontWeight = FontWeight.Bold))
            "i", "em", "cite" -> push(tag, SpanStyle(fontStyle = FontStyle.Italic))
            "u" -> push(tag, SpanStyle(textDecoration = TextDecoration.Underline))
            "s", "strike", "del" -> push(tag, SpanStyle(textDecoration = TextDecoration.LineThrough))
            "code", "kbd", "samp" -> push(
                tag,
                SpanStyle(background = accentColor.copy(alpha = 0.12f), fontWeight = FontWeight.Medium)
            )
            "sup" -> push(tag, SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = textSize(11)))
            "sub" -> push(tag, SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = textSize(11)))
            "small" -> push(tag, SpanStyle(fontSize = textSize(12)))
            "big" -> push(tag, SpanStyle(fontSize = textSize(20)))
            "mark" -> push(tag, SpanStyle(background = accentColor.copy(alpha = 0.30f)))
            "span" -> {
                val attrs = parseTagAttrs(m.group(3).orEmpty())
                push(tag, styleForSpan(parseStyle(attrs["style"].orEmpty())))
            }
            "font" -> push(tag, styleForFont(parseTagAttrs(m.group(3).orEmpty())))
            "a" -> {
                val attrs = parseTagAttrs(m.group(3).orEmpty())
                val href = attrs["href"].orEmpty().trim()
                val classes = attrs["class"].orEmpty().split(Regex("\\s+"))
                when {
                    // The "⚓︎" backlinks in the references list: drop them.
                    "visual-weaver-reference-backlink" in classes -> push(tag, skip = true)
                    href.isNotEmpty() -> push(tag, href = href)
                    else -> push(tag)
                }
            }
            else -> push(tag) // transparent frame: keeps nesting balanced
        }
        if (m.group(3).orEmpty().trimEnd().endsWith("/") && tag != "br" && tag != "img") {
            popTo(tag)
        }
    }
    while (frames.isNotEmpty()) closeFrame(frames.removeAt(frames.lastIndex))

    return builder.toAnnotatedString() to links
}


/**
 * Triggers a subtle tactile vibration for long-press on links/images.
 */
fun triggerTactileVibration(context: android.content.Context) {
    try {
        val vibrator = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? Vibrator
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(35)
            }
        }
    } catch (_: Exception) { }
}

/**
 * Rich WYSIWYG HTML Article Body Renderer with 100% width images,
 * interactive zoom modal dialog, clickable styled links, blockquotes, headings, and lists.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RichHtmlArticleBody(
    html: String,
    fontSizeSp: Float,
    lineSpacingMultiplier: Float,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val tokens = LocalEditorialTokens.current

    var enlargedImageUrl by remember { mutableStateOf<String?>(null) }
    val blocks = remember(html) { HtmlArticleParser.parse(html) }

    if (blocks.isEmpty()) {
        Text(
            text = t("এই প্রবন্ধে কোনো বিষয়বস্তু পাওয়া যায়নি।"),
            fontFamily = LocalAppFont.current,
            fontSize = fontSizeSp.sp,
            color = tokens.inkMuted,
            modifier = modifier.padding(vertical = 16.dp)
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is HtmlBlock.Heading -> {
                    val headingScale = when (block.level) {
                        1 -> 1.45f
                        2 -> 1.30f
                        3 -> 1.18f
                        else -> 1.10f
                    }
                    val (annotated, _) = buildHtmlAnnotatedString(
                        html = block.text,
                        accentColor = tokens.accent,
                        textColor = MaterialTheme.colorScheme.onSurface,
                    fontFamily = LocalAppFont.current
                    )
                    Text(
                        text = annotated,
                        fontFamily = LocalAppFont.current,
                        fontWeight = FontWeight.Bold,
                        fontSize = (fontSizeSp * headingScale).sp,
                        lineHeight = ((fontSizeSp * headingScale) * 1.35f).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp)
                    )
                }

                is HtmlBlock.Blockquote -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.accentSoft.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Left accent quotation bar
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(tokens.accent)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.FormatQuote,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                val (annotated, _) = buildHtmlAnnotatedString(
                                    html = block.text,
                                    accentColor = tokens.accent,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                fontFamily = LocalAppFont.current
                                )
                                Text(
                                    text = annotated,
                                    fontFamily = LocalAppFont.current,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = (fontSizeSp * 1.02f).sp,
                                    lineHeight = ((fontSizeSp * 1.02f) * lineSpacingMultiplier).sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                is HtmlBlock.ListItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (8 + block.level * 16).dp, end = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        val bulletText = if (block.number != null) "${block.number}." else "•"
                        Text(
                            text = bulletText,
                            fontFamily = LocalAppFont.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = fontSizeSp.sp,
                            color = tokens.accent,
                            modifier = Modifier.width(24.dp)
                        )
                        val (annotated, links) = buildHtmlAnnotatedString(
                            html = block.text,
                            accentColor = tokens.accent,
                            textColor = MaterialTheme.colorScheme.onSurface,
                        fontFamily = LocalAppFont.current
                        )
                        ClickableHtmlText(
                            annotatedString = annotated,
                            fontSizeSp = fontSizeSp,
                            lineSpacingMultiplier = lineSpacingMultiplier,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is HtmlBlock.Image -> {
                    // Images initially have 100% width and open enlargement modal on click
                    FullWidthArticleImage(
                        url = block.url,
                        alt = block.alt,
                        onClick = { enlargedImageUrl = block.url },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            triggerTactileVibration(context)
                        }
                    )
                }

                is HtmlBlock.CodeBlock -> {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.surfaceSunken,
                        border = BorderStroke(1.dp, tokens.rule),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = block.code,
                            fontSize = (fontSizeSp * 0.9f).sp,
                            lineHeight = ((fontSizeSp * 0.9f) * 1.4f).sp,
                            color = tokens.inkSoft,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                is HtmlBlock.Divider -> {
                    Hairline(modifier = Modifier.padding(vertical = 8.dp))
                }

                is HtmlBlock.Table -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, tokens.rule, RoundedCornerShape(8.dp))
                    ) {
                        block.rows.forEachIndexed { rowIndex, row ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                row.forEach { cell ->
                                    val (annotated, _) = buildHtmlAnnotatedString(
                                        html = cell.html,
                                        accentColor = tokens.accent,
                                        textColor = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = LocalAppFont.current
                                    )
                                    val isHeader = cell.header || rowIndex < block.headerRows
                                    Text(
                                        text = annotated,
                                        fontFamily = LocalAppFont.current,
                                        fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = (fontSizeSp * 0.92f).sp,
                                        lineHeight = ((fontSizeSp * 0.92f) * lineSpacingMultiplier).sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = cell.align,
                                        modifier = Modifier
                                            .weight(cell.colspan.toFloat())
                                            .background(if (isHeader) tokens.surfaceSunken else Color.Transparent)
                                            .border(0.5.dp, tokens.rule.copy(alpha = 0.6f))
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                is HtmlBlock.Caption -> {
                    val (annotated, _) = buildHtmlAnnotatedString(
                        html = block.text,
                        accentColor = tokens.accent,
                        textColor = MaterialTheme.colorScheme.onSurface,
                    fontFamily = LocalAppFont.current
                    )
                    Text(
                        text = annotated,
                        fontFamily = LocalAppFont.current,
                        fontSize = (fontSizeSp * 0.85f).sp,
                        lineHeight = ((fontSizeSp * 0.85f) * lineSpacingMultiplier).sp,
                        color = tokens.inkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                    )
                }

                is HtmlBlock.VideoEmbed -> {
                    var playing by remember(block.url) { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                            .clickable(enabled = !playing) {
                                if (block.isFile) onOpenLink(block.url) else playing = true
                            }
                    ) {
                        if (playing && !block.isFile) {
                            SocialEmbedPlayer(
                                url = block.url,
                                modifier = Modifier.fillMaxSize(),
                                autoplay = true
                            )
                        } else {
                            val ytId = remember(block.url) {
                                Regex("(?:v=|/shorts/|/embed/|/live/|youtu\\.be/)([A-Za-z0-9_-]{11})")
                                    .find(block.url)?.groupValues?.getOrNull(1)
                            }
                            if (ytId != null && !block.isFile) {
                                SubcomposeAsyncImage(
                                    model = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                                    contentDescription = t("ভিডিও"),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    loading = { Box(Modifier.fillMaxSize().background(tokens.surfaceSunken)) },
                                    error = { Box(Modifier.fillMaxSize().background(tokens.surfaceSunken)) }
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.6f),
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Box(
                                    modifier = Modifier.size(56.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = t("ভিডিও"),
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                is HtmlBlock.Paragraph -> {
                    val (annotated, _) = buildHtmlAnnotatedString(
                        html = block.text,
                        accentColor = tokens.accent,
                        textColor = MaterialTheme.colorScheme.onSurface,
                    fontFamily = LocalAppFont.current
                    )
                    ClickableHtmlText(
                        annotatedString = annotated,
                        fontSizeSp = fontSizeSp,
                        lineSpacingMultiplier = lineSpacingMultiplier,
                        textAlign = block.align,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // Modal dialog to enlarge image when tapped
    enlargedImageUrl?.let { imageUrl ->
        ImageEnlargeModal(
            imageUrl = imageUrl,
            onDismiss = { enlargedImageUrl = null }
        )
    }
}

/**
 * 100% width responsive image with smooth loading indicator and tap to enlarge overlay badge.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullWidthArticleImage(
    url: String,
    alt: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEditorialTokens.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tokens.rule.copy(alpha = 0.5f)),
        color = tokens.surfaceSunken,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomEnd
        ) {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = alt.ifBlank { tNow("প্রবন্ধের ছবি") },
                contentScale = ContentScale.FillWidth,
                loading = {
                    ShimmerPlaceholder(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    )
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .background(tokens.surfaceSunken),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = t("ছবি লোড করা যায়নি"),
                            fontFamily = LocalAppFont.current,
                            fontSize = textSize(13),
                            lineHeight = leading(13),
                            color = tokens.inkMuted
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
            )

            // Zoom affordance badge in bottom right corner (only Plus icon)
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier.padding(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = t("বড় করে দেখুন"),
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

/**
 * HTML Text component supporting rich text and links with fluid vertical scrolling.
 */
@Composable
private fun ClickableHtmlText(
    annotatedString: AnnotatedString,
    fontSizeSp: Float,
    lineSpacingMultiplier: Float,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start
) {
    Text(
        text = annotatedString,
        fontFamily = LocalAppFont.current,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp * lineSpacingMultiplier).sp,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = textAlign,
        modifier = modifier
    )
}

/**
 * Fullscreen Interactive Image Enlargement Modal Dialog with Pinch-to-Zoom & Pan.
 */
@Composable
fun ImageEnlargeModal(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
        ) {
            // Interactive Zoomable Image
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 4f)
                            if (scale > 1f) {
                                offset = Offset(
                                    x = offset.x + pan.x,
                                    y = offset.y + pan.y
                                )
                            } else {
                                offset = Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = imageUrl,
                    contentDescription = t("পূর্ণ আকারের ছবি"),
                    contentScale = ContentScale.Fit,
                    loading = {
                        ShimmerPlaceholder(modifier = Modifier.size(60.dp))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }

            // Top action buttons bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = t("বন্ধ করুন"),
                        tint = Color.White
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Open in browser
                    IconButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(imageUrl)))
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInBrowser,
                            contentDescription = t("ব্রাউজারে খুলুন"),
                            tint = Color.White
                        )
                    }

                    // Share button
                    IconButton(
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, imageUrl)
                            }
                            context.startActivity(Intent.createChooser(send, tNow("ছবি শেয়ার করুন")))
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = t("শেয়ার"),
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom zoom hint banner
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = if (scale > 1.05f) t("জুম রিসেট করতে ট্যাপ করুন") else t("জুম করতে দুই আঙুল ব্যবহার করুন"),
                    fontFamily = LocalAppFont.current,
                    fontSize = textSize(12.5),
                    lineHeight = leading(12.5),
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier
                        .clickable {
                            scale = 1f
                            offset = Offset.Zero
                        }
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }
    }
}
