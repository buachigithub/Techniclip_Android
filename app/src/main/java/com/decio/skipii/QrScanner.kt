package com.decio.skipii

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QrCodeScanner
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/**
 * Extensible QR Code preview / execution pipeline for TekuZone.
 *
 * Supports:
 * - Standard Techniclip QR tokens & 8-char short codes (`/api/qr/preview/{code}` -> `/api/qr/scan`),
 *   which covers existing エンカポイント付与 as well as any future server-registered `QR_ACTION_HANDLERS`
 *   (e.g. `event_login`, `event_checkin`, `follow_user`).
 * - Future custom event-login URIs (`tekuzone://event-login?...` or custom client handlers registered
 *   in [customHandlers]).
 */
data class QrPreviewInfo(
    val rawCode: String,
    val status: String,
    val actionType: String,
    val title: String,
    val message: String,
    val rewardText: String,
    val expiresAt: String,
)

data class QrScanOutcome(
    val actionType: String,
    val title: String,
    val message: String,
    val rewardText: String,
    val redirectUrl: String?,
)

fun interface QrCustomHandler {
    /** Return non-null [QrScanOutcome] if this handler claims and executes [rawCode]. */
    suspend fun tryHandle(rawCode: String): QrScanOutcome?
}

object QrScannerState {
    var open by mutableStateOf(false)
        private set
    var pendingCode by mutableStateOf<String?>(null)
        internal set
    var initialError by mutableStateOf<String?>(null)
        internal set

    /** Extension point for future local/event-login QR schemes. */
    val customHandlers = mutableListOf<QrCustomHandler>()

    fun show() {
        pendingCode = null
        initialError = null
        open = true
    }

    fun showWithCode(code: String) {
        val trimmed = code.trim()
        pendingCode = trimmed.ifBlank { null }
        initialError = null
        open = true
    }

    private fun isScanCancelled(e: Exception): Boolean {
        val codeCancelled = e.javaClass.name.contains("MlKitException") &&
            runCatching { e.javaClass.getMethod("getErrorCode").invoke(e) == 201 }.getOrDefault(false)
        if (codeCancelled) return true
        val msg = e.message.orEmpty()
        return msg.contains("cancel", ignoreCase = true) ||
            msg.contains("failed to scan code", ignoreCase = true)
    }

    /** Launch the native Play Services QR camera scanner immediately without an intermediate sheet. */
    fun startScan(context: Context) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(context, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue?.trim().orEmpty()
                if (raw.isNotEmpty()) {
                    showWithCode(raw)
                }
            }
            .addOnCanceledListener {
                // User backed out of the camera scanner; close silently.
            }
            .addOnFailureListener { e ->
                if (isScanCancelled(e)) return@addOnFailureListener
                initialError = "カメラを起動できませんでした: ${e.message.orEmpty()}"
                pendingCode = null
                open = true
            }
    }

    fun dismiss() {
        open = false
        pendingCode = null
        initialError = null
    }
}

