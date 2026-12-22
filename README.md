<p align="center">
  <img src="assets/banner.svg" alt="Arah — Turn-by-Turn Navigation for REDMI Watch 6 Active" width="100%" />
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%208%2B%20(API%2026–35)-2E8BFF?style=flat-square&logo=android&logoColor=white" alt="Android 8+" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.0%20%2B%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin Compose" />
  <img src="https://img.shields.io/badge/Watch-REDMI%20Watch%206%20Active-141821?style=flat-square" alt="REDMI Watch 6 Active" />
  <img src="https://img.shields.io/badge/Maps-Mapbox%20%2F%20OpenFreeMap-BCE86C?style=flat-square&labelColor=1B3304" alt="Maps" />
</p>

# Arah

**Arah** adalah aplikasi navigasi belokan (*turn-by-turn*) Android native untuk **REDMI Watch 6 Active** (`miwear.watch.q65agl`).

REDMI Watch 6 Active tidak mendukung aplikasi pihak ketiga di Mi Fitness (fitur `thirdparty_app` tidak tersedia di konfigurasi produknya), sehingga tidak ada aplikasi peta yang bisa dijalankan langsung di jam. **Arah** menyelesaikan keterbatasan ini dengan dua kanal yang berjalan bersamaan:

1. **Notifikasi Belokan per Manuver (Getar di Jam):** setiap belokan dikirim sebagai **notifikasi baru** pada channel prioritas tinggi (`arah_turns_v1`) dengan Mini-HUD progres (`[====----] 50% · 2.4 km · 6 mnt`), sehingga Mi Fitness meneruskannya ke jam dan jam bergetar tepat sebelum belokan.
2. **Live HUD di Widget Musik Jam (Real-Time Tanpa Spam Getar):** memanfaatkan Android `MediaSession` untuk memperbarui jarak belokan (`180 m → 150 m → 120 m`), nama jalan, dan progress bar perjalanan secara *live* di widget Musik bawaan jam — lengkap dengan **pass-through kontrol musik** agar tombol Play/Pause/Next/Prev tetap mengontrol Spotify / YouTube Music.

---

## Fitur Utama

- **2030 Ceramic Neumorphism + AMap-Inspired HUD:** peta layar penuh *edge-to-edge*, ikon vektor geometris kustom (tanpa emoji), kontrol zoom & recenter mengambang, HUD belokan kontras tinggi, serta dock telemetri dengan bar kontrol musik cepat.
- **Peta Mapbox Day/Night + Fallback OpenFreeMap:** mendukung `mapbox://styles/mapbox/navigation-day-v1` dan `navigation-night-v1` via MapLibre `WellKnownTileServer.Mapbox` (token disimpan aman di `.env`), dengan fallback otomatis ke OpenFreeMap gratis jika token kosong.
- **Pencarian Lokal Terdekat Dulu:** pencarian Photon diprioritaskan dalam radius ~40 km dari posisi GPS (`bbox` + urut jarak terdekat) sebelum melebar ke wilayah Indonesia, lengkap dengan badge jarak pada tiap hasil.
- **Mode Kendaraan Lengkap:** Motor (`motorcycle`), Mobil (`auto`), Sepeda (`bicycle`), dan Jalan Kaki (`pedestrian`) via Valhalla FOSSGIS.
- **Mesin Navigasi Murni & Teruji:** `NavigationEngine` terpisah murni di Kotlin dengan unit test untuk proyeksi polyline, ambang peringatan `EARLY`/`NOW` adaptif kecepatan, deteksi keluar rute + hitung ulang otomatis, dan deteksi kedatangan.
- **Simulator Rute Khusus Debug:** pada build `debug`, tersedia tombol **Simulasi 10 m/s** untuk menguji alur notifikasi dan Live HUD ke jam tanpa harus berkendara (otomatis tidak ikut di build `release`).

---

## Arsitektur & Stack

| Lapisan | Teknologi | Peran |
|---|---|---|
| UI & Desain | Kotlin, Jetpack Compose, Material3, `NeuComponents`, `ArahIcons` | Antarmuka neumorphism kustom, AMap-style HUD, Setup Jam |
| Peta | MapLibre Android 11.8.0 + Mapbox / OpenFreeMap | Rendering vektor 60 fps, tema siang/malam otomatis |
| Rute | Valhalla FOSSGIS (`valhalla1.openstreetmap.de`) | Routing gratis tanpa key, mode motor & manuver terstruktur |
| Pencarian | Photon Komoot (`photon.komoot.io`) | Autocomplete berbasis OSM dengan `bbox` lokal & debounce 450 ms |
| Lokasi | `LocationManager` (`FUSED` Android 12+, `GPS` di bawahnya) | Foreground service lokasi tanpa ketergantungan Google Play Services |
| Sinkronisasi Jam | `Notifier` (`arah_turns_v1`) + `WatchMediaHud` (`MediaSession`) | Notifikasi getar per belokan + Live HUD real-time di widget Musik |

