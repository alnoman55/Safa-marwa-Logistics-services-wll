package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom

object SecurityUtils {
    const val DEFAULT_ADMIN_EMAIL = "safamarwa.logistics@gmail.com"
    private const val ALT_ADMIN_EMAIL = "safamorwa.logistics@gmail.com"
    private const val ADMIN_PASSWORD_SHA256 =
        "497ab42e1543e8744fd883cc3688b213bc3d10fefa93cd5031278c9f41cc4327"

    private val idRegex = Regex("^[a-zA-Z0-9_\\-]+$")
    private val dateRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    private val secureRandom = SecureRandom()

    fun isValidCourierId(id: String): Boolean =
        id.length in 1..40 && idRegex.matches(id)

    fun isValidDateString(date: String): Boolean =
        date.length == 10 && dateRegex.matches(date)

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashCourierPassword(saltHex: String, password: String): String {
        return sha256Hex("$saltHex:$password")
    }

    fun verifyAdminCredentials(email: String, password: String): Boolean {
        val normalizedEmail = email.trim().lowercase()
        return (normalizedEmail == DEFAULT_ADMIN_EMAIL || normalizedEmail == ALT_ADMIN_EMAIL) &&
            sha256Hex(password) == ADMIN_PASSWORD_SHA256
    }

    fun isBootstrappedAdminEmail(email: String?, emailVerified: Boolean): Boolean {
        if (!emailVerified || email.isNullOrBlank()) return false
        val normalized = email.trim().lowercase()
        return normalized == DEFAULT_ADMIN_EMAIL || normalized == ALT_ADMIN_EMAIL
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
