package com.omkar.latchgate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader

object AdultBlocklistStore {
    private const val ASSET_NAME = "adult_domains.bin"
    private const val IMPORTED_FILE = "child_imported_domains.bin"
    private const val CHANNEL_ID = "child_protect"
    private const val NOTIF_ID = 94

    @Volatile
    private var builtin: LongArray? = null

    @Volatile
    private var imported: LongArray? = null

    fun ensureLoaded(context: Context) {
        if (builtin == null) {
            synchronized(this) {
                if (builtin == null) {
                    builtin = runCatching {
                        context.assets.open(ASSET_NAME).use { decodeHashDb(it.readBytes()) }
                    }.getOrDefault(LongArray(0))
                }
            }
        }
        if (imported == null) {
            synchronized(this) {
                if (imported == null) {
                    val f = File(context.filesDir, IMPORTED_FILE)
                    imported = if (f.exists()) {
                        runCatching { decodeHashDb(f.readBytes()) }.getOrDefault(LongArray(0))
                    } else LongArray(0)
                }
            }
        }
    }

    fun builtinHashes(context: Context): LongArray {
        ensureLoaded(context)
        return builtin ?: LongArray(0)
    }

    fun importedHashes(context: Context): LongArray {
        ensureLoaded(context)
        return imported ?: LongArray(0)
    }

    fun builtinCount(context: Context): Int = builtinHashes(context).size
    fun importedCount(context: Context): Int = importedHashes(context).size

    /**
     * Parses a user-selected local hosts or plain-domain file, hashes every domain with SHA-256,
     * writes the compact LGAB v1 binary atomically to internal storage, and updates memory.
     */
    fun importHostsStream(context: Context, input: InputStream): Int {
        val sorted = BufferedReader(InputStreamReader(input, Charsets.UTF_8)).useLines { seq ->
            parseHostsLines(seq)
        }
        val encoded = encodeHashDb(sorted)
        val tmp = File(context.filesDir, "$IMPORTED_FILE.tmp")
        val target = File(context.filesDir, IMPORTED_FILE)
        tmp.writeBytes(encoded)
        if (!tmp.renameTo(target)) {
            target.writeBytes(encoded)
            tmp.delete()
        }
        imported = sorted
        return sorted.size
    }

    fun clearImported(context: Context) {
        runCatching { File(context.filesDir, IMPORTED_FILE).delete() }
        imported = LongArray(0)
    }

    /** Calm local notification — never logs or displays the blocked URL or domain. */
    fun notifyBlocked(context: Context) {
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Child Protection", NotificationManager.IMPORTANCE_DEFAULT)
            )
            val open = PendingIntent.getActivity(
                context, 94, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notif = Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.latch)
                .setContentTitle("Restricted site closed")
                .setContentText("LatchGate Child Protection closed a blocked website.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            nm.notify(NOTIF_ID, notif)
        }
    }
}
