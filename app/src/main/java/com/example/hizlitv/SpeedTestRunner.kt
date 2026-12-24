package com.example.hizlitv

import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

data class SpeedProgress(
    val phase: String,
    val progressPct: Int,
    val liveMbps: Double,
    val pingMs: Int?,
    val jitterMs: Int?,
    val downloadMbps: Double?,
    val uploadMbps: Double?,
    val isFinished: Boolean = false,
    val error: String? = null
)

object SpeedTestRunner {

    private const val UA = "Mozilla/5.0 (Linux; Android 8.0; TV) AppleWebKit/537.36"

    private val DOWNLOAD_URLS = listOf(
        "https://speed.cloudflare.com/__down?bytes=10000000",
        "https://ash-speed.hetzner.com/100MB.bin",
        "https://proof.ovh.net/files/10Mb.dat",
        "http://speedtest.tele2.net/10MB.zip"
    )

    fun getLocalIpAddress(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "-"
            for (ni in interfaces) {
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress ?: "-"
                    }
                }
            }
            "-"
        } catch (_: Exception) {
            "-"
        }
    }

    fun runTest(cancelled: AtomicBoolean, onUpdate: (SpeedProgress) -> Unit) {
        var pingMs: Int? = null
        var jitterMs: Int? = null
        var downloadMbps: Double? = null
        var uploadMbps: Double? = null

        try {
            // 1. Ping test (4 samples to Cloudflare edge)
            onUpdate(SpeedProgress("Ping ölçülüyor...", 8, 0.0, null, null, null, null))
            val samples = mutableListOf<Long>()
            for (i in 0 until 4) {
                if (cancelled.get()) return
                val t0 = System.nanoTime()
                var conn: HttpURLConnection? = null
                try {
                    conn = (URL("https://www.google.com/generate_204").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 4000
                        readTimeout = 4000
                        requestMethod = "HEAD"
                        useCaches = false
                        setRequestProperty("User-Agent", UA)
                    }
                    conn.responseCode
                    val dt = (System.nanoTime() - t0) / 1_000_000L
                    samples.add(dt)
                } finally {
                    conn?.disconnect()
                }
                onUpdate(SpeedProgress("Ping ölçülüyor...", 8 + (i + 1) * 4, 0.0, samples.minOrNull()?.toInt(), null, null, null))
            }
            if (samples.isEmpty()) {
                onUpdate(SpeedProgress("Bağlantı hatası", 0, 0.0, null, null, null, null, isFinished = true, error = "Sunucuya ulaşılamadı"))
                return
            }
            // Drop first sample (TLS handshake warmup) if we have 4 samples
            val steady = if (samples.size >= 3) samples.drop(1) else samples
            pingMs = steady.average().toInt().coerceAtLeast(1)
            jitterMs = if (steady.size >= 2) {
                steady.zipWithNext { a, b -> abs(a - b) }.average().toInt()
            } else 0

            // 2. Download test (up to 15 MB or 5 seconds max)
            onUpdate(SpeedProgress("İndirme hızı ölçülüyor...", 28, 0.0, pingMs, jitterMs, null, null))
            downloadMbps = measureDownload(cancelled) { pct, mbps ->
                onUpdate(SpeedProgress("İndirme hızı ölçülüyor...", 28 + (pct * 42 / 100), mbps, pingMs, jitterMs, mbps, null))
            }
            if (cancelled.get()) return

            // 3. Upload test (1.5 MB payload — optional fallback if blocked)
            onUpdate(SpeedProgress("Yükleme hızı ölçülüyor...", 72, 0.0, pingMs, jitterMs, downloadMbps, null))
            uploadMbps = try {
                measureUpload(cancelled) { pct, mbps ->
                    onUpdate(SpeedProgress("Yükleme hızı ölçülüyor...", 72 + (pct * 26 / 100), mbps, pingMs, jitterMs, downloadMbps, mbps))
                }
            } catch (_: Exception) {
                null
            }
            if (cancelled.get()) return

            onUpdate(
                SpeedProgress(
                    phase = "Ölçüm Tamamlandı",
                    progressPct = 100,
                    liveMbps = downloadMbps ?: 0.0,
                    pingMs = pingMs,
                    jitterMs = jitterMs,
                    downloadMbps = downloadMbps,
                    uploadMbps = uploadMbps,
                    isFinished = true
                )
            )
        } catch (e: Exception) {
            if (!cancelled.get()) {
                onUpdate(
                    SpeedProgress(
                        phase = "Ölçüm Başarısız",
                        progressPct = 0,
                        liveMbps = 0.0,
                        pingMs = pingMs,
                        jitterMs = jitterMs,
                        downloadMbps = downloadMbps,
                        uploadMbps = uploadMbps,
                        isFinished = true,
                        error = "İnternet bağlantısı kontrol edilsin"
                    )
                )
            }
        }
    }

    private fun measureDownload(
        cancelled: AtomicBoolean,
        onProgress: (Int, Double) -> Unit
    ): Double {
        val targetBytes = 10_000_000L
        val maxDurationMs = 5_000L
        var lastError: Exception? = null

        for (urlStr in DOWNLOAD_URLS) {
            if (cancelled.get()) return 0.0
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 6000
                    requestMethod = "GET"
                    useCaches = false
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", UA)
                    setRequestProperty("Accept", "*/*")
                }
                if (conn.responseCode !in 200..299) {
                    conn.disconnect()
                    continue
                }
                val buf = ByteArray(32 * 1024)
                var totalRead = 0L
                val startNs = System.nanoTime()
                var lastUiNs = startNs

                conn.inputStream.use { input ->
                    while (!cancelled.get()) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        totalRead += n
                        val nowNs = System.nanoTime()
                        val elapsedSec = (nowNs - startNs) / 1_000_000_000.0
                        if (nowNs - lastUiNs > 150_000_000L && elapsedSec > 0.1) {
                            lastUiNs = nowNs
                            val mbps = (totalRead * 8.0) / (elapsedSec * 1_000_000.0)
                            val pctByBytes = ((totalRead * 100) / targetBytes).toInt()
                            val pctByTime = (((nowNs - startNs) / 1_000_000L) * 100 / maxDurationMs).toInt()
                            onProgress(maxOf(pctByBytes, pctByTime).coerceIn(1, 99), mbps)
                        }
                        if ((nowNs - startNs) / 1_000_000L >= maxDurationMs || totalRead >= targetBytes) break
                    }
                }
                if (totalRead > 64 * 1024) {
                    val totalSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                    return (totalRead * 8.0) / (totalSec * 1_000_000.0)
                }
            } catch (e: Exception) {
                lastError = e
            } finally {
                conn?.disconnect()
            }
        }
        throw lastError ?: IllegalStateException("Download failed")
    }

    private fun measureUpload(
        cancelled: AtomicBoolean,
        onProgress: (Int, Double) -> Unit
    ): Double {
        val totalBytes = 1_500_000
        val chunk = ByteArray(32 * 1024) { 0x5A }
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6000
                requestMethod = "POST"
                doOutput = true
                useCaches = false
                setFixedLengthStreamingMode(totalBytes)
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Content-Type", "application/octet-stream")
            }
            var sent = 0
            val startNs = System.nanoTime()
            var lastUiNs = startNs
            conn.outputStream.use { out ->
                while (sent < totalBytes && !cancelled.get()) {
                    val toWrite = minOf(chunk.size, totalBytes - sent)
                    out.write(chunk, 0, toWrite)
                    sent += toWrite
                    val nowNs = System.nanoTime()
                    val elapsedSec = (nowNs - startNs) / 1_000_000_000.0
                    if (nowNs - lastUiNs > 150_000_000L && elapsedSec > 0.08) {
                        lastUiNs = nowNs
                        val mbps = (sent * 8.0) / (elapsedSec * 1_000_000.0)
                        onProgress((sent * 100 / totalBytes).coerceIn(1, 99), mbps)
                    }
                }
                out.flush()
            }
            conn.responseCode
            val totalSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            (sent * 8.0) / (totalSec * 1_000_000.0)
        } finally {
            conn?.disconnect()
        }
    }

    fun qualityLabel(downloadMbps: Double): String = when {
        downloadMbps >= 50.0 -> "4K HDR & Canlı Yayın için Mükemmel"
        downloadMbps >= 25.0 -> "4K Yayın için Çok İyi"
        downloadMbps >= 10.0 -> "Full HD (1080p) Yayın için Uygun"
        downloadMbps >= 4.0 -> "HD (720p) Yayın için Yeterli"
        else -> "Düşük Hız • Bağlantıyı Kontrol Edin"
    }
}
