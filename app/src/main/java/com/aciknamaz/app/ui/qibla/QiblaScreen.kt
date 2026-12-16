package com.aciknamaz.app.ui.qibla

import android.Manifest
import android.content.Context
import android.content.Intent
import android.hardware.SensorManager
import android.net.Uri
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.TurnLeft
import androidx.compose.material.icons.outlined.TurnRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aciknamaz.app.domain.TurnDirection
import com.aciknamaz.app.domain.turnGuidance
import com.aciknamaz.app.qibla.hasLocationPermission
import com.aciknamaz.app.ui.components.ErrorCard
import com.aciknamaz.app.ui.components.InfoBanner
import com.aciknamaz.app.ui.components.LoadingBox
import com.aciknamaz.app.ui.components.NamazCard
import com.aciknamaz.app.ui.components.PrimaryActionButton
import com.aciknamaz.app.ui.components.ScreenTitle
import com.aciknamaz.app.ui.containerViewModel
import com.aciknamaz.app.ui.theme.NamazTheme
import com.aciknamaz.app.ui.theme.Spacing
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun QiblaScreen() {
    val viewModel = containerViewModel { QiblaViewModel(it) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionGranted by remember { mutableStateOf(hasLocationPermission(context)) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = hasLocationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permissionRequested = true
        permissionGranted = hasLocationPermission(context)
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) viewModel.loadLocation()
    }

    DisposableEffect(permissionGranted) {
        if (permissionGranted) viewModel.startCompass()
        onDispose { viewModel.stopCompass() }
    }

    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
    LaunchedEffect(state.aligned) {
        if (state.aligned) {
            runCatching {
                vibrator?.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg, vertical = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Column {
            ScreenTitle("Kıble")
            Spacer(Modifier.height(Spacing.xs))
            Text(
                "Telefonu düz tut, oku Kâbe işaretine getir.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!permissionGranted) {
            NamazCard {
                Icon(
                    Icons.Outlined.Explore,
                    contentDescription = null,
                    tint = NamazTheme.colors.accent,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(Spacing.md))
                Text("Konum izni gerekli", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Spacing.sm))
                Text(
                    "Kâbe yönünü hesaplamak için konumunu kullanırız. Konumun cihazda kalır, kaydedilmez.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.lg))
                PrimaryActionButton(
                    text = "Konum izni ver",
                    onClick = {
                        if (!permissionRequested) {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        } else {
                            openAppDetailsSettings(context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = { openAppDetailsSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Ayarları aç", style = MaterialTheme.typography.labelLarge)
                }
                if (permissionRequested) {
                    Text(
                        "İzin vermediysen Ayarlar > Uygulamalar > Açık Namaz > İzinler'den açabilirsin.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else if (state.loadingLocation) {
            LoadingBox(label = "Konum alınıyor…")
        } else if (state.locationError != null) {
            ErrorCard(
                title = "Konum alınamadı",
                message = state.locationError ?: "Konum servislerini açıp tekrar dene.",
                onRetry = viewModel::retryLocation,
            )
            TextButton(
                onClick = { openLocationSettings(context) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Konum ayarlarını aç", style = MaterialTheme.typography.labelLarge)
            }
        } else if (state.qiblaBearing != null) {
            NamazCard(contentPadding = PaddingValues(Spacing.xl)) {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val dialSize = minOf(maxWidth - Spacing.xs, 320.dp)
                    QiblaDial(
                        direction = state.direction,
                        aligned = state.aligned,
                        modifier = Modifier.size(dialSize),
                    )
                }
                Spacer(Modifier.height(Spacing.lg))
                TurnInstruction(
                    direction = state.direction,
                    aligned = state.aligned,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (!state.sensorAvailable) {
                InfoBanner(
                    text = "Bu cihazda pusula sensörü yok.",
                    icon = Icons.Outlined.Explore,
                )
            } else if (state.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
                InfoBanner(
                    text = "Pusula doğruluğu düşük. Telefonu 8 çizer gibi hareket ettirerek kalibre et.",
                    icon = Icons.Outlined.Explore,
                )
            }
        }
    }
}

@Composable
private fun TurnInstruction(
    direction: Float?,
    aligned: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = NamazTheme.colors.accent
    when {
        direction == null -> {
            Row(
                modifier = modifier,
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Pusula bekleniyor…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        else -> {
            val guidance = turnGuidance(direction)
            Row(
                modifier = modifier,
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (aligned || guidance.aligned) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Text(
                        "Kâbe yönündesin",
                        style = MaterialTheme.typography.titleLarge,
                        color = accent,
                    )
                } else {
                    val turnRight = guidance.direction == TurnDirection.RIGHT
                    Icon(
                        if (turnRight) Icons.Outlined.TurnRight else Icons.Outlined.TurnLeft,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Text(
                        "${guidance.degrees}° ${if (turnRight) "sağa" else "sola"} dön",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

private fun openLocationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Composable
private fun QiblaDial(
    direction: Float?,
    aligned: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = NamazTheme.colors
    val badgeFill by animateColorAsState(
        targetValue = if (aligned) colors.accent else colors.surface,
        animationSpec = tween(180),
        label = "kaabaBadgeFill",
    )
    val badgeBorder by animateColorAsState(
        targetValue = if (aligned) colors.accent else colors.outline,
        animationSpec = tween(180),
        label = "kaabaBadgeBorder",
    )
    val arrowColor by animateColorAsState(
        targetValue = if (aligned) colors.accent else colors.primary,
        animationSpec = tween(180),
        label = "arrowColor",
    )
    val cubeColor = if (aligned) colors.onAccent else colors.foreground
    val bandColor = if (aligned) badgeFill else colors.accent

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = min(size.width, size.height) / 2f
        val badgeRadius = 20.dp.toPx()
        val dialRadius = radius - badgeRadius - 4.dp.toPx()
        val badgeCenter = Offset(center.x, center.y - dialRadius)

        // Dial face and rings.
        drawCircle(color = colors.surfaceVariant.copy(alpha = 0.55f), radius = dialRadius, center = center)
        drawCircle(
            color = if (aligned) colors.accent else colors.outline,
            radius = dialRadius,
            center = center,
            style = Stroke(width = if (aligned) 2.dp.toPx() else 1.5.dp.toPx()),
        )
        drawCircle(
            color = colors.outline.copy(alpha = 0.55f),
            radius = dialRadius * 0.74f,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )

        // Fixed ticks.
        val tickCount = 24
        for (i in 0 until tickCount) {
            val angle = i * (360f / tickCount)
            val major = i % 3 == 0
            val outer = dialRadius - 12.dp.toPx()
            val inner = outer - if (major) 10.dp.toPx() else 5.dp.toPx()
            val rad = Math.toRadians(angle.toDouble())
            val sinA = sin(rad).toFloat()
            val cosA = cos(rad).toFloat()
            drawLine(
                color = colors.mutedForeground.copy(alpha = if (major) 0.5f else 0.25f),
                start = Offset(center.x + sinA * outer, center.y - cosA * outer),
                end = Offset(center.x + sinA * inner, center.y - cosA * inner),
                strokeWidth = if (major) 1.5.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Heading arrow: rotates toward the fixed Kaaba marker as the phone turns.
        if (direction != null) {
            val tipRadius = dialRadius - badgeRadius - 8.dp.toPx()
            val tip = Offset(center.x, center.y - tipRadius)
            rotate(degrees = direction, pivot = center) {
                drawLine(
                    color = arrowColor,
                    start = center,
                    end = Offset(tip.x, tip.y + 12.dp.toPx()),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                val head = Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(tip.x - 10.dp.toPx(), tip.y + 18.dp.toPx())
                    lineTo(tip.x + 10.dp.toPx(), tip.y + 18.dp.toPx())
                    close()
                }
                drawPath(head, arrowColor)
                // Short counterweight tail keeps the arrow visually balanced.
                drawLine(
                    color = arrowColor.copy(alpha = 0.35f),
                    start = center,
                    end = Offset(center.x, center.y + 18.dp.toPx()),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        // Center hub.
        drawCircle(color = colors.surface, radius = 11.dp.toPx(), center = center)
        drawCircle(
            color = if (aligned) colors.accent else colors.outline,
            radius = 11.dp.toPx(),
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )
        drawCircle(color = if (aligned) colors.accent else colors.primary, radius = 4.5.dp.toPx(), center = center)

        // Fixed Kaaba marker on the dial's top edge.
        drawCircle(color = badgeFill, radius = badgeRadius, center = badgeCenter)
        drawCircle(
            color = badgeBorder,
            radius = badgeRadius,
            center = badgeCenter,
            style = Stroke(width = 2.dp.toPx()),
        )
        val cubeWidth = 17.dp.toPx()
        val cubeHeight = 17.dp.toPx()
        val cubeLeft = badgeCenter.x - cubeWidth / 2f
        val cubeTop = badgeCenter.y - cubeHeight / 2f + 0.5.dp.toPx()
        drawRoundRect(
            color = cubeColor,
            topLeft = Offset(cubeLeft, cubeTop),
            size = Size(cubeWidth, cubeHeight),
            cornerRadius = CornerRadius(1.5.dp.toPx()),
        )
        drawRect(
            color = bandColor,
            topLeft = Offset(cubeLeft, cubeTop + 4.2.dp.toPx()),
            size = Size(cubeWidth, 2.6.dp.toPx()),
        )
    }
}


