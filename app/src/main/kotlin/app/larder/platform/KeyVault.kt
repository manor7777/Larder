package app.larder.platform

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import app.larder.data.Vault
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts with a key that never leaves the phone's secure hardware. If that key is ever lost, the secrets simply read as missing. */
class KeyVault(ctx: Context) : Vault {
    private val p = ctx.getSharedPreferences("vault", Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
            )
        }.generateKey()
    }

    override fun get(name: String): String? = p.getString(name, null)?.let { s ->
        runCatching {
            val (iv, data) = s.split('.').map { Base64.decode(it, Base64.NO_WRAP) }
            String(Cipher.getInstance(MODE).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }.doFinal(data))
        }.getOrNull()
    }

    override fun set(name: String, value: String?) {
        if (value == null) { p.edit().remove(name).apply(); return }
        val c = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = c.doFinal(value.toByteArray())
        p.edit().putString(name, Base64.encodeToString(c.iv, Base64.NO_WRAP) + "." + Base64.encodeToString(data, Base64.NO_WRAP)).apply()
    }

    private companion object { const val ALIAS = "larder"; const val MODE = "AES/GCM/NoPadding" }
}
