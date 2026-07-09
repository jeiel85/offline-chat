package io.github.jeiel85.offlinechat.security

import android.util.Base64
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Security
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.crypto.spec.OAEPParameterSpec
import java.security.spec.MGF1ParameterSpec
import javax.crypto.spec.PSource

data class EncryptedPayload(
    val encryptedData: String, // Base64 representation of AES encrypted text
    val encryptedAesKey: String, // Base64 representation of RSA encrypted AES key
    val iv: String // Base64 representation of GCM IV
)

object EncryptionManager {

    init {
        // Register Bouncy Castle as a security provider if it isn't registered yet
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(BouncyCastleProvider())
        }
    }

    private const val RSA_ALGORITHM = "RSA"
    private const val RSA_TRANSFORMATION = "RSA/ECB/PKCS1Padding"
    private const val RSA_OAEP_TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
    private const val AES_ALGORITHM = "AES"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val AES_KEY_SIZE = 256
    private const val GCM_TAG_LENGTH = 128
    private const val GCM_IV_LENGTH = 12

    /**
     * Generates a 2048-bit RSA KeyPair.
     */
    fun generateKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance(RSA_ALGORITHM, "BC")
        generator.initialize(2048)
        return generator.generateKeyPair()
    }

    /**
     * Converts a PublicKey to a PEM format Base64 string.
     */
    fun publicKeyToPem(publicKey: PublicKey): String {
        return Base64.encodeToString(publicKey.encoded, Base64.NO_WRAP)
    }

    /**
     * Converts a PEM format Base64 string back to a PublicKey.
     */
    fun pemToPublicKey(pem: String): PublicKey {
        val keyBytes = Base64.decode(pem, Base64.NO_WRAP)
        val spec = X509EncodedKeySpec(keyBytes)
        val keyFactory = KeyFactory.getInstance(RSA_ALGORITHM, "BC")
        return keyFactory.generatePublic(spec)
    }

    /**
     * Converts a PrivateKey to a PEM format Base64 string.
     */
    fun privateKeyToPem(privateKey: PrivateKey): String {
        return Base64.encodeToString(privateKey.encoded, Base64.NO_WRAP)
    }

    /**
     * Converts a PEM format Base64 string back to a PrivateKey.
     */
    fun pemToPrivateKey(pem: String): PrivateKey {
        val keyBytes = Base64.decode(pem, Base64.NO_WRAP)
        val spec = PKCS8EncodedKeySpec(keyBytes)
        val keyFactory = KeyFactory.getInstance(RSA_ALGORITHM, "BC")
        return keyFactory.generatePrivate(spec)
    }

    /**
     * Encrypts plaintext using hybrid encryption:
     * 1. Generate a random AES-256 key and IV.
     * 2. Encrypt plaintext with AES-GCM-256.
     * 3. Encrypt the random AES key with the recipient's RSA public key.
     * 4. Return the complete payload (encryptedData, encryptedAesKey, iv).
     */
    fun encrypt(plainText: String, recipientPublicKeyPem: String): EncryptedPayload {
        try {
            // 1. Generate random AES-256 key
            val keyGenerator = KeyGenerator.getInstance(AES_ALGORITHM, "BC")
            keyGenerator.init(AES_KEY_SIZE)
            val aesKey: SecretKey = keyGenerator.generateKey()

            // 2. Encrypt plaintext with AES-GCM
            val aesCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION, "BC")
            aesCipher.init(Cipher.ENCRYPT_MODE, aesKey)
            val iv = aesCipher.iv // Automatically generated IV
            val encryptedBytes = aesCipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

            val encryptedDataB64 = Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)

            // 3. Encrypt AES key with recipient's RSA public key
            val rsaPublicKey = pemToPublicKey(recipientPublicKeyPem)
            val rsaCipher = Cipher.getInstance(RSA_TRANSFORMATION, "BC")
            rsaCipher.init(Cipher.ENCRYPT_MODE, rsaPublicKey)
            val encryptedAesKeyBytes = rsaCipher.doFinal(aesKey.encoded)
            val encryptedAesKeyB64 = Base64.encodeToString(encryptedAesKeyBytes, Base64.NO_WRAP)

            return EncryptedPayload(
                encryptedData = encryptedDataB64,
                encryptedAesKey = encryptedAesKeyB64,
                iv = ivB64
            )
        } catch (e: Exception) {
            e.printStackTrace()
            throw RuntimeException("E2EE Encryption failed: ${e.message}", e)
        }
    }

    /**
     * Decrypts a hybrid-encrypted payload:
     * 1. Decrypt the AES key using our RSA private key.
     * 2. Decrypt the ciphertext using the decrypted AES key and GCM IV.
     */
    fun decrypt(payload: EncryptedPayload, myPrivateKeyPem: String): String {
        try {
            val privateKey = pemToPrivateKey(myPrivateKeyPem)

            // 1. Decrypt the AES key
            val rsaCipher = Cipher.getInstance(RSA_TRANSFORMATION, "BC")
            rsaCipher.init(Cipher.DECRYPT_MODE, privateKey)
            val decryptedAesKeyBytes = rsaCipher.doFinal(Base64.decode(payload.encryptedAesKey, Base64.NO_WRAP))
            val aesKey: SecretKey = SecretKeySpec(decryptedAesKeyBytes, AES_ALGORITHM)

            // 2. Decrypt data using AES-GCM
            val ivBytes = Base64.decode(payload.iv, Base64.NO_WRAP)
            val encryptedBytes = Base64.decode(payload.encryptedData, Base64.NO_WRAP)

            val aesCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION, "BC")
            val spec = GCMParameterSpec(GCM_TAG_LENGTH, ivBytes)
            aesCipher.init(Cipher.DECRYPT_MODE, aesKey, spec)

            val decryptedBytes = aesCipher.doFinal(encryptedBytes)
            return String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
            throw RuntimeException("E2EE Decryption failed: ${e.message}", e)
        }
    }

    /**
     * Encrypts plaintext using Web Crypto API compatible hybrid encryption:
     * - Key Exchange: RSA-OAEP with SHA-256 (MGF1 with SHA-256)
     * - Encryption: AES-GCM-256
     */
    fun encryptWebCrypto(plainText: String, recipientPublicKeyPem: String): EncryptedPayload {
        try {
            // 1. Generate random AES-256 key
            val keyGenerator = KeyGenerator.getInstance(AES_ALGORITHM, "BC")
            keyGenerator.init(AES_KEY_SIZE)
            val aesKey: SecretKey = keyGenerator.generateKey()

            // 2. Encrypt plaintext with AES-GCM
            val aesCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION, "BC")
            aesCipher.init(Cipher.ENCRYPT_MODE, aesKey)
            val iv = aesCipher.iv // Automatically generated IV
            val encryptedBytes = aesCipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

            val encryptedDataB64 = Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)

            // 3. Encrypt AES key with recipient's RSA public key using RSA-OAEP SHA-256
            val rsaPublicKey = pemToPublicKey(recipientPublicKeyPem)
            val rsaCipher = Cipher.getInstance(RSA_OAEP_TRANSFORMATION, "BC")
            val oaepSpec = OAEPParameterSpec(
                "SHA-256",
                "MGF1",
                MGF1ParameterSpec.SHA256,
                PSource.PSpecified.DEFAULT
            )
            rsaCipher.init(Cipher.ENCRYPT_MODE, rsaPublicKey, oaepSpec)
            val encryptedAesKeyBytes = rsaCipher.doFinal(aesKey.encoded)
            val encryptedAesKeyB64 = Base64.encodeToString(encryptedAesKeyBytes, Base64.NO_WRAP)

            return EncryptedPayload(
                encryptedData = encryptedDataB64,
                encryptedAesKey = encryptedAesKeyB64,
                iv = ivB64
            )
        } catch (e: Exception) {
            e.printStackTrace()
            throw RuntimeException("Web Crypto API E2EE Encryption failed: ${e.message}", e)
        }
    }

    /**
     * Decrypts a Web Crypto API compatible hybrid-encrypted payload:
     * - Key unwrapping: RSA-OAEP with SHA-256 (MGF1 with SHA-256)
     * - Decryption: AES-GCM-256
     */
    fun decryptWebCrypto(payload: EncryptedPayload, myPrivateKeyPem: String): String {
        try {
            val privateKey = pemToPrivateKey(myPrivateKeyPem)

            // 1. Decrypt the AES key using RSA-OAEP SHA-256
            val rsaCipher = Cipher.getInstance(RSA_OAEP_TRANSFORMATION, "BC")
            val oaepSpec = OAEPParameterSpec(
                "SHA-256",
                "MGF1",
                MGF1ParameterSpec.SHA256,
                PSource.PSpecified.DEFAULT
            )
            rsaCipher.init(Cipher.DECRYPT_MODE, privateKey, oaepSpec)
            val decryptedAesKeyBytes = rsaCipher.doFinal(Base64.decode(payload.encryptedAesKey, Base64.NO_WRAP))
            val aesKey: SecretKey = SecretKeySpec(decryptedAesKeyBytes, AES_ALGORITHM)

            // 2. Decrypt data using AES-GCM
            val ivBytes = Base64.decode(payload.iv, Base64.NO_WRAP)
            val encryptedBytes = Base64.decode(payload.encryptedData, Base64.NO_WRAP)

            val aesCipher = Cipher.getInstance(AES_GCM_TRANSFORMATION, "BC")
            val spec = GCMParameterSpec(GCM_TAG_LENGTH, ivBytes)
            aesCipher.init(Cipher.DECRYPT_MODE, aesKey, spec)

            val decryptedBytes = aesCipher.doFinal(encryptedBytes)
            return String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
            throw RuntimeException("Web Crypto API E2EE Decryption failed: ${e.message}", e)
        }
    }
}
