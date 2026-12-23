package com.chohrhaen.diary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chohrhaen.diary.BuildConfig
import com.chohrhaen.diary.data.SettingsStore
import com.chohrhaen.diary.ui.theme.CardWhite
import com.chohrhaen.diary.ui.theme.CreamBg
import com.chohrhaen.diary.ui.theme.DangerRed
import com.chohrhaen.diary.ui.theme.PinkSoft
import com.chohrhaen.diary.ui.theme.RoseAccent
import com.chohrhaen.diary.ui.theme.TextDark
import com.chohrhaen.diary.ui.theme.TextSoft
import java.security.MessageDigest

/**
 * v1.5.0: One-time first-launch setup PIN gate (Android).
 * Only shown when the app was freshly installed AND BuildConfig.APP_SETUP_PIN_HASH is present.
 * After the first successful entry the flag is stored permanently ("setup_pin_verified"),
 * so every later launch opens straight into the diary with no password prompt.
 */
@Composable
fun SetupPinGateScreen(
    onVerified: () -> Unit
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submit() {
        val expected = BuildConfig.APP_SETUP_PIN_HASH.trim().lowercase()
        if (expected.isBlank()) {
            onVerified()
            return
        }
        if (sha256Hex(input.trim()) == expected) {
            errorMessage = null
            val store = SettingsStore(context)
            store.setSetupPinVerified(true)
            store.prefillFromBuildConfigIfEmpty()
            onVerified()
        } else {
            errorMessage = "비밀번호가 맞지 않아요"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF3F7), CreamBg, Color(0xFFF3EEFF)))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(PinkSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "🔒", fontSize = 34.sp)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = "초르핸일기장♥", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = RoseAccent)
            Text(
                text = "첫 실행 비밀번호 확인",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark,
                modifier = Modifier.padding(top = 2.dp)
            )
            Text(
                text = "처음 한 번만 입력하면 돼요 ♥\n다음부터는 바로 열려요",
                fontSize = 12.sp,
                color = TextSoft,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = {
                            input = it
                            errorMessage = null
                        },
                        label = { Text("비밀번호") },
                        singleLine = true,
                        visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        trailingIcon = {
                            TextButton(
                                onClick = { showPin = !showPin },
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                Text(
                                    text = if (showPin) "숨기기" else "보기",
                                    fontSize = 11.sp,
                                    color = RoseAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage ?: "",
                            fontSize = 12.sp,
                            color = DangerRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = { submit() },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseAccent, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text(text = "열기 ♥", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(
                text = "우리 둘만의 일기장이에요 ♡",
                fontSize = 11.sp,
                color = TextSoft,
                modifier = Modifier.padding(top = 14.dp)
            )
        }
    }
}

private fun sha256Hex(text: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}
