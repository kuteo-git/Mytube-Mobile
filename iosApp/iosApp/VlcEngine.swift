import UIKit
import MobileVLCKit
import ComposeApp

/// VLC behind Kotlin's `VlcEngine`: the engine every video plays on.
/// What to play and when is `VlcVideoPlayer`'s (Kotlin); this is only the
/// engine, and as thin as VLCKit allows.
///
/// Swift rather than Kotlin because MobileVLCKit is linked into the app, not
/// the Kotlin framework, and the precise clock is a libVLC internal
/// (`VlcInternals.m`).
final class VlcKitEngine: NSObject, VlcEngine, VLCMediaPlayerDelegate {
    private let player = VLCMediaPlayer()
    private let surface = UIView()

    /// The curve VLC was last given, as libVLC's band string and preamp.
    private var appliedCurve = ""

    private var cropKey = ""

    /// libVLC is `.ended` for an instant and `.stopped` straight after
    /// (measured), so a state read on a tick never saw the end: kept here
    /// until the player is opened, sought or played again.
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
        // The equaliser is in the chain from the start, flat when it is off:
        // putting it in or taking it out rebuilds VLC's audio output, 1.6 s
        // of silence, where a curve changed in place is heard at once.
        let flat = VLCAudioEqualizer()
        flat.preAmplification = Self.unityPreamp
        player.equalizer = flat
        vlc_internals_add_limiter(player)
        let center = NotificationCenter.default
        center.addObserver(self, selector: #selector(leftForeground), name: UIApplication.didEnterBackgroundNotification, object: nil)
        center.addObserver(self, selector: #selector(returnedToForeground), name: UIApplication.willEnterForegroundNotification, object: nil)
    }

    var view: UIView { surface }

    func open(url: String, audioTrack: Int32) {
        guard let address = URL(string: url) else { return }
        pictureTrack = -1
        ended = false
        let media = VLCMedia(url: address)
        // A decoder that starts between keyframes, as it does when the picture
        // comes back from the background, otherwise shows grey smears for
        // seconds (measured); without them it shows black until the next one.
        media.addOption(":no-avcodec-corrupted")
        // No subtitle track of the file's own: a film's MKV marks one as its
        // default, and VLC drew it under the app's overlay (two lines at once).
        // A broadcast's captions are still chosen by `showSubtitles`.
        media.addOption(":sub-language=none")
        // A film opened in its Vietnamese track starts in it, rather than in
        // the file's default for the first second.
        if audioTrack >= 0 {
            media.addOption(":audio-track=\(audioTrack)")
        }
        // The equaliser stays with the player and is inherited by the audio
        // output the next play builds.
        player.media = media
    }

    func play() {
        ended = false
        player.play()
    }

    func pause() { player.pause() }

    func stop() {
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

    /// A frame of the media opened last has been displayed: the clock moves
    /// with the sound before the first frame, and the view still shows the
    /// last video's until then. The statistics are the media's, so a new
    /// media starts from none.
    var hasFrame: Bool { (player.media?.statistics.displayedPictures ?? 0) > 0 }

    func setMuted(muted: Bool) {
        player.audio?.isMuted = muted
    }

    /// VLC's volume is 0–200, 100 as recorded; the narrator's levels are
    /// fractions of the video's own.
    func setVolume(level: Float) {
        player.audio?.volume = Int32(max(0, min(2, level)) * 100)
    }

    /// Off is a flat curve rather than no equaliser: see `init`. The boost is
    /// heard either way, kept under full scale by the limiter after it.
    func setEqualizer(gainsDb: KotlinFloatArray, headroomDb: Float, boostDb: Float) {
        let gains = (0..<gainsDb.size).map { gainsDb.get(index: $0) }
        let preamp = Self.unityPreamp - headroomDb + boostDb
        let bands = gains.map { String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), $0) }
            .joined(separator: " ")
        let curve = "\(preamp) \(bands)"
        if curve == appliedCurve { return }
        appliedCurve = curve
        vlc_internals_set_equalizer(player, preamp, bands)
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

    /// VLC lists "Disable" first, as index -1; the file's tracks follow in
    /// its own order.
    func pickAudio(position: Int32) {
        let indexes = player.audioTrackIndexes.compactMap { ($0 as? NSNumber)?.int32Value }.filter { $0 >= 0 }
        guard position >= 0, Int(position) < indexes.count else { return }
        player.currentAudioTrackIndex = indexes[Int(position)]
    }

    /// Cropped to the box's shape, as `AVLayerVideoGravityResizeAspectFill`
    /// does, or whole, or any [fill] fraction between, so the pinch in
    /// landscape settles into the crop as Android's does rather than jumping.
    /// Once VLC knows the video's size this is a scale of the surface, which
    /// the box clips: VLC is never asked to re-render, and the box is resized
    /// on every frame of a drag. Before that, VLC's own crop, whole or not.
    func setFill(fill: Double, width: Double, height: Double) {
        let video = player.videoSize
        guard video.width > 0, video.height > 0, width > 0, height > 0 else {
            setScale(1)
            setCrop(fill >= 0.5 && width > 0 && height > 0 ? "\(Int((width / height * 100).rounded())):100" : "")
            return
        }
        setCrop("")
        let aspect = Double(video.width / video.height)
        let fitted = (width: min(width, height * aspect), height: min(height, width / aspect))
        let covering = max(width / fitted.width, height / fitted.height)
        setScale(1 + (covering - 1) * min(max(fill, 0), 1))
    }

    private func setCrop(_ key: String) {
        if key == cropKey { return }
        cropKey = key
        if key.isEmpty {
            player.videoCropGeometry = nil
        } else {
            key.withCString { player.videoCropGeometry = UnsafeMutablePointer(mutating: $0) }
        }
    }

    private func setScale(_ scale: Double) {
        let transform = CGAffineTransform(scaleX: scale, y: scale)
        if surface.transform == transform { return }
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        surface.transform = transform
        CATransaction.commit()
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

    /// The track comes back on, and a paused video is sent to where it is:
    /// a paused decoder draws nothing, and the watch page came back black
    /// until play was pressed (measured on the simulator, paused 45 s in the
    /// background). A seek decodes from the keyframe before it and draws
    /// the frame it stops on.
    @objc private func returnedToForeground() {
        pictureOffDue?.invalidate()
        pictureOffDue = nil
        pictureOff = false
        if pictureTrack >= 0 {
            player.currentVideoTrackIndex = pictureTrack
            pictureTrack = -1
            if !player.isPlaying, let here = player.time.value {
                player.time = VLCTime(number: here)
            }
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
    /// VLC's equaliser takes its input down by 12 dB to leave room for the
    /// bands (`EQZ_IN_FACTOR`, a quarter) and its preamp gives it back: libVLC's
    /// own Flat preset is +12. At 0 the "boost" was 12 dB under no equaliser.
    static let unityPreamp: Float = 12
}

/// Handed to Kotlin through `MainViewController`.
final class VlcKitEngines: NSObject, VlcEngineFactory {
    func create() -> VlcEngine { VlcKitEngine() }
}
