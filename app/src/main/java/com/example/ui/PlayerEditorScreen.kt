package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.KinoSceneRenderer
import com.example.media.NarrationManager
import com.example.model.AspectRatioOption
import com.example.model.KinoProject
import com.example.model.KinoScene
import com.example.model.TransitionType
import com.example.model.WeatherType
import com.example.ui.components.KinoCanvasStage
import com.example.ui.theme.KinoBg
import com.example.ui.theme.KinoCoral
import com.example.ui.theme.KinoCyan
import com.example.ui.theme.KinoGold
import com.example.ui.theme.KinoOutline
import com.example.ui.theme.KinoSuccess
import com.example.ui.theme.KinoSurface
import com.example.ui.theme.KinoSurfaceElevated
import com.example.ui.theme.KinoTextSecondary
import com.example.viewmodel.ExportUiState
import com.example.viewmodel.SceneRefineState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerEditorScreen(
    project: KinoProject,
    exportState: ExportUiState,
    sceneRefineState: SceneRefineState,
    onBack: () -> Unit,
    onToggleAspectRatio: (AspectRatioOption) -> Unit,
    onSaveScene: (Int, KinoScene) -> Unit,
    onRefineSceneWithAi: (Int, String, (KinoScene) -> Unit) -> Unit,
    onClearRefineState: () -> Unit,
    onStartExport: (Int) -> Unit,
    onCancelOrDismissExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val narration = remember(context) { NarrationManager(context) }

    var isPlaying by remember(project.id) { mutableStateOf(true) }
    var isLooping by remember { mutableStateOf(true) }
    var narrationEnabled by remember { mutableStateOf(false) }
    var speedMultiplier by remember { mutableFloatStateOf(1f) }
    var currentTimeSec by remember(project.id) { mutableDoubleStateOf(0.0) }

    var editingSceneIndex by remember { mutableStateOf<Int?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    val totalDuration = project.totalDurationSec
    val currentLoc = KinoSceneRenderer.locateAtTime(project, currentTimeSec)
    val activeSceneIndex = currentLoc?.sceneIndex ?: 0

    BackHandler(onBack = {
        narration.stop()
        onBack()
    })

    DisposableEffect(Unit) {
        onDispose { narration.release() }
    }

    // Precision 60fps playback loop
    LaunchedEffect(project.id, isPlaying, isLooping, speedMultiplier, totalDuration) {
        if (!isPlaying) {
            narration.stop()
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).coerceIn(0.0, 0.05)
                    val next = currentTimeSec + dt * speedMultiplier
                    if (next >= totalDuration) {
                        if (isLooping) {
                            currentTimeSec = 0.0
                            narration.resetKey()
                        } else {
                            currentTimeSec = totalDuration
                            isPlaying = false
                        }
                    } else {
                        currentTimeSec = next
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    // Synchronized TTS narration on scene change
    LaunchedEffect(activeSceneIndex, isPlaying, narrationEnabled, project.id) {
        val scene = project.scenes.getOrNull(activeSceneIndex) ?: return@LaunchedEffect
        if (isPlaying && narrationEnabled) {
            narration.speakForScene(
                sceneKey = "${project.id}_scene_$activeSceneIndex",
                text = scene.narratorText.ifBlank { scene.caption },
                enabled = true
            )
        } else {
            narration.stop()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KinoBg)
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    narration.stop()
                    onBack()
                },
                modifier = Modifier.testTag("player_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.aspectRatio} • 60 FPS • ${project.scenes.size} cenas",
                    style = MaterialTheme.typography.labelSmall,
                    color = KinoCyan
                )
            }
            // Format flip button
            TextButton(
                onClick = {
                    val next = if (project.aspectOption == AspectRatioOption.LANDSCAPE) {
                        AspectRatioOption.PORTRAIT
                    } else AspectRatioOption.LANDSCAPE
                    onToggleAspectRatio(next)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(project.aspectRatio, color = KinoGold, style = MaterialTheme.typography.labelMedium)
            }
            Button(
                onClick = {
                    isPlaying = false
                    narration.stop()
                    showExportDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = KinoCoral, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .padding(end = 6.dp)
                    .testTag("export_mp4_button")
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("MP4", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Scrollable studio stage & timeline so small viewports never clip
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 60fps Live Stage
            val isPortrait = project.aspectOption == AspectRatioOption.PORTRAIT
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                val stageModifier = if (isPortrait) {
                    Modifier
                        .height(340.dp)
                        .aspectRatio(9f / 16f)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                }
                Box(
                    modifier = stageModifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                        .clickable { isPlaying = !isPlaying }
                ) {
                    KinoCanvasStage(
                        project = project,
                        timeSec = currentTimeSec,
                        showHud = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Timeline Scrubber & Timecode
            Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = currentTimeSec.toFloat().coerceIn(0f, totalDuration.toFloat()),
                    onValueChange = {
                        currentTimeSec = it.toDouble()
                        narration.resetKey()
                    },
                    valueRange = 0f..totalDuration.toFloat().coerceAtLeast(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = KinoCyan,
                        activeTrackColor = KinoCyan,
                        inactiveTrackColor = KinoOutline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatTimecode(currentTimeSec),
                        style = MaterialTheme.typography.labelMedium,
                        color = KinoCyan
                    )
                    Text(
                        text = "Cena ${activeSceneIndex + 1}/${project.scenes.size}  •  ${formatTimecode(totalDuration)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = KinoTextSecondary
                    )
                }
            }

            // Transport Bar
            Surface(
                color = KinoSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, KinoOutline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = { narrationEnabled = !narrationEnabled }) {
                        Icon(
                            imageVector = if (narrationEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = "Alternar narração",
                            tint = if (narrationEnabled) KinoCyan else KinoTextSecondary
                        )
                    }
                    IconButton(onClick = {
                        val prev = (activeSceneIndex - 1).coerceAtLeast(0)
                        currentTimeSec = KinoSceneRenderer.sceneStartTime(project, prev)
                        narration.resetKey()
                    }) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Cena anterior", tint = Color.White)
                    }
                    Surface(
                        color = KinoCoral,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (!isPlaying && currentTimeSec >= totalDuration - 0.05) {
                                    currentTimeSec = 0.0
                                }
                                isPlaying = !isPlaying
                            }
                            .testTag("play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    IconButton(onClick = {
                        val next = (activeSceneIndex + 1).coerceAtMost(project.scenes.lastIndex)
                        currentTimeSec = KinoSceneRenderer.sceneStartTime(project, next)
                        narration.resetKey()
                    }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Próxima cena", tint = Color.White)
                    }
                    IconButton(onClick = { isLooping = !isLooping }) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = "Alternar repetição",
                            tint = if (isLooping) KinoCyan else KinoTextSecondary
                        )
                    }
                }
            }

            // Speed & Edit active scene row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(0.5f, 1f, 1.5f).forEach { spd ->
                    val selected = speedMultiplier == spd
                    FilterChip(
                        selected = selected,
                        onClick = { speedMultiplier = spd },
                        label = { Text("${spd}x", style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = KinoSurface,
                            selectedContainerColor = KinoCyan.copy(alpha = 0.2f),
                            selectedLabelColor = KinoCyan
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = KinoOutline,
                            selectedBorderColor = KinoCyan
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = {
                        isPlaying = false
                        editingSceneIndex = activeSceneIndex
                    },
                    border = BorderStroke(1.dp, KinoCoral.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("edit_active_scene_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = KinoCoral, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Editar cena", color = Color.White)
                }
            }

            // Visual Timeline Scene Strip
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "LINHA DO TEMPO DAS CENAS",
                    style = MaterialTheme.typography.labelSmall,
                    color = KinoTextSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(project.scenes) { idx, scene ->
                        val selected = idx == activeSceneIndex
                        Surface(
                            color = if (selected) KinoSurfaceElevated else KinoSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) KinoCyan else KinoOutline
                            ),
                            modifier = Modifier
                                .width(138.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    currentTimeSec = KinoSceneRenderer.sceneStartTime(project, idx) + 0.1
                                    narration.resetKey()
                                }
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(68.dp)
                                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                                ) {
                                    KinoCanvasStage(
                                        project = project.copy(scenes = listOf(scene)),
                                        timeSec = scene.durationSec * 0.45,
                                        showHud = false,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "${idx + 1}. ${scene.title}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) KinoCyan else Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${scene.durationSec.roundToInt()}s • ${WeatherType.fromWire(scene.weatherType).label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KinoTextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active scene narrator preview card
            currentLoc?.scene?.let { activeScene ->
                if (activeScene.narratorText.isNotBlank()) {
                    Surface(
                        color = KinoSurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, KinoOutline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "NARRAÇÃO • CENA ${activeSceneIndex + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = KinoGold
                            )
                            Text(
                                text = activeScene.narratorText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Scene Editor Bottom Sheet
    editingSceneIndex?.let { sceneIdx ->
        val scene = project.scenes.getOrNull(sceneIdx)
        if (scene != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    onClearRefineState()
                    editingSceneIndex = null
                },
                sheetState = sheetState,
                containerColor = KinoSurfaceElevated
            ) {
                SceneEditorSheetContent(
                    sceneIndex = sceneIdx,
                    scene = scene,
                    refineState = sceneRefineState,
                    onSave = { updated ->
                        onSaveScene(sceneIdx, updated)
                        onClearRefineState()
                        editingSceneIndex = null
                    },
                    onRefineWithAi = { instruction ->
                        onRefineSceneWithAi(sceneIdx, instruction) {
                            editingSceneIndex = null
                        }
                    }
                )
            }
        }
    }

    // Export MP4 Dialog
    if (showExportDialog) {
        ExportMp4Dialog(
            project = project,
            exportState = exportState,
            onStart = { fps -> onStartExport(fps) },
            onShare = { uri ->
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "video/mp4"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Compartilhar vídeo MP4"))
            },
            onDismiss = {
                onCancelOrDismissExport()
                showExportDialog = false
            }
        )
    }
}

@Composable
private fun SceneEditorSheetContent(
    sceneIndex: Int,
    scene: KinoScene,
    refineState: SceneRefineState,
    onSave: (KinoScene) -> Unit,
    onRefineWithAi: (String) -> Unit
) {
    var title by remember(sceneIndex, scene) { mutableStateOf(scene.title) }
    var caption by remember(sceneIndex, scene) { mutableStateOf(scene.caption) }
    var narrator by remember(sceneIndex, scene) { mutableStateOf(scene.narratorText) }
    var duration by remember(sceneIndex, scene) { mutableFloatStateOf(scene.durationSec.toFloat()) }
    var weather by remember(sceneIndex, scene) { mutableStateOf(WeatherType.fromWire(scene.weatherType)) }
    var transition by remember(sceneIndex, scene) { mutableStateOf(TransitionType.fromWire(scene.transition)) }
    var aiInstruction by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Editar Cena ${sceneIndex + 1}",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(60) },
            label = { Text("Título da cena") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = caption,
            onValueChange = { caption = it.take(120) },
            label = { Text("Legenda animada") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = narrator,
            onValueChange = { narrator = it.take(400) },
            label = { Text("Narração (TTS)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Duração", color = KinoTextSecondary, style = MaterialTheme.typography.bodyMedium)
            Text("${String.format(Locale.US, "%.1f", duration)}s", color = KinoCyan, style = MaterialTheme.typography.labelMedium)
        }
        Slider(
            value = duration,
            onValueChange = { duration = it },
            valueRange = 3.0f..10.0f,
            colors = SliderDefaults.colors(thumbColor = KinoCyan, activeTrackColor = KinoCyan)
        )

        Text("CLIMA / PARTÍCULAS", style = MaterialTheme.typography.labelSmall, color = KinoTextSecondary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WeatherType.entries.forEach { w ->
                FilterChip(
                    selected = weather == w,
                    onClick = { weather = w },
                    label = { Text(w.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Text("TRANSIÇÃO", style = MaterialTheme.typography.labelSmall, color = KinoTextSecondary)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TransitionType.entries.forEach { tr ->
                FilterChip(
                    selected = transition == tr,
                    onClick = { transition = tr },
                    label = { Text(tr.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Button(
            onClick = {
                onSave(
                    scene.copy(
                        title = title.ifBlank { "Cena ${sceneIndex + 1}" },
                        caption = caption,
                        narratorText = narrator,
                        durationSec = duration.toDouble(),
                        weatherType = weather.name,
                        transition = transition.name
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = KinoCoral, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Salvar alterações da cena")
        }

        // AI Scene Refine Block
        Surface(
            color = KinoSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, KinoCyan.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = KinoCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refinar só esta cena com IA", style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                OutlinedTextField(
                    value = aiInstruction,
                    onValueChange = { aiInstruction = it },
                    placeholder = { Text(stringResource(R.string.refine_scene_hint)) },
                    enabled = refineState !is SceneRefineState.Refining,
                    modifier = Modifier.fillMaxWidth()
                )
                if (refineState is SceneRefineState.Error) {
                    Text(refineState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(
                    onClick = { onRefineWithAi(aiInstruction) },
                    enabled = refineState !is SceneRefineState.Refining,
                    border = BorderStroke(1.dp, KinoCyan),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    if (refineState is SceneRefineState.Refining) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = KinoCyan, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Recriando cena...", color = KinoCyan)
                    } else {
                        Text("Aplicar IA nesta cena", color = KinoCyan)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun ExportMp4Dialog(
    project: KinoProject,
    exportState: ExportUiState,
    onStart: (Int) -> Unit,
    onShare: (android.net.Uri) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFps by remember { mutableStateOf(30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = KinoSurfaceElevated,
        title = { Text(stringResource(R.string.export_mp4), color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (exportState) {
                    ExportUiState.Idle -> {
                        Text(
                            "Renderiza o vídeo em ${project.aspectOption.widthPx}×${project.aspectOption.heightPx} (H.264) usando o mesmo motor 60 fps e salva em Movies/KinoFlow.",
                            color = KinoTextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(30, 60).forEach { fps ->
                                FilterChip(
                                    selected = selectedFps == fps,
                                    onClick = { selectedFps = fps },
                                    label = { Text("$fps FPS") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                    is ExportUiState.Exporting -> {
                        Text(
                            "Renderizando frame ${exportState.frame} de ${exportState.totalFrames}...",
                            color = KinoCyan,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LinearProgressIndicator(
                            progress = { exportState.progress },
                            color = KinoCyan,
                            trackColor = KinoOutline,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp))
                        )
                        Text(
                            "${(exportState.progress * 100).roundToInt()}%",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    is ExportUiState.Done -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = KinoSuccess)
                            Text("Vídeo exportado com sucesso!", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                        val kb = (exportState.result.fileSizeBytes / 1024L).coerceAtLeast(1L)
                        val loc = if (exportState.result.savedToGallery) "Salvo em Movies/KinoFlow" else "Pronto para compartilhar"
                        Text(
                            "$loc • ${exportState.result.framesRendered} frames • ${kb} KB",
                            color = KinoTextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    is ExportUiState.Error -> {
                        Text(exportState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            when (exportState) {
                ExportUiState.Idle, is ExportUiState.Error -> {
                    Button(
                        onClick = { onStart(selectedFps) },
                        colors = ButtonDefaults.buttonColors(containerColor = KinoCoral, contentColor = Color.White)
                    ) {
                        Text("Renderizar MP4")
                    }
                }
                is ExportUiState.Done -> {
                    Button(
                        onClick = { onShare(exportState.result.shareUri) },
                        colors = ButtonDefaults.buttonColors(containerColor = KinoCyan, contentColor = KinoBg)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.share_video))
                    }
                }
                is ExportUiState.Exporting -> Unit
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (exportState is ExportUiState.Exporting) "Cancelar" else "Fechar", color = Color.White)
            }
        }
    )
}

private fun formatTimecode(sec: Double): String {
    val safe = sec.coerceAtLeast(0.0)
    val mins = (safe / 60.0).toInt()
    val rem = (safe % 60.0).toInt()
    val tenths = ((safe - safe.toInt()) * 10).toInt()
    return String.format(Locale.US, "%02d:%02d.%d", mins, rem, tenths)
}
