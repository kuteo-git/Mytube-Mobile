package com.mytube.app.ui.shell

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import com.mytube.app.ui.home.stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.BoxWithConstraints
import com.kyant.backdrop.Backdrop
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.ui.home.Space
import com.mytube.app.ui.theme.Tokens
import kotlin.math.roundToInt

/**
 * One row of an overflow menu.
 *
 * A label and what pressing it does. Nothing about where it is drawn, because
 * the card that offers it does not know — see [MenuHost]. [checked] marks the
 * row that is the current choice, in a menu that is a choice of one: a tick
 * beside it, a change of kind rather than of shade.
 */
data class MenuAction(
    val label: String,
    val checked: Boolean,
    /** The heading it stands under with the rows beside it that say the same, or empty for none. */
    val section: String = "",
    /** Pressing it leaves the menu open: a switch somebody watches turn, not a choice made. */
    val staysOpen: Boolean = false,
    /** A slider under the row, or null for none. */
    val level: MenuLevel? = null,
    val onClick: () -> Unit,
)

/** A level dragged in a menu, from 0 to 1. [says] names it for a screen reader: nothing is drawn beside it. */
data class MenuLevel(val says: String, val value: Float, val onChange: (Float) -> Unit)

/**
 * The one menu that can be open, and where it is anchored.
 *
 * # Why this is a global rather than a popup
 *
 * A menu used to be Material's `DropdownMenu`, which is paint rather than glass,
 * and the file that said so gave two reasons that were both true:
 *
 * - **A popup renders in its own layer with its own coordinate space**, so a
 *   sampled backdrop there draws the slice of the app from the top of the
 *   screen. That is the failure `SheetBackdrop.kt` recorded and `GlassSheet` was
 *   built to escape.
 * - **The anchor sits inside the layer the shell records**, where a sampled
 *   backdrop is not a wrong picture but a segfault — `PullGlass` and
 *   `GlassAlert` each paid for that one.
 *
 * Both are about *where the menu is drawn*, and neither is about a menu. So the
 * menu is drawn where the sheets and the alert are: as an ordinary child of the
 * root `Box`, outside the recording, at real coordinates. The card keeps the
 * button and publishes the rectangle it landed on; `App.kt` draws the rest.
 *
 * **One menu at a time is not a simplification, it is what a menu is.** Opening
 * a second closes the first on every platform, so a single slot cannot be wrong
 * — and it is what lets a card, which is deep inside a list, hand its menu to
 * the root of the app without threading a callback through four screens.
 */
object MenuHost {
    var anchor by mutableStateOf(Rect.Zero)
        private set

    /**
     * Where the pane ended up, so a press can be told inside from outside.
     *
     * Written by [GlassMenu] once it has been placed, read by
     * [dismissMenuOnOutsidePress] — which lives on the root of the app and
     * therefore cannot see the pane any other way.
     */
    var pane by mutableStateOf(Rect.Zero)
        internal set
    val actions = mutableStateListOf<MenuAction>()
    var open by mutableStateOf(false)
        private set

    /**
     * What the pane samples: whatever the button that opened it sits over. On
     * the player that is the picture's recording; the shell's would frost the
     * tab hidden behind the player (reported from the phone, the voice menu
     * over a film showing the feed's colours).
     */
    var over by mutableStateOf<Backdrop?>(null)
        private set

    /**
     * Opened from a control in a [GlassPane]. Pressed again that control closes
     * the menu, so the root leaves the press alone; and where the platform
     * draws those panes it draws the menu too, or they would lie over it.
     */
    var fromPane by mutableStateOf(false)
        private set

    /** Hung from the button's left side: under it, or over it, is a column of others. */
    var beside by mutableStateOf(false)
        private set

    fun show(at: Rect, over: Backdrop?, items: List<MenuAction>, fromPane: Boolean, beside: Boolean) {
        if (items.isEmpty()) return
        anchor = at
        this.fromPane = fromPane
        this.beside = beside
        this.over = over
        actions.clear()
        actions.addAll(items)
        open = true
    }

    fun dismiss() {
        open = false
    }
}

