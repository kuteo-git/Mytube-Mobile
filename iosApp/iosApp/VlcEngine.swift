import UIKit
import MobileVLCKit
import ComposeApp

/// VLC behind Kotlin's `VlcEngine` — the engine a video is handed to while the
/// equaliser or the room is on. When, and how the hand-over is made, is
/// `AvVideoPlayer`'s (Kotlin); this is only the engine, and as thin as VLCKit
/// allows.
///
/// Swift rather than Kotlin because MobileVLCKit is linked into the app, not
/// the Kotlin framework, and the room needs libVLC internals (`VlcInternals.m`).
final class VlcKitEngine: NSObject, VlcEngine {
    private let player = VLCMediaPlayer()
    private let surface = UIView()

    private var equalizerOn = false
    private var preamp: Float = 0
    private var gains: [Float] = []
    private var reverbOn = false

    /// The chain libVLC is running now. Setting the equaliser resets it to
    /// "equalizer" (or nothing), so it is tracked to know when ours must be
    /// put back.
    private var runningChain = ""

    /// A slider dragged sends a curve every frame, and every curve restarts
    /// VLC's filter chain. The latest one is applied at most this often.
    private var curveDue: Timer?
    private var curveAppliedAt: CFTimeInterval = 0

    private var cropKey = ""

    override init() {
        super.init()
        surface.backgroundColor = .black
        surface.isUserInteractionEnabled = false
        player.drawable = surface
    }

    var view: UIView { surface }

    func open(url: String) {
        guard let address = URL(string: url) else { return }
        player.media = VLCMedia(url: address)
        // The chain belongs to the player and is inherited by the audio
        // output the next play builds.
        applyChain(force: true)
    }

    func play() { player.play() }

    func pause() { player.pause() }

    func stop() {
        curveDue?.invalidate()
        curveDue = nil
        player.stop()
    }

    func seek(seconds: Double) {
        player.time = VLCTime(number: NSNumber(value: Int(max(0, seconds) * 1000)))
    }

    var reportedSeconds: Double { vlc_internals_time(player) }

    var durationSeconds: Double {
        let ms = player.media?.length.intValue ?? 0
        return ms > 0 ? Double(ms) / 1000 : 0
    }

    var isPlaying: Bool { player.isPlaying }

    var hasEnded: Bool { player.state == .ended }

    var hasFailed: Bool { player.state == .error }

    func setMuted(muted: Bool) {
        player.audio?.isMuted = muted
    }

    /// VLC's volume is 0–200, 100 as recorded; the narrator's levels are
    /// fractions of the video's own.
    func setVolume(level: Float) {
        player.audio?.volume = Int32(max(0, min(2, level)) * 100)
    }

    func setEqualizer(on: Bool, preampDb: Float, gainsDb: KotlinFloatArray) {
        let curve = (0..<gainsDb.size).map { gainsDb.get(index: $0) }
        if on == equalizerOn && preampDb == preamp && curve == gains { return }
        let switched = on != equalizerOn
        equalizerOn = on
        preamp = preampDb
        gains = curve
        // On or off is applied at once; a curve moving under a finger waits
        // its turn.
        let wait = Self.curveInterval - (CACurrentMediaTime() - curveAppliedAt)
        if switched || wait <= 0 {
            applyCurve()
        } else if curveDue == nil {
            curveDue = Timer.scheduledTimer(withTimeInterval: wait, repeats: false) { [weak self] _ in
                self?.applyCurve()
            }
        }
    }

    func setReverb(on: Bool, size: Float, damping: Float, width: Float, dry: Float, wet: Float) {
        // Freeverb's controls are read live by the filter; setting them
        // restarts nothing.
        vlc_internals_set_float(player, "spatializer-roomsize", size)
        vlc_internals_set_float(player, "spatializer-damp", damping)
        vlc_internals_set_float(player, "spatializer-width", width)
        vlc_internals_set_float(player, "spatializer-dry", dry)
        vlc_internals_set_float(player, "spatializer-wet", wet)
        if on != reverbOn {
            reverbOn = on
            applyChain(force: false)
        }
    }

    /// A broadcast's own captions, matched by language in the track's name.
    /// Best effort: VLC names tracks as the stream does, and none is shown
    /// when nothing matches.
    func showSubtitles(language: String) {
        guard !language.isEmpty else {
            player.currentVideoSubTitleIndex = -1
            return
        }
        let names = player.videoSubTitlesNames.compactMap { $0 as? String }
        let indexes = player.videoSubTitlesIndexes.compactMap { ($0 as? NSNumber)?.int32Value }
        if let at = names.firstIndex(where: { $0.lowercased().contains(language.lowercased()) }),
           at < indexes.count {
            player.currentVideoSubTitleIndex = indexes[at]
        }
    }

    /// Cropped to the box's shape, as `AVLayerVideoGravityResizeAspectFill`
    /// does, or whole. Set only when the shape changes: the box is resized on
    /// every frame of a drag.
    func setFill(fill: Bool, width: Double, height: Double) {
        let key = fill && width > 0 && height > 0 ? "\(Int((width / height * 100).rounded())):100" : ""
        if key == cropKey { return }
        cropKey = key
        if key.isEmpty {
            player.videoCropGeometry = nil
        } else {
            key.withCString { player.videoCropGeometry = UnsafeMutablePointer(mutating: $0) }
        }
    }

    private func applyCurve() {
        curveDue?.invalidate()
        curveDue = nil
        curveAppliedAt = CACurrentMediaTime()
        if equalizerOn {
            let equalizer = VLCAudioEqualizer()
            for band in equalizer.bands where Int(band.index) < gains.count {
                band.amplification = gains[Int(band.index)]
            }
            equalizer.preAmplification = preamp
            player.equalizer = equalizer
            runningChain = "equalizer"
        } else {
            player.equalizer = nil
            runningChain = ""
        }
        applyChain(force: false)
    }

    /// The equaliser and the room, in that order: the room is heard after the
    /// curve, as on the web.
    private func applyChain(force: Bool) {
        let chain = [equalizerOn ? "equalizer" : nil, reverbOn ? "spatializer" : nil]
            .compactMap { $0 }
            .joined(separator: ":")
        if !force && chain == runningChain { return }
        vlc_internals_set_audio_filters(player, chain)
        runningChain = chain
    }

    private static let curveInterval: CFTimeInterval = 0.15
}

/// Handed to Kotlin through `MainViewController`.
final class VlcKitEngines: NSObject, VlcEngineFactory {
    func create() -> VlcEngine { VlcKitEngine() }
}
