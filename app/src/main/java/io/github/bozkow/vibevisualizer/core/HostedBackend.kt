package io.github.bozkow.vibevisualizer.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Anonymous installation credentials; private signing keys never leave Android Keystore. */
object HostedBackend {
    const val BASE = "https://vibe.bozkow.cz"
    const val STATUS = "https://status.bozkow.cz"
    private val revision = androidx.compose.runtime.mutableIntStateOf(0)
    private const val ALIAS = "vibe-hosted-installation"
    private val prefs by lazy { Vibe.app.getSharedPreferences("hosted-credentials", Context.MODE_PRIVATE) }
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun publicKey(): ECPublicKey {
        var ks = store()
        if (!ks.containsAlias(ALIAS)) {
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256).build())
            }.generateKeyPair()
            ks = store()
        }
        return ks.getCertificate(ALIAS).publicKey as ECPublicKey
    }
    private fun b64(value: ByteArray) = Base64.encodeToString(value, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    private fun coordinate(value: java.math.BigInteger): String {
        val raw = value.toByteArray().takeLast(32).toByteArray()
        return b64(ByteArray(32-raw.size)+raw)
    }
    private fun jwk(): JSONObject = publicKey().w.let {
        JSONObject().put("kty", "EC").put("crv", "P-256").put("x", coordinate(it.affineX)).put("y", coordinate(it.affineY))
    }
    private fun payload(token: String) = JSONObject(String(Base64.decode(token.substringBefore('.'), Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8))
    fun ready(): Boolean { revision.intValue; return runCatching { payload(prefs.getString("credential", "")!!).getLong("exp") > System.currentTimeMillis()/1000+30 && store().containsAlias(ALIAS) }.getOrDefault(false) }
    fun verify(context: Context) {
        val state = SecureRandom().generateSeed(32).joinToString("") { "%02x".format(it.toInt() and 255) }
        prefs.edit().putString("pending", state).putLong("pendingAt", System.currentTimeMillis()).apply()
        val key = Base64.encodeToString(jwk().toString().toByteArray(), Base64.NO_WRAP)
        val fragment = Uri.Builder().appendQueryParameter("key", key).appendQueryParameter("state", state).build().encodedQuery!!
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$BASE/activate#$fragment")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    fun callback(uri: Uri): Boolean {
        if (uri.scheme != "vibevisualizer" || uri.host != "backend") return false
        val state = prefs.getString("pending", null) ?: return false
        if (state != uri.getQueryParameter("state") || System.currentTimeMillis()-prefs.getLong("pendingAt",0) !in 0..600000) return false
        val token = uri.getQueryParameter("credential")?.takeIf { it.length < 5000 } ?: return false
        val valid = runCatching {
            val p = payload(token); val key = p.getJSONObject("key"); val own = jwk()
            p.getLong("exp") > System.currentTimeMillis()/1000 && key.getString("x") == own.getString("x") && key.getString("y") == own.getString("y")
        }.getOrDefault(false)
        if (!valid) return false
        prefs.edit().putString("credential", token).remove("pending").remove("pendingAt").apply()
        revision.intValue++
        return true
    }
    /** DER INTEGERs from Android's ECDSA become the fixed-width r||s signature WebCrypto expects. */
    private fun rawSignature(der: ByteArray): ByteArray {
        require(der.size in 8..80 && der[0] == 0x30.toByte())
        var at = 2
        fun part(): ByteArray {
            require(der[at++].toInt() == 2)
            val size = der[at++].toInt() and 255
            require(size in 1..33 && at+size <= der.size)
            val value = der.copyOfRange(at, at+size).dropWhile { it == 0.toByte() }.toByteArray(); at += size
            require(value.size <= 32)
            return ByteArray(32-value.size)+value
        }
        return part()+part()
    }
    fun headers(url: String, method: String): Map<String,String> {
        val u = url.toHttpUrl()
        if (u.host != "vibe.bozkow.cz") return emptyMap()
        require(u.scheme == "https")
        if (!ready() || method != "GET" || u.encodedPath !in setOf("/api/lyrics", "/api/spotify-lyrics", "/v1/renew")) return emptyMap()
        val timestamp = (System.currentTimeMillis()/1000).toString()
        val nonce = b64(SecureRandom().generateSeed(24))
        val emptyHash = b64(java.security.MessageDigest.getInstance("SHA-256").digest(ByteArray(0)))
        val canonical = listOf(method, u.encodedPath+(u.encodedQuery?.let { "?$it" } ?: ""), emptyHash, timestamp, nonce).joinToString("\n")
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(store().getKey(ALIAS,null) as java.security.PrivateKey); signer.update(canonical.toByteArray())
        return mapOf("Authorization" to "Bearer ${prefs.getString("credential", "")}", "X-VV-Time" to timestamp,
            "X-VV-Nonce" to nonce, "X-VV-Signature" to b64(rawSignature(signer.sign())))
    }
    private val renewGuard = kotlinx.coroutines.sync.Mutex()
    suspend fun renewIfNeeded() = renewGuard.withLock {
        val credential = prefs.getString("credential", "") ?: return
        if (!ready() || payload(credential).getLong("exp")-System.currentTimeMillis()/1000 > 3600) return
        val response = Net.fetch("$BASE/v1/renew", "spicy", timeoutMs = 5000)
        if (response.ok) response.json()?.optString("credential")?.takeIf { it.isNotBlank() }?.let { prefs.edit().putString("credential",it).apply() }
    }
}
