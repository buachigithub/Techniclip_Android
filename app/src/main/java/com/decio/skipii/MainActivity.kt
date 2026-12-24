package com.decio.skipii

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import java.lang.ref.WeakReference
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.xr.compose.material3.EnableXrComponentOverrides
import androidx.xr.compose.material3.ExperimentalMaterial3XrApi
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    /** Below Android 13 the picked language is applied per window (AppLanguage). */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 13+ rebuilds the window after a change in Settings › Apps › Skipii › Language too.
        AppLanguage.refresh()
        // One window at a time (one player, one video texture): a newer one closes the one before.
        // That's a bubble opened while the app is open, or the app opened from Home while it sits
        // in a bubble (the bubble then goes away). Its task goes too, so Recents keeps no stale card;
        // PlaybackService.onTaskRemoved sees this window still open and plays on.
        current?.get()?.takeIf { it !== this && !it.isFinishing }?.finishAndRemoveTask()
        current = WeakReference(this)
        enableEdgeToEdge()
        // The media notification (and its lock-screen controls) needs this on Android 13+.
        // On Android XR, launching GrantPermissionsActivity synchronously during onCreate blocks
        // the initial Full Space scene transaction; defer it until after the spatial UI settles.
        if (Build.VERSION.SDK_INT >= 33 &&
            !isXrDevice() &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        NewVideos.takeVideo(intent)?.let { NewVideos.opening = it }
        LiveControls.takeOpen(intent)
        AppDeepLinks.consume(intent)
        setContent { SkipiiTheme { XrAppHost() } }
    }

    /** A new-video notification tapped while this window is open (singleTop). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        NewVideos.takeVideo(intent)?.let { NewVideos.opening = it }
        LiveControls.takeOpen(intent)
        AppDeepLinks.consume(intent)
    }

    override fun onStart() {
        super.onStart()
    }

    override fun onResume() {
        super.onResume()
    }

    override fun onDestroy() {
        if (current?.get() === this) current = null
        super.onDestroy()
    }

    companion object {
        private var current: WeakReference<MainActivity>? = null

        /** The task of the app's open window; null when there's none (closed, or on its way out). */
        fun openTaskId(): Int? = current?.get()?.takeUnless { it.isFinishing || it.isDestroyed }?.taskId
    }
}

enum class Tab(@StringRes val labelRes: Int, val icon: ImageVector, val selectedIcon: ImageVector) {
    Home(R.string.app_tab_home, Icons.Outlined.Home, Icons.Rounded.Home),
    Subscriptions(R.string.app_tab_subscriptions, Icons.Outlined.Subscriptions, Icons.Rounded.Subscriptions),
    Shorts(R.string.app_tab_shorts, Icons.Outlined.SlowMotionVideo, Icons.Rounded.SlowMotionVideo),
    Search(R.string.app_tab_search, Icons.Rounded.Search, Icons.Rounded.Search),
    Library(R.string.app_tab_library, Icons.Outlined.VideoLibrary, Icons.Rounded.VideoLibrary);

    /** The label in the app's current language (resolved on each read, never kept). */
    val label: String get() = str(labelRes)
}

// The mini-player floats 8 dp above the nav pill (NavBar.kt), capped at 368 dp, centered.
private val MiniWidth = 368.dp
private val MiniGap = 8.dp

@OptIn(ExperimentalMaterial3XrApi::class)
@Composable
private fun XrAppHost() {
    EnableXrComponentOverrides {
        SkipiiApp()
    }
}