/**
 * The menu itself, drawn at the root and made of the same glass as the bars.
 *
 * Placed by hand, because nothing places it any more: it hangs from the anchor's
 * **bottom right**, which is where a menu opened by a button on the right of a
 * row belongs, and flips above the anchor when there is not room below. A popup
 * did this for free and charged the material for it.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun BoxScope.GlassMenu() {
    // Kept while it plays its exit, the same reason [GlassSheet] keeps its
    // target: an `if` around the node removes the thing the exit animates on, so
    // the menu would vanish rather than fade.
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = MenuHost.open
    if (!shown.targetState && !shown.currentState) return

    BackHandler(MenuHost.open) { MenuHost.dismiss() }

    // The root's own size, not `LocalWindowInfo`'s: on the phone (Android 12,
    // Huawei) the window info still held the other orientation's size one
    // rotation later, and the menu opened in fullscreen was pushed to the
    // middle of the screen by a width of 1236 in a window 2676 wide.
    BoxWithConstraints(Modifier.matchParentSize()) {
    val container = IntSize(constraints.maxWidth, constraints.maxHeight)
    val density = LocalDensity.current
    val native = LocalNativeGlass.current && MenuHost.fromPane

    val margin = with(density) { Space.md.toPx() }
    val gap = with(density) { Space.xs.toPx() }
    val anchor = MenuHost.anchor

    // Which corner of the pane the button is at, as a fraction of the pane.
    //
    // A menu that grows from its own centre reads as a panel appearing over the
    // page; one that grows from the button reads as the button becoming the
    // menu. The anchor is already known — it is what places the pane — so the
    // origin costs nothing but this arithmetic, and it stays correct when the
    // pane flips above the button rather than below it.
    var origin by remember { mutableStateOf(TransformOrigin(1f, 0f)) }

    // Placed as it is measured, so a menu that hangs above its button and grows
    // by a row is never drawn for a frame where the shorter one stood.
    val place = Modifier.layout { measurable, limits ->
        val room = menuRoom(container.height, anchor, gap, margin, MenuHost.beside)
        val menu = measurable.measure(limits.copy(minWidth = 0, minHeight = 0, maxHeight = room))
        val at = menuPlace(container, anchor, IntSize(menu.width, menu.height), gap, margin, MenuHost.beside)
        // Published for the root's watcher — see [dismissMenuOnOutsidePress].
        MenuHost.pane = Rect(at, Size(menu.width.toFloat(), menu.height.toFloat()))
        origin = TransformOrigin(
            pivotFractionX = ((anchor.center.x - at.x) / menu.width).coerceIn(0f, 1f),
            pivotFractionY = ((anchor.center.y - at.y) / menu.height).coerceIn(0f, 1f),
        )
        layout(container.width, container.height) { menu.place(at.x.roundToInt(), at.y.roundToInt()) }
    }

    AnimatedVisibility(
        visibleState = shown,
        // Springs, not tweens, and it overshoots: the same movement a pressed
        // control makes when it is let go — see [GlassPress]. A menu that eases
        // in linearly is an animation playing; one that arrives past its size
        // and settles is a thing made of something.
        // The platform moves a menu it draws out of its button and back, and would
        // be told of one that is still growing: there this only keeps it
        // composed until it is back in.
        enter = if (native) EnterTransition.None else fadeIn(spring(stiffness = Spring.StiffnessHigh)) +
            scaleIn(
                initialScale = 0.85f,
                transformOrigin = origin,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        exit = if (native) fadeOut(tween(NATIVE_MENU_CLOSE_MILLIS)) else fadeOut() + scaleOut(targetScale = 0.85f, transformOrigin = origin),
        // A modal for the remote on a television — see [tvModal].
        modifier = place.tvModal(MenuHost.open),
    ) {
        if (native) {
            CompositionLocalProvider(LocalGlassVisible provides MenuHost.open) {
                GlassPane("menu", GlassPaneShape.Radius(MENU_RADIUS.value.toDouble()), menuFrom = anchor) { MenuRows(MenuHost.actions.toList()) }
            }
            return@AnimatedVisibility
        }
        Box(
            Modifier
                // Wrapped to its widest row, as a menu is everywhere.
                //
                // It had a minimum width, which made a two-word menu a slab the
                // size of a three-word one — a popup wraps, and this replaced a
                // popup. Only the cap stays: a label long enough to reach it is
                // one that should wrap rather than run off the phone.
                .widthIn(max = MAX_WIDTH)
                // What scrolls in it is cut at its edge, not at a square around it.
                .clip(GlassRadius.menu),
        ) {
            // The player's recording is the picture alone, and a menu hung from
            // the picture is taller than it: past its foot there is nothing to
            // sample, and the page's own words stood between the menu's.
            if (MenuHost.fromPane) Box(Modifier.matchParentSize().background(Tokens.bg))
            // Real glass: this node is a sibling of the recording, so it may
            // sample it. That is the whole change.
            // Where nothing is sampled (a television, a clip of the TikTok tab
            // on Android, the effects switched off), the wash a pane falls back
            // to let the card title or the buttons under the menu read through
            // it, a word away from the menu's own. A solid pane there: nothing
            // behind a menu is worth seeing through to.
            if (LocalTelevision.current || MenuHost.over == null) Box(
                Modifier.matchParentSize().clip(GlassRadius.menu).background(Tokens.surface),
            ) else GlassBackdrop(
                Modifier.matchParentSize(),
                MenuHost.over,
                fromTop = true,
                shape = GlassRadius.menu,
                // The bars' tone, not the sheet's.
                //
                // A sheet is a surface somebody stops at, and its 0.95 keeps the
                // feed behind it from competing with its own rows. A menu is
                // three lines opened over a page still being read, and at that
                // tint it is a black rectangle with a rim — which is what the
                // paint version was, and the reason for moving it. Seeing
                // through it is the point.
                //
                // Legibility comes from the blur and the vibrancy rather than
                // from the tint: the tab bar's 10sp labels hold at this value
                // over the same thumbnails these rows cross.
                tint = TINT_GLASS,
            )
            MenuRows(MenuHost.actions.toList())
        }
    }
    }
}

/**
 * The rows, each under its heading, scrolled when the screen is too low for
 * them all.
 *
 * A menu that is a choice is set as the system sets one: its ticks in a column
 * at the left, larger type, a line between its parts. One of plain acts has
 * none of these to line up.
 */
