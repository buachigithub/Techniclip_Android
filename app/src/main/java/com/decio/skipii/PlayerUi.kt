package com.decio.skipii

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlin.math.roundToInt
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.exp
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.media3.ui.compose.PlayerSurface
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW

// ── Geometry shared with the morph (MainActivity builds MorphGeometry from these) ──

// The video runs edge to edge as a plain rectangle, right under the status bar (Derek).
internal val StageTopGap = 0.dp
/** How far up the screen (share of its height) the video's top edge gets before the status bar starts turning black. */
private const val StatusBlackFromUp = 0.25f
/** Morph progress by which the status bar over the video is fully black. */
private const val StatusBlackEnd = 0.9f
internal val StageSideGap = 0.dp
internal val StageRadius = 0.dp
internal val MiniHeight = 70.dp
internal val MiniRadius = 24.dp
internal val MiniThumbStart = 7.dp
internal val MiniThumbWidth = 92.dp
internal val MiniThumbHeight = 52.dp
internal val MiniThumbRadius = 17.dp
/**
 * The portrait video takes the video's own shape (Derek, 2026-10-10: no black bars), from
 * 4:5 for tall videos to 2.4:1 for wide ones; anything beyond fits inside with bars.
 */
internal const val StageMinAspect = 0.8f
internal const val StageMaxAspect = 2.4f
/**
 * The stage never takes more than this share of the window's height: in a short split-screen
 * pane a tall video would otherwise push the details (and half the video) off the bottom.
 * On a full phone screen 4:5 stays under it, so nothing changes there.
 */
internal const val StageMaxHeightShare = 0.6f
/** Morph progress after which the details and tint start fading in (tuning dial). */
private const val DetailsFadeStart = 0.55f

// ── Full player (portrait) ─────────────────────────────────────────────────────

/** How the open player is laid out on this window (Rail 3 on big screens, 2026-11-02). */
sealed interface PlayerLayout {
    /** The phone page: the video pinned on top, details, comments card and More videos under it. */
    data object Phone : PlayerLayout
    /** A tablet: video, details and comments in one scroll; More videos in a column [moreWidth] wide on the right. */
    data class Tablet(val moreWidth: Dp) : PlayerLayout
    /** An open foldable: flat = video across top + 2-pane split at hinge; half-open book = video+details on left page, More videos on right page. */
    data class Book(val foldX: Dp, val hingeGap: Dp = 0.dp, val halfOpen: Boolean = false) : PlayerLayout
    /** Android XR Full Space main panel: video stage and details here, while More videos & comments live in the companion SpatialPanel. */
    data object XrMain : PlayerLayout
}

