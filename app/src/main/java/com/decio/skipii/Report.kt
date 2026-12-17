package com.decio.skipii

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

enum class ReportTargetType(val apiValue: String, val label: String) {
    Video("video", "動画"),
    Comment("comment", "コメント"),
}

enum class ReportReason(val apiValue: String, val label: String) {
    Inappropriate("inappropriate_content", "不適切なコンテンツ"),
    Copyright("copyright_violation", "著作権侵害"),
    Spam("spam", "スパム"),
    Harassment("harassment", "嫌がらせ"),
    Misinformation("misinformation", "誤情報"),
    Other("other", "その他"),
}

data class ReportTarget(
    val type: ReportTargetType,
    val targetId: String,
    val title: String,
)

object ReportState {
    var target by mutableStateOf<ReportTarget?>(null)
        private set

    fun open(t: ReportTarget) {
        target = t
    }

    fun close() {
        target = null
    }
}

object ReportApi {
    suspend fun submit(
        target: ReportTarget,
        reason: ReportReason,
        description: String,
    ): String = withContext(Dispatchers.IO) {
        if (!Account.signedIn) throw NotSignedInException()
        val form = FormBody.Builder()
            .add("report_type", target.type.apiValue)
            .add("target_id", target.targetId)
            .add("reason", reason.apiValue)
            .add("description", description.trim())
            .build()
        val req = Request.Builder()
            .url("${TekuZone.BASE_URL}/api/report")
            .post(form)
            .build()
        Net.client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val obj = runCatching { JSONObject(raw) }.getOrNull()
            if (!res.isSuccessful) {
                val detail = obj?.optString("detail").orEmpty().ifBlank { "HTTP ${res.code}" }
                throw IOException(detail)
            }
            obj?.optString("message").orEmpty().ifBlank { "通報を受け付けました" }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportSheet(onMessage: (String) -> Unit) {
    val target = ReportState.target ?: return
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var reason by remember(target) { mutableStateOf(ReportReason.Inappropriate) }
    var description by remember(target) { mutableStateOf("") }
    var submitting by remember(target) { mutableStateOf(false) }
    var error by remember(target) { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!submitting) ReportState.close() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(c.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Flag, null, tint = c.onErrorContainer, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("${target.type.label}を通報", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                    Text(target.title, color = c.onSurfaceVariant, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (!Account.signedIn) {
                Text(
                    "通報を送信するには、てくぞねアカウントでログインしてください。",
                    color = c.error,
                    fontSize = 13.5.sp,
                )
            } else {
                Text("通報理由", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = c.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReportReason.entries.forEach { r ->
                        val selected = reason == r
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(if (selected) c.errorContainer else c.surfaceContainerHigh)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) c.error else c.outlineVariant,
                                    shape = CircleShape,
                                )
                                .pressable(enabled = !submitting) { reason = r }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Text(
                                r.label,
                                color = if (selected) c.onErrorContainer else c.onSurface,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }

                Text("詳細（任意）", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = c.onSurfaceVariant)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surfaceContainerHigh)
                        .padding(14.dp),
                ) {
                    if (description.isEmpty()) {
                        Text("具体的な状況や該当箇所があれば記入してください", color = c.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 13.5.sp)
                    }
                    BasicTextField(
                        value = description,
                        onValueChange = { if (it.length <= 2000) description = it },
                        textStyle = TextStyle(color = c.onSurface, fontSize = 14.sp, lineHeight = 20.sp),
                        cursorBrush = SolidColor(c.primary),
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                error?.let {
                    Text(it, color = c.error, fontSize = 13.sp)
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .pressable(enabled = !submitting) { ReportState.close() }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                    ) {
                        Text("キャンセル", color = c.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(c.error)
                            .pressable(enabled = !submitting) {
                                submitting = true
                                error = null
                                scope.launch {
                                    runCatching { ReportApi.submit(target, reason, description) }
                                        .onSuccess { msg ->
                                            submitting = false
                                            ReportState.close()
                                            onMessage(msg)
                                        }
                                        .onFailure { e ->
                                            submitting = false
                                            error = e.message ?: "通報の送信に失敗しました"
                                        }
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 11.dp),
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(color = c.onError, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Text("通報を送信", color = c.onError, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
