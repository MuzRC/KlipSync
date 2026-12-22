# PANDUAN HANDOFF AI — KlipSync

## 1. STRUKTUR FAIL PROJEK (DILARANG PADAM — KEMASKINI SAHAJA JIKA ADA FAIL DITAMBAH/DIPADAM)

```text
.
├── .github
│   └── workflows
│       ├── build-apk.yml
│       └── build-pck-patch.yml
├── PANDUAN_HANDOFF_AI.md
├── README.md
├── app
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src
│       └── main
│           ├── AndroidManifest.xml
│           ├── java
│           │   └── com
│           │       └── muzrc
│           │           └── klipsync
│           │               ├── MainActivity.kt
│           │               ├── media
│           │               │   ├── AudioSequenceBuilder.kt
│           │               │   ├── AudioWaveformExtractor.kt
│           │               │   ├── BeatDetector.kt
│           │               │   ├── ColorMatrixBuilder.kt
│           │               │   ├── CropEffectBuilder.kt
│           │               │   ├── MediaMetadataReader.kt
│           │               │   ├── SubtitleOverlayBuilder.kt
│           │               │   ├── VideoExporter.kt
│           │               │   ├── VideoSequenceBuilder.kt
│           │               │   └── WatermarkOverlayBuilder.kt
│           │               ├── model
│           │               │   ├── AspectRatioPreset.kt
│           │               │   ├── AudioTrackConfig.kt
│           │               │   ├── ColorFilterConfig.kt
│           │               │   ├── EditorUiState.kt
│           │               │   ├── ExportConfig.kt
│           │               │   ├── SubtitleItem.kt
│           │               │   ├── TransitionConfig.kt
│           │               │   ├── UpdateInfo.kt
│           │               │   ├── VideoClip.kt
│           │               │   ├── VideoTemplate.kt
│           │               │   └── WatermarkConfig.kt
│           │               ├── nativecore
│           │               │   └── NativeCoreBridge.kt
│           │               ├── preview
│           │               │   └── PreviewPlayerController.kt
│           │               ├── ui
│           │               │   ├── EditorScreen.kt
│           │               │   ├── components
│           │               │   │   ├── EditorTabBar.kt
│           │               │   │   ├── EditorTopBar.kt
│           │               │   │   ├── LivePreviewCanvas.kt
│           │               │   │   ├── MultiTrackTimeline.kt
│           │               │   │   └── PlaybackControlBar.kt
│           │               │   ├── dialogs
│           │               │   │   ├── DraftsDialog.kt
│           │               │   │   ├── ExportDialog.kt
│           │               │   │   ├── SubtitleEditorDialog.kt
│           │               │   │   └── UpdateDialog.kt
│           │               │   ├── tabs
│           │               │   │   ├── AudioTabPanel.kt
│           │               │   │   ├── BeatTabPanel.kt
│           │               │   │   ├── ClipsTabPanel.kt
│           │               │   │   ├── ColorTabPanel.kt
│           │               │   │   ├── CropTabPanel.kt
│           │               │   │   ├── DevLogTabPanel.kt
│           │               │   │   ├── SpeedTabPanel.kt
│           │               │   │   ├── SubtitlesTabPanel.kt
│           │               │   │   ├── TemplatesTabPanel.kt
│           │               │   │   └── WatermarkTabPanel.kt
│           │               │   └── theme
│           │               │       ├── Color.kt
│           │               │       ├── Theme.kt
│           │               │       └── Type.kt
│           │               ├── util
│           │               │   ├── DraftStorageManager.kt
│           │               │   ├── ExportDebugLogger.kt
│           │               │   ├── GallerySaver.kt
│           │               │   ├── PckPatchManager.kt
│           │               │   ├── SubtitleParser.kt
│           │               │   ├── TimeFormatter.kt
│           │               │   └── UpdateChecker.kt
│           │               └── viewmodel
│           │                   └── EditorViewModel.kt
│           ├── res
│           │   ├── values
│           │   │   ├── strings.xml
│           │   │   └── themes.xml
│           │   └── xml
│           │       └── file_paths.xml
│           └── rust
│               ├── Cargo.toml
│               └── src
│                   └── lib.rs
├── build.gradle.kts
├── gradle.properties
├── patch_assets
│   ├── color_presets.json
│   └── templates.json
├── settings.gradle.kts
└── version.json

27 directories, 73 files
```

