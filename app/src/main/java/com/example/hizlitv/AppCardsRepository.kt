package com.example.hizlitv

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PreviewCardData(
    val tagLeft: String,
    val tagRight: String,
    val title: String,
    val subtitle: String,
    val slotIndex: Int, // 0, 1, 2 for editable app slots; -1 for system/default cards
    val targetPackage: String? = null,
    val deepLinkUri: String? = null,
    val isEditableSlot: Boolean = false
)

class AppCardsRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("hizli_tv_app_cards", Context.MODE_PRIVATE)
    private val trLocale = Locale.forLanguageTag("tr-TR")
    private val lastTimeFmt = SimpleDateFormat("HH:mm • d MMM", trLocale)

    fun recordAppLaunch(packageName: String) {
        val count = prefs.getInt("cnt_$packageName", 0) + 1
        prefs.edit()
            .putLong("last_$packageName", System.currentTimeMillis())
            .putInt("cnt_$packageName", count)
            .apply()
    }

    fun getLastUsedText(packageName: String): String {
        val ts = prefs.getLong("last_$packageName", 0L)
        val count = prefs.getInt("cnt_$packageName", 0)
        return if (ts > 0L) {
            "Son: ${lastTimeFmt.format(Date(ts))} ($count kez)"
        } else {
            "Henüz açılmadı"
        }
    }

    fun setCustomSlot(packageName: String, slotIndex: Int, title: String) {
        val key = "slot_${packageName}_$slotIndex"
        if (title.isBlank()) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, title.trim()).apply()
        }
    }

    fun getCustomSlot(packageName: String, slotIndex: Int): String? {
        return prefs.getString("slot_${packageName}_$slotIndex", null)
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * Queries official Android TV Watch Next & Preview Programs for [packageName].
     * Returns up to 3 items if the app publishes them (e.g. YouTube, Netflix).
     */
    fun querySystemPrograms(packageName: String, appLabel: String): List<PreviewCardData> {
        val results = mutableListOf<PreviewCardData>()
        val uris = listOf(
            Uri.parse("content://android.media.tv/watch_next_program") to "İZLEMEYE DEVAM ET",
            Uri.parse("content://android.media.tv/preview_program") to "ÖNERİLEN"
        )
        for ((uri, badge) in uris) {
            if (results.size >= 3) break
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf("title", "short_description", "intent_uri", "package_name"),
                    "package_name = ?",
                    arrayOf(packageName),
                    "_id DESC"
                )?.use { c ->
                    while (c.moveToNext() && results.size < 3) {
                        val title = c.getString(0)?.trim().orEmpty()
                        val desc = c.getString(1)?.trim().orEmpty()
                        val intentUri = c.getString(2)?.trim()
                        if (title.isNotEmpty()) {
                            results.add(
                                PreviewCardData(
                                    tagLeft = badge,
                                    tagRight = appLabel,
                                    title = title,
                                    subtitle = desc.ifEmpty { "İzlemek için OK'a basın" },
                                    slotIndex = results.size,
                                    targetPackage = packageName,
                                    deepLinkUri = intentUri,
                                    isEditableSlot = false
                                )
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Permission or provider unavailable on this TV build; fall back gracefully
            }
        }
        return results
    }

    /**
     * Builds exactly 3 equal-sized preview cards for the focused [app].
     * Priority:
     * 1. Official Android TV Watch Next / Preview Programs (if available for that app)
     * 2. User's custom saved slots + smart app-specific presets (REC TV, YouTube, IPTV, CloudStream, tabii, etc.)
     */
    fun getCardsForApp(app: AppEntry): List<PreviewCardData> {
        val pkg = app.packageName
        val label = app.label
        val upperLabel = label.uppercase(trLocale)

        val sysItems = querySystemPrograms(pkg, label)
        if (sysItems.size >= 3) return sysItems.take(3)

        val defaults = defaultPresetsFor(pkg, label)
        val cards = mutableListOf<PreviewCardData>()
        cards.addAll(sysItems)

        var idx = cards.size
        while (cards.size < 3) {
            val customTitle = getCustomSlot(pkg, idx)
            val preset = defaults[idx]
            val title = customTitle ?: preset.first
            val sub = if (customTitle != null) {
                "Kayıtlı kısayol • Uzun bas: Düzenle"
            } else {
                preset.second
            }
            cards.add(
                PreviewCardData(
                    tagLeft = "$upperLabel • ${idx + 1}/3",
                    tagRight = if (customTitle != null) "Kayıtlı" else preset.third,
                    title = title,
                    subtitle = sub,
                    slotIndex = idx,
                    targetPackage = pkg,
                    deepLinkUri = if (customTitle == null) preset.fourth else null,
                    isEditableSlot = true
                )
            )
            idx++
        }
        return cards
    }

    private data class Quad(val first: String, val second: String, val third: String, val fourth: String?)

    private fun defaultPresetsFor(pkg: String, label: String): List<Quad> {
        val lastUsed = getLastUsedText(pkg)
        return when {
            pkg == "com.rectv.shot" || label.contains("rec", ignoreCase = true) -> listOf(
                Quad("Son İzlenen Yayın", "$lastUsed • Uzun bas: İsim ver", "Devam Et", null),
                Quad("Canlı TV & Spor", "Hızlı aç • Uzun bas: Kanal adı ekle", "Canlı", null),
                Quad("Dizi & Film Arşivi", "Hızlı aç • Uzun bas: Dizi adı ekle", "VOD", null)
            )
            pkg == "com.google.android.youtube.tv" -> listOf(
                Quad("YouTube Ana Sayfa", "$lastUsed", "Keşfet", "https://www.youtube.com/tv"),
                Quad("Müzik & Canlı", "YouTube Müzik akışını aç", "Müzik", "https://www.youtube.com/tv#/browse?c=FEtrending"),
                Quad("YouTube Arama", "Video veya kanal ara", "Ara", "https://www.youtube.com/tv#/search")
            )
            pkg.contains("iptv", ignoreCase = true) || label.contains("iptv", ignoreCase = true) -> listOf(
                Quad("Son İzlenen Kanal", "$lastUsed • Uzun bas: Kanal adı", "Canlı", null),
                Quad("Spor & Belgesel", "Hızlı aç • Uzun bas: Düzenle", "Favori", null),
                Quad("Film & Dizi Listesi", "Hızlı aç • Uzun bas: Düzenle", "VOD", null)
            )
            pkg.contains("cloudstream", ignoreCase = true) -> listOf(
                Quad("İzlemeye Devam Et", "$lastUsed • Uzun bas: Dizi adı", "Devam", null),
                Quad("Favori Diziler", "Hızlı aç • Uzun bas: Düzenle", "Dizi", null),
                Quad("Yeni Filmler", "Hızlı aç • Uzun bas: Düzenle", "Film", null)
            )
            pkg.contains("tabii", ignoreCase = true) -> listOf(
                Quad("tabii • Devam Et", "$lastUsed • Uzun bas: İsim ver", "Devam", null),
                Quad("TRT Canlı Yayınlar", "Hızlı aç • Uzun bas: Düzenle", "Canlı", null),
                Quad("Orijinal Diziler", "Hızlı aç • Uzun bas: Düzenle", "Dizi", null)
            )
            else -> listOf(
                Quad("$label Aç", lastUsed, "Hızlı Aç", null),
                Quad("Favori Kısayol 1", "OK Uzun Bas ile isim ekleyebilirsiniz", "Kısayol", null),
                Quad("Favori Kısayol 2", "OK Uzun Bas ile isim ekleyebilirsiniz", "Kısayol", null)
            )
        }
    }

    fun buildLaunchIntent(card: PreviewCardData): Intent? {
        if (!card.deepLinkUri.isNullOrBlank()) {
            try {
                val parsed = if (card.deepLinkUri.startsWith("intent:")) {
                    Intent.parseUri(card.deepLinkUri, Intent.URI_INTENT_SCHEME)
                } else {
                    Intent(Intent.ACTION_VIEW, Uri.parse(card.deepLinkUri)).apply {
                        if (!card.targetPackage.isNullOrBlank()) setPackage(card.targetPackage)
                    }
                }
                parsed.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return parsed
            } catch (_: Exception) {
            }
        }
        return null
    }
}
