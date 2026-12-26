
package com.example.marc

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.example.marc.update.UpdateInfo
import com.example.marc.update.UpdateManager

class MainActivity : ComponentActivity() {

    private var availableUpdate by mutableStateOf<UpdateInfo?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Marc v${BuildConfig.VERSION_NAME}",
                    fontSize = 24.sp
                )
            }

            availableUpdate?.let { update ->
                AlertDialog(
                    onDismissRequest = { availableUpdate = null },
                    title = { Text("Update available") },
                    text = { Text("Version ${update.version} is ready to download.") },
                    confirmButton = {
                        Button(onClick = { openDownload(update.downloadUrl) }) {
                            Text("Download update")
                        }
                    },
                    dismissButton = {
                        Button(onClick = { availableUpdate = null }) {
                            Text("Not now")
                        }
                    }
                )
            }
        }

        checkForUpdate()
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

    private fun openDownload(downloadUrl: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)))
    }
}
