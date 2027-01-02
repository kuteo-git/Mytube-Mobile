# Mytube App — Project Charter

> Source of truth for every architectural decision. If a new decision contradicts
> this file, update this file rather than quietly going another way.
>
> **The dated record lives in [`docs/changelog.md`](docs/changelog.md)**: every
> change and its measurements, from 2026-08-29 on, verbatim. This file holds
> what is true now and the rules that record taught (§11). When a change teaches
> a rule that should hold for every future change, add the entry to the
> changelog and one line to §11 pointing at it. Before changing an area, search
> the changelog for it — most of this app's faults have been paid for once
> already.
>
> The server this app talks to is a separate repository — Local Mytube, at
> `/Volumes/Data2/git/Youtube`. Its own `CLAUDE.md` is the authority on everything
> behind the API, and it is referred to below as **the server charter**.

## 1. What this is

A native client for a self-hosted media library that already has a web app. It
exists for one thing the browser cannot do, stated as risk 4 in the server
charter:

> *"Background playback on iOS is impossible from the web. Media Session + PiP
> are the web limits; a native app is the only path for background iOS
> playback."*

Kotlin Multiplatform with Compose Multiplatform, **Android and iOS**. Not a
box-ticking clone of the web app — the web app is better on a desktop and stays
the primary client.

The same Android APK is also the household's **television** client (Android TV
/ Google TV), laid out for a remote: it replaced the server's planned `/tv` web
UI (server charter §7, changelog 2026-10-24).

## 2. Hard constraints

| | |
|---|---|
| Platforms | Android (phone **and** TV, one APK) + iOS. **No desktop** — the browser already serves that well, and desktop JVM is the one target with no clear video path |
| Reach | **House wifi only.** The server is LAN-only, plain HTTP, no TLS, and `X-User-Id` is a header anyone can set |
| Storage | **Streams only.** Nothing is downloaded to the phone |
| Video tiers | Tried in the order **live → hls → local**. `local` is a file the *household* downloaded, served over the LAN; it was "phase 3" until a downloaded video said YouTube had refused it (changelog, 2026-08-31) |
| Everything on Data2 | Source and toolchain both. The internal disk has ~13 GiB free and Xcode alone is ~20 GB |

**The accepted consequence of "wifi only" plus "streams only": background audio
works around the house, not on a commute.** That was decided with the trade in
view. Do not quietly add downloading to the phone to work around it — reopen the
decision.

## 3. Architecture

Clean architecture, and the server charter states the rule as a property of
direction rather than of folder count:

> *"Clean architecture is about the direction of dependencies, not the number of
> processes. `domain` imports no DB, HTTP or framework."*

```
composeApp/src/
  commonMain/kotlin/com/mytube/app/
    domain/model/        entities. No Ktor, no serialization, no Compose
    domain/repository/   the ports — interfaces, declared by the layer that needs them
    domain/usecase/      use cases
    data/remote/         Ktor data source; data/remote/dto holds the wire shapes
    data/local/          settings storage, one expect/actual per platform
    data/repository/     implementations of domain/repository
    ui/<screen>/         Composable + ViewModel
    ui/shell/            AppShell, bars, glass material, press, BarTravel, focus
    ui/clips/            the TikTok tab, its pages, and the stage its three players draw on
    ui/tv/               the television's shell, Home, player, search, profile question
  androidMain/           ExoPlayer (ExoEngine), libVLC for films (VlcAndroidEngine), MediaSessionService, foreground service
  iosMain/               AVPlayer, VLC for films (both through IosEngine), AVAudioSession, MPNowPlayingInfoCenter
  jvmTest/               the guards — see §8
iosApp/                  Swift entry point, hand-written .xcodeproj, PlayerGlass.swift, AvEngine.swift, VlcEngine.swift
```

- **`ArchitectureGuardTest` fails the build when an arrow points the wrong way.**
  A rule written down is a rule that gets forgotten once; the server's web app
  learned this twice and grew `untranslated.guard.test.ts` and
  `player-seek.guard.test.ts` for the same reason. It is a source scan, and it is
  crude on purpose.
- **No `@Serializable` outside `data`.** The moment a use case carries
  a wire annotation, the wire's shape and the logic's shape are one shape, and
  neither can change alone.
- **Domain types are not the server's JSON.** The gateway sends fields no screen
  here reads. Mapping at the edge means a renamed field breaks one file.
- **Nothing in `domain` or a ViewModel is nullable. DTOs are.** The wire really
  can omit a field; pretending otherwise turns a legal answer into a parse
  failure. So absence is decided once, in the mapper, and named rather than
  implied — `Video.hasPublishedDate`, `FeedPage.hasMore`, not `.isEmpty()`
  scattered across screens. One exception is meaningful rather than absent: an
  empty profile id stays empty all the way to the request, because the gateway
  falls back to a default when `X-User-Id` is *missing*, and that fallback is
  what makes a fresh install work.
- **No DI framework.** Constructor injection by hand from one composition root
  (`AppContainer`), the same as the Go services do in `main.go` and the web app
  does with module singletons. Koin is a service locator whose missing
  registrations fail at runtime, which is the opposite of this project's habit of
  turning rules into compile errors.

### The platform seams

Designed once, with both platforms in view. That is the entire reason Android and
iOS are built together rather than one after the other.

| in `commonMain` | Android | iOS |
|---|---|---|
| `VideoPlayer` (incl. `narrate(clips)`) | ExoPlayer (`ExoEngine`), and libVLC 3.7.8 (`VlcAndroidEngine`) for a film, chosen by `EngineSwitch`, one alive at a time, over the shared `CoarsePlayer`; each draws into one TextureView of its own, moved into the `PictureFrame` that asked last; narration on two `ExoPlayer`s used in turn, ducking the video's volume | AVPlayer (`AvEngine.swift`), and VLC (MobileVLCKit 3.7.5, `VlcEngine.swift`) for a film, chosen by `IosEngineSwitch` over the shared `CoarsePlayer`, in `UIKitView`; narration on two `AVPlayer`s in the same `AVAudioSession` |
| background + lock screen | `MediaSessionService` + foreground service, its player a `SimpleBasePlayer` describing the playing engine (`SessionPlayer`); audio focus and becoming noisy by hand | `AVAudioSessionCategoryPlayback` + `UIBackgroundModes: audio`, `MPNowPlayingInfoCenter` + `MPRemoteCommandCenter` |
| `ClipPlayers`, `ClipStage`: the TikTok tab's three pictures | three `ExoPlayer`s, each on a `TextureView` with a surface of its own | three `AVQueuePlayer`s with an `AVPlayerLooper` (`ClipPlayer.swift`) |
| `ApplyFullscreen`, `KeepScreenOn`, `TabGlyph` | window calls | view controller / `idleTimerDisabled` / SF Symbols |
| `AppUpdater`: installs a newer version | downloads the APK, checks its SHA-256, a `PackageInstaller` session with the compile profile in it (`AndroidAppUpdater`) | opens the release in AltStore (`IosAppUpdater`) |
| `GlassPane` / `GlassItem` | paints `glassSurface` | SwiftUI `.glassEffect()` over the whole hosting view, iOS 26+ (`LocalNativeGlass`) |

- **Narration is on `VideoPlayer`, not a second port.** Only the player knows the
  playhead and only the player can turn the video down. An empty list switches
  narration off; the list is replaced, not appended to.
- **`stop()` and `release()` are different acts.** Release hands back this
  screen's hold while the sound carries on (leaving the screen); stop ends
  playback (the close button). Disposal must never stop. The one exception:
  `release()` also removes this instance's `MPRemoteCommandCenter` targets.

`expect/actual` is how KMP supplies an implementation. It is not licence for `ui`
to reach for ExoPlayer directly.

### The television

- **`television` is decided once, by `MainActivity`, from the UI mode** — never
  the window's size — and passed to `App` with no default. `LocalTelevision`
  carries it. Only the shell, Home, Films, a film's page, the player, search, the
  profile question, Library, a channel's page and its playlists, Subscriptions, TikTok's clips, the saved ones and Settings have
  TV versions (`ui/tv/`, Settings in `SettingsScreen`); every other page is the
  phone's, reached by focus.
- **The player's `PlayerView` is a TextureView** (`player_view.xml`), on the TV
  and the phone: a SurfaceView left stale pixels over the film on the TV, and
  has nothing Compose can sample for the glass over it.
- **No sampled glass on the TV**: `LocalBackdrop` is null, so every material
  falls back to paint; the player's discs are `pictureGlass`'s dark tint with no
  blur — sampling the frame was too slow on the Chromecast.
- **Focus is worn by `GlassPress`**, only in keyboard input mode, so a phone
  never draws it.
- **The profile question is asked once**: while the stored profile id names
  nobody in the household (`asksWhoIsWatching`). Settings → Profile changes it.
- **The remote's microphone opens the search agent** (`TvAgentOverlay`, the
  whole screen dimmed, listening at once). The Chromecast gives that button
  to the television's assistant, never to the app in front, so Mytube *is*
  the assistant (`AssistantService`; `tools/tv-install.sh` sets the role and
  grants the microphone). Its session starts the activity with `LISTEN`,
  `RemoteMicrophone` carries the press to `App` once the server and profile
  are read, the R1's start sound plays as an `AudioRecord` starts hearing
  the remote (the remote submix), never after it, until `SpeechEnd` says the question is
  over, the R1's thinking sound loops while the gateway makes out the words
  (`/api/agent/hear`) and looks, until the answer speaks; the R1's end
  sound only when nothing was heard, so nothing is looked for
  (`AssistantCues`, the speaker's own files in `res/raw`). The answer to a spoken question is said in this
  device's narration voice as it is written, cut as the R1 speaker cuts
  (`SpeechCutter`; a long sentence only at a comma, never inside a phrase),
  each piece's pauses shortened as it arrives (`TightSpeech`),
  laughing, sighing and clearing its throat as the R1 does (`[cười]`,
  `[thở dài]`, `[hắng giọng]`, written by the gateway's answer; a sound cue is
  `AnswerPart.Cue`, heard and never shown, on the TV or the phone), each piece heard
  as the gateway makes it, on one AudioTrack with the next queued behind it (`says`,
  `SpeechOut`, `spokenWords`, `spokenAnswer`). The answer is one line over the cards that
  travels when it is longer than the screen (`basicMarquee`, as the phone's
  miniplayer title); with no cards under it (the weather, a light at home)
  it is shown whole (`answerTravels`). Search on the rail opens
  the same; its Type instead opens the keyboard search.
  **A Xiaomi TV's remote sends the button as MENU** (Android 11, low-RAM,
  2026-12-22): there Mytube holds the role through an `ACTION_ASSIST`
  filter on `MainActivity` (a low-RAM device ignores voice interaction
  services), MENU on a television is the microphone (`dispatchKeyEvent`),
  and from the TV's home an accessibility key filter hears it
  (`RemoteMicrophoneKeys`, switched on by `tools/tv-install.sh` on a Xiaomi).

## 4. Versions — read `gradle/libs.versions.toml` before changing anything

That file carries the full reasoning. The short version: **this is not "the
latest of everything"**, it is the one set that resolves, and several numbers are
deliberately older than what is published.

| | | why not newer |
|---|---|---|
| Kotlin | 2.3.20 | pinned *by Compose* — its klibs are built with it |
| Compose Multiplatform | 1.11.0 | 1.12.0 demands AGP ≥ 9.1.0 |
| AGP | 8.11.1 | **AGP 9.x is incompatible with the KMP plugin outright** |
| Gradle | 8.14 | AGP floor 8.13, Kotlin ceiling 8.14 |
| Ktor | 3.5.2 | 3.2.0 fails to dex below minSdk 30 |
| lifecycle | 2.10.0 | 2.11.0 demands AGP ≥ 9.1.0, same as Compose 1.12.0 |
| Backdrop (`io.github.kyant0:backdrop`) | 2.0.0 | 2.0.1 needs Kotlin 2.4.10 + Compose 1.12, 2.0.2 Compose 1.13 (AGP 9.1) |
| libVLC Android (`org.videolan.android:libvlc-all`) | 3.7.8 | the newest 3.x (the libVLC 3.0 core MobileVLCKit uses); 4.0 is an EAP. Without `androidx.legacy`, whose Fragment 1.0 release lint refuses |

**The AGP 9.1 trap bites once per dependency.** Any androidx artifact of the
newest generation declares it. Before adding one, take the version *below* the
newest, or expect "requires Android Gradle plugin 9.1.0 or higher" and another
downgrade.

Two traps worth keeping:

- **A KLIB version mismatch reports itself as a missing file.** "KLIB resolver:
  Could not find `<path>`" for a file that is plainly there means the compiler is
  older than the library. Read `default/manifest` inside the `.klib` and compare
  `compiler_version`. Three wrong turns were spent on the external volume, the
  configuration cache and filesystem case sensitivity before anyone looked.
- **Maven Central's search API returns stale versions.** It was wrong about
  Kotlin, Compose and Ktor in one sitting. Confirm with `maven-metadata.xml` or a
  direct request for the version directory.

**Release versions: one number, four places.** `versionName` is the tag without
its `v`; `versionCode` and `CFBundleVersion` are the release count and must rise;
`CFBundleShortVersionString` equals `versionName`. All four move together on
every release.

## 5. The server API

