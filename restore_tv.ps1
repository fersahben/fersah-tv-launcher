# Philips TPM171E (PH7M_EU_5596) Tek Tikla Geri Yukleme (Restore) Scripti
# Devre disi birakilan tum paketleri ve animasyon ayarlarini eski haline getirir.
param(
    [string]$TvIp = "192.168.1.2:5555"
)

$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb connect $TvIp

$packages = @(
    "com.google.android.feedback",
    "com.google.android.tvtutorials",
    "org.droidtv.demome",
    "org.droidtv.nettvrecommender",
    "org.droidtv.usagelogger",
    "com.google.android.tvlauncher",
    "com.google.android.tvrecommendations",
    "com.google.android.leanbacklauncher.recommendations",
    "tv.inscape.tvclient.inscapeacr",
    "org.droidtv.candeebug",
    "org.droidtv.gel",
    "org.droidtv.tv.frameworklogger",
    "com.google.android.partnersetup"
)

foreach ($pkg in $packages) {
    Write-Host "Enabling $pkg ..."
    & $adb -s $TvIp shell pm enable $pkg 2>$null
}

& $adb -s $TvIp shell settings put global window_animation_scale 1.0
& $adb -s $TvIp shell settings put global transition_animation_scale 1.0
& $adb -s $TvIp shell settings put global animator_duration_scale 1.0
& $adb -s $TvIp shell cmd package set-home-activity com.google.android.tvlauncher/.MainActivity 2>$null
Write-Host "Geri yukleme tamamlandi." -ForegroundColor Green