---

## 2. ARAHAN WAJIB KEPADA AI (DILARANG PADAM)

> **PERINGATAN KERAS:** Bahagian 1 (Struktur Fail) dan Bahagian 2 (Arahan Wajib) dilarang sama sekali dipadam oleh mana-mana AI. Bahagian 1 hanya boleh dikemas kini sekiranya ada fail baharu ditambah atau fail lama dipadam. Bahagian 3 (Rekod Kerja Siap) juga disimpan kekal. Hanya Bahagian 4 (Fasa Dirancang & Sedang Dilaksanakan) dibenarkan dipadam/dialih ke Bahagian 3 setelah selesai.

1. **Jana Kod Penuh Dalam Fail ZIP:** Setiap kali ada pembetulan atau penambahan ciri, jana kod penuh (bukan serpihan/snippet) untuk setiap fail yang terlibat dan simpan ke dalam satu fail `.zip` lengkap dengan laluan folder asal dari root projek (contoh: `app/src/main/java/com/muzrc/klipsync/...`).
2. **Hanya Pautan Muat Turun ZIP (Jangan Tunjuk Kod):** Dalam ruang chat, berikan pautan muat turun fail `.zip` sahaja dan **JANGAN paparkan blok kod sumber** dalam chat.
3. **Jangan Jana Kod Tanpa Arahan:** Dilarang menjana sebarang fail kod atau fail `.zip` tanpa arahan yang jelas dan rasmi daripada pengguna.
4. **Arahan Termux Selamat (`git pull --rebase` & `git push`) Dengan Tag Auto-Build:** Setiap kali menjana fail `.zip`, wajib sertakan arahan Termux lengkap untuk `git pull --rebase --autostash`, ekstrak `.zip`, `git add`, `git commit`, dan `git push` supaya tiada konflik atau ralat semasa push ke GitHub. Sertakan tag pencetus yang tepat pada mesej `git commit`:
   * Tambah `[build-apk]` pada hujung mesej commit jika perubahan melibatkan kod Kotlin/UI/Rust/Gradle (**Wajib Full APK**).
   * Tambah `[build-patch]` pada hujung mesej commit jika perubahan hanya melibatkan aset dalam `patch_assets/` (**PCK Patch Kecil**).
   * Jangan letak sebarang tag jika sekadar kemas kini dokumen/workflow tanpa perlu bina APK atau Patch, dan **jangan gabung** kedua-dua tag dalam satu commit yang sama (supaya tidak berlaku konflik `version.json`).
5. **Semak & Minta Fail Sumber Dahulu:** Sebelum membuat sebarang ubah suai, semak fail mana yang perlu dirujuk. Jika fail tersebut belum diberikan oleh pengguna, minta pengguna hantar fail tersebut terlebih dahulu beserta arahan Termux untuk menyalin fail itu ke folder Download telefon (`~/storage/downloads/`).
6. **Wajib Sertakan Handoff Terkini Dalam Setiap ZIP:** Setiap kali fail `.zip` dijana, fail `PANDUAN_HANDOFF_AI.md` yang telah dikemas kini (termasuk struktur fail jika berubah, rekod kerja siap, dan status fasa terkini) **wajib dijana dan disertakan sekali** di root fail `.zip`.

---

## 3. REKOD KERJA YANG SUDAH DIBUAT (SIMPAN KEKAL)

### [2026-12-13] Penyediaan Dokumen Panduan Handoff AI
* **Fail terlibat:** `PANDUAN_HANDOFF_AI.md`
* **Butiran:** Mencipta dokumen handoff rasmi projek **KlipSync** yang mengandungi peta penuh struktur fail projek, peraturan wajib aliran kerja AI (ZIP penuh mengikut laluan, tiada kod dalam chat, arahan Termux rebase/push, semakan fail sumber), rekod kekal perubahan, serta penjejakan fasa pembangunan.