The gateway speaks REST/JSON outward — **there is no proto on this path**, and the
web app's generated `_pb.ts` files are unused by anything outside `gen/`.

- **Every request carries `X-User-Id`**, through `identify(userId)`. The web app's
  `shared/api/http.ts` explains why: *"a rule that has to be remembered forty
  times is a rule that will be forgotten once."* (Today it is still called by
  hand at each call site — a known debt from the 2026-10-03 review.)
- **The server address is typed by hand** on first run, like Home Assistant. The
  Mac's address is DHCP; mDNS dies on ordinary routers with nothing left to type.
- **HLS URL carries the device ceiling**: `…/hls/master.m3u8?max=720`. A phone is
  capped at 720p, and on iOS the cap *cannot* be applied in the client — native
  HLS gives no way to limit a level, so the server writes a shorter playlist. No
  `?max=` on a live URL or a local file.
- **When the app needs something the gateway cannot do, the work is in the server
  repository first.** Narration, `?from=`, the Missed chip, playlists writes,
  metadata refresh and storyboards all went that way: there was nothing to call.
- **When a request appears to be ignored, read the handler before varying the
  request** — and check which build of the gateway is actually running.

### Films come from the household's Plex, through the gateway

```
GET  /api/films                       shelves: Continue watching, one per library, genres
POST /api/films/sync                  read Plex again now (the pull); otherwise every 15 min
GET  /api/films/shelf?key=            one shelf whole
GET  /api/films/search?q=             films only, accents or not
GET  /api/films/{id}                  a movie's, a show's or an episode's page
POST /api/films/{id}/watched          {"watched": bool}: a film, a season or an episode
DELETE /api/films/{id}                a movie or an episode, its file with it (Plex)
GET|PUT|DELETE /api/films/plex        the household's Plex: {url, hasToken, connected}; PUT asks Plex first
```

- **A film is a catalogue video of kind `movie` or `episode`, id `plex-<key>`**,
  so History, Saved, playlists, progress and narration work on it unchanged.
  Films never reach the feeds or the recommendations. `isFilmId` is the one
  place the app reads the id's shape.
- **The gateway holds the Plex token**; the app never talks to Plex. The
  address and token are set in Settings → Plex and kept by the gateway
  (`data/plex.json`, 0600); the token is never sent back. **Films is on the
  tab bar only while that Plex answers** (`phoneTabs`), asked at launch and
  after a change on the Plex page, never mid-use.
- **It plays the file through VLC, on Android too** (`/api/films/{id}/file`; its own sound is AC3, E-AC3 or DTS, which no phone here decodes), Vietnamese
  audio first when the file has it; 1080p and 720p are Plex's transcoder
  (`/hls/start.m3u8?height=&audio=`). A track is switched live on the file and
  by reopening on a transcode.
- **A film never goes to a speaker**: no cast item, and opening a film
  ends the phone's casts (`CastStore.filmOpened`), as the stop button
  would; it plays on the phone, and what is opened after it plays there
  too until a speaker is picked again.

### Narration comes from the server, as a manifest

The web app drives narration in the browser (1,509 lines); that is **not** ported.

```
POST   /api/videos/{id}/narration?from=<s>   start, or retarget a running pass
GET    /api/videos/{id}/narration            { status, done, total, clips: [...] }
DELETE /api/videos/{id}/narration            cancel (204 whether or not running)
```

- **Progressive**: `GET` returns what is finished so far; clips are handed to the
  player on every poll.
- **From the viewer's position, then back for the beginning.** A seek retargets;
  the "far enough" threshold (30s) lives on the server only.
- **Only the close button cancels.** The switch off and the miniplayer leave the
  pass running — it writes lines the next viewing would otherwise pay for again.
- **A video is read in a voice chosen for it** (`TranslationStyle`): Nháp,
  the background sweep's local-model draft, or the configured model as Chuẩn,
  Lầy or Bựa. The captions bubble in the player's pill, filled while anything
  is read, opens the one menu a video and a clip share (`captionsMenu`): the
  voice's switch, which leaves it open and brings the slider that turns the
  video down while the voice speaks (the device's one level, `duckLevel`, also
  in Settings); the subtitles, Off, Original or Vietnamese; and the four
  voices, one left half done with its share. None for a broadcast or a video
  with no captions; the television has its own controls. The choice is the video's, for the
  whole household, kept by the server (`POST …/narration?style=`,
  `GET /api/videos/{id}/translation`); voices are kept side by side, and the
  draft is read under any line the chosen voice lacks. Offered on every
  video with no Vietnamese captions of its own (`isTranslated`). With nothing
  reading the translation, choosing records it (`PUT …/translation`) and
  translates nothing; with only the subtitles on, it refreshes them and leaves
  the voice off. Vietnamese subtitles are offered before a video is translated:
  chosen, they start a pass and show as they are written.
- **A broadcast is narrated as simultaneous interpreting**: lines are said in turn
  as they arrive (~30s behind), keyed by `startsAtEpochMillis`; the toggle is
  absent when the stream has no captions (`liveCaptions`), and a remembered
  preference never starts one.
- **A video that speaks Vietnamese opens with narration off**, the switch on or
  not (`narratesOnOpen`): its narration would read its Vietnamese captions over
  its own voice. The language comes from the gateway
  (`GET /api/videos/{id}/spoken-language`), asked once the video plays and only
  with the switch on; not known is narrated. Pressing the switch narrates any
  video and writes the preference; a press while the answer is on its way wins.
- **Each device reads in its own TTS voice** (`PreferencesRepository.ttsVoice`,
  empty for the household's default, which no client edits). Settings →
  Vietnamese voice → Voice opens `VoiceSheet`: the gateway's list
  (`GET /api/tts/voices`, `voiceRows`), a ▶ beside each voice on the phone,
  a sample played where focus rests half a second on the TV, OK or a tap
  choosing it with the sheet left open; a voice the service no longer lists
  is shown as such, and a service with no list leaves a typed name. A sample
  pauses the video only once its sound has arrived, and the video stays
  paused. Every voice is its own pass on the gateway (`voice=` on every
  narration call); a change mid-video stops the old pass and starts the new
  one from the playhead (`WatchViewModel.chooseTtsVoice`). A cast reads in
  the casting phone's voice and follows its changes (`CastStore.ttsVoiceChanged`).
- **This is what makes background playback possible.** A manifest plus a few
  audio files is just playing music; a thousand TTS requests from a locked phone
  is something the OS kills.

## 6. Scope

**Tabs**: Home · TikTok (a switch in Settings) · Films ·
History · Settings, with Search beside them, and
on the phone one pager: a swipe past Home's last chip page goes on to
TikTok, then Films, past Films' last genre to History, and back the same way, each tab
on the chip it was left on; the chip rows ride with their pages and the lit pill follows the finger;
no wrap at either end. A pushed page goes back on a swipe right from
anywhere on it, and a swipe left opens again the page just gone back
from, as in Slack, where nothing else takes the drag (`swipePages`) —
Facebook's bottom bar: **icon-only (no labels), 28dp glyphs, a compact
`Size.topBar` of 52dp** that the search button's size reads too. The miniplayer
is **85% of the bar at rest** (`Size.miniBar = topBar * 0.85`), a lighter capsule
resting on it with `Size.miniGap` (4dp) of air between; as the bar collapses it
grows to the bar's full height so it matches the tab circle and search circle it
sits between (`lerp(miniBar, topBar, collapse)`). Its two buttons are narrowed
(`BAR_BUTTON_WIDTH` 36dp) so the glyphs sit close, and the progress line is a 1dp
red readout on its bottom edge — the played-so-far only, no grey track behind it.
It closes itself when its video plays to the end with nothing left to autoplay (a
dead capsule otherwise). A pull-to-refresh on a feed jumps it to the top when it
finishes, instantly rather than animated — an animated scroll back past the new
rows reads as the list lurching on its own.
History is a tab (the shelf reached for most after Home) with no title on the
phone, like Films — tab chrome, hoisted scroll — and keeps the
page shape too (a non-null `onBack`) for any menu caller. Playlists is a page
opened from Settings, under Profile. **No page draws a back arrow on the
phone** (2026-12-18): a swipe right anywhere goes back, as does Android's
own back; a page's title sits under the status bar (`detailTopChrome`). The
TV keeps its band, and the player's failed state keeps its arrow (the watch
layer is not swiped back). **Routes**: Watch (a
layer, not a route), Search, Channel, ChannelPlaylist, More, Live, Chart,
Playlists, Playlist, Saved, Subscriptions, Profile, Voice, Language, Update, Setup,
Plex, FilmShelf, Film, SavedClips, SavedClip, ClipChannels, ClipGenres,
ClipRegions — and, on a television
only, WhoIsWatching. The Channel page has a Videos/Playlists tab row on the phone
(not the TV); ChannelPlaylist opens one of a channel's own YouTube playlists, its
videos keeping each row's own uploader because a playlist mixes channels. The
phone's channel header (avatar, name, subscribe) collapses as the list scrolls
and the tab strip pins under the status bar, the way YouTube's does
(`CollapsingTabPager`, a `NestedScrollConnection`); the pager fills the screen so
its lists always reach the bottom, and the collapsing top inset
(`LocalCollapsingTopInset`) is what pulls the content up with the header. The tab
strip's selected underline is the brand red.

**Home's chip row is a fixed, curated set** (`HomeChips.row`), not the server's
topics: Missed · All · Gaming · Music · More. The row is also the pager's pages —
swipe or tap a chip — one `HomeViewModel` per feed page, each keeping its own
hoisted scroll; it opens on Missed, the household's catch-up feed, and `ChipRow`
scrolls to centre the selected chip as the pager moves; tapping the chip already
lit lifts that feed to the top. `More` is the last page, like YouTube's own More tab
(not a route you leave Home for): its page (`MoreContent`) is a menu of News,
Live (feeds) and Charts, each an outlined icon and a row that opens its own full
page, with one grey line under its label saying what is there. **Charts**
(`ChartScreen`) is YouTube's music charts from the gateway's
`/api/charts`: top music videos, the day's and top songs as a chip pager like
Home's (`ChipStrip`), Vietnam, Global or the United States from a pill's menu
in the title row (remembered per device; the title and pill are a chip's size
under the status bar, like every page's, and fold away as the list scrolls,
the chips pinned, back at once on any pull down — `CollapsingTabPager`'s
`quickReturn`), rows ranked with their movement (`RankMove`, decided in the
mapper); a row plays with the rest of its chart as up next, and Play all
opens the first. Only the pager records the backdrop: the chips sample it. The feed chips
filter the catalogue by a category the gateway reads from `feed`'s `topic` param;
News is the "News & Politics" category, moved off the row into More. There is no
continue-watching rail on the phone's Home (the TV keeps its own catch-up shelf).
`HomeScreen` serves both a pager page and a standalone page (News, Live):
`onBack`/`title` switch it to the page chrome, the same duality `PlaylistsScreen`
uses. **Search fades in and out** (`transitionSpec` special-cases `Route.Search`)
where every other route slides; so do a film's watch page and a shelf's
See-all grid (`Route.FilmShelf`: its filter box's X is the
way out), never a show's page (`Route.Film`), pushed and popped like any
page (`fadesBetween`). Search answers with the
library's movies and shows in sideways rows above "From YouTube", and is
the one search, the Films tab's too. **No video row has a menu button**: a
held row opens its menu (Save to playlist, Not interested; a film's Mark
watched / unwatched and Delete first), and a held playlist row on the
Playlists page Rename and Delete.

On the TV, laid out as YouTube's TV app is (2026-12-23): a rail instead of
the tab bar, the profile at its top (opening Profile), then Search · Home ·
TikTok · Films · Subscriptions · Library · Settings (`shellTabs(filmsShown,
television)`; History lives in Library, under a Playlist and a Saved tile);
Home and Films under a fixed header (microphone, a Search pill, the
clock, `HeaderClock`, its date the lunar one: "19/11 AL", with Tết, Rằm and
Nhuận on a colour, peach and apricot branches at its sides from 23 tháng Chạp
to mùng 7 and from 31 December to 3 January, `isFlowerSeason`, 1 January
marked "Tết Tây"; the player wears the same clock beside its title,
with its controls), their shelves cut under it; the focused card wears a 4dp white ring
and never grows, and stays at its row's start (`StartAnchored`); the player
always opened full screen, on the pressed row's
picture with a spinner on a dark disc until the first frame (`TvLoadingCover`) (Back takes away
whatever is over the picture, then puts the video in the corner, below); the search agent (the remote's microphone or
Search, listening; Type instead opens the keyboard search); Home's button
pauses; no card has a menu; the rail's current tab picked again
goes to its top. A channel's page has its banner beside its name
(`TvChannelHeader`), the TV only, over shelves: its videos in the chosen
sort, then its playlists (`channelShelves`). Library is three coloured
tiles (History, Saved, Playlists) over a shelf of each (`libraryShelves`);
both are a `TvShelfPage`. Subscriptions and Settings are two columns, a
list on the left entered at its first line, and on the right the focused
channel's latest videos (`TvSubscriptions`) or what the focused line is
set to (`TvSettings`).

