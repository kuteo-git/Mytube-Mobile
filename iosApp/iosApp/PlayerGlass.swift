import SwiftUI
import ComposeApp

/// The panes of glass over the video, drawn by iOS so they can be Liquid Glass.
///
/// # Why these are not drawn by Compose like everything else
///
/// `glassSurface` in Kotlin is paint — a dark fill, a sheen, a rim — and it is
/// paint because a backdrop blur over the picture is impossible from inside
/// Compose: the video is an `AVPlayerLayer` in a `UIKitView`, which Compose
/// never draws into the layer `BarBackdrop` samples. It was reported from the
/// phone exactly that way: the controls have glass turned on and do not blur.
///
/// **Measured before this file existed**, the same way `ShellBar.swift` was: a
/// throwaway capsule with `.glassEffect()`, laid over the whole Compose hosting
/// view, over a playing video. Two screenshots 1.2s apart — the content inside
/// the capsule was blurred, and it *changed* between them. A single screenshot
/// would not have told a live sample from a stale snapshot.
///
/// # What this file is not allowed to know
///
/// Where anything goes. Every rectangle here arrives from Kotlin, which laid the
/// controls out exactly as it does on Android and then declined to paint them.
/// That is the whole reason there is no `padding` or size constant in this file:
/// two shells drift when both of them own the numbers, and this one owns none.
@available(iOS 26.0, *)
struct PlayerGlass: View {
    let panes: [NativeGlassPane]


    var body: some View {
        // A GeometryReader rather than a ZStack: the rectangles are in the
        // hosting view's coordinates, which is the whole screen, and `.position`
        // takes a centre in the parent's space.
        GeometryReader { _ in
            ForEach(panes.filter { $0.menuFrom == nil }, id: \.id) { standing($0) }
        }
        // The panes fade rather than vanish.
        //
        // Compose fades its own controls out and then drops the composable; the
        // pane leaves this side only at the end of that, so without a fade of
        // its own the glass stays solid through the whole fade and then pops.
        // Measured on the simulator — it reads as the picture blinking.
        //
        // Keyed on the ids, not the panes: the rectangles change while a video
        // is playing (the clock is a pane's width) and animating on those would
        // slide every control every second.
        .animation(.easeInOut(duration: 0.2), value: panes.map(\.id))
        // Over them, and outside their fade: a menu's glass came in as slowly as
        // that, and was half grown before it showed.
        .overlay {
            GeometryReader { _ in
                ForEach(panes.filter { $0.menuFrom != nil }, id: \.id) { pane in
                    if let from = pane.menuFrom { MenuGlass(pane: pane, from: from, contents: contents(pane)) }
                }
            }
        }
        .ignoresSafeArea(.all)
    }

    /// A pane where it stands: the player's discs, its pill, the bar.
    private func standing(_ pane: NativeGlassPane) -> some View {
        contents(pane)
            .environment(\.colorScheme, .dark)
            .glassEffect(.regular.tint(Self.tint), in: shape(pane))
            // The pane blooms, because the pane is the button. Compose
            // says when it is pressed: it takes every touch here, so a
            // drag that starts on a disc is the picture's drag. A SwiftUI
            // `Button` kept such a drag from Compose, and upright
            // fullscreen could not be left by a swipe up from the pause
            // disc (2026-12-19).
            //
            // The springs mirror Kotlin's: `StiffnessHigh` with
            // `DampingRatioMediumBouncy` going down, `StiffnessMedium`
            // with `DampingRatioLowBouncy` coming back, as responses
            // (2π/√k): 0.06s and 0.16s. 6dp, as `pressSquish` grows.
            .scaleEffect(pane.pressed ? Self.bloom(pane) : 1)
            .zIndex(pane.pressed ? 1 : 0)
            .animation(
                pane.pressed
                    ? .spring(response: 0.06, dampingFraction: 0.5)
                    : .spring(response: 0.16, dampingFraction: 0.35),
                value: pane.pressed
            )
            .position(x: pane.x + pane.width / 2, y: pane.y + pane.height / 2)
            // Kotlin says when to start fading, not when it has finished.
            //
            // Compose fades its own controls and drops the composable at the
            // end of that; a pane that waited for the disposal stayed solid
            // through the whole fade — measured on the phone in fullscreen
            // as the seek bar leaving a beat before the buttons. So the flag
            // arrives at the start and both sides run the same duration:
            // `CONTROLS_FADE_MILLIS` in `PlayerControls.kt`, 0.2 here, and
            // both say so.
            .opacity(pane.visible ? 1 : 0)
            .offset(x: pane.visible ? 0 : pane.driftX, y: pane.visible ? 0 : pane.driftY)
            .animation(.easeInOut(duration: 0.2), value: pane.visible)
            .allowsHitTesting(false)
            .transition(.opacity)
    }

