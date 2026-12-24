# FeRSaH TV Launcher — Değişiklik ve Düzeltme Günlüğü (Changelog)

Bu belge, **FeRSaH** Android TV Launcher için yapılan tüm sürümleri, hata düzeltmelerini ve kullanıcı deneyimi iyileştirmelerini özetler.

---

## v1.4 (24 Aralık 2026) — Philips Ambilight Kontrol Menüsü
### Yeni Özellikler
- **Doğrudan Philips Ambilight API Entegrasyonu (`AmbilightService.kt`, `overlay_ambilight.xml`):**
  - TV içinden `http://127.0.0.1:1925/6/ambilight/...` JointSpace yerel API'sine anlık bağlantı (sıfır gecikme, şifresiz yerel kontrol).
  - **Video Takibi:** `Doğal`, `Standart`, `Canlı`, `Oyun`
  - **Ses Takibi:** `Parlaklık`, `Renkler`, `Parti`, `Ritim`
  - **Sabit Ortam Rengi (Lounge):** `Mavi`, `Kızıl`, `Yeşil`, `Sıcak Beyaz`
  - **Tek Tıkla Işıkları Kapat (OFF)** ve canlı durum göstergesi.
  - **Kontrol Merkezi** alt kare kısayollarından (✨) veya **Ayarlar → Ekran ve Ses → Philips Ambilight Kontrolü** üzerinden 1 tıkla erişim.

---

## v1.3 (24 Aralık 2026) — Ergonomik Kontrol Merkezi Yenilemesi
### Tasarım & Ergonomi Düzeltmeleri
- **Kontrol Merkezi Sol Paneli Sıfır Kaydırma Düzenine Geçirildi:** Aşağı kaydırıldığında taşma ve kesilme oluşturan dikey `ScrollView` kaldırıldı.
- **2 Sütunlu Simetrik Cam Izgara (`overlay_control_center.xml`):**
  - Üst sıra: **Sistem Hızlandırıcı** | **İnternet Hız Testi**
  - Orta sıra: **Duvar Kağıdı** | **Bilgi Kartları**
  - Alt sıra: **Hava Durumu Şehri** | **Gizli Uygulamalar**
  - En alt: **Tüm FeRSaH Ayarları** tam genişlikli kartı (doğrudan 9 kategorili Ayarlar ekranını açar).
- Sağdaki Kontrol Merkezi hapları ile hizalama ve kumanda yön tuşlarıyla (D-pad) geçiş akıcılığı dengelendi.

---

## v1.2 (24 Aralık 2026) — Ayarlar Odak Atlaması Kök Neden Düzeltmesi
### Hata Düzeltmeleri
- **Ayarlar Menüsünde Farklı Kategoriye Atlama Hatası Giderildi (`SettingsController.kt`):**
  - *Sorun:* Bir ayar satırına tıklandığında `removeAllViews()` çağrıldığı anda odak kayboluyor, Android odağı sol kategori menüsüne aktarıyor ve bu da farklı bir kategorinin açılmasına yol açıyordu.
  - *Çözüm:* Aynı kategori yenilenirken görünümler silinmeden **`DetailRowHolder`** ile **yerinde (`in-place`)** güncelleniyor. Ayrıca kategori değişimleri sırasında `suppressNavFocusChange` koruması eklendi.

---

## v1.1 (24 Aralık 2026) — Ayarlar Menüsü Görünüm & Kumanda İyileştirmeleri
### İyileştirmeler
- **Odak ve Kaydırma Konumu Koruma:** Ayar değiştirildiğinde listenin başına dönme sorunu giderildi.
- **Sol / Sağ Panel Kumanda Geçişi:** Sol kategorilerden **▶ (Sağ)** ile ayar satırlarına, ayar satırlarından **◀ (Sol)** ile aktif kategoriye anında geçiş eklendi.
- **Görsel Netlik:**
  - Soldaki 9 kategorinin tamamı tek ekrana kesilmeden sığacak şekilde yeniden ölçeklendirildi.
  - Sağ paneldeki her ayar ayrı yuvarlatılmış cam kart olarak düzenlendi; odaklanan satıra turkuaz kenarlık ve sol vurgu çizgisi eklendi.
  - Varsayılan Android `Switch` yerine TV ekranında yüksek okunurluklu yeşil **`Açık ●`** / gri **`○ Kapalı`** hap anahtarları eklendi.