@Composable
fun SkipiiApp() {
    val c = MaterialTheme.colorScheme
    val player = rememberPlayerState()
    val scope = rememberCoroutineScope()
    val search = remember { SearchState(scope) }
    val appContext = LocalContext.current.applicationContext
    val lib = remember { LibraryData(scope, appContext) }
    LaunchedEffect(Account.signedIn) { if (Account.signedIn) lib.warmUp() }
    var signingIn by remember { mutableStateOf(false) }
    // Settings (Settings.kt): a page over the app, from the header avatar. Saveable: picking a language rebuilds the window.
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var openPlaylist by remember { mutableStateOf<PlaylistRef?>(null) }
    var openChannel by rememberSaveable { mutableStateOf<String?>(null) }
    var deepLinkCollab by remember { mutableStateOf<CollaborationEvent?>(null) }
    // Kept after closing so the page can slide out with its content.
    var channelState by remember { mutableStateOf(openChannel?.let { ChannelState(it, scope) }) }
    val playlistFeed = remember(openPlaylist?.id) { openPlaylist?.let { lib.playlistFeed(it.id) } }
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    // Shorts: its own feed and players; ‹ (and Back) return to the tab it was opened from.
    // One per process (SkipiiApplication), so its bank keeps filling with no window open.
    val shorts = (LocalContext.current.applicationContext as SkipiiApplication).shorts
    // A window rebuilt for a new screen (a fold the manifest's configChanges don't cover) carries on
    // with the same short: leave() would move past it.
    val host = LocalContext.current as Activity
    // Big screens (Adaptive.kt): the rail, grids and the two-pane player once the window is wide.
    val windowLayout = rememberWindowLayout(host)
    val wide = windowLayout.wide
    // A TV (Tv.kt): the remote drives everything, and the open player is always TvPlayer, across the screen.
    val tv = windowLayout.tv
    // Android XR Full Space (Xr.kt): spatial panels and floating Orbiters in 3D space.
    val spatialUi = windowLayout.spatialUi
    DisposableEffect(shorts) { onDispose { if (!host.isChangingConfigurations) shorts.leave() } }
    var shortsFrom by rememberSaveable { mutableStateOf(Tab.Home) }
    // A short tapped on a channel page plays in Shorts among that channel's shorts; ‹ / Back return to
    // that page. [shortsListOnTab]: it was opened from Shorts itself (the channel page over a short).
    var shortsBackTo by rememberSaveable { mutableStateOf<String?>(null) }
    var shortsListOnTab by rememberSaveable { mutableStateOf(false) }
    // A playlist opened from a channel page goes over it (else the channel goes over the playlist).
    var playlistOverChannel by remember { mutableStateOf(false) }
    // A new-video notification's tap: that video opens in the player (leaving Shorts, as a channel page's video does).
    LaunchedEffect(NewVideos.opening) {
        val video = NewVideos.opening ?: return@LaunchedEffect
        NewVideos.opening = null
        settingsOpen = false
        if (tab == Tab.Shorts) tab = shortsFrom
        player.open(video)
    }
    // The live activity's tap (LiveActivity.kt): the player opens on what's playing, once the controller has it back.
    LaunchedEffect(LiveControls.openPlayer, player.current) {
        if (!LiveControls.openPlayer) return@LaunchedEffect
        val video = player.current ?: return@LaunchedEffect
        LiveControls.openPlayer = false
        settingsOpen = false
        if (tab == Tab.Shorts) tab = shortsFrom
        player.open(video)
    }
    // Android App Links (https://zone.techniclip.com/..., tekuzone://...): route directly in-app.
    LaunchedEffect(AppDeepLinks.pending) {
        val target = AppDeepLinks.pending ?: return@LaunchedEffect
        AppDeepLinks.pending = null
        settingsOpen = false
        signingIn = false
        when (target) {
            is AppDeepLinks.Target.Video -> {
                if (tab == Tab.Shorts) tab = shortsFrom
                val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { StreamCache.getOrLoad(target.id).details.item }.getOrNull()
                }
                val video = loaded ?: VideoItem(
                    id = target.id,
                    title = "読み込み中...",
                    channel = "",
                    channelUrl = null,
                    thumbnail = "${TekuZone.BASE_URL}/thumbnails/${target.id}.jpg",
                    avatar = null,
                    durationSec = 0L,
                    views = -1L,
                    uploaded = null,
                )
                player.open(video)
            }
            is AppDeepLinks.Target.User -> {
                if (tab == Tab.Shorts) tab = shortsFrom
                val url = "${TekuZone.BASE_URL}/user/${target.username}"
                player.sheet = null
                player.expanded = false
                if (channelState?.url != url) channelState = ChannelState(url, scope)
                playlistOverChannel = false
                openChannel = url
            }
            is AppDeepLinks.Target.Collaboration -> {
                if (tab == Tab.Shorts) tab = shortsFrom
                val event = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { InnerTube.collaborationDetail(target.id) }.getOrNull()
                }
                if (event != null) {
                    deepLinkCollab = event
                } else {
                    player.actionMessage = "合作情報を読み込めませんでした"
                }
            }
            is AppDeepLinks.Target.Playlist -> {
                if (tab == Tab.Shorts) tab = shortsFrom
                player.sheet = null
                player.expanded = false
                playlistOverChannel = false
                openPlaylist = PlaylistRef(target.id, "マイリスト", null, null)
            }
            AppDeepLinks.Target.Shorts -> {
                if (ShortsSetting.enabled) {
                    if (tab != Tab.Shorts) shortsFrom = tab
                    openPlaylist = null
                    openChannel = null
                    tab = Tab.Shorts
                }
            }
            is AppDeepLinks.Target.Qr -> {
                QrScannerState.showWithCode(target.code)
            }
        }
    }
    // Bumped when the already-selected tab is tapped; that tab's list scrolls to the top.
    val scrollToTop = remember { mutableStateMapOf<Tab, Int>() }
    val reduced = rememberReducedMotion()
    val morph = remember { PlayerMorph(scope) { expanded -> player.expanded = expanded } }
    // Folding or unfolding never sends the open video back to the mini-player: if the window is
    // rebuilt (the service plays on), the player opens again at once, without the morph, as soon
    // as the controller has the video back.
    var savedExpanded by rememberSaveable { mutableStateOf(false) }
    var reopening by remember { mutableStateOf(savedExpanded) }
    LaunchedEffect(player.controller) {
        if (player.controller == null || !reopening) return@LaunchedEffect
        if (player.current != null) { morph.progress.snapTo(1f); player.expanded = true }
        reopening = false
    }
    LaunchedEffect(player.expanded) { if (!reopening) savedExpanded = player.expanded }

    // The screen stays on while a video plays (full player, mini-player or fullscreen);
    // paused, the normal timeout applies again. Only affects the visible window.
    val rootView = LocalView.current
    DisposableEffect(player.isPlaying, shorts.playing) {
        rootView.keepScreenOn = player.isPlaying || shorts.playing
        onDispose { rootView.keepScreenOn = false }
    }

    // Opening the player drops any text focus (the search box behind it), so the keyboard
    // can't come back over the video.
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(player.expanded) {
        if (player.expanded) { focusManager.clearFocus(force = true); keyboard?.hide() }
    }

    // Off screen (app in background, screen locked): audio only.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                // Not for a window being rebuilt (fold / unfold): the video track would go off and back on.
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> if (!host.isChangingConfigurations) {
                    player.setBackground(true); shorts.setForeground(false); LiveControls.setOnScreen(false)
                }
                androidx.lifecycle.Lifecycle.Event.ON_START -> { player.setBackground(false); shorts.setForeground(true); LiveControls.setOnScreen(true) }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // As in Castii: at least 8 dp off the bottom, and extra clearance above a three-button bar.
    val stackBottom = navBottom.coerceAtLeast(8.dp) +
        if (WindowInsets.tappableElement.asPaddingValues().calculateBottomPadding() > 0.dp) 10.dp else 0.dp
    var optionsFor by remember { mutableStateOf<VideoItem?>(null) }
    // On Shorts the app's video waits, paused, out of sight (no mini-player).
    val hasMini = player.current != null && tab != Tab.Shorts
    // Lists scroll fully clear of the floating nav (and mini-player when present). A wide window
    // has the rail instead of the nav; in XR Full Space the rail and mini-player float in Orbiters.
    val contentPadding = when {
        spatialUi -> PaddingValues(bottom = 24.dp)
        wide -> PaddingValues(bottom = stackBottom + (if (hasMini) MiniHeight + MiniGap else 0.dp) + 16.dp)
        else -> PaddingValues(
            bottom = stackBottom + NavHeight + (if (hasMini) MiniHeight + MiniGap else 0.dp) + 16.dp,
        )
    }
    // On a wide window the pages start right of the rail (none on Shorts or XR Full Space, where the rail is an Orbiter).
    val railStart = WindowInsets.safeDrawing.only(WindowInsetsSides.Start).asPaddingValues().calculateStartPadding(LayoutDirection.Ltr)
    val showRail = wide && !spatialUi && tab != Tab.Shorts
    val pagesStart = if (showRail) RailWidth + railStart else 0.dp

    // Fullscreen is whenever the open player is shown in landscape (rotation or button).
    val activity = LocalContext.current as Activity
    val orientation = rememberOrientationController(activity as ComponentActivity)
    val playerOpen = player.current != null && player.expanded
    // In split screen this is the pane's shape, not the phone's. On a near-square screen it's how the
    // screen is turned: its window's shape says nothing there. A Z Flip's cover screen (720 × 748) never
    // turns, but its window came out wider than tall, so the open player was always fullscreen and the
    // exit button (asking for portrait) couldn't undo it (Z Flip 6 user, 2026-11-04).
    val config = LocalConfiguration.current
    val windowLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val landscape = remember(windowLandscape, config.screenWidthDp, config.screenHeightDp, config.densityDpi, orientation.multiWindow) {
        if (!orientation.multiWindow && activity.onSquareScreen()) activity.turnedSideways() else windowLandscape
    }
    // Audio only has no picture to go fullscreen with: the open player stays portrait.
    // Shorts can also rotate to landscape on demand or when the phone turns sideways.
    orientation.Bind((playerOpen && !AudioOnly.enabled) || tab == Tab.Shorts, landscape)
    val pip = remember(activity) { PipController(activity) }
    // Closing the picture-in-picture window pauses (expanding it just comes back).
    pip.Bind(onClosed = { player.controller?.pause() })
    // Leaving the app mid-video floats it (Settings › Playback, off unless turned on; #42).
    pip.AutoEnter(AutoPip.on && player.isPlaying && player.current != null && !AudioOnly.enabled, player.videoAspect)
    // The PiP window can be any shape: hold whatever was showing when it opened.
    val fullscreenBeforePip = remember { mutableStateOf(false) }
    // Tabletop (an open foldable stood half open, Tabletop.kt): the open player is the video on the top
    // half and the black deck on the bottom half, in place of the page and of fullscreen.
    val tabletop = windowLayout.tabletopY != null && playerOpen && !pip.active
    val showFullscreen = !tabletop && !tv && if (pip.active) fullscreenBeforePip.value else orientation.showsFullscreen(playerOpen, landscape)
    SideEffect { if (!pip.active) fullscreenBeforePip.value = showFullscreen }
    LaunchedEffect(showFullscreen) { player.fullscreen = showFullscreen }
    SystemBarsHidden(showFullscreen || tabletop || (tv && playerOpen) || (tab == Tab.Shorts && landscape))
    // A vertical video's fullscreen stays upright, and every video's on a near-square phone (Fullscreen.kt).
    fun toggleFullscreen() = if (showFullscreen) orientation.exitFullscreen() else orientation.enterFullscreen(vertical = player.videoAspect < 1f)

    fun showChannel(url: String) {
        // From the player: minimize it so the channel page is visible.
        player.sheet = null
        player.expanded = false
        shorts.commentsOpen = false
        if (channelState?.url != url) channelState = ChannelState(url, scope)
        playlistOverChannel = false
        openChannel = url
    }

    /** A channel's short tapped: Shorts plays the channel's list from it, the page waits for ‹ / Back. */
    fun openShorts(list: ShortsList) {
        shortsBackTo = openChannel
        shortsListOnTab = tab == Tab.Shorts
        openChannel = null
        shorts.openList(list)
        if (tab != Tab.Shorts) { shortsFrom = tab; tab = Tab.Shorts }
    }

    /** ‹ / Back on Shorts: to the tab it was opened from, or back to the channel page a short came from. */
    fun leaveShorts() {
        val back = shortsBackTo
        shortsBackTo = null
        when {
            back == null -> tab = shortsFrom
            // From another tab: leave() puts the feed back; the channel page shows over that tab again.
            !shortsListOnTab -> { tab = shortsFrom; showChannel(back) }
            // From the channel page over a short: the page covers the feed's short again (paused first).
            else -> { showChannel(back); shorts.cover(true); shorts.closeList() }
        }
    }

    // Shorts on a TV: the short and its glass bar's Like, so the remote can go between them.
    val shortFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val shortsBarFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var tvPlayerWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(tv && playerOpen) {
        if (tv && playerOpen) tvPlayerWasOpen = true
        // Closing it puts the remote back on the card that opened the video (if it's still there).
        else if (tvPlayerWasOpen) { tvPlayerWasOpen = false; TvFocusMemory.opener?.focusWhenReady() }
    }
    BackHandler(enabled = player.expanded) { player.expanded = false }
    BackHandler(enabled = !player.expanded && tab != Tab.Home && openPlaylist == null) { if (tab == Tab.Shorts) leaveShorts() else tab = Tab.Home }
    BackHandler(enabled = !player.expanded && openPlaylist != null) { openPlaylist = null }
    BackHandler(enabled = signingIn) { signingIn = false }
    BackHandler(enabled = !player.expanded && openChannel != null && !(playlistOverChannel && openPlaylist != null)) { openChannel = null }
    BackHandler(enabled = tab == Tab.Shorts && shorts.commentsOpen) { shorts.commentsOpen = false }
    // Registered last so it wins: in fullscreen, Back returns to the portrait player first.
    BackHandler(enabled = showFullscreen) { orientation.exitFullscreen() }

    // The open player's bar (PlayerBar.kt): its tools card / quality list close on Back, on a
    // tap anywhere else, and whenever the player stops being the open portrait page.
    val playerBar = remember { PlayerBarState(scope) }
    BackHandler(enabled = playerBar.isOpen && playerOpen && !showFullscreen) { playerBar.closeAll() }
    LaunchedEffect(playerOpen, showFullscreen, player.sheet) {
        if (!playerOpen || showFullscreen || player.sheet != null) playerBar.closeAll()
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val density = LocalDensity.current
    // 1 while Settings is open: the tab bar and mini-player sink out of sight, as Moodii's bar does under a page.
    val settingsAway by animateFloatAsState(if (settingsOpen) 1f else 0f, if (reduced) snap() else MoodiiSpatial(), label = "settingsAway")

    // Shorts (Shorts.kt) play on their own players: the app's video pauses on the way in and
    // carries on, from the same spot in the mini-player, on the way out (Derek, 2026-10-28).
    // One progress turns the tab bar into the glass bar: 620 ms in, 460 ms out, both moving at once.
    val shortsMorph = remember { androidx.compose.animation.core.Animatable(if (tab == Tab.Shorts) 1f else 0f) }
    var resumeMain by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tab) {
        if (tab == Tab.Shorts) {
            resumeMain = resumeMain || player.isPlaying
            player.controller?.pause()
            player.setVideoAside(true)
            shorts.enter()
        } else if (shorts.active) {
            shortsBackTo = null
            shorts.leave()
            player.setVideoAside(false)
            if (resumeMain) player.controller?.play()
            resumeMain = false
        }
    }
    // Shorts turned off (account sheet) while it was the tab: back to where it was opened from.
    LaunchedEffect(ShortsSetting.enabled) { if (!ShortsSetting.enabled && tab == Tab.Shorts) tab = shortsFrom }
    LaunchedEffect(tab == Tab.Shorts) {
        if (tab == Tab.Shorts) shortsMorph.animateTo(1f, if (reduced) snap() else tween(ShortsEnterMs, easing = androidx.compose.animation.core.LinearEasing))
        else shortsMorph.animateTo(0f, if (reduced) snap() else tween(ShortsExitMs, easing = ShortsExitEasing))
    }
    val shortsShown by remember { derivedStateOf { shortsMorph.value > 0f } }
    SideEffect {
        StatusBarOverVideo.shorts = tab == Tab.Shorts && openChannel == null
        shorts.onMessage = { player.actionMessage = it }
        shorts.mainBusy = { player.isBuffering }
    }

    // Smooth in-panel reveal for XR Full Space so Watch <-> Home glides inside the single persistent
    // SpatialPanel without ever tearing down the panel or flashing blank.
    val xrPlayerReveal by animateFloatAsState(
        targetValue = if (spatialUi && player.current != null && player.expanded) 1f else 0f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.88f, stiffness = 420f),
        label = "xrPlayerReveal",
    )
    // Taps, back and opening a video set `expanded`; this turns that into the morph.
    // Gesture releases settle themselves and are left alone (see PlayerMorph.animateTo).
    LaunchedEffect(player.expanded, player.current?.id, spatialUi, xrPlayerReveal > 0.01f) {
        when {
            player.current == null -> morph.progress.snapTo(0f)
            // No 2D morph on a TV: the player opens across the screen and closes to the corner card at once.
            tv -> morph.progress.snapTo(if (player.expanded) 1f else 0f)
            // XR Full Space keeps morph at 1f while xrPlayerReveal animates the slide/fade out cleanly.
            spatialUi -> morph.progress.snapTo(if (player.expanded || xrPlayerReveal > 0.01f) 1f else 0f)
            else -> morph.animateTo(player.expanded, reduced)
        }
    }
    val showPlayer by remember {
        // Held until the morph has completely finished, so the video changes hands once.
        derivedStateOf { player.current != null && (player.expanded || morph.dragging || morph.progress.isRunning || morph.progress.value > 0f) }
    }

    // A tab tapped (the pill or the rail): a re-tap backs out of a playlist / channel, else scrolls to the top.
    fun selectTab(selected: Tab) {
        when {
            selected == tab && playlistOverChannel && openPlaylist != null -> openPlaylist = null
            selected == tab && openChannel != null -> openChannel = null
            selected == tab && openPlaylist != null -> openPlaylist = null
            selected == tab -> scrollToTop[selected] = (scrollToTop[selected] ?: 0) + 1
            else -> {
                if (selected == Tab.Shorts) shortsFrom = tab
                openPlaylist = null; openChannel = null; tab = selected
            }
        }
    }

    // A channel opened from Shorts sits over the short, which waits paused.
    SideEffect { shorts.cover(tab == Tab.Shorts && openChannel != null) }
    BackHandler(enabled = tab == Tab.Shorts && shorts.channelMenu) { shorts.channelMenu = false }

    // One video surface that moves between player, fullscreen and mini-player (never two
    // at once), so the picture is never rebuilt and never blinks back to the thumbnail.
    val sharedSurface = remember(player) {
        androidx.compose.runtime.movableContentOf { m: Modifier -> VideoSurface(player.controller, m) }
    }
    CompositionLocalProvider(
        // In picture-in-picture only the PiP view below shows the video.
        // In XR Full Space, each SpatialPanel/Orbiter is its own Compose Owner, so movableContentOf
        // cannot move an AndroidView LayoutNode across them; VideoSurface already reuses SharedVideoTexture.
        LocalVideoSurface provides when {
            pip.active -> NoVideoSurface
            spatialUi -> { m -> VideoSurface(player.controller, m) }
            else -> sharedSurface
        },
        LocalPictureInPicture provides pip,
        LocalVideoMenu provides { optionsFor = it },
        LocalChannelOpener provides { url -> showChannel(url) },
        LocalTagSearch provides { q ->
            player.sheet = null
            player.expanded = false
            openPlaylist = null
            openChannel = null
            tab = Tab.Search
            search.query = q
            search.submit()
        },
        LocalWindowLayout provides windowLayout,
    ) {
        @Composable
        fun MainPanelContent() {
            BoxWithConstraints(Modifier.fillMaxSize().background(c.surface)) {
                // The open player's shape on this window (PlayerUi.kt): the phone page, or on a wide window
                // Rail 3 — beside the rail on a tablet; across the whole screen, split at the fold, on an
                // open foldable (option B: More videos on the left page, the rest on the right).
                // On Android XR Full Space, XrMain puts video+details here and More videos/Comments in the companion SpatialPanel.
                val endInset = WindowInsets.safeDrawing.only(WindowInsetsSides.End).asPaddingValues().calculateEndPadding(LayoutDirection.Ltr)
                val foldLeftDp = windowLayout.foldBoundsX?.let { with(density) { it.start.toDp() } }
                val foldRightDp = windowLayout.foldBoundsX?.let { with(density) { it.endInclusive.toDp() } }
                val hingeGapDp = if (foldLeftDp != null && foldRightDp != null) (foldRightDp - foldLeftDp).coerceAtLeast(0.dp) else 0.dp
                // Keep the bottom-right mini-player cleanly inside the right half of a book-style foldable so
                // its thumbnail never straddles the vertical crease.
                val miniMaxWidth = if (foldRightDp != null) {
                    minOf(MiniWidth, (maxWidth - foldRightDp - 24.dp - endInset).coerceAtLeast(240.dp))
                } else {
                    MiniWidth
                }
                val playerLayout = when {
                    spatialUi -> PlayerLayout.XrMain
                    !wide -> PlayerLayout.Phone
                    foldLeftDp != null -> PlayerLayout.Book(foldLeftDp, hingeGap = hingeGapDp, halfOpen = windowLayout.foldHalfOpen)
                    else -> PlayerLayout.Tablet(moreWidth = ((maxWidth - RailWidth - railStart) * 0.38f).coerceIn(300.dp, 460.dp))
                }
                // The player sits right of the rail on a tablet (the rail stays to leave by); elsewhere it takes the screen.
                val playerStart = if (playerLayout is PlayerLayout.Tablet) RailWidth + railStart else 0.dp
                // How wide the video is: the left pane on a tablet or half-open book foldable, the whole screen otherwise.
                val stageWidth = when (playerLayout) {
                    is PlayerLayout.Tablet -> maxWidth - playerStart - playerLayout.moreWidth
                    is PlayerLayout.Book -> if (playerLayout.halfOpen) playerLayout.foldX else maxWidth
                    else -> maxWidth
                }
                val stageFloor = maxOf(StageMinAspect, stageWidth / (maxHeight * StageMaxHeightShare))
                SideEffect { player.stageFloor = stageFloor }
                // Both ends of the morph, computed synchronously from the current orientation's stageFloor
                // so orientation/posture changes never lag a frame with stale stage dimensions.
                val stageAspect = player.videoAspect.coerceIn(StageMinAspect, StageMaxAspect).coerceAtLeast(stageFloor)
                val geometry = remember(constraints.maxWidth, constraints.maxHeight, stackBottom, statusTop, density, stageAspect, wide, playerStart, stageWidth, endInset, miniMaxWidth) {
                    with(density) {
                        // In the player's own space (it starts [playerStart] in on a tablet).
                        val left = playerStart.toPx()
                        val w = constraints.maxWidth.toFloat() - left
                        val h = constraints.maxHeight.toFloat()
                        // Wide: the mini-player is a card in the bottom-right corner (no tab pill under it).
                        val miniBottom = if (wide) h - stackBottom.toPx() else h - (stackBottom + NavHeight + MiniGap).toPx()
                        val miniW = minOf(w - 32.dp.toPx(), miniMaxWidth.toPx())
                        val miniLeft = if (wide) w - (16.dp + endInset).toPx() - miniW else (w - miniW) / 2f
                        val miniCard = Rect(miniLeft, miniBottom - MiniHeight.toPx(), miniLeft + miniW, miniBottom)
                        val thumb = Rect(
                            Offset(miniCard.left + MiniThumbStart.toPx(), miniCard.top + (MiniHeight - MiniThumbHeight).toPx() / 2f),
                            Size(MiniThumbWidth.toPx(), MiniThumbHeight.toPx()),
                        )
                        val side = StageSideGap.toPx()
                        val stageTop = (statusTop + StageTopGap).toPx()
                        val sw = stageWidth.toPx()
                        val stage = Rect(side, stageTop, sw - side, stageTop + (sw - 2 * side) / stageAspect)
                        MorphGeometry(
                            screen = Size(w, h),
                            miniCard = miniCard,
                            miniThumb = thumb,
                            stage = stage,
                            miniRadius = MiniRadius.toPx(),
                            thumbRadius = MiniThumbRadius.toPx(),
                            stageRadius = StageRadius.toPx(),
                        )
                    }
                }
                SideEffect { morph.geometry = geometry }
                Box(Modifier.padding(start = pagesStart)) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                if (reduced) fadeIn(snap()) togetherWith fadeOut(snap())
                else (fadeIn(tween(Motion.PageEnterMs, easing = Motion.Emphasized)) +
                    slideInVertically(tween(Motion.PageRiseMs, easing = Motion.Emphasized)) { (it / 35).coerceIn(8, 24) }) togetherWith
                    fadeOut(tween(Motion.PageExitMs))
            },
            label = "tabs",
        ) { t ->
            when (t) {
                Tab.Home -> HomeScreen(
                    lib, contentPadding, onOpen = player::open, onSearch = { tab = Tab.Search },
                    onSignIn = { signingIn = true }, onAccount = { settingsOpen = true },
                    scrollToTop = scrollToTop[Tab.Home] ?: 0,
                    shortsCard = if (wide && ShortsSetting.enabled && shorts.items.isNotEmpty()) {
                        { m -> ShortsHomeCard(shorts, onOpen = { selectTab(Tab.Shorts) }, modifier = m) }
                    } else null,
                )
                Tab.Subscriptions -> SubscriptionsScreen(
                    lib, contentPadding, onOpen = player::open,
                    onSignIn = { signingIn = true }, onAccount = { settingsOpen = true },
                    scrollToTop = scrollToTop[Tab.Subscriptions] ?: 0,
                )
                Tab.Shorts -> ShortsScreen(
                    shorts, { shortsMorph.value }, overlayBottom = stackBottom + GlassHeight + 16.dp,
                    shortFocus = shortFocus, barFocus = if (tv) shortsBarFocus else null,
                    landscape = landscape,
                    onToggleOrientation = if (tv || orientation.largeScreen || windowLayout.tabletopY != null || windowLayout.xr) null else { { orientation.toggleLandscape(landscape) } },
                )
                Tab.Search -> SearchScreen(search, contentPadding, onOpen = player::open, scrollToTop = scrollToTop[Tab.Search] ?: 0)
                Tab.Library -> LibraryScreen(
                    lib, contentPadding, onOpen = player::open, onOpenPlaylist = { openPlaylist = it },
                    onSignIn = { signingIn = true }, onAccount = { settingsOpen = true },
                    scrollToTop = scrollToTop[Tab.Library] ?: 0,
                )
            }
        }

        // A playlist opens as a page over the tabs (slides in from the right).
        AnimatedVisibility(
            visible = openPlaylist != null,
            modifier = Modifier.zIndex(if (playlistOverChannel) 1f else 0f),
            enter = if (reduced) fadeIn(snap()) else slideInHorizontally(tween(340, easing = Motion.Emphasized)) { it } + fadeIn(tween(120)),
            exit = if (reduced) fadeOut(snap()) else slideOutHorizontally(tween(300, easing = Motion.Emphasized)) { it } + fadeOut(tween(220)),
        ) {
            val pl = openPlaylist
            val feed = playlistFeed
            if (pl != null && feed != null) Box(Modifier.tvPage(toRail = true)) {
                PlaylistScreen(pl, feed, contentPadding, onBack = { openPlaylist = null }, onOpen = player::open)
            }
        }

        // A channel opens the same way, over everything below the mini-player.
        AnimatedVisibility(
            visible = openChannel != null,
            enter = if (reduced) fadeIn(snap()) else slideInHorizontally(tween(340, easing = Motion.Emphasized)) { it } + fadeIn(tween(120)),
            exit = if (reduced) fadeOut(snap()) else slideOutHorizontally(tween(300, easing = Motion.Emphasized)) { it } + fadeOut(tween(220)),
        ) {
            channelState?.let { ch -> Box(Modifier.tvPage(toRail = true)) {
                ChannelScreen(
                    ch, contentPadding, onBack = { openChannel = null },
                    // A video from a channel opened in Shorts plays in the app's player: Shorts closes.
                    onOpen = { v -> if (tab == Tab.Shorts) tab = shortsFrom; player.open(v) },
                    onOpenShorts = ::openShorts,
                    onOpenPlaylist = { playlistOverChannel = true; openPlaylist = it },
                    onMessage = { player.actionMessage = it },
                )
            } }
        }

        }
        // Wide windows: the tabs in a rail down the left (Rail.kt). Under the player, which covers it
        // on an open foldable and stands beside it on a tablet.
        if (showRail) {
            NavRail(
                selected = tab,
                tabs = Tab.entries.filter { it != Tab.Shorts || ShortsSetting.enabled },
                onSelect = { t -> if (player.expanded) player.expanded = false; selectTab(t) },
                modifier = Modifier.graphicsLayer { alpha = 1f - settingsAway },
            )
        }

        // Ledgii's bottom vignette: the page color fades in over the last 130 dp (plus the
        // system bar), so content dissolves behind the mini-player and tab bar instead of
        // running hard into them. Drawn only — it never intercepts touches.
        val pageColor = c.surface
        val vignette = remember(pageColor) { vignetteBrush(pageColor, opaqueAtTop = false) }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(navBottom + 130.dp)
                // Not over a short: the video runs to the screen's edge.
                .graphicsLayer { alpha = 1f - shortsMorph.value }
                .drawBehind { drawRect(vignette) },
        )
        // Swiping home from here never scrolls the page (the tab bar above still wins its taps).
        BottomGestureGuard(Modifier.align(Alignment.BottomCenter))

        if (hasMini && !spatialUi) {
            // Swipe up expands (the morph); swipe down follows the finger and, past a
            // threshold or with a flick, slides the mini-player away and stops playback.
            val dismiss = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(player.current?.id) { dismiss.snapTo(0f) }
            val dismissDistance = with(density) { 56.dp.toPx() }
            MiniPlayer(
                player,
                onExpand = { player.expanded = true },
                showVideo = !showPlayer && !showFullscreen,
                modifier = Modifier
                    // Wide: a card in the bottom-right corner (no tab pill under it; the rail has the tabs).
                    .align(if (wide) Alignment.BottomEnd else Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp + if (wide) endInset else 0.dp, bottom = if (wide) stackBottom else stackBottom + NavHeight + MiniGap)
                    .widthIn(max = miniMaxWidth)
                    // Fades as the video grows out of it; slides and fades as it's dismissed.
                    .graphicsLayer {
                        translationY = dismiss.value + settingsAway * (MiniHeight + MiniGap + NavHeight + stackBottom + 24.dp).toPx()
                        // Hidden for the whole morph: the shrinking page draws the mini-player
                        // itself (it stays touchable underneath, so taps still work mid-collapse).
                        alpha = (if (showPlayer) 0f else 1f) * (1f - (dismiss.value / (dismissDistance * 1.6f)).coerceIn(0f, 1f)) * (1f - settingsAway)
                    }
                    .draggable(
                        state = rememberDraggableState { delta ->
                            // Once a gesture drives the morph it stays on the morph: switching to
                            // the dismiss slide mid-gesture (up a little, then back down) never
                            // settled the morph, which then stayed "dragging" at its mini end —
                            // a dead mini-player and live player-bar buttons under the tabs.
                            if (!morph.dragging && morph.progress.value <= 0f && (delta > 0f || dismiss.value > 0f)) {
                                scope.launch { dismiss.snapTo((dismiss.value + delta).coerceAtLeast(0f)) }
                            } else {
                                morph.dragBy(delta)
                            }
                        },
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity ->
                            if (morph.dragging) {
                                morph.settle(velocity, reduced)
                            } else if (dismiss.value > 0f) {
                                if (dismiss.value > dismissDistance || velocity > 800f) {
                                    scope.launch {
                                        if (!reduced) dismiss.animateTo(dismissDistance * 2.2f, tween(200, easing = Motion.Emphasized))
                                        player.close()
                                    }
                                } else {
                                    scope.launch { dismiss.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 600f)) }
                                }
                            }
                        },
                    ),
            )
        }

        // The player morphs out of (and back into) the mini-player; see PlayerMorph.
        // In XR Full Space, PlayerScreen fades & glides smoothly over the already-rendered Home screen
        // inside the same persistent SpatialPanel (zero blank flash on minimize).
        val renderPlayer = if (spatialUi) player.current != null && (player.expanded || xrPlayerReveal > 0.01f) else showPlayer
        if (renderPlayer && !showFullscreen && !tabletop && !tv) {
            Box(
                Modifier
                    .padding(start = playerStart)
                    .then(
                        if (!spatialUi) Modifier else Modifier.graphicsLayer {
                            val p = xrPlayerReveal.coerceIn(0f, 1f)
                            alpha = p
                            val s = 0.94f + 0.06f * p
                            scaleX = s
                            scaleY = s
                            translationY = (1f - p) * 44.dp.toPx()
                        },
                    ),
            ) {
                PlayerScreen(
                    player, morph,
                    onOpen = player::open,
                    onCollapse = { player.expanded = false },
                    onFullscreen = { toggleFullscreen() },
                    // With the controls on the video or in XR's bottom Orbiter there's no bar over the player.
                    bottomClearance = if (PlayerControls.inBar && !spatialUi) stackBottom + NavHeight + PlayerBarRaise + 16.dp else stackBottom + 16.dp,
                    layout = playerLayout,
                    statusBleed = playerStart,
                )
            }
        }

        // Over the player: while it's open the nav pill is the player's own bar (NavBar.kt).
        // It steps down out of the way of the comments panel (its composer sits there).
        val barAside by animateFloatAsState(
            if (player.sheet.isPanel && playerOpen) 1f else 0f,
            if (reduced) snap() else tween(280, easing = Motion.Emphasized), label = "barAside",
        )
        // With the controls on the video (PlayerControls) the open player has no bar:
        // the tabs step down as it opens and come back up as it collapses.
        val navAway = { maxOf(settingsAway, if (PlayerControls.inBar) barAside else maxOf(barAside, ramp(morph.progress.value, 0f, 0.5f))) }
        // A tap anywhere outside the open card / list closes it (and goes no further).
        if (playerBar.isOpen && playerOpen) {
            Box(
                Modifier.fillMaxSize().pointerInput(playerBar) {
                    awaitEachGesture {
                        awaitFirstDown().consume()
                        playerBar.closeAll()
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                },
            )
        }
        // A wide window has the rail for its tabs, so there the pill is only ever the open player's bar.
        // Dock the player bar cleanly inside the video+details pane on both book foldables (left page)
        // and landscape tablets/foldables (middle column) so it never straddles the hinge or covers More videos.
        // In XR Full Space, both the nav rail and playback controls float in spatial Orbiters instead.
        if (!tabletop && !tv && !spatialUi && (!wide || (PlayerControls.inBar && showPlayer && !showFullscreen))) {
            val pillHost = when {
                wide && foldLeftDp != null && foldLeftDp >= CompactBarWidth + 8.dp ->
                    Modifier.align(Alignment.BottomStart).width(foldLeftDp).fillMaxHeight()
                playerLayout is PlayerLayout.Tablet && stageWidth >= CompactBarWidth + 8.dp ->
                    Modifier.align(Alignment.BottomStart).padding(start = playerStart, end = playerLayout.moreWidth).fillMaxSize()
                else ->
                    Modifier.fillMaxSize()
            }
            val pillHorizPad = if (wide && (foldLeftDp != null || playerLayout is PlayerLayout.Tablet)) 8.dp else 16.dp
            Box(pillHost) {
                NavPill(
                    selected = tab,
                    onSelect = ::selectTab,
                    player = player,
                    morph = morph,
                    controlsActive = PlayerControls.inBar && player.current != null && (player.expanded || morph.dragging),
                    bar = playerBar,
                    onFullscreen = { toggleFullscreen() },
                    shorts = { shortsMorph.value },
                    tabsEnabled = !shortsShown && !wide,
                    // The fade is the bar's own (NavPill puts it on the bar's layer): alpha on this slot-sized
                    // layer would crop the player's bar, which stands taller than the slot.
                    fade = { (1f - navAway()) * if (wide) ramp(morph.progress.value, 0.55f, 0.95f) else 1f },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = pillHorizPad, end = pillHorizPad, bottom = stackBottom)
                        .graphicsLayer {
                            // Moved fully off screen, so it can't catch touches meant for the composer.
                            translationY = navAway() * (NavHeight + PlayerBarRaise + stackBottom + 24.dp).toPx()
                        },
                )
            }
        }

        // The tab bar's Shorts form: ‹ and the glass pill, out of the tab bar's own spot. It steps
        // down out of the way of the comments panel (its composer sits there), as the player's bar does.
        // Wide windows: the glass bar (and its channel card) stand in the margin beside a vertical short
        // (or on the right page of a book foldable), and full-width centered for landscape shorts or Tabletop.
        val currentShortId = shorts.current?.id
        val currentShortAspect = currentShortId?.let { shorts.aspects[it] ?: shorts.details[it]?.aspect } ?: (9f / 16f)
        val shortsSide = shortsMargin(windowLayout, maxWidth, maxHeight, currentShortAspect, density)
        Box(Modifier.align(Alignment.BottomStart).padding(start = shortsSide?.first ?: 0.dp).width(shortsSide?.second ?: maxWidth).fillMaxHeight()) {
            if (shortsShown) {
                val shortsAside by animateFloatAsState(
                    if (shorts.commentsOpen || openChannel != null) 1f else 0f,
                    if (reduced) snap() else tween(280, easing = Motion.Emphasized), label = "shortsAside",
                )
                ShortsBar(
                    shorts,
                    progress = { shortsMorph.value },
                    onBack = ::leaveShorts,
                    focus = if (tv) shortsBarFocus else null,
                    shortFocus = if (tv) shortFocus else null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 16.dp, bottom = stackBottom)
                        .widthIn(max = NavWidth)
                        .fillMaxWidth()
                        .height(NavHeight)
                        .graphicsLayer {
                            translationY = shortsAside * (NavHeight + stackBottom + 24.dp).toPx()
                            alpha = 1f - shortsAside
                        },
                )
            }

            if (shortsShown) ShortsChannelMenu(shorts, bottom = stackBottom + GlassHeight + 10.dp, onChannel = ::showChannel)
        }

        if (spatialUi) {
            AnimatedVisibility(
                visible = showFullscreen,
                enter = if (reduced) fadeIn(snap()) else fadeIn(tween(220)) + scaleIn(tween(240, easing = Motion.Emphasized), initialScale = 0.96f),
                exit = if (reduced) fadeOut(snap()) else fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.96f),
            ) {
                FullscreenPlayer(player, onExit = { orientation.exitFullscreen() })
            }
        } else if (showFullscreen) {
            FullscreenPlayer(player, onExit = { orientation.exitFullscreen() })
        }
        if (tv && playerOpen) TvPlayer(player, onClose = { player.expanded = false }, onOpen = player::open, onChannel = ::showChannel)
        windowLayout.tabletopY?.takeIf { tabletop }?.let { fold ->
            with(density) { TabletopPlayer(player, foldTop = fold.start.toDp(), foldBottom = fold.endInclusive.toDp()) }
        }

        // Settings comes forward as Moodii's pages do (Derek, 2026-11-02): a little scale and rise on Moodii's
        // spatial spring while it fades in, so the app behind seems to recede (its tab bar and mini-player sink away).
        AnimatedVisibility(
            visible = settingsOpen,
            enter = if (reduced) fadeIn(snap()) else
                scaleIn(MoodiiSpatial(), initialScale = 0.94f) + slideInVertically(MoodiiSpatial()) { it / 12 } + fadeIn(tween(220)),
            exit = if (reduced) fadeOut(snap()) else
                scaleOut(MoodiiSpatial(), targetScale = 0.96f) + slideOutVertically(MoodiiSpatial()) { it / 16 } + fadeOut(tween(160)),
        ) {
            Box(Modifier.tvPage()) { SettingsScreen(
                player,
                active = settingsOpen,
                onClose = { settingsOpen = false },
                onSignIn = { signingIn = true },
                onSignedOut = { lib.reset(); player.refreshAccountState() },
                // Wide: the categories on the left, the open one on the right (list-detail).
                wide = wide,
            ) }
        }
        if (signingIn) Box(Modifier.tvPage()) {
            SignInScreen(
                onDone = { signingIn = false; lib.reset(); player.refreshAccountState() },
                onCancel = { signingIn = false },
            )
        }

        when (player.sheet) {
            PlayerSheet.Quality -> QualitySheet(player, onDismiss = { player.sheet = null })
            PlayerSheet.Speed -> SpeedSheet(player, onDismiss = { player.sheet = null })
            PlayerSheet.Comments, PlayerSheet.Transcript -> Unit // a panel inside the player (PlayerScreen)
            PlayerSheet.Captions -> CaptionsSheet(player, onDismiss = { player.sheet = null }, onTranscript = { player.sheet = PlayerSheet.Transcript })
            PlayerSheet.Queue -> QueueSheet(player, onDismiss = { player.sheet = null })
            null -> Unit
        }
        optionsFor?.let { video -> VideoOptionsSheet(video, player, onDismiss = { optionsFor = null }) }
        // No taller than the comments panel opens (Derek): its top rests just under the video.
        player.playlistTarget?.let { video -> SaveToPlaylistSheet(player, video, maxHeight = maxHeight - panelRestTop(player)) }
        ReportSheet(onMessage = { player.actionMessage = it })
        QrScannerSheet(onMessage = { player.actionMessage = it })
        deepLinkCollab?.let { collab ->
            CollaborationDetailSheet(
                collab = collab,
                onDismiss = { deepLinkCollab = null },
                onOpenInBrowser = {
                    deepLinkCollab = null
                    runCatching {
                        host.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("${TekuZone.BASE_URL}/collaborations/${collab.id}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
            )
        }
        player.pendingR18Video?.let { (r18Video, _) ->
            AlertDialog(
                onDismissRequest = { player.dismissPendingR18() },
                title = { Text("R18素材を含む動画です", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("「${r18Video.title}」には18歳未満の視聴に適さない素材が含まれています。")
                        Text(
                            "18歳以上であり、視聴を続けますか？",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { player.confirmPendingR18() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F), contentColor = Color.White),
                    ) {
                        Text("18歳以上です・視聴する")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { player.dismissPendingR18() }) {
                        Text("キャンセル")
                    }
                },
            )
        }
        // Confirmations ("Added to queue") when the full player isn't showing its own.
        if (!showPlayer) {
            QueueMessage(player, Modifier.align(Alignment.BottomCenter).padding(bottom = stackBottom + NavHeight + (if (hasMini) MiniHeight + MiniGap else 0.dp) + 12.dp))
        }
        // Picture-in-picture: the window is just the video, over everything (kept composed
        // underneath, so expanding returns to exactly where things were).
        if (pip.active) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                Box(Modifier.fillMaxSize().aspectFit(player.videoAspect)) {
                    sharedSurface(Modifier.fillMaxSize())
                    CaptionLayer(player, bottom = 4.dp)
                }
            }
        }
            }
        }

        if (spatialUi && !pip.active && !tv && !tabletop) {
            XrSpatialShell(
                selectedTab = tab,
                tabs = Tab.entries.filter { it != Tab.Shorts || ShortsSetting.enabled },
                onSelectTab = { t ->
                    if (showFullscreen) orientation.exitFullscreen()
                    if (player.expanded) player.expanded = false
                    selectTab(t)
                },
                player = player,
                shorts = shorts,
                hasMini = hasMini,
                playerOpen = player.current != null && player.expanded,
                playerReveal = xrPlayerReveal,
                showFullscreen = showFullscreen,
                settingsOpen = settingsOpen,
                signingIn = signingIn,
                openChannel = openChannel,
                onOpenVideo = player::open,
                onToggleFullscreen = ::toggleFullscreen,
                onExitFullscreen = { orientation.exitFullscreen() },
                mainContent = { MainPanelContent() },
            )
        } else {
            MainPanelContent()
        }
    }
}

