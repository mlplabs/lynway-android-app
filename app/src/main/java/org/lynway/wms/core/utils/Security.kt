package org.lynway.wms.core.utils

import java.security.MessageDigest

fun isValidWmsSignature(url: String, name: String, aud: String, sig: String): Boolean {
    if (sig.isBlank()) return false

    // Собираем соль по кускам, чтобы она не светилась в APK целиком при поиске строк
    val salt = listOf("salt", "qr").joinToString("_")
    val raw = "$url|$name|$aud|$salt"

    val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    val expectedSig = bytes.joinToString("") { "%02x".format(it) }.take(8)

    return sig.equals(expectedSig, ignoreCase = true)
}