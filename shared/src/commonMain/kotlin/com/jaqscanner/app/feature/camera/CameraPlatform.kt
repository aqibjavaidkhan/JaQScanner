package com.jaqscanner.app.feature.camera

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.jaqscanner.app.core.ui.PermissionAccess
import com.jaqscanner.app.domain.engine.CameraFrame
import com.jaqscanner.app.domain.model.PhotoSize

class PhotoException(message: String) : Exception(message)

interface PhotoCamera {
    /** Largest first. */
    val photoSizes: List<PhotoSize>

    /** Writes one photo to [targetPath], or throws [PhotoException]. */
    suspend fun takePhoto(targetPath: String)
}

/**
 * The live picture of the rear camera, fitted inside [modifier].
 * Photos have the size [photoSize], or the largest when it is null or this camera lacks it.
 * [onCamera] gets the camera once it runs, or null when this device has none.
 */
@Composable
expect fun CameraPreview(
    flash: FlashMode,
    photoSize: PhotoSize?,
    onFrame: (read: () -> CameraFrame) -> Unit,
    onCamera: (PhotoCamera?) -> Unit,
    modifier: Modifier = Modifier,
)

@Composable
expect fun rememberCameraAccess(): PermissionAccess

/** Holds the phone upright and hides the status bar while the camera is open. */
@Composable
expect fun CaptureWindow()