### [2026-12-13] Butang Tambah & Tolak (`+` / `-`) Tempoh Paparan Gambar
* **Fail terlibat:** `app/src/main/java/com/muzrc/klipsync/ui/tabs/ClipsTabPanel.kt`
* **Butiran:**
  * Menambah butang `-` dan `+` (`OutlinedButton`, saiz `34.dp`, bucu `8.dp`) di bahagian kiri dan kanan *Slider* pada blok `if (clip.isImage)` untuk pelarasan tepat **Tempoh Paparan Gambar**.
  * Setiap tekanan butang menolak atau menambah tempoh sebanyak **0.1 saat (`100ms`)** dalam julat **1.0 saat hingga 30.0 saat (`1000L..30000L`)**.
  * Butang `-` automatik dinyahaktifkan apabila tempoh mencecah minimum (`1.0s`), dan butang `+` automatik dinyahaktifkan apabila mencecah maksimum (`30.0s`).
  * Nilai paparan teks serta nilai seretan *Slider* dibundarkan kepada gandaan `100ms` (`snappedCurrentMs`) supaya paparan masa pada kad klip dan garis masa sentiasa tepat tanpa sela milisaat.

### [2026-12-13] Sistem Dwi-Lapisan Kemas Kini: `pck_patch` (OTA Ringan) + Pengoptimuman Saiz APK (R8/ProGuard)
* **Fail terlibat:**
  * `app/build.gradle.kts`, `app/proguard-rules.pro`
  * `app/src/main/java/com/muzrc/klipsync/util/PckPatchManager.kt` *(baharu)*
  * `app/src/main/java/com/muzrc/klipsync/util/UpdateChecker.kt`
  * `app/src/main/java/com/muzrc/klipsync/model/UpdateInfo.kt`
  * `app/src/main/java/com/muzrc/klipsync/model/ColorFilterConfig.kt`
  * `app/src/main/java/com/muzrc/klipsync/model/VideoTemplate.kt`
  * `app/src/main/java/com/muzrc/klipsync/model/EditorUiState.kt`
  * `app/src/main/java/com/muzrc/klipsync/viewmodel/EditorViewModel.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/dialogs/UpdateDialog.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/tabs/TemplatesTabPanel.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/tabs/ColorTabPanel.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/EditorScreen.kt`
  * `patch_assets/templates.json`, `patch_assets/color_presets.json` *(baharu)*
  * `.github/workflows/build-apk.yml`, `.github/workflows/build-pck-patch.yml` *(baharu)*
  * `version.json`
* **Butiran:**
  * **Enjin `pck_patch` (`PckPatchManager.kt`):** Memuat turun arkib `klipsync_patch.pck` (format ZIP bersaiz KB) dengan sokongan redirect GitHub Releases, semakan integriti `SHA-256`, perlindungan *zip-slip*, had keselamatan 10 MB, dan pertukaran direktori secara atomik ke `filesDir/pck_patch/`. Aset yang dipasang terus diaktifkan serta-merta dalam UI tanpa perlu pasang semula APK.
  * **Semakan Dwi-Lapisan (`UpdateChecker.kt`, `UpdateDialog.kt`, `EditorViewModel.kt`):** Keutamaan pertama menyemak `versionCode` untuk Full APK; jika APK sudah terkini, menyemak `patchVersion` & `patchMinVersionCode` dalam `version.json` untuk menawarkan pemasangan `pck_patch`.
  * **Template & Penapis Warna Dinamik:** `TemplatesTabPanel.kt` memaparkan senarai template gabungan terbina dalam + `pck_patch` (dengan lencana `PCK pN`), manakala `ColorTabPanel.kt` memaparkan bahagian `Pratetap Tambahan (PCK Patch)` apabila fail `color_presets.json` aktif.
  * **Workflow GitHub Actions:** Menambah `.github/workflows/build-pck-patch.yml` untuk membungkus `patch_assets/` menjadi `klipsync_patch.pck`, menerbitkan GitHub Release `pck-patch-vN` (`make_latest: false`), dan mengemas kini medan `patch*` dalam `version.json`. Mengemas kini `build-apk.yml` supaya sentiasa mengekalkan medan `patch*` sedia ada setiap kali APK penuh dibina.
  * **Pengecilan Saiz APK (R8/ProGuard):** Mengaktifkan `isMinifyEnabled = true` dan `isShrinkResources = true` pada `buildTypes.release` dalam `app/build.gradle.kts`, disertai peraturan keselamatan ProGuard dalam `app/proguard-rules.pro` untuk mengekalkan semua fungsi JNI Rust (`NativeCoreBridge`), kelas `model.**` & enum, anotasi `@Keep`, serta komponen `androidx.media3.**`.

