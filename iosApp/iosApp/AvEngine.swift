import AVFoundation
import UIKit
import ComposeApp

/// AVPlayer behind Kotlin's `IosEngine`: a YouTube video, one the household
/// downloaded, a broadcast. What to play and when is `IosVideoPlayer`'s
/// (Kotlin). Main thread, all of it.
///
/// A call and the headphones coming out are the player's above, for both
/// engines alike.
final class AvEngine: NSObject, IosEngine {
    private let player = AVPlayer()
    private let surface = PictureView()

    /// Opened and not yet played: nothing is fetched until it is.
    private var waiting: AVPlayerItem?

    /// Where a seek is on its way to. Until it lands the player's clock says
    /// where it was.
    private var goingTo: Double?
    private var seeks = 0

    private var framed = false
    private var ended = false
    private var failed = false
    private var captions = ""
    private var behind = UIApplication.shared.applicationState == .background

    override init() {
        super.init()
        // Or a broadcast's default captions show with nobody having asked.
        player.appliesMediaSelectionCriteriaAutomatically = false
        // Keeping the screen on is the watch page's to say.
        player.preventsDisplaySleepDuringVideoPlayback = false
        let center = NotificationCenter.default
        center.addObserver(self, selector: #selector(leftForeground), name: UIApplication.didEnterBackgroundNotification, object: nil)
        center.addObserver(self, selector: #selector(returnedToForeground), name: UIApplication.willEnterForegroundNotification, object: nil)
        center.addObserver(self, selector: #selector(playedToEnd), name: AVPlayerItem.didPlayToEndTimeNotification, object: nil)
        center.addObserver(self, selector: #selector(gaveUp), name: AVPlayerItem.failedToPlayToEndTimeNotification, object: nil)
    }

    var view: UIView { surface }

    /// What is opened here has one sound, so `audioTrack` has nothing to choose.
    func open(url: String, audioTrack: Int32) {
        stop()
        guard let address = URL(string: url) else {
            failed = true
            return
        }
        waiting = AVPlayerItem(url: address)
    }

    func play() {
        if let item = waiting {
            waiting = nil
            player.replaceCurrentItem(with: item)
            // A layer of its own for every video: one kept shows the last
            // video's frame, and says it is ready with it.
            surface.picture = AVPlayerLayer(player: behind ? nil : player)
            chooseCaptions()
            if let place = goingTo { seek(seconds: place) }
        }
        if ended { seek(seconds: 0) }
        player.play()
    }

    func pause() { player.pause() }

    func stop() {
        player.pause()
        player.replaceCurrentItem(with: nil)
        waiting = nil
        goingTo = nil
        seeks += 1
        framed = false
        ended = false
        failed = false
        surface.picture = nil
    }

    func seek(seconds: Double) {
        ended = false
        goingTo = max(0, seconds)
        guard player.currentItem != nil else { return }
        seeks += 1
        let this = seeks
        let place = CMTime(seconds: max(0, seconds), preferredTimescale: 600)
        player.seek(to: place, toleranceBefore: .zero, toleranceAfter: .zero) { [weak self] _ in
            DispatchQueue.main.async {
                guard let self, self.seeks == this else { return }
                self.goingTo = nil
            }
        }
    }

    var reportedSeconds: Double {
        if let goingTo { return goingTo }
        let now = player.currentTime().seconds
        return now.isFinite ? now : 0
    }

    /// Indefinite for a broadcast, which is zero here.
    var durationSeconds: Double {
        let length = player.currentItem?.duration.seconds ?? 0
        return length.isFinite ? length : 0
    }

    var liveStartSeconds: Double { seekable?.start.seconds ?? 0 }

    var liveEndSeconds: Double { seekable?.end.seconds ?? 0 }

    private var seekable: CMTimeRange? {
        guard let range = player.currentItem?.seekableTimeRanges.last?.timeRangeValue,
              range.start.isNumeric, range.end.isNumeric else { return nil }
        return range
    }

    var isPlaying: Bool { player.timeControlStatus == .playing && goingTo == nil }

    var hasEnded: Bool { ended }

    var hasFailed: Bool { failed || player.currentItem?.status == .failed }

    /// Kept once seen: the layer lets go of the player in the background.
    var hasFrame: Bool {
        if surface.picture?.isReadyForDisplay == true { framed = true }
        return framed
    }

    var pictureAspect: Float { aspect(of: player.currentItem?.presentationSize ?? .zero) }

    func setMuted(muted: Bool) { player.isMuted = muted }

    func setVolume(level: Float) { player.volume = max(0, min(1, level)) }

    func showSubtitles(language: String) {
        captions = language
        chooseCaptions()
    }

    /// A broadcast's own captions, by language. Asked for and answered later:
    /// the synchronous accessor held the main thread until a broadcast's
    /// manifest had arrived.
    private func chooseCaptions() {
        guard let item = player.currentItem else { return }
        item.asset.loadMediaSelectionGroup(for: .legible) { [weak self] group, _ in
            DispatchQueue.main.async {
                guard let self, let group, self.player.currentItem === item else { return }
                let wanted = self.captions
                let tracks = group.options.filter { $0.mediaType == .subtitle }
                let chosen = wanted.isEmpty ? nil : tracks.first { $0.extendedLanguageTag == wanted }
                    ?? tracks.first { $0.extendedLanguageTag?.hasPrefix(wanted) == true }
                item.select(chosen, in: group)
            }
        }
    }

    func pickAudio(position: Int32) {}

    /// The layer crops by itself once the box is filled; between whole and
    /// filled, as a pinch settles, the surface is scaled.
    func setFill(fill: Double, width: Double, height: Double) {
        let filled = fill >= 1
        surface.gravity = filled ? .resizeAspectFill : .resizeAspect
        let video = player.currentItem?.presentationSize ?? .zero
        surface.setScale(filled ? 1 : coverScale(video: video, width: width, height: height, fill: fill))
    }

    /// iOS pauses a player that still has a picture on screen when the app
    /// goes behind, and nobody sees the frames.
    @objc private func leftForeground() {
        _ = hasFrame
        behind = true
        surface.picture?.player = nil
    }

    @objc private func returnedToForeground() {
        behind = false
        surface.picture?.player = player
    }

    @objc private func playedToEnd(_ note: Notification) { ifCurrent(note) { $0.ended = true } }

    @objc private func gaveUp(_ note: Notification) { ifCurrent(note) { $0.failed = true } }

    /// Every player's items are heard, the narrator's too, and on any thread.
    private func ifCurrent(_ note: Notification, _ act: @escaping (AvEngine) -> Void) {
        let item = note.object as? AVPlayerItem
        DispatchQueue.main.async { [weak self] in
            guard let self, let item, item === self.player.currentItem else { return }
            act(self)
        }
    }
}

/// Holds the layer AVPlayer draws into, at its own size, without the quarter
/// second CoreAnimation gives a layer added by hand.
final class PictureView: UIView {
    var gravity: AVLayerVideoGravity = .resizeAspect {
        didSet { if gravity != oldValue { place() } }
    }

    /// How much larger than the view the layer is, about its middle. The layer
    /// and not a transform of the view, whose frame moves at every frame of a
    /// swipe and means nothing under one.
    var zoom = 1.0 {
        didSet { if zoom != oldValue { place() } }
    }

    var picture: AVPlayerLayer? {
        didSet {
            oldValue?.player = nil
            oldValue?.removeFromSuperlayer()
            if let picture { layer.addSublayer(picture) }
            place()
        }
    }

    init() {
        super.init(frame: .zero)
        backgroundColor = .black
        isUserInteractionEnabled = false
    }

    required init?(coder: NSCoder) { fatalError("built in code") }

    override func layoutSubviews() {
        super.layoutSubviews()
        place()
    }

    private func place() {
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        picture?.videoGravity = gravity
        picture?.frame = bounds.insetBy(dx: bounds.width * (1 - zoom) / 2, dy: bounds.height * (1 - zoom) / 2)
        CATransaction.commit()
    }
}

/// Width over height, or 0 while there is no size.
func aspect(of video: CGSize) -> Float {
    video.width > 0 && video.height > 0 ? Float(video.width / video.height) : 0
}

/// How much a video fitted in a box is scaled to fill it, `fill` of the way.
func coverScale(video: CGSize, width: Double, height: Double, fill: Double) -> Double {
    guard video.width > 0, video.height > 0, width > 0, height > 0 else { return 1 }
    let aspect = Double(video.width / video.height)
    let covering = max(width / min(width, height * aspect), height / min(height, width / aspect))
    return 1 + (covering - 1) * min(max(fill, 0), 1)
}

extension UIView {
    /// At once: a drag asks on every frame.
    func setScale(_ scale: Double) {
        let transform = CGAffineTransform(scaleX: scale, y: scale)
        if self.transform == transform { return }
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        self.transform = transform
        CATransaction.commit()
    }
}

/// Handed to Kotlin through `MainViewController`.
final class PlayerEngines: NSObject, IosEngineFactory {
    func create(film: Bool) -> IosEngine { film ? VlcKitEngine() : AvEngine() }
    func createClip() -> IosClipPicture { ClipPlayer() }
}