    /// What a pane holds, laid out from its top left corner.
    private func contents(_ pane: NativeGlassPane) -> some View {
        // No `Color.clear` filling this stack.
        //
        // There was one, to give the stack a size before `.frame` below
        // did — and a `Color` in SwiftUI is a shape that fills its
        // space **and takes touches**. So every tap that landed on a
        // pane was swallowed by it: the button under the finger never
        // fired, and neither did the Compose control still composed
        // beneath. Measured on the simulator — the gear could not be
        // opened at all, and a tap on the pause disc fell through to the
        // picture and merely hid the controls.
        ZStack(alignment: .topLeading) {
            // Sizes the stack, and takes no touches.
            //
            // It was removed outright once, because a bare `Color` in
            // SwiftUI is a shape that fills its space *and* swallows
            // every tap that lands on it. Removing it fixed that and
            // broke the buttons a different way: every item is placed
            // with `.position`, which reports the size it was offered
            // rather than contributing one, so with nothing else in the
            // stack it laid out at zero. The `.frame` below then drew
            // the pane at the right size over content whose hit-test
            // region had already been decided at 0x0 — glyphs visible,
            // presses landing nowhere. Measured on the simulator: CC,
            // the gear and all three transport discs were dead while
            // taps on the picture still worked.
            //
            // `allowsHitTesting(false)` is the whole difference: it
            // sizes the stack, as it always did, and refuses the touches
            // it was deleted for taking.
            Color.clear.allowsHitTesting(false)
            ForEach(pane.items, id: \.id) { item in
                // A glyph only. The control under it is Compose's,
                // which takes the touch (see `pressed` below).
                face(item)
                .foregroundStyle(tint(item))
                // Relative to the pane, because that is what the ZStack
                // is anchored to. Kotlin reports both in screen
                // coordinates and the subtraction happens here rather
                // than there: the pane is what moves, and an item that
                // carried an absolute position would need re-reporting
                // every time its pane did.
                .position(
                    x: item.x - pane.x + item.width / 2,
                    y: item.y - pane.y + item.height / 2
                )
            }
        }
        .frame(width: pane.width, height: pane.height)
    }