@Composable
internal fun MenuRows(rows: List<MenuAction>) {
    val tick = rememberSelectionTick()
    val choice = rows.any { it.checked }
    // Over the picture the two kinds stand on one screen, in one type.
    val large = choice || MenuHost.fromPane
    val start = if (choice) TICK_COLUMN else if (large) Space.xl else Space.lg
    // `IntrinsicSize.Max` so the rows may fill a pane that is itself only as
    // wide as the widest of them. Without it `fillMaxWidth` inside a wrapped
    // column measures against the screen, and a two-item menu becomes the width
    // of the phone.
    Column(
        (if (choice) Modifier.width(CHOICE_WIDTH) else Modifier.width(IntrinsicSize.Max))
            .verticalScroll(rememberScrollState())
            .padding(vertical = EDGE_PADDING),
    ) {
        rows.forEachIndexed { index, action ->
            val before = rows.getOrNull(index - 1)
            if (before != null && before.section != action.section) MenuLine("menu-$index-line")
            if (action.section.isNotEmpty() && action.section != before?.section) {
                GlassItem(
                    "menu-$index-heading", text = action.section, pointSize = 13.0, opacity = 0.55, alignStart = true,
                    modifier = Modifier.padding(start = start, end = Space.lg, top = Space.sm, bottom = Space.xs),
                ) {
                    Text(action.section, color = Tokens.text2, fontSize = 13.sp, lineHeight = 17.sp)
                }
            }
            // The row squashes under a finger like every other control
            // — one movement for one gesture, whatever it is on.
            val source = remember { MutableInteractionSource() }
            val press = rememberGlassPress(source)
            Row(
                Modifier
                    .pressSquish(press)
                    // The whole row, not the width of its label. A menu
                    // item that only answers where the letters are is
                    // one people press twice — and the empty half of the
                    // row is exactly where a thumb lands.
                    .fillMaxWidth()
                    .height(if (large) LARGE_ROW_HEIGHT else ROW_HEIGHT)
                    .clickable(interactionSource = source, indication = null) {
                        tick()
                        // Closed first. An action that opens a sheet would
                        // otherwise leave the menu standing under it, and the
                        // sheet is drawn later in the same Box — so it would be
                        // a menu on top of the thing it opened.
                        if (!action.staysOpen) MenuHost.dismiss()
                        action.onClick()
                    }
                    .semantics { if (choice) selected = action.checked }
                    .padding(end = if (large) Space.xl else Space.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(start), contentAlignment = Alignment.Center) {
                    if (action.checked) GlassItem("menu-$index-tick", symbol = "checkmark", pointSize = 15.0) {
                        Icon(CheckIcon, contentDescription = null, tint = Tokens.text, modifier = Modifier.size(18.dp))
                    }
                }
                val size = if (large) 17 else 15
                GlassItem("menu-$index-label", text = action.label, pointSize = size.toDouble(), alignStart = true) {
                    Text(
                        text = action.label,
                        color = Tokens.text,
                        fontSize = size.sp,
                        // Without this the row's ink sits high in it: a `Text`
                        // with no line height carries the font's own leading,
                        // with more slack under the glyphs than over them.
                        lineHeight = (size + 1).sp,
                        fontWeight = if (large) FontWeight.Normal else FontWeight.Medium,
                    )
                }
            }
            action.level?.let { MenuSlider(it, Modifier.padding(start = start, end = Space.xl)) }
        }
    }
}

