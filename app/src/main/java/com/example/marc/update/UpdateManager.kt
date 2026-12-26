package com.example.marc.update

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val downloadUrl: String
)

object UpdateManager {

    private const val API_URL =
        "https://api.github.com/repos/Marc-patrick04/marc-mobile-app/releases/latest"

    fun checkForUpdate(currentVersion: String): UpdateInfo? {

        val connection = URL(API_URL)
            .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            connection.setRequestProperty(
                "Accept", "application/vnd.github+json"
            )
            connection.setRequestProperty("User-Agent", "Marc-Android-App")

            if (connection.responseCode != 200) {
                return null
            }

            val response = connection.inputStream.bufferedReader().use { it.readText() }

            val json = JSONObject(response)

            val latestVersion = json
                .getString("tag_name")
                .removePrefix("v")

            if (!isNewer(latestVersion, currentVersion)) {
                return null
            }

            val assets = json.getJSONArray("assets")

            for (i in 0 until assets.length()) {

                val asset = assets.getJSONObject(i)

                if (asset.getString("name") == "app-release.apk") {

                    return UpdateInfo(
                        latestVersion,
                        asset.getString("browser_download_url")
                    )
                }
            }

            return null

        } finally {
            connection.disconnect()
        }
    }

    private fun isNewer(latest: String, current: String): Boolean {

        val a = latest.versionParts()
        val b = current.versionParts()

        for (i in 0 until maxOf(a.size, b.size)) {

            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }

            if (x != y) return x > y
        }

        return false
    }

    private fun String.versionParts(): List<Int> =
        substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
}
