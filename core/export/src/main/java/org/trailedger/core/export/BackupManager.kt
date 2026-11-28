package org.trailedger.core.export

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.trailedger.core.database.AppDatabase
import org.trailedger.core.database.BackupMetadataEntity
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Local-only backup/restore. No network, no cloud, no account.
 */
class BackupManager(
    private val context: Context,
    private val database: AppDatabase
) {
    @Serializable
    data class Manifest(
        val format: String = "trailedger-backup",
        val schemaVersion: Int = 1,
        val createdAtMillis: Long,
        val appVersion: String = "0.1.0",
        val databaseSha256: String,
        val includesMaps: Boolean
    )

    private val json = Json { prettyPrint = true }

    fun mapDirectory(): File = File(context.filesDir, "maps").apply { mkdirs() }

    suspend fun create(destination: File, includeMaps: Boolean): BackupMetadataEntity =
        withContext(Dispatchers.IO) { createBlocking(destination, includeMaps) }

    private fun createBlocking(destination: File, includeMaps: Boolean): BackupMetadataEntity {
        runCatching<Unit> {
            database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { cursor ->
                cursor.moveToFirst()
            }
            Unit
        }
        val dbFile = File(database.openHelper.writableDatabase.path)
        val dbHash = sha256(dbFile)
        val manifest = Manifest(
            createdAtMillis = System.currentTimeMillis(),
            databaseSha256 = dbHash,
            includesMaps = includeMaps
        )
        ZipOutputStream(FileOutputStream(destination)).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            listOf(dbFile, File("${dbFile.path}-wal"), File("${dbFile.path}-shm")).forEach { file ->
                if (file.exists()) {
                    zip.putNextEntry(ZipEntry("db/${file.name}"))
                    file.copyInto(zip)
                    zip.closeEntry()
                }
            }
            if (includeMaps) {
                mapDirectory().walkTopDown().filter { it.isFile }.forEach { file ->
                    zip.putNextEntry(ZipEntry("maps/${file.relativeTo(mapDirectory()).path}"))
                    file.copyInto(zip)
                    zip.closeEntry()
                }
            }
        }
        return BackupMetadataEntity(
            createdAtMillis = manifest.createdAtMillis,
            appVersion = manifest.appVersion,
            schemaVersion = manifest.schemaVersion,
            sha256 = sha256(destination),
            fileName = destination.name,
            includesMaps = includeMaps,
            sizeBytes = destination.length()
        )
    }

    suspend fun restore(source: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { restoreBlocking(source) }
    }

    private fun restoreBlocking(source: File) {
        val staging = File(context.cacheDir, "restore-${System.currentTimeMillis()}").apply { mkdirs() }
        val stagingRoot = staging.canonicalFile
        ZipFile(source).use { archive ->
            val manifestEntry = archive.getEntry("manifest.json") ?: error("Backup manifest missing")
            val manifest = archive.getInputStream(manifestEntry).use {
                json.decodeFromString<Manifest>(String(it.readBytes(), Charsets.UTF_8))
            }
            require(manifest.format == "trailedger-backup") { "Unsupported backup format" }
            require(manifest.schemaVersion == 1) { "Unsupported backup schema" }

            archive.entries().toList().forEach { entry ->
                if (entry.isDirectory) return@forEach
                val target = File(staging, entry.name).canonicalFile
                require(target == stagingRoot || target.path.startsWith(stagingRoot.path + File.separator)) {
                    "Unsafe backup entry: ${entry.name}"
                }
                target.parentFile?.mkdirs()
                archive.getInputStream(entry).use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                }
            }

            val dbPath = database.openHelper.writableDatabase.path
            val stagedDb = File(staging, "db/${File(dbPath).name}")
            require(stagedDb.exists()) { "Database missing from backup" }
            require(sha256(stagedDb) == manifest.databaseSha256) { "Backup checksum mismatch" }

            AppDatabase.closeAndReset()
            val dbFile = File(dbPath)
            stagedDb.copyTo(dbFile, overwrite = true)
            listOf("wal", "shm").forEach { suffix ->
                val staged = File(staging, "db/${dbFile.name}-$suffix")
                val target = File("${dbFile.path}-$suffix")
                if (staged.exists()) staged.copyTo(target, overwrite = true) else target.delete()
            }
            if (manifest.includesMaps) {
                val stagedMaps = File(staging, "maps")
                if (stagedMaps.exists()) stagedMaps.copyRecursively(mapDirectory(), overwrite = true)
            }
            staging.deleteRecursively()
        }
    }

    private fun File.copyInto(output: java.io.OutputStream) {
        BufferedInputStream(FileInputStream(this)).use { it.copyTo(output) }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        BufferedInputStream(FileInputStream(file)).use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