@Composable
fun PlayerScreen(
    state: PlayerState,
    morph: PlayerMorph,
    onOpen: (VideoItem) -> Unit,
    onCollapse: () -> Unit,
    onFullscreen: () -> Unit,
    /** Room the floating player bar (the nav pill over the player) takes at the bottom. */
    bottomClearance: androidx.compose.ui.unit.Dp,
    /** The phone page, or Rail 3 on a wide window (Adaptive.kt). */
    layout: PlayerLayout = PlayerLayout.Phone,
    /** How far left of the player the black status strip reaches (over the rail beside a tablet's player). */
    statusBleed: Dp = 0.dp,
) {
    val c = MaterialTheme.colorScheme
    val item = state.current ?: return
    // Collapsing (or collapsed): the player gives up the screen immediately, so the
    // mini-player underneath answers taps and swipes even while the animation finishes.
    val interactive = state.expanded || morph.dragging
    // A drag on the video or details whose page goes away mid-gesture (turning to fullscreen)
    // never gets its release: settle it here, or the morph stays "dragging" for good.
    DisposableEffect(morph) { onDispose { morph.settle(0f, reducedMotion = false) } }
    val showDetails by remember { derivedStateOf { state.expanded || morph.dragging || morph.progress.value > DetailsFadeStart } }
    val details = state.details
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var descriptionOpen by remember(item.id) { mutableStateOf(false) }
    // Audio only (Derek, 2026-10-25): the open player has no video space at all — the stage
    // folds away (the picture fading and lifting as its height closes) and unfolds for video.
    // Only on the fully open player: swiping it down unfolds it again, so the thumbnail still
    // lands in the mini-player. With the controls on the video (PlayerControls) it never folds:
    // the audio stage holds them (VideoStage).
    val reduced = rememberReducedMotion()
    val fold = remember { Animatable(if (AudioOnly.enabled) 1f else 0f) }
    LaunchedEffect(AudioOnly.enabled) {
        val target = if (AudioOnly.enabled) 1f else 0f
        if (reduced) fold.snapTo(target) else fold.animateTo(target, spring(dampingRatio = 1f, stiffness = 260f, visibilityThreshold = 0.0005f))
    }
    // Derek, 2026-10-26: over a video the status bar is pitch black (white icons); audio only
    // and the pages keep the page look. It fades from the page's own color once the video's top
    // edge is a quarter of the way up the screen (black before the growing frame reaches the
    // top), and out with the fold.
    val blackStatus = {
        val g = morph.geometry
        // The video's top edge travels from the mini-player's thumbnail to the stage's top.
        val start = if (g == null) StatusBlackFromUp else ((g.miniThumb.top - g.screen.height * (1f - StatusBlackFromUp)) / (g.miniThumb.top - g.stage.top))
        ramp(morph.progress.value, start.coerceIn(0f, StatusBlackEnd - 0.1f), StatusBlackEnd) * (1f - fold.value)
    }
    LaunchedEffect(Unit) { snapshotFlow { blackStatus() > 0.5f }.collect { StatusBarOverVideo.on = it } }
    DisposableEffect(Unit) { onDispose { StatusBarOverVideo.on = false } }

    val pageColor = c.surface
    val miniColor = c.surfaceContainerHighest
    Box(
        Modifier
            .fillMaxSize()
            // The morph's moving frame: the mini-player card growing to the full screen.
            .graphicsLayer {
                val g = morph.geometry ?: return@graphicsLayer
                val p = morph.progress.value
                // The page itself becomes the mini-player card. Its bottom edge holds at the
                // card's bottom until well into the open (and from there on the way down), so
                // it never sweeps over the tab bar.
                val full = Rect(Offset.Zero, size)
                val frame = Rect(
                    lerpF(g.miniCard.left, full.left, p), lerpF(g.miniCard.top, full.top, p),
                    lerpF(g.miniCard.right, full.right, p), lerpF(g.miniCard.bottom, full.bottom, ramp(p, 0.3f)),
                )
                shape = RoundRectClip(frame, lerpF(g.miniRadius, 0f, p.coerceIn(0f, 1f)))
                clip = true
            }
            .drawBehind {
                val p = morph.progress.value
                // Opaque throughout: at the small end it IS the mini-player card (same color).
                drawRect(lerpColor(miniColor, pageColor, ramp(p, 0f, 0.6f)))
            }
            // Open: a hit target over the whole screen, so taps never reach the tabs beneath.
            // Collapsing: no hit target at all, so touches fall through to the mini-player.
            .then(if (interactive) Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } } else Modifier),
    ) {
        // Soft tint behind the video, fading into the page.
        Box(
            Modifier.fillMaxWidth().height(520.dp)
                .graphicsLayer { alpha = ramp(morph.progress.value, DetailsFadeStart) }
                .background(Brush.verticalGradient(listOf(c.primaryContainer.copy(alpha = 0.75f), c.surface))),
        )
        ActionMessage(state, Modifier.align(Alignment.BottomCenter).zIndex(1f).padding(bottom = bottomClearance + 8.dp))
        // The details (and on a phone More videos; on a wide window the comments) in one list that
        // rides along under the video's bottom edge as the player opens and only fades in for the
        // last stretch, so they never overlap the video mid-morph.
        val listLook = Modifier.graphicsLayer {
            val p = morph.progress.value
            // Under the comments panel they stay hidden while the player moves, so
            // the two never show through each other as the panel fades out.
            alpha = if (p < 1f && state.sheet.isPanel) 0f else ramp(p, DetailsFadeStart)
            val g = morph.geometry
            translationY = if (g != null) lerpF(g.miniThumb.bottom - g.stage.bottom, 0f, p) else 0f
        }
        @Composable
        fun DetailsList(modifier: Modifier) = LazyColumn(
            modifier = modifier.nestedScroll(morph.nestedScroll).then(listLook),
            contentPadding = PaddingValues(bottom = bottomClearance + 16.dp),
        ) {
            item(key = "info") {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        Spacer(Modifier.height(18.dp))
                        Text(
                            item.title,
                            fontFamily = RoundedHeavy,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            letterSpacing = (-0.6).sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        val stats = listOfNotNull(
                            item.views.takeIf { it >= 0 }?.let { viewsLine(it) },
                            displayAge(item.uploaded)?.ifBlank { null },
                            details?.likes?.takeIf { it > 0 }?.let { plural(R.plurals.player_likes, compactQuantity(it), formatCount(it)) },
                        ).joinDots()
                        val hasDescription = !details?.description.isNullOrBlank()
                        // One text: "…more" follows the stats and wraps with them. As a second Text in a Row it got
                        // only what the stats left, and a long line (Spanish) stood it up a letter a line.
                        val more = if (hasDescription) stringResource(if (descriptionOpen) R.string.player_description_less else R.string.player_description_more) else null
                        Text(
                            androidx.compose.ui.text.buildAnnotatedString {
                                append(stats)
                                if (more != null) {
                                    append("  ")
                                    withStyle(androidx.compose.ui.text.SpanStyle(color = c.onSurface, fontWeight = FontWeight.ExtraBold)) { append(more) }
                                }
                            },
                            modifier = if (hasDescription) Modifier.pressable(pressedScale = 0.98f) { descriptionOpen = !descriptionOpen } else Modifier,
                            color = c.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        )
                        if (descriptionOpen && details != null) {
                            TimestampLinkedText(
                                text = details.description,
                                onSeek = { state.seekTo(it) },
                                modifier = Modifier.padding(top = 10.dp),
                                color = c.onSurfaceVariant,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        if (details != null) {
                            VideoMetadataChips(details, state)
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val openChannel = LocalChannelOpener.current
                            val channelUrl = details?.item?.channelUrl ?: item.channelUrl
                            val uname = TekuZone.usernameFromUrl(channelUrl) ?: item.channel.trim().removePrefix("@")
                            val resolvedChannel = UserProfiles.names[uname] ?: details?.item?.channel ?: item.channel
                            // Avatar + name open the channel (the Subscribe button beside them doesn't).
                            Row(
                                Modifier.weight(1f).pressable(enabled = channelUrl != null, pressedScale = 0.97f) { channelUrl?.let(openChannel) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                            ChannelAvatar(details?.item?.avatar ?: item.avatar, resolvedChannel, size = 46, usernameOrUrl = channelUrl)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(resolvedChannel, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                details?.subscribers?.takeIf { it > 0 }?.let {
                                    Text(subscribersLine(it), color = c.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            }
                            val account = state.accountState
                            val channelId = account?.channelId ?: TekuZone.usernameFromUrl(channelUrl)
                            if (Account.signedIn && !Account.isSelf(channelId ?: channelUrl)) {
                                val subscribed = account?.subscribed == true
                                SubscribeWithBell(
                                    subscribed,
                                    channel = channelId?.let { BellChannel(it, resolvedChannel.ifBlank { null }, details?.item?.avatar ?: item.avatar) },
                                    onSubscribe = state::toggleSubscribe,
                                    onMessage = { state.actionMessage = it },
                                )
                            }
                        }
                        val coAuthors = details?.authors.orEmpty().drop(1)
                        if (coAuthors.isNotEmpty()) {
                            val openCoChannel = LocalChannelOpener.current
                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "共作者 (${details?.authors?.size ?: 0}名)",
                                    color = c.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                coAuthors.forEach { co ->
                                    val coName = UserProfiles.names[co.username] ?: co.name
                                    val coUrl = "${TekuZone.BASE_URL}/user/${co.username}"
                                    Row(
                                        Modifier
                                            .pressable(pressedScale = 0.96f) { openCoChannel(coUrl) }
                                            .clip(CircleShape)
                                            .background(c.surfaceContainerHigh)
                                            .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        ChannelAvatar(co.avatar, coName, size = 22, usernameOrUrl = coUrl)
                                        Text(
                                            coName,
                                            color = c.onSurface,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        // Speed and audio only live in the player's bar now (PlayerBar.kt).
                        PlayerActions(state)
                        QueueCard(state, onOpen = { state.sheet = PlayerSheet.Queue })
                        // Wide windows list the comments under the details instead (inlineComments).
                        if (layout == PlayerLayout.Phone) CommentsCard(state.comments, onOpen = { state.sheet = PlayerSheet.Comments })
                    }
            }
            if (layout == PlayerLayout.Phone) {
                    val related = details?.related.orEmpty().filterNot(R18Setting::hides)
                    if (related.isNotEmpty()) {
                        item(key = "moreTitle") { SectionTitle(stringResource(R.string.player_more_videos)) }
                        items(related, key = { "rel-" + it.id }) { video ->
                            Box(Modifier.padding(horizontal = 20.dp)) { VideoRow(video, onClick = { onOpen(video) }) }
                        }
                    } else if (state.loading) {
                        item(key = "loading") {
                            Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                                CircularProgressIndicator(color = c.primary, strokeWidth = 4.dp, modifier = Modifier.size(32.dp))
                            }
                        }
                    }
            } else if (layout !is PlayerLayout.XrMain) {
                inlineComments(state.comments)
            }
        }
        when (layout) {
            PlayerLayout.Phone, PlayerLayout.XrMain -> Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(top + StageTopGap))
                // Pinned: the video stays put while the details scroll beneath it.
                VideoStage(state, morph, fold, onCollapse, onFullscreen, interactive)
                // While collapsing the details are invisible anyway; leaving them out keeps them
                // from catching touches meant for the mini-player.
                if (!showDetails) Spacer(Modifier.weight(1f)) else DetailsList(Modifier.weight(1f))
            }
            // Tablet (Rail 3): the video, its details and the comments in one scroll on the left;
            // More videos always in the column on the right, so the next thing to watch never moves.
            is PlayerLayout.Tablet -> Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f)) {
                    Spacer(Modifier.height(top + StageTopGap))
                    VideoStage(state, morph, fold, onCollapse, onFullscreen, interactive)
                    if (!showDetails) Spacer(Modifier.weight(1f)) else DetailsList(Modifier.weight(1f))
                }
                if (showDetails) {
                    MoreVideosColumn(
                        state, onOpen,
                        // The player bar is docked inside the left video+details column, so More videos scrolls clear.
                        contentPadding = PaddingValues(top = top + 4.dp, bottom = bottom + 24.dp),
                        modifier = Modifier.width(layout.moreWidth).fillMaxHeight().then(listLook),
                    )
                }
            }
            // Open foldable:
            // - Flat (180°): full-width video across the top, details+comments on the left page and More videos on the right page (split cleanly around the hinge).
            // - Half-open Book posture (~90° vertical fold): video+details stay completely on the left page so the picture is never bent across the hinge, while More videos fills the right page.
            is PlayerLayout.Book -> if (layout.halfOpen) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(layout.foldX).fillMaxHeight()) {
                        Spacer(Modifier.height(top + StageTopGap))
                        VideoStage(state, morph, fold, onCollapse, onFullscreen, interactive)
                        if (!showDetails) Spacer(Modifier.weight(1f)) else DetailsList(Modifier.weight(1f))
                    }
                    if (layout.hingeGap > 0.dp) Spacer(Modifier.width(layout.hingeGap))
                    if (showDetails) {
                        MoreVideosColumn(
                            state, onOpen,
                            contentPadding = PaddingValues(top = top + 4.dp, bottom = bottom + 24.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight().then(listLook),
                        )
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(top + StageTopGap))
                    VideoStage(state, morph, fold, onCollapse, onFullscreen, interactive)
                    if (!showDetails) Spacer(Modifier.weight(1f)) else Row(Modifier.weight(1f)) {
                        DetailsList(Modifier.width(layout.foldX))
                        if (layout.hingeGap > 0.dp) Spacer(Modifier.width(layout.hingeGap))
                        MoreVideosColumn(
                            state, onOpen,
                            // On a foldable, the floating player bar sits inside the left pane so More videos scrolls clear.
                            contentPadding = PaddingValues(bottom = bottom + 24.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight().then(listLook),
                        )
                    }
                }
            }
        }
        // The page's bottom vignette, as on the tabs: the details dissolve behind the player
        // bar instead of running hard into it. Drawn only, never touchable.
        val vignette = remember(pageColor) { vignetteBrush(pageColor, opaqueAtTop = false) }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(bottom + 130.dp)
                .graphicsLayer { alpha = ramp(morph.progress.value, DetailsFadeStart) }
                .drawBehind { drawRect(vignette) },
        )
        // Swiping home from the bottom edge never scrolls the details (open player only: while
        // collapsing, touches must still fall through to the mini-player).
        if (interactive) BottomGestureGuard(Modifier.align(Alignment.BottomCenter))
        // The mini-player's title and buttons travel with the shrinking video and fade in as
        // it lands, so the page turns into the mini-player rather than flying to one.
        MorphingMiniDetails(state, morph)

        // Comments open as a panel whose top sits just under the video. Swiping the player down
        // takes it along like the details (under the video's bottom edge, fading out), and it's
        // closed once the details are gone, so it never shrinks into the mini-player or comes
        // back with the next open (GitHub #33).
        LaunchedEffect(showDetails) { if (!showDetails && state.sheet.isPanel) state.sheet = null }
        if (state.sheet.isPanel && showDetails) {
            // Where it rests: just under the video, over the pane with the details.
            val restTop = morph.geometry?.let { g -> with(LocalDensity.current) { g.stage.bottom.toDp() } + 10.dp } ?: panelRestTop(state)
            Box(
                when (layout) {
                    is PlayerLayout.Book -> Modifier.fillMaxHeight().width(layout.foldX)
                    is PlayerLayout.Tablet -> Modifier.fillMaxSize().padding(end = layout.moreWidth)
                    PlayerLayout.Phone, PlayerLayout.XrMain -> Modifier.fillMaxSize()
                }
                    .graphicsLayer {
                    val p = morph.progress.value
                    alpha = ramp(p, DetailsFadeStart)
                    val g = morph.geometry
                    translationY = if (g != null) lerpF(g.miniThumb.bottom - g.stage.bottom, 0f, p) else 0f
                },
            ) {
                if (state.sheet == PlayerSheet.Transcript) TranscriptPanel(state, partialTop = restTop, onClose = { state.sheet = null })
                else CommentsPanel(state.comments, partialTop = restTop, onClose = { state.sheet = null })
            }
        }
    }
    // Outside the morph's frame, so it never slides in with the card: it just fades over
    // whatever the status bar shows.
    Box(
        Modifier
            .layout { measurable, constraints ->
                // Wider than the player by [statusBleed], placed that far left.
                val bleed = statusBleed.roundToPx()
                val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + bleed, maxWidth = constraints.maxWidth + bleed))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-bleed, 0) }
            }
            .height(top)
            .graphicsLayer { alpha = blackStatus() }
            .background(Color.Black),
    )
}

