package pe.tecsup.smartia.ui.kairos

internal fun formatKairosReply(reply: String): CharSequence {
    val readable = reply
        .replace(Regex("""[$][$]([\s\S]+?)[$][$]|[$]([^$\r\n]+)[$]""")) { match ->
            match.groups[1]?.value ?: match.groupValues[2]
        }
        .replace(Regex("""\\times\b"""), "×")
        .replace(Regex("""\\div\b"""), "÷")

    val formatted = android.text.SpannableStringBuilder()
    var cursor = 0

    for (match in Regex("""\*\*([^*\r\n]+)\*\*""").findAll(readable)) {
        formatted.append(readable.substring(cursor, match.range.first))
        val start = formatted.length
        formatted.append(match.groupValues[1])
        formatted.setSpan(
            android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
            start,
            formatted.length,
            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        cursor = match.range.last + 1
    }

    return formatted.append(readable.substring(cursor))
}
