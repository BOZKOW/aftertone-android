package io.github.bozkow.vibevisualizer.core

/** Renew during active use with half of the 24-hour credential lifetime still available.
 * This changes scheduling only; an expired credential never authenticates or renews locally. */
internal fun installationRenewalDue(expiresAtSeconds: Long, nowSeconds: Long): Boolean =
    expiresAtSeconds > nowSeconds + 30 && expiresAtSeconds - nowSeconds <= 12 * 60 * 60

internal fun installationReverificationRequired(status: Int, code: String?): Boolean =
    status == 401 && code == "credential_required"
