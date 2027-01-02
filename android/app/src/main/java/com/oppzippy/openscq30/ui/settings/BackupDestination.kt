package com.oppzippy.openscq30.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONArray

internal class LinkedFileChanged : Exception()

internal const val DRIVE_AUTHORITY = "com.google.android.apps.docs.storage"

internal class BackupDestination(private val context: Context, val drive: Boolean) {
    private val resolver = context.contentResolver
    private val grants = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    private val config = context.getSharedPreferences(if (drive) "owlswitch-drive" else "corepilot-backup", 0)
    private val secretPurpose = if (drive) "drive" else "local"
    val location get() = config.getString("folder", null)
    val last get() = config.getLong("last", 0)
    val failed get() = config.getBoolean("failed", false)
    val account get() = config.getString("account", null)
    val success get() = maxOf(last, config.getLong("manual", 0))
    val protected get() = config.contains("secret")
    val weeklyConflict get() = config.getBoolean("weekly-conflict", false)

    val linkedFile: Uri? get() = config.getString("linked", null)?.let(Uri::parse)
    val linkedName get() = config.getString("linked-name", null)
    val linkedProtected get() = config.getBoolean("linked-protected", false)

    fun unlink() {
        val uri = linkedFile ?: return
        check(
            config.edit().remove("linked").remove("linked-protected").remove("linked-hash").remove("linked-name")
                .putBoolean("failed", false).commit(),
        )
        runCatching { resolver.releasePersistableUriPermission(uri, grants) }
    }

    // Only overwrite the dedicated document created here, never a manually selected import.
    fun saveLinked(file: Uri, bytes: ByteArray, encrypted: Boolean, create: Boolean) {
        require(drive && file.authority == DRIVE_AUTHORITY && file.toString() != location)
        if (create) {
            require(linkedFile == null)
            resolver.takePersistableUriPermission(file, grants)
        } else {
            require(file == linkedFile && (!linkedProtected || encrypted))
            if (digest(file) != config.getString("linked-hash", null)) throw LinkedFileChanged()
        }
        try {
            write(file, bytes)
            val name = linkedName ?: runCatching {
                val column = android.provider.OpenableColumns.DISPLAY_NAME
                resolver.query(file, arrayOf(column), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull()
            check(
                config.edit().putString("linked-name", name)
                    .putString("linked", file.toString()).putBoolean("linked-protected", encrypted)
                    .putString("linked-hash", digest(bytes)).commit(),
            )
        } catch (e: Exception) {
            if (create) runCatching { resolver.releasePersistableUriPermission(file, grants) }
            throw e
        }
    }

    private fun digest(bytes: ByteArray): String = android.util.Base64.encodeToString(
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes),
        android.util.Base64.NO_WRAP,
    )

    private fun digest(file: Uri): String {
        val hash = java.security.MessageDigest.getInstance("SHA-256")
        requireNotNull(resolver.openInputStream(file)).use { input ->
            val buf = ByteArray(8192)
            var size = 0
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                size += n
                require(size <= 8 * 1024 * 1024)
                hash.update(buf, 0, n)
            }
        }
        return android.util.Base64.encodeToString(hash.digest(), android.util.Base64.NO_WRAP)
    }

    fun connected(email: String) {
        require(account == null || account == email)
        check(config.edit().putString("account", email).commit())
    }

    fun disconnectAccount() {
        check(config.edit().remove("account").putBoolean("failed", false).commit())
    }

    fun manualSuccess(now: Long) {
        config.edit().putLong("manual", now).putBoolean("failed", false).apply()
    }

    fun upload(files: DriveFiles, data: String, password: CharArray?, weekly: Boolean, now: Long) {
        require(drive && account != null)
        val secret = if (weekly && password != null) {
            ArchiveProtection.protect(password.concatToString().toByteArray(), secretPurpose)
        } else {
            null
        }
        files.upload(ArchiveProtection.export(data, password), now, weekly)
        if (weekly) {
            val old = location
            check(
                config.edit().putString("folder", "drive://OwlSwitch").putString("secret", secret)
                    .remove("weekly-digest").remove("weekly-conflict")
                    .putString("hash", fingerprint(data)).putLong("last", now).putBoolean("failed", false).commit(),
            )
            if (old?.startsWith("content:") == true) {
                runCatching { resolver.releasePersistableUriPermission(Uri.parse(old), grants) }
            }
        } else {
            manualSuccess(now)
        }
    }

