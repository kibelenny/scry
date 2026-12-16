package com.kibelenny.scry.share

/** The title used when a shared link comes with no usable title. */
const val DEFAULT_TITLE = "YouTube video"

private val URL = Regex(
    """(?:https?://\S+|\S*(?:youtube(?:-nocookie)?\.com|youtu\.be)\S*)""",
    RegexOption.IGNORE_CASE,
)

/** Wrappers apps put around a video's title in the share subject. */
private val SUBJECT_PATTERNS = listOf(
    Regex("""^Watch\s+["“](.+)["”]\s+on YouTube$""", RegexOption.IGNORE_CASE),
    Regex("""^(.+?)\s+[-–|]\s+YouTube(?: Music)?$""", RegexOption.IGNORE_CASE),
)

/**
 * A title for text shared to scry: [subject] (EXTRA_SUBJECT) if it holds one, else the text before
 * the link ("Omoka - Bien https://youtu.be/..."), else [DEFAULT_TITLE].
 */
fun sharedTitle(text: String?, subject: String?): String {
    subject?.let(::cleanTitle)?.let { return it }
    val before = text?.let { t -> URL.find(t)?.let { t.substring(0, it.range.first) } }
    before?.let(::cleanTitle)?.let { return it }
    return DEFAULT_TITLE
}

private fun cleanTitle(raw: String): String? {
    var title = raw.trim().trimEnd(':', '-', '–', '|', ',').trim()
    for (pattern in SUBJECT_PATTERNS) {
        pattern.matchEntire(title)?.let { title = it.groupValues[1].trim() }
    }
    if (title.length >= 2 && title.first() in "\"“" && title.last() in "\"”") title = title.substring(1, title.length - 1).trim()
    // A subject that is only a link (some apps copy the URL there) is no title.
    if (title.isEmpty() || URL.matches(title)) return null
    return title
}
