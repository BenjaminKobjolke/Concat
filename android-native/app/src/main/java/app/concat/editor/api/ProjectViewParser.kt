// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.api

import org.json.JSONArray
import org.json.JSONObject

/** Converts an editor reply into the project view used by the phone. */
internal object ProjectViewParser {
    fun parse(json: JSONObject): ProjectView {
        val project = json.optJSONObject("project") ?: JSONObject()
        val settings = json.optJSONObject("settings") ?: JSONObject()
        val timelines = project.optJSONArray("timelines") ?: JSONArray()
        val activeId = project.optString("activeTimelineId")
        val timeline = findActiveTimeline(timelines, activeId)
        val video = timeline.optJSONObject("video")
        return ProjectView(
            name = settings.optString("name"),
            width = video?.optInt("width") ?: settings.optInt("width", 1080),
            height = video?.optInt("height") ?: settings.optInt("height", 1920),
            rateNum = video?.optLong("rateNum") ?: settings.optLong("rateNum", 30),
            rateDen = (video?.optLong("rateDen") ?: settings.optLong("rateDen", 1)).coerceAtLeast(1),
            cover = project.optJSONObject("cover"),
            canUndo = json.optBoolean("canUndo"),
            canRedo = json.optBoolean("canRedo"),
            media = parseMedia(project.optJSONArray("media")),
            tracks = parseTracks(timeline.optJSONArray("tracks")),
            clips = parseClips(timeline.optJSONArray("clips")),
            createdId = json.optString("createdId").ifEmpty { null },
            timelineId = timeline.optString("id"),
        )
    }

    private fun findActiveTimeline(timelines: JSONArray, activeId: String): JSONObject =
        (0 until timelines.length()).map { timelines.getJSONObject(it) }.firstOrNull { it.optString("id") == activeId }
            ?: timelines.optJSONObject(0) ?: JSONObject()

    private fun parseMedia(json: JSONArray?): List<MediaItem> = (json ?: JSONArray()).objects().map {
        MediaItem(
            it.optString("id"), it.optString("path"), it.optString("name"), it.optString("kind"),
            if (it.isNull("duration")) null else it.optDouble("duration"),
            it.optInt("width"), it.optInt("height"), it.optBoolean("placeholder"),
        )
    }

    private fun parseTracks(json: JSONArray?): List<Track> = (json ?: JSONArray()).objects().map {
        Track(it.optString("id"), it.optBoolean("visible", true), it.optBoolean("muted"), it.optJSONObject("captions"))
    }

    private fun parseClips(json: JSONArray?): List<Clip> =
        (json ?: JSONArray()).objects().map(::parseClip).sortedBy { it.start }

    private fun parseClip(json: JSONObject) = Clip(
        id = json.optString("id"),
        trackId = json.optString("trackId"),
        mediaId = json.optString("mediaId"),
        name = json.optString("name"),
        kind = when (json.optString("kind")) {
            "video" -> ClipKind.Video
            "audio" -> ClipKind.Audio
            "image" -> ClipKind.Image
            "text" -> ClipKind.Text
            "shape" -> ClipKind.Shape
            "layer" -> ClipKind.Layer
            "soundLayer" -> ClipKind.SoundLayer
            "transition" -> ClipKind.Transition
            else -> ClipKind.Other
        },
        start = json.optDouble("start", 0.0),
        duration = json.optDouble("duration", 0.0),
        sourceStart = json.optDouble("sourceStart", 0.0),
        volume = json.optDouble("volume", 1.0),
        speed = json.optDouble("speed", 1.0),
        text = json.optJSONObject("text"),
        videoEffects = AppliedEffect.list(json.optJSONArray("videoEffects")),
        filters = AppliedEffect.list(json.optJSONArray("filters")),
        scale = json.optDouble("scale", 1.0).finiteOr(1.0),
        offsetX = json.optDouble("offsetX", 0.0).finiteOr(0.0),
        offsetY = json.optDouble("offsetY", 0.0).finiteOr(0.0),
        rotation = json.optDouble("rotation", 0.0).finiteOr(0.0),
        opacity = json.optDouble("opacity", 1.0).finiteOr(1.0),
        muted = json.optBoolean("muted"),
        flipH = json.optBoolean("flipH"),
        fadeIn = json.optDouble("fadeIn", 0.0).finiteOr(0.0),
        fadeOut = json.optDouble("fadeOut", 0.0).finiteOr(0.0),
        keys = parseKeys(json.optJSONArray("keys")),
        crop = json.optJSONObject("crop"),
        masks = json.optJSONArray("masks")?.let { list -> (0 until list.length()).mapNotNull(list::optJSONObject) }.orEmpty(),
        motion = json.optJSONObject("motion"),
    )

    private fun Double.finiteOr(fallback: Double) = takeIf { !it.isNaN() } ?: fallback

    /** `[ {"property": "scale", "at": 0.2, "value": 1.1, "ease": ...} ]`: keyed instants by property. */
    private fun parseKeys(json: JSONArray?): Map<String, List<Double>> = (json ?: JSONArray()).objects()
        .filter { !it.optDouble("at").isNaN() }
        .groupBy({ it.optString("property") }, { it.optDouble("at") })
}