**The video in the corner** (2026-12-27, `TvMiniPlayer`): bottom right,
135dp high and as wide as the picture's shape makes it (a quarter of the
screen for 16:9), over every page, watched and never focused, a light running round its edge
while it plays and only then (`RunningRim`, `rimRuns`). "Now
playing" on the rail, there only while it is, puts it back on the whole
screen, held it opens "Turn video off"; OK held anywhere else, on a card or
not, does the same as the rail's press, and is a press with nothing in the
corner (`HeldOk`, heard at the app's root). Held on the player, its controls
or a panel, OK puts the video in the corner, as Back does, never closing it. Its
own card expands it, another opens full screen. Autoplay goes on in the
corner, which closes when nothing is left to play; Back at Home closes it. A
video that failed or ended is closed by Back, not kept (`fitsTheCorner`). The
search agent over it is the general one, the video paused until it closes. A
switch in Settings, on by default, per television; off, Back stops the video.

**Home's shelves**, all asked for at once: Continue watching · Missed · Short
videos · a topic · Channels you watch most (30 days, 12 at most, a dot on one with new
videos; OK opens it) · Today's music videos in Vietnam (the one chart, no
ranks) · Recommended · a topic · Live · a topic · a Refresh card. The topics
are the three the profile watched most in 15 days, made up with random ones,
each "<topic> and more": three of its own, then one of the profile's other
topics (`topicMix`, dealt by `mixedHome`). Home is mixed only when somebody
asks (the app opening, Home picked again, Refresh, which then goes to
Missed's first card), never when the player closes, which asks Continue
watching again only (`catchUp`). Mixed, a shelf shows first what has not been
among a mixed shelf's first five cards in three days (`SeenCards`, per
profile, on the device), then what suits the profile's taste, then a little
chance; no video is on two shelves (`withoutRepeats`). Live keeps the
server's order; a shelf that fails is absent until the next mix.

**The TikTok tab**, named Short videos (Video ngắn) on the screen
(2026-12-29, `ui/clips/`): short clips from the gateway's
`/api/clips` and `/api/clip-channels`, from the countries the
profile ticked (Việt Nam, Mỹ, Hàn Quốc, Nhật Bản, one at least; Việt Nam alone
until then), shuffled together by the server's share for each, of the
profile's genres, none shown twice, each round and round until it is
swiped away. A clip fills the screen from edge to edge, the bars lying on it,
and a swipe up leaves nothing else on it (`ClipChrome`): the title, the corner
menu (Saved clips, Followed channels, Genres, Countries), the avatar that
follows, the capsule of Like, Dislike, Save, Share and captions, the time and
the seek line, and the tab bar come back with a swipe down or a tap, and go by
themselves after 5 s. Pause is the player's own disc in the middle, there with
the other controls; a tap anywhere else is for them. Two
fingers in show a clip whole and out fill the screen (`pinchToFill`,
`clipScale`), kept on the device; a clip that is not upright is always whole.
On iOS 26 the tab bar is the platform's glass while the tab is at rest
(`PlatformBar`), and painted everywhere else. The controls are the player's own
(`GlassMenuItem`, `ClockPane`, `SeekBar`, `seekTaps`, a double tap being 5 s
here and 10 there), never copies of them. Subtitles and the Vietnamese voice are the video's own
two switches, shared both ways (`clipSubtitles`, `ClipReader`,
`WatchViewModel.readSwitches`); the voice a translation is read in is one for
all clips, Nháp until chosen; a clip in Vietnamese has its own words only.
While it is on the
screen the clips have the sound (`SoundOwner`): the video in the miniplayer is
paused and out of sight, and back, still paused, when the tab is left. Never on
a speaker; the web has its own.

**On the television** (v0.3.33, `TvClipsScreen`) a clip is whole in the middle,
its channel and title on the left for the first 5 s, its buttons on the right,
Share left out. Up and Down turn; Right brings the buttons (Left puts them away) with the
remote on Like, the clip playing on; OK pauses and brings them on Play. Their
arrows walk them (`buttonBeside`), down to the time line, where Left and Right
move 5 s. The foot is as wide as the clip (`wholeWidth`). Back takes one layer
away at a time (`TvClipLayers`: a panel, the buttons), then leaves, the clip
playing on in the corner as a video does (`TvClipCorner`: the same clip round
and round, in the picture it had, `ClipRelay`, 135x240 dp upright), "Now playing" and a held
OK bringing it back; OK held over a clip puts it there too. One thing plays in
the corner: a clip takes a video's place, its second kept, and a video a clip's.
With the corner off in Settings the clip stops. The rail is never drawn over a
clip (`TvBareTab`), and the tab goes on from the clip and the second it was left
at. A clip's page comes and goes in one frame (`cutsBetween`). Followed channels, Genres and Countries are panels at the right, as the
player's (`TvSidePanel`); Saved clips is a page. What plays is the phone's
(`rememberClipSitting`), with two players in place of three on a low-RAM
television (`ClipDeck`, `neighbours`).

**Home's "Short videos"** (after Missed, TV only): ten covers, nothing playing.
OK opens the clips on that one (`Route.Clips`), Down goes on through the shelf
and then as the tab does, and Back returns to the shelf, at the place of the
cover opened. Clips seen leave it and others come in at its end. It is dealt
again when Home is, never on coming back. A clip opened from it is told to the
server as picked, and so counts for nothing in the trial of how clips are chosen.

**Casting to the household's speakers** (the R1 and the Google Nest speakers),
phone only, never the TV. *Was* "deliberately absent — there is no receiver";
reopened on 2026-10-31 because the speakers are the receivers and the server
drives them, so this app never talks to a speaker or carries a Cast SDK. It asks
the gateway's `/api/cast/*` and shows: a cast item in the player's pill (absent
for a broadcast or when no speaker answers) and a picker sheet. **While a
speaker plays, the watch screen is the remote**: it follows the speaker's song,
draws the speaker's controls where the picture is (`WatchCast`) with the
player's own glass buttons and its queue where up next is; stopping is on the
lit cast button, whose alert also holds the speaker's volume. Narration on the
speaker is the server's mix of the song and its lines, switched from the
stage's pill (`CastNarration`); the song plays as it is until the mix is
ready. **One switch**: the stage's is the player's preference
(`PreferencesRepository.narration`) — every cast starts narrated as it says,
and a sitting handed back narrates as it was left at the speaker. The miniplayer is the same capsule with the song's artwork, and its X
ends the speaker and the paused video under it. The phone's own volume buttons are
the speaker's too (`FollowVolume`, decided by `VolumeFollower`). A video opened anywhere then goes to the
speaker (`CastStore.pick`, with its up next when opened alone), never to the
phone; the phone's paused player reports no progress and starts no narration
(`playsElsewhere`). `CastStore` polls 1s
with the remote open, 5s otherwise, never in the background (`castPollMillis`).
**A cast belongs to the profile that started it**: the phone asks only for its
own (`/api/cast/sessions?mine=true`), and a profile switch forgets the last
one's (`CastStore.profileChanged`), still playing on its speaker. Another
profile may cast to that speaker, which takes it over.
See changelog, "The library plays on the household's speakers".

Deliberately absent, with reasons:

- **Storage, Activity, ranking constants, the proxy** — screens for *fixing the
  server*, and people fix servers sitting at a computer.
- **Downloading to the phone** — §2.
- **An equaliser**, anywhere. Built on iOS and Android and dropped at the
  household's word (2026-12-25): it was the reason every video was on VLC,
  which opened a video several times slower. **Narration ducking stays**
  everywhere.
- **The room (reverb)** — anywhere. Built on iOS and dropped at the
  household's word (2026-12-12).
- **Adding comments** — the gateway writes them into the household's catalogue,
  never to YouTube; under real YouTube comments it reads as a reply nobody will see.

## 7. Language

All source, identifiers, **comments** and commit messages in English — the same
rule as the server charter, with no exception. Only display strings go through
i18n and have a Vietnamese translation. Conversation happens in Vietnamese; the
artifact does not.

### The dictionary is an interface, not a key lookup

`Strings` declares every word the app shows as a **property**; `EnglishStrings`
and `VietnameseStrings` implement it; `LocalStrings` provides the current one.

- **A missing translation cannot exist.** Add a property and every language stops
  compiling until it is supplied.
- **Not Compose Resources.** XML, a codegen step, and a lookup that fails at
  runtime for a key one language lacks.
- **`UntranslatedGuardTest` catches what the type cannot**: a literal in a
  composable. It cannot see a literal *outside* a composable (a formatter, a
  label helper) — those take `Strings` as a parameter, like `trackLabel`.
- **Units and grammar belong to the language.** Count suffixes are `K/M/B` and
  `N/Tr/T`; formatters take `Strings`. The web app once printed "3 ngàys trước".
