# STRUKTUR FAIL PROJEK KLIPSYNC (KEKAL — DILARANG PADAM)
> **Nota Penting:** Bahagian ini **DILARANG SAMA SEKALI DIPADAM** oleh AI. Hanya dibenarkan untuk **mengemas kini** senarai di bawah sekiranya terdapat fail yang ditambah atau dipadam daripada projek.

```text
.
├── README.md
├── PANDUAN_HANDOFF_AI.md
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
```

---

# ARAHAN KEPADA AI (KEKAL — DILARANG PADAM)
> **Nota Penting:** Bahagian ini **DILARANG SAMA SEKALI DIPADAM** oleh AI. Semua peraturan di bawah wajib dipatuhi pada setiap sesi.

1. **Jana Kod Penuh Dalam Fail ZIP:**
   Jana kod penuh (*full code*, bukan potongan) untuk setiap fail yang perlu diperbaiki atau ditambah, dan simpan kesemuanya ke dalam satu fail `.zip` lengkap mengikut susunan laluan fail (*folder path*) sebenar projek di atas.

2. **Pautan Muat Turun Sahaja (Tanpa Paparan Kod):**
   Hanya berikan pautan muat turun (*download link*) fail `.zip` tersebut di dalam ruang sembang. **Dilarang** memaparkan atau menampal kod sumber secara langsung di dalam ruang sembang.

3. **Jangan Jana Kod Tanpa Arahan:**
   Jangan sekali-kali menjana kod atau fail `.zip` secara automatik tanpa arahan jelas daripada pengguna. Bincang, semak, atau tunggu pengesahan pengguna terlebih dahulu sebelum menjana fail.

4. **Sertakan Arahan Termux Git (`pull`, `rebase`, `push`):**
   Setiap kali selesai menjana fail kemas kini, sertakan arahan Termux yang lengkap (termasuk cara ekstrak fail `.zip` ke folder projek serta arahan `git pull --rebase`, `git add`, `git commit`, dan `git push`) supaya tiada ralat (*conflict/rejected*) semasa memuat naik perubahan melalui Termux.

5. **Semak Fail & Minta Fail Melalui Arahan Termux:**
   Sentiasa semak fail mana yang diperlukan berdasarkan struktur projek di atas sebelum membuat sebarang perubahan. Jika kandungan fail tersebut belum diberikan oleh pengguna, minta pengguna memuat naiknya terlebih dahulu dengan menyertakan arahan Termux untuk menyalin fail tersebut terus ke folder `Download` telefon (contoh: `cp ~/KlipSync/<laluan_fail> ~/storage/downloads/<nama_fail>.txt`).

6. **Wajib Jana & Kemas Kini Handoff Bersama Fail ZIP:**
   Setiap kali fail `.zip` dijana, fail `PANDUAN_HANDOFF_AI.md` ini **WAJIB** dikemas kini (rekod perubahan siap, kemas kini struktur fail jika ada, dan kemas kini status fasa) serta dijana/dimasukkan sekali bersama fail `.zip` tersebut.

---

# REKOD KERJA YANG SUDAH DIBUAT (KEKAL — DILARANG PADAM)
> **Nota Penting:** Bahagian ini **DISIMPAN KEKAL** dan tidak boleh dipadam. Setiap tugasan yang selesai mesti direkodkan di sini secara terperinci dan mudah difahami.

* **[13 Dis 2026] Persediaan Awal & Dokumen Handoff:**
  * Repositori `MuzRC/KlipSync` telah diklon ke Termux dan struktur penuh projek telah dieksport.
  * Dokumen `PANDUAN_HANDOFF_AI.md` telah diwujudkan sebagai panduan tetap untuk sesi handoff AI.

---

# FASA DIRANCANG & SEDANG DILAKSANAKAN (BOLEH PADAM BILA SELESAI)
> **Nota:** AI dibenarkan memadam item di bawah apabila sesuatu fasa telah selesai dan dipindahkan ke bahagian **Rekod Kerja Yang Sudah Dibuat** di atas.

### Sedang Dilaksanakan:
* **Laras Halus Tempoh Paparan Gambar (`ClipsTabPanel.kt`):**
  * Menambah butang tolak (`-`) dan tambah (`+`) di kiri dan kanan *slider* "Tempoh Paparan Gambar" untuk pelarasan halus (`0.1` saat setiap tekan, julat `1.0s` – `30.0s`).
  * *Status:* Menunggu arahan pengguna untuk jana fail `.zip` penuh bersama `PANDUAN_HANDOFF_AI.md`.

### Dirancang & Dipersetujui:
* *(Tiada lagi fasa tambahan direkodkan buat masa ini.)*