package lk.ac.cmb.ucsc.ugvlecompanion.security

/**
 * Sanitizes server messages before rendering in UI so tokens, credentials,
 * HTML markup, and verbose stack traces are never exposed.
 */
object SensitiveDataSanitizer {

    private val htmlTagRegex = Regex("<[^>]*>")
    private val whitespaceRegex = Regex("\\s+")
    private val tokenParamRegex = Regex("(wstoken|token|privatetoken|password)=([^&\\s]+)", RegexOption.IGNORE_CASE)

    fun sanitizeMessage(
        raw: String?,
        secretsToRedact: List<String> = emptyList(),
        maxLength: Int = 220
    ): String {
        if (raw.isNullOrBlank()) return ""
        var cleaned = raw
            .replace(htmlTagRegex, " ")
            .replace(tokenParamRegex) { match -> "${match.groupValues[1]}=[REDACTED]" }

        secretsToRedact
            .filter { it.length >= 4 }
            .forEach { secret ->
                cleaned = cleaned.replace(secret, "[REDACTED]")
            }

        cleaned = cleaned.replace(whitespaceRegex, " ").trim()
        return if (cleaned.length > maxLength) {
            cleaned.take(maxLength).trimEnd() + "…"
        } else {
            cleaned
        }
    }
}
