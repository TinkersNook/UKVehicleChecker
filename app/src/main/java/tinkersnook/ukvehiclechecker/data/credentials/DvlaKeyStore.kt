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

/**
 * Keeps the DVLA API key in a file, encrypted with an AES-GCM key held in the Android Keystore (not exportable).
 * Never logged, never exported, never backed up (backup is disabled). Unverified: written without a device run.
 */
class DvlaKeyStore(context: Context) {
    private val file = File(context.filesDir, "dvla_key.bin")

    suspend fun exists(): Boolean = withContext(Dispatchers.IO) { file.exists() }

    suspend fun save(apiKey: String) = withContext(Dispatchers.IO) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val iv = cipher.iv
        file.writeBytes(byteArrayOf(iv.size.toByte()) + iv + cipher.doFinal(apiKey.toByteArray(Charsets.UTF_8)))
    }

    /** Returns null when nothing is saved or the file cannot be decrypted (for example after a reinstall). */
    suspend fun load(): String? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching {
            val bytes = file.readBytes()
            val ivSize = bytes[0].toInt()
            val iv = bytes.copyOfRange(1, 1 + ivSize)
            val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
            String(cipher.doFinal(bytes.copyOfRange(1 + ivSize, bytes.size)), Charsets.UTF_8)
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
        const val ALIAS = "dvla_api_key_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
