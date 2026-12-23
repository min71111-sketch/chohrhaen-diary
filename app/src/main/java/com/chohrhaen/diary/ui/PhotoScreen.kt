package com.chohrhaen.diary.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.chohrhaen.diary.data.AUTHOR_NAMES
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.PhotoProcessor
import com.chohrhaen.diary.data.PhotoRecord
import com.chohrhaen.diary.data.SettingsStore
import com.chohrhaen.diary.ui.theme.CardWhite
import com.chohrhaen.diary.ui.theme.DialogWhite
import com.chohrhaen.diary.ui.theme.DangerRed
import com.chohrhaen.diary.ui.theme.PinkSoft
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextDark
import com.chohrhaen.diary.ui.theme.TextLight
import com.chohrhaen.diary.ui.theme.TextSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID

@Composable
fun PhotoScreen(repo: DiaryRepository, modifier: Modifier = Modifier) {
    val data by repo.data.collectAsState()
    val context = LocalContext.current
    val myNickname = remember { SettingsStore(context).load().myNickname }
    val scope = rememberCoroutineScope()

    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingSize by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var processing by remember { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<PhotoRecord?>(null) }
    var editingPhoto by remember { mutableStateOf<PhotoRecord?>(null) }
    var deleteTarget by remember { mutableStateOf<PhotoRecord?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            processing = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    val dir = File(context.filesDir, DiaryRepository.PHOTOS_DIR)
                    if (!dir.exists()) dir.mkdirs()
                    val tmp = File(dir, "pending_${System.currentTimeMillis()}.jpg")
                    val processed = PhotoProcessor.processToFile(context, uri, tmp)
                    if (processed == null) {
                        tmp.delete()
                        null
                    } else {
                        tmp to processed
                    }
                }
                processing = false
                if (result != null) {
                    pendingFile = result.first
                    pendingSize = result.second.width to result.second.height
                } else {
                    Toast.makeText(context, "사진을 불러오지 못했어요 ㅠㅠ", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val photos = remember(data.photos) {
        data.photos.filter { !it.deleted && it.localPath.isNotBlank() }
            .sortedWith(compareByDescending<PhotoRecord> { it.date }.thenByDescending { it.updatedAt })
    }
    val grouped = remember(photos) { photos.groupBy { it.date } }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            PhotoHeader(processing = processing, onPick = { picker.launch("image/*") })
        }
        if (photos.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyCard(message = "아직 사진이 없어요.\n첫 추억을 남겨 보세요 ♡", emoji = "📷")
            }
        }
        grouped.forEach { (dateStr, dayPhotos) ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = formatDateKo(dateStr),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextDark,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
            }
            items(items = dayPhotos, key = { it.id }) { photo ->
                PolaroidCard(
                    photo = photo,
                    onClick = { previewPhoto = photo },
                    onDelete = { deleteTarget = photo }
                )
            }
        }
    }

    pendingFile?.let { file ->
        val size = pendingSize
        PhotoMetaDialog(
            title = "사진 추가 ♥",
            previewFile = file,
            initialDate = LocalDate.now().toString(),
            initialCaption = "",
            initialAuthor = myNickname,
            confirmLabel = "저장",
            onDismiss = {
                try {
                    file.delete()
                } catch (_: Exception) {
                }
                pendingFile = null
                pendingSize = null
            },
            onConfirm = { date, caption, author ->
                val photoId = UUID.randomUUID().toString()
                val dir = File(context.filesDir, DiaryRepository.PHOTOS_DIR)
                if (!dir.exists()) dir.mkdirs()
                val finalFile = File(dir, "$photoId.jpg")
                val moved = file.renameTo(finalFile)
                if (!moved) {
                    try {
                        file.copyTo(finalFile, overwrite = true)
                        file.delete()
                    } catch (_: Exception) {
                    }
                }
                repo.addPhoto(
                    PhotoRecord(
                        id = photoId,
                        date = date,
                        caption = caption,
                        author = author,
                        localPath = finalFile.name,
                        width = size?.first ?: 0,
                        height = size?.second ?: 0
                    )
                )
                pendingFile = null
                pendingSize = null
            }
        )
    }

    editingPhoto?.let { photo ->
        PhotoMetaDialog(
            title = "사진 정보 수정 ♥",
            previewFile = null,
            initialDate = photo.date,
            initialCaption = photo.caption,
            initialAuthor = photo.author,
            confirmLabel = "저장",
            onDismiss = { editingPhoto = null },
            onConfirm = { date, caption, author ->
                repo.updatePhotoCaption(photo, date, caption, author)
            }
        )
    }

    previewPhoto?.let { photo ->
        val file = remember(photo.localPath) { DiaryRepository.photoFile(context, photo.localPath) }
        Dialog(
            onDismissRequest = { previewPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xF7FFF9F5)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = { previewPhoto = null }) {
                            Icon(imageVector = Icons.Filled.Close, contentDescription = "닫기", tint = RoseAccent)
                        }
                    }
                    AsyncImage(
                        model = file,
                        contentDescription = photo.caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(CardWhite)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = formatDateKo(photo.date), fontSize = 12.sp, color = TextSoft)
                    if (photo.caption.isNotBlank()) {
                        Text(
                            text = photo.caption,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AuthorBadge(author = photo.author)
                        Spacer(modifier = Modifier.width(10.dp))
                        TextButton(onClick = {
                            previewPhoto = null
                            editingPhoto = photo
                        }) {
                            Text(text = "수정", color = RoseAccent, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = {
                            previewPhoto = null
                            deleteTarget = photo
                        }) {
                            Text(text = "삭제", color = DangerRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "사진을 지울까요?",
            message = "이 사진 기록이 삭제되고, 연결된 두 분의 휴대폰에서도 곧 사라져요.",
            onConfirm = {
                repo.deletePhoto(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun PhotoHeader(processing: Boolean, onPick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "공유 사진 기록 ♥", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = RoseAccent)
            Text(text = "사진은 1280px · JPEG 80%로 자동 압축돼요", fontSize = 11.sp, color = TextSoft)
        }
        Button(
            onClick = onPick,
            enabled = !processing,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = RoseAccent,
                contentColor = Color.White,
                disabledContainerColor = PinkSoft,
                disabledContentColor = TextSoft
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = if (processing) "처리 중..." else "사진 추가", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PolaroidCard(photo: PhotoRecord, onClick: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val file = remember(photo.localPath) { DiaryRepository.photoFile(context, photo.localPath) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            AsyncImage(
                model = file,
                contentDescription = photo.caption,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PinkSoft)
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (photo.caption.isNotBlank()) {
                Text(
                    text = photo.caption,
                    fontSize = 12.sp,
                    color = TextDark,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AuthorBadge(author = photo.author)
                Spacer(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "사진 삭제",
                        tint = TextLight,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoMetaDialog(
    title: String,
    previewFile: File?,
    initialDate: String,
    initialCaption: String,
    initialAuthor: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (date: String, caption: String, author: String) -> Unit
) {
    var dateText by remember { mutableStateOf(initialDate) }
    var caption by remember { mutableStateOf(initialCaption) }
    var author by remember { mutableStateOf(initialAuthor) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val saveAction: () -> Unit = {
        val parsed = parseDateOrNull(dateText)
        if (parsed == null) {
            errorMessage = "날짜를 YYYY-MM-DD 형식으로 입력해 주세요 (예: 2026-12-25)"
        } else {
            onConfirm(parsed.toString(), caption.trim(), author)
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogWhite,
        shape = RoundedCornerShape(24.dp),
        title = { Text(text = title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = RoseAccent) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (previewFile != null) {
                    AsyncImage(
                        model = previewFile,
                        contentDescription = "선택한 사진 미리보기",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PinkSoft)
                    )
                }
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("날짜 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("사진 설명 (선택)") },
                    modifier = Modifier.fillMaxWidth().height(88.dp)
                )
                Text(text = "작성자", fontSize = 12.sp, color = TextSoft)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AUTHOR_NAMES.forEach { name ->
                        ChoiceChip(
                            label = "♥ $name",
                            selected = author == name,
                            onClick = { author = name }
                        )
                    }
                }
                if (errorMessage != null) {
                    Text(text = errorMessage ?: "", fontSize = 11.sp, color = DangerRed)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = saveAction) {
                Text(text = confirmLabel, color = RoseAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "취소", color = TextSoft)
            }
        }
    )
}
