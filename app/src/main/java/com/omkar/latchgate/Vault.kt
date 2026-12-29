package com.omkar.latchgate

import android.app.Application
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.room.Room
import com.google.crypto.tink.Aead
import com.google.crypto.tink.integration.android.AndroidKeystoreKmsClient
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

private const val ALIAS = "latchgate.v1"
private val contextBytes = "com.omkar.latchgate/vault/v1".toByteArray()

private fun deviceAead(): Aead {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    if (!store.containsAlias(ALIAS)) {
        val spec = KeyGenParameterSpec.Builder(ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }.generateKey()
    }
    return AndroidKeystoreKmsClient().getAead("android-keystore://$ALIAS")
}

data class Preferences(val hasCompletedIntro: Boolean = false, val paused: Boolean = false, val extra: String = "{}")
private data class Vault(val key: ByteArray, val preferences: Preferences)

private class VaultSerializer(private val aead: Aead) : Serializer<Vault> {
    override val defaultValue = Vault(byteArrayOf(), Preferences())

    override suspend fun readFrom(input: InputStream): Vault {
        val bytes = aead.decrypt(input.readBytes(), contextBytes)
        try {
            require(bytes.size >= 34)
            return Vault(bytes.copyOfRange(0, 32), Preferences(bytes[32].toInt() == 1, bytes[33].toInt() == 1,
                if (bytes.size > 34) String(bytes, 34, bytes.size - 34, Charsets.UTF_8) else "{}"))
        } finally { bytes.fill(0) }
    }

    override suspend fun writeTo(t: Vault, output: OutputStream) {
        require(t.key.size == 32)
        val bytes = t.key.copyOf(34) + t.preferences.extra.toByteArray()
        if (t.preferences.hasCompletedIntro) bytes[32] = 1
        if (t.preferences.paused) bytes[33] = 1
        try { output.write(aead.encrypt(bytes, contextBytes)) }
        finally { bytes.fill(0) }
    }
}

class Repository private constructor(
    private val app: Application,
    private val vault: DataStore<Vault>,
    val dao: GateDao
) {
    val preferences = vault.data.map { it.preferences }

    suspend fun update(change: (Preferences) -> Preferences) {
        vault.updateData { it.copy(preferences = change(it.preferences)) }
    }

    fun databaseSizeBytes(): Long {
        val base = app.getDatabasePath("gate.db")
        return listOf(base, base.resolveSibling("gate.db-wal"), base.resolveSibling("gate.db-shm"))
            .sumOf { if (it.exists()) it.length() else 0L }
    }

    fun syncWidgets() {
        WidgetUpdater.refresh(app)
        TileSync.refresh(app)
    }

    suspend fun syncReminders() {
        ReminderScheduler.rescheduleAll(app, this)
    }

    suspend fun applyRetention() {
        val days = preferences.first().number("retentionDays").toInt()
        val cutoffMs = retentionCutoffMillis(days, System.currentTimeMillis()) ?: return
        val cutoffDate = retentionCutoffDateKey(days, java.time.LocalDate.now()) ?: return
        dao.pruneImpulsesBefore(cutoffMs)
        dao.pruneFocusBefore(cutoffDate)
        dao.pruneIntentionsBefore(cutoffMs)
    }

    companion object {
        suspend fun open(app: Application): Repository {
            val store = DataStoreFactory.create(VaultSerializer(deviceAead())) {
                app.filesDir.resolve("datastore/latch.bin")
            }
            val state = store.updateData {
                if (it.key.isNotEmpty()) it else {
                    check(!app.getDatabasePath("gate.db").exists())
                    it.copy(key = ByteArray(32).also(SecureRandom()::nextBytes))
                }
            }
            System.loadLibrary("sqlcipher")
            val database = Room.databaseBuilder(app, GateDatabase::class.java, "gate.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .openHelperFactory(SupportOpenHelperFactory(state.key.copyOf()))
                .build()
            database.openHelper.writableDatabase
            val repo = Repository(app, store, database.dao())
            if (!repo.preferences.first().on("beta5Backfill")) {
                repo.dao.backfillVerifiedCompletions()
                repo.update { it.set("beta5Backfill", true) }
            }
            return repo
        }
    }
}

class LatchApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val repository by lazy { scope.async { Repository.open(this@LatchApp) } }
}
