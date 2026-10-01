package com.servicescout.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.servicescout.app.R
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.AppShapes
import com.servicescout.app.ui.theme.AppSpacing
import com.servicescout.app.ui.theme.AppType
import com.servicescout.app.ui.theme.floatingShadow
import com.servicescout.app.ui.util.rememberReducedMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

enum class DockState { Empty, Typing, Ready, Submitting }

/**
 * Input dock at the bottom of the creation sheet [Figma 11:539].
 * Empty: placeholder + photo/location buttons. Typing/Ready: the buttons move into a chip row and a
 * 36dp ✓ appears (enabled only in Ready). Grows to 4 lines, then scrolls.
 */
@Composable
fun InputDock(
    value: String,
    onValueChange: (String) -> Unit,
    state: DockState,
    onPhoto: () -> Unit,
    onLocation: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.dock_placeholder),
    photoModel: Any? = null,
    photoUploading: Boolean = false,
    onRemovePhoto: (() -> Unit)? = null,
    locationLabel: String? = null,
    locationLoading: Boolean = false,
    aboveInput: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .floatingShadow(AppShapes.SheetTop)
            .clip(AppShapes.SheetTop)
            .background(AppColors.Surface)
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
    ) {
        if (aboveInput != null) {
            aboveInput()
            Spacer(Modifier.height(10.dp))
        }
        if (state != DockState.Empty || photoModel != null || locationLabel != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (photoModel != null) {
                    Box {
                        AsyncImage(
                            model = photoModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(AppColors.SurfaceSunken)
                                .alpha(if (photoUploading) 0.5f else 1f),
                        )
                        if (photoUploading) {
                            CircularProgressIndicator(
                                Modifier.size(18.dp).align(Alignment.Center),
                                color = AppColors.Primary,
                                strokeWidth = 2.dp,
                            )
                        } else if (onRemovePhoto != null) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 4.dp, y = (-4).dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(AppColors.HeroInk)
                                    .clickable(onClick = onRemovePhoto),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.dock_remove_photo), tint = AppColors.OnHeroInk, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                } else {
                    DockChip(Icons.Rounded.PhotoCamera, stringResource(R.string.dock_add_photo), active = false, onClick = onPhoto)
                }
                DockChip(
                    Icons.Rounded.LocationOn,
                    locationLabel ?: stringResource(R.string.dock_pin_location),
                    active = locationLabel != null,
                    loading = locationLoading,
                    onClick = onLocation,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = AppType.Body.copy(color = AppColors.InkPrimary),
                cursorBrush = SolidColor(AppColors.Primary),
                maxLines = 4,
                modifier = Modifier.weight(1f).heightIn(min = 40.dp).padding(vertical = 9.dp),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text(placeholder, style = AppType.Body, color = AppColors.InkTertiary)
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            AnimatedContent(
                targetState = state == DockState.Empty,
                transitionSpec = { (fadeIn(tween(200)) + scaleIn(initialScale = 0.8f)) togetherWith fadeOut(tween(150)) },
                label = "dockTrailing",
            ) { empty ->
                if (empty) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircleIconButton(Icons.Rounded.PhotoCamera, stringResource(R.string.dock_add_photo), onPhoto)
                        CircleIconButton(Icons.Rounded.LocationOn, stringResource(R.string.dock_pin_location), onLocation)
                    }
                } else {
                    val ready = state == DockState.Ready
                    Box(
                        Modifier
                            .padding(2.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (ready || state == DockState.Submitting) AppColors.Primary else AppColors.SurfaceTrack)
                            .clickable(enabled = ready, role = Role.Button, onClick = onSubmit),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state == DockState.Submitting) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = AppColors.OnPrimary, strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Rounded.Check,
                                stringResource(R.string.dock_submit),
                                tint = if (ready) AppColors.OnPrimary else AppColors.InkTertiary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    loading: Boolean = false,
) {
    Row(
        Modifier
            .height(32.dp)
            .clip(AppShapes.Pill)
            .background(if (active) AppColors.PrimarySoft else AppColors.SurfaceSunken)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(14.dp), color = AppColors.Primary, strokeWidth = 2.dp)
        } else {
            Icon(icon, null, tint = if (active) AppColors.Primary else AppColors.InkSecondary, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(label, style = AppType.Label, color = if (active) AppColors.Primary else AppColors.InkPrimary, maxLines = 1)
    }
}

/**
 * Full-height creation sheet over the ambient glow: centered title + close, scrollable content,
 * input dock riding on the keyboard. [Figma 11:706]
 */
@Composable
fun CreationSheetLayout(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    dock: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().ambientGlow()) {
        Box(
            Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = AppSpacing.ScreenMargin),
            contentAlignment = Alignment.Center,
        ) {
            Text(title, style = AppType.Title, color = AppColors.InkPrimary)
            CircleIconButton(
                Icons.Rounded.Close,
                stringResource(R.string.action_close),
                onClose,
                modifier = Modifier.align(Alignment.CenterEnd),
                surface = CircleSurface.Raised,
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = AppSpacing.ScreenMargin),
            content = content,
        )
        dock()
    }
}

