package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AspectRatioOption(val wireValue: String, val label: String, val widthPx: Int, val heightPx: Int, val ratioFloat: Float) {
    LANDSCAPE("16:9", "16:9 YouTube", 1280, 720, 16f / 9f),
    PORTRAIT("9:16", "9:16 Shorts", 720, 1280, 9f / 16f);

    companion object {
        fun fromWire(raw: String?): AspectRatioOption =
            entries.firstOrNull { it.wireValue == raw } ?: LANDSCAPE
    }
}

enum class VisualStyle(val label: String, val subtitle: String) {
    CINEMA_FLAT("Cinema Flat", "Vetores limpos e luz dramática"),
    NEON_CYBER("Neon Cyber", "Brilhos vibrantes e contraste"),
    SUNSET_WATERCOLOR("Pôr do Sol", "Tons quentes e atmosfera suave"),
    SPACE_EPIC("Épico Espacial", "Cosmos profundo e paralaxe");

    companion object {
        fun fromWire(raw: String?): VisualStyle =
            entries.firstOrNull { it.name == raw } ?: CINEMA_FLAT
    }
}

enum class TransitionType(val label: String) {
    ZOOM_BURST("Zoom"),
    MORPH_FADE("Crossfade"),
    SLIDE_CINEMA("Deslizar"),
    IRIS_OPEN("Íris");

    companion object {
        fun fromWire(raw: String?): TransitionType =
            entries.firstOrNull { it.name == raw } ?: MORPH_FADE
    }
}

enum class SceneMood(val label: String) {
    DRAMATIC("Dramático"),
    HOPEFUL("Inspirador"),
    MYSTERY("Mistério"),
    EPIC("Épico"),
    CALM("Calmo");

    companion object {
        fun fromWire(raw: String?): SceneMood =
            entries.firstOrNull { it.name == raw } ?: EPIC
    }
}

enum class CelestialType {
    NONE, SUN, MOON, PLANET, ECLIPSE, BLACK_HOLE;

    companion object {
        fun fromWire(raw: String?): CelestialType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class TerrainType {
    NONE, MOUNTAINS, CITY_SKYLINE, DUNES, OCEAN, FOREST, GRID, SPACE;

    companion object {
        fun fromWire(raw: String?): TerrainType =
            entries.firstOrNull { it.name == raw } ?: MOUNTAINS
    }
}

enum class WeatherType(val label: String) {
    NONE("Limpo"),
    STARS("Estrelas"),
    COMETS("Cometas"),
    RAIN("Chuva"),
    SNOW("Neve"),
    FIREFLIES("Vaga-lumes"),
    EMBER_SPARKS("Brasas"),
    NEBULA_DUST("Poeira Cósmica"),
    SPEED_LINES("Velocidade");

    companion object {
        fun fromWire(raw: String?): WeatherType =
            entries.firstOrNull { it.name == raw } ?: STARS
    }
}

enum class ActorKind {
    EXPLORER,
    ASTRONAUT,
    ROBOT,
    BIRD_FLOCK,
    ROCKET,
    PLANET_PROP,
    TREE_SWAY,
    PORTAL,
    DATA_NODE,
    WAVE_GRAPH,
    PAPER_PLANE,
    HOT_AIR_BALLOON,
    SUBMARINE,
    CAMPFIRE,
    LIGHTHOUSE,
    HEART_PULSE,
    FLOATING_ORB,
    LIGHTNING,
    COMPASS;

    companion object {
        fun fromWire(raw: String?): ActorKind =
            entries.firstOrNull { it.name == raw } ?: FLOATING_ORB
    }
}

enum class EasingType {
    SPRING_OVERSHOOT,
    EASE_OUT_EXPO,
    EASE_IN_OUT_CUBIC,
    ANTICIPATION,
    BOUNCE,
    SMOOTH_FLOAT;

    companion object {
        fun fromWire(raw: String?): EasingType =
            entries.firstOrNull { it.name == raw } ?: SPRING_OVERSHOOT
    }
}

enum class IdleMotionType {
    NONE, BREATHE, BOB, PULSE, WALK, WAVE, SPIN, FLAP, SWAY;

    companion object {
        fun fromWire(raw: String?): IdleMotionType =
            entries.firstOrNull { it.name == raw } ?: BOB
    }
}

@Keep
@IgnoreExtraProperties
data class KinoActor(
    val kind: String = ActorKind.FLOATING_ORB.name,
    val startX: Double = 0.5,
    val startY: Double = 0.5,
    val endX: Double = 0.5,
    val endY: Double = 0.45,
    val startScale: Double = 1.0,
    val endScale: Double = 1.0,
    val startRotation: Double = 0.0,
    val endRotation: Double = 0.0,
    val delayFrac: Double = 0.0,
    val primaryColorHex: String = "#F5F7FA",
    val accentColorHex: String = "#FF5D3A",
    val easing: String = EasingType.SPRING_OVERSHOOT.name,
    val idleMotion: String = IdleMotionType.BOB.name,
    val label: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "kind" to kind,
        "startX" to startX.coerceIn(-0.4, 1.4),
        "startY" to startY.coerceIn(-0.4, 1.4),
        "endX" to endX.coerceIn(-0.4, 1.4),
        "endY" to endY.coerceIn(-0.4, 1.4),
        "startScale" to startScale.coerceIn(0.2, 3.0),
        "endScale" to endScale.coerceIn(0.2, 3.0),
        "startRotation" to startRotation.coerceIn(-720.0, 720.0),
        "endRotation" to endRotation.coerceIn(-720.0, 720.0),
        "delayFrac" to delayFrac.coerceIn(0.0, 0.5),
        "primaryColorHex" to safeHex(primaryColorHex, "#F5F7FA"),
        "accentColorHex" to safeHex(accentColorHex, "#FF5D3A"),
        "easing" to easing,
        "idleMotion" to idleMotion,
        "label" to label.take(40)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): KinoActor = KinoActor(
            kind = map["kind"] as? String ?: ActorKind.FLOATING_ORB.name,
            startX = (map["startX"] as? Number)?.toDouble() ?: 0.5,
            startY = (map["startY"] as? Number)?.toDouble() ?: 0.5,
            endX = (map["endX"] as? Number)?.toDouble() ?: 0.5,
            endY = (map["endY"] as? Number)?.toDouble() ?: 0.45,
            startScale = (map["startScale"] as? Number)?.toDouble() ?: 1.0,
            endScale = (map["endScale"] as? Number)?.toDouble() ?: 1.0,
            startRotation = (map["startRotation"] as? Number)?.toDouble() ?: 0.0,
            endRotation = (map["endRotation"] as? Number)?.toDouble() ?: 0.0,
            delayFrac = (map["delayFrac"] as? Number)?.toDouble() ?: 0.0,
            primaryColorHex = map["primaryColorHex"] as? String ?: "#F5F7FA",
            accentColorHex = map["accentColorHex"] as? String ?: "#FF5D3A",
            easing = map["easing"] as? String ?: EasingType.SPRING_OVERSHOOT.name,
            idleMotion = map["idleMotion"] as? String ?: IdleMotionType.BOB.name,
            label = map["label"] as? String ?: ""
        )
    }
}