/**
 * Wide windows (Rail 3): More videos as a column of its own beside the details, always there. Filters
 * for the open video's channel and the rest when More videos holds both.
 */
@Composable
internal fun MoreVideosColumn(
    state: PlayerState,
    onOpen: (VideoItem) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier,
    showTitle: Boolean = true,
) {
    val c = MaterialTheme.colorScheme
    val related = state.details?.related.orEmpty().filterNot(R18Setting::hides)
    val channel = state.current?.channel.orEmpty()
    val fromChannel = remember(related, channel) { related.filter { channel.isNotBlank() && it.channel == channel } }
    // 0 all, 1 from this channel, 2 the rest; back to all for each video.
    var filter by remember(state.current?.id) { mutableIntStateOf(0) }
    val shown = when (filter) {
        1 -> fromChannel
        2 -> related.filter { it !in fromChannel }
        else -> related
    }
    LazyColumn(modifier, contentPadding = contentPadding) {
        if (showTitle) item(key = "title") { SectionTitle(stringResource(R.string.player_more_videos)) }
        if (fromChannel.isNotEmpty() && fromChannel.size < related.size) item(key = "filters") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterPill(stringResource(R.string.player_more_all), filter == 0) { filter = 0 }
                FilterPill(stringResource(R.string.player_more_from, channel), filter == 1) { filter = 1 }
                FilterPill(stringResource(R.string.player_more_related), filter == 2) { filter = 2 }
            }
        }
        items(shown, key = { "more-" + it.id }) { video ->
            Box(Modifier.padding(horizontal = 16.dp)) { VideoRow(video, onClick = { onOpen(video) }) }
        }
        if (related.isEmpty() && state.loading) item(key = "loading") {
            Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) {
                CircularProgressIndicator(color = c.primary, strokeWidth = 4.dp, modifier = Modifier.size(32.dp))
            }
        }
    }
}