- **Each language is named in its own words**, always, and upstream labels (a
  channel's sort names) are not translated.

Translations are **copied into Kotlin** rather than shared with the web app as
JSON. Expect the two to drift.

## 8. Testing

Written alongside, not after.

| layer | where | what it catches |
|---|---|---|
| Unit | `commonTest`, `kotlin.test` | pure decisions: mapping, formatting, ViewModel branches |
| Guard | `jvmTest` | source scans for rules no type can hold |
| Preview | `@Preview` on every screen | how a screen looks in every state |
| Driven loop | emulator / simulator | what only a running app shows |

Guards, each **proven to fail** before it was believed: `ArchitectureGuardTest`
(dependency direction), `UntranslatedGuardTest` (literals in composables),
`PressGuardTest` (every `clickable(` answers a finger, or says `press-guard:
<reason>`; and is felt, or says `haptic-guard: <reason>`), `SkeletonGuardTest` (`skeletonShade()` only inside a `*Skeleton`), `FocusGuardTest` (every pointer gesture has a key handler, or says
`focus-guard: <reason>`), `ManifestGuardTest` (`MainActivity` is
`singleTask`), `VlcGuardTest` (VLC is stopped before its views are taken), `ScrollRoomGuardTest` (a horizontal scroll row carries padding so a
press bloom is not clipped), `EdgeGuardTest` (a sideways row on the TV is
`TvEdgeRow`, or says `edge-guard: <reason>`). They read source at run time, so `jvmTest` declares
`src` as a task input — otherwise Gradle calls them up to date. Guards count
**lines of code**, not comments.

- **No Compose UI tests.** Previews cover what a screen looks like; ViewModel
  tests cover what it does. Each screen is split `XScreen(viewModel)` →
  `XContent(state, callbacks…)`. The one exception is a jvm
  `ImageComposeScene` render (`CastRemoteRenderTest`, `QueueDragGestureTest`,
  `SeekBarRenderTest`, `UpNextDragRenderTest`): for a crash only measuring shows, a size only pixels
  show, or a gesture only a pointer reaches.
- **Every screen has previews, more than one**: loading, empty, failed, and a
  Vietnamese one.
- **A decision two places must agree on becomes a named pure function with a
  test** — `wholeSeconds`, `barTravel`, `tabAt`, `tabPress`, `dragOutcome`,
  `miniPlayerBottomInset`, `seekLineFromBottom`, `pinchFraction`, `frameAt`,
  `scrubPreviewScale`, `shouldRecoverStall`, `channelToken`, `progressDue`,
  `focusRimShape`, `tvSeekStep`, `shelvesFrom`,
  `shelfCardWidth`, `isLargeShelf`, `asksWhoIsWatching`, `withTone`, `typed`,
  `tasteOf`, `topicPicks`, `topicMix`, `mixed`, `mixedHome`, `withoutRepeats`,
  `shownAtTop`, `SeenCards`, `epochMillisOf`, `channelMeta`, `bannerScale`,
  `rowEntryIndex`, `keptInPlace`, `RowMemoriesSaver`, `Arrival`, `lockScreenStale`, `tapJump`,
  `castPollMillis`, `castQueueOf`, `playedFrom`, `queueOf`, `libraryQueue`,
  `VolumeFollower`, `contentBounds`,
  `narratesOnOpen`, `showsReflection`, `pictureArrival`,
  `parkingTarget`, `hasMovedOn`, `swapIsDue`, `opened`, `ticked`,
  `interpolatedPlayhead`, `refusalOf`,
  `isFilmId`, `markedWatched`, `shownSeason`, `filmQueue`,
  `playableQuality`, `filmOpening`, `posterPress`, `inPageLanguage`,
  `filmMenu`, `FilmMatches.of`, `playerAudio`, `metaLine`, `phoneTabs`,
  `plexStatusLine`, `posterPress`, `hasChannelPage`, `CONTROL_HEIGHT`, `fadesBetween`,
  `voiceRows`, `keyboardLift`, `hasPicture`, `genreRows`, `showsGenreRows`, `SEARCH_FIELD_ROW`,
  `genrePages`, `genreChipLabel`, `pageKept`, `shelfPreview`, `headingIndices`,
  `pinnedHeading`, `pageSwipeStart`, `swipeCommits`, `pageAfterSwipe`, `pageKey`,
  `leaveCommits`, `leaveReveal`, `turningLayout`, `thumbnailDecodeWidth`,
  `sharperYouTubeThumbnail`, `openingSecond`, `startOf`, `answerParts`,
  `SpeechEnd`, `loudness`, `wavOf`, `AssistantCues`, `spokenAnswer`, `spokenWords`,
  `SpeechCutter`, `tvAgentStatus`, `answerTravels`, `TightSpeech`, `arranged`,
  `editedQueue`, `queueMeta`, `libraryShelves`, `channelShelves`,
  `cardCacheKey`, `numberAt`, `recoveryWait`, `backAct`, `HeldOk`,
  `fitsTheCorner`, `rimRuns`, `rimBeat`, `sweepStops`, `clockParts`, `switchProfile`, `lunarDateOf`, `cornerAspect`,
  `pictureOf`, `pageIn`, `mayFillTheScreen`, `clipScale`, `opensFilled`,
  `isWide`, `ticked`, `clipsArePlaying`, `clipSubtitles`,
  `storedSubtitles`, `captionsMenu`, `captionsChoice`, `offeredSubtitles`,
  `shownSubtitles`, `subtitleLanguage`, `isTranslated`, `menuRoom`, `menuPlace`,
  `ClipPaging`, `restingPage`, `everySaved`, `buttonBeside`, `clipCovers`,
  `cutsBetween`, `wholeWidth`, `clipCornerSize`, `TvClipLayers`, `titleMeta`,
  `asksToUpdate`, `updateStatusLine`.
- **Regression tests go red on the reported symptom first.** Test bodies for wire
  mapping are copied from the running gateway, not invented.
- **A `jvm` target exists only to run tests.** It does not contradict "no desktop".

**Verification command:**

```sh
./gradlew jvmTest :composeApp:compileDebugKotlinAndroid :composeApp:compileKotlinIosSimulatorArm64
```

**Nothing is called done because it compiled.** Background audio, lock-screen
controls and ducking have to be heard on real hardware with the screen off.

## 9. Toolchain

Everything on the external volume; `source env.sh` before working.

```
/Volumes/Data2/mytube-app/          this repo
/Volumes/Data2/Xcode-26.6.0.app/    Xcode, selected with xcode-select
/Volumes/Data2/dev/jdk/             Temurin JDK 21
/Volumes/Data2/dev/android-sdk/     platforms 35 + 36, cmdline-tools
/Volumes/Data2/dev/gradle/          GRADLE_USER_HOME
/Volumes/Data2/dev/konan/           KONAN_DATA_DIR
/Volumes/Data2/mytube-app/mytube-release.jks   Android release key, gitignored, named by keystore.properties, made by tools/android-key.sh; keep a copy off this disk
```

- **`env.sh`, not `~/.zshrc`.** A shell profile outlives what it points at. The
  Xcode Kotlin build phase sources it too — Xcode inherits no `JAVA_HOME`.
- **compileSdk 37** because Backdrop 2.0.0 refuses anything older
  (`androidx.navigationevent` needs 36). AGP 8.11.1 warns that it was not
  tested with 37 and builds; the warning is left showing.
- **Android release**: signed when `keystore.properties` exists, unsigned
  otherwise (never the debug key); `isMinifyEnabled = false` on purpose — and
  an R8 build measured slower on the TV (p50 48ms vs 22ms, changelog 2026-10-25).
- **The television is installed with `tools/tv-install.sh [apk]`**, which
  compiles ahead of time: a sideloaded APK runs interpreted until the TV's
  nightly maintenance, and that was half of its jank. It closes the app after:
  one opened during the compile stays uncompiled until it is started again. Its header is the
  checklist: wireless debugging on at the TV (10.25.113.114, the Mac already
  paired); the connect port changes every time and is found over mDNS
  (`_adb-tls-connect._tcp`); its own adb server on 5038, since the Mac's on
  5037 answered "No route to host". With unfinished work in the tree, pass
  the release's APK from `dist/` rather than building.
- **The installed apps update from the GitHub release** (`latest.json`, asked
  for as the app opens and every 30 minutes). After the release build, copy the
  APK and the IPA to `dist/vX.Y.Z/` and run `tools/release-manifest.py
  dist/vX.Y.Z --en "…" --vi "…"`; then make the GitHub release as a **draft**,
  attach every file in the folder, and publish last: every device is offered it
  at once.
- **iOS**: `iosApp/iosApp.xcodeproj` is hand-written; the framework is static.
  **MobileVLCKit** (films on iOS) is a dynamic xcframework, embedded, not in
  git: `tools/vlckit-fetch.sh` puts it in `iosApp/Vendor/` from
  `/Volumes/Data2/dev/vlckit`, pinned to 3.7.5. Run it once before an Xcode
  build; the device and IPA scripts do.
  `tools/ios-ipa.sh` archives and zips the IPA by hand (no `-exportArchive`,
  which embeds the 7-day profile). The household uses a free Apple ID. Since
  September 2026 Apple answers AltServer's sign-in with HTTP 503, so the phones
  are kept signed by **Xcode itself**: `tools/ios-device-install.sh` builds and
  installs over the network for every phone in the gitignored `ios-devices`
  (`<udid> <AltStore's bundle id> # name`), run nightly by a LaunchAgent on the
  Mac that reports to Telegram from outside the repository.
  That job is switched off since 2027-01-02, by the household's choice: the
  phones are signed and updated by AltStore alone.
- **Simulator builds need `-destination 'platform=iOS Simulator,id=<udid>'`**;
  `-sdk iphonesimulator` alone also builds x86_64 and fails.
- **Driving the simulator**: taps with `idb ui tap` (on Xcode 26.6 it reaches
  Compose and the UIKit switches and glass buttons alike, every time; it once
  did not reach Compose), drags with `tools/sim-touch.swift` (CGEvent; its
  first touch after a pause is lost and it never reaches a UIKit view;
  activate the Simulator first), and `tools/sim-ui.py` (labels and centres
  from `idb ui describe-all`). Find elements by label at the moment of the
  tap, not by remembered coordinates.
- **When Data2 is not mounted, this project cannot be built.**

## 10. Status (v0.3.35, 2027-01-01)

- **Films** (v0.3.0, server v0.1.22; second round v0.3.1, server v0.1.23):
  the household's Plex as a tab on the phone. Three shelves (Continue
  watching, Movies, TV shows), each a grid searched from the bottom; a
  movie's poster opens its page, as a show's does (Play or Resume, scores,
  summary, cast), only Continue watching playing at once (`posterPress`,
  one rule for the phone and the TV since 2026-12-17); the watch page
  keeps Save and Mark watched, scores, summary, cast, tracks; a show's
  page has its seasons.
  Quality, audio, subtitles and narration are remembered per film on the
  device; a TrueHD track plays through Plex's transcoder; an English app
  reads the library in English. Playlists live in Settings, under Profile.
  Third round v0.3.2, server v0.1.24: an episode's watch page is a movie's
  with its show's seasons a swipe apart; a held poster, episode or season
  opens Mark watched / unwatched / Delete (through Plex, file included,
  after an alert); Search shows the library's films first.
  Fourth round v0.3.3, server v0.1.25: Plex is set in Settings → Plex and
  Films is on the bar only while it answers; one search; a held row opens
  every video's menu (no three dots anywhere); a film's row says its year
  or episode, never views.
  On the TV (v0.3.5; v0.3.7 on the household's Chromecast): Films on
  the rail while Plex answers, shelves of posters, films in search, quality and audio in the player's
  panel. A movie's and a show's page laid out for a remote
  (`TvFilmPageScreen`): OK on a movie or a show opens it, Continue watching
  plays at once (`posterPress`); a film wears no channel button
  (`hasChannelPage`). On the web since server v0.1.32.
  A library's page (Movies, TV shows) is a section per genre, the biggest
  first, a film in each of its genres, every film shown (`genreRows`, the
  web's rows), and typing in the field turns the page into the matches'
  grid. Genres are the gateway's on every card (server v0.1.35).
  On the phone a shelf is a section of a three-across grid (2026-12-17):
  on All six posters at most, the sixth place a See all tile when there
  are more (`shelfPreview`), which opens the shelf's page; a heading opens
  nothing. The heading of the section being read is pinned under the top
  bar and pushed off by the next, as iOS lists do (`pinnedHeading`).
  The phone's Films tab is a chip pager like Home (2026-12-17): All (the
  shelves), then a chip for each of the four biggest genres of the movies
  and shows read whole (2026-12-19; a tie to the genre added to last, the
  rest on the library's page only), in the app's language without Plex's leading "Phim "
  (`genreChipLabel`); each a grid of movies and shows together, newest
  first (`genrePages`); a refresh keeps the genre being read or returns
  to All (`pageKept`). Phone only; the TV and the web are unchanged.

- **Each device chooses its narration voice from a list, with a sample**
  (v0.3.9, server v0.1.28): the phone's sheet with
  ▶ (installed on the household's iPhone 16e, not yet heard there), the TV's
  focus-to-sample (measured on the Android TV emulator: nothing plays while
  focus moves, the app's MediaPlayer starts once it rests; installed on the
  Chromecast), the web's popover, the speaker in the caster's voice.
- **Runs on Android (emulator and phone) and iOS (iPhone 16e simulator and the
  household's iPhone, release build via AltStore).** 1,324 tests, nine guards.
- **Runs on the household's Chromecast with Google TV** (release build over
  `adb`): rail, shelves, the full-screen player with D-pad seeking, search with
  an on-screen keyboard and voice, the profile question. Released in v0.1.12;
  installed with `tools/tv-install.sh`.
- **Casts to the household's speakers** (v0.1.18): the R1 and the Google
  Cast speakers (Nest Audio, Nest Mini, speaker groups), driven by the
  server; the watch screen as the remote, narration on the speaker. Each
  profile casts on its own (v0.1.21).
- Built: Home as a fixed chip pager (Missed · All · Gaming · Music · More —
  swipe or tap, the row centring on the selected chip; More is a pager page of
  News, Live and Charts, each with a line saying what it opens; no
  continue-watching rail), Charts (YouTube's music charts, Vietnam, Global or
  the United States, ranked with movement; on the TV as three Vietnam
  shelves), Search
  (YouTube only, opened by a fade),
  Channel (with a phone-only Videos/Playlists tab row; a playlist opens its
  videos, keeping each row's own uploader), Watch (layer with
  drag-to-miniplayer, controls, subtitles, narration,
  storyboard scrub preview, pinch-to-fill, double-tap seek, comments, up next,
  a pull on the page into upright fullscreen, left by a drag down that
  carries the picture home over the page fading in, as iOS's own player does,
  autoplay with a queue), Playlists (create/rename/delete, save sheet), Saved,
  History, Subscriptions, Profile, Settings (server, voice, language, and a switch for blur, glass and the
  reflection: on by default, unavailable and shown off on the TV and below
  Android 12 — changelog 2026-11-06).
- **Search reads YouTube only** (v0.1.21), with Home's suggestions under an
  empty or answerless query, a spinner in the field, and a result's avatar
  opening its channel; a video opened from a channel's tab has that tab as up
  next.
- **On the television too** (same branch): the remote's microphone or
  Search on the rail opens the agent listening, and its answer is said in
  the narration voice — see §3, The television.
- **On the phone, search is an agent** (v0.3.17, server v0.1.39; Settings → Search switches it off per device): a frosted
  overlay over the page, opened by tapping search (held: the microphone),
  never a route. It asks the gateway (`/api/agent/*`), shows a grey line
  while it looks, then streams an answer whose ①② open the cards wearing
  the same numbers. The conversation is the gateway's per profile, drawn
  when the overlay opens, the newest question at the top with its answer
  written in under it, fading in, nothing scrolled as it arrives, as
  Claude's app does. Beside the field: send once something is
  typed, else the X (no microphone there, none over the top: speaking is
  the search button held). A card found in a video's captions opens at the
  second it is said (`StartAt.At`, decided once in the mapper, `startOf`).
  The TV has its own overlay (§3).
- **The agent asked about the video being watched** (v0.3.18, server
  v0.1.40): a panel under the picture opened by the Ask pill (held: the
  microphone), one conversation per profile and video, times in the answer
  that seek and play, chapters under the description and on the seek bar;
  the answer written in under its question, as Claude's app does. On the TV
  the remote's microphone over a playing video asks about it, its moments
  as cards, with the R1's start, thinking and end sounds. See changelog,
  "The agent asked about the video being watched".
- **The agent's round after v0.3.18** (v0.3.19, server v0.1.41): the
  quick line and every answer show no sound cue but keep a title's own
  brackets; on the TV the player takes focus back when the overlay over it
  closes, so the controls come after a moment is played; the web asks
  about the video being watched (server v0.1.41).
- **The review and QA of 2026-12-21** (v0.3.20, server v0.1.50): a sound
  cue the model varies ("[cười nhẹ]") is hidden too; an answer still being
  written is not written in again when its row scrolls back; a pointer
  keeps its colour as it fades in.
- **The TV's spoken answer is heard as it is made** (v0.3.21, server
  v0.1.53, VieNeu `stream_format`): its first sound in about a tenth of a
  second instead of 0.5-1.5 s, each piece on one AudioTrack with the next
  behind it; the R1 assistant streams the same way. See changelog, "The
  spoken answer is heard as it is made".
- **Up next is arranged by hand** (v0.3.22, server v0.1.54): drag a row
  by its handle, take one away by its X, per chip, for this viewing;
  autoplay, a row pressed and a speaker follow the arranged list. The
  speaker's queue wears the same row, with its length, views and age. Web
  the same; the TV unchanged.
- **The television laid out as YouTube's** (v0.3.25, server v0.1.61
  with `GET /api/channels/most-watched` and history's `lastWatchedAt`): Home's ten shelves mixed on request, the
  rail with the profile, Subscriptions and Library, the header on Home and
  Films, the ring without growth, a channel's banner. Then (v0.3.26):
  Library's tiles and shelves, a channel's page as shelves and its
  playlists as a grid, Subscriptions and Settings in two columns, no black
  before a video's cover, and the cover kept until the first frame on every
  platform (the last video's still frame showed between them on the
  Chromecast). The player's type is unchanged: YouTube's player is still to
  be measured on a real TV. The phone's
  History tab now really gets 60 rows (the app sent `limit`, the gateway
  reads `pageSize`).
- **A television page gone back to is where it was left** (v0.3.27,
  server v0.1.62): a channel, search and the playlists grid come back
  scrolled to the card that was opened, focus on it. The agent answers
  the remote's spoken questions better on a shared profile (server
  v0.1.62): what the asker is in the middle of, never every member's;
  "tiếp tục" over a video plays it on; the weather in one sentence.
- **Comments a page at a time** (v0.3.24, server v0.1.60): the first
  twenty read from YouTube when the section is opened, the next as the
  list reaches its end (the gateway reads ahead), the heading counting
  once all are in, Try again after a refusal; phone and TV. A
  60,000-comment video used to show none.
- **The video already playing, opened again, plays on** (v0.3.23, server
  v0.1.59): the agent's card for it, or any row for it, expands the same
  sitting and plays on where it is (`WatchViewModel.openAgain`), up next
  becoming the list it was pressed in; it used to load again from the
  server's last kept second.
- **The Xiaomi TV's remote microphone opens the agent** (v0.3.22): its
  remote sends the button as MENU; Mytube holds the assistant role there
  through `ACTION_ASSIST` and hears MENU from the TV's home through an
  accessibility key filter, switched on by `tools/tv-install.sh` on a
  Xiaomi. Installed on the Xiaomi and the Chromecast; the real remote
  opened it from the Xiaomi's home.
- **A video that speaks Vietnamese opens with narration off** (v0.1.19): the
  language from the gateway, on the phone, the TV and the speakers.
- **The band under the picture reflects only the storyboard still while
  scrubbing**, dark and blurred; the playing picture is not reflected on
  either platform (gone on iOS with VLC, on Android at the household's word,
  2026-12-12).
- **Up next is YouTube's own panel** (v0.2.8, server v0.1.19): the next
  episode first, the same genre after it, paged as it is scrolled, suggestions
  written into the library only when played; the library's ranking stays for
  "from this channel".
- **The translation is read in a voice chosen per video** (v0.2.9, server
  v0.1.20): Nháp · Chuẩn · Lầy · Bựa, ticked, a
  half-done voice with its share; in the captions menu since v0.3.33 (v0.2.10, server v0.1.21: abbreviations spoken whole, pronouns kept).
- **Every press is felt** and the miniplayer is glass on every page (v0.2.8);
  Backdrop 2.0.0, compileSdk 37.
- **Android plays everything but films on ExoPlayer** (2026-12-25, phone and
  TV), and the iPhone on AVPlayer, films on VLC on both. The equaliser is gone
  from every device. See changelog, "Android plays everything but films on
  ExoPlayer" and "The iPhone plays everything but films on AVPlayer".
- Background audio, the lock screen and narration have been heard on real
  phones.
- **A video plays on in the television's corner** (v0.3.30, server v0.1.70):
  Back or OK held on the player puts it there, "Now playing" on the rail or
  OK held brings it back. With it the clock on Home, Films and the player,
  its lunar date, branches at Tết and Tết Tây; rows of cards run to the
  screen's edge on every page; a speaker plays the list that was showing; a
  video YouTube refuses says why. Tried on the Chromecast up to the lunar
  date; holding OK on the player, the player's clock, the branches and the
  rows on the TV emulator only.
- **Home scrolls down lighter on the television, and a film with many tracks
  opens in 2 s** (v0.3.31, server v0.1.72): no picture decoded again when it is
  scrolled back to, one shelf at most laid out again in a frame, a light round
  the corner's video while it plays. Measured on the Xiaomi; tried on the
  Chromecast, not measured there.
- **TikTok's short videos, a tab after Home on the phone** (v0.3.32, server
  v0.1.74; Settings switches it off per device): swiped as TikTok's are,
  subtitles and the Vietnamese voice over them, countries and genres ticked per
  profile, each country as much as it is watched and all of them shuffled. A
  clip goes on from where it was left when its tab is come back to; that a
  hidden app started one over, as reported, was not reproduced.
