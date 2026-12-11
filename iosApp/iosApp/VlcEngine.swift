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
final class VlcKitEngine: NSObject, VlcEngine, VLCMediaPlayerDelegate {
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

    /// libVLC is `.ended` for an instant and `.stopped` straight after
    /// (measured), so a state read on a tick never saw the end: kept here
    /// until something else is asked of the player.
    private var ended = false

    /// The video track turned off while the app is in the background, to turn
    /// back on; -1 when none is off.
    private var pictureTrack: Int32 = -1
    private var pictureOff = false
    private var pictureOffDue: Timer?

    override init() {
        super.init()
        surface.backgroundColor = .black
        surface.isUserInteractionEnabled = false
        player.drawable = surface
        player.delegate = self
        let center = NotificationCenter.default
        center.addObserver(self, selector: #selector(leftForeground), name: UIApplication.didEnterBackgroundNotification, object: nil)
        center.addObserver(self, selector: #selector(returnedToForeground), name: UIApplication.willEnterForegroundNotification, object: nil)
    }

    var view: UIView { surface }

    func open(url: String) {
        guard let address = URL(string: url) else { return }
        pictureTrack = -1
        ended = false
        let media = VLCMedia(url: address)
        // A decoder that starts between keyframes, as it does when the picture
        // comes back from the background, otherwise shows grey smears for
        // seconds (measured); without them it shows black until the next one.
        media.addOption(":no-avcodec-corrupted")
        player.media = media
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
        ended = false
        player.time = VLCTime(number: NSNumber(value: Int(max(0, seconds) * 1000)))
    }

    var reportedSeconds: Double { vlc_internals_time(player) }

    var durationSeconds: Double {
        let ms = player.media?.length.intValue ?? 0
        return ms > 0 ? Double(ms) / 1000 : 0
    }

    var isPlaying: Bool { player.isPlaying }

    var hasEnded: Bool { ended }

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

    /// Nobody sees the picture in the background, and decoding it was most of
    /// what VLC cost there: 14% of a core against 5.5% without it, AVPlayer
    /// 3.6% (simulator). Turned off only after a while: coming back, the
    /// picture is black until the next keyframe, and a glance at another app
    /// should not cost that.
    @objc private func leftForeground() {
        pictureOffDue = Timer.scheduledTimer(withTimeInterval: Self.pictureGrace, repeats: false) { [weak self] _ in
            self?.pictureOff = true
            self?.stopDecodingPicture()
        }
    }

    @objc private func returnedToForeground() {
        pictureOffDue?.invalidate()
        pictureOffDue = nil
        pictureOff = false
        if pictureTrack >= 0 {
            player.currentVideoTrackIndex = pictureTrack
            pictureTrack = -1
        }
    }

    /// A video opened in the background chooses its tracks as it starts.
    func mediaPlayerStateChanged(_ aNotification: Notification) {
        if player.state == .ended { ended = true }
        if pictureOff { stopDecodingPicture() }
    }

    /// The track is taken from the list: `currentVideoTrackIndex` read -1
    /// while track 3 played (measured).
    private func stopDecodingPicture() {
        guard pictureTrack < 0,
              let track = player.videoTrackIndexes
                .compactMap({ ($0 as? NSNumber)?.int32Value })
                .first(where: { $0 >= 0 })
        else { return }
        pictureTrack = track
        player.currentVideoTrackIndex = -1
    }

    private static let pictureGrace: TimeInterval = 30
    private static let curveInterval: CFTimeInterval = 0.15
}

/// Handed to Kotlin through `MainViewController`.
final class VlcKitEngines: NSObject, VlcEngineFactory {
    func create() -> VlcEngine { VlcKitEngine() }
}