### [2026-12-13] Butang Tambah & Tolak (`-` / `+`) Tempoh Transisi & Tahap Gerakan Kamera
* **Fail terlibat:** `app/src/main/java/com/muzrc/klipsync/ui/tabs/ClipsTabPanel.kt`
* **Butiran:**
  * **Tempoh Transisi / Pertindihan:** Menambah butang `-` dan `+` (`OutlinedButton`, saiz `34.dp`, bucu `8.dp`) di kiri dan kanan *Slider* dengan langkah **0.1 saat (`100ms`)** dalam julat **0.3s hingga 2.5s (`300L..2500L`)**, dibundarkan kepada gandaan `100ms` dan automatik dinyahaktifkan pada had minimum/maksimum.
  * **Tahap Zoom / Jarak Gerakan Pan (`motionIntensity`):** Menambah butang `-` dan `+` seragam (`34.dp`) di kiri dan kanan *Slider* dengan langkah **1% (`0.01f`)** dalam julat **5% hingga 50% (`0.05f..0.50f`)**, menggunakan pembundaran tepat (`roundToInt`) supaya paparan peratusan dan gandaan zoom sentiasa tepat.

### [2026-12-13] Pencetus Auto-Build GitHub Actions Melalui Tag Commit (`[build-apk]` & `[build-patch]`)
* **Fail terlibat:** `.github/workflows/build-apk.yml`, `.github/workflows/build-pck-patch.yml`, `PANDUAN_HANDOFF_AI.md`
* **Butiran:**
  * Menambah pencetus `push` pada branch `main` di kedua-dua workflow di samping `workflow_dispatch` manual sedia ada.
  * `build-apk.yml` hanya berjalan secara automatik apabila mesej commit mengandungi `[build-apk]` (dan bukan commit automatik `github-actions[bot]`).
  * `build-pck-patch.yml` hanya berjalan secara automatik apabila mesej commit mengandungi `[build-patch]` (dan bukan commit automatik `github-actions[bot]`).
  * Push biasa tanpa tag tidak akan mencetuskan sebarang binaan bagi menjimatkan kuota GitHub Actions.
  * Skrip penjanaan nota keluaran pada kedua-dua workflow membersihkan tag `[build-apk]`, `[build-patch]`, dan `[skip ci]` secara automatik supaya nota perubahan kekal kemas untuk pengguna.

### [2026-12-22] Fasa 1: Enjin Durasi Statik Penuh (Tiada Auto-Potong & Tiada Zoom)
* **Fail terlibat:**
  * `app/src/main/java/com/muzrc/klipsync/model/TransitionConfig.kt`
  * `app/src/main/java/com/muzrc/klipsync/media/VideoSequenceBuilder.kt`
  * `app/src/main/java/com/muzrc/klipsync/viewmodel/EditorViewModel.kt`
  * `app/src/main/java/com/muzrc/klipsync/preview/PreviewPlayerController.kt`
  * `app/src/main/java/com/muzrc/klipsync/util/DraftStorageManager.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/components/LivePreviewCanvas.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/EditorScreen.kt`
