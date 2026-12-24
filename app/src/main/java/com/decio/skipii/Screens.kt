package com.decio.skipii

import coil.compose.AsyncImage
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.ui.layout.ContentScale

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import android.content.Intent
import android.net.Uri
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.GroupWork
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// ── Home / Subscriptions / Library ─────────────────────────────────────────────
// Signed in, these show the account's real feeds. Signed out, they explain what signing
// in brings rather than showing sample content.

@Composable
fun HomeScreen(
    lib: LibraryData,
    contentPadding: PaddingValues,
    onOpen: (VideoItem) -> Unit,
    onSearch: () -> Unit,
    onSignIn: () -> Unit,
    onAccount: () -> Unit,
    scrollToTop: Int = 0,
    /** Wide windows (Rail 3): Shorts as one compact card in the grid, never a shelf. */
    shortsCard: (@Composable (Modifier) -> Unit)? = null,
) {
    val signedIn = Account.signedIn
    val context = LocalContext.current
    var collabStatus by remember { mutableStateOf("active") }
    var collabs by remember { mutableStateOf<List<CollaborationEvent>>(emptyList()) }
    var collabsLoading by remember { mutableStateOf(false) }
    var selectedCollab by remember { mutableStateOf<CollaborationEvent?>(null) }
    LaunchedEffect(signedIn) { lib.home.ensureLoaded() }
    LaunchedEffect(collabStatus) {
        collabsLoading = true
        runCatching { InnerTube.collaborations(collabStatus) }
            .onSuccess { collabs = it }
        collabsLoading = false
    }
    CollapsingHeaderLayout(
        resetKey = scrollToTop to lib.home.generation,
        header = { ScreenHeader(title = stringResource(R.string.app_name), brandMark = true) { AccountAction(onAccount) } },
    ) { top ->
        val home = lib.home
        FeedList(home, contentPadding.withTop(top), onOpen, header = {
            item(key = "chips") { if (home.chips.isNotEmpty()) HomeChips(home.chips, home.chip, home::selectChip) }
            if ((collabs.isNotEmpty() || collabStatus != "active") && home.chip == null) {
                item(key = "collabs") {
                    ActiveCollaborationsSection(
                        collabs = collabs,
                        status = collabStatus,
                        loading = collabsLoading,
                        onStatusChange = { collabStatus = it },
                        onSelect = { selectedCollab = it },
                        onOpenBrowserCreate = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("${TekuZone.BASE_URL}/collaborations/new"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                    )
                }
            }
            val chosen = home.chip
            val plain = home.chips.firstOrNull { it.token == null }
            if (chosen != null && home.loadedEmpty) item(key = "chipEmpty") {
                EmptyState(
                    icon = Icons.Rounded.VideoLibrary,
                    title = stringResource(R.string.ui_chip_empty_title),
                    body = stringResource(R.string.ui_chip_empty_body, chosen.title),
                    action = plain?.let { { PillButton(it.title, { home.selectChip(it) }) } },
                )
            }
        }, scrollToTop = scrollToTop, indicatorTop = top, gridExtra = shortsCard)
    }
    selectedCollab?.let { collab ->
        CollaborationDetailSheet(
            collab = collab,
            onDismiss = { selectedCollab = null },
            onOpenInBrowser = {
                selectedCollab = null
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("${TekuZone.BASE_URL}/collaborations/${collab.id}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            },
        )
    }
}

@Composable
private fun ActiveCollaborationsSection(
    collabs: List<CollaborationEvent>,
    status: String,
    loading: Boolean,
    onStatusChange: (String) -> Unit,
    onSelect: (CollaborationEvent) -> Unit,
    onOpenBrowserCreate: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val statusLabels = listOf("active" to "開催中", "finished" to "終了済み", "all" to "すべて")
    val sectionHeading = when (status) {
        "finished" -> "終了済みの合作"
        "all" -> "合作イベント"
        else -> "開催中の合作"
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.GroupWork, null, tint = c.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                sectionHeading,
                fontFamily = RoundedHeavy,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f),
            )
            Row(
                Modifier
                    .pressable(onClick = onOpenBrowserCreate)
                    .clip(CircleShape)
                    .background(c.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("作成・編集", color = c.primary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(3.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = c.primary, modifier = Modifier.size(13.dp))
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            statusLabels.forEach { (key, label) ->
                val selected = status == key
                Box(
                    Modifier
                        .pressable(pressedScale = 0.96f) { if (!selected) onStatusChange(key) }
                        .clip(CircleShape)
                        .background(if (selected) c.primaryContainer else c.surfaceContainerHigh)
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    Text(
                        label,
                        color = if (selected) c.onPrimaryContainer else c.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    )
                }
            }
            if (loading) {
                Spacer(Modifier.width(4.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = c.primary,
                )
            }
        }
        if (collabs.isEmpty() && !loading) {
            Text(
                "該当する合作イベントはありません",
                color = c.onSurfaceVariant,
                fontSize = 12.5.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(collabs, key = { it.id }) { collab ->
                    val organizerText = collab.organizerName.ifBlank {
                        collab.organizerTwitter.removePrefix("@").takeIf { it.isNotBlank() }?.let { "@$it" } ?: ""
                    }
                    Box(
                        Modifier
                            .width(252.dp)
                            .heightIn(min = 104.dp)
                            .pressable(pressedScale = 0.97f) { onSelect(collab) }
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.surfaceContainerLow),
                    ) {
                        if (!collab.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = collab.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .matchParentSize()
                                    .graphicsLayer { alpha = 0.42f },
                            )
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            0f to c.surfaceContainerLow,
                                            0.46f to c.surfaceContainerLow.copy(alpha = 0.88f),
                                            1f to c.surfaceContainerLow.copy(alpha = 0.25f),
                                        ),
                                    ),
                            )
                        }
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text(
                                collab.title,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "締切: ${collab.endDate.ifBlank { "未定" }}",
                                    color = c.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                if (collab.allowSubmission) {
                                    Text(
                                        "提出可",
                                        color = c.onSecondaryContainer,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(c.secondaryContainer)
                                            .padding(horizontal = 7.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            if (organizerText.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "主催: $organizerText",
                                    color = c.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else if (collab.materialsInfo.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    collab.materialsInfo.replace("\r\n", " ").replace("\n", " "),
                                    color = c.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CollaborationDetailSheet(
    collab: CollaborationEvent,
    onDismiss: () -> Unit,
    onOpenInBrowser: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            if (!collab.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = collab.thumbnailUrl,
                    contentDescription = collab.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.surfaceContainerHigh),
                )
                Spacer(Modifier.height(14.dp))
            }
            Text(
                collab.title,
                fontFamily = RoundedHeavy,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 21.sp,
            )
            Spacer(Modifier.height(8.dp))
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.primaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        "締切: ${collab.endDate.ifBlank { "未定" }}",
                        color = c.onPrimaryContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (collab.signupRequired) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.tertiaryContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "事前意思表示が必要",
                            color = c.onTertiaryContainer,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (collab.allowSubmission) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.secondaryContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "サイト提出対応",
                            color = c.onSecondaryContainer,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (collab.organizerName.isNotBlank() || collab.organizerTwitter.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (collab.organizerName.isNotBlank()) {
                        Text(
                            "主催: ${collab.organizerName}",
                            color = c.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    val tw = collab.organizerTwitter.removePrefix("@").trim()
                    if (tw.isNotBlank()) {
                        Text(
                            "@$tw",
                            color = c.primary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .pressable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://x.com/$tw"))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                }
                                .clip(CircleShape)
                                .background(c.surfaceContainerHigh)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            if (collab.materialsInfo.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text("使用素材・原曲", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = c.primary)
                Spacer(Modifier.height(4.dp))
                Text(
                    collab.materialsInfo,
                    color = c.onSurface,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                )
            }
            if (collab.description.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text("詳細・ルール", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = c.primary)
                Spacer(Modifier.height(4.dp))
                Text(
                    collab.description,
                    color = c.onSurfaceVariant,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .pressable(onClick = onOpenInBrowser)
                    .clip(CircleShape)
                    .background(c.primary),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = c.onPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("ブラウザで参加・編集する", color = c.onPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun SubscriptionsScreen(
    lib: LibraryData,
    contentPadding: PaddingValues,
    onOpen: (VideoItem) -> Unit,
    onSignIn: () -> Unit,
    onAccount: () -> Unit,
    scrollToTop: Int = 0,
) {
    val signedIn = Account.signedIn
    LaunchedEffect(signedIn) {
        if (signedIn) lib.showSubscriptions()
    }
    CollapsingHeaderLayout(
        resetKey = scrollToTop to lib.subscriptions.generation,
        header = { ScreenHeader(title = stringResource(R.string.ui_subscriptions_title)) { AccountAction(onAccount) } },
    ) { top ->
        if (signedIn) {
            FeedList(lib.subscriptions, contentPadding.withTop(top), onOpen, header = {
                // Always present (empty until loaded) so its arrival never shifts the list; the
                // row kept from last time shows from the first frame (LibraryData).
                item(key = "channels") { if (lib.channels.isNotEmpty()) ChannelRail(lib.channels) }
            }, scrollToTop = scrollToTop, indicatorTop = top)
        } else {
            LazyColumn(contentPadding = contentPadding.withTop(top)) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Subscriptions,
                        title = stringResource(R.string.ui_subscriptions_signed_out_title),
                        body = stringResource(R.string.ui_subscriptions_signed_out_body),
                        action = { PillButton(stringResource(R.string.ui_sign_in_with_google), onSignIn) },
                    )
                }
            }
        }
    }
}

/**
 * Home's category chips as YouTube sent them ("All", "Music", "Gaming"…): plain words in a row
 * that scrolls (Derek picked B "Underline" in docs/design/home-chips.html). The chosen word is
 * primary and heavier, and a short rounded bar springs under it from the last pick. The row
 * fades out at whichever edge has more to scroll to.
 */
@Composable
private fun HomeChips(chips: List<FeedChip>, chosen: FeedChip?, onPick: (FeedChip) -> Unit) {
    val selected = chips.indexOfFirst { chosen?.let { ch -> ch.title == it.title } ?: (it.token == null) }
    UnderlineTabs(chips.map { it.title }, selected, { onPick(chips[it]) }, Modifier.padding(top = 2.dp, bottom = 10.dp))
}

/**
 * Words in a row that scrolls, the [selected] one primary and heavier with a short rounded bar
 * springing under it from the last pick; the row fades out at whichever edge has more to scroll
 * to. Home's categories and a channel's tabs.
 */
@Composable
fun UnderlineTabs(labels: List<String>, selected: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    // Each word's left edge and width in the row, in px (written as they're placed).
    val spots = remember(labels) { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val barLeft = remember { Animatable(0f) }
    val barWidth = remember { Animatable(0f) }
    var barShown by remember { mutableStateOf(false) }
    val target = spots[selected]
    LaunchedEffect(target) {
        val (left, width) = target ?: return@LaunchedEffect
        val w = maxOf(width * ChipBarShare, with(density) { ChipBarMin.toPx() })
        val l = left + (width - w) / 2
        if (!barShown || reduced) {
            barLeft.snapTo(l); barWidth.snapTo(w); barShown = true
            return@LaunchedEffect
        }
        val spec = spring<Float>(dampingRatio = 0.62f, stiffness = 450f)
        launch { barLeft.animateTo(l, spec) }
        barWidth.animateTo(w, spec)
    }
    // A pick near an edge scrolls the row to bring it to the middle.
    LaunchedEffect(selected) {
        val (left, width) = spots[selected] ?: return@LaunchedEffect
        val edge = with(density) { ChipRowPadding.toPx() }
        val x = left + edge
        val view = scroll.viewportSize
        if (x - edge < scroll.value || x + width + edge > scroll.value + view) {
            val to = (x + width / 2 - view / 2f).toInt()
            if (reduced) scroll.scrollTo(to) else scroll.animateScrollTo(to)
        }
    }
    val fade = with(density) { ChipRowFade.toPx() }
    Box(
        modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // Fade only where there's more row to scroll to.
                val leftFade = (scroll.value / fade).coerceIn(0f, 1f)
                val rightFade = ((scroll.maxValue - scroll.value) / fade).coerceIn(0f, 1f)
                val w = size.width
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 1f - leftFade),
                        (fade / w) to Color.Black,
                        (1f - fade / w) to Color.Black,
                        1f to Color.Black.copy(alpha = 1f - rightFade),
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        Row(
            Modifier
                .horizontalScroll(scroll)
                .padding(horizontal = ChipRowPadding)
                .drawBehind {
                    if (!barShown) return@drawBehind
                    val h = ChipBarHeight.toPx()
                    drawRoundRect(
                        c.primary,
                        topLeft = Offset(barLeft.value, size.height - h),
                        size = Size(barWidth.value, h),
                        cornerRadius = CornerRadius(h / 2),
                    )
                },
        ) {
            labels.forEachIndexed { i, label ->
                val on = i == selected
                val pad = with(density) { ChipWordPadding.toPx() }
                val fg by animateColorAsState(if (on) c.primary else c.onSurfaceVariant, tween(if (reduced) 0 else 220), label = "chipFg")
                Box(
                    Modifier
                        .onPlaced { spots[i] = it.positionInParent().x + pad to it.size.width - 2 * pad }
                        .pressable(onClick = { onPick(i) })
                        .height(ChipRowHeight)
                        .padding(horizontal = ChipWordPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = fg,
                        fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** The row ([UnderlineTabs]): 20 dp in from the edges, words 22 dp apart (11 dp of tap room each side). */
private val ChipRowPadding = 9.dp
private val ChipWordPadding = 11.dp
private val ChipRowHeight = 40.dp
private val ChipRowFade = 28.dp
/** The bar under the chosen word: 60% of the word, never under 18 dp, 4 dp tall. */
private const val ChipBarShare = 0.6f
private val ChipBarMin = 18.dp
private val ChipBarHeight = 4.dp

@Composable
private fun ChannelRail(channels: List<ChannelRef>) {
    val c = MaterialTheme.colorScheme
    val openChannel = LocalChannelOpener.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
    ) {
        items(channels, key = { it.id }) { ch ->
            Column(
                Modifier.width(64.dp).pressable { openChannel("${TekuZone.BASE_URL}/user/${ch.id}") },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ChannelAvatar(ch.avatar, ch.name, size = 56)
                Spacer(Modifier.height(6.dp))
                Text(ch.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun LibraryScreen(
    lib: LibraryData,
    contentPadding: PaddingValues,
    onOpen: (VideoItem) -> Unit,
    onOpenPlaylist: (PlaylistRef) -> Unit,
    onSignIn: () -> Unit,
    onAccount: () -> Unit,
    scrollToTop: Int = 0,
) {
    val signedIn = Account.signedIn
    LaunchedEffect(signedIn) {
        if (signedIn) {
            lib.history.ensureLoaded()
            if (lib.playlists.isEmpty()) lib.loadPlaylists()
        }
    }
    CollapsingHeaderLayout(
        resetKey = scrollToTop to lib.history.generation,
        header = { ScreenHeader(title = stringResource(R.string.ui_library_title)) { AccountAction(onAccount) } },
    ) { top ->
        PullToRefresh(
            enabled = signedIn,
            refreshing = lib.history.refreshing,
            onRefresh = { lib.history.refresh(); lib.loadPlaylists() },
            topPadding = top,
        ) {
        // Resolved here: the list's builder below isn't composable.
        val likedVideos = stringResource(R.string.ui_liked_videos)
        LazyColumn(state = rememberScrollToTop(scrollToTop), contentPadding = contentPadding.withTop(top)) {
            // Offline downloads are always available even when signed out / offline
            val offlineItems = OfflineDownloads.videoItems().filterNot(R18Setting::hides)
            if (offlineItems.isNotEmpty() || OfflineDownloads.progress.isNotEmpty()) {
                item(key = "offlineTitle") { SectionTitle("オフライン保存（${offlineItems.size}件）") }
                item(key = "offlineRow") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(offlineItems, key = { "dl-" + it.id }) { video ->
                            val entry = OfflineDownloads.entries.firstOrNull { it.id == video.id }
                            Column(
                                Modifier
                                    .width(164.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .pressable(pressedScale = 0.97f) { onOpen(video) }
                                    .padding(6.dp),
                            ) {
                                Box {
                                    Thumbnail(video.thumbnail, Modifier.fillMaxWidth().aspectRatio(16f / 9f), radius = 13, blurred = video.isR18)
                                    if (video.isR18) R18Badge(Modifier.align(Alignment.TopStart).padding(5.dp), small = true)
                                    DurationPill(video.durationSec, Modifier.align(Alignment.BottomEnd).padding(5.dp), small = true)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(video.title, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        entry?.let { OfflineDownloads.formatBytes(it.sizeBytes) } ?: "保存済",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                    )
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "オフライン保存を削除",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp).pressable { OfflineDownloads.remove(video.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (!signedIn) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.VideoLibrary,
                        title = stringResource(R.string.ui_library_signed_out_title),
                        body = stringResource(R.string.ui_library_signed_out_body),
                        action = { PillButton(stringResource(R.string.ui_sign_in_with_google), onSignIn) },
                    )
                }
                return@LazyColumn
            }
            val profile = Account.profile
            val handle = profile?.handle?.removePrefix("@")?.takeIf { it.isNotBlank() }
            item(key = "myChannel") {
                val openChannel = LocalChannelOpener.current
                val context = LocalContext.current
                val c = MaterialTheme.colorScheme
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (profile != null && handle != null) {
                        Row(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(22.dp))
                                .background(c.surfaceContainerHigh)
                                .pressable(pressedScale = 0.98f) {
                                    openChannel("${TekuZone.BASE_URL}/user/$handle")
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ChannelAvatar(profile.avatar, profile.name, size = 46)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    profile.name,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "自分のチャンネルを開く（@$handle）",
                                    color = c.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "自分のチャンネルへ",
                                tint = c.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .heightIn(min = 68.dp)
                            .width(72.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(c.surfaceContainerHigh)
                            .pressable(pressedScale = 0.94f) {
                                QrScannerState.startScan(context)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.QrCodeScanner,
                            contentDescription = "QRコード読み取り",
                            tint = c.onSurface,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
            item(key = "historyTitle") { SectionTitle(stringResource(R.string.ui_history)) }
            item(key = "history") {
                val history = lib.history.videos.filterNot(R18Setting::hides)
                when {
                    history.isNotEmpty() -> LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(history.distinctBy { it.id }.take(20), key = { "h-" + it.id }) { video -> HistoryCard(video) { onOpen(video) } }
                    }
                    lib.history.loading -> Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 4.dp, modifier = Modifier.size(28.dp))
                    }
                    else -> Text(
                        lib.history.error ?: stringResource(R.string.ui_history_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
            item(key = "ratingsTitle") { SectionTitle("評価した動画") }
            val pinned = listOf(
                PlaylistRef("LL", likedVideos, null, "すべて・評価別"),
                PlaylistRef("RATE_AUDIO", "音声を評価", null, "音声評価した動画"),
                PlaylistRef("RATE_VISUAL", "映像を評価", null, "映像評価した動画"),
                PlaylistRef("RATE_IDEA", "発想を評価", null, "発想評価した動画"),
            )
            items(pinned.chunked(2), key = { row -> "pinned-" + row.joinToString { it.id } }) { row ->
                Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { pl -> PlaylistTile(pl, Modifier.weight(1f)) { onOpenPlaylist(pl) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (lib.playlists.isNotEmpty()) {
                item(key = "playlistsTitle") { SectionTitle(stringResource(R.string.ui_playlists)) }
                items(lib.playlists.chunked(2), key = { row -> "pl-" + row.joinToString { it.id } }) { row ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { pl -> PlaylistTile(pl, Modifier.weight(1f)) { onOpenPlaylist(pl) } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun HistoryCard(video: VideoItem, onClick: () -> Unit) {
    val menu = LocalVideoMenu.current
    Column(Modifier.width(168.dp).prefetchOnPress(video.id).pressable(pressedScale = 0.97f, onLongClick = { menu(video) }, onClick = onClick)) {
        Box {
            Thumbnail(video.thumbnail, Modifier.fillMaxWidth().aspectRatio(16f / 9f), radius = 20, blurred = video.isR18)
            if (video.isR18) R18Badge(Modifier.align(Alignment.TopStart).padding(6.dp), small = true)
            DurationPill(video.durationSec, Modifier.align(Alignment.BottomEnd).padding(6.dp), small = true)
        }
        Spacer(Modifier.height(7.dp))
        Text(video.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PlaylistTile(playlist: PlaylistRef, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    val (icon, tone) = when (playlist.id) {
        "LL" -> Icons.Rounded.ThumbUp to c.primaryContainer
        "RATE_AUDIO" -> Icons.Rounded.MusicNote to c.secondaryContainer
        "RATE_VISUAL" -> Icons.Rounded.Movie to c.tertiaryContainer
        "RATE_IDEA" -> Icons.Rounded.Lightbulb to c.primaryContainer
        else -> Icons.AutoMirrored.Rounded.PlaylistPlay to c.secondaryContainer
    }
    Column(
        modifier = modifier
            .height(132.dp)
            .pressable(pressedScale = 0.97f, onClick = onClick)
            .clip(shape)
            .background(c.surfaceContainerLow)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        if (playlist.thumbnail != null) {
            Thumbnail(playlist.thumbnail, Modifier.size(width = 72.dp, height = 44.dp), radius = 12)
        } else {
            Box(Modifier.size(52.dp).clip(CookieShape).background(tone), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = contentColorFor(tone))
            }
        }
        Column {
            Text(playlist.title, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            playlist.subtitle?.let { Text(it, color = c.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

/** A playlist's videos (Watch later, Liked, or the user's own). */
@Composable
fun PlaylistScreen(playlist: PlaylistRef, feed: FeedState, contentPadding: PaddingValues, onBack: () -> Unit, onOpen: (VideoItem) -> Unit) {
    LaunchedEffect(playlist.id) { feed.ensureLoaded() }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
    CollapsingHeaderLayout(
        resetKey = feed.generation,
        header = {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleAction(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.ui_back), onBack)
            Spacer(Modifier.width(12.dp))
            Text(
                playlist.title,
                fontFamily = RoundedHeavy, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, letterSpacing = (-0.8).sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        },
    ) { top ->
        if (feed.videos.isEmpty() && !feed.loading && feed.error == null && !feed.hasMore) {
            Box(Modifier.padding(top = top)) { EmptyState(Icons.Rounded.VideoLibrary, stringResource(R.string.ui_playlist_empty_title), stringResource(R.string.ui_playlist_empty_body)) }
        } else {
            FeedList(feed, contentPadding.withTop(top), onOpen, indicatorTop = top)
        }
    }
    }
}

@Composable
private fun TextLink(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 14.sp,
        modifier = Modifier.pressable(onClick = onClick).padding(8.dp),
    )
}

// ── Search ─────────────────────────────────────────────────────────────────────

enum class SearchField(val apiValue: String?, val label: String, val hint: String) {
    All(null, "すべて", "動画・曲・素材・タグを検索"),
    Arrange("曲", "アレンジ曲", "原曲・アレンジ曲名で検索（例: RED ZONE）"),
    Material("素材", "素材・キャラ", "素材・キャラ名で検索（別名も自動展開）"),
    Tag("タグ", "タグ", "タグ名で検索"),
}

/** Lives above the tab switcher so results survive switching tabs. */
@Stable
class SearchState(private val scope: CoroutineScope) {
    var query by mutableStateOf("")
    var field by mutableStateOf(SearchField.All)
    var submitted by mutableStateOf("")
        private set
    var results by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var generation by mutableStateOf(0)
        private set
    private var job: Job? = null

    fun selectField(next: SearchField) {
        if (field == next) return
        field = next
        if (query.trim().isNotEmpty()) submit()
    }

    fun submit() {
        var q = query.trim()
        if (q.isEmpty()) return
        // Sync field chip if a prefix (曲:/素材:/タグ:) was passed from a player chip
        val effectiveField = when {
            q.startsWith("曲:") -> { q = q.removePrefix("曲:").trim(); field = SearchField.Arrange; query = q; SearchField.Arrange }
            q.startsWith("素材:") -> { q = q.removePrefix("素材:").trim(); field = SearchField.Material; query = q; SearchField.Material }
            q.startsWith("タグ:") -> { q = q.removePrefix("タグ:").trim(); field = SearchField.Tag; query = q; SearchField.Tag }
            else -> field
        }
        if (q.isEmpty()) return
        val historyEntry = effectiveField.apiValue?.let { "$it:$q" } ?: q
        SearchHistory.add(historyEntry)
        submitted = historyEntry
        loading = true
        error = null
        job?.cancel()
        job = scope.launch {
            runCatching { YouTube.search(q, field = effectiveField.apiValue) }
                .onSuccess { results = it; generation++ }
                .onFailure { error = YouTube.friendlyError(it) }
            loading = false
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(state: SearchState, contentPadding: PaddingValues, onOpen: (VideoItem) -> Unit, scrollToTop: Int = 0) {
    val c = MaterialTheme.colorScheme
    val columns = gridColumns()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val view = LocalView.current
    // Search and Enter both dismiss the keyboard — every field, every time. A hide issued
    // while the key event is still being dispatched can be undone by the IME, so the
    // window-level hide is posted to run after it.
    fun submit() {
        focus.clearFocus(force = true)
        keyboard?.hide()
        view.postDelayed({
            view.context.getSystemService(InputMethodManager::class.java)
                ?.hideSoftInputFromWindow(view.windowToken, 0)
        }, 120)
        state.submit()
    }
    var focused by remember { mutableStateOf(false) }
    // On a TV the remote lands on the first result once they're in (else it would fall back to the rail).
    val tv = LocalWindowLayout.current.tv
    val firstResult = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(state.generation) { if (tv && state.generation > 0 && state.results.isNotEmpty()) firstResult.focusWhenReady() }
    // The keyboard closed by Back or its own button leaves the field focused; drop the focus
    // with it so the history gives way to the results again.
    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(imeVisible) { if (!imeVisible && focused) focus.clearFocus() }
    // Past searches, filtered by what's typed: while typing, and on the empty page.
    val history = SearchHistory.matching(state.query)
    val showHistory = history.isNotEmpty() && (focused || state.submitted.isEmpty())
    // The search bar rides with the header: both slide away together while scrolling results.
    CollapsingHeaderLayout(
        resetKey = Triple(scrollToTop, state.generation, showHistory),
        header = { Column {
        ScreenHeader(title = stringResource(R.string.ui_search_title))
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(60.dp)
                .clip(CircleShape)
                .background(c.surfaceContainerHigh)
                .padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = c.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (state.query.isEmpty()) {
                    Text(state.field.hint, color = c.onSurfaceVariant, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = state.query,
                    onValueChange = { state.query = it },
                    singleLine = true,
                    textStyle = OwnDirectionText.merge(TextStyle(color = c.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)),
                    cursorBrush = SolidColor(c.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }, onDone = { submit() }),
                    // Hardware Enter doesn't go through the IME action; treat it the same.
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.onPreviewKeyEvent { e ->
                        if (e.key == Key.Enter || e.key == Key.NumPadEnter) {
                            if (e.type == KeyEventType.KeyDown) submit()
                            true
                        } else false
                    },
                )
            }
            if (state.query.isNotEmpty()) {
                Box(
                    modifier = Modifier.size(44.dp).pressable { state.query = "" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, stringResource(R.string.ui_clear_search), tint = c.onSurfaceVariant) }
            }
        }
        Spacer(Modifier.height(8.dp))
        // Filter chips: すべて / アレンジ曲 / 素材・キャラ / タグ
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchField.entries.forEach { f ->
                val selected = state.field == f
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(if (selected) c.primary else c.surfaceContainerHigh)
                        .pressable(pressedScale = 0.95f) {
                            if (f == SearchField.Material) CharacterImages.ensureLoaded()
                            state.selectField(f)
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        f.label,
                        color = if (selected) c.onPrimary else c.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                    )
                }
            }
        }
        // Quick-pick character / arrange suggestions when that filter is active
        if (state.field == SearchField.Material) {
            LaunchedEffect(Unit) { CharacterImages.ensureLoaded() }
            val chars = CharacterImages.names.take(18)
            if (chars.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    chars.forEach { chName ->
                        val imgUrl = CharacterImages.urlFor(chName)
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(c.secondaryContainer.copy(alpha = 0.72f))
                                .pressable(pressedScale = 0.95f) {
                                    state.query = chName
                                    submit()
                                }
                                .padding(start = if (imgUrl != null) 4.dp else 11.dp, end = 11.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (imgUrl != null) {
                                AsyncImage(
                                    model = imgUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(22.dp).clip(CircleShape),
                                )
                            }
                            Text(chName, color = c.onSecondaryContainer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else if (state.field == SearchField.Arrange) {
            LaunchedEffect(Unit) { ArrangeSuggestions.ensureLoaded() }
            val quickArranges = ArrangeSuggestions.items.toList()
            if (quickArranges.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    quickArranges.forEach { arr ->
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(c.tertiaryContainer.copy(alpha = 0.72f))
                                .pressable(pressedScale = 0.95f) {
                                    state.query = arr
                                    submit()
                                }
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            Text(arr, color = c.onTertiaryContainer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        } },
    ) { top ->
        Box(Modifier.fillMaxSize()) {
        val listShown = showHistory || (state.results.isNotEmpty() && state.error == null)
        Box(Modifier.padding(top = if (listShown) 0.dp else top)) {
        when {
            showHistory -> SearchHistoryList(
                history = history,
                contentPadding = contentPadding.withTop(top),
                onSearch = { state.query = it; submit() },
            )
            state.loading && state.results.isEmpty() -> Box(Modifier.fillMaxWidth().padding(top = 48.dp), Alignment.Center) {
                CircularProgressIndicator(color = c.primary, strokeWidth = 4.dp, modifier = Modifier.size(36.dp))
            }
            state.error != null -> EmptyState(
                icon = Icons.Rounded.CloudOff,
                title = stringResource(R.string.ui_search_error_title),
                body = state.error.orEmpty(),
                action = { PillButton(stringResource(R.string.ui_try_again), { state.submit() }) },
            )
            state.submitted.isEmpty() -> EmptyState(
                icon = Icons.Rounded.TravelExplore,
                title = stringResource(R.string.ui_search_intro_title),
                body = stringResource(R.string.ui_search_intro_body),
            )
            state.results.isEmpty() -> EmptyState(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.ui_search_nothing_found),
                body = stringResource(R.string.ui_search_no_match, state.submitted),
            )
            else -> {
                val list = rememberScrollToTop(scrollToTop)
                LaunchedEffect(state.generation) { list.scrollToItem(0) }
                LazyColumn(state = list, contentPadding = contentPadding.withTop(top)) {
                videoCards(state.results, columns, onOpen, firstFocus = firstResult)
            }
            }
        }
        }
        }
    }
}

@Composable
private fun SearchHistoryList(history: List<String>, contentPadding: PaddingValues, onSearch: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    LazyColumn(contentPadding = contentPadding) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
            ) {
                SectionTitle(stringResource(R.string.ui_recent_searches), Modifier.weight(1f).alignByBaseline())
                Box(Modifier.alignByBaseline()) { TextLink(stringResource(R.string.ui_clear_all)) { SearchHistory.clear() } }
            }
        }
        items(history, key = { it }) { query ->
            Row(
                modifier = Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .pressable { onSearch(query) }
                    .height(52.dp)
                    .padding(start = 24.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.History, null, tint = c.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(16.dp))
                Text(
                    query,
                    modifier = Modifier.weight(1f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier.size(44.dp).pressable { SearchHistory.remove(query) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, stringResource(R.string.ui_remove_search), tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}
