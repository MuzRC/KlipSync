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
4. **Arahan Termux Selamat (`git pull --rebase` & `git push`):** Setiap kali menjana fail `.zip`, wajib sertakan arahan Termux lengkap untuk ekstrak `.zip`, `git pull --rebase --autostash`, `git add`, `git commit`, dan `git push` supaya tiada konflik atau ralat semasa push ke GitHub.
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

#### Rujukan Kekal: Fail Yang Boleh Guna `pck_patch` vs Fail Yang Wajib Full APK

> **PENTING UNTUK AI & PEMBANGUN:** Disebabkan sekatan keselamatan Android, kod Kotlin (`.dex`), UI Jetpack Compose, dan pustaka natif Rust (`.so`) dikunci dalam APK bertandatangan dan tidak boleh ditukar dari luar. Gunakan jadual ini setiap kali merancang kemas kini:

| Kategori Kemas Kini | Laluan Fail / Folder Terlibat | Cara Kemas Kini & Batasan |
| :--- | :--- | :--- |
| **BOLEH GUNA `pck_patch` KECIL** *(Saiz KB, tanpa install semula APK — jalankan workflow `Build KlipSync PCK Patch`)* | `patch_assets/templates.json`<br>`patch_assets/color_presets.json`<br>`version.json` *(medan `patchVersion`, `patchMinVersionCode`, `patchNotes`, `patchUrl`, `patchSha256`)*<br>`.github/workflows/build-pck-patch.yml` | Boleh tambah, ubah, atau susun semula pratetap **Template Video** (nama, penerangan, kategori, nisbah skrin, mod crop, tona warna, transisi, gerakan kamera, kelajuan) dan pratetap **Penapis Warna Tambahan** (gabungan `basePreset` + `brightness`, `contrast`, `saturation`). *(Syarat: Pengguna mesti sudah memasang sekurang-kurangnya 1 kali Full APK yang mengandungi `PckPatchManager`.)* |
| **WAJIB FULL APK** *(Jalankan workflow `Build KlipSync Release APK` — pengguna perlu muat turun & install APK baharu)* | **UI & Skrin:** `app/src/main/java/com/muzrc/klipsync/ui/**` (`EditorScreen.kt`, `components/*`, `dialogs/*`, `tabs/*`, `theme/*`)<br>**Logik & Negeri:** `MainActivity.kt`, `viewmodel/EditorViewModel.kt`, `preview/PreviewPlayerController.kt`, `util/**` (`PckPatchManager.kt`, `UpdateChecker.kt`, `DraftStorageManager.kt`, dll.)<br>**Enjin Media:** `media/**` (`VideoExporter.kt`, `ColorMatrixBuilder.kt`, `BeatDetector.kt`, dll.)<br>**Model & Enum:** `model/**`<br>**Teras Natif Rust:** `app/src/main/rust/**`, `nativecore/NativeCoreBridge.kt`<br>**Konfigurasi & Sumber:** `app/src/main/AndroidManifest.xml`, `app/src/main/res/**`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` | Sebarang perubahan susun atur UI/butang baharu, pembaikan *bug* Kotlin/Compose, penambahan medan enum baharu, perubahan logik eksport/pratonton, ubah suai kod Rust, perubahan kebenaran Android, atau kemas kini versi pustaka Gradle **wajib** dibina sebagai Full APK. |

---

## 4. FASA DIRANCANG, DIPERSETUJUI & SEDANG DILAKSANAKAN (BOLEH PADAM BILA SELESAI)

### Sedang Dilaksanakan
1. **Push & Bina Full APK:** Ekstrak `KlipSync_TransitionAndMotionButtons_v1.zip`, push ke GitHub, dan jalankan workflow **Build KlipSync Release APK** di GitHub Actions untuk menguji butang `-` / `+` baharu pada Tempoh Transisi dan Tahap Gerakan Kamera (Zoom / Pan).
2. **Ujian `pck_patch`:** Jalankan workflow **Build KlipSync PCK Patch** jika belum dicuba, kemudian tekan semak kemas kini dalam tab **Dev Log** di KlipSync untuk sahkan patch ringan aktif serta-merta.

### Dirancang & Dipersetujui
* *(Sedia untuk penambahan ciri baharu atau pengembangan jenis aset `pck_patch` seterusnya mengikut keperluan pengguna.)*
