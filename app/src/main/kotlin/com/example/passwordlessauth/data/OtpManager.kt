package com.example.passwordlessauth.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

data class OtpInfo(
    val email: String,
    val code: Int,
    val generatedAtMillis: Long,
    val expiresAtMillis: Long,
    var attemptsUsed: Int,
    var isValid: Boolean
) {
    fun codeAsSixDigits(): String = code.toString().padStart(6, '0')
}

sealed class ValidationResult {
    data object Success : ValidationResult()
    data class InvalidOtp(val attemptsLeft: Int) : ValidationResult()
    data object Expired : ValidationResult()
    data object Locked : ValidationResult()
    data object NoOtp : ValidationResult()
}

class OtpManager {

    companion object {
        private const val OTP_LENGTH = 6
        private const val OTP_EXPIRY_SECONDS = 60
        private const val MAX_ATTEMPTS = 3
    }

    private val mutex = Mutex()
    private val otpByEmail = mutableMapOf<String, OtpInfo>()

    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun normalizeEmail(email: String?): String? {
        if (email == null) return null
        val trimmed = email.trim().lowercase()
        return if (trimmed.isNotEmpty() && emailRegex.matches(trimmed)) trimmed else null
    }

    suspend fun generateOtp(email: String): OtpInfo? = mutex.withLock {
        val normalized = normalizeEmail(email) ?: return@withLock null
        val now = System.currentTimeMillis()
        val expiresAt = now + OTP_EXPIRY_SECONDS * 1000L
        val code = Random.nextInt(0, 1_000_000)
        val info = OtpInfo(
            email = normalized,
            code = code,
            generatedAtMillis = now,
            expiresAtMillis = expiresAt,
            attemptsUsed = 0,
            isValid = true
        )
        otpByEmail[normalized] = info
        info
    }

    suspend fun validateOtp(email: String, inputOtp: String): ValidationResult = mutex.withLock {
        val normalized = normalizeEmail(email) ?: return@withLock ValidationResult.NoOtp
        val info = otpByEmail[normalized] ?: return@withLock ValidationResult.NoOtp
        if (!info.isValid) return@withLock ValidationResult.Expired
        if (info.attemptsUsed >= MAX_ATTEMPTS) return@withLock ValidationResult.Locked
        val now = System.currentTimeMillis()
        if (now > info.expiresAtMillis) {
            info.isValid = false
            return@withLock ValidationResult.Expired
        }
        val expected = info.codeAsSixDigits()
        val normalizedInput = inputOtp.trim().replace(" ", "")
        if (normalizedInput.length != OTP_LENGTH || !normalizedInput.all { it.isDigit() }) {
            info.attemptsUsed += 1
            return@withLock ValidationResult.InvalidOtp(MAX_ATTEMPTS - info.attemptsUsed)
        }
        val inputAsInt = normalizedInput.toIntOrNull() ?: run {
            info.attemptsUsed += 1
            return@withLock ValidationResult.InvalidOtp(MAX_ATTEMPTS - info.attemptsUsed)
        }
        if (inputAsInt != info.code) {
            info.attemptsUsed += 1
            return@withLock ValidationResult.InvalidOtp(MAX_ATTEMPTS - info.attemptsUsed)
        }
        info.isValid = false
        ValidationResult.Success
    }

    fun getRemainingSeconds(email: String): Int {
        val normalized = normalizeEmail(email) ?: return 0
        val info = otpByEmail[normalized] ?: return 0
        if (!info.isValid) return 0
        val now = System.currentTimeMillis()
        val remaining = ((info.expiresAtMillis - now) / 1000).toInt()
        return maxOf(0, remaining)
    }

    fun getAttemptsLeft(email: String): Int {
        val normalized = normalizeEmail(email) ?: return 0
        val info = otpByEmail[normalized] ?: return MAX_ATTEMPTS
        if (!info.isValid) return 0
        return maxOf(0, MAX_ATTEMPTS - info.attemptsUsed)
    }


    fun maskEmail(email: String): String {
        val normalized = normalizeEmail(email) ?: return ""
        val at = normalized.indexOf('@')
        if (at <= 0) return "***@***"
        val local = normalized.substring(0, at)
        val domain = normalized.substring(at)
        val maskedLocal = if (local.length <= 2) "***" else local.first() + "***" + local.last()
        return maskedLocal + domain
    }
}
