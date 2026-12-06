package io.github.bozkow.vibevisualizer.core

/** A bounded server lease prevents a cached seasonal switch becoming a permanent local unlock. */
internal data class EventWindow(val enabled: Boolean, val startsAt: Long, val endsAt: Long?, val expiresAt: Long) {
    fun available(now: Long): Boolean = enabled && now >= startsAt && now < expiresAt && (endsAt == null || now < endsAt)
    companion object {
        const val MAX_LEASE_MS = 6 * 3600_000L
        fun valid(enabled: Boolean, start: Long, end: Long?, expires: Long, now: Long): EventWindow? =
            if (start <= 0 || expires <= now || expires - now > MAX_LEASE_MS || end != null && end <= start) null
            else EventWindow(enabled, start, end, expires)
    }
}
