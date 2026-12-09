package io.github.bozkow.vibevisualizer.core

import org.junit.Assert.*
import org.junit.Test

class InstallationRenewalTest {
    @Test fun providerAndCloudflareDenialsDoNotRequestReverification() {
        assertTrue(installationReverificationRequired(401,"credential_required"))
        assertFalse(installationReverificationRequired(403,"credential_required"))
        assertFalse(installationReverificationRequired(403,"provider_unavailable"))
        assertFalse(installationReverificationRequired(401,null))
        assertFalse(installationReverificationRequired(429,"rate_limited"))
    }
    @Test fun activeUseRenewsEarlyWithoutExtendingOrAuthenticatingExpiredCredentials() {
        val now = 1_800_000_000L
        assertFalse(installationRenewalDue(now+86400,now))
        assertFalse(installationRenewalDue(now+43201,now))
        assertTrue(installationRenewalDue(now+43200,now))
        assertTrue(installationRenewalDue(now+31,now))
        assertFalse(installationRenewalDue(now+30,now))
        assertFalse(installationRenewalDue(now,now))
        assertFalse(installationRenewalDue(now-1,now))
    }
}
