package com.mytube.app.ui.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.mytube.app.ui.home.Size
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.shell.rememberSelectionTick
import com.mytube.app.ui.theme.Tokens
import com.mytube.app.ui.watch.CONTROLS_FADE_MILLIS
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.max
import kotlin.math.min
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The frame every screen sits in: a bar above, a bar below, content between.
 *
 * ## Why the tabs are these four
 *
 * The server charter fixes four — *"Tab bar: Home · Subscriptions · History ·
 * Settings"* — and gives the rule that decides which of them survive here:
 * *"what earns a place there is what you move between while browsing."*
 *
 * Home, Films, History and Settings, in that order, with Search beside them.
 * History earned its place back at the household's word: it is the shelf they
 * reach for most after Home, so paying for it with a tab rather than a dig
 * through Settings is the trade they asked for. Four fit now where three did
 * before, because the bar went icon-only (Facebook's, not Apple Music's): with
 * no label under each glyph there is nothing left to truncate, and the search
 * capsule sits as a fifth cell the way Facebook's does.
 */
enum class Tab {
    Home, Clips, Films, History, Subscriptions, Library, Settings;
}

/**
 * The tabs on the phone's bar and the television's rail: Films only while the
 * server's Plex answers. A household without Plex has no film library, and a
 * tab that can only say so is a tab it does not need.
 *
 * The television's are YouTube's TV app's: Subscriptions on the rail, and
 * History inside Library with the playlists and Saved. The phone keeps
 * History as a tab, the shelf it reaches for most after Home. TikTok's clips
 * are upright and swiped: the phone's only, until switched off in Settings.
 */
fun shellTabs(filmsShown: Boolean, clipsShown: Boolean, television: Boolean): List<Tab> = Tab.entries.filter { tab ->
    when (tab) {
        Tab.Clips -> clipsShown && !television
        Tab.Films -> filmsShown
        Tab.History -> !television
        Tab.Subscriptions, Tab.Library -> television
        Tab.Home, Tab.Settings -> true
    }
}