- **TikTok's clips on the television** (v0.3.33, server v0.1.76): the tab after
  Home on the rail, and a shelf of ten covers on Home (§6).
- **One captions menu over a video and over a clip** (v0.3.33): the voice with
  the video's level under it, the subtitles and the translation behind the
  bubble, where the player had two buttons (§5). Tried on the iPhone simulator
  and the Android emulator, upright and sideways.
- **Views and age under a title** (v0.3.35, server v0.1.78), a video's and a
  short video's, on the phone and the television (`titleMeta`).
- **A clip plays on as its buttons come up on the television** (v0.3.35): they
  and the panels are built with the clip. Measured on the emulator; installed on
  the Chromecast, not measured there.
- **The app updates itself** (on a branch, not released): Android and the
  television install from GitHub's release, an iPhone opens it in AltStore.
  Tried on emulators and the Chromecast, which kept the microphone; not on the
  Xiaomi or a real iPhone.
- **Known open items**: an iOS-only one-frame flicker of the watch layer during
  the drag (changelog 2026-09-21, unconfirmed fixed); `X-User-Id` attached by hand
  at each call site; defaulted flags
  on `WatchSession`; playlist and channel ViewModels accumulating in the activity
  store; three screens without previews; below Android 12 (blur needs API 31, lens
  API 33) the effects are off and the switch is disabled — accepted.

## 11. Rules learned

Each line is a rule a past fault paid for. The changelog heading in brackets has
the measurement. Search `docs/changelog.md` for it before arguing with the rule.

### Honesty of the screen

- **A tab that can only say "none" is not drawn**: Films is on the bar only
  while the server's Plex answers, and decided at launch or on a change,
  never taken away mid-use. [Films, the fourth round, and Plex is set in
  Settings]
- **Nothing drawn that is not wired, and nothing wired that is not drawn.** A dead
  button is forbidden (server charter §5); a null callback draws no control at
  all. An action that does something real must have a page that shows the result.
  [The overflow menu was a dead button; Save had nowhere to lead]
- **Never blame YouTube for something that is ours.** Every new wire field or tier
  gets read in the mapper and covered by a mapping test; four times a declared,
  unread field put "YouTube will not hand this over" on screen. [A live broadcast
  said YouTube had refused it; A downloaded video said…; The queue was a list of
  ids…]
- **Requests sent together never rely on each other's writes.** Every route
  that reads a channel learns it (`channelOrLearn`); the channel page asks for
  its header and its videos at once. [The channel and its videos are asked
  together, and only one learned]
- **Upstream (YouTube) rows are written to the catalogue before they are opened**
  (`POST /api/videos/external`), and an empty returned id is a refusal.
