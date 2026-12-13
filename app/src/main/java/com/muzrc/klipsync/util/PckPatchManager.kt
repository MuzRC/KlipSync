package com.muzrc.klipsync.util

import android.content.Context
import android.util.Log
import com.muzrc.klipsync.model.AspectRatioPreset
import com.muzrc.klipsync.model.CameraMotionEffect
import com.muzrc.klipsync.model.ColorFilterConfig
import com.muzrc.klipsync.model.ColorFilterPreset
import com.muzrc.klipsync.model.CropScaleMode
import com.muzrc.klipsync.model.JoinMode
import com.muzrc.klipsync.model.PatchColorPreset
import com.muzrc.klipsync.model.PckPatchReleaseData
import com.muzrc.klipsync.model.TemplateCategory
import com.muzrc.klipsync.model.TransitionConfig
import com.muzrc.klipsync.model.TransitionType
import com.muzrc.klipsync.model.VideoEndBehavior
import com.muzrc.klipsync.model.VideoTemplate
import com.muzrc.klipsync.model.VideoTemplatePresets
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class LoadedPckPatchState(
    val patchVersion: Int,
    val templates: List<VideoTemplate>,
    val colorPresets: List<PatchColorPreset>
)

sealed interface PckPatchInstallResult {
    data class Success(val state: LoadedPckPatchState) : PckPatchInstallResult
    data class Failure(val message: String) : PckPatchInstallResult
}

object PckPatchManager {

    private const val TAG = "KlipSyncPckPatch"
    private const val PREFS_NAME = "klipsync_pck_patch_prefs"
    private const val KEY_INSTALLED_PATCH_VERSION = "installed_patch_version"
    private const val PATCH_DIR_NAME = "pck_patch"
    private const val TEMP_DIR_NAME = "pck_patch_staging"
    private const val MAX_PATCH_BYTES = 10L * 1024L * 1024L // Had selamat 10 MB
    private const val MAX_REDIRECTS = 5

    @Volatile
    var cachedPatchVersion: Int = 0
        private set

    @Volatile
    var cachedColorPresets: List<PatchColorPreset> = emptyList()
        private set

    fun getInstalledPatchVersion(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ver = prefs.getInt(KEY_INSTALLED_PATCH_VERSION, 0).coerceAtLeast(0)
        cachedPatchVersion = ver
        return ver
    }