/** As long as `MenuGlass` in `PlayerGlass.swift` takes to shrink into its button. */
private const val NATIVE_MENU_CLOSE_MILLIS = 350

/** What parts a menu's rows. */
@Composable
private fun MenuLine(id: String) = GlassItem(
    id, bar = true, tintArgb = 0x22FFFFFFL,
    modifier = Modifier.padding(horizontal = Space.xl, vertical = 6.dp).fillMaxWidth(),
) { Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.13f))) }

/**
 * The slider under a row. Where the finger has it is kept here: what it changes
 * comes back a frame or two later, and would pull the knob after it.
 */
@Composable
private fun MenuSlider(level: MenuLevel, modifier: Modifier) {
    var value by remember { mutableStateOf(level.value) }
    val set: (Float) -> Unit = { value = it; level.onChange(it) }
    GlassSlider(
        value = value,
        onValueChange = set,
        valueRange = 0f..1f,
        onGlass = true,
        modifier = modifier.semantics {
            contentDescription = level.says
            progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(0f, 1f), 0f..1f)
            setProgress { set(it.coerceIn(0f, 1f)); true }
        },
    )
}

/**
 * The most height a menu hung from [anchor] may take: the roomier side of it,
 * so its button stays in sight, but never less than half the screen — a button
 * as tall as a card in the middle of it leaves neither side enough. [beside]
 * its button it has the whole screen.
 */
internal fun menuRoom(screen: Int, anchor: Rect, gap: Float, margin: Float, beside: Boolean): Int =
    if (beside) (screen - margin * 2).toInt().coerceAtLeast(0) else maxOf(screen - margin - anchor.bottom - gap, anchor.top - gap - margin, screen / 2f).toInt().coerceAtLeast(0)

/**
 * Where a menu of [size] hung from [anchor] stands.
 *
 * Right edges aligned, then pulled back inside the screen: aligning the left
 * edge instead would put a 200dp panel off the side of the phone for a button
 * that sits 8dp from it. Below when it fits, above when it does not: a menu
 * opened on the last card of a list would otherwise be drawn off the bottom.
 *
 * [beside] its button, at its left: their tops level when the button is in the
 * upper half of the screen, their feet when it is in the lower.
 */
internal fun menuPlace(screen: IntSize, anchor: Rect, size: IntSize, gap: Float, margin: Float, beside: Boolean): Offset {
    if (beside) return Offset(
        x = (anchor.left - gap - size.width).coerceAtLeast(margin),
        y = (if (anchor.center.y < screen.height / 2f) anchor.top else anchor.bottom - size.height)
            .coerceIn(margin, (screen.height - size.height - margin).coerceAtLeast(margin)),
    )
    val below = anchor.bottom + gap
    return Offset(
        x = (anchor.right - size.width).coerceIn(margin, (screen.width - size.width - margin).coerceAtLeast(margin)),
        y = if (below + size.height <= screen.height - margin) below else (anchor.top - gap - size.height).coerceAtLeast(margin),
    )
}