---

## v1.0 (24 Aralık 2026) — İlk Sürüm (FeRSaH Android TV Launcher)
### Temel Mimari & Performans
- **Sıfır Şişkinlik:** Compose, AppCompat, Material veya Glide olmadan saf Android Views + `RecyclerView` ile düşük RAM'li (1.9 GB) Android 8.0+ TV'ler için geliştirildi (~1.2 MB APK, ~25–30 MB RAM).
- **Akıllı Bellek Yönetimi (`MemoryTrimPolicy`):** Başka bir uygulama (REC TV, YouTube, IPTV vb.) açıldığında duvar kağıdı, bulanık cam ve ikon önbellekleri `onStop` / `onTrimMemory` ile serbest bırakılır.
- **Ortam Modu / Ayarlar Kapanış Koruması:** Ayarlar içinden *Canlı TV* veya *Ortam Modu* açıldığında ana ekran katmanının gizli (`INVISIBLE`) kalması engellendi (`ensureHomeVisibleIfNoOverlay()` + `dispatchKeyEvent`).

### Arayüz & Özellikler
- **Gerçekçi Buzlu Cam Dock (Liquid Glass):** Aktif duvar kağıdının dock altındaki bölgesi 3 geçişli Gaussian benzeri bulanıklaştırma (`GlassBlurHelper`) ile gerçek zamanlı kırılır; 1 veya 2 satır seçilebilir.
- **3 Eşit Boyutlu Dinamik Cam Kart (`AppCardsRepository`):** Dock'ta odaklanan uygulamaya göre anında güncellenir (`Watch Next` desteği + REC TV, YouTube, IPTV, CloudStream, tabii için özelleştirilebilir 3 kısayol kartı).
- **Mavi Vatan Duvar Kağıtları:** 6 adet optimize edilmiş Mavi Vatan fotoğrafı + 1 dakikada bir yumuşak geçişli otomatik değişim.
- **Hava Durumu & Haberler:**
  - **Narlıdere (`38.393, 26.999`) ECMWF** hava durumu (Windy ile aynı ECMWF modeli + rüzgar hızı) ve **hareketli vektörel hava durumu ikonu** (`AnimatedWeatherView`).
  - **Sözcü Son Dakika** canlı RSS haber akışı.
- **Sistem Araçları:**
  - **Sistem Hızlandırıcı (`SystemBooster`):** Arka plan süreçlerini durdurur, önbellek temizler ve kazanılan RAM'i canlı gösterir.
  - **İnternet Hız Testi (`SpeedTestRunner`):** Canlı Ping, Jitter, İndirme (Mbps) ve Yükleme hızı ölçümü.
  - **Gerçek HDMI 1–4 Geçişi (`TvInputHelper`):** `TvInputManager` ile donanımsal HDMI girişlerine doğrudan geçiş.
  - **Home Tuşu Koruması (`HomeKeyService`):** Kısa basma → FeRSaH, Uzun basma → Kontrol Merkezi.
  - **Uyku Zamanlayıcısı, Hızlı Bluetooth Bağlantı, VPN Rozeti, Açılışta Otomatik Uygulama, JSON Yedekle / Geri Yükle.**
- **İlk Kurulum Sihirbazı (`SetupWizardController`):** Yeni bir TV'ye ilk kurulumda 4 adımda otomatik kurulum.
- **GitHub Otomatik Güncelleme (`UpdateChecker` + `ApkFileProvider`):** GitHub Releases üzerinden yeni sürümleri otomatik kontrol edip indirir ve kurar.
- **Özel Marka & Logo:** **FeRSaH** adı, vektörel adaptif uygulama ikonu ve 16:9 Android TV afişi.
- **Philips `TPM171E` Güvenli Hızlandırma & Geri Alma:** Tek tıkla geri alınabilir `restore_tv.ps1` scripti eklendi.
