package com.muzrc.klipsync.model

data class UpdateReleaseData(
    val latestVersion: String,
    val versionCode: Int,
    val releaseNotes: String,
    val downloadUrl: String
) {
    val hasValidUrl: Boolean
        get() = downloadUrl.startsWith("https://") || downloadUrl.startsWith("http://")
}

data class PckPatchReleaseData(
    val patchVersion: Int,
    val currentPatchVersion: Int,
    val minAppVersionCode: Int,
    val patchNotes: String,
    val patchUrl: String,
    val sha256: String = ""
) {
    val hasValidUrl: Boolean
        get() = patchUrl.startsWith("https://") || patchUrl.startsWith("http://")
}

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data class Checking(val progress: Float = 0f) : UpdateCheckState
    data class UpToDate(
        val currentVersion: String,
        val installedPatchVersion: Int = 0
    ) : UpdateCheckState
    data class UpdateAvailable(val release: UpdateReleaseData) : UpdateCheckState
    data class Downloading(
        val release: UpdateReleaseData,
        val downloadId: Long,
        val progressPercent: Int = 0,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = -1L
    ) : UpdateCheckState
    data class ReadyToInstall(
        val release: UpdateReleaseData,
        val downloadId: Long,
        val localUriString: String? = null
    ) : UpdateCheckState
    data class PatchAvailable(val patch: PckPatchReleaseData) : UpdateCheckState
    data class PatchApplying(
        val patch: PckPatchReleaseData,
        val progressPercent: Int = 0,
        val statusText: String = "Memuat turun fail patch..."
    ) : UpdateCheckState
    data class PatchApplied(
        val patchVersion: Int,
        val templateCount: Int,
        val colorPresetCount: Int
    ) : UpdateCheckState
    data class Error(
        val message: String,
        val errorCode: ErrorCode = ErrorCode.UNKNOWN
    ) : UpdateCheckState

    enum class ErrorCode {
        NETWORK, PARSE, TIMEOUT, UNKNOWN
    }
}
