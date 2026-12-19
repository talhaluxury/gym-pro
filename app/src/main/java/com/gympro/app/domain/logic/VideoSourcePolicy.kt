package com.gympro.app.domain.logic

import java.net.URI

/**
 * Decides which video URLs the app will stream or download. Only HTTPS, no embedded credentials, and (for the bundled catalog)
 * only hosts the app author listed in assets/video_sources.json as authorized. Never scrapes or rewrites URLs.
 */
object VideoSourcePolicy {
    /** [allowedHosts] == null means "any HTTPS host" (links the user attached themselves). Entries match the host or its subdomains. */
    fun isAllowed(url: String?, allowedHosts: Set<String>?): Boolean {
        val uri = parse(url) ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (allowedHosts == null) return true
        return allowedHosts.any { allowed ->
            val a = allowed.trim().lowercase().removePrefix("*.")
            a.isNotEmpty() && (host == a || host.endsWith(".$a"))
        }
    }

    fun normalize(url: String?): String? = parse(url)?.toString()

    private fun parse(url: String?): URI? {
        val text = url?.trim().orEmpty()
        if (text.isEmpty() || text.length > 2048 || text.any { it.isWhitespace() }) return null
        val uri = try { URI(text) } catch (_: Exception) { return null }
        if (!"https".equals(uri.scheme, ignoreCase = true)) return null
        if (uri.userInfo != null) return null
        if (uri.host.isNullOrBlank()) return null
        return uri
    }

    /** Heights worth showing in the quality menu: only the standard ones the source really offers. */
    val STANDARD_HEIGHTS = listOf(360, 480, 720, 1080)
    fun standardQualities(availableHeights: Collection<Int>): List<Int> =
        STANDARD_HEIGHTS.filter { it in availableHeights.toSet() }
}
