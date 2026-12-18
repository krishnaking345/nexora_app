package com.example.data.security

import java.net.InetAddress
import java.net.URI

object UrlValidator {
    fun sanitizeAndValidateHttpsUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Website URL cannot be empty."))
        }
        val normalized = if (!trimmed.contains("://")) "https://$trimmed" else trimmed
        val uri = try {
            URI(normalized)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Invalid URL format."))
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return Result.failure(IllegalArgumentException("Only official HTTPS links are permitted."))
        }
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank() || !host.contains('.')) {
            return Result.failure(IllegalArgumentException("Enter a valid domain name (e.g., https://example.com)."))
        }
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) {
            return Result.failure(IllegalArgumentException("Local or private hostnames are not permitted."))
        }
        if (isPrivateOrLoopbackLiteral(host)) {
            return Result.failure(IllegalArgumentException("Private IP addresses are not permitted."))
        }
        val result = uri.toString()
        if (result.length > 500 || result.any { it.isWhitespace() }) {
            return Result.failure(IllegalArgumentException("URL must be under 500 characters with no spaces."))
        }
        return Result.success(result)
    }

    fun isSafeOpenableHttps(url: String): Boolean {
        return sanitizeAndValidateHttpsUrl(url).isSuccess
    }

    fun sanitizeSlug(raw: String, fallbackPrefix: String = "item"): String {
        val cleaned = raw.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
        return if (cleaned.length >= 2) cleaned else "$fallbackPrefix-${System.currentTimeMillis()}"
    }

    fun isValidDocumentId(id: String): Boolean {
        return id.length in 1..128 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))
    }

    private fun isPrivateOrLoopbackLiteral(host: String): Boolean {
        val stripped = host.trim('[', ']')
        val isIpLiteral = stripped.all { it.isDigit() || it == '.' || it == ':' }
        if (!isIpLiteral) return false
        return try {
            val addr = InetAddress.getByName(stripped)
            addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress || addr.isAnyLocalAddress
        } catch (_: Exception) {
            true
        }
    }
}