    fun stopWeekly() {
        val old = location
        check(
            config.edit().remove("folder").remove("secret").remove("copies").remove("hash").remove("last")
                .remove("weekly-digest").remove("weekly-conflict")
                .putLong("manual", success).putBoolean("failed", false).commit(),
        )
        if (old?.startsWith("content:") == true) {
            runCatching { resolver.releasePersistableUriPermission(Uri.parse(old), grants) }
        }
    }

    fun disable() {
        unlink()
        val old = location
        check(config.edit().clear().commit())
        if (old != null) runCatching { resolver.releasePersistableUriPermission(Uri.parse(old), grants) }
    }

    private fun target(base: Uri, now: Long): Uri {
        if (!DocumentsContract.isTreeUri(base)) return base
        val parent = DocumentsContract.buildDocumentUriUsingTree(base, DocumentsContract.getTreeDocumentId(base))
        return requireNotNull(
            DocumentsContract.createDocument(
                resolver,
                parent,
                "application/octet-stream",
                "OwlSwitch-auto-$now.owlswitch",
            ),
        )
    }

    private fun record(base: Uri, uri: Uri, now: Long, hash: String, secret: String?, written: String?) {
        val old = location
        val history = if (old == base.toString()) JSONArray(config.getString("copies", "[]")) else JSONArray()
        val expired = mutableListOf<String>()
        if (DocumentsContract.isTreeUri(base)) {
            history.put(uri.toString())
            while (history.length() > 10) expired.add(history.remove(0).toString())
        }
        check(
            config.edit().putString("folder", base.toString()).putString("copies", history.toString())
                .putString("secret", secret).putString("hash", hash).putLong("last", now)
                .putString("weekly-digest", written).remove("weekly-conflict")
                .putBoolean("failed", false).commit(),
        )
        // Only rotate exact document IDs created by this installation. Never
        // enumerate the user's folder or delete manual exports by filename.
        expired.forEach { runCatching { DocumentsContract.deleteDocument(resolver, Uri.parse(it)) } }
        if (old != null && old != base.toString()) {
            runCatching { resolver.releasePersistableUriPermission(Uri.parse(old), grants) }
        }
    }

    fun configure(uri: Uri, data: String, password: CharArray?, now: Long) {
        require((uri.authority == DRIVE_AUTHORITY) == drive && uri != linkedFile)
        val secret = password?.let { ArchiveProtection.protect(it.concatToString().toByteArray(), secretPurpose) }
        val bytes = ArchiveProtection.export(data, password)
        resolver.takePersistableUriPermission(uri, grants)
        try {
            saveCopy(uri, bytes, now, fingerprint(data), secret)
        } catch (e: Exception) {
            if (location != uri.toString()) runCatching { resolver.releasePersistableUriPermission(uri, grants) }
            throw e
        }
    }

    private fun saveCopy(base: Uri, bytes: ByteArray, now: Long, hash: String, secret: String?) {
        // A Drive document is updated in place. Local directory backups always get a new file.
        require(base != linkedFile)
        val file = target(base, now)
        val previous = config.getString("weekly-digest", null)
        if (drive && file.toString() == location && previous != null && digest(file) != previous) {
            config.edit().putBoolean("weekly-conflict", true).apply()
            throw LinkedFileChanged()
        }
        try {
            write(file, bytes)
            record(base, file, now, hash, secret, if (drive && file == base) digest(bytes) else null)
        } catch (e: Exception) {
            if (file != base) runCatching { DocumentsContract.deleteDocument(resolver, file) }
            throw e
        }
    }

    fun write(file: Uri, bytes: ByteArray) {
        requireNotNull(resolver.openOutputStream(file, "wt")).use { it.write(bytes) }
        // Verify provider contents before recording a successful backup.
        check(digest(file) == digest(bytes))
    }

    fun due(now: Long) = location != null && archiveDue(now, last)

    fun weekly(data: String, now: Long) {
        val uri = location?.let(Uri::parse) ?: return
        val hash = fingerprint(data)
        if (hash == config.getString("hash", null)) return
        val secret = config.getString("secret", null)
        val pass = secret?.let { ArchiveProtection.recover(it, secretPurpose).toString(Charsets.UTF_8).toCharArray() }
        try {
            if (drive && uri.scheme == "drive") {
                val auth = DriveFiles.authorize(context, requireNotNull(account))
                upload(DriveFiles(requireNotNull(auth.accessToken)), data, pass, true, now)
            } else {
                saveCopy(uri, ArchiveProtection.export(data, pass), now, hash, secret)
            }
        } finally {
            pass?.fill('\u0000')
        }
    }

    fun failure() = config.edit().putBoolean("failed", true).apply()
}
