package com.oppzippy.openscq30.ui.settings

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

internal class PasswordRequired : Exception()

private const val KEY_ALIAS = "OwlSwitch.archive.local.v1"
private const val SUITE = "PBKDF2-HMAC-SHA256-600000/AES-256-GCM"
private const val CIPHER = "AES/GCM/NoPadding"
private fun ByteArray.encode() = Base64.encodeToString(this, Base64.NO_WRAP)
private fun String.decode() = Base64.decode(this, Base64.NO_WRAP)

private fun derive(password: CharArray, salt: ByteArray): SecretKey {
    require(salt.size == 16)
    val spec = PBEKeySpec(password, salt, 600_000, 256)
    return try {
        SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
    } finally {
        spec.clearPassword()
    }
}

// Password-protected exports are portable. Only local recovery data and the
// optional unattended-backup secret use the Android Keystore.
internal object ArchiveProtection {
    private fun localKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build(),
        )
        return gen.generateKey()
    }

    private fun seal(bytes: ByteArray, key: SecretKey, purpose: String): JSONObject {
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(purpose.toByteArray())
        return JSONObject().put("iv", cipher.iv.encode()).put("data", cipher.doFinal(bytes).encode())
    }

    private fun open(box: JSONObject, key: SecretKey, purpose: String): ByteArray {
        val iv = box.getString("iv").decode()
        require(iv.size == 12)
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.updateAAD(purpose.toByteArray())
        return cipher.doFinal(box.getString("data").decode())
    }

    fun protect(bytes: ByteArray, purpose: String) = seal(bytes, localKey(), purpose).toString()
    fun recover(text: String, purpose: String) = open(JSONObject(text), localKey(), purpose)

    fun export(payload: String, password: CharArray?): ByteArray {
        val bytes = encodeArchive(payload)
        if (password == null) return bytes
        require(password.size in 8..256)
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return seal(bytes, derive(password, salt), SUITE)
            .put("format", "OwlSwitch").put("version", 2).put("cipher", SUITE)
            .put("salt", salt.encode()).toString().toByteArray()
    }

    fun import(bytes: ByteArray, password: CharArray?): String {
        val box = JSONObject(String(bytes))
        if (box.getInt("version") == 1) return decodeArchive(bytes)
        require(
            box.getString("format") == "OwlSwitch" && box.getInt("version") == 2 && box.getString("cipher") == SUITE,
        )
        if (password == null) throw PasswordRequired()
        return decodeArchive(open(box, derive(password, box.getString("salt").decode()), SUITE))
    }
}
