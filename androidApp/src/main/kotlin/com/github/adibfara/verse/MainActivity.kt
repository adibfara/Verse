package com.github.adibfara.verse

import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.github.adibfara.verse.app.AppRoot
import com.github.adibfara.verse.app.di.flushApplicationState
import com.github.adibfara.verse.app.di.initializeDependencies
import com.github.adibfara.verse.core.platform.AndroidImageBridge
import com.github.adibfara.verse.core.platform.AndroidPermissionBridge
import com.github.adibfara.verse.core.platform.AndroidPlatform
import com.github.adibfara.verse.core.platform.AndroidSpeechBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val flushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val allFilesAccessLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        AndroidPermissionBridge.completeAllFilesAccess()
    }

    private val legacyPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        AndroidPermissionBridge.completeLegacyPermissions(result.values.all { it })
    }

    private val speechRecognitionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val text = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        AndroidSpeechBridge.complete(text)
    }

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        AndroidImageBridge.completeGallery(uri)
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { captured ->
        AndroidImageBridge.completeCamera(captured)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AndroidPlatform.install(this)
        AndroidPlatform.installActivity(this)
        AndroidPermissionBridge.launchAllFilesIntent = { allFilesAccessLauncher.launch(it) }
        AndroidPermissionBridge.launchLegacyRequest = { legacyPermissionsLauncher.launch(it) }
        AndroidSpeechBridge.launchSpeechIntent = { speechRecognitionLauncher.launch(it) }
        AndroidImageBridge.launchGallery = {
            pickImageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }
        AndroidImageBridge.launchCamera = { uri -> takePictureLauncher.launch(uri) }
        initializeDependencies()

        setContent {
            AppRoot()
        }
    }

    override fun onPause() {
        super.onPause()
        flushScope.launch { flushApplicationState() }
    }

    override fun onStop() {
        super.onStop()
        flushScope.launch { flushApplicationState() }
    }

    override fun onDestroy() {
        AndroidPermissionBridge.launchAllFilesIntent = null
        AndroidPermissionBridge.launchLegacyRequest = null
        AndroidSpeechBridge.launchSpeechIntent = null
        AndroidImageBridge.launchGallery = null
        AndroidImageBridge.launchCamera = null
        super.onDestroy()
    }
}
