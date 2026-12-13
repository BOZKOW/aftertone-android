package io.github.bozkow.vibevisualizer.core

/** HTTP allows Retry-After as either seconds or an RFC 1123 date. Never retry earlier than that deadline. */
internal fun retryAfterMs(value: String?, now: Long): Long? {
    val text=value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val delay=text.toLongOrNull()?.takeIf { it >= 0 }?.let { it.coerceAtMost(86400) * 1000 }
        ?: runCatching { java.time.ZonedDateTime.parse(text,java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()-now }.getOrNull()
    return delay?.coerceIn(1000,86_400_000)
}

/** A provider outage must not stall unrelated providers or the public configuration on the same host. */
internal fun providerScopedCooldown(status: Int, path: String): Boolean =
    status == 503 && path in setOf("/api/lyrics", "/api/spotify-lyrics", "/api/canvas", "/api/qq")
