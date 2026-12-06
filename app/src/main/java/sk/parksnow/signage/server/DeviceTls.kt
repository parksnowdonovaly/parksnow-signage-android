package sk.parksnow.signage.server

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Calendar
import java.util.Locale
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedKeyManager
import javax.security.auth.x500.X500Principal

internal data class DeviceTls(val context: SSLContext, val fingerprint: String) {
    companion object {
        private const val ALIAS = "parksnow-local-https-ec-v1"

        @Synchronized
        fun load(): DeviceTls {
            val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (!keys.containsAlias(ALIAS)) {
                val start = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time
                val end = Calendar.getInstance().apply { add(Calendar.YEAR, 10) }.time
                val parameters = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256)
                    .setCertificateSubject(X500Principal("CN=ParkSnow Signage"))
                    .setCertificateNotBefore(start)
                    .setCertificateNotAfter(end)
                    .build()
                KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                    initialize(parameters)
                    generateKeyPair()
                }
            }
            val certificate = keys.getCertificate(ALIAS) as X509Certificate
            val key = keys.getKey(ALIAS, null) as PrivateKey
            val fingerprint = MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
                .joinToString(":") { "%02X".format(Locale.ROOT, it.toInt() and 0xff) }
            val context = SSLContext.getInstance("TLS").apply {
                init(arrayOf(DeviceKeyManager(key, certificate)), null, null)
            }
            return DeviceTls(context, fingerprint)
        }
    }

    private class DeviceKeyManager(
        private val key: PrivateKey,
        private val certificate: X509Certificate,
    ) : X509ExtendedKeyManager() {
        private fun alias(keyType: String?) = if (keyType == "EC" || keyType == "EC_EC") ALIAS else null

        override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?) =
            alias(keyType)

        override fun chooseEngineServerAlias(keyType: String?, issuers: Array<out Principal>?, engine: SSLEngine?) =
            alias(keyType)

        override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?) =
            alias(keyType)?.let { arrayOf(it) }

        override fun getCertificateChain(alias: String?) = if (alias == ALIAS) arrayOf(certificate) else null

        override fun getPrivateKey(alias: String?) = if (alias == ALIAS) key else null

        override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null

        override fun chooseClientAlias(
            keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?,
        ): String? = null
    }
}
