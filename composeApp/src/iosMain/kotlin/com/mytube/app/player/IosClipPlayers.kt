package com.mytube.app.player

import com.mytube.app.domain.player.ClipPicture
import com.mytube.app.domain.player.ClipPlayers
import com.mytube.app.domain.player.DECK_PICTURES
import com.mytube.app.domain.player.NarrationHost
import com.mytube.app.domain.player.VideoSound
import platform.UIKit.UIView

/** Built in Swift (`ClipPlayer.swift`), where AVFoundation can be observed. */
interface IosClipPicture : ClipPicture {
    val view: UIView

    /** How much larger than whole the clip is drawn, about the view's middle and never outside it. */
    var zoom: Double
    fun dispose()
}

class IosClipPlayers(create: () -> IosClipPicture) : ClipPlayers {
    override val pictures: List<IosClipPicture> = List(DECK_PICTURES) { create() }
    override val twoAtMost = false
    override var onSilenced: () -> Unit = {}

    private val session = AudioSessionHold()
    private val interruptions = SoundInterruptions(
        onBegan = { onSilenced() },
        onEnded = {},
        onHeadphonesOut = { onSilenced() },
    )

    /** Again each time: a call ends the session, and the picture would play on in silence. */
    override fun takeSound(): Boolean {
        session.again()
        return true
    }

    override fun leaveSound() = Unit

    override fun narrationHost(sound: VideoSound): NarrationHost = IosNarrationHost(sound)

    override fun release() {
        interruptions.stop()
        pictures.forEach { it.dispose() }
        session.letGo()
    }
}
