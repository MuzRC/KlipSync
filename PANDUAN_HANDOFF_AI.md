# PANDUAN HANDOFF AI — KlipSync

## 1. STRUKTUR FAIL PROJEK (DILARANG PADAM — KEMASKINI SAHAJA JIKA ADA FAIL DITAMBAH/DIPADAM)

```text
.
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
├── settings.gradle.kts
└── version.json

24 directories, 68 files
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
* **Butiran:** Mencipta dokumen handoff rasmi projek **KlipSync** yang mengandungi peta penuh struktur fail projek (24 direktori, 68 fail), peraturan wajib aliran kerja AI (ZIP penuh mengikut laluan, tiada kod dalam chat, arahan Termux rebase/push, semakan fail sumber), rekod kekal perubahan, serta penjejakan fasa pembangunan.

### [2026-12-13] Butang Tambah & Tolak (`+` / `-`) Tempoh Paparan Gambar
* **Fail terlibat:** `app/src/main/java/com/muzrc/klipsync/ui/tabs/ClipsTabPanel.kt`
* **Butiran:**
  * Menambah butang `-` dan `+` (`OutlinedButton`, saiz `34.dp`, bucu `8.dp`) di bahagian kiri dan kanan *Slider* pada blok `if (clip.isImage)` untuk pelarasan tepat **Tempoh Paparan Gambar**.
  * Setiap tekanan butang menolak atau menambah tempoh sebanyak **0.1 saat (`100ms`)** dalam julat **1.0 saat hingga 30.0 saat (`1000L..30000L`)**.
  * Butang `-` automatik dinyahaktifkan apabila tempoh mencecah minimum (`1.0s`), dan butang `+` automatik dinyahaktifkan apabila mencecah maksimum (`30.0s`).
  * Nilai paparan teks serta nilai seretan *Slider* dibundarkan kepada gandaan `100ms` (`snappedCurrentMs`) supaya paparan masa pada kad klip dan garis masa sentiasa tepat tanpa sela milisaat.

---

## 4. FASA DIRANCANG, DIPERSETUJUI & SEDANG DILAKSANAKAN (BOLEH PADAM BILA SELESAI)

### Sedang Dilaksanakan
* **Ujian & Pengesahan Kompilasi APK:** Ekstrak `KlipSync_ImageDurationButtons_v1.zip`, push ke GitHub melalui Termux, dan uji paparan serta fungsi butang `-` / `+` tempoh gambar pada peranti sebenar.

### Dirancang & Dipersetujui
* *(Belum ada fasa baharu yang ditetapkan — sedia untuk perancangan ciri seterusnya.)*