* **Butiran:**
  * **Pilihan Zoom Freeze Frame (`TransitionConfig.kt`):** Menambah `enableFreezeFrameZoom: Boolean = false` (lalai `false` supaya gambar/bingkai akhir kekal statik sepenuhnya serta serasi dengan semua draf dan template lama).
  * **Buang Had 10 Saat & Gabung Imej Tunggal (`VideoSequenceBuilder.kt`):** Membuang had maksimum `10_000L` pada zon `FREEZE_FRAME` supaya audio panjang berjalan sampai habis; hanya memohon `createSlowZoomEffect` apabila `enableFreezeFrameZoom == true`. Untuk projek 1 gambar tanpa gerakan kamera + audio lebih panjang (`FREEZE_FRAME`), item imej digabung terus kepada durasi penuh audio supaya tiada sela bingkai. Masa klip video sedia ada tidak dipotong. Menambah *fallback* `OPTION_CLOSEST_SYNC` dan log ralat `ExportDebugLogger` semasa ekstrak bingkai akhir video.
  * **Buang Had 60 Saat Pada Gambar (`EditorViewModel.kt`):** Menaikkan had `updateImageDuration` kepada `1_800_000L` (30 minit) melalui pemalar `MAX_IMAGE_DURATION_MS` dan menambah fungsi `setFreezeFrameZoomEnabled(enabled: Boolean)`.
  * **Keserasian Pratonton & Draf (`PreviewPlayerController.kt`, `LivePreviewCanvas.kt`, `EditorScreen.kt`, `DraftStorageManager.kt`):** `LivePreviewCanvas` kini hanya melakukan zoom pada zon `FREEZE_FRAME` jika `enableFreezeFrameZoom == true` dan memaparkan lencana `STATIK` secara lalai (serta menyokong skrin penuh di `EditorScreen`). `PreviewPlayerController.currentTimelinePositionMs()` turut menyemak `audioPlayer.playbackState != Player.STATE_ENDED` supaya garis masa tidak tersangkut apabila durasi sebenar audio tamat sedikit lebih awal daripada metadata. `DraftStorageManager` menyimpan dan memuat medan `enableFreezeFrameZoom` dengan lalai `false` untuk draf lama.

### [2026-12-22] Fasa 2: Pintasan "Gambar + Audio 9:16 Statik", Togol Zoom & Buang Had 30s Slider
* **Fail terlibat:**
  * `app/src/main/java/com/muzrc/klipsync/viewmodel/EditorViewModel.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/tabs/ClipsTabPanel.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/tabs/AudioTabPanel.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/components/LivePreviewCanvas.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/EditorScreen.kt`
* **Butiran:**
  * **Pintasan Satu Tekan (`EditorViewModel.kt`):** Menambah `applyStaticImageAudio916Preset()` untuk menetapkan nisbah skrin ke `TIKTOK_9_16`, mematikan gerakan kamera pada klip gambar (`NONE`), mengunci `endBehavior` ke `FREEZE_FRAME` statik (`enableFreezeFrameZoom = false`), mengosongkan `activeTemplateId` supaya gambar baharu tidak mewarisi kesan gerakan template lama, serta menyelaraskan tempoh gambar tunggal tepat dengan `effectiveAudioDurationMs` tanpa memotong atau mengubah klip video sedia ada. Menambah `matchImageDurationToAudio(clipId)`.
  * **Buang Had 30s Slider & Togol Freeze Frame (`ClipsTabPanel.kt`):** Meluaskan julat atas *slider* tempoh gambar secara dinamik (`maxSliderMs` sehingga `1_800_000L` / 30 minit) supaya gambar panjang tidak terpotong kembali ke `30s`, menambah butang **Ikut Audio (MM:SS)** pada kad gambar, menambah kad **Pintasan 9:16 Gambar + Audio Statik**, dan menambah cip pilihan gaya sambungan *Freeze Frame* (**Statik (Disyorkan)** / **Slow Zoom**).
  * **Pintasan di Tab Audio (`AudioTabPanel.kt`):** Menambah kad **Pintasan Gambar + Audio 9:16 Statik** di bawah maklumat audio yang memaparkan status aktif dan panjang audio berkesan.
  * **Ketepatan Pratonton Mod FIT (`LivePreviewCanvas.kt`, `EditorScreen.kt`):** Menyambungkan semua negeri & *callback* Fasa 2 (termasuk pengiraan `isStatic916Ready`), serta membetulkan `LivePreviewCanvas.kt` supaya menghormati `CropScaleMode.FIT` (`ContentScale.Fit` / `RESIZE_MODE_FIT`) sama seperti `CropEffectBuilder.kt`.

