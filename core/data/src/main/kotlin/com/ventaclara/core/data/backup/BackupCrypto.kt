package com.ventaclara.core.data.backup

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cifrado del archivo de respaldo con la contraseña de la vendedora.
 *
 * Formato `.vcbackup`:
 * ```
 * "VCBK" | versión (1 byte) | iteraciones (int) | sal (16 bytes) | IV (12 bytes) | AES-256-GCM(zip)
 * ```
 * - La clave se deriva con PBKDF2-HMAC-SHA256 (600 000 iteraciones, recomendación OWASP).
 * - GCM autentica: si la contraseña es incorrecta o alguien modificó el archivo, el
 *   descifrado falla en lugar de entregar datos basura.
 * - La cabecera viaja sin cifrar pero va como dato autenticado (AAD), así no se puede alterar.
 */
object BackupCrypto {
    private val MAGIC = byteArrayOf('V'.code.toByte(), 'C'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
    private const val FORMAT_VERSION: Byte = 1
    const val DEFAULT_ITERATIONS = 600_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private val random = SecureRandom()

    class InvalidFormatException : Exception("No es un respaldo de VentaClara")

    /** Escribe la cabecera y devuelve un flujo donde se escribe el contenido a cifrar. */
    fun encrypt(out: OutputStream, password: CharArray, iterations: Int = DEFAULT_ITERATIONS): OutputStream {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val header = header(iterations, salt, iv)
        out.write(header)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(header)
        }
        return CipherOutputStream(out, cipher)
    }

    /**
     * Lee la cabecera y devuelve un flujo con el contenido descifrado.
     * Con contraseña incorrecta la lectura lanza una excepción (falla la etiqueta GCM).
     */
    fun decrypt(input: InputStream, password: CharArray): InputStream {
        val data = DataInputStream(input)
        val magic = ByteArray(MAGIC.size)
        runCatching { data.readFully(magic) }.onFailure { throw InvalidFormatException() }
        if (!magic.contentEquals(MAGIC)) throw InvalidFormatException()
        val version = data.readByte()
        if (version != FORMAT_VERSION) throw InvalidFormatException()
        val iterations = data.readInt()
        if (iterations !in 1..10_000_000) throw InvalidFormatException()
        val salt = ByteArray(SALT_BYTES).also(data::readFully)
        val iv = ByteArray(IV_BYTES).also(data::readFully)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, deriveKey(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(header(iterations, salt, iv))
        }
        return CipherInputStream(data, cipher)
    }

    private fun header(iterations: Int, salt: ByteArray, iv: ByteArray): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        DataOutputStream(buffer).apply {
            write(MAGIC); writeByte(FORMAT_VERSION.toInt()); writeInt(iterations); write(salt); write(iv); flush()
        }
        return buffer.toByteArray()
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
