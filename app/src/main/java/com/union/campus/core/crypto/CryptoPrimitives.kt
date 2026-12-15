package com.union.campus.core.crypto

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * CBC 加密原语：`算法/CBC/PKCS5Padding` + `java.util.Base64`。
 *
 * 长度非法（key/iv 不是该算法的合法长度等）不预检，由 [Cipher] 自然抛错。
 */
internal object CbcCrypto {

    fun encrypt(algorithm: String, key: ByteArray, iv: ByteArray, bytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("$algorithm/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, algorithm), IvParameterSpec(iv))
        return cipher.doFinal(bytes)
    }

    fun decrypt(algorithm: String, key: ByteArray, iv: ByteArray, bytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("$algorithm/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, algorithm), IvParameterSpec(iv))
        return cipher.doFinal(bytes)
    }

    /** 文本入口：UTF-8 编码后加密，返回 Base64 字符串。 */
    fun encryptToBase64(algorithm: String, key: ByteArray, iv: ByteArray, text: String): String =
        Base64.getEncoder().encodeToString(encrypt(algorithm, key, iv, text.toByteArray(Charsets.UTF_8)))

    /** 返回字节入口：Base64 解码后解密，返回明文字节。 */
    fun decryptFromBase64(algorithm: String, key: ByteArray, iv: ByteArray, cipherTextB64: String): ByteArray =
        decrypt(algorithm, key, iv, Base64.getDecoder().decode(cipherTextB64))
}

/** 摘要原语：小写 hex。 */
internal object DigestHex {

    fun hex(algorithm: String, bytes: ByteArray): String =
        MessageDigest.getInstance(algorithm).digest(bytes).joinToString("") { "%02x".format(it) }

    fun hex(algorithm: String, text: String): String = hex(algorithm, text.toByteArray(Charsets.UTF_8))

    fun md5(bytes: ByteArray): String = hex("MD5", bytes)

    fun md5(text: String): String = hex("MD5", text)

    fun sha1(bytes: ByteArray): String = hex("SHA-1", bytes)

    fun sha1(text: String): String = hex("SHA-1", text)
}