- **A state is a change of kind, not of shade.** `surface` and `surfaceHover` are
  six units apart; selected = inverted solid surface, and the content colour
  follows the surface. Filled vs outline glyphs for on/off. [The lit state had to
  be a change of shape; Save's "Saved" state was a blank white pill]
- **`Icon` tint repaints every path** — anything two-toned goes through `Image` or
  sits beside the icon. [Icon's tint repaints every path]
- **Every way a video is refused says YouTube's reason**, the row's writing
  too: a 409 from `ensureExternal` is `VideoRefused`, shown as `Unavailable`.
  "gateway answered 500" was the alert over one. [A video YouTube refuses as
  it is written in says so]
- **"None yet" and "still asking" are different answers**; an empty state says
  what would fill it; `Idle` is not an empty result.
- **A failure that can never succeed must not be swallowed** as fire-and-forget.
  Check wire types (int32 vs Double). [A report that could never succeed]
- **A playback error is shown** ("could not play" + Try again, in place of the
  controls), and a recovery in progress is not one. On the phone every
  unwatchable video is also an alert (`refusalOf`) whose OK leaves it, held
  once shown: the player's own retries hid it between tries.
  [A premiere opened to "could not play" and nowhere to go]

### Compose state and lifetime

- **A streamed answer moves nothing that is being read**: the newest
  question rests at the top, the list's height of room under it, and the
  answer grows down from there. Laid out from the bottom, every piece
  pushed what was read up and out of sight; followed by an animated
  scroll, it stuttered. [The agent's conversation rests on its end; The
  agent asked about the video being watched]

- **A render test sends its snapshot changes before it closes its scene**
  (`Snapshot.sendApplyNotifications()`), and an animated one runs whole on
  Swing's thread (`onSwing`), where Compose sends the changes: from the
  test's own it failed the next coroutine test, one run in two. [The agent asked about the video being
  watched]
- **`remember` with no key captures the first value for ever**; read live values
  from snapshot state (`layoutInfo`), not from captured parameters inside
  `derivedStateOf`. [The feed stopped at 48]
- **A `remember` inside a lazy item is a cache**, gone when the item scrolls away.
  State that must outlive scrolling is hoisted above the list. [A `remember`
  inside a lazy item…]
- **A state read inside `SideEffect` subscribes nothing**; read in composition.
- **Do not unmount what holds scroll state** to show loading — keep `Ready` with a
  `switching` flag. [A topic switch destroyed the chip row]
- **`viewModel()` lives in the activity store and outlives the screen.** Per-video
  holders use `remember(key)` + `DisposableEffect` + explicit `close()`; this is
  correct only because the activity handles rotation itself (`configChanges`).
- **Composition stops on iOS in the background.** Anything that must happen with
  the screen off (autoplay advancing) runs in a coroutine on a long-lived holder,
  keyed by a sitting, never by constructing something in composition.
  [Autoplay stopped at the end of a video with the screen off]
- **Lazy keys must be unique**: appended pages are merged with `appendNew` /
  `distinctBy`; a repeated key is a SIGABRT, not a repetition. The **first** page
  needs this too — a playlist lists the same video twice — so it goes through
  `distinctById`, not straight onto the screen. [A repeated playlist row crashed
  on scroll]
- **The last question wins, not the last answer**: switching cancels in-flight
  jobs; pages merge into the state as it is *now*; `CancellationException` is
  rethrown, never caught as a failure.
- **A list's scroll position belongs to the question it answers**: a new
  answer is a new `LazyListState` (`rememberResultsState`), a larger page of
  the same one is not. [Search is YouTube's answer, read from its top]
- **A page's contents change by more than arrival** — anything composed under the
  watch layer must refresh on edits made elsewhere (`playlistEdits`).
- **No default on a flag where the rare value matters** (`StartAt`, which
  was `startAtBeginning`; `showSurface`, `fromSeconds`): a defaulted flag is
  the one call site forgets. Every `openVideo` and `WatchSession` names its
  `start`.
- **Disposal must not stop playback**: the new screen composes before the old one
  disposes.
- **What a gesture brings back is already composed**: upright fullscreen keeps
  the page under the picture composed, below the screen, unseen and without
  semantics. Below the screen in its *placement* (`offset`): a node at alpha
  0 still takes touches, and left in place the hidden page swallowed the drag
  back, answered stray taps and lay over the seek bar. [The hidden page under
  upright fullscreen took the touches] Removed, it was composed in the first frame of the drag back.
  [Leaving upright fullscreen stood still, then leapt]

### Glass and rendering

- **Three materials**: `BarBackdrop`/`liquidGlass` *sample* (only for panes drawn
  outside the recorded layer), and on an Android phone `pictureGlass` samples
  the picture for the controls over it, recorded around `VideoSurface` or the cast
  artwork and never around the controls; `glassControl`/`glassSurface` *paint*
  (anything on the page, and over the video where nothing records it);
  `GlassPane` is *platform-drawn* on iOS 26 (only for still chrome over the
  video). [One material, two kinds; The glass over the picture is finally glass;
  The controls over the picture are the miniplayer's glass on Android]
- **A sampled backdrop inside the recorded layer is a Skia stack overflow, not a
  bad look.** Draw every sheet, alert and menu from `App.kt`, outside every
  recording. `glassSource()` is a no-op under `LocalGlassRecording` and when
  `LocalGlassSourceActive` is false (only the arriving page records). [A sampled
  backdrop inside the recorded layer is a crash; Only the arriving page records]
- **`ChipStrip` samples, so it never sits in a page that records**: a page
  with `glassSource()` (a film's page, the watch page) uses painted chips
  (`FilterChip`). The show's page crashed the first time. [Films: the
  household's Plex as a tab]
- **No popups** (`ModalBottomSheet`, `DropdownMenu`, `AlertDialog`): their own
  coordinate space breaks sampling. Use `GlassSheet`, `GlassAlert`, `MenuHost`,
  always composed and told whether they show, drawn last.
- **A menu samples what its button sits over** (`MenuHost.over`): on the
  player the picture's recording, elsewhere the shell's. The shell's under a
  menu on the player frosted the tab hidden behind it. [The voice menu over
  the picture, and the window's size a rotation late]
- **A pane placed by hand measures the root, not `LocalWindowInfo`**: on a
  Huawei phone (Android 12) the window info held the other orientation's
  size for one rotation, and the menu opened in fullscreen was pushed to the
  middle of the screen.
- **An infinite animation read in composition recomposes its caller every
  frame** — `skeletonShade()` only inside the skeleton it colours
  (`SkeletonGuardTest`). Before blaming the glass for heat, profile:
  `BroadcastFrameClock#sendFrame` under a still page is a pulse left running.
  [The watch page redrew sixty times a second…]
- **Liquid glass is mostly not blur**: blur 8dp, lens with depth and chromatic
  aberration; refraction height ≤ smallest corner radius. One `GLASS_BLUR`, one
  `TINT_GLASS`; modal grounds use `TINT_MODAL`. The watch page's ground is
  solid black, not glass: the reflection band fades into one known colour.
  [The watch page's ground is black]
- **The backdrop records `drawRect(Tokens.bg)` first**, or gaps show as holes.
- **A sampled pane shows the page as it was when the pane was last drawn**,
  on iOS and Android alike: every backdrop calls `BackdropRecordings.recorded()`
  as it records, and every sampled pane reads it in its draw, so it is drawn
  again with the page. The jvm's Skia follows the page by itself and cannot
  test this. Judge glass by its blur in a crop, never by whether the pixels
  under it change. [The miniplayer was clear glass on iOS]
- **Panes that share an edge share height, tint, margin and radius** (`Size.topBar`,
  `GLASS_MARGIN`, `Size.miniGap`, concentric radii). Eight units between two
  stacked panes is a seam people report.
- **No design-system bypass**: no Material `Button`, `Slider`, `OutlinedTextField`
  in `ui/`; use `GlassButton`, `GlassSlider`, `GlassTextField`, `GlassPill`.
  Check error/empty/fresh-install states — they are where Material survived.
- **Only one place paints the status bar region**, last child of the root Box;
  `SystemBarStyle` names the background, not the glyphs.
- **There is one kind of menu, ours, on iOS too** (`MenuHost`): the system's
  holds no slider, and one of each on a screen read as two apps. It is laid out
  and touched in Compose and painted by the platform, a pane over the others
  that comes out of its button as a drop and goes back in (`MenuGlass`,
  `NativeGlassPane.menuFrom`). A menu whose button stands in a column opens at
  its left (`MenuHost.beside`), never over the column. [One dark menu, out of
  its button]
- **A menu over the picture has a ground under its glass** (`MenuHost.fromPane`):
  the player records the picture alone, and past its foot the page's words
  stood between the menu's. [One captions menu over a video and a clip]
- **A platform-drawn pane takes no touch**: the Compose control under it
  does, and says when it is pressed (`NativeGlassPane.pressed`), so a drag
  that starts on a disc is the picture's drag, as on Android.
  [A drag from a disc on iOS 26]
- **A hand-added `CALayer` animates implicitly** — gesture-driven layers wrap
  frame changes in `withoutImplicitAnimation`. Symptom: the right value, late.
- **Two `VideoSurface`s on one player steal it**; exactly one holds the surface.
- **An interop view ignores Compose alpha and sits over earlier ones**: dispose
  it, don't fade it. [The picture is reflected under it]
- **The engine draws only a broadcast's captions** (`rendersSubtitles` is `isLive`,
  in `CoarsePlayer`); a recording's come from the Compose `SubtitleOverlay`
  on both platforms.
- **On Android the picture's surface is the engine's, moved, never rebuilt**:
  a new surface waits for VLC's next keyframe (0.5-1.3 s of black on every
  expand), so a texture leaving the window is kept and handed back. It is
  built from the activity's context, or libVLC never reports its new size.
  VLC's own crop drew nothing into a square: `PictureFrame` crops. [Android
  plays every video through VLC]

### Gestures and press

- **Every press is felt**: the press modifiers tick (`rememberSelectionTick`);
  a bare `clickable` ticks in its click or says `haptic-guard: <reason>`
  (`PressGuardTest`). [Every press is felt]
- **A press moves what is painted.** `Modifier.pressable` everywhere; where the pane
  belongs to a container, the container claims it via `LocalPressHost`. Squash
  modifiers go *outside* `animateContentSize` and outside the painting node.
  A press blooms by `PRESS_INSET`, and scroll rows leave that much room.
  **A picture settles instead** (a video row, a poster, an episode:
  `CARD_PRESS_SCALE`, `pressableCard`): held, a poster bloomed while the
  YouTube row beside it shrank. [A held poster grew]
- **A `pointerInput(Unit)` keeps the callbacks of its first touch** — Compose
  restarts it only for a new key or a new lambda class. Read callbacks there
  through `rememberUpdatedState`. [The equaliser's faders put each other back]
- **Two gestures that differ get two `pointerInput`s; one gesture read two ways
  gets one recogniser** (tap/double-tap). Consume only once the gesture is
  certainly yours (pinch waits for a second pointer).
- **A full-screen sibling swallows touches even if it consumes nothing**; observe
  from an ancestor's Initial pass instead ("a lid vs a doorbell"). A duplicated
  root Box made every tap dead with correct pixels.
- **Tap targets**: 48dp tall; grow sideways. A readout is not a button.
  Drawn-later siblings win hit tests — `zIndex` when a control overlaps the seek
  bar's target. The whole visible field is the field, not just the text line.
- **Zero size never dismisses**; drag thresholds are fractions plus a velocity.
- **Back is one handler in `App`**, ordered outward; disabled (not empty) when
  nothing is left so the app can close. Local handlers only for non-navigation
  state (an open sheet). The slide's direction is the act's (`navigate` forward,
  `goBack` back), not the pages' depth. `openChannel`, `collapseWatch` are the
  only ways to do those acts.
- **Back returns to the place somebody was on**, never a fixed page: every page
  opens through `navigate`, which pushes a `Place` (route, tab, the video
  expanded over it) on the `BackStack`, and every back is `goBack`. A page
  opened over the expanded video slides over it (`overWatch`), and back slides
  off it. [Back returns to the place somebody was on; Pages slide over the
  video]
- **On iOS an enabled Back is a pan from the left edge** that cancels every
  touch starting there, so nothing that is dragged from that edge (the seek
  bar) may sit under an enabled back handler (`offersBack`). The simulator's
  touches never reach it; measure on the phone. [The seek bar takes a drag
  from the screen's left edge on iOS]
- **Back is a swipe right from anywhere on a page**, as in Telegram, the
  page under the finger (`swipePages`): a rightward drag nothing under the
  finger took, or the rest of a sideways row's or pager's drag when it was
  at its start as the touch began. A row with room to scroll keeps its
  drag; a quarter of the width or a flick goes back. [Back is a swipe from
  anywhere]
- **Forward is the same swipe leftward**, as in Slack: every back keeps the
  page it left (`BackStack.ahead`, without its video), a swipe left opens
  them again in turn, on the tab they were left on only, and opening a page
  or taking another tab forgets them. Never over the expanded video. A page
  is kept per visit (`Place.visit`, `pageKey`) in a `SaveableStateHolder`,
  so back and forward open it where it was read to; a hoisted offset that
  folds a header is `rememberSaveable` with it. [Forward is a swipe left]
- **A seeked transition springs back by seeking to 0** (`seekBack`), never
  `animateTo(currentState)`: that drops the page under at once, and a short
  back swipe let go showed four blank frames, then a black strip at the edge
  until the page was home. [Back is a swipe from anywhere]
- **The tabs are a pager around the chip pagers**, and Compose hands a
  chip pager's drag on to the tabs once it has no page left, so no tab
  needs a gesture of its own. Each page reads its own top bar height
  (`TabTopBar`): two tabs show at once mid-swipe, and History has no chip
  row to start under. A sixth of the width or a 250dp/s flick carries a
  tab or a chip on (`swipePaging`, `pageAfterSwipe`), easier than a back
  swipe, by the household's word: Compose's half kept a tab under a drag
  nearly half way. [Back is a swipe from anywhere]
- **No overscroll on iOS**: `LocalOverscrollFactory` is null at the root
  (`MainViewController`), so nothing stretches or springs back past its
  end, by the household's word; pull to refresh is a nested scroll and
  stays. Android keeps its stretch. [No overscroll on iOS]
- **The tabs settle by the finger, not by their own fling**: a chip pager
  keeps its fling's velocity to itself, and a touch on settling tabs makes
  them fling at 0 under the finger, so `SwipePaging.fingers` watches the
  finger (Initial pass, nothing consumed): a fling while it is down holds
  still, and the velocity it lifted with carries a pager the drag moved.
  [The tabs stood between Home and Films]
- **Seek a transition from one queue**: the edge swipe's moves and release go
  through one channel, handled in order. [Pages slide over the video]
- **The screen draws the layout of the way the window is, not of the way
  it was asked to be** (`turningLayout`): Compose crossfades a snapshot
  through a rotation on iOS while a UIKit view is on screen, and a sideways
  layout drawn in a window still upright was that snapshot. [The turn into
  sideways fullscreen, and the fill settling, on iOS]
- **`zIndex` orders siblings only**: put it on the node beside what it must
  cover, not on a Box that holds both. [Pages slide over the video]

### Layout arithmetic

- **When two places must agree about a number, the number is a function**
  (`miniPlayerBottomInset`, `seekLineFromBottom`, `tabContentPadding`). A comment
  saying they must agree was never enough.
- **A number already applied somewhere is the easiest to double-count** — check
  the inset/gap is not inside the component already. `GlassSheet` clears the
  home indicator for every sheet; a sheet whose last child is a list says
  `SheetFoot.InList` and pads `LocalSheetFoot` inside the list, so its rows
  run to the glass's edge. [The settings sheet stood on the home indicator
  twice; Sheets, the cast row, a movie's page and genre chips]
- **Anything that scrolls reaches the edge of what holds it; only its
  content is inset.** A list in a sheet runs to the glass's edge
  (`SheetFoot.InList`); a sideways row runs to the pane's sides, its margin
  padding *inside* the scroll (`bleed` + `padding` in `ChipSection`). A
  scroll inside a padded column is cut short by the padding on both sides,
  and it was reported three times in one day (the voice sheet, the audio
  chips, the genre chips' rows). **Checklist for every new screen or
  sheet, on the phone, the TV and the web:** scroll each list and row to
  both ends on the running app and look at its edges before calling it done;
  a card is only ever cut by the screen's edge (or the rail's). On the TV
  every row is `TvEdgeRow`, and the list holding it takes the page's margin as
  `contentPadding`. A Material `Surface` clips, and so does `TabScaffold`: a
  test of the list alone passed while the channel page still cut it. [Sheets, the cast row, a movie's
  page and genre chips]
- **A lazy `stickyHeader` sticks at the list's edge, not after its
  `contentPadding`**: under a bar that floats over the list it hides under
  the bar. A heading pinned under the bar is drawn over the grid from
  `layoutInfo` (`pinnedHeading`, `FilmSectionGrid`), its ground scrolling
  the grid so a tap on it opens no poster hidden under it. [Sections of
  posters, a heading pinned under the bar]
- **Clear what is drawn, not the touch target.**
- **Text in a fixed-height row sets `lineHeight`**, or the font's leading pushes
  the row taller / the ink off-centre.
- **A `Column` that runs out of room stacks what is left** — anything that can
  overflow scrolls.
- **Skeletons use the real composable's measurements**, and never draw what the
  host already holds open (the player's 16:9 slot).
- **Keyboard**: manifest `adjustNothing` + `imePadding()` on API 30+;
  `SOFT_INPUT_ADJUST_RESIZE` below 30 (no IME inset there). Pad the *centring
  box*, not the pane. Forms scroll with `heightIn(min = maxHeight)`. On iOS
  the window does not pan either (`OnFocusBehavior.DoNothing`): the inset is
  the only answer there too. A sheet keeps its height and rises over the
  keyboard (`keyboardLift`), stopping under the status bar; what is still
  covered is padding at the foot of its list. A field asks for focus once
  per press, never on being composed: a lazy row is composed again each time
  it scrolls back. [The voice sheet's field and the keyboard; The voice sheet
  kept its height]
- **A text field focuses at 0** — use `TextFieldValue` and put the caret at the
  end of a prefilled value; a fix in a component only covers its callers.
- **Platform-drawn text is narrower than Compose's measurement** — stacked lines
  cross with `alignStart`.

### Player

- **MobileVLCKit has no TrueHD decoder**: such a track plays silent from the
  file, so it goes through Plex's transcoder (`playableQuality`, by the
  track's `codec`). [Films, the second round]
- **A conversion is opened in its own one track** (`playerAudio`), never by
  the track's place in the file: VLC asked for place 1 of a one-track
  stream plays silence. [Films, the third round]
- **The cover goes on the first displayed frame, never on playing**
  (`hasFrame`, VLC's `displayedPictures`): VLC's clock runs with the sound
  before the first frame, and the kept surface shows the last video's
  frame until then. [The cover goes on the first frame, not on playing]
- **A VLC that has never played draws nothing**: the video put back as the
  miniplayer at launch is loaded, not played, so its thumbnail covers the
  window until the first frame (`hasPicture`); opening that bar resumes it,
  once. [The miniplayer put back at launch was black]
- **A paused VLC draws nothing when its picture comes back**: the track
  turned on again at return is followed by a seek to where it is.
  [Films, the third round]
- **A film's choices are the device's, per film** (`FilmChoice`): quality,
  track, subtitles and narration are written together on every change and
  read before the first load, never the server's default over them.
  [Films, the second round]

- **A coarse clock is read as steps, never as every number it says**:
  VLC repeats the second it is in a few ms either side; `SteppedClock`
  ignores those and never takes a shown playhead back before a reset, or
  the narrator reads a line again from its start. [Narration read a line
  twice on iOS]
- **`AVAudioSession.setActive` never runs on the main thread**: it waits on
  the hardware (630 ms on the iPhone, 0 on the simulator); one serial queue
  keeps the calls in order. [Four faults from the iPhone…]
- **Play asked for while a video loads is kept, never dropped**
  (`handedOver`), and only the last player to go closes the audio session
  (`holders`, iOS): the new video's player is there before the old one is
  released. [Play pressed while the video loads was lost]
- **A player's playing is wanted and heard**, never the engine's word alone
  just after a command: VLC pauses on its own thread. [Four faults from the
  iPhone…]
- **A film stays on an engine that decodes its sound**: of the household's
  films and 87 episodes, the original track is E-AC3, AC3 or DTS in most, and
  one has no other. `PlayingMedia.isFilm` has no default for that reason.
  [Android plays everything but films on ExoPlayer]
- **ExoPlayer is not playing while it waits for bytes; a video is**: read as
  the button, every seek turned Pause into Play and OK then did the opposite
  (`CoarsePlayer.refresh`). [Android plays everything but films on ExoPlayer]
- **A broadcast's position is counted from its period, not its window**: the
  window slides at every playlist reload, and the position going back with it
  reads as a stall. [Android plays everything but films on ExoPlayer]
- **An engine that pauses itself is paused by the player too**: AVPlayer
  stops when the headphones come out, and still wanted, it was a stall to the
  watchdog. [The iPhone plays everything but films on AVPlayer]
- **AVPlayer waits for ever on a caption segment that is no WebVTT file**,
  captions on or off: YouTube sends one of no bytes while nobody speaks
  (server, `liveCaptions`). [The iPhone plays everything but films on AVPlayer]
- **The main thread never waits for a VLC that is stopping**: it holds its lock
  until the film has finished opening. `dispose()` stops on VLC's thread and
  detaches the views after; VLC's text renderer is off, or a first film reads
  every font of the device (46 s on the Chromecast). [The television stood
  still when a film was left as it opened]
- **An opening that fails is asked about before it is tried on**
  (`askWhy`): the server learns of YouTube's refusal from the first request
  for the bytes, after the stream was offered, and the player hears only that
  it failed. A private video was tried for 72 s with nothing said. [A video
  YouTube has taken away says so as it opens]
- **A video that has never played is given up after six more tries**
  (`recoveryWait`, about two to three minutes), with Try again; one that has
  played is recovered for ever. Without an end, a video YouTube refused was
  opened every 20 s for two hours. [A video that never plays is given up]
- **A player is read closely until its clock moves** (`ARRIVING_TICK_SECONDS`),
  on opening and after a seek: the cover and the spinner wait for that read.
  [Android plays everything but films on ExoPlayer]
- **One engine plays a video from its start to its end**: a second swapped in
  behind the first cost a second of silence nobody could remove (VLC's
  output starts ~1.2 s after it is asked to). VLC drops a seek asked for
  before `play()` but takes one straight after, so a resumed video is sent
  to its place as it is played and is unseen and unheard until its clock
  reads there (`Arrival`, `hasLanded`; a lost seek is sent again); its clock
  steps once a second (`interpolatedPlayhead`, read on demand by
  `VlcClock`); a video that has not moved since it opened is given 20 s
  before it counts as stalled (`OPENING_STALL_SECONDS`). [The iPhone plays
  every video through VLC]
- **The lock screen is told only when its own clock would be wrong**
  (`lockScreenStale`), and the player ticks once a second behind it: four
  messages a second to the system were a tenth of the background CPU. [The
  iPhone plays every video through VLC]
- **VLC draws into one view, held by the surface that asked last**. Its
  picture is off after 30 s in the background, and black until a keyframe
  when it comes back. [The equaliser starts on AVPlayer, and VLC rests in the
  background]
- **An audio interruption pauses the player, and its end resumes it** when iOS
  says it may: VLC only silences itself through a call. [The equaliser starts
  on AVPlayer, and VLC rests in the background]
- **Seek goes into `setMediaItem`, not between it and `prepare`.** Resume reads
  the server's `watchPositionSeconds`, never `duration × fraction`.
- **`load` buffers; `play` is separate** on both platforms; `playWhenReady` is
  set from intent on every load.
- **`Playing` starts from `player.state.value`, never a blank**: a report made
  while the screen was still `Loading` is otherwise lost, and buffering is not
  repeated before the first frame. On iOS, VLC's playing is not a picture:
  buffering lasts until its clock has moved (`VlcClock.stalled`).
  [The profile question once, the spinner until the picture…]
- **A video that has ended is not stalled** (`shouldRecoverStall`); a broadcast has
  no end, no zero and no progress to report; draw LIVE, not a bar.
- **Up next is arranged by hand, for this viewing**: a row dragged by its
  handle or taken away by its X, one edit per chip, kept through switching.
  Once touched, the rows shown are the list played through, by autoplay, a
  row pressed and a speaker (`arranged`, `editedQueue`); the speaker's queue
  and up next are one row (`QueueVideoRow`). [Up next is arranged by hand]
- **A held row keeps the list's place by index** (`requestScrollToItem` on
  every swap): a lazy list keeps its first row by key, so a swap with it
  scrolled the held row off the screen and ended its drag. [Up next is
  arranged by hand]
- **Comments are paged, never asked for whole** (`loadMoreComments`): the
  gateway reads YouTube's as they are asked for, and a whole read of a
  popular video outlasted every client. A refusal is not the end of the
  list (`moreCommentsRefused`). [Comments a page at a time]
- **Opening the video already playing keeps its sitting** (`openAgain`):
  a new `WatchSession` loads it again and goes back to the server's last
  kept second. [The video already playing, opened again, plays on]
- **What opens by itself carries the list it came from** (`AgentOpening`),
  as a press on it would, and every `opens` a screen can cause is collected:
  the video agent's was not. [What the agent opens by itself plays on through
  its answer]
- **A list is one list wherever it plays**: the row pressed, the ones after
  it, the ones above it (`playedFrom`), then the suggestions, on the phone, the
  TV and a speaker, kept on the device as it was left (`player.lastList`). A
  cast sends up next as it is shown and leaves nothing out for the library's
  sake: a row not in it goes with what it says (`CastSong`). [A speaker plays
  the list that was showing]
- **Up next is the rest of the list a video was opened from, then the rail**
  (`upNextFrom`), and next is its first card. A queue used only for autoplay
  is a list nobody sees. [Up next is the channel's list]
- **The rail is YouTube's panel, so its rows may not be in the library**:
  whatever is reached from it is written in first (`ensureInCatalogue` reads
  the queue, then the rail), it pages on as it is scrolled
  (`loadMoreUpNext`), and an answer for a video already left is dropped.
  [Up next is what YouTube shows beside the video]
- **VLC's end is kept, not read on a tick**: libVLC is `.ended` for an
  instant and `.stopped` straight after, so the engine holds it until it is
  opened, sought or played again. [The equaliser's faders put each other
  back]
- **Lock screen**: duration travels with every update; late artwork applies only if
  still current; remote-command targets are removed on release.
- **Subtitles are attached at load; language and disabled-flag move together**;
  never `SELECTION_FLAG_DEFAULT`.
- **The gateway forgets on restart; Idle is a pass to ask for again**, never an
  end: a poll that took it for one silenced narration for the rest of the
  video. [Narration no longer stops for good after the gateway restarts]
- **Narration plays from two players in turn** (prepare the next on the idle one);
  on advancing to another video, `narrate(emptyList())` first.
- **Keep the screen on only while the expanded player is playing**, via the
  window flag / `idleTimerDisabled`, as state.
- **A profile switch clears what the last profile held, in long-lived stores
  too** (`CastStore` outlives every screen). [A cast followed the phone into
  another profile]
- **Another profile is stored only once the last one's place is with the
  server** (`switchProfile`): a request goes out as whoever is stored when it
  is sent, and the video in the corner was filed in the next member's history.
  [The last video of one profile was filed under the next]
- **Preferences per device** (subtitles language, narration, autoplay) live in
  `PreferencesRepository`. How much of the screen a picture fills is one of
  them since 2026-12-29, the clips' (filled at first) apart from a sideways
  video's (whole at first): a picture that is not wide opens whole and is
  never the one that says how the next opens (`opensFilled`, `isWide`).

- **Nothing is added to the screen, and no player changes picture, during a
  swipe**: the clips' stage is one platform view holding three pictures, a
  page's being its number modulo three, the next open on its first frame
  before it is asked for. [TikTok's short videos, a tab swiped as TikTok's is]
- **Who has the sound is one mark for the process** (`SoundOwner`), never a
  flag on a player: a new sitting's player is there before the last one's is
  gone. [TikTok's short videos…]
- **A queue kept for the server drops what the server refuses** (4xx) and
  keeps the rest: one report it would never take held up every one behind it.
  [TikTok's short videos…]
- **A tab is the page its pager rests on** (`restingPage`), never
  `settledPage`: a drag handed on by a chip pager is no scroll of the tabs'
  own, and that one names the nearest page with the finger still down.
  [TikTok's short videos…]
- **What stands over a pager is outside it, once**, and the parent takes the
  drag (`turnsClips`), or a swipe begun on a button turns nothing.
  [The clip takes the whole screen]
- **What is said of a clip changes a frame after its picture** (`withFrameNanos`
  in `ClipsScreen`), and what it will show is read ahead (`AvatarAhead`).
  [The clip takes the whole screen]
- **A platform pane drifts by a number it is given** (`LocalGlassDrift`), never
  by a layer moved over it: the pane is placed by the layout.
  [The clip takes the whole screen]
- **A seek line over a bar takes the drag down to the bar** (`reachBelow`): in
  the gap a thumb turned to another tab. [The clip takes the whole screen]
- **What a page was in the middle of is kept above its players**: a tab off the
  screen is taken down, so where its clip was left is the view model's
  (`leftAt`), and every way of opening it again asks. [A clip goes on from
  where it was left]
- **A narrator is emptied before the clip it speaks over is changed**, and a
  playhead that goes back is a new round: it speaks again.
  [The clip takes the whole screen]
- **The finger left on the glass after a pinch is still the pinch's**: not
  taken, it turned the clip. [Real glass under the clips, countries, and two fingers]
- **A platform pane is composed where it stands at rest, never inside what
  moves it** (`PlatformBarTest`): one that appeared on the last frame of the
  painted bar's way out kept that place, 90pt off the screen. What is painted
  under it fades out, or it is what the glass blurs.
  [Real glass under the clips, countries, and two fingers]
- **Controls are put away by what moves, not by the finger** (`onPostScroll`
  in `ClipChrome`): at the end of a list nothing turns, so nothing comes to
  rest and brings them back.
  [Real glass under the clips, countries, and two fingers]
- **Pause over a clip is a button that is seen**: a tap in the middle of the
  bare picture, with nothing there to say so, was tried for one morning and was
  harder to use. [Pause has its button again, and Japan]
- **Ticks are told to the server one after another** (`ClipListViewModel`), and
  a list read before one was pressed does not undo it.
  [Real glass under the clips, countries, and two fingers]
- **A clip that changes place takes its players with it** (`ClipRelay`): opened
  again there, it showed its first frame and then jumped. The deck it left is
  handed over, not closed, and touches nothing after. [A clip goes to the corner
  without a break]
- **A page of a pager is one node**: its pieces are laid end to end, so the
  second one of the page above lands on the page showing. [A clip goes to the
  corner without a break]
- **A picture's view has its shape before its first frame** (`DeckClip.aspect`):
  told by the player, it was laid out after that frame was drawn, stretched over
  the screen. [A clip on the television goes to the corner, and Like is one press
  away]
- **A pager whose last page is a placeholder has no key**: keyed, it follows
  that page down the list as rows arrive in its place. [TikTok's short
  videos…]

### Television

- **A section is moved to the top from an effect, never from the focus
  callback**: started there, the focus system's own bring-into-view
  cancelled it. Only into sight is the column's; its rows keep the pivot,
  or a card walked back to sits clipped at the row's edge. [The film page
  laid out for a remote]
- **A row entered by position must not put a shared write one press
  away**: the film page's buttons are entered on Play from below, not on
  Mark as watched; a restorer forgets once the row scrolls out of the list.
  [The film page laid out for a remote]
- **A television autoplays until told not to** (`autoplaysUnlessTold`): a
  preference that starts off is a fault again after every fresh install.
  [A television plays on to the next video unless told not to]
- **The focus target sits between the lift and the bloom** (`pressLift` →
  target → `pressBloom`). Inside the scale it reports grown bounds and the list
  scrolls to fit them on every key. [Android TV, built for a remote…]
- **A control floating over a list is a focus trap** — the list is not "below"
  it to the two-dimensional search. On a TV such a control is not drawn
  (the back arrow was not, before the phone dropped it too).
- **The search agent's overlay over the TV player hands focus back to
  it** (`covered`): the player asks focus for its surface only when what
  is showing changes, so the moment's card that held it, gone with the
  overlay, left the remote's keys going nowhere and the controls never
  came up. [The quick line read its sound cues aloud on screen]
- **Every cell of a row is one height**: a row is as tall as its tallest
  visible cell, so a cell that may say more holds the room of the fullest
  one, laid out unseen. Otherwise scrolling sideways moves the shelves
  below. [The television laid out as YouTube's]
- **Every cover hands focus back, the agent's overlay too** (`agentMark`):
  focus left to the search goes to the page's first control, and since
  the header that is its microphone. [The television laid out as
  YouTube's]
- **A page gone back to is where it was left, scroll and focus**: a page
  reached from a page is composed again on the way back, so everything it
  must keep is `rememberSaveable` (kept with its visit by
  `pageStates`), its lists carry a `focusRestorer`, and its own first-focus
  asks only on a first visit. `claimFocus` clears focus unforced first: a
  forced clear runs no exit, and no restorer ever saved. **Checklist for
  every TV page that opens another page:** scroll down, open, Back, and
  read the focused card and the list's place before and after (the loops
  in the changelog entry). [A television page gone back to is where it was
  left]
- **Back from the TV player is one handler**, asking the player's step first
  (`onBackStep`), never a second `BackHandler`.
- **What is covered stays composed and is handed focus back** — the tabs under
  a page, a page under the player — through `FocusMemory`, written in
  `pressLift`. Each cover keeps the `FocusTrail` its `mark()` returned (no shared
  stack: uncovers do not always come back in order), and a restore falls back
  through the controls focused before when the marked one has gone.
  `focusRestorer` alone gives a page its first control. Nothing covered may take
  focus. [The television's second evening…]
- **A page arriving is asked for focus at once, then until it has a control**
  (`claimFocus`, trying the control it names in `LocalPageEntry` first); its
  controls come with its data. Focus is cleared from what it covers only when it
  cannot take it yet: Android answers a clear by putting focus somewhere itself.
  [TikTok's clips on the television]
- **One activity** (`singleTask`): a second one is a second player and a second
  narrator over the same video. The assistant opens it with an ordinary `startActivity`,
  never `startAssistantActivity`, whose task singleTask cannot find: from
  the TV's home the stopped activity took the microphone and the one in
  front showed nothing (`ManifestGuardTest`). [The overlay went missing
  from the TV's home]
- **Everything pivots; a heading asks for itself whole** (`headingItem`): the
  grid's first item, answering focus inside it with its own rectangle, so a
  channel's subscribe and sorts show its avatar. Anything over the cards goes
  in that one item. [The television's third evening…]
- **The shelf the remote is on is at the top and large**
  (`shelfCardWidth(index, current)`), snapped rather than animated. The home
  column's `BringIntoViewSpec` is `OnlyIntoSight`, not the TV's pivot, which
  pulled a top shelf back to the middle on every left or right. The rows keep
  the pivot. [The shelf the remote is on moves to the top…]
- **A row is entered where it was left**, by id, or at its first card —
  only a *move* is redirected; `Enter` (focus handed back) is let through.
- **What must keep its size is measured first.** In a column that can run out
  of room, the part that may shrink is weighted (`fill = false`), so it is
  measured last. An unweighted column cuts short its *last* child, and on the
  TV player that was up next. [Up next is entered where it was left…]
- **A card at work is never `enabled = false`**: disabled, it gives focus away,
  and Back from the player it opens has nowhere on the page to come back to. It
  ignores the press instead (`TvThumbnail`). [TikTok's clips on the television]
- **A focused node that leaves the composition takes focus to the rail.** A
  refresh under the remote keeps the focused card (`keptInPlace`), and
  `scrollToItem` on a lazy state with no layout waits for ever
  (`requestScrollToItem`).
- **A list replaced under focus hands focus to its new first row**: the TV
  search remembers that the list held focus until the keyboard takes it
  back. [The search page's review round]
- **The remote is heard from the start sound, not after it**: started once
  the R1's 0.97 s sound had ended, the remote joining late and the switch
  dropped, the first word went ("mở nhạc sơn tùng" heard as "nhạc sơn
  tùng"). `SpeechEnd` takes nothing in the sound for a voice. [The R1's
  sounds cost the first word, a cast held the TV's videos]
- **A television never waits for a speaker** (`yieldsToSpeaker`): it casts
  nothing, yet the phone's song on the R1 under the same profile left every
  video it opened paused at 0:00. [The R1's sounds cost the first word, a
  cast held the TV's videos]
- **A remote's microphone is read on the TV it is pressed on**: the
  Chromecast hands it to the assistant's session, the Xiaomi TV sends MENU
  and only counts the assistant request when the assistant is not Google's.
  Find out with `getevent -lt` and the `AtvRemote` log lines before writing
  a path for a new TV; adb's injected keys skip accessibility filters, so
  only the real remote proves one. [A Xiaomi TV's remote sends its
  microphone as MENU]
- **A force-stop takes the assistant role and the key filter from an app**, so
  nothing force-stops Mytube on a TV after they are set, a measuring script
  included, or the microphone is set up again and read back as running
  (`dumpsys accessibility`, not the setting). [Every daily action measured on
  the Xiaomi]
- **The remote's microphone belongs to the television's assistant**: no key
  reaches the app and no `SEARCH` intent arrives (measured). An app that
  wants it is the assistant, and hears the remote through `AudioRecord`;
  a lone loud slice after the press is the remote's click, not a voice.
  [The remote's microphone opens the search agent]
- **A voice at the remote is measured by the step between samples, never
  the loudest sample**: the input drifts back from full scale after it
  opens, louder than a voice, and every question not begun within 1.8 s
  was cut off as "not heard". Nothing in the first 600 ms is the question.
  [Every question at the remote was "not heard"]
- **What a held OK opens does not hear the rest of the hold** (`HeldOk.spend`,
  dropped at the app's root, the letting go too): the remote repeats the key, the player took it
  as pause and a menu as a press of its first line. `adb input` cannot hold a
  key; a `uinput` device does. [A video plays on in the television's corner]
- **What a hold can also mean is not done on the way down**: OK over the
  picture paused as it went down, so holding it stopped the video on its way to
  the corner. It pauses on the way up, and only for a press that began there.
  [OK held on the player puts the video in the corner]
- **Words over a picture are white and wholly on the dark band**: grey past
  the band's end read at 1.6 to 1 over a bright scene. [The clock on the
  television's player]
- **A television's card is still under OK** (`PressUnder.Still`): the ring
  says where a press lands, and a button's bloom under a held OK read as the
  card opening. [OK held anywhere, and a card that keeps its size]
- **A window that changes size holds things that do not**: the picture is laid
  out at its last size (VLC draws again at every size it is given) and the
  cover at one size (it asks for its picture again at every width), and only
  the window over them moves. [The lunar date, and the corner in the video's
  shape]
- **Focus handed back is never redirected** (`requestedFocusDirection` is
  `Enter`): only a move into the rail or a row goes to its own choice. [OK held
  anywhere, and a card that keeps its size]
- **A page opened from the player marks what the player was opened over**, not
  the player's own controls, gone with it. [A video plays on in the
  television's corner]
- **A list beside a taller control does not let go on Down**: ending above the
  keyboard's last keys, the TV's search answer sent focus to Search. [A video
  plays on in the television's corner]
- **A key held down turns one clip**, whatever it repeats: every clip run
  through would count as seen and not come again. Between buttons a held arrow
  runs on. [TikTok's clips on the television]
- **A tab that draws no rail takes focus back from it at once** (`TvBareTab`):
  the rail stays composed under it, and it is what Android gives focus to when
  the control under the remote goes. [A clip on the television goes to the
  corner, and Like is one press away]
- **Every pointer gesture has a key, or `focus-guard:` says why not.**
- **A rim must read on a white surface** — white rim, dark hairline inside.
  Nothing grows under focus (2026-12-23, YouTube's TV app measured): a
  4dp ring, and the card stays where it is.
- **Home is mixed only on an act of somebody's**, never by the player
  closing: a fresh order under a person who just came back from a video is
  the shelf they were reading gone. [The television laid out as YouTube's]
- **A topic shelf leads with its own topic**: its own cards and the
  others are mixed apart and dealt three to one. Mixed as one list, a
  profile that watches news more saw "Music and more" open on the news.
  [The television laid out as YouTube's]
- **A TV that got slower is measured against an old build on the same box**
  before the app is blamed: rebuilt with today's versionCode, alternated with
  the release. v0.1.21 was as janky as v0.3.20. [The television, measured
  again: the box is slower, not the app]
- **Measure against YouTube's TV app on the same set**, by the height of a
  capital in a screenshot, before choosing a size.
- **Nothing is painted twice on the TV's GPU**: no window background under the
  shell, a picture's surface is its placeholder. Check with
  `setprop debug.hwui.overdraw show`. [The television, measured on the Chromecast]
- **No gradient shader over a large area on the TV**: a scrim is baked once
  into a 1×256 strip and stretched (`scrim`). Drawn as a gradient, the player's
  two scrims were two thirds of its GPU time. Split CPU, GPU and buffer waits
  with `gfxinfo framestats` before guessing. [The player's scrims were most of
  its frame on the Chromecast]
- **The Chromecast runs the 32-bit libVLC**, and it writes an
  `EXT-X-BYTERANGE` segment's Range header with garbage in its upper 32
  bits: every segment was refused 416 and every video not downloaded spun
  for ever. The server names each range in the segment's URL (server
  v0.1.38). The emulator and the phones are arm64 and never show it: a
  fault on the TV is measured on the TV. [The television played no video
  that was not downloaded]
- **A picture is asked for with both its sides** (`TvThumbnail`): with no
  height, Coil takes the one it already has for too small and decodes it
  again, for every card scrolled back to. [Home scrolls down lighter on a
  weak television, and F1 opens in 2 seconds]
- **One shelf at most is laid out again in a frame**: the shelf reached grows
  a frame after its ring, and the one above it, out of sight, is large
  already (`isLargeShelf`). It holds only where every shelf can come to the
  top. [Home scrolls down lighter on a weak television…]
- **A TV picture is decoded at the widest it is ever drawn**
  (`thumbnailDecodeWidth`: the large shelf card, bloomed), never at its
  first layout: Coil keeps the first size, and a card laid out on a small
  shelf was stretched half again when its shelf became the large one. A
  YouTube row's `hqdefault` (480x360) is asked for as `hq720`, falling back
  to the URL it came as (`sharperYouTubeThumbnail`). [Thumbnails on the
  television were blurry]
- **A video opened from a row is queued with that row**, alone if there is
  no list: the queue is where the player finds the title and picture it
  shows while loading, and an empty one left three black frames until the
  gateway answered. [The television's pages laid out as YouTube's]
- **What a key press shows is composed before the press** — the player's
  controls stay composed, faded to alpha 0, semantics cleared, focus barred.
  Built on the press, it froze the picture for 218ms.
  A clip's buttons and panels too (`Ready`), which stay the last clip's while
  hidden, or the cost goes to the turn. [The clip stood still as its buttons
  came up on the television]

### Updates

- **An update that opens the app again does so only if it was in front** as the
  install began: on a television it would otherwise open over what somebody went
  on to. [The app updates itself]
- **What Android lets an emulator do it may refuse on the television**: the start
  after an update was allowed on both emulators and blocked on the Chromecast.
  [The app updates itself]
- **An install session that was given up answers late**: an answer is read only
  for the session being waited for. [The app updates itself]
- **The release's profile names this app's own code** (`baseline-prof.txt`), or an
  update leaves it interpreted until the night. [The app updates itself]

### Measuring

- **A script that presses OK on the household's television reads what is
  focused first**: one that looked for a word on the screen opened a film in a
  member's history. A broadcast writes none. [A light runs round the corner's
  video while it plays]
- **A reference can have the fault too**: the lunar date matched Apple's
  calendar day for day and both said "0/4" on one of them. Beside the
  comparison, test what must hold by itself. [The lunar date, and the corner
  in the video's shape]
- **A loop that is green for the wrong reason is worse than a red one.** Assert
  the other half of the state too; a signal absent in two situations cannot tell
  them apart. Use a cold trigger (an untouched up-next video) for loading states.
- **Pick the instrument that cannot be wrong about which node it is**: Compose
  semantics / `positionInRoot` probes, a marker colour, the seek bar's pixels.
  For a question about shape, a magnified crop; for text, read the text.
- **Version is part of the measurement**: check which binary is running (gateway
  build time; iOS bundle path changes; `--terminate-existing` on launch).
- **Android**: `adb shell input motionevent` holds a touch; two fingers via
  `sendevent` on `event1` slots with `ABS_MT_PRESSURE` (no `BTN_TOUCH`), mapping
  `(X,Y)→(1080−Y, X)` in landscape; `-gpu host` survives rotation; pause the
  video before diffing presses; screenshot before reading code when a control in
  the tree does not respond (keyboard panels sit outside the app window).
- **Performance on the TV**: `dumpsys gfxinfo <pkg> reset` around a scripted
  run of key presses, and a Perfetto trace (`perfetto -a com.mytube.app gfx
  view input sched …`) read with `trace_processor` in
  `/Volumes/Data2/dev/perfetto-venv`. Mute the Chromecast first.
- **iOS device crash logs**: `xcrun devicectl device info files --domain-type
  systemCrashLogs`, then `device copy from`.
- **macOS is case-insensitive** — `a.png` overwrites `A.png`.
- **`npx tsc --noEmit` does not check the web project; `tsc -b` does.**
