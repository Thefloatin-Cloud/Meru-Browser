package com.merubrowser.app.passwords

import java.security.SecureRandom
import kotlin.math.ln

data class PasswordGeneratorOptions(
    val length: Int = 20,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeNumbers: Boolean = true,
    val includeSymbols: Boolean = true,
    val excludeAmbiguous: Boolean = false
)

enum class PasswordStrengthTier(val label: String) {
    WEAK("Weak"),
    FAIR("Fair"),
    STRONG("Strong"),
    VERY_STRONG("Very Strong")
}

data class PasswordStrengthResult(
    val entropyBits: Int,
    val tier: PasswordStrengthTier,
    val progress: Float
)

object PasswordGenerator {

    private const val UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val LOWERCASE = "abcdefghijklmnopqrstuvwxyz"
    private const val NUMBERS = "0123456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+[]{};:,.?"
    private val AMBIGUOUS_CHARS = setOf('0', 'O', 'o', '1', 'l', 'I', '|')

    private val secureRandom = SecureRandom()

    fun generate(options: PasswordGeneratorOptions = PasswordGeneratorOptions()): String {
        val targetLength = options.length.coerceIn(8, 64)
        fun filter(chars: String): String = if (options.excludeAmbiguous) {
            chars.filterNot { it in AMBIGUOUS_CHARS }
        } else {
            chars
        }

        val activePools = buildList {
            if (options.includeUppercase) add(filter(UPPERCASE))
            if (options.includeLowercase) add(filter(LOWERCASE))
            if (options.includeNumbers) add(filter(NUMBERS))
            if (options.includeSymbols) add(filter(SYMBOLS))
        }.filter { it.isNotEmpty() }.ifEmpty { listOf(LOWERCASE, NUMBERS) }

        val combinedPool = activePools.joinToString("")
        val resultChars = CharArray(targetLength)

        // Guarantee at least one character from every enabled set
        var idx = 0
        for (pool in activePools) {
            if (idx >= targetLength) break
            resultChars[idx++] = pool[secureRandom.nextInt(pool.length)]
        }
        while (idx < targetLength) {
            resultChars[idx++] = combinedPool[secureRandom.nextInt(combinedPool.length)]
        }

        // Fisher-Yates shuffle using SecureRandom
        for (i in resultChars.lastIndex downTo 1) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = resultChars[i]
            resultChars[i] = resultChars[j]
            resultChars[j] = tmp
        }
        return String(resultChars)
    }

    fun evaluateStrength(password: String): PasswordStrengthResult {
        if (password.isEmpty()) {
            return PasswordStrengthResult(0, PasswordStrengthTier.WEAK, 0f)
        }
        var poolSize = 0
        if (password.any { it in 'a'..'z' }) poolSize += 26
        if (password.any { it in 'A'..'Z' }) poolSize += 26
        if (password.any { it in '0'..'9' }) poolSize += 10
        if (password.any { !it.isLetterOrDigit() }) poolSize += 32
        if (poolSize == 0) poolSize = 26

        val entropy = (password.length * (ln(poolSize.toDouble()) / ln(2.0))).toInt().coerceAtLeast(0)
        val tier = when {
            entropy >= 96 -> PasswordStrengthTier.VERY_STRONG
            entropy >= 64 -> PasswordStrengthTier.STRONG
            entropy >= 40 -> PasswordStrengthTier.FAIR
            else -> PasswordStrengthTier.WEAK
        }
        val progress = (entropy / 112f).coerceIn(0.08f, 1f)
        return PasswordStrengthResult(entropy, tier, progress)
    }
}