@Keep
@IgnoreExtraProperties
data class KinoScene(
    val title: String = "Cena",
    val narratorText: String = "",
    val caption: String = "",
    val durationSec: Double = 5.0,
    val transition: String = TransitionType.MORPH_FADE.name,
    val mood: String = SceneMood.EPIC.name,
    val cameraStartZoom: Double = 1.0,
    val cameraEndZoom: Double = 1.12,
    val cameraStartPanX: Double = 0.0,
    val cameraEndPanX: Double = 0.0,
    val cameraStartPanY: Double = 0.0,
    val cameraEndPanY: Double = 0.0,
    val cameraShake: Double = 0.0,
    val skyTopHex: String = "#0B1021",
    val skyMidHex: String = "#192647",
    val skyBottomHex: String = "#FF5D3A",
    val horizonY: Double = 0.72,
    val celestialType: String = CelestialType.SUN.name,
    val celestialX: Double = 0.72,
    val celestialY: Double = 0.30,
    val celestialScale: Double = 1.0,
    val terrainType: String = TerrainType.MOUNTAINS.name,
    val terrainColorHex: String = "#111626",
    val weatherType: String = WeatherType.STARS.name,
    val actors: List<KinoActor> = emptyList()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "title" to title.ifBlank { "Cena" }.take(60),
        "narratorText" to narratorText.take(400),
        "caption" to caption.take(120),
        "durationSec" to durationSec.coerceIn(2.5, 12.0),
        "transition" to transition,
        "mood" to mood,
        "cameraStartZoom" to cameraStartZoom.coerceIn(0.85, 1.8),
        "cameraEndZoom" to cameraEndZoom.coerceIn(0.85, 1.8),
        "cameraStartPanX" to cameraStartPanX.coerceIn(-0.3, 0.3),
        "cameraEndPanX" to cameraEndPanX.coerceIn(-0.3, 0.3),
        "cameraStartPanY" to cameraStartPanY.coerceIn(-0.3, 0.3),
        "cameraEndPanY" to cameraEndPanY.coerceIn(-0.3, 0.3),
        "cameraShake" to cameraShake.coerceIn(0.0, 1.0),
        "skyTopHex" to safeHex(skyTopHex, "#0B1021"),
        "skyMidHex" to safeHex(skyMidHex, "#192647"),
        "skyBottomHex" to safeHex(skyBottomHex, "#FF5D3A"),
        "horizonY" to horizonY.coerceIn(0.45, 0.90),
        "celestialType" to celestialType,
        "celestialX" to celestialX.coerceIn(0.05, 0.95),
        "celestialY" to celestialY.coerceIn(0.08, 0.72),
        "celestialScale" to celestialScale.coerceIn(0.4, 2.2),
        "terrainType" to terrainType,
        "terrainColorHex" to safeHex(terrainColorHex, "#111626"),
        "weatherType" to weatherType,
        "actors" to actors.take(6).map { it.toMap() }
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): KinoScene {
            val rawActors = map["actors"] as? List<*> ?: emptyList<Any>()
            val actors = rawActors.mapNotNull { entry ->
                (entry as? Map<String, Any?>)?.let { KinoActor.fromMap(it) }
            }
            return KinoScene(
                title = map["title"] as? String ?: "Cena",
                narratorText = map["narratorText"] as? String ?: "",
                caption = map["caption"] as? String ?: "",
                durationSec = (map["durationSec"] as? Number)?.toDouble() ?: 5.0,
                transition = map["transition"] as? String ?: TransitionType.MORPH_FADE.name,
                mood = map["mood"] as? String ?: SceneMood.EPIC.name,
                cameraStartZoom = (map["cameraStartZoom"] as? Number)?.toDouble() ?: 1.0,
                cameraEndZoom = (map["cameraEndZoom"] as? Number)?.toDouble() ?: 1.12,
                cameraStartPanX = (map["cameraStartPanX"] as? Number)?.toDouble() ?: 0.0,
                cameraEndPanX = (map["cameraEndPanX"] as? Number)?.toDouble() ?: 0.0,
                cameraStartPanY = (map["cameraStartPanY"] as? Number)?.toDouble() ?: 0.0,
                cameraEndPanY = (map["cameraEndPanY"] as? Number)?.toDouble() ?: 0.0,
                cameraShake = (map["cameraShake"] as? Number)?.toDouble() ?: 0.0,
                skyTopHex = map["skyTopHex"] as? String ?: "#0B1021",
                skyMidHex = map["skyMidHex"] as? String ?: "#192647",
                skyBottomHex = map["skyBottomHex"] as? String ?: "#FF5D3A",
                horizonY = (map["horizonY"] as? Number)?.toDouble() ?: 0.72,
                celestialType = map["celestialType"] as? String ?: CelestialType.SUN.name,
                celestialX = (map["celestialX"] as? Number)?.toDouble() ?: 0.72,
                celestialY = (map["celestialY"] as? Number)?.toDouble() ?: 0.30,
                celestialScale = (map["celestialScale"] as? Number)?.toDouble() ?: 1.0,
                terrainType = map["terrainType"] as? String ?: TerrainType.MOUNTAINS.name,
                terrainColorHex = map["terrainColorHex"] as? String ?: "#111626",
                weatherType = map["weatherType"] as? String ?: WeatherType.STARS.name,
                actors = actors
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class KinoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Nova Animação",
    val storyPrompt: String = "",
    val aspectRatio: String = AspectRatioOption.LANDSCAPE.wireValue,
    val visualStyle: String = VisualStyle.CINEMA_FLAT.name,
    val fps: Long = 60L,
    val scenes: List<KinoScene> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val isTemplate: Boolean = false
) {
    val totalDurationSec: Double
        get() = scenes.sumOf { it.durationSec.coerceAtLeast(2.0) }.coerceAtLeast(1.0)

    val aspectOption: AspectRatioOption
        get() = AspectRatioOption.fromWire(aspectRatio)

    val styleOption: VisualStyle
        get() = VisualStyle.fromWire(visualStyle)
}

fun safeHex(input: String?, fallback: String): String {
    val trimmed = input?.trim().orEmpty()
    val valid = Regex("^#[0-9A-Fa-f]{6}$").matches(trimmed)
    return if (valid) trimmed.uppercase() else fallback
}

fun parseHexColorInt(hex: String?, fallback: Int = 0xFF131722.toInt()): Int {
    return try {
        val clean = safeHex(hex, String.format("#%06X", 0xFFFFFF and fallback))
        android.graphics.Color.parseColor(clean)
    } catch (_: Exception) {
        fallback
    }
}