/** A filter above a list: full primary when picked, a quiet tone otherwise (no outline, no ripple). */
@Composable
internal fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) c.primary else c.surfaceContainerHigh, label = "filterPill")
    val ink by animateColorAsState(if (selected) c.onPrimary else c.onSurfaceVariant, label = "filterInk")
    Box(
        Modifier.height(36.dp).pressable(onClick = onClick).clip(RoundedCornerShape(18.dp)).background(bg).padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = ink, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/**
 * Where a panel opened over the player rests: just under the portrait video. The comments
 * panel opens to here, and Save to playlist stops at the same height.
 */
@Composable
fun panelRestTop(state: PlayerState): Dp {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    return top + StageTopGap + (screenW - StageSideGap * 2) / state.stageAspect + 10.dp
}

/**
 * The pinned video in portrait: the morph's container-transform layer around [VideoContent]
 * (with the controls on the video, also its bottom-edge playback head).
 * Swiping it down minimizes (the morph). Swiping it up while open goes fullscreen, as in the
 * YouTube app (Derek, 2026-10-10): the video swells under the finger, and past
 * [FullscreenPull] or with a flick it turns to landscape; short of that it eases back.
 */
@Composable
private fun VideoStage(state: PlayerState, morph: PlayerMorph, fold: Animatable<Float, *>, onCollapse: () -> Unit, onFullscreen: () -> Unit, interactive: Boolean) {
    val reduced = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    // The height follows the video; when its real shape arrives the change eases in.
    val aspect by animateFloatAsState(
        state.stageAspect,
        if (reduced) snap() else spring(dampingRatio = 1f, stiffness = 380f),
        label = "stageAspect",
    )
    val pullUp = remember { Animatable(0f) }
    val pullDistance = with(LocalDensity.current) { FullscreenPull.toPx() }
    // Each gesture's first move decides: up on the open player pulls toward fullscreen,
    // anything else drives the morph.
    var decided by remember { mutableStateOf(false) }
    var pulling by remember { mutableStateOf(false) }
    // Rubber band: up to 6% bigger, ever more slowly, growing down from the top edge.
    val swell = { 1f + 0.06f * (1f - exp(-pullUp.value / (pullDistance * 1.5f))) }
    val folded = { if (PlayerControls.inBar) fold.value * ramp(morph.progress.value, 0.8f) else 0f }
    val stage = Modifier
        .graphicsLayer { clip = folded() > 0.001f }
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val k = 1f - folded()
            layout(placeable.width, (placeable.height * k).roundToInt()) {
                placeable.placeWithLayer(0, 0) {
                    alpha = ramp(k, 0.1f, 0.85f)
                    translationY = -placeable.height * 0.3f * (1f - k)
                }
            }
        }
        .padding(horizontal = StageSideGap)
        .fillMaxWidth()
        .aspectRatio(aspect)
        .graphicsLayer {
            val k = swell()
            scaleX = k
            scaleY = k
            transformOrigin = TransformOrigin(0.5f, 0f)
        }
        // Container transform: at progress 0 the video's centred 16:9 part sits exactly
        // on the mini-player's thumbnail (scale, position and corner radius); at 1 the
        // whole stage is home.
        .graphicsLayer {
            val g = morph.geometry
            val p = morph.progress.value
            if (g != null) {
                val f = g.videoFrame(size, p)
                scaleX = f.scale
                scaleY = f.scale
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = f.offset.x
                translationY = f.offset.y
                // Radius in layer space: divided by the scale so the small version
                // shows the thumbnail's 17 dp corners, not a shrunken 28 dp.
                shape = RoundRectClip(f.window, lerpF(g.thumbRadius / f.startScale, g.stageRadius, p.coerceIn(0f, 1f)))
            } else {
                shape = RoundedCornerShape(StageRadius)
            }
            clip = true
            // Only while it floats mid-morph; landed, it is a flat edge-to-edge rectangle.
            shadowElevation = 14.dp.toPx() * (1f - p).coerceIn(0f, 1f)
            ambientShadowColor = Color.Black.copy(alpha = 0.25f)
            spotShadowColor = Color.Black.copy(alpha = 0.35f)
        }
        .draggable(
            state = rememberDraggableState { delta ->
                if (!decided) {
                    decided = true
                    pulling = delta < 0f && state.expanded && !state.fullscreen && !AudioOnly.enabled && morph.progress.value >= 0.999f
                }
                if (pulling) scope.launch(start = CoroutineStart.UNDISPATCHED) { pullUp.snapTo((pullUp.value - delta).coerceAtLeast(0f)) }
                else morph.dragBy(delta)
            },
            orientation = Orientation.Vertical,
            onDragStopped = { velocity ->
                val wasPulling = pulling
                decided = false
                pulling = false
                if (wasPulling) {
                    if (pullUp.value > pullDistance || velocity < -PlayerMorph.FLING_PX_PER_S) onFullscreen()
                    if (reduced) pullUp.snapTo(0f) else pullUp.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f))
                } else {
                    morph.settle(velocity, reduced)
                }
            },
        )
    // Controls appear only once the video has nearly landed, so they never ride the morph.
    val controlsAlpha = { ramp(morph.progress.value, 0.7f) }
    // Audio only ↔ video in place (Derek, 2026-10-14): [cover] is how much of the audio stage
    // lies over the video, [gather] its controls coming together.
    val audio = AudioOnly.enabled
    val cover = remember { Animatable(if (audio) 1f else 0f) }
    val gather = remember { Animatable(if (audio) 1f else 0f) }
    LaunchedEffect(audio) {
        if (reduced) { cover.snapTo(if (audio) 1f else 0f); gather.snapTo(if (audio) 1f else 0f); return@LaunchedEffect }
        if (audio) {
            launch { cover.animateTo(1f, tween(AudioSwitchMs, easing = Motion.Emphasized)) }
            delay(AudioSwitchMs / 3L)
            gather.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 420f))
        } else {
            // Straight away (Derek: waiting for the video felt like the tap hadn't registered).
            // Underneath, the video shows its thumbnail and a spinner until a fresh frame
            // arrives ([PlayerState.videoStale]).
            launch { gather.animateTo(0f, tween(AudioSwitchMs / 2, easing = Motion.Emphasized)) }
            cover.animateTo(0f, tween(AudioSwitchMs, easing = Motion.Emphasized))
        }
    }
    val showVideo by remember { derivedStateOf { !AudioOnly.enabled || cover.value < 1f } }
    val showAudio by remember { derivedStateOf { AudioOnly.enabled || cover.value > 0f } }
    // With the controls on the video, its bottom edge is the playback head (VideoView.kt's videoEdge),
    // drawn out here, past the stage's clip, so its knob can overhang the edge; above the details below.
    val onVideo = !PlayerControls.inBar
    val edge = remember { EdgeScrub() }
    Box(
        Modifier
            .zIndex(1f)
            .videoEdge(
                state, edge,
                enabled = onVideo && interactive && !audio,
                shown = { if (onVideo) ramp(morph.progress.value, 0.85f) * (1f - cover.value) else 0f },
                scale = swell,
            ),
    ) {
    Box(stage) {
        if (showVideo) {
            VideoContent(
                state = state,
                fullscreen = false,
                interactive = interactive,
                // A tap on the shrinking video brings the player straight back.
                onInactiveTap = { state.expanded = true },
                onCollapse = onCollapse,
                onToggleFullscreen = onFullscreen,
                controlsAlpha = controlsAlpha,
                edge = if (onVideo) edge else null,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showAudio) {
            AudioOnlyStage(
                state = state,
                interactive = interactive && audio,
                onInactiveTap = { state.expanded = true },
                progress = { morph.progress.value },
                controlsAlpha = controlsAlpha,
                cover = { cover.value },
                gather = { gather.value },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    }
}

/** Audio only ↔ video: how long the audio stage takes to cover (or uncover) the picture. */
private const val AudioSwitchMs = 360

/** How far a swipe up on the open video travels before it goes fullscreen on release. */
private val FullscreenPull = 64.dp

// ── Account actions (signed in) ────────────────────────────────────────────────
// Subscribe + bell: SubscribeWithBell (Bell.kt), shared with the channel page.

/**
 * The action row: like | dislike, Save and Playlist (signed in), then Share (GitHub issue #19; signed out
 * it's the whole row). It runs edge to edge inside so a long like count scrolls it sideways instead of squeezing
 * the buttons, and the like sparks still have room to fly.
 */
@Composable
private fun PlayerActions(state: PlayerState) {
    var advertOpen by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Narrow cover screens (~337 dp) and Book half-panes (~336 dp) fit all 5 action pills cleanly
        // without slicing the 5th button at the fold/edge when horizontal pill padding is slightly tighter.
        val compact = maxWidth < 340.dp
        val pillPad = if (compact) 11.dp else 16.dp
        Row(
            Modifier
                .padding(top = 14.dp)
                .bleed(20.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AccountActions(state, horizontalPadding = pillPad)
            val context = LocalContext.current
            val item = state.current
            ActionPill(
                icon = Icons.Rounded.Share,
                label = null,
                active = false,
                flourish = null,
                shape = RoundedCornerShape(22.dp),
                description = stringResource(R.string.player_share),
                horizontalPadding = pillPad,
            ) { item?.let { shareLink(context, "${TekuZone.BASE_URL}/video/${it.id}", it.title) } }
            ActionPill(
                icon = Icons.Rounded.Campaign,
                label = null,
                active = false,
                flourish = null,
                shape = RoundedCornerShape(22.dp),
                description = "この動画を広告する",
                horizontalPadding = pillPad,
            ) {
                if (!Account.signedIn) {
                    state.actionMessage = "広告するにはログインが必要です"
                } else if (item != null) {
                    advertOpen = true
                }
            }
            ActionPill(
                icon = Icons.Rounded.Flag,
                label = null,
                active = false,
                flourish = null,
                shape = RoundedCornerShape(22.dp),
                description = "この動画を通報",
                horizontalPadding = pillPad,
            ) {
                item?.let { ReportState.open(ReportTarget(ReportTargetType.Video, it.id, it.title)) }
            }
            val dlId = item?.id
            val isDownloaded = dlId != null && OfflineDownloads.isDownloaded(dlId)
            val dlProgress = dlId?.let { OfflineDownloads.progress[it] }
            ActionPill(
                icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                label = when {
                    dlProgress != null -> "${(dlProgress * 100).toInt()}%"
                    isDownloaded -> "保存済"
                    else -> null
                },
                active = isDownloaded || dlProgress != null,
                flourish = null,
                shape = RoundedCornerShape(22.dp),
                description = if (isDownloaded) "オフライン保存を削除" else "オフライン保存",
                horizontalPadding = pillPad,
            ) {
                if (item != null) {
                    if (isDownloaded) {
                        OfflineDownloads.remove(item.id)
                        state.actionMessage = "オフライン保存を削除しました"
                    } else if (dlProgress == null) {
                        OfflineDownloads.enqueue(item) { msg -> state.actionMessage = msg }
                    }
                }
            }
            if (state.captions.tracks.isNotEmpty()) {
                ActionPill(
                    icon = Icons.Rounded.Subtitles,
                    label = null,
                    active = false,
                    flourish = null,
                    shape = RoundedCornerShape(22.dp),
                    description = stringResource(R.string.player_transcript),
                    horizontalPadding = pillPad,
                ) { state.sheet = PlayerSheet.Transcript }
            }
        }
    }
    if (advertOpen) {
        state.current?.let { video ->
            AdvertSheet(state = state, video = video, onDismiss = { advertOpen = false })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AdvertSheet(state: PlayerState, video: VideoItem, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var userPoints by remember { mutableStateOf<Int?>(null) }
    var pointsText by remember { mutableStateOf("100") }
    var comment by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(video.id) {
        runCatching { InnerTube.advertPoints() }
            .onSuccess { userPoints = it }
            .onFailure { userPoints = 0 }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                "この動画を広告する",
                fontFamily = RoundedHeavy,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 21.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                video.title,
                color = c.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.primaryContainer)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Campaign, null, tint = c.onPrimaryContainer, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "所持ポイント",
                    color = c.onPrimaryContainer,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    userPoints?.let { "${it} pt" } ?: "読込中…",
                    color = c.onPrimaryContainer,
                    fontFamily = RoundedHeavy,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                )
            }

            Spacer(Modifier.height(16.dp))
            Text("使用ポイント", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surfaceContainerHigh)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (pointsText.isEmpty()) {
                    Text("ポイント数を入力", color = c.onSurfaceVariant, fontSize = 15.sp)
                }
                BasicTextField(
                    value = pointsText,
                    onValueChange = { v -> pointsText = v.filter { it.isDigit() }.take(7); errorMsg = null },
                    singleLine = true,
                    textStyle = TextStyle(color = c.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(50 to "50pt (応援)", 100 to "100pt (1日)", 300 to "300pt (3日)", 500 to "500pt (5日)").forEach { (pt, label) ->
                    val selected = pointsText == pt.toString()
                    Box(
                        Modifier
                            .pressable { pointsText = pt.toString(); errorMsg = null }
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) c.primary else c.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            label,
                            color = if (selected) c.onPrimary else c.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "100pt = 1日間広告として掲示。100pt未満は応援コメントとして投稿されます。",
                color = c.onSurfaceVariant,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )

            Spacer(Modifier.height(14.dp))
            Text("宣伝コメント（任意）", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surfaceContainerHigh)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (comment.isEmpty()) {
                    Text("コメントを入力（最大200文字）", color = c.onSurfaceVariant, fontSize = 14.sp)
                }
                BasicTextField(
                    value = comment,
                    onValueChange = { comment = it.take(200); errorMsg = null },
                    textStyle = TextStyle(color = c.onSurface, fontSize = 14.sp, lineHeight = 20.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (errorMsg != null) {
                Spacer(Modifier.height(10.dp))
                Text(errorMsg!!, color = c.error, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(18.dp))
            val pts = pointsText.toIntOrNull() ?: 0
            val canSubmit = !submitting && pts > 0 && (userPoints == null || pts <= userPoints!!)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .pressable(enabled = canSubmit) {
                        val available = userPoints ?: 0
                        if (pts > available) {
                            errorMsg = "所持ポイント（${available}pt）を超えています"
                            return@pressable
                        }
                        submitting = true
                        errorMsg = null
                        scope.launch {
                            runCatching { InnerTube.createAdvert(video.id, pts, comment.trim()) }
                                .onSuccess { msg ->
                                    submitting = false
                                    state.actionMessage = msg
                                    StreamCache.invalidate(video.id)
                                    state.comments.load(video.id)
                                    onDismiss()
                                }
                                .onFailure { e ->
                                    submitting = false
                                    errorMsg = e.message ?: "広告の出稿に失敗しました"
                                }
                        }
                    }
                    .clip(CircleShape)
                    .background(if (canSubmit) c.primary else c.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                if (submitting) {
                    CircularProgressIndicator(color = c.onPrimary, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                } else {
                    Text(
                        if (pts in 1..99) "応援コメントを出す" else "広告を出す",
                        color = if (canSubmit) c.onPrimary else c.onSurfaceVariant,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }
}

/** Lays the content out [x] wider on each side than the parent's padding allows. */
private fun Modifier.bleed(x: androidx.compose.ui.unit.Dp) = layout { measurable, constraints ->
    val extra = (x * 2).roundToPx()
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra),
    )
    layout(placeable.width - extra, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** Clickable chips for 原曲 (`sources`), 素材 (`characters`), and タグ (`tags`) that jump to Search. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun VideoMetadataChips(details: VideoDetails, state: PlayerState) {
    val sources = details.sources
    val characters = details.characters
    val tags = details.tags
    if (sources.isEmpty() && characters.isEmpty() && tags.isEmpty() && !Account.signedIn) return
    LaunchedEffect(characters) {
        if (characters.isNotEmpty()) CharacterImages.ensureLoaded()
    }
    var editingTags by remember(details.item.id) { mutableStateOf(false) }
    var addDialogOpen by remember(details.item.id) { mutableStateOf(false) }
    var newTagText by remember(details.item.id) { mutableStateOf("") }
    val searchTag = LocalTagSearch.current
    val c = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        sources.forEach { src ->
            MetaSearchChip(
                label = src,
                bg = c.secondaryContainer,
                fg = c.onSecondaryContainer,
                onClick = { searchTag("曲:$src") },
            )
        }
        characters.forEach { ch ->
            MetaSearchChip(
                label = ch,
                bg = c.tertiaryContainer,
                fg = c.onTertiaryContainer,
                bgImage = CharacterImages.urlFor(ch),
                onClick = { searchTag("素材:$ch") },
            )
        }
        tags.forEach { tag ->
            MetaSearchChip(
                label = "#$tag",
                bg = c.surfaceContainerHigh,
                fg = c.primary,
                editing = editingTags,
                onRemove = { state.removeTag(tag) },
                onClick = {
                    if (editingTags) state.removeTag(tag) else searchTag("タグ:$tag")
                },
            )
        }
        // Group the "+ 追加" chip and the trailing edit button into a single FlowRow item so
        // FlowRow's spacedBy(6.dp) never holds a phantom 6 dp gap around an exiting 0 px
        // AnimatedVisibility child (which caused the edit button to snap left after exit ended).
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(
                visible = editingTags,
                enter = expandHorizontally(
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                    expandFrom = Alignment.End,
                ) + fadeIn(tween(180)),
                exit = shrinkHorizontally(
                    animationSpec = spring(dampingRatio = 1f, stiffness = 500f),
                    shrinkTowards = Alignment.End,
                ) + fadeOut(tween(130)),
            ) {
                Box(modifier = Modifier.padding(end = 6.dp)) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .pressable(pressedScale = 0.94f) {
                                newTagText = ""
                                addDialogOpen = true
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = "タグを追加",
                                tint = c.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                "追加",
                                color = c.onPrimaryContainer,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
            val editBg by animateColorAsState(if (editingTags) c.primary else c.surfaceContainerHigh, label = "tagEditBg")
            val editTint by animateColorAsState(if (editingTags) c.onPrimary else c.onSurfaceVariant, label = "tagEditTint")
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .pressable(pressedScale = 0.92f) {
                        if (!Account.signedIn) {
                            state.actionMessage = "タグを編集するにはログインが必要です"
                        } else {
                            editingTags = !editingTags
                        }
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(editBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (editingTags) Icons.Rounded.Check else Icons.Rounded.Edit,
                    contentDescription = if (editingTags) "タグ編集を完了" else "タグを編集",
                    tint = editTint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }

    if (addDialogOpen) {
        ModalBottomSheet(
            onDismissRequest = { addDialogOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = c.surfaceContainerLow,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text(
                    "タグを追加",
                    fontFamily = RoundedHeavy,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.surfaceContainerHigh)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (newTagText.isEmpty()) {
                        Text("新しいタグ名を入力", color = c.onSurfaceVariant, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = newTagText,
                        onValueChange = { newTagText = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = c.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(16.dp))
                val canAdd = newTagText.trim().isNotEmpty()
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(if (canAdd) c.primary else c.surfaceContainerHighest)
                        .pressable(enabled = canAdd) {
                            val tagToAdd = newTagText.trim()
                            addDialogOpen = false
                            state.addTag(tagToAdd)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "追加する",
                        color = if (canAdd) c.onPrimary else c.onSurfaceVariant,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaSearchChip(
    label: String,
    bg: Color,
    fg: Color,
    bgImage: String? = null,
    editing: Boolean = false,
    onRemove: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val endPad by animateDpAsState(
        targetValue = when {
            editing && onRemove != null -> 8.dp
            bgImage != null -> 18.dp
            else -> 12.dp
        },
        animationSpec = spring(dampingRatio = 1f, stiffness = 500f),
        label = "chipEndPad",
    )
    Box(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .pressable(pressedScale = 0.96f, onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (bgImage != null) {
            AsyncImage(
                model = bgImage,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterEnd,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(width = 40.dp, height = 30.dp)
                    .padding(end = 2.dp)
                    .graphicsLayer { alpha = 0.42f },
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = 12.dp,
                end = endPad,
                top = 6.dp,
                bottom = 6.dp,
            ),
        ) {
            Text(
                text = label,
                color = fg,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AnimatedVisibility(
                visible = editing && onRemove != null,
                enter = expandHorizontally(
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                    expandFrom = Alignment.End,
                ) + fadeIn(tween(180)),
                exit = shrinkHorizontally(
                    animationSpec = spring(dampingRatio = 1f, stiffness = 500f),
                    shrinkTowards = Alignment.End,
                ) + fadeOut(tween(130)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(5.dp))
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(fg.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "削除",
                            tint = fg,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Techniclip Zone 3軸評価 (音声・映像・発想) + 再生リスト保存. */
@Composable
private fun AccountActions(state: PlayerState, horizontalPadding: Dp = 16.dp) {
    val ratings = state.details?.ratings ?: VideoRatings()
    val rated = state.details?.ratedCategories ?: RatedCategories()

    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        ActionPill(
            icon = Icons.Rounded.MusicNote,
            label = "${ratings.audio}",
            active = rated.audio,
            flourish = Flourish.Pop,
            labelRollsUp = true,
            shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp, topEnd = 7.dp, bottomEnd = 7.dp),
            description = "音声を評価",
            horizontalPadding = horizontalPadding,
        ) { state.toggleRate("audio") }

        ActionPill(
            icon = Icons.Rounded.Movie,
            label = "${ratings.visual}",
            active = rated.visual,
            flourish = Flourish.Pop,
            labelRollsUp = true,
            shape = RoundedCornerShape(7.dp),
            description = "映像を評価",
            horizontalPadding = horizontalPadding,
        ) { state.toggleRate("visual") }

        ActionPill(
            icon = Icons.Rounded.Lightbulb,
            label = "${ratings.idea}",
            active = rated.idea,
            flourish = Flourish.Pop,
            labelRollsUp = true,
            shape = RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp, topEnd = 22.dp, bottomEnd = 22.dp),
            description = "発想を評価",
            horizontalPadding = horizontalPadding,
        ) { state.toggleRate("idea") }
    }

    if (Account.signedIn) {
        ActionPill(
            icon = Icons.Rounded.LibraryAdd,
            label = null,
            active = false,
            flourish = null,
            shape = RoundedCornerShape(22.dp),
            description = stringResource(R.string.player_save_to_playlist),
            horizontalPadding = horizontalPadding,
        ) { state.current?.let(state::openPlaylists) }
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String?,
    active: Boolean,
    /** Null: a plain icon (an action with no on/off state). */
    flourish: Flourish?,
    shape: androidx.compose.ui.graphics.Shape,
    description: String,
    labelRollsUp: Boolean = true,
    horizontalPadding: Dp = 16.dp,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val bg by androidx.compose.animation.animateColorAsState(if (active) c.primary else c.surfaceContainerHigh, tween(220), label = "pillBg")
    val tint by androidx.compose.animation.animateColorAsState(if (active) c.onPrimary else c.onSurface, tween(220), label = "pillInk")
    Row(
        modifier = Modifier
            .squishOn(active)
            .height(44.dp)
            .pressable(onClick = onClick)
            // background(shape), not clip: the like sparks may fly past the pill's edge.
            .background(bg, shape)
            .animateContentSize(spring(dampingRatio = 0.7f, stiffness = 500f))
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (flourish == null) Icon(icon, description, tint = tint, modifier = Modifier.size(20.dp))
        else FlourishIcon(icon, description, active = active, kind = flourish, tint = tint, size = 20.dp, sparkColor = c.primary)
        if (label != null) {
            Spacer(Modifier.width(7.dp))
            RollingText(label, tint, up = labelRollsUp)
        }
    }
}

/** Brief confirmation or failure note for account actions; clears itself. */
@Composable
private fun ActionMessage(state: PlayerState, modifier: Modifier) {
    val message = state.actionMessage ?: return
    LaunchedEffect(message) {
        kotlinx.coroutines.delay(2_500)
        state.actionMessage = null
    }
    val c = MaterialTheme.colorScheme
    Box(
        modifier
            .clip(CircleShape)
            .background(c.inverseSurface)
            .padding(horizontal = 18.dp, vertical = 11.dp),
    ) { Text(message, color = c.inverseOnSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
}

// ── Mini player ────────────────────────────────────────────────────────────────

@Composable
fun MiniPlayer(state: PlayerState, onExpand: () -> Unit, modifier: Modifier = Modifier, showVideo: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val item = state.current ?: return
    val shape = RoundedCornerShape(MiniRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(MiniHeight)
            .pressable(pressedScale = 0.98f, onClick = onExpand)
            .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.18f))
            .clip(shape)
            .background(c.surfaceContainerHighest)
    ) {
        Row(Modifier.fillMaxSize().padding(start = MiniThumbStart, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // The live video, not a still. While the player is open or morphing, this slot
            // stays EMPTY: the shrinking video is on its way here, and a thumbnail already
            // sitting in the slot read as a second copy it was flying towards.
            Box(Modifier.size(width = MiniThumbWidth, height = MiniThumbHeight).clip(RoundedCornerShape(MiniThumbRadius))) {
                if (showVideo) {
                    Box(Modifier.fillMaxSize().background(Color.Black))
                    Thumbnail(item.thumbnail, Modifier.fillMaxSize(), radius = 0)
                    // The player's stage, centre-cropped to the slot (as the morph's small end
                    // shows it), with the video fitted inside: never stretched.
                    // Audio only: there is no picture, the thumbnail stands in.
                    if (!AudioOnly.enabled) {
                        Box(Modifier.fillMaxSize().aspectFit(state.stageAspect, cover = true)) {
                            LocalVideoSurface.current(Modifier.fillMaxSize().aspectFit(state.videoAspect).hideStaleVideo(state))
                        }
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            MiniDetails(state, interactive = true)
        }
    }
}

/**
 * Everything right of the mini-player's video: title, channel, play/pause, close, and the
 * progress bar. Shared by the real mini-player and the morph's look-alike ([interactive]
 * false: drawn only, touches go to the real one underneath).
 */
@Composable
private fun RowScope.MiniDetails(state: PlayerState, interactive: Boolean) {
    val c = MaterialTheme.colorScheme
    val item = state.current ?: return
    Box(Modifier.weight(1f).fillMaxHeight()) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.channel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            MorphPlayButton(
                playing = state.isPlaying,
                buffering = state.isBuffering,
                size = 46.dp,
                container = c.primary,
                content = c.onPrimary,
                enabled = interactive,
                onClick = state::togglePlay,
            )
            Box(Modifier.size(40.dp).pressable(enabled = interactive, onClick = state::close), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, stringResource(R.string.player_close), tint = c.onSurfaceVariant)
            }
        }
        val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
        Box(
            Modifier.align(Alignment.BottomStart).padding(end = 96.dp, bottom = 7.dp)
                .fillMaxWidth().height(4.dp).clip(CircleShape).background(c.primary.copy(alpha = 0.18f)),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress).clip(CircleShape).background(c.primary))
        }
    }
}

/**
 * The mini-player's details, drawn inside the morphing page: always just right of the
 * shrinking video and centred on it, fading in over the last 30% of the collapse (out over
 * the first 30% of an open). At progress 0 they sit exactly where the real mini-player's
 * are, so the handoff is invisible.
 */
@Composable
private fun MorphingMiniDetails(state: PlayerState, morph: PlayerMorph) {
    val g = morph.geometry ?: return
    Row(
        Modifier
            // Laid out per frame (this small row only, no recomposition): it spans from the
            // video's right edge to the page's right edge, so the buttons hug the page while
            // it narrows, and it sits vertically centred on the video.
            .layout { measurable, _ ->
                val p = morph.progress.value
                val gap = 12.dp.toPx()
                val f = g.videoFrame(g.stage.size, p)
                val start = g.stage.left + f.offset.x + f.scale * f.window.right + gap
                val videoCenterY = g.stage.top + f.offset.y + f.scale * f.window.center.y
                val frameRight = lerpF(g.miniCard.right, g.screen.width, p)
                val width = (frameRight - 8.dp.toPx() - start).coerceAtLeast(0f).toInt()
                val height = MiniHeight.roundToPx()
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(width, height))
                layout(width, height) {
                    placeable.placeRelative(start.toInt(), (videoCenterY - height / 2f).toInt())
                }
            }
            .graphicsLayer { alpha = 1f - ramp(morph.progress.value, 0f, 0.3f) },
        verticalAlignment = Alignment.CenterVertically,
    ) { MiniDetails(state, interactive = false) }
}