object QrApi {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun preview(rawCode: String): QrPreviewInfo = withContext(Dispatchers.IO) {
        val code = rawCode.trim()
        val encoded = URLEncoder.encode(code, "UTF-8")
        val req = Request.Builder()
            .url("${TekuZone.BASE_URL}/api/qr/preview/$encoded")
            .get()
            .build()
        Net.client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val o = runCatching { JSONObject(raw) }.getOrNull()
            if (!res.isSuccessful) {
                throw IOException(o?.optString("detail").orEmpty().ifBlank { "HTTP ${res.code}" })
            }
            QrPreviewInfo(
                rawCode = code,
                status = o?.optString("status").orEmpty(),
                actionType = o?.optString("action_type").orEmpty(),
                title = o?.optString("title").orEmpty().ifBlank { "てくぞね QR アクション" },
                message = o?.optString("message").orEmpty(),
                rewardText = o?.optString("reward_text").orEmpty(),
                expiresAt = o?.optString("expires_at").orEmpty(),
            )
        }
    }

    suspend fun scanAndExecute(rawCode: String): QrScanOutcome = withContext(Dispatchers.IO) {
        val code = rawCode.trim()
        for (handler in QrScannerState.customHandlers) {
            handler.tryHandle(code)?.let { return@withContext it }
        }
        if (!Account.signedIn) throw NotSignedInException()
        val payload = JSONObject().put("code", code).toString().toRequestBody(jsonMedia)
        val req = Request.Builder()
            .url("${TekuZone.BASE_URL}/api/qr/scan")
            .post(payload)
            .build()
        Net.client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            val o = runCatching { JSONObject(raw) }.getOrNull()
            if (!res.isSuccessful) {
                throw IOException(o?.optString("detail").orEmpty().ifBlank { "HTTP ${res.code}" })
            }
            val resultObj = o?.optJSONObject("result")
            QrScanOutcome(
                actionType = o?.optString("action_type").orEmpty(),
                title = o?.optString("title").orEmpty().ifBlank { "QRコードを読み取りました" },
                message = o?.optString("message").orEmpty().ifBlank { resultObj?.optString("message").orEmpty() },
                rewardText = o?.optString("reward_text").orEmpty(),
                redirectUrl = resultObj?.optString("redirect_url")?.ifBlank { null }
                    ?: o?.optString("redirect_url")?.ifBlank { null },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrScannerSheet(onMessage: (String) -> Unit) {
    if (!QrScannerState.open) return
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var manualCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<QrPreviewInfo?>(null) }
    var outcome by remember { mutableStateOf<QrScanOutcome?>(null) }

    fun loadPreview(code: String) {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return
        busy = true
        error = null
        outcome = null
        scope.launch {
            runCatching { QrApi.preview(trimmed) }
                .onSuccess {
                    preview = it
                    busy = false
                }
                .onFailure { e ->
                    preview = null
                    busy = false
                    error = e.message ?: "QRコードの確認に失敗しました"
                }
        }
    }

    androidx.compose.runtime.LaunchedEffect(QrScannerState.pendingCode) {
        val incoming = QrScannerState.pendingCode ?: return@LaunchedEffect
        QrScannerState.pendingCode = null
        manualCode = incoming
        loadPreview(incoming)
    }

    androidx.compose.runtime.LaunchedEffect(QrScannerState.initialError) {
        val msg = QrScannerState.initialError ?: return@LaunchedEffect
        QrScannerState.initialError = null
        error = msg
    }

    fun executeScan(code: String) {
        busy = true
        error = null
        scope.launch {
            runCatching { QrApi.scanAndExecute(code) }
                .onSuccess { res ->
                    busy = false
                    preview = null
                    outcome = res
                    onMessage(res.rewardText.ifBlank { res.title })
                    res.redirectUrl?.let { url ->
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }
                }
                .onFailure { e ->
                    busy = false
                    error = e.message ?: "QRアクションの実行に失敗しました"
                }
        }
    }

    fun launchCameraScanner() {
        error = null
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue?.trim().orEmpty()
                if (raw.isNotEmpty()) {
                    manualCode = raw
                    loadPreview(raw)
                }
            }
            .addOnCanceledListener {
                // User backed out of the camera scanner; keep sheet without error.
            }
            .addOnFailureListener { e ->
                val msg = e.message.orEmpty()
                val cancelled = (e.javaClass.name.contains("MlKitException") &&
                    runCatching { e.javaClass.getMethod("getErrorCode").invoke(e) == 201 }.getOrDefault(false)) ||
                    msg.contains("cancel", ignoreCase = true) ||
                    msg.contains("failed to scan code", ignoreCase = true)
                if (cancelled) return@addOnFailureListener
                error = "カメラQRスキャナーを起動できませんでした（下の入力欄からコードを手入力できます）: $msg"
            }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!busy) QrScannerState.dismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!Account.signedIn) {
                Text(
                    "ログインが必要です。",
                    color = c.error,
                    fontSize = 13.5.sp,
                )
            }

            if (busy) {
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = c.primary, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
                }
            }

            error?.let {
                Text(it, color = c.error, fontSize = 13.sp)
            }

            preview?.let { p ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.surfaceContainerHigh)
                        .border(1.dp, c.outlineVariant, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(p.title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    if (p.rewardText.isNotBlank()) {
                        Text(p.rewardText, color = c.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    if (p.message.isNotBlank()) {
                        Text(p.message, color = c.onSurfaceVariant, fontSize = 13.sp)
                    }
                    val active = p.status == "active"
                    if (!active) {
                        Text("ステータス: ${p.status}（使用不可）", color = c.error, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(c.primary)
                                .pressable(enabled = !busy && Account.signedIn) { executeScan(p.rawCode) }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val actionLabel = when (p.actionType) {
                                "event_login" -> "このイベントにログインする"
                                else -> "実行 / 受け取る"
                            }
                            Text(actionLabel, color = c.onPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                    }
                }
            }

            outcome?.let { res ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.primaryContainer)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = c.onPrimaryContainer, modifier = Modifier.size(28.dp))
                    Column(Modifier.weight(1f)) {
                        Text(res.title, color = c.onPrimaryContainer, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        if (res.rewardText.isNotBlank()) {
                            Text(res.rewardText, color = c.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                        if (res.message.isNotBlank()) {
                            Text(res.message, color = c.onPrimaryContainer.copy(alpha = 0.85f), fontSize = 12.5.sp)
                        }
                    }
                }
            }

            // Compact rescan + manual short-code fallback row
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surfaceContainerHigh)
                        .pressable(enabled = !busy) { launchCameraScanner() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = "カメラで再スキャン", tint = c.onSurface, modifier = Modifier.size(20.dp))
                }
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surfaceContainerHigh)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (manualCode.isEmpty()) {
                        Text("コード手入力", color = c.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 13.5.sp)
                    }
                    BasicTextField(
                        value = manualCode,
                        onValueChange = { manualCode = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        cursorBrush = SolidColor(c.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { loadPreview(manualCode) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.secondaryContainer)
                        .pressable(enabled = !busy && manualCode.isNotBlank()) { loadPreview(manualCode) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text("確認", color = c.onSecondaryContainer, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }
    }
}