### [2026-12-22] Fasa 3: Mampatan Pintar WhatsApp, Ketajaman 9:16 & Watchdog Dinamik
* **Fail terlibat:**
  * `app/src/main/java/com/muzrc/klipsync/model/ExportConfig.kt`
  * `app/src/main/java/com/muzrc/klipsync/media/VideoExporter.kt`
  * `app/src/main/java/com/muzrc/klipsync/viewmodel/EditorViewModel.kt`
* **Butiran:**
  * **Profil Mampatan WhatsApp & Kiraan Bitrate (`ExportConfig.kt`):** Menambah enum `ExportQualityProfile` (`STANDARD`, `WHATSAPP_STATIC_1080P` pada `1.2 Mbps / 24 FPS`, dan `WHATSAPP_COMPACT_720P` pada `750 kbps / 24 FPS`), medan `qualityProfile` pada `ExportConfig`, serta fungsi `resolveTargetVideoBitrateBps(isStaticImageOnlyProject)` (menghormati `customBitrateBps` dahulu, diikuti profil WhatsApp, dan bitrate automatik lebih rendah untuk projek gambar statik sahaja) serta `estimateFileSizeBytes(...)` untuk paparan anggaran saiz di Fasa 4.
  * **Ketajaman 9:16 Native & Sumber Tanpa Mampatan Rosak (`VideoExporter.kt`):** Menaikkan `maxLongEdge` bagi eksport 1080p daripada `1440` kepada `1920` supaya gambar/infografik menegak 9:16 kekal pada resolusi natif `1080x1920` tanpa pengecilan paksa. Menyimpan gambar input sementara dalam format **PNG tanpa hilang (*lossless*)** bagi profil WhatsApp / imej tunggal statik (atau **JPEG 94** bagi mod standard, dinaikkan daripada 85) supaya tulisan kekal tajam, membetulkan penetapan `mimeType` jika *fallback* berlaku, dan mengemas kini pembersihan fail sementara untuk `.png`.
  * **Watchdog Dinamik Untuk Audio Panjang (`VideoExporter.kt`):** Menggantikan had masa tetap 90 saat dengan `computeTotalWatchdogTimeoutMs` yang dikira mengikut panjang garis masa, resolusi, dan FPS (julat 120 saat hingga 25 minit), serta melonggarkan had semakan pegun (*stall*) kepada 60 saat supaya eksport audio 2–5 minit tidak terputus awal. Menambah log terperinci profil, bitrate, dan saiz akhir MB pada `ExportDebugLogger`.
  * **Automasi Pintasan 9:16 (`EditorViewModel.kt`):** Menambah `setExportQualityProfile(profile)` dan mengemas kini `applyStaticImageAudio916Preset()` supaya automatik memilih `WHATSAPP_STATIC_1080P` (`1080p`, `24 FPS`) apabila projek berada pada profil `STANDARD`.

### [2026-12-22] Fasa 4: Pilihan Pratetap Mampatan & WhatsApp Dalam Dialog Eksport
* **Fail terlibat:**
  * `app/src/main/java/com/muzrc/klipsync/ui/dialogs/ExportDialog.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/EditorScreen.kt`
* **Butiran:**
  * **Pilihan Profil Mampatan & Anggaran Saiz (`ExportDialog.kt`):** Menambah cip pilihan **Profil Mampatan & WhatsApp** (`Standard`, `WhatsApp Tajam 1080p`, `WhatsApp Ringan 720p`) berserta penerangan ringkas, kad ringkasan durasi + anggaran saiz fail (MB) dan sasaran bitrate (`estimateFileSizeBytes` & `resolveTargetVideoBitrateBps`), nota khas untuk projek gambar statik, serta susun atur boleh tatal (`verticalScroll`) supaya kemas pada skrin telefon.
  * **Butang Kongsi Terus ke WhatsApp (`ExportDialog.kt`):** Menambah butang **Kongsi ke WhatsApp** selepas eksport berjaya (cuba `com.whatsapp`, *fallback* ke `com.whatsapp.w4b`, dan seterusnya pemilih kongsi sistem Android jika tiada) di samping butang **Kongsi Aplikasi Lain**, dengan paparan saiz akhir tepat kepada dua titik perpuluhan (`%.2f MB`).
  * **Sambungan Negeri & Callback (`EditorScreen.kt`):** Mengira `isStaticImageOnlyProject` selari dengan `VideoExporter.kt` dan menyalurkan `hasAudio`, `isStaticImageOnlyProject`, serta `onQualityProfileChange` ke `ExportDialog`.

