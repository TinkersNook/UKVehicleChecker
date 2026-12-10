package tinkersnook.ukvehiclechecker.data.credentials

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class DvsaCredentials(
    val clientId: String,
    val clientSecret: String,
    val scope: String,
    val tokenUrl: String,
    val apiKey: String,
)

/**
 * Keeps the five DVSA values in one file, encrypted with an AES-GCM key held in the Android Keystore (not exportable).
 * Never logged, never exported, never backed up (backup is disabled). Unverified: written without a device run.
 */
class CredentialStore(context: Context) {
    private val file = File(context.filesDir, "dvsa_credentials.bin")

    suspend fun exists(): Boolean = withContext(Dispatchers.IO) { file.exists() }

    suspend fun save(c: DvsaCredentials) = withContext(Dispatchers.IO) {
        val json = JSONObject()
            .put("clientId", c.clientId).put("clientSecret", c.clientSecret).put("scope", c.scope)
            .put("tokenUrl", c.tokenUrl).put("apiKey", c.apiKey)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val iv = cipher.iv
        val encrypted = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        file.writeBytes(byteArrayOf(iv.size.toByte()) + iv + encrypted)
    }

    /** Returns null when nothing is saved or the file cannot be decrypted (for example after a reinstall). */
    suspend fun load(): DvsaCredentials? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching {
            val bytes = file.readBytes()
            val ivSize = bytes[0].toInt()
            val iv = bytes.copyOfRange(1, 1 + ivSize)
            val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
            val json = JSONObject(String(cipher.doFinal(bytes.copyOfRange(1 + ivSize, bytes.size)), Charsets.UTF_8))
            DvsaCredentials(json.getString("clientId"), json.getString("clientSecret"), json.getString("scope"), json.getString("tokenUrl"), json.getString("apiKey"))
        }.getOrNull()
    }

    suspend fun delete() = withContext(Dispatchers.IO) {
        file.delete()
        runCatching { KeyStore.getInstance(PROVIDER).apply { load(null) }.deleteEntry(ALIAS) }
        Unit
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "dvsa_credentials_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
