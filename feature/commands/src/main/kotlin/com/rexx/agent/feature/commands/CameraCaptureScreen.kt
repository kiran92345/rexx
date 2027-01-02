package com.rexx.agent.feature.commands

import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Visible CameraX preview screen for "take a photo" commands (Play-compliant:
 * never captures silently in the background).
 */
@Composable
fun CameraCaptureScreen(
    onPhotoSaved: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember { ImageCapture.Builder().build() }
    var isCapturing by remember { androidx.compose.runtime.mutableStateOf(false) }
    var isClosed by remember { androidx.compose.runtime.mutableStateOf(false) }
    var boundProvider by remember { androidx.compose.runtime.mutableStateOf<ProcessCameraProvider?>(null) }
    var boundPreview by remember { androidx.compose.runtime.mutableStateOf<Preview?>(null) }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            isClosed = true
            boundPreview?.let { p -> runCatching { boundProvider?.unbind(p, imageCapture) } }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val future = ProcessCameraProvider.getInstance(ctx)
                future.addListener({
                    if (isClosed) return@addListener
                    try {
                        val provider = future.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val selector = when {
                            provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                            else -> throw IllegalStateException("No camera available on this device.")
                        }
                        boundProvider = provider
                        boundPreview = preview
                        provider.unbind(preview, imageCapture)
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            preview,
                            imageCapture
                        )
                    } catch (_: Exception) {
                        if (!isClosed) {
                            isClosed = true
                            onPhotoSaved("Couldn't start camera preview.")
                        }
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(16.dp)
                .align(Alignment.TopStart),
            horizontalArrangement = Arrangement.Start
        ) {
            IconButton(
                onClick = {
                    if (!isClosed) {
                        isClosed = true
                        onClose()
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close camera")
            }
        }

        Button(
            enabled = !isCapturing && !isClosed,
            onClick = {
                if (isCapturing || isClosed) return@Button
                isCapturing = true
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "REXX_${System.currentTimeMillis()}")
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/REXX")
                    }
                }
                val options = ImageCapture.OutputFileOptions.Builder(
                    context.contentResolver,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                ).build()
                imageCapture.takePicture(
                    options,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                            if (!isClosed) {
                                isClosed = true
                                onPhotoSaved("Photo saved to Pictures/REXX.")
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            if (!isClosed) {
                                isClosed = true
                                onPhotoSaved("Couldn't save photo: ${exception.message ?: "unknown error"}.")
                            }
                        }
                    }
                )
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 24.dp)
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null)
            Text("  Capture photo")
        }
    }
}
