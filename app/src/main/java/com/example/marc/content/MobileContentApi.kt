package com.example.marc.content

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class MobileEvent(
    val id: Int,
    val title: String,
    val description: String,
    val type: String,
    val startsAt: String
)

data class MobileVideo(
    val id: Int,
    val title: String,
    val url: String
)

data class MobileImage(
    val id: Int,
    val title: String,
    val imageUrl: String,
    val isHero: Boolean
)

data class MobileContent(
    val events: List<MobileEvent>,
    val videos: List<MobileVideo>,
    val images: List<MobileImage>
)

object MobileContentApi {

    private const val BASE_URL = "https://www.reverenceworshipteam.rw"
    private const val API_URL = "$BASE_URL/api/mobile/home"

    fun load(): MobileContent {
        val connection = URL(API_URL).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/json")

            check(connection.responseCode == HttpURLConnection.HTTP_OK) {
                "Mobile content is unavailable."
            }

            val payload = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(payload)

            return MobileContent(
                events = json.getJSONArray("events").mapItems { item ->
                    MobileEvent(
                        id = item.getInt("id"),
                        title = item.getString("title"),
                        description = item.optString("description"),
                        type = item.optString("type"),
                        startsAt = item.getString("starts_at")
                    )
                },
                videos = json.getJSONArray("videos").mapItems { item ->
                    MobileVideo(
                        id = item.getInt("id"),
                        title = item.getString("title"),
                        url = item.getString("url")
                    )
                },
                images = json.getJSONArray("images").mapItems { item ->
                    val imagePath = item.getString("image_path")
                    MobileImage(
                        id = item.getInt("id"),
                        title = item.getString("title"),
                        imageUrl = if (imagePath.startsWith("http")) imagePath else "$BASE_URL$imagePath",
                        isHero = item.optBoolean("is_hero")
                    )
                }
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun <T> JSONArray.mapItems(transform: (JSONObject) -> T): List<T> =
        List(length()) { index -> transform(getJSONObject(index)) }
}
