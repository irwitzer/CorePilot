package com.oppzippy.openscq30.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONArray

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

    fun connected(email: String) {
        require(account == null || account == email)
        check(config.edit().putString("account", email).commit())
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
        val email = account
        val time = success
        disable()
        if (email != null) connected(email)
        manualSuccess(time)
    }

    fun disable() {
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

    private fun record(base: Uri, uri: Uri, now: Long, hash: String, secret: String?) {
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
        require((uri.authority == DRIVE_AUTHORITY) == drive)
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
        val file = target(base, now)
        try {
            write(file, bytes)
            record(base, file, now, hash, secret)
        } catch (e: Exception) {
            if (file != base) runCatching { DocumentsContract.deleteDocument(resolver, file) }
            throw e
        }
    }

    fun write(file: Uri, bytes: ByteArray) {
        requireNotNull(resolver.openOutputStream(file, "wt")).use { it.write(bytes) }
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
