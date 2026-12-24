package com.example.hizlitv

import android.content.Context
import android.content.Intent
import org.json.JSONObject
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val versionTag: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long
)

object UpdateChecker {

    const val GITHUB_OWNER = "fersahben"
    const val GITHUB_REPO = "fersah-tv-launcher"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    private const val UA = "FeRSaH-TV-Launcher"

    fun getCurrentVersionName(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    fun checkLatestRelease(context: Context): ReleaseInfo? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").trim()
            if (tag.isEmpty()) return null

            val current = getCurrentVersionName(context)
            if (!isNewerVersion(tag, current)) return null

            val notes = json.optString("body", "").trim()
            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            var apkSize = 0L
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name", "")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url", "")
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isNullOrBlank()) return null

            ReleaseInfo(
                versionTag = tag,
                notes = notes.ifEmpty { "Yeni iyileştirmeler ve hata düzeltmeleri içerir." },
                apkUrl = apkUrl,
                sizeBytes = apkSize
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Int) -> Unit
    ): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            val outFile = ApkFileProvider.getUpdateFile(dir)
            if (outFile.exists()) outFile.delete()

            conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
            }
            if (conn.responseCode !in 200..299) return false

            val total = if (conn.contentLength > 0) conn.contentLength.toLong() else release.sizeBytes
            val buf = ByteArray(16 * 1024)
            var downloaded = 0L
            var lastPct = -1

            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        downloaded += n
                        if (total > 0) {
                            val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }
            outFile.exists() && outFile.length() > 100_000L
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    fun launchInstaller(context: Context): Boolean {
        return try {
            val uri = ApkFileProvider.getUpdateUri()
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isNewerVersion(remoteTag: String, localVersion: String): Boolean {
        val rParts = remoteTag.removePrefix("v").removePrefix("V").split(".")
            .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val lParts = localVersion.removePrefix("v").removePrefix("V").split(".")
            .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}