### [2026-12-22] Pembaikan Mampatan WhatsApp (Keyframe 10s, CBR & 10 FPS Gambar Statik)
* **Fail terlibat:**
  * `app/src/main/java/com/muzrc/klipsync/model/ExportConfig.kt`
  * `app/src/main/java/com/muzrc/klipsync/media/VideoSequenceBuilder.kt`
  * `app/src/main/java/com/muzrc/klipsync/media/VideoExporter.kt`
  * `app/src/main/java/com/muzrc/klipsync/ui/dialogs/ExportDialog.kt`
* **Butiran:**
  * **Punca Dikesan (Dev Log RMX3491):** Pengekod perkakasan mengabaikan `targetBitrate` dalam mod VBR lalai (`750 kbps` dan `1.28 Mbps` kedua-duanya menghasilkan tepat `17,231,077` bait / `16.45 MB` untuk 53.7 saat) kerana selang *keyframe* 1 saat menulis ~54 bingkai penuh secara berulang.
  * **Selang Keyframe 10 Saat, CBR & 10 FPS Statik (`ExportConfig.kt`, `VideoSequenceBuilder.kt`, `VideoExporter.kt`):** Menambah `resolveIFrameIntervalSeconds` (`10f` untuk projek gambar statik sahaja, `1f` untuk video biasa), `shouldUseCbrBitrateMode` (memaksa `BITRATE_MODE_CBR` bagi profil WhatsApp melalui `VideoEncoderSettings.Builder`), `resolveEffectiveFrameRate` (`10 FPS` khas untuk gambar statik profil WhatsApp; klip video biasa kekal `24/30/60 FPS`), serta menurunkan sasaran bitrate statik (`400 kbps` bagi `WhatsApp Tajam 1080p` dan `250 kbps` bagi `WhatsApp Ringan 720p`) tanpa mengubah tetapan video bergerak.
  * **Diagnostik Pengekod & Paparan Dialog (`VideoExporter.kt`, `ExportDialog.kt`):** Menambah log `dim`, `frames`, `avgVidBps`, `avgAudBps`, `vidEnc`, dan `audEnc` daripada `ExportResult` ke Dev Log, serta mengemas kini kad ringkasan `ExportDialog.kt` untuk memaparkan mod (`CBR`/`VBR`), FPS efektif, dan selang *keyframe*.

### [2026-12-22] Pembaikan Ralat Media3 `code=4003` (Kembali ke VBR, Kekal Keyframe 10s & 10 FPS Statik)
* **Fail terlibat:**
  * `app/src/main/java/com/muzrc/klipsync/model/ExportConfig.kt`
  * `app/src/main/java/com/muzrc/klipsync/media/VideoExporter.kt`
* **Butiran:**
  * **Punca Dikesan (Dev Log RMX3491):** Tetapan `BITRATE_MODE_CBR` menyebabkan `DefaultEncoderFactory` menapis keluar semua pengekod H.264 peranti (`name=null`) dan gagal dengan `ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED (code=4003)`.
  * **Buang Paksaan CBR (`ExportConfig.kt`, `VideoExporter.kt`):** Membuang `.setBitrateMode(...)` daripada `VideoEncoderSettings.Builder` (kembali ke lalai VBR Media3 yang serasi dengan RMX3491) dan menetapkan `shouldUseCbrBitrateMode` kepada `false` (supaya paparan `ExportDialog.kt` automatik menunjukkan `VBR`).
  * **Kekal Pengoptimuman Gambar Statik & Diagnostik:** Mengekalkan selang *keyframe* `10s` (`setiFrameIntervalSeconds(10f)`), `10 FPS` khas untuk gambar statik profil WhatsApp, bitrate rendah (`400 kbps` 1080p / `250 kbps` 720p), serta log `onCompleted!` (`dim`, `frames`, `avgVidBps`, `avgAudBps`, `vidEnc`, `audEnc`).

