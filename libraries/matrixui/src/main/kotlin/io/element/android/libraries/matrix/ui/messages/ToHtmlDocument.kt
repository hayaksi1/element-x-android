/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.matrix.ui.messages

import io.element.android.libraries.matrix.api.permalink.PermalinkData
import io.element.android.libraries.matrix.api.permalink.PermalinkParser
import io.element.android.libraries.matrix.api.timeline.item.event.FormattedBody
import io.element.android.libraries.matrix.api.timeline.item.event.MessageFormat
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Document.OutputSettings
import org.jsoup.nodes.TextNode
import org.jsoup.safety.Safelist

/**
 * Converts the HTML string [FormattedBody.body] to a [Document] by parsing it.
 * If the message is not formatted, the format is not [MessageFormat.HTML], or nothing renderable is left once the
 * unsupported tags have been removed, we return `null` so that the plain text body is used instead.
 *
 * This will also make sure mentions are prefixed with `@`.
 *
 * @param permalinkParser the parser to use to parse the mentions.
 * @param prefix if not null, the prefix will be inserted at the beginning of the message.
 */
fun FormattedBody.toHtmlDocument(
    permalinkParser: PermalinkParser,
    prefix: String? = null,
): Document? {
    return takeIf { it.format == MessageFormat.HTML }?.body
        // Trim whitespace at the end to avoid having wrong rendering of the message.
        // We don't trim the start in case it's used as indentation.
        ?.trimEnd()
        ?.let { formattedBody ->
            val dom = if (prefix != null) {
                CustomHtmlToDomParser.document("$prefix $formattedBody")
            } else {
                CustomHtmlToDomParser.document(formattedBody)
            }

            // Prepend `@` to mentions
            fixMentions(dom, permalinkParser)

            dom.takeIf { it.text().isNotBlank() }
        }
}

private fun fixMentions(
    dom: Document,
    permalinkParser: PermalinkParser,
) {
    val links = dom.getElementsByTag("a")
    links.forEach {
        if (it.hasAttr("href")) {
            val link = permalinkParser.parse(it.attr("href"))
            if (link is PermalinkData.UserLink && !it.text().startsWith("@")) {
                it.prependText("@")
            }
        }
    }
}

/**
 * Returns this [Document] with its headings turned into bold paragraphs, so that a plain text rendering does not merge a heading with the text following it.
 */
internal fun Document.withHeadingsAsBoldParagraphs(): Document {
    if (select(HEADINGS_QUERY).isEmpty()) return this
    return clone().also { document ->
        for (heading in document.select(HEADINGS_QUERY)) {
            val bold = document.createElement("b")
            bold.appendChildren(heading.childNodes().toList())
            heading.appendChild(bold)
            heading.tagName("p")
            heading.after(TextNode("\n"))
        }
    }
}

private const val HEADINGS_QUERY = "h1, h2, h3, h4, h5, h6"

private object HtmlToDomCleaner {
    fun clean(html: String): String {
        val outputSettings = OutputSettings().prettyPrint(false).indentAmount(0)
        return Jsoup.clean(html.withSummariesAsParagraphs(), "", safeList, outputSettings)
    }

    /**
     * `summary` is not in [safeList], so its content would be merged into the text of the
     * surrounding `details`. Turn it into a paragraph, which is the closest supported tag.
     */
    private fun String.withSummariesAsParagraphs(): String {
        if (!contains("<summary", ignoreCase = true)) return this
        val document = Jsoup.parseBodyFragment(this)
        document.outputSettings().prettyPrint(false)
        val body = document.body()
        body.getElementsByTag("summary").forEach { it.tagName("p") }
        return body.html()
    }

    private val safeList = Safelist()
        .addTags(
            "a",
            "b",
            "strong",
            "i",
            "em",
            "u",
            "del",
            "s",
            "strike",
            "code",
            "ul",
            "ol",
            "li",
            "pre",
            "blockquote",
            "p",
            "br",
            "h1",
            "h2",
            "h3",
            "h4",
            "h5",
            "h6",
            // Add custom `mx-reply` tag, even if it's just to remove its contents from the plain text version of the message
            "mx-reply"
        )
        .addAttributes("a", "href", "data-mention-type", "contenteditable")
        .addAttributes("ol", "start")
        .addAttributes("code", "class")
}

/** Custom Html to DOM parser, based on the one included in the rich text editor library. */
private object CustomHtmlToDomParser {
    fun document(html: String): Document {
        return Jsoup.parse(HtmlToDomCleaner.clean(html)).also { document ->
            document.select("s, strike").forEach { it.tagName("del") }
        }
    }
}
