package com.example.ai

import android.util.Log
import com.example.model.ActorKind
import com.example.model.AspectRatioOption
import com.example.model.CelestialType
import com.example.model.EasingType
import com.example.model.IdleMotionType
import com.example.model.KinoActor
import com.example.model.KinoProject
import com.example.model.KinoScene
import com.example.model.SceneMood
import com.example.model.TerrainType
import com.example.model.TransitionType
import com.example.model.VisualStyle
import com.example.model.WeatherType
import com.example.model.safeHex
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiAnimationService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val DIRECTOR_SYSTEM_INSTRUCTION = """
Você é um diretor de animação 2D cinematográfica e motion graphics de elite (estilo Kurzgesagt + cinema vetorial 60fps).
Sua missão é transformar uma história em uma sequência fluida, emocionante e visualmente impecável de cenas animadas.
Regras obrigatórias:
- Escreva title, narratorText e caption em português do Brasil natural e envolvente.
- Use paletas harmoniosas de alto contraste em hexadecimal #RRGGBB (ex: céu noturno #070B19 -> #152544 -> #FF5D3A; pôr do sol #1C1330 -> #7B2E46 -> #FFB84D; cyber #050912 -> #0E2238 -> #2EE5C4).
- Escolha atores que REALMENTE contem a ação da cena e dê movimento visível entre startX/startY e endX/endY (coordenadas 0.12 a 0.88).
- Varie transições, enquadramentos de câmera (zoom suave 1.0 a 1.24, pans leves -0.06 a 0.06), clima/partículas e atrasos (delayFrac) para ritmo cinematográfico.
- Cada cena deve ter entre 1 e 3 atores bem posicionados (sem sobreposição feia) e durationSec entre 4.0 e 6.5.
- Mantenha caption curta e impactante (máx 8 palavras) para tipografia cinética na tela.
"""

class AiAnimationService {

    private val actorSchema = Schema.obj(
        properties = mapOf(
            "kind" to Schema.enumeration(ActorKind.entries.map { it.name }),
            "startX" to Schema.double(),
            "startY" to Schema.double(),
            "endX" to Schema.double(),
            "endY" to Schema.double(),
            "startScale" to Schema.double(),
            "endScale" to Schema.double(),
            "startRotation" to Schema.double(),
            "endRotation" to Schema.double(),
            "delayFrac" to Schema.double(),
            "primaryColorHex" to Schema.string(description = "Hex color #RRGGBB"),
            "accentColorHex" to Schema.string(description = "Hex color #RRGGBB"),
            "easing" to Schema.enumeration(EasingType.entries.map { it.name }),
            "idleMotion" to Schema.enumeration(IdleMotionType.entries.map { it.name }),
            "label" to Schema.string(description = "Optional short 1-2 word badge or empty string")
        )
    )

