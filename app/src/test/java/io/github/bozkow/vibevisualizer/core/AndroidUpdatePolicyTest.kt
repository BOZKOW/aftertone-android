package io.github.bozkow.vibevisualizer.core

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AndroidUpdatePolicyTest {
    private val now = 1_800_000_000_000L
    @Test fun exactBlocksAndMinimumHaveDistinctBoundaries() {
        val p = AndroidUpdatePolicy.parse(JSONObject("""{"enabled":true,"minimumVersionCode":169000,"blockedVersionCodes":[169001]}"""),now+1000,now)!!
        assertTrue(p.blocks(168999,now)); assertFalse(p.blocks(169000,now))
        assertTrue(p.blocks(169001,now)); assertFalse(p.blocks(169002,now))
        assertFalse(p.blocks(169001,now+1000))
    }
    @Test fun disabledAbsentMalformedAndExpiredCannotLockUsersOut() {
        assertNull(AndroidUpdatePolicy.parse(null,now+1000,now))
        for (text in listOf("{}", """{"enabled":false,"minimumVersionCode":999999}""",
            """{"enabled":true,"minimumVersionCode":-1}""", """{"enabled":true,"blockedVersionCodes":["169001"]}""",
            """{"enabled":true,"minimumVersionCode":1.5}""", """{"enabled":true,"blockedVersionCodes":{}}""")) {
            assertNull(AndroidUpdatePolicy.parse(JSONObject(text),now+1000,now))
        }
        val j=JSONObject("""{"enabled":true,"minimumVersionCode":999999}""")
        assertNull(AndroidUpdatePolicy.parse(j,now,now))
        assertNull(AndroidUpdatePolicy.parse(j,now+EventWindow.MAX_LEASE_MS+1,now))
    }
    @Test fun workerRejectionUsesOnlyValidBoundedCompatibilityPolicy() {
        val response = """{"code":"app_update_required","reason":"unsupported_version","expiresAt":"2027-01-15T08:01:00Z","androidUpdatePolicy":{"enabled":true,"minimumVersionCode":169000,"blockedVersionCodes":[169001]}}"""
        val at = java.time.Instant.parse("2027-01-15T08:00:00Z").toEpochMilli()
        val policy = AndroidUpdatePolicy.fromRejection(426, response, at)!!
        assertTrue(policy.blocks(168999, at))
        assertFalse(policy.blocks(169000, at))
        assertTrue(policy.blocks(169001, at))
        assertFalse(policy.blocks(169001, at + 60_000))
        assertNull(AndroidUpdatePolicy.fromRejection(401, response, at))
        assertNull(AndroidUpdatePolicy.fromRejection(429, response, at))
        assertNull(AndroidUpdatePolicy.fromRejection(426, response.replace("app_update_required", "other_error"), at))
        assertNull(AndroidUpdatePolicy.fromRejection(426, response.replace("2027-01-15T08:01:00Z", "2027-01-15T14:00:01Z"), at))
        assertNotNull(AndroidUpdatePolicy.fromRejection(426, response.replace("unsupported_version", "version_metadata_required"), at))
    }
}
