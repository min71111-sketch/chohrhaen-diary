package com.chohrhaen.diary.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chohrhaen.diary.data.DiaryData
import com.chohrhaen.diary.data.MiniPhotoDisplay
import com.chohrhaen.diary.data.MiniPhotosStore
import com.chohrhaen.diary.ui.theme.PinkSoft
import com.chohrhaen.diary.ui.theme.RoseAccent
import java.io.File

/**
 * v1.4.0: remembers what the 3 mini couple photo slots show right now and recomposes
 * whenever photos or the user's show/fallback switches change in Settings → 미니 커플 사진.
 */
@Composable
fun rememberMiniPhotoDisplay(context: Context, data: DiaryData): List<MiniPhotoDisplay> {
    val revision by MiniPhotosStore.revision.collectAsState()
    return remember(revision, data) { MiniPhotosStore.resolveDisplay(context, data) }
}

/** Tiny circular photo (or a cute pastel heart placeholder when [file] is null). */
@Composable
fun MiniPhotoCircle(
    file: File?,
    size: Dp,
    modifier: Modifier = Modifier,
    seed: Int = 0,
    borderWidth: Dp = 2.dp
) {
    val base = modifier
        .size(size)
        .clip(CircleShape)
        .background(Color.White)
    if (file != null) {
        AsyncImage(
            model = file,
            contentDescription = "미니 커플 사진",
            contentScale = ContentScale.Crop,
            modifier = base.padding(borderWidth).clip(CircleShape)
        )
    } else {
        val gradients = listOf(
            listOf(Color(0xFFFFE4EC), Color(0xFFFFD6E2)),
            listOf(Color(0xFFE9E0FF), Color(0xFFDFF2FA)),
            listOf(Color(0xFFFFDCC8), Color(0xFFFFE4EC))
        )
        val colors = gradients[((seed % gradients.size) + gradients.size) % gradients.size]
        Box(
            modifier = base.background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "♥",
                fontSize = (size.value * 0.42f).sp,
                color = Color(0xFFFF8FB1),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Overlapping dual circular avatars (slot 1 & slot 2) with a tiny ♥ between them.
 * Respects the user's controls: emits nothing when both slots are hidden, and a single
 * circle when only one slot is visible.
 */
@Composable
fun MiniCoupleAvatars(
    slots: List<MiniPhotoDisplay>,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 34.dp,
    onClick: (() -> Unit)? = null
) {
    val visible = slots.take(2).filter { it.visible }
    if (visible.isEmpty()) return
    if (visible.size == 1) {
        MiniPhotoCircle(
            file = visible[0].file,
            size = avatarSize,
            seed = 0,
            modifier = modifier.let { if (onClick != null) it.clickable(onClick = onClick) else it }
        )
        return
    }
    val overlap = avatarSize * 0.36f
    val totalWidth = avatarSize * 2f - overlap
    Box(
        modifier = modifier
            .size(width = totalWidth, height = avatarSize)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        contentAlignment = Alignment.CenterStart
    ) {
        MiniPhotoCircle(
            file = visible[0].file,
            size = avatarSize,
            seed = 0,
            modifier = Modifier.align(Alignment.CenterStart)
        )
        MiniPhotoCircle(
            file = visible[1].file,
            size = avatarSize,
            seed = 1,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = avatarSize - overlap)
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(
                    x = avatarSize - overlap * 0.5f - avatarSize * 0.20f,
                    y = avatarSize * 0.02f
                )
                .size(avatarSize * 0.44f)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "♥",
                fontSize = (avatarSize.value * 0.22f).sp,
                color = RoseAccent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Tiny tilted Polaroid sticker with a white frame (memo header, settings profile card). */
@Composable
fun MiniPolaroidSticker(
    file: File?,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    rotation: Float = -7f,
    seed: Int = 1,
    onClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .graphicsLayer(rotationZ = rotation)
            .clip(RoundedCornerShape(7.dp))
            .background(Color.White)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = "미니 커플 사진",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(RoundedCornerShape(4.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.linearGradient(listOf(PinkSoft, Color(0xFFE9E0FF)))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "♥",
                    fontSize = (size.value * 0.5f).sp,
                    color = RoseAccent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