    private val sceneSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short scene title in Portuguese"),
            "narratorText" to Schema.string(description = "Natural 1-sentence Portuguese narration"),
            "caption" to Schema.string(description = "Punchy subtitle up to 8 words in Portuguese"),
            "durationSec" to Schema.double(),
            "transition" to Schema.enumeration(TransitionType.entries.map { it.name }),
            "mood" to Schema.enumeration(SceneMood.entries.map { it.name }),
            "cameraStartZoom" to Schema.double(),
            "cameraEndZoom" to Schema.double(),
            "cameraStartPanX" to Schema.double(),
            "cameraEndPanX" to Schema.double(),
            "cameraStartPanY" to Schema.double(),
            "cameraEndPanY" to Schema.double(),
            "cameraShake" to Schema.double(),
            "skyTopHex" to Schema.string(),
            "skyMidHex" to Schema.string(),
            "skyBottomHex" to Schema.string(),
            "horizonY" to Schema.double(),
            "celestialType" to Schema.enumeration(CelestialType.entries.map { it.name }),
            "celestialX" to Schema.double(),
            "celestialY" to Schema.double(),
            "celestialScale" to Schema.double(),
            "terrainType" to Schema.enumeration(TerrainType.entries.map { it.name }),
            "terrainColorHex" to Schema.string(),
            "weatherType" to Schema.enumeration(WeatherType.entries.map { it.name }),
            "actors" to Schema.array(actorSchema)
        )
    )

    private val projectSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Memorable Portuguese video title"),
            "scenes" to Schema.array(sceneSchema)
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(DIRECTOR_SYSTEM_INSTRUCTION) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryProjectModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, projectSchema)
    }
    private val fallbackProjectModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, projectSchema)
    }

    private val primarySceneModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, sceneSchema)
    }
    private val fallbackSceneModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sceneSchema)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateAnimation(
        storyPrompt: String,
        aspectRatio: AspectRatioOption,
        visualStyle: VisualStyle,
        sceneCount: Int,
        onStreamProgress: (charsReceived: Int, phaseLabel: String) -> Unit
    ): KinoProject {
        val count = sceneCount.coerceIn(2, 8)
        val prompt = buildString {
            appendLine("Crie uma animação 2D cinematográfica completa com exatamente $count cenas.")
            appendLine("Formato: ${aspectRatio.label} (${aspectRatio.wireValue}).")
            appendLine("Estilo visual: ${visualStyle.label} (${visualStyle.subtitle}).")
            appendLine("História / tema do criador:")
            appendLine(storyPrompt.trim())
            appendLine("Dê atenção especial a fluidez, contraste cromático, variedade de cenários e enquadramento limpo para ${aspectRatio.wireValue}.")
        }

        val rawJson = runWithFallback(primaryProjectModel, fallbackProjectModel) { model ->
            val buffer = StringBuilder()
            onStreamProgress(0, "Planejando roteiro e cenas...")
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    val len = buffer.length
                    val phase = when {
                        len < 400 -> "Desenhando atmosfera e paletas..."
                        len < 1200 -> "Coreografando câmeras e movimentos..."
                        else -> "Sincronizando legendas e partículas..."
                    }
                    onStreamProgress(len, phase)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("A IA retornou uma resposta vazia. Tente novamente.")
        }

        val json = JSONObject(rawJson)
        val title = json.optString("title", "Animação KinoFlow").ifBlank { "Animação KinoFlow" }.take(120)
        val scenesArray = json.optJSONArray("scenes") ?: JSONArray()
        val scenes = (0 until scenesArray.length()).mapNotNull { i ->
            scenesArray.optJSONObject(i)?.let { parseScene(it) }
        }
        if (scenes.isEmpty()) {
            throw IllegalStateException("Não foi possível montar as cenas desta história.")
        }

        return KinoProject(
            title = title,
            storyPrompt = storyPrompt.trim().take(2000),
            aspectRatio = aspectRatio.wireValue,
            visualStyle = visualStyle.name,
            fps = 60L,
            scenes = scenes.take(12),
            isTemplate = false
        )
    }

    suspend fun refineScene(
        project: KinoProject,
        scene: KinoScene,
        instruction: String
    ): KinoScene {
        val prompt = buildString {
            appendLine("Refine APENAS esta cena de animação mantendo coerência com o vídeo '${project.title}'.")
            appendLine("Formato: ${project.aspectOption.wireValue} | Estilo: ${project.styleOption.label}.")
            appendLine("Cena atual: título='${scene.title}', narração='${scene.narratorText}', legenda='${scene.caption}', clima='${scene.weatherType}', terreno='${scene.terrainType}'.")
            appendLine("Pedido de alteração do criador: ${instruction.trim()}")
        }

        val rawJson = runWithFallback(primarySceneModel, fallbackSceneModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) {
            throw IllegalStateException("A IA retornou uma cena vazia.")
        }
        return parseScene(JSONObject(rawJson))
    }

    private fun parseScene(obj: JSONObject): KinoScene {
        val actorsArr = obj.optJSONArray("actors") ?: JSONArray()
        val actors = (0 until actorsArr.length()).mapNotNull { idx ->
            actorsArr.optJSONObject(idx)?.let { parseActor(it) }
        }.take(6)

        return KinoScene(
            title = obj.optString("title", "Cena").ifBlank { "Cena" }.take(60),
            narratorText = obj.optString("narratorText", "").take(400),
            caption = obj.optString("caption", "").take(120),
            durationSec = obj.optDouble("durationSec", 4.8).coerceIn(3.0, 10.0),
            transition = TransitionType.fromWire(obj.optString("transition")).name,
            mood = SceneMood.fromWire(obj.optString("mood")).name,
            cameraStartZoom = obj.optDouble("cameraStartZoom", 1.0).coerceIn(0.9, 1.5),
            cameraEndZoom = obj.optDouble("cameraEndZoom", 1.14).coerceIn(0.9, 1.5),
            cameraStartPanX = obj.optDouble("cameraStartPanX", 0.0).coerceIn(-0.18, 0.18),
            cameraEndPanX = obj.optDouble("cameraEndPanX", 0.0).coerceIn(-0.18, 0.18),
            cameraStartPanY = obj.optDouble("cameraStartPanY", 0.0).coerceIn(-0.18, 0.18),
            cameraEndPanY = obj.optDouble("cameraEndPanY", 0.0).coerceIn(-0.18, 0.18),
            cameraShake = obj.optDouble("cameraShake", 0.0).coerceIn(0.0, 0.45),
            skyTopHex = safeHex(obj.optString("skyTopHex"), "#070B19"),
            skyMidHex = safeHex(obj.optString("skyMidHex"), "#152544"),
            skyBottomHex = safeHex(obj.optString("skyBottomHex"), "#FF5D3A"),
            horizonY = obj.optDouble("horizonY", 0.72).coerceIn(0.50, 0.88),
            celestialType = CelestialType.fromWire(obj.optString("celestialType")).name,
            celestialX = obj.optDouble("celestialX", 0.72).coerceIn(0.10, 0.90),
            celestialY = obj.optDouble("celestialY", 0.28).coerceIn(0.12, 0.65),
            celestialScale = obj.optDouble("celestialScale", 1.0).coerceIn(0.5, 1.8),
            terrainType = TerrainType.fromWire(obj.optString("terrainType")).name,
            terrainColorHex = safeHex(obj.optString("terrainColorHex"), "#0E1422"),
            weatherType = WeatherType.fromWire(obj.optString("weatherType")).name,
            actors = if (actors.isEmpty()) {
                listOf(KinoActor(kind = ActorKind.FLOATING_ORB.name, primaryColorHex = "#2EE5C4", accentColorHex = "#FF5D3A"))
            } else actors
        )
    }

    private fun parseActor(obj: JSONObject): KinoActor = KinoActor(
        kind = ActorKind.fromWire(obj.optString("kind")).name,
        startX = obj.optDouble("startX", 0.3).coerceIn(0.05, 0.95),
        startY = obj.optDouble("startY", 0.55).coerceIn(0.10, 0.90),
        endX = obj.optDouble("endX", 0.6).coerceIn(0.05, 0.95),
        endY = obj.optDouble("endY", 0.48).coerceIn(0.10, 0.90),
        startScale = obj.optDouble("startScale", 0.9).coerceIn(0.35, 1.8),
        endScale = obj.optDouble("endScale", 1.05).coerceIn(0.35, 1.8),
        startRotation = obj.optDouble("startRotation", 0.0).coerceIn(-90.0, 90.0),
        endRotation = obj.optDouble("endRotation", 0.0).coerceIn(-90.0, 90.0),
        delayFrac = obj.optDouble("delayFrac", 0.05).coerceIn(0.0, 0.35),
        primaryColorHex = safeHex(obj.optString("primaryColorHex"), "#F5F7FA"),
        accentColorHex = safeHex(obj.optString("accentColorHex"), "#FF5D3A"),
        easing = EasingType.fromWire(obj.optString("easing")).name,
        idleMotion = IdleMotionType.fromWire(obj.optString("idleMotion")).name,
        label = obj.optString("label", "").trim().take(30)
    )
}
