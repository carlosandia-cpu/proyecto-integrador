package pe.tecsup.smartia.ui.compose

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

// Formato local, no modifica el contenido almacenado ni añade dependencias.
internal fun readableMath(text: String): String {
    val commands = mapOf("times" to "×", "cdot" to "·", "div" to "÷", "leq" to "≤", "le" to "≤",
        "geq" to "≥", "ge" to "≥", "neq" to "≠", "pm" to "±", "pi" to "π", "infty" to "∞",
        "alpha" to "α", "beta" to "β", "theta" to "θ", "approx" to "≈")
    fun convert(raw: String): String {
        val powers = mapOf('0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴', '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹', '-' to '⁻', '+' to '⁺')
        return raw.replace(Regex("""\\(?:dfrac|tfrac|frac)\s*\{([^{}]+)\}\s*\{([^{}]+)\}""")) { "(${it.groupValues[1]}) / (${it.groupValues[2]})" }
            .replace(Regex("""\\sqrt\s*\{([^{}]+)\}""")) { "√(${it.groupValues[1]})" }
            .replace(Regex("""\\([A-Za-z]+)""")) { commands[it.groupValues[1]] ?: it.value }
            .replace(Regex("""\^\{([+\-0-9]+)\}|\^([0-9])""")) { m ->
                val n = m.groups[1]?.value ?: m.groupValues[2]
                n.map { powers[it] ?: it }.joinToString("")
            }.replace("\\%", "%")
    }
    val explicit = Regex("""\\\(([\s\S]*?)\\\)|\\\[([\s\S]*?)\\\]|[$][$]([\s\S]*?)[$][$]""")
    var result = explicit.replace(text) { m -> convert(m.groups[1]?.value ?: m.groups[2]?.value ?: m.groupValues[3]) }
    // Reconoce expresiones sencillas que Gemini encierra entre dólares, sin borrar importes monetarios.
    result = Regex("""(?<!\$)[$]([^$\r\n]+)[$](?![$0-9])""").replace(result) { m ->
        val raw = m.groupValues[1].trim()
        val numericExpression = raw.matches(Regex("""[0-9A-Za-z+−\-*/×÷=().,^{}<>≤≥≠%\s]+""")) &&
            (raw.any { it.isDigit() } || raw.matches(Regex("""[A-Za-z]"""))) &&
            (raw.matches(Regex("""[+−\-]?[0-9]+(?:[.,][0-9]+)?""")) ||
             raw.matches(Regex("""[A-Za-z]""")) ||
             (raw.any { it in "+−-*/×÷=^<>≤≥≠" } && !Regex("""[A-Za-z]{2,}""").containsMatchIn(raw)))
        if (raw.contains('\\') || numericExpression) convert(raw) else m.value
    }
    return result
}

private val inlinePattern = Regex("""\*\*([^*\n]+)\*\*|__([^_\n]+)__|(?<!\*)\*(?!\s)([^*\n]+?)(?<!\s)\*(?!\*)|`([^`\n]+)`""")
internal fun academicText(text: String) = buildAnnotatedString {
    val lines = readableMath(text).split('\n')
    for ((i, original) in lines.withIndex()) {
        if (i > 0) append('\n')
        val header = Regex("""^\s*#{1,6}\s+(.+)$""").matchEntire(original)
        val bullet = Regex("""^(\s*)[-*+]\s+(.+)$""").matchEntire(original)
        val line = when {
            header != null -> header.groupValues[1]
            bullet != null -> (if (bullet.groupValues[1].length >= 2) "    ◦  " else "•  ") + bullet.groupValues[2]
            original.trim().matches(Regex("""[-*_]{3,}""")) -> "────────"
            else -> original
        }
        val start = length
        var cursor = 0
        for (m in inlinePattern.findAll(line)) {
            append(line.substring(cursor, m.range.first))
            when {
                m.groups[1] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
                m.groups[2] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[2]) }
                m.groups[3] != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[3]) }
                else -> withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(m.groupValues[4]) }
            }
            cursor = m.range.last + 1
        }
        append(line.substring(cursor))
        if (header != null && length > start) addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp), start, length)
    }
}
