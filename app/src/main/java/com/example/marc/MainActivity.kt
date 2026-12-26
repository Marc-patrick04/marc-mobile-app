
package com.example.marc

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.marc.content.MobileContent
import com.example.marc.content.MobileContentApi
import com.example.marc.update.UpdateInfo
import com.example.marc.update.UpdateManager
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {

    private var availableUpdate by mutableStateOf<UpdateInfo?>(null)
    private var downloadProgress by mutableStateOf<Int?>(null)
    private var downloadError by mutableStateOf<String?>(null)
    private var mobileContent by mutableStateOf<MobileContent?>(null)
    private var contentLoadFailed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            when {
                mobileContent != null -> ContentScreen(mobileContent!!)
                contentLoadFailed -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Unable to load Reverence Worship content.")
                }
                else -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Loading Reverence Worship content…")
                }
            }

            availableUpdate?.let { update ->
                val isDownloading = downloadProgress != null
                AlertDialog(
                    onDismissRequest = {
                        if (!isDownloading) availableUpdate = null
                    },
                    title = {
                        Text(if (isDownloading) "Downloading update" else "Update available")
                    },
                    text = {
                        when {
                            isDownloading -> Text(
                                "Downloading version ${update.version}: ${downloadProgress}%"
                            )
                            downloadError != null -> Text(downloadError!!)
                            else -> Text("Version ${update.version} is ready to download.")
                        }
                    },
                    confirmButton = {
                        if (!isDownloading) {
                            Button(onClick = { downloadAndInstall(update) }) {
                                Text(if (downloadError == null) "Download update" else "Try again")
                            }
                        }
                    },
                    dismissButton = {
                        if (!isDownloading) {
                            Button(onClick = { availableUpdate = null }) {
                                Text("Not now")
                            }
                        }
                    }
                )
            }
        }

        checkForUpdate()
        loadMobileContent()
    }

    @androidx.compose.runtime.Composable
    private fun ContentScreen(content: MobileContent) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            item { Text("Reverence Worship", fontSize = 26.sp) }
            item { Text("App version ${BuildConfig.VERSION_NAME}", modifier = Modifier.padding(bottom = 16.dp)) }

            item { Text("Events", fontSize = 20.sp) }
            items(content.events, key = { it.id }) { event ->
                ContentCard(event.title, "${event.description}\n${event.startsAt}")
            }

            item { Text("Videos", fontSize = 20.sp, modifier = Modifier.padding(top = 16.dp)) }
            items(content.videos, key = { it.id }) { video ->
                ContentCard(video.title, video.url)
            }

            item { Text("Images", fontSize = 20.sp, modifier = Modifier.padding(top = 16.dp)) }
            items(content.images, key = { it.id }) { image ->
                ContentCard(image.title, image.imageUrl)
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun ContentCard(title: String, detail: String) {
        Card(modifier = Modifier.padding(top = 8.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(title, fontSize = 18.sp)
                Text(detail, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }

    private fun checkForUpdate() {
        Thread {
            val update = runCatching {
                UpdateManager.checkForUpdate(BuildConfig.VERSION_NAME)
            }.getOrNull()

            if (update != null) {
                runOnUiThread { availableUpdate = update }
            }
        }.start()
    }

    private fun loadMobileContent() {
        Thread {
            runCatching { MobileContentApi.load() }
                .onSuccess { content -> runOnUiThread { mobileContent = content } }
                .onFailure { runOnUiThread { contentLoadFailed = true } }
        }.start()
    }

    private fun downloadAndInstall(update: UpdateInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()
        ) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:$packageName")
                )
            )
            return
        }

        downloadError = null
        downloadProgress = 0

        Thread {
            runCatching {
                val apkDirectory = File(cacheDir, "updates").apply { mkdirs() }
                val apkFile = File(apkDirectory, "app-release.apk")
                val connection = (URL(update.downloadUrl).openConnection() as HttpURLConnection)

                try {
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 30_000
                    connection.instanceFollowRedirects = true

                    check(connection.responseCode in 200..299) {
                        "Download failed (HTTP ${connection.responseCode})"
                    }

                    val totalBytes = connection.contentLengthLong
                    connection.inputStream.use { input ->
                        FileOutputStream(apkFile).use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var downloadedBytes = 0L

                            while (true) {
                                val bytesRead = input.read(buffer)
                                if (bytesRead == -1) break

                                output.write(buffer, 0, bytesRead)
                                downloadedBytes += bytesRead

                                if (totalBytes > 0) {
                                    val percent = ((downloadedBytes * 100) / totalBytes)
                                        .toInt()
                                        .coerceIn(0, 100)
                                    runOnUiThread { downloadProgress = percent }
                                }
                            }
                        }
                    }

                    apkFile
                } finally {
                    connection.disconnect()
                }
            }.onSuccess { apkFile ->
                runOnUiThread {
                    downloadProgress = null
                    availableUpdate = null
                    installApk(apkFile)
                }
            }.onFailure {
                runOnUiThread {
                    downloadProgress = null
                    downloadError = "Could not download the update. Check your connection and try again."
                }
            }
        }.start()
    }

    private fun installApk(apkFile: File) {
        val apkUri = FileProvider.getUriForFile(
            this,
            "$packageName.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(installIntent)
    }
}
