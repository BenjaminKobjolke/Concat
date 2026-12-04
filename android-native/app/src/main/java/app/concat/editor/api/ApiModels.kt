// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.api

import org.json.JSONArray
import org.json.JSONObject

/** Something that happened to an export job: message.rs's `Event`. */
sealed interface ApiEvent {
    val job: String

    data class Progress(override val job: String, val frame: Long, val total: Long, val stage: String) : ApiEvent
    data class Analysing(override val job: String, val what: String, val fraction: Double) : ApiEvent
    data class Done(override val job: String, val output: String, val width: Int, val height: Int) : ApiEvent
    data class Failed(override val job: String, val code: String, val message: String) : ApiEvent

    companion object {
        fun parse(text: String): ApiEvent? {
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                return null
            }
            val job = json.optString("job")
            return when (json.optString("event")) {
                "export.progress" -> Progress(job, json.optLong("frame"), json.optLong("total"), json.optString("stage"))
                "cutout.progress" -> Analysing(job, "cutout", json.optDouble("fraction"))
                "stabilize.progress" -> Analysing(job, "stabilize", json.optDouble("fraction"))
                "export.done" -> Done(job, json.optString("output"), json.optInt("width"), json.optInt("height"))
                "export.failed" -> {
                    val error = json.optJSONObject("error") ?: JSONObject()
                    Failed(job, error.optString("code", "failed"), error.optString("message"))
                }
                else -> null
            }
        }
    }
}

/** One speech model: `models.list`'s `ModelInfo`. */
data class ModelInfo(
    val id: String,
    val label: String,
    val blurb: String,
    val family: String,
    val englishOnly: Boolean,
    val sizeBytes: Long,
    val downloaded: Boolean,
) {
    companion object {
        fun from(json: JSONObject) = ModelInfo(
            id = json.optString("id"),
            label = json.optString("label").ifBlank { json.optString("id") },
            blurb = json.optString("blurb"),
            family = json.optString("family"),
            englishOnly = json.optBoolean("englishOnly"),
            sizeBytes = json.optLong("sizeBytes"),
            downloaded = json.optBoolean("downloaded"),
        )
    }
}

data class VoiceItem(val id: Int, val name: String, val family: String)

/** `models.list`: what hears (captions), what reads aloud, and the voices. */
data class ModelsInfo(val transcribers: List<ModelInfo>, val speech: List<ModelInfo>, val voices: List<VoiceItem>) {
    companion object {
        val EMPTY = ModelsInfo(emptyList(), emptyList(), emptyList())

        fun from(json: JSONObject) = ModelsInfo(
            transcribers = (json.optJSONArray("transcribers") ?: JSONArray()).objects().map(ModelInfo::from),
            speech = (json.optJSONArray("speech") ?: JSONArray()).objects().map(ModelInfo::from),
            voices = (json.optJSONArray("voices") ?: JSONArray()).objects().map {
                VoiceItem(it.optInt("id"), it.optString("name"), it.optString("family"))
            },
        )
    }
}

/** One knob of a package: `ParamInfo`. */
data class ParamInfo(
    val key: String,
    val label: String,
    val type: String,
    val min: Double,
    val max: Double,
    val default: Double,
    val step: Double,
    val unit: String,
    val values: List<Double>,
    val labels: List<String>,
) {
    /** What a slider can show: numbers, a switch, a choice. Colours and points are left to the desktop. */
    val sliderable get() = type == "float" || type == "int" || type == "bool" || type == "enum"

    companion object {
        fun from(json: JSONObject): ParamInfo {
            val values = json.optJSONArray("values")
            val labels = json.optJSONArray("labels")
            return ParamInfo(
                key = json.optString("key"),
                label = json.optString("label").ifBlank { json.optString("key") },
                type = json.optString("type", "float"),
                min = json.optDouble("min", 0.0),
                max = json.optDouble("max", 1.0),
                default = json.optDouble("default", 0.0),
                step = json.optDouble("step", 0.0),
                unit = json.optString("unit"),
                values = values?.let { a -> (0 until a.length()).map { a.optDouble(it) } } ?: emptyList(),
                labels = labels?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
            )
        }
    }
}

