# Mytube — mobile

**English** · [Tiếng Việt](README.vi.md)

A native Android, Android TV and iOS client for [Local Mytube](https://github.com/kuteo-git/Mytube),
a self-hosted media library that runs on a Mac at home.

It exists to play audio with the screen off, which a browser cannot do. The web
app is better on a desktop and stays the primary client; this is what gets used
while walking around the house with a phone in a pocket — and, from the same
APK, on the television, with a remote.

<p align="center">
  <img src="docs/screenshots/demo.gif" width="30%" alt="Scrolling the feed while the miniplayer keeps playing, expanding it, subtitles over the picture, the settings sheet, then collapsing back" />
</p>
<p align="center">
  <em>Recorded on the iPhone 16e simulator, v0.1.11. <a href="docs/screenshots/demo.mp4">Same clip at full quality.</a></em>
</p>

<p align="center">
  <img src="docs/screenshots/home.png" width="30%" alt="Home on the All chip: Missed, All, Gaming, Music and More along the top, the miniplayer still playing over the floating tab bar" />
  <img src="docs/screenshots/watch.png" width="30%" alt="The watch screen: transport controls on glass over the picture, the whole title, the channel row, the description and comments" />
  <img src="docs/screenshots/player-settings.png" width="30%" alt="The player's settings sheet: subtitles, Vietnamese voice and autoplay" />
</p>
<p align="center">
  <img src="docs/screenshots/missed.png" width="30%" alt="The Missed chip: what followed channels posted in the last day that nobody has watched" />
  <img src="docs/screenshots/settings.png" width="30%" alt="Settings: server address, Plex, profile, playlists, subscriptions, voice, sound, language, glass and blur" />
</p>
<p align="center">
  <em>iPhone 16e simulator, v0.3.15 (Missed from an earlier version).</em>
</p>

### Short videos

TikTok's clips a swipe apart, as a tab beside Home, on the phone and on the
television. Each profile ticks its countries and genres and follows channels;
what it watches out and what it skips decide what comes next.

<p align="center">
  <img src="docs/screenshots/clips.jpg" width="30%" alt="The Short videos tab: a clip filling the screen, its title above, Follow, Like, Dislike, Save, Share and captions in a column on the right, the time and the seek line over the tab bar" />
  <img src="docs/screenshots/clips-menu.jpg" width="30%" alt="The captions menu over a clip, beside its buttons: the Vietnamese voice with a slider for the clip&#39;s own sound, the subtitles, and the voice of the translation" />
  <img src="docs/screenshots/clips-saved.jpg" width="30%" alt="Saved clips, a grid of covers three across" />
</p>
<p align="center">
  <img src="docs/screenshots/tv-clips-shelf.jpg" width="48%" alt="Home on a television with its shelf of short videos: upright covers, the focused one ringed in white" />
  <img src="docs/screenshots/tv-clips.jpg" width="48%" alt="A clip on a television: upright in the middle, the channel and title on the left, its buttons on the right" />
</p>
<p align="center">
  <em>iPhone 16e simulator and Android TV emulator, v0.3.34.</em>
</p>

### Films

The household's Plex library, as a tab beside Home.

<p align="center">
  <img src="docs/screenshots/films.png" width="30%" alt="The Films tab: All and four genre chips, Continue watching and Movies as grids of posters three across" />
  <img src="docs/screenshots/film-movie.png" width="30%" alt="A movie's page: Resume, scores, summary, director and cast" />
  <img src="docs/screenshots/film-show.png" width="30%" alt="A show's page: Resume on the next episode, scores, summary, season chips over the season's episodes" />
</p>
<p align="center">
  <em>iPhone 16e simulator, v0.3.15 (the show's page v0.3.7).</em>
</p>

### On the television

The same APK, on Android TV and Google TV, laid out for a remote.

<p align="center">
  <img src="docs/screenshots/tv-home.jpg" width="48%" alt="Home on a television: shelves under a narrow rail, the focused card lifted with a white rim" />
  <img src="docs/screenshots/tv-player.jpg" width="48%" alt="The full-screen player with its controls up: seek bar, transport, captions, narration, like, save, and up next along the bottom" />
</p>
<p align="center">
  <img src="docs/screenshots/tv-menu.jpg" width="48%" alt="Holding OK on a card opens its menu: Save to playlist" />
  <img src="docs/screenshots/tv-search.jpg" width="48%" alt="Search with the on-screen keyboard and a microphone, results on the right" />
</p>
<p align="center">
  <em>Android TV emulator, 1920×1080, v0.1.12.</em>
</p>
<p align="center">
  <img src="docs/screenshots/tv-films.jpg" width="48%" alt="Films on a television: the Movies shelf large at the top, TV shows under it" />
  <img src="docs/screenshots/tv-film.jpg" width="48%" alt="A movie's page on a television: the backdrop to the right, scores, summary, Resume and Mark as watched, the cast along the bottom" />
</p>
<p align="center">
  <em>Android TV emulator, 1920×1080, v0.3.7.</em>
</p>

## What it does

- **Home**, a fixed row of chips paged by a swipe: **Missed** (what the
  channels you follow posted in the last day that nobody has watched), All,
  Gaming, Music, and More (News, Live and YouTube's music charts).
- **Watch**, with the player YouTube's own app suggests: transport controls on
  glass over the picture, a seek bar along the bottom edge, comments read-only,
  and an up-next rail that doubles as the queue.
- **No back button on the phone.** A swipe right from anywhere on a page goes
  back, as in Telegram, and Android's own back still works. A short swipe let
  go puts the page back where it was. A swipe left opens again the page just
  gone back from, as in Slack, scrolled to where it was left. The tabs page the same way as their
  chips: a swipe past Home's last chip goes on to Short videos, Films and History,
  and each tab stays on the chip it was left on.
- **Playlists**, made and edited here. The saved shelf is the first row of the
  same dialog the bookmark opens.
- **Short videos**, TikTok's clips a swipe apart, for the countries and genres
  each profile ticks and the channels it follows, with subtitles and the
  Vietnamese voice over them. On the television too, with a shelf of covers on
  Home. A switch in Settings takes the tab away.
- **One captions button** over a video and over a clip: the Vietnamese voice,
  with a slider that turns the video down while it speaks, the subtitles, and
  the voice they are translated in.
- **Subtitles**, side-loaded from the files beside the video.
- **Vietnamese narration**: the server reads the captions, translates them and
  speaks them; this app plays the clips over the video and ducks the original
  audio while a line is spoken. Its two levels, how loud the voice is and how far
  the video drops under it, are the viewer's, and they are separate numbers
  rather than one chained through the other. A video that already speaks
  Vietnamese opens with narration off, even with the switch on; pressing it
  narrates anyway.
- **Background audio**, a lock-screen entry with artwork and a working scrubber,
  and a miniplayer that crosses every screen.
- **Search**, straight from YouTube, with Home's suggestions under an empty or
  answerless query. Opening a result writes its catalogue row first, so the
  player never lands on nothing; its avatar opens the channel.
- **Films**, from the household's Plex, through the gateway: Continue watching,
  one shelf per library, posters searched from the bottom of a See-all grid. A
  movie plays on its own page (scores, summary, cast, tracks); a show's page
  has its seasons. Quality, audio track, subtitles and narration are remembered
  per film on the device, and a held poster marks it watched or unwatched or
  deletes it (with its file, after an alert). The Plex address and token are
  set in Settings → Plex and kept by the gateway; without a Plex that answers,
  the tab is not there at all.
- **English and Vietnamese**, chosen per device.
- **The television**, from the same APK on Android TV and Google TV: a rail
  instead of the tab bar, Home as shelves, a full-screen player with D-pad
  seeking over a storyboard preview, up next under the controls, a held OK for a
  card's menu, search with an on-screen keyboard and voice, and *Who's watching*
  asked once and changed in Settings. Films there too: shelves of posters, a
  movie's or a show's page laid out for a remote, quality and audio in the
  player's panel, and Continue watching playing at once.
- **Casting to the house's speakers**: the **R1**, which runs
  [xiaozhi-android](https://github.com/kuteo-git/xiaozhi-android) and plays
  through [xiaozhi-server](https://github.com/kuteo-git/robot-esp32), and
  **Google Cast speakers** (Chromecast built-in): Nest Audio, Nest Mini and the
  speaker groups made in Google Home. The
  [Local Mytube](https://github.com/kuteo-git/Mytube) server drives them, so this
  app carries no Cast SDK and never talks to a speaker itself. While a speaker
  plays, the watch screen is its remote: play, pause, seek, skip, volume (on the
  phone's own buttons too), a queue reordered by dragging, and the Vietnamese
  narration mixed into the song by the server. A Nest gets the voice within
  seconds; the R1 gets it once the whole video has been narrated. Each profile
  casts on its own: switching profile on a phone leaves the last one's speaker
  playing and does not follow it. Sound only: a Chromecast on a television is
  not offered.

## What it needs

The server. This app talks to a Local Mytube gateway on the house wifi and does
nothing at all without one: there is no account, no cloud, and no copy of the
library on the phone.

- **House wifi only.** The server is LAN-only, plain HTTP, and `X-User-Id` is a
  header anyone on the network can set. That is deliberate for a household of
  five and would be indefensible anywhere else.
- **Streams only.** Nothing is downloaded to the phone, so background audio works
  around the house and not on a commute.
- The server's address is typed by hand on first run, like Home Assistant. mDNS
  dies on ordinary routers, and the Mac's address is DHCP.
- **Plex is optional.** Films needs a Plex Media Server the gateway can reach;
  the app never talks to Plex itself, and without one it is a YouTube client
  with nothing missing.

### Setting up Plex

Settings → Plex asks for two things. The Mytube server keeps both (the token
in `plex.json` in its config folder, readable by its owner only) and is the one that talks to
Plex, so the address is the one *the server* reaches Plex at, not the phone.

1. **The address**, with Plex's port, 32400:
   - Plex on the same Mac as the Mytube server: `http://127.0.0.1:32400`.
   - Plex on another machine: that machine's address on the house network,
     e.g. `http://192.168.1.10:32400`. Give it a fixed address in the router,
     or the films go when it changes.
2. **The token** (`X-Plex-Token`), signed in to Plex Web as the server's owner:
   open any film → **⋯** → **Get Info** → **View XML**. The page that opens
   has the token at the end of its address, after `X-Plex-Token=`. Copy what
   follows, up to the end. Plex's own article:
   [Finding an authentication token](https://support.plex.tv/articles/204059436-finding-an-authentication-token-x-plex-token/).

Save: the server asks Plex before keeping anything, and the page says whether
the address or the token was refused. Films appears on the tab bar once Plex
answers. To delete films from the app, turn on **Allow media deletion** in
Plex Web → Settings → Library.

## Building it

Kotlin Multiplatform with Compose Multiplatform. Everything shared except three
seams: the player, the narration player, and the background session.

```sh
source env.sh    # the toolchain lives beside the project, not in ~/.zshrc

./gradlew jvmTest \
          :composeApp:compileDebugKotlinAndroid \
          :composeApp:compileKotlinIosSimulatorArm64
```

That is the verification command, and it is short of `./gradlew check` because
`check` links a Kotlin/Native test binary, which needs full Xcode. What it
therefore does not cover is iOS linking and `iosSimulatorArm64Test`, recorded as
uncovered rather than quietly dropped.

- **Android**: `./gradlew :composeApp:assembleDebug`.
- **Android TV**: the same APK. `tools/tv-install.sh <adb serial>` installs the
  signed release and compiles it ahead of time — sideloaded, it would run
  interpreted until the television's nightly maintenance, and stutter until then.
- **iOS**: `iosApp/iosApp.xcodeproj`, built against an iOS 26 SDK. The Kotlin
  framework is compiled by a build phase that sources `env.sh`. Without it the
  Xcode build fails where the terminal build succeeds, which reads as a broken
  project.

## How it is put together

```
composeApp/src/
  commonMain/  domain · data · ui — the whole app
  androidMain/ Media3/ExoPlayer, MediaSessionService
  iosMain/     AVPlayer, AVAudioSession, MPNowPlayingInfoCenter
  jvmTest/     the guards
```

Clean architecture, judged by the direction of dependencies rather than by the
number of folders: `domain` imports no Ktor, no serialization and no Compose.
Two guards in `jvmTest` fail the build when that stops being true, and both are
proven to fail. An `io.ktor` import in `domain`, and a hardcoded `"Try again"` in
a screen, each turn the build red.

A few decisions that explain most of the code:

- **No DI framework.** Constructor injection by hand from one composition root.
  A service locator's missing registration fails at runtime, which is the
  opposite of this project's habit of turning rules into compile errors.
- **The dictionary is an interface, not a key lookup.** `Strings` declares every
  word as a property, so a missing translation cannot exist: add one and every
  language stops compiling until it is supplied, with the compiler naming the
  field.
- **Nothing in `domain` or a ViewModel is nullable; DTOs are.** The wire really
  can omit a field, and absence is decided once, in the mapper, and named rather
  than implied.
- **No Compose UI tests.** Previews cover what a screen looks like, including the
  states that are hard to reach on a device, and ViewModel tests cover what it
  does.

`CLAUDE.md` is the charter: every decision above is written there with the
measurement that produced it, including the ones that turned out wrong.

## Status

Runs on Android and on iOS. Background audio, the lock screen and the narration
ducking have been heard on real hardware with the screen off; nothing here is
called done because it compiled.

Films (v0.3.0 to v0.3.7) runs on the phones and, since v0.3.7, on the
household's Chromecast with Google TV.

Casting (v0.1.18) has been used on the house's R1 and Nest speakers. Narration
on a speaker is the newest part, and has been measured on the server rather
than yet heard in the room.

The glass is the app's own material rather than the platform's. Panes sample what
is behind them and refract at the rim, and the controls over the video are drawn
by SwiftUI on iOS 26, because a video is the one backdrop Compose cannot sample.

## Licence

None yet. This is a household project published so it can be read.
