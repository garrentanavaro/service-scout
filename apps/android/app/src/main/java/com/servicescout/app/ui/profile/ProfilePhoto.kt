package com.servicescout.app.ui.profile

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.servicescout.app.R
import com.servicescout.app.data.remote.UploadApi
import com.servicescout.app.data.repository.AuthRepository
import com.servicescout.app.data.repository.uploadSquareImage
import com.servicescout.app.ui.components.AvatarSphere
import com.servicescout.app.ui.components.ButtonKind
import com.servicescout.app.ui.components.ConfirmSheet
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.util.userMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Uploads or removes the signed-in user's photo (customers on C11, technicians on T7). */
@HiltViewModel
class ProfilePhotoViewModel @Inject constructor(
    private val uploadApi: UploadApi,
    private val auth: AuthRepository,
) : ViewModel() {
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    /** [onDone] gets the new photo URL (null = removed), or an error message for the toast. */
    fun change(context: Context, uri: Uri?, onDone: (photo: String?, error: String?) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val url = uri?.let { uploadApi.uploadSquareImage(context, it) }
                onDone(auth.updatePhoto(url).user.avatarUrl, null)
            } catch (e: Exception) {
                onDone(null, userMessage(e))
            } finally {
                _busy.value = false
            }
        }
    }
}

/**
 * The avatar with a way to change it. Without a photo, a tap opens the photo picker; with one, a
 * sheet offers a new photo or removing it. [showLabel] adds the "Change photo" link under it (C11);
 * T7 uses the camera badge only.
 */
@Composable
fun ProfilePhotoEditor(
    name: String,
    photoUrl: String?,
    onChanged: (String?) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    showLabel: Boolean = true,
) {
    val viewModel: ProfilePhotoViewModel = hiltViewModel()
    val busy by viewModel.busy.collectAsState()
    val context = LocalContext.current
    var choosing by remember { mutableStateOf(false) }
    val done = { photo: String?, error: String? -> if (error != null) onError(error) else onChanged(photo) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.change(context, uri, done)
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val onTap = { if (photoUrl == null) pick() else { choosing = true } }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.clickable(enabled = !busy, role = Role.Button, onClickLabel = stringResource(R.string.change_photo), onClick = onTap)) {
            AvatarSphere(name, size = size, photoUrl = photoUrl)
            if (busy) {
                Box(Modifier.size(size).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AppColors.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                }
            }
            if (!showLabel) {
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp).size(24.dp).clip(CircleShape)
                        .background(AppColors.Primary).border(2.dp, AppColors.Surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.PhotoCamera, null, tint = AppColors.OnPrimary, modifier = Modifier.size(13.dp))
                }
            }
        }
        if (showLabel) {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.change_photo),
                style = AppType.Label,
                color = AppColors.Primary,
                modifier = Modifier.clip(CircleShape).clickable(enabled = !busy, onClick = onTap).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }

    if (choosing) {
        ConfirmSheet(
            title = stringResource(R.string.change_photo),
            confirmText = stringResource(R.string.photo_choose_new),
            onConfirm = { choosing = false; pick() },
            onDismiss = { choosing = false },
            dismissText = stringResource(R.string.photo_remove),
            onSecondary = { choosing = false; viewModel.change(context, null, done) },
            dismissKind = ButtonKind.DangerText,
        )
    }
}