@Composable
fun AppShell(
    current: Tab,
    /** The tabs on the bar, in order; see [shellTabs]. */
    tabs: List<Tab>,
    onSelect: (Tab) -> Unit,
    /** Opens the search screen, from the button beside the tabs. */
    onSearch: () -> Unit = {},
    /**
     * The search button held: the agent listening. Null where there is no
     * recogniser or no agent, and a hold is then just a tap.
     */
    onSearchHold: (() -> Unit)? = null,
    /** The held search button let go. */
    onSearchRelease: () -> Unit = {},
    /**
     * Whether the tab bar is to go: it leaves with everything else over a clip
     * on the TikTok tab. Read outside composition, since it changes under a
     * swipe.
     */
    barLeaves: () -> Boolean,
    /**
     * What is behind the bar is the platform's own view, at rest: a clip, which
     * no recording of Compose's holds. Where the platform can draw glass
     * ([LocalNativeGlass]) it draws the bar's too, over the picture itself.
     */
    platformBar: Boolean,
    /**
     * How far the **top** bar and everything pinned under it have left, 0 to 1.
     *
     * Its own number, not the bottom bar's: that one stays while the miniplayer
     * rests on it, and nothing rests on this one. Handed the same, a reader
     * scrolling a feed with anything playing kept the chip row on screen for
     * ever. See [barTravel].
     *
     * No default: a caller that forgot it would have a top bar nailed open,
     * which is the bug this parameter exists to end.
     */
    topHidden: Float,
    /**
     * How far the bar has narrowed to make room for the miniplayer: 0 whole,
     * 1 collapsed.
     *
     * Animated by the caller: the miniplayer is a sibling of this shell and has
     * to move on the same number, and a spring living in here would be a number
     * it cannot read.
     */
    collapse: Float = 0f,
    /**
     * Paints the bar instead of sampling the page, and records nothing: the
     * clips' picture is the platform's own view, which no recording holds, and
     * recording around it would cost every frame of a swipe.
     */
    paintsBars: Boolean = false,
    /**
     * What the top bar holds, under the status inset. Empty on most tabs.
     *
     * The feed's chip row goes here, and since the bar's other three occupants
     * left it is the only thing in it. A slot rather than the shell knowing
     * about chips: the shell has no idea what a topic is, and the day another
     * tab wants something pinned up there it does not have to be taught.
     *
     * A tab that passes nothing gets a bar the height of the status inset, and
     * `LocalTopBarHeight` reports that, so its list starts at the top of the
     * page rather than 56dp down it.
     */
    underTopBar: @Composable (Tab) -> Unit = {},
    /**
     * Where the tab pages stand, as a tab index with the fraction a swipe has
     * carried them: 1.4 is four tenths of the way from the second tab to the
     * third. Each tab's row under the bar and the lit pill follow it.
     */
    position: () -> Float = { tabs.indexOf(current).toFloat() },
    content: @Composable () -> Unit,
) {
    val strings = LocalStrings.current

    // The provider wraps the Box rather than sitting inside it. `Modifier.align`
    // is `BoxScope`, and CompositionLocalProvider's content lambda is not one —
    // put the provider inside and the two bars lose the alignment that puts them
    // at the top and the bottom of the screen.
    // What everything above blurs. Owned by the app rather than by this
    // composable, because the miniplayer is a *sibling* of the shell — it sits
    // over whichever screen is showing, including screens that are not this one
    // — and a state created here would be invisible to it.
    val backdrop = LocalBackdrop.current.takeUnless { paintsBars }
    // Withdrawn on the way out, like every page's — see [LocalGlassSourceActive].
    val source = if (backdrop != null && LocalGlassSourceActive.current) {
        Modifier.layerBackdrop(backdrop)
    } else {
        Modifier
    }

    // Each tab's row under the bar, measured whether or not it is showing, and
    // read by every list under it: the bar is the status inset plus that row,
    // and on a tab with no row there is no 56dp to reserve for. Per tab, since
    // a swipe shows two tabs at once and each list starts under its own row.
    val density = LocalDensity.current
    val rowPx = remember { mutableStateMapOf<Tab, Int>() }
    val heights = TopBarHeights(
        status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        hidden = topHidden,
        row = { tab -> with(density) { (rowPx[tab] ?: 0).toDp() } },
    )
    val topBarHeight = heights.height(current)
    CompositionLocalProvider(
        LocalTopBarHeight provides topBarHeight,
        LocalTopBarBottom provides heights.bottom(current),
        LocalTopBarHeights provides heights,
    ) {
        Box(Modifier.fillMaxSize().background(Tokens.bg)) {
            // The recording, and the flag that stops a tab opening a second
            // one inside it — see [glassSource], which crashed here.
            Box(Modifier.fillMaxSize().then(source)) {
                CompositionLocalProvider(LocalGlassRecording provides (backdrop != null)) {
                    content()
                }
            }

            // The top bar floats over the scrolling content rather than pushing
            // it down. That is the web app's arrangement and it is written down
            // there as a lesson: the bar is `absolute` and *"anything in the
            // shell's flow before <main> displaces every page"*, which cost that
            // app a 44px gap under the search field on every screen.
            TopBar(
                hidden = topHidden,
                tabs = tabs,
                position = position,
                onRowHeight = { tab, px -> rowPx[tab] = px },
                underTopBar = underTopBar,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            // The pull-to-refresh pane, drawn here and not in the list that is
            // being pulled. See [PullGlass]: inside the recorded layer a sampled
            // backdrop crashes Skia rather than merely looking wrong.
            GlassRefreshIndicator(
                fraction = PullGlass.fraction,
                refreshing = PullGlass.refreshing,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(
                            0,
                            (topBarHeight + Space.sm).roundToPx(),
                        )
                    },
            )

            CompositionLocalProvider(LocalBackdrop provides backdrop) {
                BottomBar(
                    current = current,
                    tabs = tabs,
                    position = position,
                    onSelect = onSelect,
                    strings = { tab -> tabLabel(tab, strings) },
                    onSearch = onSearch,
                    onSearchHold = onSearchHold,
                    onSearchRelease = onSearchRelease,
                    searchLabel = strings.search,
                    leaves = barLeaves,
                    platformDrawn = platformBar && LocalNativeGlass.current && collapse == 0f,
                    collapse = collapse,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

/**
 * Swallow every touch that lands on a bar and misses its buttons.
 *
 * Both bars float *over* the content, and a Compose modifier that only paints
 * does not take input — so a tap on the gap between two tab icons, or on the
 * empty half of the top bar, went straight through to whatever video card
 * happened to be underneath and opened it. On the bottom bar that is a video
 * opening every time somebody misses a tab by a few pixels.
 *
 * `indication = null`: this is not a button and must not flash like one. It is
 * the floor of the bar.
 */
@Composable
// press-guard: the floor of a bar. It takes a touch in order to stop it
// reaching the feed underneath, and a floor that bloomed would be the bar
// breathing every time somebody missed a tab.
// haptic-guard: swallows taps that would fall through the bar; it does nothing
private fun Modifier.consumeTaps(): Modifier = clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = {},
)

@Composable
private fun TopBar(
    /** 0 when down, 1 when slid out of the way. */
    hidden: Float,
    tabs: List<Tab>,
    position: () -> Float,
    onRowHeight: (Tab, Int) -> Unit,
    underTopBar: @Composable (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Measured rather than computed, and now that is the only option: the bar is
    // the status inset plus whatever `underTopBar` turns out to be, and that is
    // a slot the shell cannot know the size of. A tab with nothing pinned gets a
    // bar the height of the status inset alone, which is what makes its list
    // start at the top of the page instead of 56dp down it.
    var height by remember { mutableStateOf(0f) }

    Box(
        modifier
            .fillMaxWidth()
            .onSizeChanged { height = it.height.toFloat() }
            // `offset`, not `graphicsLayer { translationY }`.
            //
            // The glass samples from the node's **layout** position and knows
            // nothing about a draw-time transform, so a translated surface drew
            // its material at the place it would have been — which on a moving
            // bar meant no background at all, and the tab bar showing straight
            // through it. `offset` moves the node at placement, so the position
            // the effect reads is the position it is drawn at.
            .offset { IntOffset(0, (-hidden * height).roundToInt()) },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        // windowInsetsTopHeight, not windowInsetsPadding. Padding on a Spacer
        // with no size of its own collapses to nothing, which is why the first
        // attempt left the clock sitting on the app's own mark.
        Spacer(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars),
        )
        // And this is now the whole bar.
        //
        // It used to be a capsule holding the logo, a search box shaped like a
        // field, and the household's avatar, with the chips as a second row
        // under it. None of the three belonged: search is a place you go, which
        // is why it is a button on the *bottom* bar now; the avatar answers a
        // question asked once a month, which is why it is a row in Settings; and
        // the logo did nothing at all. What was left was a band of glass the
        // width of the screen carrying one button, above the one row on it
        // anybody touches.
        //
        // So the chips move up into that place, and there is no pane behind
        // them. Each chip is already its own glass pill, so the row reads as a
        // set of floating controls — which is what it is. The movement is still
        // shared with the bottom bar, because the offset is on the Box around
        // this.
        // Every tab's row, each standing over its own page: a swipe between
        // two tabs carries both rows with the pages, and only the rows on
        // screen are placed (and so drawn and touched). `offset`-like
        // placement, not a translation, for the glass's reason above.
        Box(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, tab ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { onRowHeight(tab, it.height) }
                        .layout { measurable, constraints ->
                            val row = measurable.measure(constraints)
                            layout(row.width, row.height) {
                                val apart = index - position()
                                if (abs(apart) < 1f) row.place((apart * row.width).roundToInt(), 0)
                            }
                        },
                ) { underTopBar(tab) }
            }
        }
        }
    }
}

@Composable
private fun BottomBar(
    current: Tab,
    tabs: List<Tab>,
    /** Where the tab pages stand; see [AppShell]. The pill follows it. */
    position: () -> Float,
    onSelect: (Tab) -> Unit,
    strings: (Tab) -> String,
    onSearch: () -> Unit,
    onSearchHold: (() -> Unit)?,
    onSearchRelease: () -> Unit,
    searchLabel: String,
    /** See `barLeaves` of [AppShell]. */
    leaves: () -> Boolean,
    /** Its glass and glyphs are the platform's ([PlatformBar]); what is here only takes the touches. */
    platformDrawn: Boolean,
    /**
     * 0 while the bar is whole, 1 once it has narrowed to the selected tab.
     *
     * Collapsing is a *shape*, not a disappearance: sliding away would take the
     * miniplayer with it, the one thing on screen saying something is still
     * playing.
     *
     * So the capsule narrows to a circle holding the selected glyph alone, the
     * other two tabs shrink to nothing, and the space that opens between it and
     * the search button is exactly where the miniplayer lands — the caller walks
     * the player into it on this same fraction, so the three pieces arrive
     * together rather than one after another. Apple Music does this, and a
     * screen recording of that app is the reference.
     *
     * Everything below is a lerp on this one number, and nothing appears or
     * disappears while it runs. That is what keeps the picture bound: the
     * miniplayer is the same node at both ends, and a node removed and added
     * back is a player that rebinds and goes black.
     */
    collapse: Float,
    modifier: Modifier = Modifier,
) {
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottom = navBar + Size.miniGap
    val height = with(LocalDensity.current) { (bottom + Size.topBar).toPx() }
    // One generator for the whole bar. Four controls that all mean "go
    // somewhere" should feel identical, and four `remember`s would be four
    // Taptic generators warming up for the same row.
    val tick = rememberSelectionTick()

    val hidden = remember { Animatable(0f) }
    val leaving by rememberUpdatedState(leaves)
    LaunchedEffect(Unit) {
        snapshotFlow { leaving() }.collectLatest { hidden.animateTo(if (it) 1f else 0f, tween(CONTROLS_FADE_MILLIS)) }
    }
    // Under the platform's glass there is to be the picture and nothing else.
    val painted by animateFloatAsState(if (platformDrawn) 0f else 1f, tween(CONTROLS_FADE_MILLIS), label = "painted-bar")

    Box(
        modifier
            .fillMaxWidth()
            // The margins are outside the pane and the home indicator's inset is
            // one of them: a floating capsule keeps its shape and moves, where
            // the full-width band it replaces stretched down to the screen's
            // edge.
            //
            // **The inset is what the system needs; [Size.miniGap] is this
            // bar's own.** It used to be the inset alone, and that made the
            // bottom margin whatever the phone happened to say — measured,
            // 24dp against 16 at the sides on a gesture-navigation emulator,
            // 48 with three buttons, 34 on an iPhone — and nothing at all on a
            // device that reports no inset, where the capsule would sit on the
            // screen's edge. Reported from an Android phone as the bar having
            // no padding, and on gesture navigation that is what it looks like:
            // the inset is exactly the strip the gesture pill is drawn in, so
            // the capsule was resting straight on top of it.
            //
            // This is the fault `GlassSheet` was corrected for and the last
            // floating pane still carrying it — its note says *"that produced
            // 34dp below against 16 at the sides, and an uneven frame is what
            // the eye actually reads"*. The six units are the miniplayer's own
            // constant rather than a new one: that bar keeps exactly this gap
            // between itself and whatever is under it, the two rest on each
            // other, and one number is what stops them drifting.
            .padding(
                start = GLASS_MARGIN,
                end = GLASS_MARGIN,
                bottom = bottom,
            ),
    ) {
        // Two panes with page between them, not one bar with a button in it.
        //
        // Search is not a tab: it is a place you go and come back from, and it
        // holds no scroll position of its own. Apple Music draws exactly this —
        // the tabs in one capsule, the magnifier in a circle beside it — and the
        // separation is what says the two are different kinds of thing.
        BoxWithConstraints(Modifier.fillMaxWidth().height(Size.topBar)) {
        // The room the three pieces share, inside the margins set above.
        val total = maxWidth
        val circle = Size.topBar
        val gap = Space.sm
        // Whole, the capsule takes everything the search button leaves; narrowed,
        // it is a circle. One item's share is the whole split by the tab count,
        // which is what lets the selected glyph stay where it was while the
        // others leave.
        val tabsWhole = total - circle - gap
        val tabsWidth = lerp(tabsWhole, circle, collapse)
        val itemWhole = tabsWhole / tabs.size

        val barPress = remember { MutableInteractionSource() }
        val searchSource = remember { MutableInteractionSource() }
        val currentIndex = tabs.indexOf(current)
        var dragFrom by remember { mutableStateOf<Int?>(null) }
        var dragAt by remember { mutableStateOf(currentIndex) }

        Row(
            Modifier
                .fillMaxWidth()
                .height(Size.topBar)
                // Moved as it is placed, for the top bar's reason, and gone,
                // not placed at all: it takes no touch. Never the platform's
                // panes with it: they are drawn where they stand at rest, and
                // one that appeared as this moved was drawn off the screen.
                .layout { measurable, constraints ->
                    val bar = measurable.measure(constraints)
                    layout(bar.width, bar.height) {
                        val gone = hidden.value
                        if (gone < 1f) bar.place(0, (gone * height).roundToInt())
                    }
                }
                .graphicsLayer { alpha = painted * (1f - hidden.value) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // **The whole capsule blooms, not the glyph inside it.**
            //
            // Asked for by name and against the right reference: *"bấm vào
            // item thì ko zoom icon, phải zoom toàn bộ cái tabbar như media
            // mini player"*. The miniplayer is the bar that already did this,
            // because there the press is on the capsule and the capsule is
            // what is painted. Here the capsule is painted by `BarBackdrop`
            // and the tabs inside draw a glyph and a word, so a press on a tab
            // could only ever move those. See [LocalPressHost].
            // One object, three readers: the capsule's squash, the capsule's
            // own material and the travelling pill. Two `rememberGlassPress`
            // calls on the same source would animate in step today and be two
            // places to change tomorrow.
            val barPressed = rememberGlassPress(barPress)

            // Which tab the pill is standing on. Not the same as `current`
            // while a finger is dragging across the bar: the pill is a picker
            // that follows the thumb, and the screen only changes when the
            // thumb lifts.
            var leftItsTab by remember { mutableStateOf(false) }
            // Where the pages stand, so a swipe between tabs carries the pill
            // with the finger; at rest it is the current tab.
            val shownIndex = if (dragFrom != null) dragAt.toFloat() else position()

            Box(
                Modifier
                    .width(tabsWidth)
                    .height(Size.topBar)
                    // **No clip.** The pane is drawn to its own shape by
                    // `BarBackdrop`, so this one existed only to keep the
                    // contents inside — and the contents now bloom past their
                    // own edges when pressed. Clipped, the outermost tab had a
                    // bite taken out of it every time it was touched.
                    //
                    // On each pane, not on the row. The gap between the two
                    // capsules is page, and a tap there belongs to the page.
                    .consumeTaps()
                    .pressSquish(barPressed)
                    // **Drag across to pick a tab.**
                    //
                    // Keyed on the width because the arithmetic that turns an x
                    // into a tab is a share of it, and on `collapse` because a
                    // narrowed bar has nowhere to drag to — see the guard on the
                    // first line.
                    .pointerInput(tabsWidth, collapse, currentIndex, tabs) {
                        // Collapsed, the capsule is one circle and the other two
                        // tabs are zero wide. There is nothing to drag *to*, and
                        // a press there means "open the bar" — `TabPress.Reveal`.
                        if (collapse > 0f) return@pointerInput
                        val widthPx = tabsWidth.toPx()
                        var held: PressInteraction.Press? = null

                        fun release() {
                            held?.let { barPress.tryEmit(PressInteraction.Release(it)) }
                            held = null
                        }

                        // focus-guard: sliding along the phone's tab bar. A television has no tab bar — its rail is `TvShell`, reached with left and right.
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                dragFrom = currentIndex
                                dragAt = currentIndex
                                leftItsTab = false
                                // The capsule has to stay lit for the whole
                                // drag, and it cannot get that from the tabs:
                                // a tab's own `clickable` cancels its press the
                                // moment this recogniser consumes a move. So the
                                // press is emitted here, into the same source
                                // the tabs feed, and the capsule cannot tell
                                // which of them sent it.
                                held = PressInteraction.Press(offset)
                                    .also { barPress.tryEmit(it) }
                            },
                            onDragEnd = {
                                release()
                                val from = dragFrom ?: return@detectHorizontalDragGestures
                                dragFrom = null
                                when (dragOutcome(from, dragAt, leftItsTab)) {
                                    // A different tab: go there.
                                    TabDragOutcome.Switch -> onSelect(tabs[dragAt])
                                    // A thumb that wobbled past the slop
                                    // threshold still meant to press. Routed
                                    // through `onSelect` so it reaches
                                    // `tabPress` and keeps its scroll-to-top.
                                    TabDragOutcome.Press -> onSelect(tabs[from])
                                    // Went somewhere and came back. Changing
                                    // your mind is the way out of this gesture.
                                    TabDragOutcome.Cancel -> Unit
                                }
                            },
                            onDragCancel = {
                                release()
                                dragFrom = null
                            },
                            onHorizontalDrag = { change, _ ->
                                // The position, not the delta: the tab under the
                                // thumb is a fact about where the thumb *is*, and
                                // a sum of deltas drifts.
                                val at = tabAt(change.position.x, widthPx, tabs.size)
                                if (at == dragAt) return@detectHorizontalDragGestures
                                dragAt = at
                                if (at != dragFrom) leftItsTab = true
                                // One tick per crossing. `Haptics.kt` draws the
                                // line: this is a value moving through
                                // positions, which is what a tick is for, and
                                // not something arriving, which is the knock.
                                tick()
                            },
                        )
                    },
            ) {
                BarBackdrop(
                    Modifier.matchParentSize(),
                    fromTop = false,
                    shape = GLASS_SHAPE,
                    press = barPressed,
                )

                // The lit pill, under the selected tab and travelling between
                // them.
                //
                // Animated by **index**, not by press: what moves is the mark,
                // and where it goes is a layout question this row already
                // answers — item `i` starts at `i * itemWhole`. Interpolating
                // the index therefore interpolates the position, and nothing
                // has to measure anything.
                //
                // At rest it is one item wide, inset a little; collapsed it is
                // the circle exactly, because by then it is the only thing left
                // with any width and the capsule has closed around it.
                // Two springs on one index, and the pill is the gap between
                // them.
                //
                // A single value would slide a rigid pane across. What the
                // reference does is *stretch*: the leading edge leaves before
                // the trailing one catches up, so the pill elongates across the
                // gap and settles at the far end. Two stiffnesses give exactly
                // that, and taking `min` and `max` of the pair means neither
                // edge has to know which way it is going — left to right or
                // right to left, the faster one is always the leading edge.
                //
                // At rest the two agree and the pill is one item wide again.
                // The pill follows the **thumb**, not the route.
                //
                // `shownIndex` is the dragged tab while a finger is across the
                // bar and the selected one otherwise, so the two springs below
                // and every `lit` derived from them come along for free — and
                // that is what makes the glyph fill and the ink cross with the
                // pill rather than waiting for the release.
                val target = shownIndex
                val lead by animateFloatAsState(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 900f,
                    ),
                    label = "lit-lead",
                )
                val trail by animateFloatAsState(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 380f,
                    ),
                    label = "lit-trail",
                )
                val litFrom = min(lead, trail)
                val litTo = max(lead, trail) + 1f
                val litInset = Space.xs * (1f - collapse)
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = itemWhole * litFrom * (1f - collapse) + litInset)
                        .width(
                            (
                                lerp(itemWhole * (litTo - litFrom), circle, collapse) -
                                    litInset * 2
                                ).coerceAtLeast(0.dp),
                        )
                        .height(Size.topBar - Space.xs * 2)
                        // Gone by the time the bar has closed.
                        //
                        // Collapsed there is only one tab left, so a mark saying
                        // which one is a mark with nothing to distinguish — and
                        // drawn inside the circle the capsule has become, it
                        // read as a second ring nested in the first. The circle
                        // *is* the indicator by then.
                        .alpha(1f - collapse)
                        // Glass that refracts, not a lighter rectangle — see
                        // [selectionLens]. It shares the capsule's press object,
                        // so the bubble thickens under the same finger that
                        // grows the bar.
                        .selectionLens(GLASS_SHAPE, press = barPressed),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Size.topBar),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val selected = tab == current
                        CompositionLocalProvider(LocalPressHost provides barPress) {
                        TabItem(
                            tab = tab,
                            label = strings(tab),
                            isSelected = selected,
                            // How much of this item the pill is standing on.
                            //
                            // The ink follows the pane rather than the state, so
                            // while it travels both ends read as chosen and the
                            // colour crosses with it — which is what the
                            // reference does and what makes the movement read as
                            // one thing moving rather than two lights swapping.
                            lit = (
                                min(litTo, index + 1f) - max(litFrom, index.toFloat())
                                ).coerceIn(0f, 1f),
                            // The selected tab keeps a circle's worth of room and
                            // the others give theirs up. The three widths sum to
                            // the capsule's at both ends, so nothing is squashed
                            // on the way between them.
                            width = lerp(itemWhole, if (selected) circle else 0.dp, collapse),
                            onClick = {
                                tick()
                                onSelect(tab)
                            },
                        )
                        }
                    }
                }
            }

            Spacer(Modifier.width(gap))

            // The miniplayer's berth, and deliberately empty.
            //
            // The player is a sibling of this shell — it floats over screens
            // with no tab bar at all — so what this row contributes is the
            // space, and the caller walks the player into it on the same
            // fraction.
            //
            // **A weight, not a width.** It was arithmetic once — the room left
            // after the two panes and the gaps — and the count of gaps changes
            // with the collapse, so the sum came out one gap short: the player
            // landed touching the search button with 8dp of nothing beyond it.
            // A weight cannot be off by a term.
            Spacer(Modifier.weight(1f))
            // The second gap, which only exists once there is something between
            // the two panes to have gaps either side of.
            Spacer(Modifier.width(gap * collapse))

            // Square, so `GLASS_SHAPE` at 50 percent draws a circle. No label:
            // the tabs carry one because they name a place among three, and a
            // magnifier alone has never needed telling apart from anything.
            val searchPress = rememberGlassPress(searchSource)
            // A hold that began, so its release is the agent's to hear.
            var holding by remember { mutableStateOf(false) }
            val release by rememberUpdatedState(onSearchRelease)
            Box(
                Modifier
                    .size(Size.topBar)
                    .pressSquish(searchPress)
                    .clip(GLASS_SHAPE)
                    .consumeTaps()
                    // The release of a hold, which `combinedClickable` does
                    // not report: watched on the way down, nothing consumed.
                    .pointerInput(Unit) {
                        // focus-guard: a hold is the microphone's; OK on a keyboard is the tap, which opens the agent with its field.
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                            } while (event.changes.any { it.pressed })
                            if (holding) {
                                holding = false
                                release()
                            }
                        }
                    }
                    .combinedClickable(
                        interactionSource = searchSource,
                        indication = null,
                        onClick = { tick(); onSearch() },
                        onLongClick = onSearchHold?.let { hold ->
                            {
                                tick()
                                holding = true
                                hold()
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                BarBackdrop(Modifier.matchParentSize(), fromTop = false, shape = GLASS_SHAPE)
                Icon(
                    imageVector = SearchIcon,
                    contentDescription = searchLabel,
                    tint = Tokens.text2,
                    // The same larger glyph the tabs wear now.
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        if (platformDrawn) {
            PlatformBar(tabs, lit = tabs[if (dragFrom != null) dragAt else currentIndex], itemWhole, leaves, barPress, searchSource)
        }
        }
    }
}

/**
 * The bar's two panes as the platform draws them, over the clip: the tabs, and
 * search beside them. They measure what the bar under them measures and take
 * no touch.
 */
@Composable
private fun PlatformBar(
    tabs: List<Tab>,
    lit: Tab,
    itemWidth: Dp,
    leaves: () -> Boolean,
    barPress: MutableInteractionSource,
    searchPress: MutableInteractionSource,
) = CompositionLocalProvider(
    LocalGlassVisible provides (LocalGlassVisible.current && !leaves()),
    LocalGlassDrift provides DpOffset(0.dp, BAR_DRIFT),
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        GlassPane("bar-tabs", GlassPaneShape.Capsule, press = barPress) {
            Row {
                tabs.forEach { tab ->
                    GlassItem(
                        id = "bar-${tab.name}",
                        symbol = tab.symbol(selected = tab == lit),
                        pointSize = BAR_GLYPH_POINTS,
                        tintArgb = (if (tab == lit) Tokens.brand else Tokens.text2).toArgb().toLong() and 0xFFFFFFFFL,
                        lit = tab == lit,
                    ) { Box(Modifier.size(itemWidth, Size.topBar)) }
                }
            }
        }
        GlassPane("bar-search", GlassPaneShape.Capsule, press = searchPress) {
            GlassItem(
                id = "bar-search-glyph",
                symbol = "magnifyingglass",
                pointSize = BAR_GLYPH_POINTS,
                tintArgb = Tokens.text2.toArgb().toLong() and 0xFFFFFFFFL,
            ) { Box(Modifier.size(Size.topBar)) }
        }
    }
}

