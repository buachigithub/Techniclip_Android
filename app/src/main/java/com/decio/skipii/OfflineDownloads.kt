package com.decio.skipii

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

/**
 * Local offline video storage & playback cache.
 *
 * Downloads the video's direct MP4 file + thumbnail into `filesDir/offline_videos/`
 * and persists metadata in `index.json`. `PlaybackService` checks [localFile] before
 * hitting the network, and `StreamCache` falls back to [cachedRecord] when offline.
 */
@Immutable
data class OfflineVideoEntry(
    val id: String,
    val title: String,
    val channel: String,
    val channelUrl: String?,
    val durationSec: Long,
    val views: Long,
    val uploaded: String?,
    val isR18: Boolean,
    val sizeBytes: Long,
    val downloadedAt: Long,
) {
    fun toVideoItem(dir: File?): VideoItem {
        val localThumb = dir?.let { File(it, "$id.jpg") }?.takeIf { it.exists() }
        return VideoItem(
            id = id,
            title = title,
            channel = channel,
            channelUrl = channelUrl,
            thumbnail = localThumb?.let { Uri.fromFile(it).toString() } ?: "${TekuZone.BASE_URL}/thumbnails/$id.jpg",
            avatar = null,
            durationSec = durationSec,
            views = views,
            uploaded = uploaded,
            isR18 = isR18,
        )
    }
}

object OfflineDownloads {
    private var rootDir: File? = null
    private val pool = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Completed offline entries, newest first. Observed directly by Compose. */
    val entries = mutableStateListOf<OfflineVideoEntry>()

    /** Active download progress (0f..1f) keyed by video id. */
    val progress = mutableStateMapOf<String, Float>()

    fun init(context: Context) {
        val dir = File(context.filesDir, "offline_videos").apply { mkdirs() }
        rootDir = dir
        loadIndex(dir)
    }

    fun isDownloaded(videoId: String): Boolean =
        entries.any { it.id == videoId } && localFile(videoId)?.exists() == true

    fun isDownloading(videoId: String): Boolean = progress.containsKey(videoId)

    fun localFile(videoId: String): File? {
        val dir = rootDir ?: return null
        val f = File(dir, "$videoId.mp4")
        return if (f.exists() && f.length() > 0L) f else null
    }

    fun videoItems(): List<VideoItem> {
        val dir = rootDir
        return entries.filter { localFile(it.id) != null }.map { it.toVideoItem(dir) }
    }

    /** Offline fallback [TekuVideoRecord] so playback & details work with zero network. */
    fun cachedRecord(videoId: String): TekuVideoRecord? {
        val file = localFile(videoId) ?: return null
        val entry = entries.firstOrNull { it.id == videoId } ?: return null
        val item = entry.toVideoItem(rootDir)
        val uriStr = Uri.fromFile(file).toString()
        val details = VideoDetails(
            item = item,
            description = "オフライン保存済みの動画（${formatBytes(entry.sizeBytes)}）",
            likes = 0L,
            subscribers = -1L,
            related = emptyList(),
            playable = true,
            quality = "オフライン",
            qualities = emptyList(),
            streamUrl = uriStr,
            isHls = false,
        )
        return TekuVideoRecord(
            id = entry.id,
            name = entry.title,
            uploaderName = entry.channel,
            uploaderUsername = TekuZone.usernameFromUrl(entry.channelUrl) ?: entry.channel,
            duration = entry.durationSec,
            streamUrl = uriStr,
            directFileUrl = uriStr,
            isHls = false,
            details = details,
            comments = emptyList(),
            subscribed = null,
        )
    }

