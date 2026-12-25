package com.example.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val ciphertextBase64: String,
    val ivBase64: String,
)

data class DeviceKeyInfo(
    val publicKeyBase64: String,
    val fingerprint: String,
)

/**
 * Handles real client-side End-to-End Encryption for CampusCircle:
 * - Each user gets a hardware/AndroidKeyStore-backed RSA-2048 keypair (`campus_circle_rsa_<uid>`).
 * - Each circle has a unique AES-256-GCM symmetric group key generated on the creator's device.
 * - Group keys are never uploaded in plaintext: they are RSA-OAEP-wrapped for each approved
 *   member's public key and stored under `/circles/{circleId}/members/{uid}`.
 * - Messages are encrypted with AES-256-GCM using a fresh 12-byte random IV per message.
 */
class CryptoManager {

    private val circleKeyCache = ConcurrentHashMap<String, SecretKey>()

    private fun aliasFor(userId: String): String = "campus_circle_rsa_$userId"

    @Synchronized
    fun getOrCreateDeviceKeyInfo(userId: String): DeviceKeyInfo {
        val keyPair = getOrCreateKeyPair(userId)
        val encoded = keyPair.public.encoded
        val base64 = Base64.encodeToString(encoded, Base64.NO_WRAP)
        val fingerprint = computeFingerprint(encoded)
        return DeviceKeyInfo(publicKeyBase64 = base64, fingerprint = fingerprint)
    }

    private fun getOrCreateKeyPair(userId: String): KeyPair {
        val alias = aliasFor(userId)
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(alias)) {
            val privateKey = keyStore.getKey(alias, null) as? PrivateKey
            val publicKey = keyStore.getCertificate(alias)?.publicKey
            if (privateKey != null && publicKey != null) {
                return KeyPair(publicKey, privateKey)
            }
        }
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA1)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
            .build()

        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, ANDROID_KEYSTORE)
        generator.initialize(spec)
        return generator.generateKeyPair()
    }

    private fun getPrivateKey(userId: String): PrivateKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            keyStore.getKey(aliasFor(userId), null) as? PrivateKey
        } catch (e: Exception) {
            Log.e(TAG, "Unable to load private key for user", e)
            null
        }
    }

    fun generateCircleKey(): SecretKey {
        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256, SecureRandom())
        return keyGen.generateKey()
    }

    fun cacheCircleKey(circleId: String, key: SecretKey) {
        circleKeyCache[circleId] = key
    }

    fun getCachedCircleKey(circleId: String): SecretKey? = circleKeyCache[circleId]

    fun clearSessionKeys() {
        circleKeyCache.clear()
    }

    fun wrapGroupKeyForMember(groupKey: SecretKey, recipientPublicKeyBase64: String): String {
        val keyBytes = Base64.decode(recipientPublicKeyBase64, Base64.NO_WRAP)
        val publicKey: PublicKey = KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(keyBytes))
        val cipher = Cipher.getInstance(RSA_OAEP_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, publicKey, OAEP_SPEC)
        val wrapped = cipher.doFinal(groupKey.encoded)
        return Base64.encodeToString(wrapped, Base64.NO_WRAP)
    }

    fun unwrapGroupKey(userId: String, wrappedGroupKeyBase64: String): SecretKey? {
        return try {
            val privateKey = getPrivateKey(userId) ?: getOrCreateKeyPair(userId).private
            val wrappedBytes = Base64.decode(wrappedGroupKeyBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(RSA_OAEP_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, privateKey, OAEP_SPEC)
            val unwrappedBytes = cipher.doFinal(wrappedBytes)
            SecretKeySpec(unwrappedBytes, "AES")
        } catch (e: Exception) {
            Log.w(TAG, "Could not unwrap circle key with current device key", e)
            null
        }
    }

    fun encryptMessage(plaintext: String, groupKey: SecretKey): EncryptedPayload {
        val iv = ByteArray(GCM_IV_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, groupKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedPayload(
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
        )
    }

    fun decryptMessage(ciphertextBase64: String, ivBase64: String, groupKey: SecretKey): String? {
        return try {
            val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, groupKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "Message decryption failed", e)
            null
        }
    }

    fun computeFingerprint(publicKeyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKeyBytes)
        return digest.take(8).joinToString(":") { "%02X".format(it) }
    }

    companion object {
        private const val TAG = "CryptoManager"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val RSA_OAEP_TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128

        // Explicit MGF1ParameterSpec.SHA1 matches Android Keystore's OAEP SHA-256 default across API 24-37
        private val OAEP_SPEC = OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            MGF1ParameterSpec.SHA1,
            PSource.PSpecified.DEFAULT
        )
    }
}