#### Rujukan Kekal: Fail Yang Boleh Guna `pck_patch` vs Fail Yang Wajib Full APK

> **PENTING UNTUK AI & PEMBANGUN:** Disebabkan sekatan keselamatan Android, kod Kotlin (`.dex`), UI Jetpack Compose, dan pustaka natif Rust (`.so`) dikunci dalam APK bertandatangan dan tidak boleh ditukar dari luar. Gunakan jadual ini setiap kali merancang kemas kini:

| Kategori Kemas Kini | Laluan Fail / Folder Terlibat | Cara Kemas Kini & Tag Commit Termux |
| :--- | :--- | :--- |
| **BOLEH GUNA `pck_patch` KECIL** *(Saiz KB, tanpa install semula APK)* | `patch_assets/templates.json`<br>`patch_assets/color_presets.json`<br>`version.json` *(medan `patchVersion`, `patchMinVersionCode`, `patchNotes`, `patchUrl`, `patchSha256`)*<br>`.github/workflows/build-pck-patch.yml` | Boleh tambah, ubah, atau susun semula pratetap **Template Video** (nama, penerangan, kategori, nisbah skrin, mod crop, tona warna, transisi, gerakan kamera, kelajuan) dan pratetap **Penapis Warna Tambahan** (gabungan `basePreset` + `brightness`, `contrast`, `saturation`).<br>**Tag Termux:** letak `[build-patch]` dalam mesej commit (atau jalankan workflow `Build KlipSync PCK Patch` secara manual). |
| **WAJIB FULL APK** *(Pengguna perlu muat turun & install APK baharu)* | **UI & Skrin:** `app/src/main/java/com/muzrc/klipsync/ui/**` (`EditorScreen.kt`, `components/*`, `dialogs/*`, `tabs/*`, `theme/*`)<br>**Logik & Negeri:** `MainActivity.kt`, `viewmodel/EditorViewModel.kt`, `preview/PreviewPlayerController.kt`, `util/**` (`PckPatchManager.kt`, `UpdateChecker.kt`, `DraftStorageManager.kt`, dll.)<br>**Enjin Media:** `media/**` (`VideoExporter.kt`, `ColorMatrixBuilder.kt`, `BeatDetector.kt`, dll.)<br>**Model & Enum:** `model/**`<br>**Teras Natif Rust:** `app/src/main/rust/**`, `nativecore/NativeCoreBridge.kt`<br>**Konfigurasi & Sumber:** `app/src/main/AndroidManifest.xml`, `app/src/main/res/**`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` | Sebarang perubahan susun atur UI/butang baharu, pembaikan *bug* Kotlin/Compose, penambahan medan enum baharu, perubahan logik eksport/pratonton, ubah suai kod Rust, perubahan kebenaran Android, atau kemas kini versi pustaka Gradle **wajib** dibina sebagai Full APK.<br>**Tag Termux:** letak `[build-apk]` dalam mesej commit (atau jalankan workflow `Build KlipSync Release APK` secara manual). |

---

## 4. FASA DIRANCANG, DIPERSETUJUI & SEDANG DILAKSANAKAN (BOLEH PADAM BILA SELESAI)

### Sedang Dilaksanakan
1. **Push & Uji Pembaikan `code=4003` (`[build-apk]`):** Ekstrak `KlipSync_FixWhatsAppCompression_v3.zip`, push ke GitHub melalui Termux dengan tag `[build-apk]`, dan uji eksport gambar infografik 9:16 + audio 53.7 saat menggunakan `WhatsApp Tajam 1080p` dan `WhatsApp Ringan 720p`; sahkan eksport berjaya tanpa ralat `4003`, semak saiz akhir MB, dan semak baris `onCompleted!` (`vidEnc`, `avgVidBps`, `avgAudBps`, `frames`) di tab Dev Log.

### Dirancang & Dipersetujui
* *(Sedia untuk pelarasan lanjut berdasarkan angka sebenar `vidEnc`, `avgVidBps`, dan saiz fail selepas ujian ini.)*
