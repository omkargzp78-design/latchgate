package com.omkar.latchgate

import android.app.Activity
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.Tag

fun nfcAvailability(context: Context): NfcAvailability {
    val adapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
        ?: return NfcAvailability.NOT_SUPPORTED
    return if (adapter.isEnabled) NfcAvailability.ENABLED else NfcAvailability.DISABLED
}

/**
 * Foreground-only NFC tag UID reader.
 * - Uses FLAG_READER_SKIP_NDEF_CHECK so NDEF/payment/ID payloads are never read or parsed.
 * - Never writes to tags.
 * - Emits only a SHA-256 hash of the tag hardware UID.
 */
object NfcReaderController {
    private var lastScanMs = 0L

    fun enable(activity: Activity, onTagHashed: (String) -> Unit): Boolean {
        val adapter = runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull() ?: return false
        if (!adapter.isEnabled) return false
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
        return runCatching {
            adapter.enableReaderMode(
                activity,
                { tag: Tag ->
                    val now = System.currentTimeMillis()
                    if (!shouldAcceptNfcScan(lastScanMs, now)) return@enableReaderMode
                    val hashed = hashNfcTagId(tag.id ?: ByteArray(0))
                    if (hashed.isNotEmpty()) {
                        lastScanMs = now
                        activity.runOnUiThread { onTagHashed(hashed) }
                    }
                },
                flags,
                null
            )
            true
        }.getOrDefault(false)
    }

    fun disable(activity: Activity) {
        val adapter = runCatching { NfcAdapter.getDefaultAdapter(activity) }.getOrNull() ?: return
        runCatching { adapter.disableReaderMode(activity) }
    }
}
