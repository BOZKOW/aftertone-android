package io.github.bozkow.vibevisualizer.core

import org.json.JSONObject
import java.time.Instant

/** Optional public update requirement. This identifies supported builds; it is not authentication. */
internal data class AndroidUpdatePolicy(val minimum: Long, val blocked: Set<Long>, val expiresAt: Long) {
    fun blocks(version: Long, now: Long) = now < expiresAt && (version < minimum || version in blocked)
    companion object {
        /** The Worker decision uses the same bounded policy as public app-config. */
        fun fromRejection(status: Int, body: String, now: Long): AndroidUpdatePolicy? {
            if (status != 426) return null
            val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
            if (json.optString("code") != "app_update_required" ||
                json.optString("reason") !in setOf("unsupported_version", "version_metadata_required")) return null
            val expires = runCatching { Instant.parse(json.getString("expiresAt")).toEpochMilli() }.getOrNull() ?: return null
            return parse(json.optJSONObject("androidUpdatePolicy"), expires, now)
        }

        fun parse(json: JSONObject?, expiresAt: Long, now: Long): AndroidUpdatePolicy? {
            if (json == null || json.opt("enabled") != true || expiresAt <= now || expiresAt - now > EventWindow.MAX_LEASE_MS) return null
            fun code(v: Any?): Long? = (v as? Number)?.let { n -> n.toLong().takeIf { it in 0..Int.MAX_VALUE.toLong() && it.toDouble() == n.toDouble() } }
            val minimum = if (json.has("minimumVersionCode")) code(json.opt("minimumVersionCode")) ?: return null else 0L
            val array = json.optJSONArray("blockedVersionCodes")
            if (json.has("blockedVersionCodes") && array == null || (array?.length() ?: 0) > 128) return null
            val blocked = linkedSetOf<Long>()
            if (array != null) for (i in 0 until array.length()) blocked += code(array.opt(i)) ?: return null
            return AndroidUpdatePolicy(minimum, blocked, expiresAt)
        }
    }
}
