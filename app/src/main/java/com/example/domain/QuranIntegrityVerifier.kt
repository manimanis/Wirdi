package com.example.domain

import java.security.MessageDigest

/**
 * Cryptographic SHA-256 verifier for the Quranic text dataset to certify
 * integrity and guarantee zero unintended alteration of Uthmani verses.
 */
object QuranIntegrityVerifier {

    fun computeSha256(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(content.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    fun formatShortFingerprint(fullHash: String): String {
        if (fullHash.length < 16) return fullHash
        return "${fullHash.take(12).uppercase()}…${fullHash.takeLast(8).uppercase()}"
    }
}
