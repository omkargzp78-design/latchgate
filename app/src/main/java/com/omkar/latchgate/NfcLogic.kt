package com.omkar.latchgate

import java.security.MessageDigest

enum class NfcAvailability {
    NOT_SUPPORTED,
    DISABLED,
    ENABLED
}

/**
 * Hashes an NFC tag's hardware UID locally using SHA-256 so LatchGate never stores raw UID bytes
 * and never reads NDEF content, payment cards, or identity card records.
 */
fun hashNfcTagId(uidBytes: ByteArray): String {
    if (uidBytes.isEmpty()) return ""
    val digest = MessageDigest.getInstance("SHA-256").digest(uidBytes)
    val sb = StringBuilder(32)
    for (i in 0 until 16) {
        sb.append("%02x".format(digest[i]))
    }
    return sb.toString()
}

fun shortTagLabel(hashedTagId: String): String =
    if (hashedTagId.length >= 8) "Tag ${hashedTagId.take(8).uppercase()}" else "Registered tag"

fun shouldAcceptNfcScan(lastScanMillis: Long, nowMillis: Long, debounceMs: Long = 3000L): Boolean =
    lastScanMillis <= 0L || (nowMillis - lastScanMillis) >= debounceMs
