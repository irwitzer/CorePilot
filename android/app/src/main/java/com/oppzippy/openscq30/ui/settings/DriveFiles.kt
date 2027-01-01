package com.oppzippy.openscq30.ui.settings

import android.accounts.Account
import android.content.Context
import android.net.Uri
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.json.JSONObject

internal class DriveFiles(
    private val token: String,
    private val open: (URL) -> HttpURLConnection = {
        it.openConnection() as HttpURLConnection
    },
) {
    companion object {
        private val scopes = listOf(Scope("https://www.googleapis.com/auth/drive.file"))
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"

        fun authorize(context: Context, email: String) = Tasks.await(
            Identity.getAuthorizationClient(context).authorize(
                AuthorizationRequest.builder().setAccount(
                    Account(email, "com.google"),
                ).setRequestedScopes(scopes).build(),
            ),
            30,
            TimeUnit.SECONDS,
        )

        fun revoke(context: Context, email: String) {
            Tasks.await(
                Identity.getAuthorizationClient(context).revokeAccess(
                    RevokeAccessRequest.builder().setAccount(Account(email, "com.google")).setScopes(scopes).build(),
                ),
                30,
                TimeUnit.SECONDS,
            )
        }
    }

    private fun request(path: String, data: ByteArray? = null, type: String = "application/json"): ByteArray {
        val connection = open(URL("https://www.googleapis.com/$path"))
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (data != null) {
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(data.size)
                connection.setRequestProperty("Content-Type", type)
                connection.outputStream.use { it.write(data) }
            }
            check(connection.responseCode in 200..299)
            return connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(out.size() + count <= 8 * 1024 * 1024)
                    out.write(buffer, 0, count)
                }
                out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun list(query: String): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        var page = ""
        do {
            val url = "drive/v3/files?fields=nextPageToken,files(id,name)&orderBy=modifiedTime%20desc&q=" +
                Uri.encode("trashed=false and $query") + page
            val response = JSONObject(request(url).decodeToString())
            val items = response.getJSONArray("files")
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                result.add(item.getString("id") to item.getString("name"))
            }
            page = response.optString("nextPageToken").let { if (it.isEmpty()) "" else "&pageToken=" + Uri.encode(it) }
        } while (page.isNotEmpty())
        return result
    }

    fun backups() = list("name contains 'OwlSwitch-'").filter { it.second.endsWith(".owlswitch") }

    fun download(id: String) = request("drive/v3/files/${Uri.encode(id)}?alt=media")

    fun upload(bytes: ByteArray, now: Long, weekly: Boolean) {
        val folder = list("mimeType='$FOLDER_MIME' and name='OwlSwitch' and 'root' in parents").firstOrNull()?.first
            ?: JSONObject(
                request(
                    "drive/v3/files",
                    JSONObject().put("name", "OwlSwitch").put("mimeType", FOLDER_MIME).toString().toByteArray(),
                ).decodeToString(),
            ).getString("id")
        val prefix = if (weekly) "auto" else "manual"
        val meta = JSONObject().put("name", "OwlSwitch-$prefix-$now.owlswitch")
            .put("parents", org.json.JSONArray().put(folder))
        val boundary = UUID.randomUUID().toString()
        val header = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n"
        val body = header.toByteArray() + bytes + "\r\n--$boundary--\r\n".toByteArray()
        val result =
            request("upload/drive/v3/files?uploadType=multipart", body, "multipart/related; boundary=$boundary")
        check(JSONObject(result.decodeToString()).getString("id").isNotBlank())
    }
}
