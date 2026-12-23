package com.chohrhaen.diary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chohrhaen.diary.data.AUTHOR_NAMES
import com.chohrhaen.diary.data.CheckItem
import com.chohrhaen.diary.data.DiaryRepository
import com.chohrhaen.diary.data.MemoNote
import com.chohrhaen.diary.data.SettingsStore
import com.chohrhaen.diary.data.isDday
import com.chohrhaen.diary.ui.theme.CardWhite
import com.chohrhaen.diary.ui.theme.DangerRed
import com.chohrhaen.diary.ui.theme.DialogWhite
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextDark
import com.chohrhaen.diary.ui.theme.TextLight
import com.chohrhaen.diary.ui.theme.TextSoft
import java.util.UUID

@Composable
fun MemoScreen(
    repo: DiaryRepository,
    modifier: Modifier = Modifier,
    onOpenMiniPhotos: () -> Unit = {}
) {
    val data by repo.data.collectAsState()
    val context = LocalContext.current
    val myNickname = remember { SettingsStore(context).load().myNickname }
    val miniSlots = rememberMiniPhotoDisplay(context, data)
    var showEditor by remember { mutableStateOf(false) }
    var editingMemo by remember { mutableStateOf<MemoNote?>(null) }
    var deleteTarget by remember { mutableStateOf<MemoNote?>(null) }

    val memos = remember(data.memos) {
        // v1.3.0: D-Day records are stored in memos with title "__DDAY__" (hidden from the Notes tab)
        data.memos.filter { !it.deleted && !it.isDday() }
            .sortedWith(compareByDescending<MemoNote> { it.pinned }.thenByDescending { it.updatedAt })
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // v1.4.0: 메모장 헤더의 살짝 기울어진 미니 커플 폴라로이드 스티커 ♥
                    // 설정에서 숨김으로 바꿀 수 있어요
                    val memoMini = miniSlots.getOrNull(0)
                    if (memoMini != null && memoMini.visible) {
                        MiniPolaroidSticker(
                            file = memoMini.file,
                            size = 24.dp,
                            rotation = -7f,
                            seed = 0,
                            modifier = Modifier.padding(end = 8.dp),
                            onClick = onOpenMiniPhotos
                        )
                    }
                    Text(text = "공유 메모장 ♥", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = RoseAccent)
                }
                Text(text = "우리 둘의 메모와 체크리스트", fontSize = 12.sp, color = TextSoft)
            }
            Button(
                onClick = {
                    editingMemo = null
                    showEditor = true
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = RoseAccent, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "새 메모", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (memos.isEmpty()) {
            EmptyCard(message = "아직 메모가 없어요.\n첫 메모를 남겨 보세요 ♡")
        }

        memos.forEach { memo ->
            MemoCard(
                memo = memo,
                onToggleItem = { itemId -> repo.toggleCheckItem(memo.id, itemId) },
                onTogglePin = { repo.toggleMemoPin(memo.id) },
                onEdit = {
                    editingMemo = memo
                    showEditor = true
                },
                onDelete = { deleteTarget = memo }
            )
        }
        Spacer(modifier = Modifier.height(28.dp))
    }

    if (showEditor) {
        MemoEditorDialog(
            initial = editingMemo,
            myNickname = myNickname,
            onDismiss = { showEditor = false },
            onSave = { memo -> repo.saveMemo(originalId = editingMemo?.id, memo = memo) }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "메모를 지울까요?",
            message = "‘${target.title.ifBlank { "제목 없는 메모" }}’ 메모가 삭제되고, 연결된 두 분의 휴대폰에서도 곧 사라져요.",
            onConfirm = {
                repo.deleteMemo(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun MemoCard(
    memo: MemoNote,
    onToggleItem: (String) -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (memo.pinned) Color(0xFFFFF6F8) else CardWhite
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (memo.pinned) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "고정됨",
                        tint = RoseAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = memo.title.ifBlank { "제목 없는 메모" },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextDark,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (memo.checklistMode) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFE7F5ED))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "☑ 체크리스트",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4E9B6F)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                }
                if (memo.isSample) {
                    SampleBadge()
                    Spacer(modifier = Modifier.width(5.dp))
                }
                AuthorBadge(author = memo.author)
                Spacer(modifier = Modifier.weight(1f))
                val stamp = formatTimestamp(memo.updatedAt)
                if (stamp.isNotBlank()) {
                    Text(text = stamp, fontSize = 10.sp, color = TextLight)
                }
            }
            if (memo.body.isNotBlank()) {
                Text(
                    text = memo.body,
                    fontSize = 13.sp,
                    color = TextDark,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            if (memo.checklistMode && memo.items.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    memo.items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleItem(item.id) }
                                .padding(vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.checked,
                                onCheckedChange = { onToggleItem(item.id) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = RoseAccent,
                                    uncheckedColor = Color(0xFFD9C6CD)
                                )
                            )
                            Text(
                                text = item.text,
                                fontSize = 13.sp,
                                color = if (item.checked) TextLight else TextDark,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onTogglePin, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(
                        text = if (memo.pinned) "고정 해제" else "고정",
                        fontSize = 12.sp,
                        color = RoseAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(text = "수정", fontSize = 12.sp, color = RoseAccent, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                    Text(text = "삭제", fontSize = 12.sp, color = DangerRed, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MemoEditorDialog(
    initial: MemoNote?,
    myNickname: String,
    onDismiss: () -> Unit,
    onSave: (MemoNote) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var checklistMode by remember { mutableStateOf(initial?.checklistMode ?: false) }
    var items by remember { mutableStateOf(initial?.items ?: emptyList()) }
    var pinned by remember { mutableStateOf(initial?.pinned ?: false) }
    var author by remember { mutableStateOf(initial?.author ?: myNickname) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val saveAction: () -> Unit = {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) {
            errorMessage = "제목을 입력해 주세요 ♡"
        } else {
            val cleanedItems = if (checklistMode) {
                items.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }
            } else {
                emptyList()
            }
            val saved = MemoNote(
                id = initial?.id ?: UUID.randomUUID().toString(),
                title = trimmedTitle,
                body = body.trim(),
                items = cleanedItems,
                checklistMode = checklistMode,
                pinned = pinned,
                author = author
            )
            onSave(saved)
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogWhite,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (initial == null) "새 메모 ♥" else "메모 수정 ♥",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = RoseAccent
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("제목") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("내용 (선택)") },
                    modifier = Modifier.fillMaxWidth().height(100.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "☑ 체크리스트 모드",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = checklistMode,
                        onCheckedChange = { checked ->
                            checklistMode = checked
                            if (checked && items.isEmpty()) items = listOf(CheckItem(text = ""))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = RoseAccent
                        )
                    )
                }
                if (checklistMode) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items.forEachIndexed { index, item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = item.checked,
                                    onCheckedChange = { isChecked ->
                                        items = items.toMutableList().also { list ->
                                            list[index] = item.copy(checked = isChecked)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = RoseAccent,
                                        uncheckedColor = Color(0xFFD9C6CD)
                                    )
                                )
                                OutlinedTextField(
                                    value = item.text,
                                    onValueChange = { newText ->
                                        items = items.toMutableList().also { list ->
                                            list[index] = item.copy(text = newText)
                                        }
                                    },
                                    placeholder = { Text("항목") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    items = items.filterIndexed { i, _ -> i != index }
                                }) {
                                    Icon(imageVector = Icons.Filled.Close, contentDescription = "항목 삭제", tint = TextLight)
                                }
                            }
                        }
                        TextButton(onClick = { items = items + CheckItem(text = "") }) {
                            Text(text = "+ 항목 추가", color = RoseAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "📌 상단에 고정",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = pinned,
                        onCheckedChange = { pinned = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = RoseAccent
                        )
                    )
                }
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
                    Text(
                        text = errorMessage ?: "",
                        fontSize = 11.sp,
                        color = DangerRed
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = saveAction) {
                Text(text = "저장", color = RoseAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "취소", color = TextSoft)
            }
        }
    )
}
