package com.earnreels.app.features.commitment

import java.util.Locale

/**
 * Pure validation and normalization rules for Commitment Mode pledges.
 *
 * Normalization rule:
 * 1. Trims leading and trailing whitespace.
 * 2. Collapses any internal whitespace runs (spaces, tabs, newlines) to a single space.
 * 3. Compares case-insensitively using Locale.ROOT.
 */
object PledgeValidator {

    const val DEFAULT_SUGGESTED_PLEDGE = "I choose to use my time intentionally."
    const val MAX_PLEDGE_LENGTH = 200

    fun normalize(text: String): String {
        return text
            .trim()
            .replace(Regex("\\s+"), " ")
            .lowercase(Locale.ROOT)
    }

    fun sanitizeForStorage(pledge: String): String {
        return pledge.trim().take(MAX_PLEDGE_LENGTH)
    }

    fun isValidPledge(pledge: String): Boolean {
        return normalize(pledge).isNotEmpty()
    }

    fun matchesPledge(savedPledge: String, enteredText: String): Boolean {
        if (!isValidPledge(savedPledge)) return false
        return normalize(savedPledge) == normalize(enteredText)
    }
}
