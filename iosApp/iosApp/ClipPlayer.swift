import AVFoundation
import UIKit
import ComposeApp

/// One of the clips tab's three players: a clip drawn on its first frame and
/// held there, then played round and round. Which clip, and when, is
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
    }

    var view: UIView { surface }

    func open(clip: DeckClip) {
        close()
        guard let address = URL(string: clip.url) else {
            hasFailed = true
            return
        }
        surface.gravity = clip.fills ? .resizeAspectFill : .resizeAspect
        looper = AVPlayerLooper(player: player, templateItem: AVPlayerItem(url: address))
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
        ]
    }

    private func drawn(on layer: AVPlayerLayer) {
        guard layer === surface.picture, layer.isReadyForDisplay, !hasFrame else { return }
        hasFrame = true
        onChange()
    }

    private func read(_ item: AVPlayerItem?) {
        guard let item, item === player.currentItem else { return }
        switch item.status {
        case .failed where !hasFailed:
            hasFailed = true
            onChange()
        case .readyToPlay:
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

    func rewind() {
        player.seek(to: .zero, toleranceBefore: .zero, toleranceAfter: .zero)
    }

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
        hasFrame = false
        hasFailed = false
    }
}
