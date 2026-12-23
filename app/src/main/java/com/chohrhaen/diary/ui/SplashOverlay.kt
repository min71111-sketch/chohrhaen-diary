package com.chohrhaen.diary.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chohrhaen.diary.data.SplashStore
import com.chohrhaen.diary.ui.theme.PinkPastel
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextSoft
import kotlinx.coroutines.delay

/**
 * Opening splash overlay (v1.2.0).
 * - Shows the device-private opening photo (context.filesDir/splash_photo.jpg) full-bleed with
 *   a gentle 1.0 → 1.04 zoom, fade-in 350ms, hold 1.5s, fade-out 500ms — tap anywhere to skip.
 * - When no opening photo is set, shows a cute pastel ♥ diary splash animation instead.
 */
@Composable
fun SplashOverlay(runId: Int, onFinished: () -> Unit) {
    val context = LocalContext.current
    var finished by remember(runId) { mutableStateOf(false) }
    val hasPhoto = remember(runId) { SplashStore.hasPhoto(context) }
    val photo = remember(runId) { SplashStore.photoFile(context) }

    val alpha = remember(runId) { Animatable(0f) }
    val zoom = remember(runId) { Animatable(1f) }

    val finish: () -> Unit = {
        if (!finished) {
            finished = true
            onFinished()
        }
    }

    LaunchedEffect(runId) {
        alpha.animateTo(1f, tween(durationMillis = 350, easing = FastOutSlowInEasing))
        delay(1500)
        alpha.animateTo(0f, tween(durationMillis = 500, easing = FastOutSlowInEasing))
        finish()
    }
    LaunchedEffect(runId) {
        zoom.animateTo(1.04f, tween(durationMillis = 2350, easing = LinearEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { finish() }
    ) {
        if (hasPhoto) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1F1B22))) {
                AsyncImage(
                    model = photo,
                    contentDescription = "오프닝 사진",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom.value
                            scaleY = zoom.value
                        }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x33000000),
                                    Color.Transparent,
                                    Color(0x33241A21),
                                    Color(0xCC241A21)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "초르핸일기장♥",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "우리 둘만의 소소한 기록 ♡",
                        color = Color(0xFFFFE4EC),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFFFE4EC), Color(0xFFFFF9F5), Color(0xFFE9E0FF))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                val pulse = rememberInfiniteTransition(label = "splashPulse")
                val heartScale by pulse.animateFloat(
                    initialValue = 0.92f,
                    targetValue = 1.12f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "heartScale"
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "♥",
                        fontSize = 68.sp,
                        color = RoseAccent,
                        modifier = Modifier.graphicsLayer {
                            scaleX = heartScale
                            scaleY = heartScale
                        }
                    )
                    Text(
                        text = "초르핸일기장♥",
                        color = RoseAccent,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(text = "우리 둘만의 소소한 기록 ♡", color = TextSoft, fontSize = 13.sp)
                    Text(
                        text = "탭하면 바로 넘어가요",
                        color = PinkPastel,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }
    }
}
