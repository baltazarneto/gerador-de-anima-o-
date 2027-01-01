package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AspectRatioOption
import com.example.model.KinoProject
import com.example.model.ShowcaseProjects
import com.example.model.VisualStyle
import com.example.ui.components.KinoLivePreviewCanvas
import com.example.ui.theme.KinoBg
import com.example.ui.theme.KinoCoral
import com.example.ui.theme.KinoCyan
import com.example.ui.theme.KinoGold
import com.example.ui.theme.KinoOutline
import com.example.ui.theme.KinoSurface
import com.example.ui.theme.KinoSurfaceElevated
import com.example.ui.theme.KinoTextSecondary
import com.example.viewmodel.GenerationUiState
import kotlin.math.roundToInt

private val STORY_SPARKS = listOf(
    "Um astronauta descobre um oceano brilhante sob o gelo de Europa",
    "Como a inteligência artificial conecta uma cidade futurista à noite",
    "Um faroleiro acende a luz em uma tempestade e guia um barco perdido",
    "Um avião de papel atravessa o mundo levando uma mensagem de esperança"
)

@Composable
fun StudioHomeScreen(
    userDisplayName: String,
    generationState: GenerationUiState,
    onGenerate: (String, AspectRatioOption, VisualStyle, Int) -> Unit,
    onClearError: () -> Unit,
    onOpenTemplate: (KinoProject) -> Unit,
    onSaveTemplate: (KinoProject) -> Unit,
    modifier: Modifier = Modifier
) {
    var storyPrompt by rememberSaveable { mutableStateOf("") }
    var selectedRatio by rememberSaveable { mutableStateOf(AspectRatioOption.LANDSCAPE) }
    var selectedStyle by rememberSaveable { mutableStateOf(VisualStyle.SPACE_EPIC) }
    var sceneCountSlider by rememberSaveable { mutableFloatStateOf(4f) }

    val isGenerating = generationState is GenerationUiState.Generating

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(KinoBg),
        contentPadding = PaddingValues(bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Banner with generated vector art
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .aspectRatio(16f / 8.5f)
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_hero_studio_1798762022863)
                } else null
                AsyncImage(
                    model = R.drawable.img_hero_studio_1798762022863,
                    contentDescription = "Estúdio KinoFlow",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0f to KinoBg.copy(alpha = 0.90f),
                                    0.58f to KinoBg.copy(alpha = 0.56f),
                                    1f to Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = KinoCyan.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "MOTOR 60 FPS • PRONTO PARA YOUTUBE",
                            style = MaterialTheme.typography.labelSmall,
                            color = KinoCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (userDisplayName.isNotBlank()) "Olá, ${userDisplayName.substringBefore(" ")}" else "Bem-vindo ao KinoFlow",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinoGold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Transforme histórias em animação fluida",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // AI Story Composer Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = KinoSurface),
                border = BorderStroke(1.dp, KinoOutline.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = KinoCoral,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Diretor de Animação com IA",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    OutlinedTextField(
                        value = storyPrompt,
                        onValueChange = {
                            storyPrompt = it.take(1800)
                            if (generationState is GenerationUiState.Error) onClearError()
                        },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.story_prompt_hint),
                                color = KinoTextSecondary.copy(alpha = 0.7f)
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        enabled = !isGenerating,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = KinoCyan,
                            unfocusedBorderColor = KinoOutline,
                            focusedContainerColor = KinoSurfaceElevated,
                            unfocusedContainerColor = KinoSurfaceElevated
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_prompt_input")
                    )

                    // Quick inspiration sparks
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        STORY_SPARKS.forEach { spark ->
                            FilterChip(
                                selected = storyPrompt == spark,
                                onClick = {
                                    storyPrompt = spark
                                    onClearError()
                                },
                                label = {
                                    Text(
                                        text = spark.take(28) + "…",
                                        maxLines = 1,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = KinoSurfaceElevated,
                                    selectedContainerColor = KinoCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = KinoCyan
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = storyPrompt == spark,
                                    borderColor = KinoOutline,
                                    selectedBorderColor = KinoCyan
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    // Format selector (16:9 YouTube vs 9:16 Shorts)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AspectRatioOption.entries.forEach { ratio ->
                            val selected = selectedRatio == ratio
                            Surface(
                                color = if (selected) KinoCoral.copy(alpha = 0.18f) else KinoSurfaceElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) KinoCoral else KinoOutline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !isGenerating) { selectedRatio = ratio }
                                    .testTag("ratio_${ratio.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (ratio == AspectRatioOption.LANDSCAPE) {
                                            Icons.Rounded.CropLandscape
                                        } else {
                                            Icons.Rounded.CropPortrait
                                        },
                                        contentDescription = null,
                                        tint = if (selected) KinoCoral else KinoTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = ratio.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White else KinoTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Visual Style chips
                    Text(
                        text = "ESTILO VISUAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = KinoTextSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VisualStyle.entries.forEach { style ->
                            val selected = selectedStyle == style
                            FilterChip(
                                selected = selected,
                                onClick = { selectedStyle = style },
                                enabled = !isGenerating,
                                label = { Text(style.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = KinoSurfaceElevated,
                                    selectedContainerColor = KinoCyan.copy(alpha = 0.22f),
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
                    }

                    // Scene count slider
                    val scenesInt = sceneCountSlider.roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Número de cenas",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinoTextSecondary
                        )
                        Text(
                            text = "$scenesInt cenas  •  ~${scenesInt * 5}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = KinoGold
                        )
                    }
                    Slider(
                        value = sceneCountSlider,
                        onValueChange = { sceneCountSlider = it },
                        valueRange = 2f..6f,
                        steps = 3,
                        enabled = !isGenerating,
                        colors = SliderDefaults.colors(
                            thumbColor = KinoCoral,
                            activeTrackColor = KinoCoral,
                            inactiveTrackColor = KinoOutline
                        )
                    )

                    AnimatedVisibility(visible = generationState is GenerationUiState.Generating) {
                        val gen = generationState as? GenerationUiState.Generating
                        Surface(
                            color = KinoCyan.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = gen?.phaseLabel ?: "Gerando...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = KinoCyan
                                    )
                                    Text(
                                        text = "${gen?.charsReceived ?: 0} b",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KinoTextSecondary
                                    )
                                }
                                LinearProgressIndicator(
                                    color = KinoCyan,
                                    trackColor = KinoOutline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = generationState is GenerationUiState.Error) {
                        val err = (generationState as? GenerationUiState.Error)?.message.orEmpty()
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onGenerate(storyPrompt, selectedRatio, selectedStyle, scenesInt)
                        },
                        enabled = !isGenerating,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KinoCoral,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("generate_animation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isGenerating) "Dirigindo cenas em 60 fps..." else stringResource(R.string.create_with_ai),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        // Showcase section header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp)
            ) {
                Text(
                    text = "Modelos Animados ao Vivo",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Toque para assistir em 60 fps ou salvar uma cópia editável",
                    style = MaterialTheme.typography.bodyMedium,
                    color = KinoTextSecondary
                )
            }
        }

        item {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(ShowcaseProjects.allTemplates, key = { it.id }) { template ->
                    ShowcaseCard(
                        project = template,
                        onPlay = { onOpenTemplate(template) },
                        onSaveCopy = { onSaveTemplate(template) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ShowcaseCard(
    project: KinoProject,
    onPlay: () -> Unit,
    onSaveCopy: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = KinoSurface),
        border = BorderStroke(1.dp, KinoOutline.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .width(268.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onPlay)
            .testTag("template_card_${project.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            ) {
                KinoLivePreviewCanvas(
                    project = project,
                    showHud = false,
                    speedMultiplier = 1.0,
                    modifier = Modifier.fillMaxSize()
                )
                // Overlay chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = KinoBg.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = project.aspectRatio,
                            style = MaterialTheme.typography.labelSmall,
                            color = KinoCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = KinoCoral,
                        shape = CircleShape,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Reproduzir ${project.title}",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.scenes.size} cenas • ${project.totalDurationSec.roundToInt()}s • ${project.styleOption.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = KinoTextSecondary
                )
                OutlinedButton(
                    onClick = onSaveCopy,
                    border = BorderStroke(1.dp, KinoOutline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SaveAlt,
                        contentDescription = null,
                        tint = KinoCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Usar como base", color = Color.White)
                }
            }
        }
    }
}
