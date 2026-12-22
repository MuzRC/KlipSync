package com.muzrc.klipsync.ui.tabs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.ControlCamera
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.East
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.West
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muzrc.klipsync.model.AspectRatioPreset
import com.muzrc.klipsync.model.CameraMotionEffect
import com.muzrc.klipsync.model.JoinMode
import com.muzrc.klipsync.model.TransitionConfig
import com.muzrc.klipsync.model.TransitionType
import com.muzrc.klipsync.model.VideoClip
import com.muzrc.klipsync.model.VideoEndBehavior
import com.muzrc.klipsync.util.TimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClipsTabPanel(
    clips: List<VideoClip>,
    selectedClipId: String?,
    transitionConfig: TransitionConfig,
    hasLongerAudio: Boolean,
    aspectRatio: AspectRatioPreset = AspectRatioPreset.TIKTOK_9_16,
    effectiveAudioDurationMs: Long = 0L,
    isStatic916Ready: Boolean = false,
    onSelectClip: (String) -> Unit,
    onAddClips: (List<Uri>) -> Unit,
    onRemoveClip: (String) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onTrimClip: (String, Long, Long) -> Unit,
    onImageDurationChange: (String, Long) -> Unit,
    onCutClip: (String) -> Unit,
    onLoopCountChange: (String, Int) -> Unit,
    onRotateClip: (String) -> Unit,
    onMirrorClip: (String) -> Unit,
    onMotionEffectChange: (String, CameraMotionEffect) -> Unit,
    onMotionIntensityChange: (String, Float) -> Unit,
    onApplyMotionToAll: (CameraMotionEffect, Float) -> Unit,
    onJoinModeChange: (JoinMode) -> Unit,
    onTransitionTypeChange: (TransitionType) -> Unit,
    onTransitionDurationChange: (Long) -> Unit,
    onEndBehaviorChange: (VideoEndBehavior) -> Unit,
    onFreezeFrameZoomChange: (Boolean) -> Unit = {},
    onApplyStatic916Preset: () -> Unit = {},
    onMatchImageToAudio: (String) -> Unit = {}
) {
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddClips(uris)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddClips(uris)
        }
    }

    val isLoopingActive = clips.any { it.loopCount > 1 } ||
        (clips.isNotEmpty() && hasLongerAudio && transitionConfig.endBehavior == VideoEndBehavior.LOOP_TO_AUDIO)
    val showTransitionControls = clips.size > 1 || isLoopingActive

    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
        selectedLabelColor = MaterialTheme.colorScheme.primary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Baris Butang Utama (Bersih tanpa butang terapung bertindih)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    videoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoCall,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "+ Video",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }

            OutlinedButton(
                onClick = {
                    imagePicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "+ Gambar",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }

        if (clips.isEmpty()) {
            Card(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Belum Ada Klip Visual",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tekan butang + Video atau + Gambar di atas untuk mula menyusun babak video anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (clips.any { it.isImage }) {
            val hasVideoClips = clips.any { !it.isImage }
            val hasAudioTrack = effectiveAudioDurationMs > 0L
            val isSingleImage = clips.size == 1 && clips.first().isImage
            val shortcutBorderColor = if (isStatic916Ready) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
            Card(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(if (isStatic916Ready) 1.5.dp else 1.dp, shortcutBorderColor),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isStatic916Ready) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.Smartphone
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = if (isStatic916Ready) {
                                "Aktif: Mod 9:16 Gambar Statik"
                            } else {
                                "Pintasan 9:16 Gambar + Audio Statik"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        if (hasAudioTrack) {
                            Text(
                                text = TimeFormatter.formatDurationMs(effectiveAudioDurationMs),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val helperMsg = buildString {
                        append("Tetapkan nisbah 9:16, matikan zoom/gerakan gambar, dan kekalkan bingkai statik hingga audio tamat.")
                        if (isSingleImage && hasAudioTrack) {
                            append(" Tempoh gambar tunggal akan disamakan tepat dengan panjang audio.")
                        }
                        if (hasVideoClips) {
                            append(" Klip video sedia ada tidak akan dipotong.")
                        }
                    }
                    Text(
                        text = helperMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val buttonText = when {
                        isStatic916Ready && hasAudioTrack -> "9:16 Statik Selaras Dengan Audio"
                        isStatic916Ready -> "9:16 Statik Aktif (Tekan Untuk Set Semula)"
                        hasAudioTrack -> "Padankan 9:16 Statik Ikut Audio"
                        else -> "Guna Mod 9:16 Statik"
                    }
                    OutlinedButton(
                        onClick = onApplyStatic916Preset,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isStatic916Ready) 0.45f else 0.75f)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (hasAudioTrack) Icons.Rounded.Sync else Icons.Rounded.Smartphone,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = buttonText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
            }
        }

        if (clips.isNotEmpty() && hasLongerAudio) {
            Card(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Apabila Visual Tamat Awal Daripada Lagu",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VideoEndBehavior.entries.forEach { behavior ->
                            val isSelected = transitionConfig.endBehavior == behavior
                            FilterChip(
                                selected = isSelected,
                                onClick = { onEndBehaviorChange(behavior) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                leadingIcon = {
                                    Icon(
                                        imageVector = iconForEndBehavior(behavior),
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text(behavior.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    if (transitionConfig.endBehavior == VideoEndBehavior.FREEZE_FRAME) {
                        Text(
                            text = "Gaya Sambungan Freeze Frame",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val isStaticSelected = !transitionConfig.enableFreezeFrameZoom
                            FilterChip(
                                selected = isStaticSelected,
                                onClick = { onFreezeFrameZoomChange(false) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isStaticSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text("Statik (Disyorkan)", fontSize = 11.5.sp) }
                            )

                            val isZoomSelected = transitionConfig.enableFreezeFrameZoom
                            FilterChip(
                                selected = isZoomSelected,
                                onClick = { onFreezeFrameZoomChange(true) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isZoomSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomIn,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text("Slow Zoom", fontSize = 11.5.sp) }
                            )
                        }
                    }
                }
            }
        }

        if (showTransitionControls) {
            Card(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Cara Gabungan Klip / Gambar",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        JoinMode.entries.forEach { mode ->
                            val isSelected = transitionConfig.joinMode == mode
                            val joinIcon = if (mode == JoinMode.OVERLAP) {
                                Icons.Rounded.Layers
                            } else {
                                Icons.Rounded.LinearScale
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { onJoinModeChange(mode) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                leadingIcon = {
                                    Icon(
                                        imageVector = joinIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text(mode.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    Text(
                        text = "Transisi Antara Babak & Loop",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TransitionType.entries.forEach { type ->
                            val isSelected = transitionConfig.transitionType == type
                            FilterChip(
                                selected = isSelected,
                                onClick = { onTransitionTypeChange(type) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                leadingIcon = {
                                    Icon(
                                        imageVector = iconForTransition(type),
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text(type.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    if (transitionConfig.joinMode == JoinMode.OVERLAP ||
                        transitionConfig.transitionType != TransitionType.NONE
                    ) {
                        val currentTransMs = transitionConfig.durationMs.coerceIn(300L, 2500L)
                        val snappedTransMs = (((currentTransMs + 50L) / 100L) * 100L).coerceIn(300L, 2500L)
                        val sec = snappedTransMs / 1000f
                        Text(
                            text = "Tempoh Transisi / Pertindihan: ${String.format(Locale.US, "%.1f", sec)}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val nextMs = (snappedTransMs - 100L).coerceIn(300L, 2500L)
                                    onTransitionDurationChange(nextMs)
                                },
                                enabled = snappedTransMs > 300L,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Text(
                                    text = "-",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Slider(
                                value = currentTransMs.toFloat(),
                                onValueChange = {
                                    val nextMs = (((it.toLong() + 50L) / 100L) * 100L).coerceIn(300L, 2500L)
                                    onTransitionDurationChange(nextMs)
                                },
                                valueRange = 300f..2500f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                            )

                            OutlinedButton(
                                onClick = {
                                    val nextMs = (snappedTransMs + 100L).coerceIn(300L, 2500L)
                                    onTransitionDurationChange(nextMs)
                                },
                                enabled = snappedTransMs < 2500L,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Text(
                                    text = "+",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        clips.forEachIndexed { index, clip ->
            val isSelected = clip.id == selectedClipId
            Card(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.clickable { onSelectClip(clip.id) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val typePrefix = if (clip.isImage) "[Gambar] " else ""
                        Text(
                            text = "${index + 1}. $typePrefix${clip.displayName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onMoveUp(index) },
                                enabled = index > 0,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    contentDescription = "Naik",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveDown(index) },
                                enabled = index < clips.lastIndex,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    contentDescription = "Turun",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onRemoveClip(clip.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Padam",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (clip.isImage) {
                        val minDurMs = 1_000L
                        val maxAllowedMs = 1_800_000L
                        val rawCurrentMs = clip.singlePlayDurationMs.coerceIn(minDurMs, maxAllowedMs)
                        val maxSliderMs = maxOf(
                            30_000L,
                            if (effectiveAudioDurationMs > 0L) {
                                ((effectiveAudioDurationMs + 99L) / 100L) * 100L
                            } else {
                                0L
                            },
                            ((rawCurrentMs + 99L) / 100L) * 100L
                        ).coerceAtMost(maxAllowedMs)
                        val snappedCurrentMs = (((rawCurrentMs + 50L) / 100L) * 100L)
                            .coerceIn(minDurMs, maxSliderMs)
                        val isExactAudioMatch = effectiveAudioDurationMs > 0L &&
                            kotlin.math.abs(rawCurrentMs - effectiveAudioDurationMs) <= 100L
                        val stepMs = 100L
                        val durDisplay = if (rawCurrentMs >= 60_000L) {
                            val secText = String.format(Locale.US, "%.1f", rawCurrentMs / 1000f)
                            "${TimeFormatter.formatDurationMs(rawCurrentMs)} ($secText saat)"
                        } else if (isExactAudioMatch) {
                            "${String.format(Locale.US, "%.1f", rawCurrentMs / 1000f)} saat"
                        } else {
                            "${String.format(Locale.US, "%.1f", snappedCurrentMs / 1000f)} saat"
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tempoh Paparan Gambar: $durDisplay",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (effectiveAudioDurationMs > 0L) {
                                OutlinedButton(
                                    onClick = { onMatchImageToAudio(clip.id) },
                                    enabled = !isExactAudioMatch,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isExactAudioMatch) {
                                            MaterialTheme.colorScheme.outlineVariant
                                        } else {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                        }
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .height(28.dp)
                                ) {
                                    Text(
                                        text = if (isExactAudioMatch) {
                                            "Selaras"
                                        } else {
                                            "Ikut Audio (${TimeFormatter.formatDurationMs(effectiveAudioDurationMs)})"
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val nextMs = (snappedCurrentMs - stepMs).coerceIn(minDurMs, maxSliderMs)
                                    onImageDurationChange(clip.id, nextMs)
                                },
                                enabled = snappedCurrentMs > minDurMs,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Text(
                                    text = "-",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Slider(
                                value = rawCurrentMs.coerceIn(minDurMs, maxSliderMs).toFloat(),
                                onValueChange = {
                                    val nextMs = (((it.toLong() + 50L) / 100L) * 100L)
                                        .coerceIn(minDurMs, maxSliderMs)
                                    onImageDurationChange(clip.id, nextMs)
                                },
                                valueRange = minDurMs.toFloat()..maxSliderMs.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                            )

                            OutlinedButton(
                                onClick = {
                                    val nextMs = (snappedCurrentMs + stepMs).coerceIn(minDurMs, maxSliderMs)
                                    onImageDurationChange(clip.id, nextMs)
                                },
                                enabled = snappedCurrentMs < maxSliderMs,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Text(
                                    text = "+",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (maxSliderMs > 30_000L) {
                            Text(
                                text = "Julat pelaras diluaskan sehingga ${TimeFormatter.formatDurationMs(maxSliderMs)} supaya tempoh gambar panjang tidak terpotong ke 30s.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = "Potong: ${TimeFormatter.formatPreciseMs(clip.trimStartMs)} – ${TimeFormatter.formatPreciseMs(clip.trimEndMs)} • Laju ${clip.speed}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (clip.originalDurationMs > 300L) {
                            RangeSlider(
                                value = clip.trimStartMs.toFloat()..clip.trimEndMs.toFloat(),
                                onValueChange = { range ->
                                    onTrimClip(
                                        clip.id,
                                        range.start.toLong(),
                                        range.endInclusive.toLong()
                                    )
                                },
                                valueRange = 0f..clip.originalDurationMs.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ControlCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Gerakan Kamera (Zoom / Pan)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (clips.size > 1) {
                            TextButton(
                                onClick = { onApplyMotionToAll(clip.motionEffect, clip.motionIntensity) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text("Guna Semua", fontSize = 11.sp)
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CameraMotionEffect.entries.forEach { motion ->
                            val motionSelected = clip.motionEffect == motion
                            FilterChip(
                                selected = motionSelected,
                                onClick = { onMotionEffectChange(clip.id, motion) },
                                colors = chipColors,
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = motionSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    selectedBorderColor = MaterialTheme.colorScheme.primary
                                ),
                                leadingIcon = {
                                    Icon(
                                        imageVector = iconForCameraMotion(motion),
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text(motion.label, fontSize = 11.sp) },
                                modifier = Modifier.height(32.dp)
                            )
                        }
                    }

                    if (clip.motionEffect != CameraMotionEffect.NONE) {
                        val currentPct = (clip.motionIntensity.coerceIn(0.05f, 0.50f) * 100f)
                            .roundToInt()
                            .coerceIn(5, 50)
                        val snappedIntensity = currentPct / 100f
                        val amountLabel = when (clip.motionEffect) {
                            CameraMotionEffect.ZOOM_IN -> "Tahap Zoom In: +$currentPct% (1.00x → ${String.format(Locale.US, "%.2fx", 1.0f + snappedIntensity)})"
                            CameraMotionEffect.ZOOM_OUT -> "Tahap Zoom Out: -$currentPct% (${String.format(Locale.US, "%.2fx", 1.0f + snappedIntensity)} → 1.00x)"
                            CameraMotionEffect.PAN_LEFT,
                            CameraMotionEffect.PAN_RIGHT -> "Jarak Gerakan Pan: $currentPct%"
                            else -> ""
                        }
                        Text(
                            text = amountLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val nextPct = (currentPct - 1).coerceIn(5, 50)
                                    onMotionIntensityChange(clip.id, nextPct / 100f)
                                },
                                enabled = currentPct > 5,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Text(
                                    text = "-",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Slider(
                                value = snappedIntensity,
                                onValueChange = {
                                    val nextPct = (it * 100f).roundToInt().coerceIn(5, 50)
                                    onMotionIntensityChange(clip.id, nextPct / 100f)
                                },
                                valueRange = 0.05f..0.50f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(30.dp)
                            )

                            OutlinedButton(
                                onClick = {
                                    val nextPct = (currentPct + 1).coerceIn(5, 50)
                                    onMotionIntensityChange(clip.id, nextPct / 100f)
                                },
                                enabled = currentPct < 50,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Text(
                                    text = "+",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCutClip(clip.id) },
                            enabled = clip.singlePlayDurationMs >= 500L,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Belah", fontSize = 11.5.sp, modifier = Modifier.padding(start = 4.dp))
                        }

                        OutlinedButton(
                            onClick = { onRotateClip(clip.id) },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("${clip.rotationDegrees}°", fontSize = 11.5.sp, modifier = Modifier.padding(start = 4.dp))
                        }

                        OutlinedButton(
                            onClick = { onMirrorClip(clip.id) },
                            border = BorderStroke(
                                1.dp,
                                if (clip.isMirrored) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(if (clip.isMirrored) "Cermin: Ya" else "Cermin", fontSize = 11.5.sp, modifier = Modifier.padding(start = 4.dp))
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { onLoopCountChange(clip.id, clip.loopCount - 1) },
                                enabled = clip.loopCount > 1,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("-")
                            }
                            Text(
                                text = "Loop ${clip.loopCount}x",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            OutlinedButton(
                                onClick = { onLoopCountChange(clip.id, clip.loopCount + 1) },
                                enabled = clip.loopCount < 20,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("+")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun iconForCameraMotion(effect: CameraMotionEffect): ImageVector {
    return when (effect) {
        CameraMotionEffect.NONE -> Icons.Rounded.Block
        CameraMotionEffect.ZOOM_IN -> Icons.Rounded.ZoomIn
        CameraMotionEffect.ZOOM_OUT -> Icons.Rounded.ZoomOut
        CameraMotionEffect.PAN_LEFT -> Icons.Rounded.West
        CameraMotionEffect.PAN_RIGHT -> Icons.Rounded.East
    }
}

private fun iconForEndBehavior(behavior: VideoEndBehavior): ImageVector {
    return when {
        behavior == VideoEndBehavior.LOOP_TO_AUDIO -> Icons.Rounded.Repeat
        behavior.label.contains("Zoom", ignoreCase = true) -> Icons.Rounded.CenterFocusStrong
        else -> Icons.Rounded.StopCircle
    }
}

private fun iconForTransition(type: TransitionType): ImageVector {
    return when {
        type == TransitionType.NONE -> Icons.Rounded.Block
        type.label.contains("Cross", ignoreCase = true) -> Icons.Rounded.BlurOn
        type.label.contains("Fade", ignoreCase = true) -> Icons.Rounded.Contrast
        type.label.contains("Slide", ignoreCase = true) -> Icons.Rounded.Swipe
        type.label.contains("Zoom", ignoreCase = true) -> Icons.Rounded.ZoomIn
        else -> Icons.Rounded.AutoAwesomeMotion
    }
}