/**
 * Processing screen: small rotating blob of three orbs, a muted status line, and the user's own
 * words echoed back in curly quotes. [Figma 11:543]
 */
@Composable
fun ProcessingScreen(status: String, quote: String?, modifier: Modifier = Modifier) {
    val reducedMotion = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "blob")
    val rotation by transition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "blobRotation",
    )
    val pulse by transition.animateFloat(
        0.85f, 1.1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "blobPulse",
    )
    val quoteOffset = remember { Animatable(if (reducedMotion) 0f else 12f) }
    val quoteAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            coroutineScope {
                launch { quoteOffset.animateTo(0f, tween(400, delayMillis = 150)) }
                launch { quoteAlpha.animateTo(1f, tween(400, delayMillis = 150)) }
            }
        }
    }

    Column(
        modifier.fillMaxSize().ambientGlow().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.35f))
        Canvas(
            Modifier
                .size(56.dp)
                .rotate(if (reducedMotion) 0f else rotation),
        ) {
            val r = size.minDimension * 0.24f * (if (reducedMotion) 1f else pulse)
            val c = Offset(size.width / 2, size.height / 2)
            val d = size.minDimension * 0.16f
            drawCircle(AppColors.Ice[1].copy(alpha = 0.85f), r, c + Offset(-d, d * 0.6f))
            drawCircle(AppColors.Accent.copy(alpha = 0.85f), r, c + Offset(d, d * 0.6f))
            drawCircle(AppColors.Mint[1].copy(alpha = 0.85f), r, c + Offset(0f, -d))
        }
        Spacer(Modifier.height(20.dp))
        Text(status, style = AppType.BodyMuted, textAlign = TextAlign.Center)
        if (!quote.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            Text(
                "“${quote.trim()}”",
                style = AppType.Quote,
                color = AppColors.InkPrimary,
                modifier = Modifier.offset(y = quoteOffset.value.dp).alpha(quoteAlpha.value),
            )
        }
        Spacer(Modifier.weight(0.65f))
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun CreationSheetPreview() {
    CreationSheetLayout(
        title = "New repair request",
        onClose = {},
        dock = {
            InputDock(
                value = "My AC is not cooling properly",
                onValueChange = {},
                state = DockState.Ready,
                onPhoto = {}, onLocation = {}, onSubmit = {},
                locationLabel = "Location pinned",
            )
        },
    ) {
        Text("Content", style = AppType.BodyMuted)
    }
}

@Preview(widthDp = 360, heightDp = 200)
@Composable
private fun InputDockEmptyPreview() {
    Box(Modifier.fillMaxSize().ambientGlow(), contentAlignment = Alignment.BottomCenter) {
        InputDock("", {}, DockState.Empty, {}, {}, {})
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ProcessingPreview() {
    ProcessingScreen("Finding technicians near you…", "My AC is not cooling properly, makes loud noise")
}
