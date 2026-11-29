package com.example.medora.domain

import com.example.medora.data.Card
import org.json.JSONArray
import org.json.JSONObject

// A mask on an image. All four numbers are between 0 and 1 (share of the image width / height).
data class OcclusionRect(val x: Float, val y: Float, val w: Float, val h: Float)

// Image-occlusion cards: one image, several masks, one card for each mask.
object Occlusion {
    fun encode(rects: List<OcclusionRect>): String {
        val array = JSONArray()
        rects.forEach {
            array.put(
                JSONObject()
                    .put("x", it.x.toDouble())
                    .put("y", it.y.toDouble())
                    .put("w", it.w.toDouble())
                    .put("h", it.h.toDouble()),
            )
        }
        return array.toString()
    }

    fun decode(raw: String): List<OcclusionRect> = try {
        val array = JSONArray(raw)
        (0 until array.length()).map {
            val o = array.getJSONObject(it)
            OcclusionRect(
                o.getDouble("x").toFloat(),
                o.getDouble("y").toFloat(),
                o.getDouble("w").toFloat(),
                o.getDouble("h").toFloat(),
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun toCards(lectureId: Long, imagePath: String, rects: List<OcclusionRect>): List<Card> {
        val json = encode(rects)
        return rects.indices.map { i ->
            Card(lectureId = lectureId, front = "\uD83D\uDDBC", back = "\uD83D\uDDBC", type = 2, extra = json, imagePath = imagePath, ord = i)
        }
    }
}