/**
 * Publish this button's rectangle, so the root can draw a menu under it.
 *
 * `boundsInRoot`, not `positionInWindow`: the menu is drawn inside the same root
 * `Box`, and a window coordinate would be off by whatever inset the app is drawn
 * within.
 */
@Composable
fun rememberMenuAnchor(
    /** The control stands in a [GlassPane]: see [MenuHost.fromPane]. */
    inPane: Boolean = false,
    /** See [MenuHost.beside]. */
    beside: Boolean = false,
): Pair<Modifier, (List<MenuAction>) -> Unit> {
    // Where the anchor is, asked only when the menu opens. Kept as bounds from
    // `onGloballyPositioned` it was a walk up the tree and a state write for
    // every card on screen on every frame of a scroll — and on a television
    // every card is an anchor.
    val placed = remember { PlacedAnchor() }
    val modifier = Modifier.onPlaced { placed.coordinates = it }
    val over = LocalPictureBackdrop.current ?: LocalBackdrop.current
    return modifier to { items: List<MenuAction> ->
        val bounds = placed.coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
        MenuHost.show(bounds, over, items, inPane, beside)
    }
}

/** The anchor's layout, read when the menu opens — not state: nothing draws from it. */
private class PlacedAnchor {
    var coordinates: LayoutCoordinates? = null
}

/** The tick beside the current choice, stroked like every other glyph. */
private val CheckIcon: ImageVector by lazy {
    stroke("Check") {
        moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
    }
}

/**
 * A row's height, rather than padding around a label.
 *
 * The label is then centred in a known box and the gaps above and below it are
 * the same by construction. Padding plus a line of text is two numbers and a
 * font's opinion, and the font wins.
 */
private val ROW_HEIGHT = 40.dp

/**
 * The pane's own top and bottom, chosen so the gaps read as one rhythm.
 *
 * Measured on the first version, which had 48dp rows and no padding here: the
 * gap between two labels came out ~37dp against ~19dp at the edges, and it was
 * reported as the items sitting far apart with uneven padding. The arithmetic is
 * forced — a label centred in a row leaves half a row above it and half below,
 * so *between* two labels is a whole row's leftover while at an edge it is half
 * of one. Making them agree means the pane carries the other half, which is
 * this.
 */
private val EDGE_PADDING = 10.dp
private val MAX_WIDTH = 280.dp

/** A menu that is a choice: the system's measures, approved from a drawing of it. */
private val TICK_COLUMN = 43.dp
private val CHOICE_WIDTH = 250.dp
private val LARGE_ROW_HEIGHT = 42.dp

/**
 * Close the menu on the first touch outside it, without eating that touch.
 *
 * **On the root `Box`, and it has to be there.** The first version was a
 * full-screen sibling drawn under the pane, which is what a popup gives for
 * free — and it turned every gesture into two: one to close the menu and another
 * to do the thing. Reported as the menu blocking the scroll, and measured: with
 * a menu open, a drag over the feed dismissed it and the feed did not move.
 *
 * Not consuming the event is not enough, which is the part worth writing down.
 * Compose hit-tests siblings in reverse draw order and **stops at the first one
 * hit** — a node covering the screen takes the gesture from everything beneath
 * it whether or not it consumes anything. An *ancestor* is different: the
 * Initial pass runs parent to child, so the root sees the press first, decides,
 * and the list underneath still receives it. One is a lid; the other is a
 * doorbell.
 *
 * The pane's own rectangle is excluded, or a press on a row would dismiss the
 * menu before that row had its click.
 */
fun Modifier.dismissMenuOnOutsidePress(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type != PointerEventType.Press || !MenuHost.open) continue
            val at = event.changes.first().position
            if (MenuHost.pane.contains(at) || MenuHost.fromPane && MenuHost.anchor.contains(at)) continue
            MenuHost.dismiss()
        }
    }
}