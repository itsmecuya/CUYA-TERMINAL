package com.example.core

/**
 * Redacts potential tokens, secrets, passwords, and API keys before writing
 * notification text, crash summaries, or activity feed entries.
 */
object EnvRedactor {

    private val sensitiveKeyPattern = Regex(
        pattern = "(?i)(token|secret|password|passwd|api[_-]?key|auth|bearer|private[_-]?key|credential)"
    )

    private val kvSecretPattern = Regex(
        pattern = """(?i)\b([A-Z0-9_]*(?:TOKEN|SECRET|PASSWORD|PASSWD|API_KEY|APIKEY|AUTH|COOKIE|PRIVATE_KEY)[A-Z0-9_]*)\s*=\s*([^\s'"]+|'[^']*'|"[^"]*")"""
    )

    private val bearerPattern = Regex(
        pattern = """(?i)(Bearer\s+)[A-Za-z0-9\-._~+/]+=*"""
    )

    fun redact(text: String): String {
        if (text.isBlank()) return text
        return text
            .replace(kvSecretPattern) { match -> "${match.groupValues[1]}=***REDACTED***" }
            .replace(bearerPattern) { match -> "${match.groupValues[1]}***REDACTED***" }
    }

    fun parseEnvVars(raw: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
            val idx = trimmed.indexOf('=')
            if (idx <= 0) return@forEach
            val key = trimmed.substring(0, idx).trim()
            val value = trimmed.substring(idx + 1).trim().trim('"', '\'')
            if (key.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
                result[key] = value
            }
        }
        return result
    }

    fun formatMaskedEnvVars(raw: String): List<Pair<String, String>> {
        return parseEnvVars(raw).map { (key, value) ->
            if (sensitiveKeyPattern.containsMatchIn(key)) {
                key to "••••••••"
            } else {
                key to value
            }
        }
    }
}