/** One effect, filter, sound effect or transition: `catalogue.list`'s `PackageInfo`. */
data class PackageInfo(
    val id: String,
    val name: String,
    val kind: String,
    val category: String,
    val description: String,
    val intensity: String?,
    val params: List<ParamInfo>,
) {
    companion object {
        fun from(json: JSONObject) = PackageInfo(
            id = json.optString("id"),
            name = json.optString("name").ifBlank { json.optString("id") },
            kind = json.optString("kind"),
            category = json.optString("category").ifBlank { "Other" },
            description = json.optString("description"),
            intensity = if (json.isNull("intensity")) null else json.optString("intensity").ifEmpty { null },
            params = (json.optJSONArray("params") ?: JSONArray()).objects().map(ParamInfo::from),
        )
    }
}

/** One stretch of speech heard in a clip, seconds into the clip's sound. */
data class CaptionSegment(val start: Double, val end: Double, val text: String, val words: JSONArray? = null) {
    /** The line for `captions.place`: its words' own times go back with it, so the engine can split and highlight by them. */
    fun toJson(): JSONObject = JSONObject().put("start", start).put("end", end).put("text", text)
        .apply { if (words != null && words.length() > 0) put("words", words) }

    companion object {
        fun list(array: JSONArray?): List<CaptionSegment> = array?.objects()?.map {
            CaptionSegment(it.optDouble("start"), it.optDouble("end"), it.optString("text"), it.optJSONArray("words"))
        } ?: emptyList()
    }
}

/**
 * A caption style (`captions.styles`): built-in ones carry [nameKey], a
 * hub-made one its own [name]; [preview] is the engine's own picture of it.
 */
data class CaptionStyleCard(
    val id: String,
    val name: String,
    val nameKey: String?,
    val preview: String?,
    /** Its line said word by word, a frame per word. */
    val frames: List<CaptionCardFrame> = emptyList(),
    /** "pop", "bounce", "rise", "fade", or null for words that do not move. */
    val motion: String? = null,
    val motionSeconds: Double = 0.0,
)

/** One word said on a caption style's card: the caption, and for a style whose words move, the word alone with its box as fractions of the card. */
data class CaptionCardFrame(val base: String, val word: String?, val focus: List<Float>?)

/** One of a template's slots (`template.list`): the file a person's own replaces, and what kind it wants. */
data class TemplateSlot(val mediaId: String, val name: String, val kind: String, val seconds: Double)

/** A template in the library (`template.list`); [poster] is its picture, when it has one. */
data class TemplateCard(val path: String, val name: String, val width: Int, val height: Int, val slots: List<TemplateSlot>, val poster: String?) {
    companion object {
        fun from(json: JSONObject) = TemplateCard(
            path = json.optString("path"),
            name = json.optString("name"),
            width = json.optInt("width"),
            height = json.optInt("height"),
            slots = (json.optJSONArray("slots") ?: JSONArray()).objects().map {
                TemplateSlot(it.optString("mediaId"), it.optString("name"), it.optString("kind"), it.optDouble("seconds", 0.0))
            },
            poster = if (json.optBoolean("hasPoster")) java.io.File(json.optString("path"), "poster.jpg").absolutePath else null,
        )
    }
}

/** `version`: the build and the contract it speaks. */
data class VersionInfo(val apiVersion: String, val concat: String, val capabilities: List<String>)

/**
 * A title's or shape's block as the engine painted it (`clips.bounds`):
 * fractions of the frame, before the clip's scale; [offsetX]/[offsetY] are
 * where the block's centre sits from the clip's position.
 */
data class ClipBounds(val width: Double, val height: Double, val offsetX: Double, val offsetY: Double)

/** One Stickers card (`shapes.list`): its stable id and the look it places, as `addShapeClip`'s `style`. */
data class ShapeCard(val id: String, val style: JSONObject)