    fun enqueue(video: VideoItem, onStatus: (String) -> Unit = {}) {
        val dir = rootDir ?: return
        if (isDownloaded(video.id)) {
            onStatus("すでにオフライン保存済みです")
            return
        }
        if (progress.containsKey(video.id)) {
            onStatus("ダウンロード中です")
            return
        }
        progress[video.id] = 0f
        onStatus("オフライン保存を開始しました")
        pool.execute {
            val tmpFile = File(dir, "${video.id}.mp4.part")
            val finalFile = File(dir, "${video.id}.mp4")
            try {
                // Resolve direct MP4 URL from StreamCache or fallback to /uploads/{id}.mp4
                val record = StreamCache.get(video.id) ?: runCatching { StreamCache.getOrLoad(video.id) }.getOrNull()
                val downloadUrl = record?.directFileUrl?.takeIf { it.isNotBlank() }
                    ?: record?.streamUrl?.takeIf { it.isNotBlank() && !it.endsWith(".m3u8", ignoreCase = true) }
                    ?: "${TekuZone.BASE_URL}/uploads/${video.id}.mp4"

                val req = Request.Builder().url(downloadUrl).get().build()
                Net.client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) throw IllegalStateException("HTTP ${res.code}")
                    val body = res.body ?: throw IllegalStateException("Empty body")
                    val total = body.contentLength()
                    var copied = 0L
                    var lastReport = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read < 0) break
                                output.write(buf, 0, read)
                                copied += read
                                val now = System.currentTimeMillis()
                                if (total > 0L && now - lastReport >= 150L) {
                                    lastReport = now
                                    val frac = (copied.toFloat() / total.toFloat()).coerceIn(0f, 0.99f)
                                    mainHandler.post { progress[video.id] = frac }
                                }
                            }
                        }
                    }
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tmpFile.renameTo(finalFile)) {
                    tmpFile.copyTo(finalFile, overwrite = true)
                    tmpFile.delete()
                }

                // Best-effort thumbnail download for offline display
                val thumbUrl = video.thumbnail ?: "${TekuZone.BASE_URL}/thumbnails/${video.id}.jpg"
                runCatching {
                    val tReq = Request.Builder().url(thumbUrl).get().build()
                    Net.client.newCall(tReq).execute().use { tRes ->
                        if (tRes.isSuccessful) {
                            tRes.body?.bytes()?.let { bytes ->
                                File(dir, "${video.id}.jpg").writeBytes(bytes)
                            }
                        }
                    }
                }

                val entry = OfflineVideoEntry(
                    id = video.id,
                    title = record?.name?.ifBlank { video.title } ?: video.title,
                    channel = record?.uploaderName?.ifBlank { video.channel } ?: video.channel,
                    channelUrl = video.channelUrl,
                    durationSec = record?.duration?.takeIf { it > 0 } ?: video.durationSec,
                    views = video.views,
                    uploaded = video.uploaded,
                    isR18 = video.isR18 || (record?.details?.item?.isR18 == true),
                    sizeBytes = finalFile.length(),
                    downloadedAt = System.currentTimeMillis(),
                )
                mainHandler.post {
                    progress.remove(video.id)
                    entries.removeAll { it.id == video.id }
                    entries.add(0, entry)
                    saveIndex(dir)
                    onStatus("オフライン保存が完了しました（${formatBytes(entry.sizeBytes)}）")
                }
            } catch (e: Throwable) {
                tmpFile.delete()
                mainHandler.post {
                    progress.remove(video.id)
                    onStatus("オフライン保存に失敗しました: ${e.message.orEmpty()}")
                }
            }
        }
    }

    fun remove(videoId: String) {
        val dir = rootDir ?: return
        entries.removeAll { it.id == videoId }
        saveIndex(dir)
        pool.execute {
            runCatching { File(dir, "$videoId.mp4").delete() }
            runCatching { File(dir, "$videoId.mp4.part").delete() }
            runCatching { File(dir, "$videoId.jpg").delete() }
        }
    }

    private fun loadIndex(dir: File) {
        val idx = File(dir, "index.json")
        if (!idx.exists()) return
        runCatching {
            val arr = JSONArray(idx.readText())
            val loaded = ArrayList<OfflineVideoEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").ifBlank { continue }
                if (!File(dir, "$id.mp4").exists()) continue
                loaded += OfflineVideoEntry(
                    id = id,
                    title = o.optString("title", "無題の動画"),
                    channel = o.optString("channel", ""),
                    channelUrl = o.optString("channelUrl").ifBlank { null },
                    durationSec = o.optLong("durationSec", 0L),
                    views = o.optLong("views", 0L),
                    uploaded = o.optString("uploaded").ifBlank { null },
                    isR18 = o.optBoolean("isR18", false),
                    sizeBytes = o.optLong("sizeBytes", File(dir, "$id.mp4").length()),
                    downloadedAt = o.optLong("downloadedAt", 0L),
                )
            }
            entries.clear()
            entries.addAll(loaded)
        }
    }

    private fun saveIndex(dir: File) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("title", e.title)
                    .put("channel", e.channel)
                    .put("channelUrl", e.channelUrl ?: "")
                    .put("durationSec", e.durationSec)
                    .put("views", e.views)
                    .put("uploaded", e.uploaded ?: "")
                    .put("isR18", e.isR18)
                    .put("sizeBytes", e.sizeBytes)
                    .put("downloadedAt", e.downloadedAt)
            )
        }
        runCatching { File(dir, "index.json").writeText(arr.toString()) }
    }

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}
