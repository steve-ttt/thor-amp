package com.thoramp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thoramp.audio.ThorDspBus
import com.thoramp.state.ThorViewModel
import com.thoramp.ui.ThorAmpScreen
import com.thoramp.ui.skin.LocalThorSkin

class MainActivity : ComponentActivity() {

    private val viewModel: ThorViewModel by viewModels()

    private val openFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.addFolderTree(uri)
        }
    }

    private val openFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            viewModel.addSingleFiles(uris)
        }
    }

    private val loadPlaylistLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importPlaylistFile(uri)
        }
    }

    private val savePlaylistLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.exportPlaylistFile(uri)
        }
    }

    private val openSkinLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.importSkin(uri)
    }

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.scanDeviceMediaStore()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Media playback still works even if user declines notifications */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        handleIncomingAudioIntent(intent)

        setContent {
            val ui by viewModel.uiState.collectAsStateWithLifecycle()
            val activeSkin by viewModel.activeSkin.collectAsStateWithLifecycle()
            LaunchedEffect(ui.keepScreenOn) {
                if (ui.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            CompositionLocalProvider(LocalThorSkin provides activeSkin) {
                ThorAmpScreen(
                    viewModel = viewModel,
                    onPickFolder = {
                        requestNotificationPermissionIfNeeded()
                        openFolderLauncher.launch(null)
                    },
                    onPickFiles = {
                        requestNotificationPermissionIfNeeded()
                        openFilesLauncher.launch(arrayOf("audio/*"))
                    },
                    onScanDeviceMusic = {
                        requestNotificationPermissionIfNeeded()
                        requestAudioScanPermissionAndScan()
                    },
                    onLoadPlaylist = {
                        loadPlaylistLauncher.launch(
                            arrayOf("audio/x-mpegurl", "audio/mpegurl", "audio/x-scpls", "text/plain", "*/*")
                        )
                    },
                    onSavePlaylist = { savePlaylistLauncher.launch("thor-amp-playlist.m3u8") },
                    onImportSkin = {
                        openSkinLauncher.launch(
                            arrayOf(
                                "application/zip",
                                "application/x-winamp-skin",
                                "application/x-zip-compressed",
                                "application/octet-stream",
                                "*/*"
                            )
                        )
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ThorDspBus.setUiActive(true)
    }

    override fun onStop() {
        ThorDspBus.setUiActive(false)
        super.onStop()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingAudioIntent(intent)
    }

    private fun handleIncomingAudioIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            viewModel.addSingleFiles(listOf(uri), autoPlayFirst = true)
        }
    }

    private fun requestAudioScanPermissionAndScan() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED) {
            viewModel.scanDeviceMediaStore()
        } else {
            audioPermissionLauncher.launch(perm)
        }
    }
}