```text
app/src/main/java/tech/kousozo/arah/
├── core/      Geo (haversine, proyeksi segmen), Polyline6, ApiResult, SimpleLocationListener
├── domain/    Route, Maneuver, NavigationEngine (pure Kotlin), InstructionText (ID)
├── data/      PhotonGeocoder (local-first bbox), ValhallaRouter, Network (OkHttp)
├── nav/       NavigationService, NavSession, WatchMediaHud (MediaSession + pass-through)
├── notify/    Notifier (channel getar belokan vs channel senyap foreground)
├── settings/  AppSettings (SharedPreferences)
└── ui/        Theme, NeuComponents, ArahIcons, MapPane, ArahApp, SetupScreen, MainViewModel
app/src/debug/ DebugRouteSimulator (khusus build debug, stub kosong di src/release)
app/src/test/  Unit test Geo, Polyline, InstructionText, NavigationEngine, ValhallaParse
```

---

## Konfigurasi Environment (`.env`)

Token Mapbox **tidak disimpan di kode sumber**. Salin `.env.example` menjadi `.env` (sudah masuk `.gitignore`):

```bash
cp .env.example .env
```

Isi file `.env`:

```env
# Opsional: Mapbox public token (pk.*) untuk style navigation-day-v1 & navigation-night-v1.
# Jika dikosongkan, Arah otomatis menggunakan OpenFreeMap gratis tanpa key.
ARAH_MAPBOX_TOKEN=pk.your_public_mapbox_token_here

# Opsional: kontak untuk User-Agent request ke Photon/Valhalla publik.
ARAH_CONTACT=https://github.com/fk0u/arah
```

`app/build.gradle.kts` juga membaca `ARAH_MAPBOX_TOKEN` dan `ARAH_CONTACT` dari environment variable sistem (termasuk GitHub Actions Secrets).

---

## Build & Install

Prasyarat: **JDK 17** dan **Android SDK Platform 35**.

```bash
# 1. Arahkan ke Android SDK (sekali saja)
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties   # macOS
# echo "sdk.dir=$HOME/Android/Sdk" > local.properties        # Linux

# 2. Jalankan unit test & build APK debug
./gradlew testDebugUnitTest assembleDebug

# 3. Pasang ke HP lewat ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Output APK berada di `app/build/outputs/apk/debug/app-debug.apk`.

### GitHub Actions CI

Workflow [.github/workflows/android.yml](.github/workflows/android.yml) otomatis menjalankan unit test, membangun APK debug, dan mengunggahnya sebagai artifact. Tambahkan `ARAH_MAPBOX_TOKEN` di **Repository Settings → Secrets and variables → Actions** agar build CI menggunakan style Mapbox secara privat.

---

## Setup HP & REDMI Watch 6 Active

Buka menu **Setup Jam** (ikon jam di pojok kanan atas aplikasi):

1. **Izinkan Lokasi & Notifikasi** untuk Arah.
2. **Mi Fitness** → **REDMI Watch 6 Active** → **Notifikasi aplikasi** → nyalakan, lalu aktifkan **Arah**.
3. **Optimasi Baterai (HyperOS / MIUI):** atur *Penghemat baterai → Tanpa batasan* dan nyalakan *Mulai otomatis* untuk **Arah** dan **Mi Fitness**.
4. **Layar HP:** banyak versi Mi Fitness hanya meneruskan notifikasi saat layar HP terkunci — aktifkan opsi teruskan saat layar menyala jika tersedia, atau kunci layar setelah navigasi dimulai.
5. **Tes ke Jam:** tekan **Kirim Notifikasi Tes**, kunci layar HP, dan pastikan jam bergetar.
6. **Live HUD Real-Time:** aktifkan toggle **Live HUD di Widget Musik Jam** di *Setup Jam*, lalu buka widget **Musik** di jam saat navigasi berjalan.

---

## Catatan Pemakaian Layanan Publik

- Pencarian di-debounce `450 ms` (minimal 3 karakter) dan hitung ulang rute dibatasi maksimal sekali per `20 detik`.
- Membutuhkan koneksi internet untuk pencarian tempat, perhitungan rute, dan memuat tile peta.