    private fun saveInstalledPatchVersion(context: Context, version: Int) {
        val safeVer = version.coerceAtLeast(0)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_INSTALLED_PATCH_VERSION, safeVer)
            .apply()
        cachedPatchVersion = safeVer
    }

    private fun getActivePatchDir(context: Context): File =
        File(context.filesDir, PATCH_DIR_NAME)

    suspend fun loadInstalledPatch(context: Context): LoadedPckPatchState = withContext(Dispatchers.IO) {
        val installedVersion = getInstalledPatchVersion(context)
        val patchDir = getActivePatchDir(context)

        if (installedVersion <= 0 || !patchDir.exists()) {
            val builtIn = VideoTemplatePresets.resetToBuiltIn()
            cachedColorPresets = emptyList()
            return@withContext LoadedPckPatchState(
                patchVersion = 0,
                templates = builtIn,
                colorPresets = emptyList()
            )
        }

        val parsed = readAssetsFromDirectory(patchDir)
        val mergedTemplates = VideoTemplatePresets.applyPatchedTemplates(
            patchedTemplates = parsed.templates,
            replaceBuiltIn = parsed.replaceBuiltInTemplates
        )
        cachedColorPresets = parsed.colorPresets

        LoadedPckPatchState(
            patchVersion = installedVersion,
            templates = mergedTemplates,
            colorPresets = parsed.colorPresets
        )
    }

    suspend fun downloadAndInstallPatch(
        context: Context,
        patch: PckPatchReleaseData,
        onProgress: (percent: Int, statusText: String) -> Unit = { _, _ -> }
    ): PckPatchInstallResult = withContext(Dispatchers.IO) {
        if (!patch.hasValidUrl) {
            return@withContext PckPatchInstallResult.Failure("Pautan fail PCK patch tidak sah.")
        }

        val tempArchive = File(context.cacheDir, "klipsync_patch_download.pck")
        val stagingDir = File(context.filesDir, TEMP_DIR_NAME)

        try {
            if (tempArchive.exists()) tempArchive.delete()
            if (stagingDir.exists()) stagingDir.deleteRecursively()
            stagingDir.mkdirs()

            onProgress(10, "Menyambung ke pelayan PCK patch...")
            downloadWithRedirects(patch.patchUrl, tempArchive) { downloadPct ->
                val scaled = 10 + ((downloadPct * 55) / 100)
                onProgress(scaled.coerceIn(10, 65), "Memuat turun klipsync_patch.pck ($downloadPct%)...")
            }

            if (!tempArchive.exists() || tempArchive.length() <= 0L) {
                return@withContext PckPatchInstallResult.Failure("Fail PCK patch kosong atau gagal dimuat turun.")
            }

            if (patch.sha256.isNotBlank()) {
                onProgress(70, "Mengesahkan integriti SHA-256...")
                val actualHash = computeSha256Hex(tempArchive)
                if (!actualHash.equals(patch.sha256.trim(), ignoreCase = true)) {
                    return@withContext PckPatchInstallResult.Failure(
                        "Semakan keselamatan SHA-256 gagal. Fail patch mungkin rosak."
                    )
                }
            }

            onProgress(80, "Mengekstrak aset ke storan dalaman...")
            extractPckSafely(tempArchive, stagingDir)

            onProgress(90, "Mengesahkan data template & warna...")
            val parsed = readAssetsFromDirectory(stagingDir)
            if (parsed.templates.isEmpty() && parsed.colorPresets.isEmpty()) {
                return@withContext PckPatchInstallResult.Failure(
                    "Fail PCK patch tidak mengandungi data template atau warna yang sah."
                )
            }

            val activeDir = getActivePatchDir(context)
            val backupDir = File(context.filesDir, "${PATCH_DIR_NAME}_backup")
            if (backupDir.exists()) backupDir.deleteRecursively()

            if (activeDir.exists()) {
                activeDir.renameTo(backupDir)
            }

            val swapped = stagingDir.renameTo(activeDir)
            if (!swapped) {
                if (backupDir.exists()) backupDir.renameTo(activeDir)
                return@withContext PckPatchInstallResult.Failure("Gagal mengaktifkan folder PCK patch.")
            }

            if (backupDir.exists()) backupDir.deleteRecursively()

            saveInstalledPatchVersion(context, patch.patchVersion)
            val mergedTemplates = VideoTemplatePresets.applyPatchedTemplates(
                patchedTemplates = parsed.templates,
                replaceBuiltIn = parsed.replaceBuiltInTemplates
            )
            cachedColorPresets = parsed.colorPresets

            onProgress(100, "PCK patch p${patch.patchVersion} selesai dipasang!")
            PckPatchInstallResult.Success(
                LoadedPckPatchState(
                    patchVersion = patch.patchVersion,
                    templates = mergedTemplates,
                    colorPresets = parsed.colorPresets
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memasang PCK patch", e)
            PckPatchInstallResult.Failure(
                e.message?.takeIf { it.isNotBlank() }
                    ?: "Gagal memasang PCK patch. Sila cuba semula."
            )
        } finally {
            if (tempArchive.exists()) tempArchive.delete()
            if (stagingDir.exists()) stagingDir.deleteRecursively()
        }
    }

    private fun downloadWithRedirects(
        initialUrl: String,
        targetFile: File,
        onPercent: (Int) -> Unit
    ) {
        var currentUrl = initialUrl
        var redirects = 0

        while (redirects <= MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("Accept", "application/octet-stream, */*")
            }

            try {
                val code = conn.responseCode
                if (code in 300..308) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirect tanpa lokasi (kod $code).")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    continue
                }

                if (code != HttpURLConnection.HTTP_OK) {
                    throw IllegalStateException("Pelayan memulangkan ralat muat turun ($code).")
                }

                val totalBytes = conn.contentLengthLong
                if (totalBytes > MAX_PATCH_BYTES) {
                    throw IllegalStateException("Saiz fail PCK melebihi had keselamatan 10 MB.")
                }

                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(targetFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloaded += read
                            if (downloaded > MAX_PATCH_BYTES) {
                                throw IllegalStateException("Saiz fail PCK melebihi had keselamatan 10 MB.")
                            }
                            output.write(buffer, 0, read)
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                onPercent(pct)
                            }
                        }
                    }
                }
                onPercent(100)
                return
            } finally {
                conn.disconnect()
            }
        }

        throw IllegalStateException("Terlalu banyak lencongan semasa memuat turun fail PCK.")
    }

    private fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun extractPckSafely(archiveFile: File, destDir: File) {
        val canonicalDestRoot = destDir.canonicalPath + File.separator
        var totalExtractedBytes = 0L
        val buffer = ByteArray(16 * 1024)

        ZipInputStream(BufferedInputStream(FileInputStream(archiveFile))).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val outFile = File(destDir, entry.name)
                val canonicalOutPath = outFile.canonicalPath

                if (!canonicalOutPath.startsWith(canonicalDestRoot)) {
                    throw SecurityException("Laluan fail dalam PCK tidak selamat: ${entry.name}")
                }

                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val read = zis.read(buffer)
                            if (read <= 0) break
                            totalExtractedBytes += read
                            if (totalExtractedBytes > MAX_PATCH_BYTES) {
                                throw IllegalStateException("Isi ekstrak PCK melebihi had 10 MB.")
                            }
                            fos.write(buffer, 0, read)
                        }
                    }
                }
                zis.closeEntry()
            }
        }
    }

    private data class ParsedPatchAssets(
        val templates: List<VideoTemplate>,
        val replaceBuiltInTemplates: Boolean,
        val colorPresets: List<PatchColorPreset>
    )

    private fun resolveAssetFile(dir: File, name: String): File? {
        val rootCandidate = File(dir, name)
        if (rootCandidate.exists() && rootCandidate.isFile) return rootCandidate
        val nestedCandidate = File(File(dir, "patch_assets"), name)
        if (nestedCandidate.exists() && nestedCandidate.isFile) return nestedCandidate
        return null
    }

    private fun readAssetsFromDirectory(dir: File): ParsedPatchAssets {
        var replaceBuiltIn = false
        val templates = mutableListOf<VideoTemplate>()
        val colorPresets = mutableListOf<PatchColorPreset>()

        resolveAssetFile(dir, "templates.json")?.let { file ->
            try {
                val raw = file.readText().trim()
                val arr: JSONArray = if (raw.startsWith("{")) {
                    val obj = JSONObject(raw)
                    replaceBuiltIn = obj.optBoolean("replaceBuiltIn", false)
                    obj.optJSONArray("templates") ?: JSONArray()
                } else {
                    JSONArray(raw)
                }

                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    parseVideoTemplate(item)?.let { templates.add(it) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menghurai templates.json dalam PCK patch", e)
            }
        }

        resolveAssetFile(dir, "color_presets.json")?.let { file ->
            try {
                val raw = file.readText().trim()
                val arr: JSONArray = if (raw.startsWith("{")) {
                    JSONObject(raw).optJSONArray("presets") ?: JSONArray()
                } else {
                    JSONArray(raw)
                }

                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    parseColorPreset(item)?.let { colorPresets.add(it) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menghurai color_presets.json dalam PCK patch", e)
            }
        }

        return ParsedPatchAssets(
            templates = templates,
            replaceBuiltInTemplates = replaceBuiltIn,
            colorPresets = colorPresets
        )
    }

    private fun parseVideoTemplate(obj: JSONObject): VideoTemplate? {
        val id = obj.optString("id").trim()
        val name = obj.optString("name").trim()
        if (id.isBlank() || name.isBlank()) return null

        val colorObj = obj.optJSONObject("colorConfig") ?: JSONObject()
        val transObj = obj.optJSONObject("transitionConfig") ?: JSONObject()

        return VideoTemplate(
            id = id,
            name = name,
            subtitle = obj.optString("subtitle", ""),
            category = enumOrDefault(obj.optString("category"), TemplateCategory.TIKTOK_REELS),
            badgeText = obj.optString("badgeText", "9:16 • Patch"),
            aspectRatio = enumOrDefault(obj.optString("aspectRatio"), AspectRatioPreset.TIKTOK_9_16),
            cropScaleMode = enumOrDefault(obj.optString("cropScaleMode"), CropScaleMode.FILL_CROP),
            colorConfig = ColorFilterConfig(
                preset = enumOrDefault(colorObj.optString("preset"), ColorFilterPreset.NONE),
                brightness = colorObj.optDouble("brightness", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                contrast = colorObj.optDouble("contrast", 1.0).toFloat().coerceIn(0.5f, 1.5f),
                saturation = colorObj.optDouble("saturation", 1.0).toFloat().coerceIn(0f, 2f)
            ),
            transitionConfig = TransitionConfig(
                joinMode = enumOrDefault(transObj.optString("joinMode"), JoinMode.OVERLAP),
                transitionType = enumOrDefault(transObj.optString("transitionType"), TransitionType.CROSSFADE),
                durationMs = transObj.optLong("durationMs", 700L).coerceIn(0L, 3_000L),
                endBehavior = enumOrDefault(transObj.optString("endBehavior"), VideoEndBehavior.FREEZE_FRAME)
            ),
            motionEffect = enumOrDefault(obj.optString("motionEffect"), CameraMotionEffect.NONE),
            motionIntensity = obj.optDouble("motionIntensity", 0.18).toFloat().coerceIn(0.05f, 0.50f),
            clipSpeed = obj.optDouble("clipSpeed", 1.0).toFloat().coerceIn(0.25f, 4.0f)
        )
    }

    private fun parseColorPreset(obj: JSONObject): PatchColorPreset? {
        val id = obj.optString("id").trim()
        val label = obj.optString("label").trim()
        if (id.isBlank() || label.isBlank()) return null

        return PatchColorPreset(
            id = id,
            label = label,
            basePreset = enumOrDefault(obj.optString("basePreset"), ColorFilterPreset.NONE),
            brightness = obj.optDouble("brightness", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
            contrast = obj.optDouble("contrast", 1.0).toFloat().coerceIn(0.5f, 1.5f),
            saturation = obj.optDouble("saturation", 1.0).toFloat().coerceIn(0f, 2f)
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T {
        return try {
            if (name.isBlank()) default else enumValueOf<T>(name.trim())
        } catch (_: Exception) {
            default
        }
    }
}
