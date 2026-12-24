# FeRSaH — Ultra Hafif Android TV Launcher

Düşük RAM'li ve eski Android TV cihazları (Android 8.0+ / API 26+) için sıfır şişkinlikle (saf Android Views + `RecyclerView`, Compose/AppCompat/Glide olmadan) geliştirilmiş **tvOS Liquid Glass** tasarımlı, reklamsız ve hızlı Android TV ana ekranı.

## Öne Çıkan Özellikler
- **Gerçekçi Buzlu Cam Dock (Liquid Glass):** Aktif duvar kağıdını 3 geçişli bulanıklaştırma ile dock arkasına gerçek zamanlı yansıtır (1 satır veya 2 satır seçimi).
- **3 Eşit Dinamik Cam Kart:** Dock'ta seçilen uygulamaya göre anında güncellenir (`Watch Next`, REC TV / YouTube / IPTV / CloudStream / tabii özel kısayolları; OK uzun bas ile düzenlenebilir). Giriş/Ayarlar seçiliyken **Narlıdere ECMWF Hava Durumu (hareketli vektör ikonlu)**, **Sözcü Son Dakika** ve **Sistem & Bellek** kartlarını gösterir.
- **Mavi Vatan Duvar Kağıtları:** 6 adet optimize edilmiş Mavi Vatan fotoğrafı, her 1 dakikada bir yumuşak geçişle otomatik değişir.
- **Kontrol Merkezi & İki Panelli Ayarlar:**
  - **Sistem Hızlandırıcı:** Arka plan servislerini durdurur, önbellek temizler ve kazanılan RAM'i gösterir.
  - **İnternet Hız Testi:** Canlı Ping, Jitter, İndirme ve Yükleme (Mbps) ölçümü.
  - **Gerçek HDMI 1–4 Geçişi (`TvInputManager`), Uyku Zamanlayıcısı, Hızlı Bluetooth Bağlantı, VPN Rozeti, JSON Yedekle/Geri Yükle.**
  - **Home Tuşu Koruması (`HomeKeyService`):** Kısa basma → FeRSaH, Uzun basma → Kontrol Merkezi.
  - **İlk Kurulum Sihirbazı:** Başka bir TV'ye ilk kurulumda 4 adımda otomatik rehberlik.
- **GitHub Otomatik Güncelleme (OTA):** Açılışta ve *Ayarlar → Hakkında → Güncellemeleri kontrol et* üzerinden GitHub Releases'ı kontrol eder, yeni sürüm varsa uyarı verir, APK'yı indirip kendini günceller.

## Yeni Güncelleme Yayınlama (OTA)
1. `app/build.gradle.kts` içinde `versionCode` (örn. `2`) ve `versionName` (örn. `"1.1"`) değerlerini artırın.
2. Release APK'yı derleyin:
   ```powershell
   .\gradlew.bat assembleRelease
   Copy-Item -Force app\build\outputs\apk\release\app-release.apk FeRSaH-TV-Launcher.apk
   ```
3. GitHub'da **Releases → Draft a new release** bölümünden yeni tag (örn. `v1.1`) oluşturup `FeRSaH-TV-Launcher.apk` dosyasını ekleyin ve yayınlayın.
4. TV'deki **FeRSaH** yeni sürümü otomatik algılayıp **"İndir ve Güncelle"** penceresini gösterecektir.