@Composable
private fun QueueMessage(player: PlayerState, modifier: Modifier) {
    val message = player.actionMessage ?: return
    LaunchedEffect(message) {
        kotlinx.coroutines.delay(2_000)
        player.actionMessage = null
    }
    val c = MaterialTheme.colorScheme
    Box(modifier.clip(RoundedCornerShape(50)).background(c.inverseSurface).padding(horizontal = 18.dp, vertical = 11.dp)) {
        Text(message, color = c.inverseOnSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

/** Moodii's spatial spring (Motion.spatial there): the default for anything that moves in space. */
private fun <T> MoodiiSpatial() = spring<T>(dampingRatio = 0.86f, stiffness = 650f)

/** Parses Android App Links (`https://zone.techniclip.com/...`) and `tekuzone://` URIs. */
object AppDeepLinks {
    sealed interface Target {
        data class Video(val id: String) : Target
        data class User(val username: String) : Target
        data class Collaboration(val id: String) : Target
        data class Playlist(val id: String) : Target
        data object Shorts : Target
        data class Qr(val code: String) : Target
    }

    var pending by mutableStateOf<Target?>(null)

    fun consume(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        parse(uri)?.let { pending = it }
    }

    fun parse(uri: Uri): Target? {
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme == "tekuzone") {
            val host = uri.host?.lowercase().orEmpty()
            val segs = uri.pathSegments.orEmpty()
            return when (host) {
                "video" -> segs.firstOrNull()?.takeIf { it.isNotBlank() }?.let(Target::Video)
                "user" -> segs.firstOrNull()?.takeIf { it.isNotBlank() }?.let(Target::User)
                "collaboration", "collaborations" -> segs.firstOrNull()?.takeIf { it.isNotBlank() }?.let(Target::Collaboration)
                "playlist" -> segs.firstOrNull()?.takeIf { it.isNotBlank() }?.let(Target::Playlist)
                "shorts" -> Target.Shorts
                "qr", "event-login" -> Target.Qr(uri.toString())
                else -> null
            }
        }
        if (scheme != "https" && scheme != "http") return null
        if (!uri.host.equals(TekuZone.HOST, ignoreCase = true)) return null
        val segs = uri.pathSegments.orEmpty()
        if (segs.isEmpty()) return null
        val head = if (segs.first() == "renewed" && segs.size >= 2) segs.drop(1) else segs
        return when (head.firstOrNull()?.lowercase()) {
            "video" -> head.getOrNull(1)?.takeIf { it.isNotBlank() }?.let(Target::Video)
            "user" -> head.getOrNull(1)?.takeIf { it.isNotBlank() }?.let(Target::User)
            "collaborations" -> head.getOrNull(1)
                ?.takeIf { it.isNotBlank() && it != "new" }
                ?.let(Target::Collaboration)
            "playlist" -> head.getOrNull(1)?.takeIf { it.isNotBlank() }?.let(Target::Playlist)
            "shorts" -> Target.Shorts
            "qr" -> {
                val code = head.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: uri.getQueryParameter("code")?.takeIf { it.isNotBlank() }
                    ?: uri.toString()
                Target.Qr(code)
            }
            else -> null
        }
    }
}