    /// A glyph, a word, or a dot — whichever this item is.
    ///
    /// The size and the box are Kotlin's in every case: `item.width` and
    /// `item.height` are what the composable measured, so a title truncated to
    /// fit a landscape phone is truncated to the same width here.
    @ViewBuilder
    private func face(_ item: NativeGlassItem) -> some View {
        // Aligned here as well as in the frame below: the capsule fills the whole
        // rectangle, so it is this stack that places a narrower word in it.
        ZStack(alignment: item.alignStart ? .leading : .center) {
            // `PILL_WASH` and the pill's inset in Kotlin.
            Capsule()
                .fill(.white.opacity(0.12))
                .padding(4)
                .opacity(item.lit ? 1 : 0)
                .animation(.easeInOut(duration: 0.2), value: item.lit)
            if item.dot {
                Circle().frame(width: item.width, height: item.height)
            } else if item.bar {
                Capsule().frame(width: item.width, height: item.height)
            } else if item.symbol.isEmpty {
                Text(item.text)
                    .font(.system(size: item.pointSize, weight: item.bold ? .medium : .regular))
                    .lineLimit(1)
                    .truncationMode(.tail)
            } else {
                Image(systemName: item.symbol)
                    .font(.system(size: item.pointSize))
            }

            // On is an underline, never a filled glyph.
            //
            // Kotlin learned this one the expensive way and the note is in
            // `PlayerControls.kt`: the filled CC icon was a white box with the
            // letters knocked out, and a tint repaints every path, so it became
            // a solid white square. A mark beside the glyph cannot have that
            // fault.
            //
            // A ZStack, not a VStack: the mark is drawn *over* the button. A
            // VStack was the first version and it was reported at once — the
            // mark takes a row of its own, so the glyph is pushed off the centre
            // of its own button whether or not the mark is showing.
            if item.on {
                VStack {
                    Spacer()
                    Rectangle().frame(width: 22, height: 2)
                }
                .padding(.bottom, 8)
            }
        }
        // **Where the surplus goes, and Kotlin decides.**
        //
        // The rectangle is the one Compose measured, in Compose's metrics, and
        // SwiftUI renders the same string narrower — measured on the clock, a
        // 74pt frame holding 65.3pt of text. `.frame(width:height:)` centres by
        // default, so every line drifts right by half of a surplus that grows
        // with its own length.
        //
        // That is invisible until two lines are stacked. Reported from the
        // phone: in fullscreen the title and the channel under it did not share
        // a left edge — measured on that screenshot, 398px against 365px, the
        // title 13.7pt into its frame against the channel's 2.7. A title long
        // enough to be *truncated* fills its frame and lines up perfectly,
        // which is why this hid for so long.
        //
        // The probe that settled it printed what Kotlin publishes: `title
        // x=119.0` and `title-channel x=119.0`, the same edge to the point. So
        // nothing was misplaced; each line was centred in a surplus of its own.
        //
        // Leading everywhere was the first fix and it is wrong for the clock,
        // whose pill would go from 14.4pt of padding each side to 10 and 18.7.
        // So the choice crosses as `alignStart` — see its note on the Kotlin
        // side — and a symbol or a dot ignores it, because Compose centres
        // those already.
        .frame(
            width: item.width,
            height: item.height,
            alignment: item.alignStart ? .leading : .center
        )
        .contentShape(Rectangle())
    }

    /// White at whatever solidity Kotlin asked for, unless it sent a colour.
    ///
    /// The live badge's red arrives as `0xAARRGGBB` rather than being named
    /// here: it is `Tokens.brand`, and a Swift copy of it is a second place it
    /// can be wrong.
    private func tint(_ item: NativeGlassItem) -> Color {
        guard item.tintArgb != 0 else { return .white.opacity(item.opacity) }
        return argbColor(item.tintArgb, opacity: item.opacity)
    }

    /// `0xAARRGGBB` as a colour, its alpha scaled by `opacity`.
    private func argbColor(_ value: Int64, opacity: Double) -> Color {
        let argb = UInt32(truncatingIfNeeded: value)
        return Color(
            .sRGB,
            red: Double((argb >> 16) & 0xFF) / 255,
            green: Double((argb >> 8) & 0xFF) / 255,
            blue: Double(argb & 0xFF) / 255,
            opacity: Double((argb >> 24) & 0xFF) / 255 * opacity
        )
    }

    /// A capsule, or a rounded rectangle. `-1` is the capsule, as `GlassPaneShape`
    /// on the Kotlin side documents — a sentinel that is not a legal radius, so
    /// it cannot be mistaken for one.
    private func shape(_ pane: NativeGlassPane) -> AnyShape {
        pane.cornerRadius < 0
            ? AnyShape(Capsule())
            : AnyShape(RoundedRectangle(cornerRadius: pane.cornerRadius))
    }

    /// The same tone `ShellBar` holds over its glass, and for the same measured
    /// reason: `.regular` takes its colour from what passes under it, and over a
    /// bright frame an untinted pane goes nearly white and takes the white glyphs
    /// with it. This is the platform's `TINT_GLASS`.
    fileprivate static let tint = Color.black.opacity(0.55)

    /// How far a pressed pane grows past each edge, as a scale.
    ///
    /// A distance rather than a ratio, for the reason `pressSquish` gives: 6dp
    /// is a fifth of a small disc and a fiftieth of a wide pill, so small
    /// controls feel springy and large ones barely move without anyone deciding
    /// that they should. `PRESS_INSET` in Kotlin, and both copies say so.
    private static func bloom(_ pane: NativeGlassPane) -> CGFloat {
        let inset: CGFloat = 6
        let byWidth = pane.width > 0 ? (pane.width + inset * 2) / pane.width : 1
        let byHeight = pane.height > 0 ? (pane.height + inset * 2) / pane.height : 1
        return min(byWidth, byHeight)
    }
}