/** How far the platform's bar goes down as it fades, as far as the controls over a clip go. */
private val BAR_DRIFT = 40.dp

/** An SF Symbol of this size fills what [TabGlyph] fills at 28dp. */
private const val BAR_GLYPH_POINTS = 22.0

@Composable
private fun TabItem(
    tab: Tab,
    label: String,
    /** 0 for a tab the pill is nowhere near, 1 for the one it is standing on. */
    lit: Float,
    /**
     * Whether this is the tab the app is actually on.
     *
     * Not the same as [lit], and both are needed: `lit` is where the *pill* is,
     * which follows a dragging thumb and crosses between two tabs while it
     * travels, and this is where the app *is*. The ink and the glyph follow the
     * pill because that is what a picker looks like; a screen reader has to be
     * told the other thing.
     *
     * The bar said nothing about this until a driven test needed to know which
     * tab was selected and found there was no way to ask — which is the same
     * gap a person using TalkBack or VoiceOver had.
     */
    isSelected: Boolean,
    /** The share of the capsule this item has at this point in the movement. */
    width: Dp,
    onClick: () -> Unit,
) {
    // The bloom belongs to the **capsule**, not to the tab.
    //
    // A tab has no material of its own: it is a glyph and a word *on* the bar's
    // pane, not a second pane sitting on it. So a press applied here could only
    // move the glyph, which is what was reported — *"bấm vào item thì ko zoom
    // icon, phải zoom toàn bộ cái tabbar như media mini player"*. The
    // interactions go to the capsule instead, which is the thing that is
    // painted and therefore the thing that can be seen to move.
    val source = LocalPressHost.current ?: remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            // **The bar says which tab is on, which it did not before.**
            //
            // A tab is one thing a screen reader should land on and hear named
            // — "Home, tab, selected" — and this app told it nothing at all
            // until a driven test needed to know which tab was selected and
            // found there was no way to ask. That is the same gap a person
            // using TalkBack or VoiceOver had.
            //
            // Measured with `uiautomator dump` at each step, because none of
            // this is visible:
            //
            //  * unmerged, `selected` reached the platform tree on **no node**;
            //  * merged, it arrives — but Compose emits the flag and the name
            //    on **two sibling nodes**, and moving this modifier to either
            //    end of the chain does not join them. Recorded rather than
            //    fought: what matters is that both facts are now in the tree.
            .semantics(mergeDescendants = true) {
                // `isSelected`, not `selected`: inside this lambda the name
                // `selected` is the semantics property itself, so
                // `this.selected = selected` reads the receiver rather than the
                // parameter — and the flag came out false for the tab that was
                // plainly on. Measured with `uiautomator dump`.
                selected = isSelected
                role = Role.Tab
                // Named here as well as drawn.
                //
                // A merged node inherits no name from a `Text` inside it as far
                // as the platform tree is concerned — measured, the node
                // carrying `selected` came out with an empty label while the
                // word sat on a separate node beside it. So the one element a
                // reader lands on says which tab it is *and* whether it is on.
                contentDescription = label
            }
            // Measured, not intrinsic. The item's width is the caller's share of
            // a capsule that is itself moving, and an item that sized itself
            // would fight it — the glyph would drift as the pane closed rather
            // than sit still while the pane arrives around it.
            .width(width)
            // Nothing to press once it has no width. A tab that has given up its
            // room and still answers is the dead button §5 of the server charter
            // refuses, in the one shape nothing on screen distinguishes.
            .then(
                if (width > 0.dp) {
                    // haptic-guard: BottomBar's onClick ticks, for a press and for the tab picked by a drag
                    Modifier.clickable(
                        interactionSource = source,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            // Clipped, so the glyph goes with the room rather than spilling out
            // of a pane that has closed around it.
            .clipToBounds()
            .padding(vertical = Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TabGlyph(
            tab = tab,
            // Filled once the pill has mostly arrived, so the shape changes with
            // the colour rather than a beat after it.
            selected = lit > 0.5f,
            // The chosen tab wears the brand's colour.
            //
            // This app's rule was the opposite — *"the selected tab is
            // brighter, not a different colour: the design system has one accent
            // and it belongs to the brand, not to navigation"* — and it is
            // reversed deliberately, against a screen recording of Apple Music
            // where the accent is exactly what says which tab you are on. The
            // cost is that red now means two things in this app: what is live,
            // and where you are.
            //
            // Lerped rather than switched, so it crosses with the pill.
            tint = lerpColor(Tokens.text2, Tokens.brand, lit),
            // Icon-only and larger, Facebook's bar rather than Apple Music's:
            // no label under the glyph, so the bar is shorter and the glyph fills
            // it. The name still reaches a screen reader through the semantics
            // `contentDescription` above; it is only the drawn word that goes.
            modifier = Modifier.size(28.dp),
        )
    }
}

/**
 * How tall the top bar is over each tab's page: the status inset and that
 * tab's own row under it. A swipe shows two tabs at once, so a page reads its
 * own through [TabTopBar] rather than the current tab's.
 */
class TopBarHeights(private val status: Dp, private val hidden: Float, private val row: (Tab) -> Dp) {
    fun height(tab: Tab): Dp = status + row(tab)

    /** Where the bar ends as it slides away, never above the status bar: what a pinned heading sits under. */
    fun bottom(tab: Tab): Dp = maxOf(height(tab) * (1f - hidden), status)
}

val LocalTopBarHeights = compositionLocalOf<TopBarHeights?> { null }

/** A tab's page, its lists measuring from that tab's own top bar. */
@Composable
fun TabTopBar(tab: Tab, content: @Composable () -> Unit) {
    val heights = LocalTopBarHeights.current
    if (heights == null) {
        content()
        return
    }
    CompositionLocalProvider(
        LocalTopBarHeight provides heights.height(tab),
        LocalTopBarBottom provides heights.bottom(tab),
        content = content,
    )
}
