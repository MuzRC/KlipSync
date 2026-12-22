package com.muzrc.klipsync.ui.dialogs

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muzrc.klipsync.model.ExportConfig
import com.muzrc.klipsync.model.ExportFrameRate
import com.muzrc.klipsync.model.ExportQualityProfile
import com.muzrc.klipsync.model.ExportResolution
import com.muzrc.klipsync.model.ExportStage
import com.muzrc.klipsync.model.ExportState
import com.muzrc.klipsync.util.TimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportDialog(
    exportConfig: ExportConfig,
    exportState: ExportState,
    finalDurationMs: Long,
    hasAudio: Boolean = true,
    isStaticImageOnlyProject: Boolean = false,
    onQualityProfileChange: (ExportQualityProfile) -> Unit = {},
    onResolutionChange: (ExportResolution) -> Unit,
    onFrameRateChange: (ExportFrameRate) -> Unit,
    onStartExport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
        selectedLabelColor = MaterialTheme.colorScheme.primary
    )

    val estimatedBytes = exportConfig.estimateFileSizeBytes(
        durationMs = finalDurationMs,
        hasAudio = hasAudio,
        isStaticImageOnlyProject = isStaticImageOnlyProject
    )
    val estimatedMb = estimatedBytes / (1024.0 * 1024.0)
    val targetBitrateBps = exportConfig.resolveTargetVideoBitrateBps(isStaticImageOnlyProject)
    val bitrateLabel = if (targetBitrateBps >= 1_000_000) {
        String.format(Locale.US, "%.1f Mbps", targetBitrateBps / 1_000_000.0)
    } else {
        "${targetBitrateBps / 1_000} kbps"
    }
    val effectiveFps = exportConfig.resolveEffectiveFrameRate(isStaticImageOnlyProject)
    val iFrameSec = exportConfig.resolveIFrameIntervalSeconds(isStaticImageOnlyProject).toInt()
    val modeLabel = if (exportConfig.shouldUseCbrBitrateMode(isStaticImageOnlyProject)) "CBR" else "VBR"

    AlertDialog(
        onDismissRequest = {
            if (exportState !is ExportState.Exporting) {
                onDismiss()
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Eksport Video MP4",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (exportState) {
                    is ExportState.Idle -> {
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Durasi: ${TimeFormatter.formatDurationMs(finalDurationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = String.format(Locale.US, "Anggaran ~%.1f MB", estimatedMb),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "Sasaran: $bitrateLabel ($modeLabel) • ${exportConfig.resolution.shortEdgePx}p @ $effectiveFps FPS • Keyframe ${iFrameSec}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isStaticImageOnlyProject) {
                                    Text(
                                        text = "Gambar statik: saiz sebenar selalunya lebih kecil kerana bingkai kekal tidak berubah.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Profil Mampatan & WhatsApp",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExportQualityProfile.entries.forEach { profile ->
                                val isSelected = exportConfig.qualityProfile == profile
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onQualityProfileChange(profile) },
                                    colors = chipColors,
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                                        selectedBorderColor = MaterialTheme.colorScheme.primary
                                    ),
                                    label = { Text(profile.label, fontSize = 11.5.sp) },
                                    modifier = Modifier.height(34.dp)
                                )
                            }
                        }
                        Text(
                            text = exportConfig.qualityProfile.shortDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "Kualiti Resolusi",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExportResolution.entries.forEach { res ->
                                val isSelected = exportConfig.resolution == res
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onResolutionChange(res) },
                                    colors = chipColors,
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                                        selectedBorderColor = MaterialTheme.colorScheme.primary
                                    ),
                                    label = { Text(res.label, fontSize = 11.5.sp) },
                                    modifier = Modifier.height(34.dp)
                                )
                            }
                        }

                        Text(
                            text = "Kadar Bingkai (Frame Rate)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ExportFrameRate.entries.forEach { fps ->
                                val isSelected = exportConfig.frameRate == fps
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onFrameRateChange(fps) },
                                    colors = chipColors,
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSelected,
                                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                                        selectedBorderColor = MaterialTheme.colorScheme.primary
                                    ),
                                    label = { Text(fps.label, fontSize = 11.5.sp) },
                                    modifier = Modifier.height(34.dp)
                                )
                            }
                        }
                    }

                    is ExportState.Exporting -> {
                        val stageLabel = when (exportState.stage) {
                            ExportStage.PREPARING -> "Menyediakan..."
                            ExportStage.ENCODING -> "Mengekod video..."
                            ExportStage.SAVING -> "Menyimpan ke Galeri..."
                            ExportStage.FINALIZING -> "Menyelesaikan..."
                        }
                        Text(
                            text = "$stageLabel ${exportState.progressPercent}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { exportState.progressPercent / 100f },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        )
                    }

                    is ExportState.Success -> {
                        val hasMetadata =
                            exportState.fileSizeBytes > 0L || exportState.durationMs > 0L
                        val successText = if (hasMetadata) {
                            val sizeMb = exportState.fileSizeBytes / (1024.0 * 1024.0)
                            val durSec = exportState.durationMs / 1000.0
                            String.format(
                                Locale.US,
                                "Berjaya! %.1f saat, %.2f MB disimpan ke folder Movies/KlipSync.",
                                durSec,
                                sizeMb
                            )
                        } else {
                            "Berjaya! Video telah disimpan ke folder Movies/KlipSync di dalam Galeri anda."
                        }
                        Text(
                            text = successText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Button(
                            onClick = {
                                val videoUri = Uri.parse(exportState.savedUriString)
                                val baseIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(Intent.EXTRA_STREAM, videoUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                val waIntent = Intent(baseIntent).apply {
                                    setPackage("com.whatsapp")
                                }
                                try {
                                    context.startActivity(waIntent)
                                } catch (_: ActivityNotFoundException) {
                                    val waBizIntent = Intent(baseIntent).apply {
                                        setPackage("com.whatsapp.w4b")
                                    }
                                    try {
                                        context.startActivity(waBizIntent)
                                    } catch (_: ActivityNotFoundException) {
                                        context.startActivity(
                                            Intent.createChooser(baseIntent, "Kongsi Video KlipSync")
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Kongsi ke WhatsApp",
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(
                                        Intent.EXTRA_STREAM,
                                        Uri.parse(exportState.savedUriString)
                                    )
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "Kongsi Video KlipSync")
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Kongsi Aplikasi Lain",
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }

                    is ExportState.Error -> {
                        Text(
                            text = exportState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (exportState is ExportState.Idle) {
                Button(
                    onClick = onStartExport,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Mula Eksport", fontWeight = FontWeight.Bold)
                }
            } else if (exportState is ExportState.Success || exportState is ExportState.Error) {
                TextButton(onClick = onDismiss) {
                    Text("Tutup")
                }
            }
        },
        dismissButton = {
            if (exportState is ExportState.Idle || exportState is ExportState.Exporting) {
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        }
    )
}