/// A menu Kotlin lays out, moved as the system moves its own: the glass comes out
/// of the button that opened it, and goes back into it.
@available(iOS 26.0, *)
private struct MenuGlass<Contents: View>: View {
    let pane: NativeGlassPane
    let from: NativeGlassRect
    let contents: Contents

    @State private var open = false

    var body: some View {
        GrowingGlass(
            grown: open ? 1 : 0, height: pane.height,
            pane: pane, from: from, contents: contents
        )
        // The row the voice brings makes the menu taller, not another menu.
        .animation(.spring(response: 0.3, dampingFraction: 0.85), value: pane.height)
        .allowsHitTesting(false)
        // It grows, so it does not fade in over that as the other panes do.
        .transition(.identity)
        // A moment after it arrives, or its glass is first drawn part grown.
        .task {
            try? await Task.sleep(for: .milliseconds(20))
            move(pane.visible)
        }
        .onChange(of: pane.visible) { _, visible in move(visible) }
    }

    /// Closing is as long as `NATIVE_MENU_CLOSE_MILLIS` keeps the menu composed.
    private func move(_ visible: Bool) {
        withAnimation(visible ? .spring(response: 0.36, dampingFraction: 0.7) : .spring(response: 0.26, dampingFraction: 0.95)) {
            open = visible
        }
    }
}

/// A menu part of the way out of its button: a drop, round until it is half
/// grown, then the menu's own corners.
@available(iOS 26.0, *)
private struct GrowingGlass<Contents: View>: View, Animatable {
    /// 0 in the button, 1 where Kotlin put the menu, a little past it on the way.
    var grown: CGFloat
    /// The menu's, on its way to `pane.height` when a row comes or goes.
    var height: CGFloat
    let pane: NativeGlassPane
    let from: NativeGlassRect
    let contents: Contents

    var animatableData: AnimatablePair<CGFloat, CGFloat> {
        get { AnimatablePair(grown, height) }
        set { (grown, height) = (newValue.first, newValue.second) }
    }

    var body: some View {
        let below = pane.y + pane.height / 2 > from.y + from.height / 2
        let size = CGSize(width: max(1, between(from.width, pane.width)), height: max(1, between(from.height, height)))
        // From the edge at the button, so a row coming in leaves that edge where it is.
        let middle = below ? pane.y + height / 2 : pane.y + pane.height - height / 2
        let settled = min(max(grown * 2 - 1, 0), 1)
        let round = min(size.width, size.height) / 2
        let shape = RoundedRectangle(cornerRadius: round + (min(pane.cornerRadius, round) - round) * settled)
        let shown = min(max(grown * 1.6 - 0.2, 0), 1)
        contents
            .scaleEffect(0.5 + 0.5 * grown, anchor: UnitPoint(x: 1, y: below ? 0 : 1))
            .blur(radius: 8 * (1 - shown))
            .opacity(shown)
            .frame(width: size.width, height: size.height, alignment: below ? .topTrailing : .bottomTrailing)
            // A menu scrolls, and what scrolls is cut at its edge.
            .clipShape(shape)
            .environment(\.colorScheme, .dark)
            .glassEffect(.regular.tint(PlayerGlass.tint), in: shape)
            // Glass fades itself in as it arrives, unless told not to.
            .glassEffectTransition(.identity)
            // The button has its own glass, so the drop is gone once it is back in:
            // all but, since glass at nothing is made anew, late, on the way out.
            .opacity(min(max(grown * 6, 0.02), 1))
            .position(
                x: between(from.x + from.width / 2, pane.x + pane.width / 2),
                y: between(from.y + from.height / 2, middle)
            )
    }

    private func between(_ start: CGFloat, _ end: CGFloat) -> CGFloat { start + (end - start) * grown }
}

/// What Kotlin pushes, held where SwiftUI can watch it.
///
/// Separate from `ShellModel` because the two answer to different things — that
/// one is the shell's chrome, this one is whatever the player currently has on
/// screen — and because a single `@Observable` holding both would redraw the tab
/// bar every time the controls faded.
@available(iOS 26.0, *)
@Observable
final class PlayerGlassModel {
    var panes: [NativeGlassPane] = []

    func connect() {
        NativeGlassBridge.shared.onPanes = { [weak self] panes in
            self?.panes = panes
        }
    }
}
