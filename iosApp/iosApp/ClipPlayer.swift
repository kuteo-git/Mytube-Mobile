import AVFoundation
import UIKit
import ComposeApp

/// One of the clips tab's three players: a clip drawn on the frame it opens at
/// and held there, then played round and round. Which clip, and when, is
/// `ClipDeck`'s (Kotlin). Main thread, all of it.
final class ClipPlayer: NSObject, IosClipPicture {
    private let player = AVQueuePlayer()
    private let surface = PictureView()

    /// Joins the clip's end to its start with no gap, by queueing copies.
    private var looper: AVPlayerLooper?
    private var watching: [NSKeyValueObservation] = []
    private var wanted = false

    var onChange: () -> Void = {}
    private(set) var hasFrame = false
    private(set) var hasFailed = false

    override init() {
        super.init()
        player.preventsDisplaySleepDuringVideoPlayback = false
        surface.clipsToBounds = true
    }

    var view: UIView { surface }

    var zoom: Double {
        get { surface.zoom }
        set { surface.zoom = newValue }
    }

    func open(clip: DeckClip, at: Double) {
        close()
        guard let address = URL(string: clip.url) else {
            hasFailed = true
            return
        }
        let looper = AVPlayerLooper(player: player, templateItem: AVPlayerItem(url: address))
        self.looper = looper
        if at > 0 {
            arriving = true
            seekingTo = at
        }
        // A layer of its own for every clip: one kept shows the last clip's
        // frame, and says it is ready with it.
        let layer = AVPlayerLayer(player: player)
        surface.picture = layer
        watching = [
            layer.observe(\.isReadyForDisplay) { [weak self] layer, _ in
                DispatchQueue.main.async { self?.drawn(on: layer) }
            },
            player.observe(\.currentItem?.status) { [weak self] player, _ in
                DispatchQueue.main.async { self?.read(player.currentItem) }
            },
            // Refused outright, a clip never reaches the player's queue: only the looper says so.
            looper.observe(\.status) { [weak self] looper, _ in
                DispatchQueue.main.async {
                    if looper === self?.looper, looper.status == .failed { self?.failed() }
                }
            },
        ]
    }

    private func drawn(on layer: AVPlayerLayer) {
        guard layer === surface.picture, layer.isReadyForDisplay, !hasFrame, !arriving else { return }
        hasFrame = true
        onChange()
    }

    private func failed() {
        guard !hasFailed else { return }
        hasFailed = true
        onChange()
    }

    private func read(_ item: AVPlayerItem?) {
        guard let item, item === player.currentItem else { return }
        switch item.status {
        case .failed: failed()
        case .readyToPlay:
            // Not before: nothing is queued to seek in.
            if arriving, let seekingTo {
                seekTo(seconds: seekingTo)
                return
            }
            if wanted {
                player.playImmediately(atRate: 1)
            } else if player.status == .readyToPlay {
                // Its decoders filled, so playing it begins at once.
                player.preroll(atRate: 1)
            }
        default: break
        }
    }

    func play() {
        wanted = true
        // Heard from its start otherwise, until it is there.
        if arriving { return }
        if player.currentItem?.status == .readyToPlay {
            player.playImmediately(atRate: 1)
        } else {
            player.play()
        }
    }

    func pause() {
        wanted = false
        player.pause()
    }

    func seekTo(seconds: Double) {
        seeks += 1
        let this = seeks
        seekingTo = seconds
        player.seek(to: CMTime(seconds: seconds, preferredTimescale: 600), toleranceBefore: .zero, toleranceAfter: .zero) { [weak self] _ in
            DispatchQueue.main.async {
                guard let self, self.seeks == this else { return }
                self.seekingTo = nil
                guard self.arriving else { return }
                self.arriving = false
                self.read(self.player.currentItem)
                if let layer = self.surface.picture { self.drawn(on: layer) }
            }
        }
    }

    /// Where a seek on its way is going: the player's clock is where it was until it lands.
    private var seekingTo: Double?
    private var seeks = 0

    /// Opened part way in and not there yet: the frame it shows is its first.
    private var arriving = false

    var positionSeconds: Double {
        if let seekingTo { return seekingTo }
        let at = player.currentTime().seconds
        return at.isFinite ? at : 0
    }

    var volume: Float {
        get { player.volume }
        set { player.volume = newValue }
    }

    func letGo() { close() }

    func dispose() { close() }

    private func close() {
        watching.forEach { $0.invalidate() }
        watching = []
        wanted = false
        player.pause()
        looper?.disableLooping()
        looper = nil
        player.removeAllItems()
        surface.picture = nil
        seeks += 1
        seekingTo = nil
        arriving = false
        hasFrame = false
        hasFailed = false
    }
}
