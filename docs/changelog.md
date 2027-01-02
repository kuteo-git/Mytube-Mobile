# Mytube App — Changelog of decisions

> Moved verbatim out of `CLAUDE.md` on 2026-10-03, when the charter passed
> 300k characters and stopped fitting in an agent's context. Every entry is
> dated and stays as written, including the ones later corrected — the
> strikethroughs are part of the record.
>
> **New entries go at the end of this file.** When an entry produces a rule
> that should hold for every future change, add one line for it to
> "Rules learned" in `CLAUDE.md`, pointing back here.

## A channel's playlist on the television is a grid (2026-12-23)

Reported on the Chromecast: a playlist opened from a channel page's
Playlists shelf showed one picture the width of the screen under its title,
and the videos below the screen. `PlaylistVideosScreen` said it was a phone
page "reached only from that tab, which the television does not draw"; the
TV channel page's Playlists shelf (earlier today) made that untrue, and the
phone's column of full-width `VideoCard`s was drawn on the TV. It is now a
`TvGrid` of `TvGridCard`s on a television, its title a `ScreenTitle`, paged
as the grid nears its end, held OK opening Save to playlist. Measured on the
TV emulator: J97's "1st Album TAM THÁI TỬ" opens as three cards a row, the
first focused; Down, OK plays, Back returns to the card. Installed on the
Chromecast.

## The cover goes on the first frame, not on playing (2026-12-23)

Reported on the Chromecast: a video picked from up next while another
played showed the new video's cover, then the old video's picture, still,
for a second or two, then the new video. The same rule left 2-3 s of black
with the sound running when a video resumed.

- **Cause.** `hasPicture` took the cover away once the player was playing
  and not buffering, which on VLC is the clock moving. The clock moves with
  the sound while the decoder still waits for a keyframe. On Android the
  picture's TextureView is kept from video to video, so until the first new
  frame it shows the last video's last frame; on a fresh surface it is black.
  The TV emulator decodes fast enough that the first frame came before the
  clock moved (logged: 17 and 28 frames displayed when the cover went), so
  it never showed the fault.
- **Fix.** The engine says whether it has displayed a frame of the media
  opened last (`CoarseEngine.hasFrame`, `PlaybackState.hasFrame`): libVLC's
  media statistics, `displayedPictures`, asked on Android as the clock moves
  (`getMedia()` retains, so the media is released after reading) and read
  from `VLCMedia.statistics` on iOS. The statistics belong to the media, so a
  new video starts from none. `hasPicture` needs that frame as well as
  playing.
- **Tests.** `WatchRestoredTest` (playing is not a frame) and
  `CoarsePlayerTest.aFrameIsReportedOnlyOnceTheEngineHasDrawnOneOfThisVideo`;
  both red on the old rule, and the latter red when `hasFrame` follows
  `isPlaying`.
- **Measured.** iPhone 16e simulator: the cover went on a resumed video
  (VLCKit reports its frames). Installed on the Chromecast for the
  household to check; not yet measured there by recording.

## The television's pages laid out as YouTube's (2026-12-23)

The second half of the TV redesign, on branch `feat/tv-pages`: the pages
reached from the rail, and the black before a video's cover.

- **Library is three coloured tiles and a shelf per list**: History, Saved,
  Playlists as tiles (`LibraryTile`), then a shelf of each, built by
  `libraryShelves` from `TvLibraryViewModel` (history 20, saved,
  playlists, asked together; one that fails is absent, not the page).
  History is now a route on the TV too (`Route.History`).
- **A channel's page is shelves**: its videos in the chosen sort, then its
  playlists (`channelShelves`), under the header with the banner, the
  subscribe button and the sort chips. The rail stays hidden. The channel's
  description is not shown: the gateway's `/api/channels/{id}` has none, so
  it is server work first.
- **One shelf page for both** (`TvShelfPage`, rows from `TvShelfRow`, which
  Home's `ShelfRow` now uses too): the current shelf large, the rest small,
  each row entered where it was left. Its top margin is outside the list,
  so the list cuts there: inside it, the foot of the shelf above showed
  over the one on top (seen on the emulator).
- **Subscriptions is two columns** (`TvSubscriptions`): the channels on the
  left, the latest videos of the one the remote rests on on the right,
  three across. Asked 300 ms after focus rests (`preview`), each channel
  once a sitting. The test runs eagerly (`UnconfinedTestDispatcher`, as
  `Main.immediate` is): on a queued dispatcher a missing settle stayed
  green, because the next press cancelled the job before it ran.
- **Settings is two columns** (`TvSettings`, from the same `SettingEntry`
  list the phone draws): the lines on the left, what the focused one is
  set to on the right.
- **Both lists are entered at their first line** (`focusRestorer(first)`)
  and scroll only into sight (`OnlyIntoSight`). Entered from the rail,
  the two-dimensional search took the line level with the rail's item
  (Audio), and the pivot pushed Server and Plex off the top.
- **No black before the cover.** Measured by recording the emulator's
  screen: three black frames after OK, with the spinner, before the card's
  picture and title. The picture was not late: the cover was `None`. Home
  opened a card with an empty queue, and the queue is where the player
  finds the row's title and picture, so it waited for the gateway's
  answer. Home, Search, History and Saved now queue the pressed row alone
  (`TvHomeViewModel.openVideo`, `SearchViewModel.open`), which changes
  nothing else: `upNextFrom`, `castQueueOf` and `openAgain` skip the row
  itself. Three runs from Home and one from History: the frame after OK is
  the cover. The card's own small picture, already decoded, is drawn until
  the large one arrives (`cardCacheKey`): `AsyncImage` draws nothing, not
  even its placeholder, before its request starts.
- **Not done**: the player's and the agent's type sizes against YouTube's.
  The emulator refuses YouTube ("not supported on this device") and the
  survey has no picture of YouTube's player, so it waits for a free
  moment on a real TV.

## The television laid out as YouTube's (2026-12-23)

The household asked for the TV to look and behave like YouTube's own TV
app, measured on the Chromecast (1 dp = 2 px at 1920x1080), and for Home
to be mixed afresh when they ask for it.

- **Home is ten shelves, all asked for at once**: Continue watching ·
  Missed · topic A · Channels you watch most · Today's music videos in
  Vietnam · Recommended · topic B · Live · topic C · a Refresh card.
  Measured before choosing to load eagerly: the feed 0.23 s, a topic
  feed 0.1 s, the chart 5 ms (cached), history 38 ms, most-watched 6 ms.
  That removed `ShelfLoad`, `Waiting`, `AsksOnItsOwn`, `ensureLoaded`,
  per-shelf retry, `caughtUp` and the chart ranks. Top MV Việt Nam and Top
  bài hát were dropped at the household's word.
- **Mixed only on an act**: the app opening, Home picked again on the rail,
  the Refresh card (which then goes to Missed's first card). The player
  closing asks Continue watching again and nothing else. A repeat between
  Continue watching and a lower shelf is accepted until the next mix:
  taking a card away under focus sends focus to the rail.
- **The order inside a mixed shelf** (`mixed`): not yet seen first, "seen"
  being among a mixed shelf's first five cards in the last three days
  (`SeenCards`, per profile, on the device, its own port so no fake of
  `PreferencesRepository` changed); then taste, the topics and channels
  of fifteen days of history (`tasteOf`); then a little chance. No video is
  on two shelves; the higher keeps it.
- **Topic shelves** (`topicPicks`, `topicMix`): the three topics watched
  most, made up with random ones; 18 of the topic and 6 of the other liked
  topics, no next page. On the emulator "Âm nhạc và các chủ đề khác"
  opened on news for a profile that watches news more: mixed as one list,
  taste put the other topics first. Now the two are mixed apart and dealt
  three to one (test red first: `nnnmmmmmmmmm`). YouTube's fifteen
  categories are named in Vietnamese in the title, the pairs joined by "&"
  so the title has one "và"; the library's own labels stay as written.
- **Channels you watch most**: the gateway's new
  `GET /api/channels/most-watched?days=&limit=` (30 days, 12, a channel's
  `hasNew` when it published after the last watch). History rows carry
  `lastWatchedAt`, read as `lastWatchedAtMillis` (`epochMillisOf`).
- **History was always 24 rows**: the app sent `limit`, the gateway reads
  `pageSize`. Found reading the handler. The TV asks for 100, and the
  phone's History tab now gets the 60 it asked for.
- **The look**: a fixed header on Home and Films (microphone, a 36dp
  Search pill, the Mytube mark), the shelves cut under it so nothing of the
  shelf above shows; the focused shelf's title about 90dp from the top;
  360dp cards on the focused shelf, 264 on the others; titles 17sp, white
  only when focused. **Focus no longer grows anywhere on the TV**: a 4dp
  ring, `focusScale` deleted. The focused card stays at the row's start
  (`StartAnchored`); the channels row anchors by its circle, since anchored
  by the cell the first name was cut at the edge.
- **The rail**: the profile at the top (opening Profile), Search · Home ·
  Films · Subscriptions · Library · Settings. `Tab` gained Subscriptions and
  Library; `shellTabs(filmsShown, television)` takes no default. Library
  is the history grid under a Playlist and a Saved tile. The filled
  `play.square.stack` read as a bin at 20dp, so Subscriptions is outlined
  in both states.
- **A channel's page on the TV has its banner** (`TvChannelHeader`), 60% of
  the width (60%) beside the name, faded only at its left and foot with baked
  strips. A fade across half of it left a dark smear. The phone still draws
  none.
- **The agent's overlay over the shelves now hands focus back** to the
  card it covered (`FocusMemory`, as the player does). On the Chromecast,
  closing it put focus on the header's microphone: left to the focus
  search, focus goes to the page's first control, which the header made
  the microphone.
- **On the household's Chromecast** (release build, `status=speed`):
  Home navigation p50 20 ms, p90 21 ms, 4.8% janky over 40 key presses
  (v0.3.20 was p50 22 ms); every shelf drawn for Lượm, Live absent with
  nothing live; Refresh mixed and went to Missed; the player closing
  refreshed Continue watching alone; a video and a film played with a
  moving picture; the remote's microphone opened the agent.
- **Two faults the household saw on the Chromecast the same morning**:
  - A banner showed its fill (Thuy Nga's green) above and below its
    picture. Every banner is YouTube's 2560x1440, and only the middle
    1546x423 is made to be seen everywhere; cropped to fill a 510x220 box,
    the box showed 703 of its 1440 rows. Now the box has the middle's shape
    and shows exactly it (`bannerScale`, test red first at 703).
  - Scrolling Channels you watch most pushed every shelf under it down when
    a cell with a two-line name, a count and the new-videos dot came into
    view: a row is as tall as its tallest visible cell, 166 against 228dp.
    Each cell now holds the room of the fullest one, laid out unseen, so
    the height follows the font (`ChannelCircleRenderTest`, red first).
- **The TV player opens on the video's picture** (asked the same morning):
  from the press to the first frame it shows the pressed row's thumbnail
  over the whole screen, dimmed, with the video's name at the foot and a
  white spinner on a dark disc in the middle (`TvLoadingCover`,
  `TvSpinner`). The picture is decoded at the screen's width, and a
  YouTube row is asked for at 1280x720 (`sharperYouTubeThumbnail`).
  `WatchState.Loading` carries the `Cover`: the row from the opened list or
  the rail, or once the video is read, for a video opened by id
  (`WatchCoverTest`, broken on purpose and red). The bare white spinner it
  replaces vanished over a bright frame. Measured on the emulator: about
  0.3 s of black while the picture decodes, then the cover until the
  frame. Installed on the Chromecast and the Xiaomi.
- **Left as they were**: Subscriptions and Settings are still one-column
  lists (two columns need a per-channel video pane and the settings pages
  drawn inline: new data paths, not layout); the player's and the agent's
  type is unchanged.

## A Xiaomi TV's remote sends its microphone as MENU (2026-12-22)

The household's second television, a Xiaomi (MiTV-MOOR2, Android 11,
armeabi-v7a, `ro.config.low_ram=true`, 1.8 GB), got v0.3.21 and its remote's
microphone did nothing in Mytube.

- `cmd role add-role-holder ASSISTANT com.mytube.app` failed: "not qualified
  … missing service and missing activity". A low-RAM device ignores voice
  interaction services; only an activity answering `ACTION_ASSIST` qualifies.
  `MainActivity` now answers it (`ManifestGuardTest`, red first).
- With the role held, Google's remote service logged "Package com.mytube.app
  is not found" (Android 11 package visibility: it queries only
  `FIND_MY_REMOTE`) and "Non-legacy assistant mode is suppressed due to
  missing Google Assistant": each press was only counted. Reading its
  exported provider made Mytube visible, and changed nothing else, so it was
  taken out.
- `getevent -lt` beside the `AtvRemote` lines: each of ten presses was one
  `KEY_MENU` on "Xiaomi RC Keyboard", at the same millisecond as "Assistant
  has been requested". The remote has no menu button. So on a television
  MENU is the microphone (`MainActivity.dispatchKeyEvent`), and from the TV's
  home an accessibility key filter hears it (`RemoteMicrophoneKeys`), which
  `tools/tv-install.sh` switches on for a Xiaomi beside the launcher's own two.
- Measured: the real remote from the TV's home started
  `act=com.mytube.app.LISTEN`; an adb-injected MENU did not (injected keys
  skip accessibility filters). Inside the app MENU opened "Đang nghe…", and
  the remote service bridged the remote's audio (`AudioBridgeX`) as the app
  recorded.
- The trade: Google Assistant no longer answers that remote, because the
  role is Mytube's.

Also measured on that TV the same day: Home navigation p50 15 ms, p90 36 ms
(44% janky by gfxinfo, GPU p90 11 ms); Home's cards 5.5 s after a cold start;
a 4K Dolby Vision HEVC film and 1080p H.264 streams decoded in hardware
(`OMX.MS.HEVC.Decoder`) with picture. The "sound only" reported between
11:48 and 11:53 was not reproduced in a dozen tries; scripted presses and
force-stops from this session ran on the same TV in that window.

## The watch screen is a layer, and dragging it down reveals the tab (2026-08-29)

The server charter says it plainly — *"On phones, the watch screen is a layer
over the previous tab; pulling it down reveals the tab underneath"* — and the
brief for this app named the gesture directly. Measured on the emulator: a drag
of a fifth of the screen springs back with the video still running at 0:19, and
a drag past the threshold lands on Home with that video at the head of Continue
watching, its red bar drawn.

- **Home is composed underneath, not rebuilt afterwards.** A drag reveals what is
  behind it. Restoring the tab only once the layer is gone means the first half
  of the gesture uncovers an empty background and the feed snaps in at the end,
  which reads as a reload rather than a video moving out of the way. So Home and
  Watch are one branch of the route, stacked in a Box.
- ~~**The threshold is a third of the screen, and distance only — no velocity.**
  A flick is the same intent as a slow drag past the line, and reading velocity
  means a quick short flick meant as a scroll can dismiss.~~ **Superseded, and
  corrected on 2026-10-03** — the QA pass measured a collapse at ~100pt and
  read the gap as a fault. The rule changed when the gesture was rebuilt on the
  web app's arithmetic (`SwipeToDismiss.kt`): the picture travels into the bar,
  so the line is **a quarter of the picture's height** (`COMMIT_FRACTION`,
  ~55pt on an iPhone 16e), and a flick past **700 px/s** commits at any
  distance (`COMMIT_VELOCITY`). The scroll-flick risk this bullet refused
  velocity over is answered by *where* the drag may start — on the picture,
  which does not scroll. The file's own comments carry the reasoning.
- **A fraction, not a number of pixels.** A thumb's idea of "most of the way
  down" scales with the phone; 240px is decisive on a small screen and a nudge on
  a tablet.
- **Zero height never dismisses.** `onSizeChanged` has not fired on the first
  frame, and every comparison against a fraction of zero is true — without the
  guard the first pixel of the first drag closes the screen.
- **The drag is read above the content**, which is right while the watch screen
  does not scroll and must be revisited the moment it does: a page with comments
  needs the drag to start only at the top, or scrolling up closes the video.
- **What is still missing is the miniplayer.** Dismissing keeps the sound going,
  deliberately — `release()` lets go of the connection and does not stop the
  service — but with no miniplayer the only way back to the video, or to stop it,
  is the notification. The web app has one; this does not yet.

## The watch screen grew controls, opinions and a rail (2026-08-29)

Measured on the emulator against the running library, one video (`gEWF0LL4IPA`,
2:20):

| | |
|---|---|
| tap the bar at 76% | **109.2s of 140s** |
| drag to 37% | **50.9s** |
| skip buttons | ±10s |
| Save | `pinned: true` on the server |
| Like, pressed twice | `LIKE` then `NONE` |
| progress, unprompted | `watchProgress 0.0749`, `watchPositionSeconds 10` |

- **A readout is not a control, and that was the whole gap.** The bar under the
  picture displayed a position and could not be moved, so the only way to go
  anywhere in a video was to reopen it. It is now over the picture and takes both
  a drag and a tap — **two `pointerInput` modifiers, not one branch**: the
  gestures are recognised separately, and deriving a tap from a drag that never
  passed the slop threshold is how the tap silently stops working.
- **A tap on the picture shows the controls; it does not play or pause.** The
  server charter draws that line for touch, and the reason is that a finger has
  no hover — a phone where tapping the picture pauses is a phone where checking
  how far through you are stops the video. Play/pause is a button.
- **A paused video keeps its controls.** Hiding them leaves a still frame with no
  sign the app is running, and the thing somebody paused for is usually the
  button to start again.
- **The lit state had to be a change of shape.** `surface` and `surfaceHover` are
  `0x212121` and `0x272727` — six units apart, which the design system uses for a
  pointer hovering and which is invisible as a state. Measured: pressing Like set
  the reaction on the server and *looked like nothing had happened*. The thumb
  and the bookmark are now filled when on.
- **The thumb is centred, and it was drawn in the wrong place for a release.**
  The parent `Box` centres its children, so a box occupying the filled fraction
  was centred in the bar rather than starting at its left edge: the thumb sat at
  55% over a video twelve per cent through, with the red fill beside it
  disagreeing. `align(CenterStart)` is load-bearing.
- **Every action is drawn first and sent second, and put back if refused.** These
  are statements about the viewer's own opinion; a control that waits for a round
  trip before lighting up feels broken. Keeping a lit button over a like the
  server rejected would be worse than never lighting it, so a failure reverts.
- **Progress is reported every ten seconds of playback, and once more on the way
  out.** Ten because what it feeds — Continue watching, and the ranker's WATCH
  signal — cannot tell; the report in `onCleared` is the one that matters most,
  because closing the screen is exactly when somebody stops watching.
- **Up next is fetched after the stream, not beside it.** It is a second round
  trip nothing on screen waits for, and running it concurrently would put it in
  front of the one call a viewer is actually waiting on. A rail that fails stays
  empty.
- **The rail is inside the same `LazyColumn` as the details.** Twenty entries is
  twenty thumbnails, and a `Column` would fetch every one before the viewer had
  scrolled to any.
- **Share is not drawn.** It needs a platform share sheet on each side, and §5
  of the server charter forbids a button that does nothing outright.

### `./gradlew check` cannot be green on this machine

`check` includes `linkDebugTestIosSimulatorArm64`, and linking a Kotlin/Native
binary needs **full Xcode** — this machine has only the Command Line Tools, so it
fails with `MissingXcodeException` on `xcrun xcodebuild -version`. This is not a
fault in the code and it is not fixed by a Gradle flag.

The verification command until Xcode is installed is therefore:

```sh
./gradlew jvmTest :composeApp:compileDebugKotlinAndroid :composeApp:compileKotlinIosSimulatorArm64
```

which covers the unit tests, both guards, the Android build and the iOS
*compile*. What it does not cover is iOS linking and `iosSimulatorArm64Test` —
recorded as uncovered rather than quietly dropped, because iOS is where this app
differs most.

## The miniplayer, and two things it uncovered (2026-08-29)

Dragging the watch screen away already left the sound playing, and that was half
a feature: the audio carried on with nothing on screen to say so, and the only
way back to the video — or to stop it — was the notification. So the watch screen
is now **collapsed, not dismissed**.

Measured on the emulator, one 2:20 video: drag down → the bar appears above the
tab bar with the picture still running, `state=PLAYING`; tap the bar → full
screen again; press X → `state=NONE(0)` and the server holds `56s / 0.399`, the
position the playhead was at.

- **`Route.Watch` is gone; a `WatchSession` sits beside the route.** A route is
  somewhere you are, and this is something that keeps playing while you go
  elsewhere. Modelling it as a destination is what made *leaving the screen* and
  *stopping the video* the same act.
- **The picture keeps playing in the bar** — the same `VideoSurface` pointed at
  the same player, because `PlayerView` rebinds on update and the connection
  never drops. A still thumbnail would be cheaper and would show a paused video
  as though it were playing.
- **`stop()` had to become its own thing, separate from `release()`.** That
  separation *is* the miniplayer: release hands back this app's connection while
  the sound carries on, which is what leaving the screen means; stop ends the
  playback, which is what the close button means. Measured before it existed:
  pressing close removed the bar and left the video playing with nothing on
  screen at all — worse than the fault the miniplayer was written to fix.
  - **Disposal must not stop.** Opening another video composes the new ViewModel
    — which loads and plays — *before* the old one's `onDispose` runs, so a stop
    there would kill the video that had just started.
  - On Android, `stop()` alone leaves the item loaded and Media3 keeps the
    session and its notification alive over a player with nothing to play;
    clearing the queue is what ends it. On iOS the equivalent is replacing the
    item with null, or Now Playing keeps showing a closed video.

### `viewModel()` was leaking a player per video

`androidx.lifecycle.viewmodel.compose.viewModel()` stores the instance in the
**activity's** `ViewModelStore`, where it outlives the screen entirely — so every
video opened left another `WatchViewModel` behind, each holding a live connection
to the playback service, and `onCleared` never ran on any of them. The final
progress report lived in `onCleared`, so it never ran either.

The watch screen now uses `remember(videoId)` with a `DisposableEffect` calling
an explicit `close()`. That is only correct because the activity declares
`configChanges` for rotation and is never recreated under it; without that line
in the manifest this would restart the video on every turn of the phone.

### A report that could never succeed, swallowed as though it might

The gateway declares `positionSeconds` as an **int32**. The app sent a Double, so
Go refused the whole body with 400 — and `recordProgress` is deliberately fire
and forget, swallowing failures on the reasoning that a missed report costs a
stale Continue watching entry. That reasoning is right for a network blip and
wrong for a request that can never work: measured, after forty-five seconds of
playback the server still held the position from before the app was opened, and
nothing anywhere said why.

`wholeSeconds` rounds at the edge and refuses negatives — a player reports a
position before it has loaded, and on some that is negative, which is not a place
in a video. It is a named function rather than an expression inside the request
builder so `ProgressBodyTest` can assert it without a network.

## The other three tabs (2026-08-29)

Measured on the emulator against the running library: Subscriptions lists the
household's channels alphabetically with counts (`1.8Tr`, `127N` under the
Vietnamese formatter), History shows what was watched with the red bar the
progress writes now feed, and Settings switches language — which survives a
force-stop and takes the tab bar with it.

- **One frame, three screens.** `tabContentPadding`, `ScreenTitle`, `EmptyState`
  and `TabScaffold` exist because the same arithmetic was about to be written a
  fourth time. Both bars float over the content, so every list starts below one
  and ends above the other, and the top bar is 56dp *plus* the status bar — the
  server charter records the web app learning four separate times that this
  number belongs in exactly one place.
- **Subscriptions lists channels, not their uploads.** New uploads from followed
  channels already have a fixed share of Home (`slotFreshSubscribed`), so
  repeating them here would be a second feed with the same contents and nothing
  to tell the two apart. This tab is for *reaching a channel*.
  - Sorted by name **here**, not asked for in that order: a list somebody scans
    for one channel wants one predictable order, and sorting on the server would
    change that endpoint for every other reader.
  - **A subscriber count is drawn only when there is one.** A row reading "0
    subscribers" states a fact nobody measured, and most rows here have none —
    a flat listing does not carry it.
  - **Pressing a row does nothing yet.** The channel screen is not built, and a
    row that navigates nowhere is the honest state until it is. The list is
    already the answer to "who do I follow", which is most of what the tab is
    for.
- **An empty tab says two things, not one.** A bare "nothing here" reads as a
  fault; the second line says what would put something here.
- **Settings is deliberately four rows.** Storage, Activity, the feed mix, the
  ranking constants, the proxy, narration and speech are screens for *fixing the
  server*, and people fix a server sitting in front of a computer. What is left
  is what belongs to this device: where its library is, and what language it
  reads in.
  - **The server row shows the address, not "Configured".** Somebody opening it
    is checking *which* machine, usually because it stopped answering.
  - **Each language is named in its own words, always.** Somebody who pressed the
    wrong row is looking at an interface they cannot read, and "English" written
    in English is the way back out.
  - **The selected row is a filled dot.** The same lesson the Like button cost:
    a background cannot carry a state when the two surface tokens are six units
    apart.
- **Empty means "follow the device", and it stays empty.** Resolving the language
  on first launch and writing it back would freeze a phone into whatever it
  happened to be set to that day. Nothing is drawn until the stored value has
  been read, so English never flashes at somebody who chose Vietnamese.
- **The miniplayer crosses tabs**, which is the whole point of holding the
  session above the routes. Measured: collapse on Home, switch to Subscriptions,
  `state=PLAYING` and the bar still on the tab bar.

## Search and the channel page (2026-08-29)

- **The top bar's search box was never a field.** It is a button shaped like one,
  and the search screen's real field lands exactly where it was — so the two
  never appear together and there is no inert box behind the one being typed
  into.
- **Typing is debounced by 300ms, and the pending job is cancelled.** A search is
  a full-text query *and* a recorded behaviour signal — the gateway records one
  per request — so typing "nothing phone" without this is thirteen queries and
  thirteen signals for one intent, and recsys would be learning every prefix of
  what somebody typed. Cancelling matters as much as the delay: without it the
  wait postpones each request without reducing how many are made.
  - The screen blanks only on the *first* search. Replacing results with a
    spinner on every keystroke makes a list that is mostly still correct flicker
    away while somebody refines a word.
  - `Idle` is its own state, not an empty result. Nobody has asked anything yet.
- ~~**There is no "On YouTube" half.** The web app splits its results, but the
  gateway has one search route and it answers from the catalogue only.~~
  **Wrong, and corrected on 2026-09-01** — `GET /api/discover` exists and the web
  app has always called it. See "Search reaches YouTube again" below.
- **The channel page's uploads come from YouTube, not the catalogue** — the
  gateway asks upstream because a scan only brings in the newest few dozen, so a
  page served from the catalogue would cap a channel at that number with nothing
  to say why. The consequences are visible in the DTO: an absolute
  `thumbnailUrl`, no channel per row, no user state.
  - So `imageModel` decides per image whether a path is inside the library or an
    address upstream. Deciding it in one function means a card does not have to
    know which kind of list it is in.
  - The channel is passed *into* the mapper because the endpoint sends one
    channel for the whole page, not one per row.
  - **The sort labels are not translated.** They arrive as "Latest", "Popular",
    "Oldest" in whatever language upstream answered in, each with an opaque token
    beside it; translating one would mean guessing which of the three it is, and
    being wrong the day a fourth appears.
  - **No banner**, though the gateway sends a `bannerPath`. It is 200dp of
    decoration above the one thing the screen is for, and on a phone it pushes
    the first video off the fold.
- **The channel page carries its own back arrow, drawn over every state.** It has
  no top bar and no tab bar, so without one a channel that would not load is a
  dead end — and Android's system back leaves the app entirely, while iOS has no
  system back at all. The way out has to be on the screen.
- **The miniplayer moved above the routes.** It now shows on Home, Search and the
  channel page, and deliberately not on the setup screen: somebody typing an
  address is fixing the connection this video came through, and a bar playing
  over that form is in the way of the one thing that screen is for.

## The iOS half exists in Kotlin and has nowhere to run (2026-08-29)

Everything on the Kotlin side is written and compiles for
`iosSimulatorArm64`: the player, the audio session, the lock-screen entry, the
settings store, the language, and `MainViewController` — the counterpart of
`MainActivity`, building the same container and handing it to the same `App`.
The Swift entry point and `Info.plist` are in `iosApp/iosApp/`.

**What is missing is the Xcode project, and it cannot be written here.** This
machine has the Command Line Tools and not Xcode, so there is no `.xcodeproj`,
nothing has ever run on a simulator or a device, and `linkDebugTestIosSimulator`
fails on `xcrun xcodebuild -version`. A hand-written `project.pbxproj` was
considered and refused: it could not be opened or built here, so it would be a
file claiming to work with nothing behind the claim.

None of the iOS behaviour below is measured. It is written to the platform's
documented contract and marked untested, which is not the same as working.

- **Background audio needs two things and either alone is silence**:
  `AVAudioSessionCategoryPlayback`, set when a player is built, and
  `UIBackgroundModes: audio` in the Info.plist. The category is set at player
  construction rather than at launch because it is global to the process, and
  claiming playback while nothing plays takes audio focus from whatever else the
  phone is doing.
- **The lock screen is two APIs, not one.** `MPNowPlayingInfoCenter` carries the
  text and the scrubber; `MPRemoteCommandCenter` carries the buttons. Setting
  only the first gives a lock screen that reads correctly and whose play button
  does nothing. This is the counterpart of Android's `MediaMetadata`, and it
  exists because that side measured what its absence looks like: a notification
  reading "Mytube is running".
  - **`togglePlayPause` is registered beside play and pause**, because headphone
    buttons and car stereos send toggle rather than either — a lock screen that
    works while a steering wheel does not is worse than neither.
  - **The artwork is deliberately not fetched.** `MPMediaItemPropertyArtwork`
    takes a `UIImage`, so showing one means downloading and decoding here, on a
    URL that is on the house wifi and unreachable the moment the phone leaves it.
    A lock screen with a title and no picture is complete.
  - **`release()` does not clear it and `stop()` does** — the same split as
    Android's, for the same reason: releasing hands back this app's hold while
    the sound carries on, and a lock screen that empties while audio plays is the
    miniplayer fault in reverse.
- **`NSAllowsLocalNetworking`, not `NSAllowsArbitraryLoads`.** The gateway has no
  TLS and the charter leaves media URLs unprotected because the LAN is trusted;
  the narrow key permits cleartext to local addresses and refuses it to the
  internet. `NSLocalNetworkUsageDescription` is required too — without it iOS 14+
  refuses the network with no error a person could act on.
- **Portrait only, matching Android.** The activity there declares
  `configChanges` for rotation, which is what makes holding the watch ViewModel
  in `remember` correct; letting iOS rotate would be the two platforms behaving
  differently in the one place that costs a restarted video.

### To finish it, on a machine with Xcode

1. Create an iOS App target named `iosApp` in `iosApp/`, using the `Info.plist`,
   `iOSApp.swift` and `ContentView.swift` already there.
2. Add the `composeApp` framework to it (`./gradlew :composeApp:embedAndSignAppleFrameworkForXcode` as a build phase, the standard KMP setup).
3. Then, and only then, the claims above become measurable — and the ones that
   matter are the charter's: play, lock the screen, and confirm the sound
   continues and the lock-screen controls work; take a call mid-video, hang up,
   and confirm it resumes.

## Narration on the client (2026-08-29)

The server does the reading, translating, synthesising and fitting; this app asks
for a pass, polls it, and plays the clips over the video. Measured on the
emulator against the running library: pressing the button started a pass the
server logged, and the label read **"Đang chuẩn bị 121/160"** — resumed from
what an earlier run had already written to disk rather than repeated.

- **`narrate(clips)` is on `VideoPlayer`, not a second port.** Only the player
  knows where the playhead is and only the player can turn the video down. A
  separate `Narrator` port would need both, so the seam would exist to be
  threaded through rather than to separate anything.
  - An **empty list switches narration off**, deliberately the same call:
    "narrate nothing" and "stop narrating" are one state, and two methods for it
    would be two states that can disagree.
  - The list is **replaced, not appended to**. The server's pass grows while it
    runs, so this is called with a longer list every few seconds.
- **The Android narrator polls rather than schedules.** A timer per clip has to
  be cancelled and rebuilt on every seek, every pause and every list update. Four
  checks a second against the playhead cannot drift, needs no special case for a
  seek, and picks up a clip appended a moment ago on the next tick.
- **Switching narration off does not stop the server's pass.** It is writing
  translations and audio to disk that the next viewing will use; abandoning it
  halfway means paying for the same lines twice.
- **The clips are handed over on every poll, not at the end.** A pass takes
  minutes and the first lines are ready in seconds.
- **The button is first in the action row**, against the convention that puts
  Like first. Its label grows to carry the pass's progress, and in fourth place
  that label ran off the edge of the phone — "Đang chuẩn bị" with the numbers cut
  off. A row that scrolls is not an excuse for hiding the one control the screen
  is for.
- **iOS returns `Unit` and says so.** The equivalent is a second `AVPlayer` in
  the same audio session and it is straightforward — and there is no Xcode
  project here, so nothing on that platform has ever played a sound. Writing it
  untested and calling it done would put the app's whole reason for existing
  behind an unmeasured claim.

**The ducking has not been heard.** The emulator runs with `-no-audio`, so what
is measured is the arithmetic (`levelsFor`, `clipAt`, with tests) and the fact
that clips are fetched and started. Whether the voice sits right against the
video is a question for a real phone, and it is the thing most likely to need a
number changed.

## Four bugs the phone found (2026-08-29)

Narration was confirmed audible on a real device; these came back with it. All
four were the same shape — something drawn that was not wired, or wired in a way
that removed it.

### A live broadcast said YouTube had refused it

`live` was parsed in the DTO and **never read** in `toDomain`, so a broadcast
fell through to `NothingPlayable`, which the watch screen turned into "YouTube
will not hand this over / no_tier". That is a lie in the worst direction: it
names an upstream refusal for a video upstream is serving perfectly well, and it
offers no retry.

Measured after the fix, on a real broadcast through this server: it plays,
`state=PLAYING`.

- **Live is checked before HLS.** The server never sends both — a broadcast
  answers with the live tier alone, because offering `hls` beside it would have
  the player climb toward a playlist built from adaptive tracks the broadcast
  does not publish. The order is belt and braces and it is the honest one.
- **No `?max=` on a live URL.** That parameter is read where the *ordinary*
  master playlist is written; the live master comes from a different route that
  has never seen it, and the charter's measurement of a live ladder is 144p–720p
  — already under a phone's ceiling.
- **A broadcast has nothing to resume to and nothing to report.** Its zero is an
  hour ago and its end is now, so it opens at the live edge; and its "fraction
  watched" is a position inside a sliding window, which would put a nonsense
  figure in Continue watching.
- **The bar is replaced by a red dot and the word LIVE.** The server charter
  records what drawing one anyway looks like: `position / duration` on a stream
  26 minutes into a live video is **155,700%** — solid red from the first second,
  reading "25:57 / 0:00" beside it.

### `indicator = {}` does not move an indicator, it removes one

All three pull-to-refresh screens passed it, with a comment saying the default
"would land under the floating top bar". The gesture worked and refreshed the
list, and **nothing on screen ever said so** — which reads as a pull that did
nothing, so people pull again. `TabRefreshIndicator` offsets it by the same
arithmetic as `tabContentPadding`.

### The overflow menu was a dead button

Drawn on every card and wired to nothing, which is the one thing §5 of the server
charter forbids outright. It now opens **Lưu · Không quan tâm**, both real
endpoints; measured, "not interested" removes the row and the feed goes on.

- **Null callbacks draw no button at all.** A card in a list of upstream results,
  where neither action means anything, has no dot rather than a dead one — the
  channel page and the up-next rail are that case.
- **History gets Save and not "not interested".** It is a record of what was
  watched, and telling the ranker off from a list of things somebody chose to
  watch is the wrong signal in the wrong place.
- **A removed row is not put back if the request fails.** It is gone from the
  viewer's page either way, and returning it a second later is the more confusing
  outcome; the next feed load is where the truth shows.

### Fullscreen did not exist

`ApplyFullscreen` is `expect/actual` — the case that rule is for, since there is
no object with methods, only a call into the platform's window. Measured: the
emulator reports `cur=2400x1080` and the screenshot comes back landscape with no
system bars.

- **It takes the state, not an event.** An event has nothing to undo, and a
  screen disposed while fullscreen would leave the phone sideways with no bars.
- **`LocalContext` is not the Activity** — Compose wraps it, sometimes several
  times. Unwrapping and returning null on failure means a preview, which has no
  Activity at all, draws instead of crashing.
- **In fullscreen the back arrow leaves fullscreen, not the video.** Somebody who
  filled the screen wants out of *that* first.
- iOS is a no-op that says so: rotation there is a property of the view
  controller and of the Info.plist, and neither can be run without Xcode.

## Compared with the web, screen by screen (2026-08-29)

Screenshots of the web app on a phone were the first real reference this project
has had. Reading them beside the app found more than the four bugs before it, and
almost all of it was the same failure: **the app was built from the design
tokens, and the tokens describe pieces rather than screens.** A card's radius was
right; the order and shape of the things around it were guesses.

The lesson is recorded rather than the corrections alone: for anything the web
app already does, read `web/src/features/watch/ui/*.tsx` and copy the structure.
Guessing at it produced eight differences on one screen.

### The control bar

It was a centre play button flanked by two ±10s circles — the shape a phone's
*system* player uses. The web app's is a thin progress line with **one row under
it**: play, next, the clock on the left; audio, settings, fullscreen on the
right. The old arrangement put the three most-pressed controls over the middle of
the picture, which is exactly where somebody is looking.

The "next video" slot holds forward-ten-seconds here. Next needs a queue this
app has not got, and a button that does something beats one that matches a
layout and does nothing.

### The menus belong on the player

The gear now opens a panel **under the picture**, so the video keeps running
above whatever is being changed — a sheet over the video would have somebody
changing the narration setting while looking at a grey rectangle.

Narration moved into it from the action row. As a pill its label had to carry the
pass's progress, and a label that grows in a row that scrolls is a label that
runs off the edge of the phone — measured: "Đang chuẩn bị" with the numbers cut
off. In the panel it is a switch with a progress bar, which can say *how far*.

**Subtitles and Autoplay are in the web's panel and deliberately not in this
one**: this app renders no subtitle track and holds no queue, so either row would
be a dead button. The equaliser is phase 2 and its button is not drawn.

### Icons

Three were wrong and each was wrong in the same way — a shape that reads as
something else. Subscriptions was a **stack of cards**, which is a playlist;
Settings was a **sun**, which is brightness; the mark was a bare red rectangle,
which reads as an image that failed to load. They are now two people, a cog, and
a rectangle with a play triangle in it. The search field gained the magnifier
segment that makes it read as a search box.

### The chip row is pinned

It was the first item in the feed's list, which is how a phone usually does a
header. The chips are the feed's *filter*, and a filter that scrolls away means
changing your mind costs a journey back to the top.

### The watch screen's order

Title → channel with subscriber count → actions → description box → comments →
up next, which is the web's order and was not this app's.

- **Like and dislike are one pill with a divider**, and the like carries its
  count. Two separate pills read as two unrelated opinions rather than one
  control with two directions — which is what they are, since pressing either
  clears the other.
- **Share exists**, through a platform share sheet, and shares the **YouTube**
  link: a LAN address only works inside this house.
- **The channel row has a subscriber line.** Without it the row is a name and a
  button, and the button is the only thing with any weight — so the eye goes to
  Subscribe rather than to whose channel this is.
- **The description box** clamps to two lines and opens on a press anywhere in
  it. The description is the one block whose length is out of the app's hands.

### Up next was a second feed

Full-width cards, in the shape the feed uses. The web's rail is a header naming
what plays next, two chips (**All / From <channel>**), and **horizontal** rows —
a 168dp thumbnail with the text beside it. The card shape is the difference that
matters: full-width cards fill the screen, so reaching the third suggestion is a
journey, and the rail competes with the video instead of sitting beside it.

The channel filter is **sent to the server**, not applied here: the endpoint
answers with a different *ranking* for a channel, not a subset of the unfiltered
one, so filtering locally would show the wrong videos in the wrong order and only
look right.

### Comments were missing entirely

Now read-only, with replies nested one level — YouTube nests no deeper. The
catalogue holds none for a video nobody has opened, so an empty section triggers
the import once and says *"checking"* meanwhile: "none yet" and "still asking"
are different answers, and saying the first while the second is true is the fault
this section is most likely to show.

**There is no "Add a comment" field**, and that is a decision rather than an
omission. The gateway accepts a post and writes it into *this household's own
catalogue* — it never reaches YouTube. Beside a keyboard on the web that is
defensible; under two thousand real YouTube comments on a phone it reads as a
reply to them, and it would be a reply nobody outside this house will ever see.

Commenters get a coloured initial rather than an image: the gateway sends an
empty `avatarPath` for every one of them, so `AsyncImage` would be a request per
comment for a 404 and a grid of grey circles.

## Subtitles, next, and resuming (2026-08-30)

Three things that were stand-ins. A stand-in named in a comment is still a debt.

### Subtitles

Side-loaded, not from the manifest: the captions live beside the video as `.vtt`
files and the HLS ladder the server writes carries no text tracks at all. Every
track is attached at **load**, because both platforms bind text to the *media
item* — adding one later means a new item and a restarted video — and choosing
one afterwards is a track selection, which costs no buffering.

- **Language and disabled-flag move together.** Setting only the language leaves
  the type disabled if it was off; disabling only the type leaves a language
  selected that nothing shows. Either alone makes the menu and the picture
  disagree.
- **No `SELECTION_FLAG_DEFAULT`.** A track marked default appears the moment the
  video opens, and subtitles nobody asked for is the wrong way round.
- **The row is absent when a video has no tracks**, rather than showing a
  Subtitles control whose every option is the state it is already in.
- **The chip says `VI (auto)`, not `VI-X-MT (auto)`.** The machine track is
  tagged `vi-x-mt` so nothing confuses it with a human Vietnamese track on disk
  — that is a *storage* distinction, and printing it raw put the subtag in a
  control two words wide.

Measured on the emulator: EN and VI (auto) offered, EN selected, captions drawn
over the picture.

### Next

The control bar's second button was forward-ten-seconds standing in for "next
video". It is now the first row of the rail below it, so the button and the list
always name the same thing, and it is **absent when the rail is empty** rather
than drawn dead.

### Resuming, and two faults under it

The position was computed as `durationSeconds × watchedFraction`. That looks
equivalent to the server's own `watchPositionSeconds` and is not: a video whose
duration the catalogue never learned — every video that arrived through a flat
listing — has `durationSeconds` 0, so the product is 0 and the video silently
restarts every time. It reads the server's number now.

Then two more, both found by measuring rather than reading:

- **A seek between `setMediaItem` and `prepare` is dropped.** Before prepare the
  controller's timeline is empty, so there is no window to seek within. A video
  left at 18 seconds of 74 opened at zero, every time, while the server held the
  right number all along. The start position goes *into* `setMediaItem`.
- **`startAtBeginning` had a default and the one call site did not pass it.** The
  compiler said nothing, and pressing next resumed the following video twelve
  minutes in — the precise behaviour the flag exists to prevent. The default is
  gone: it bought one short call site and paid for it with a fault nothing can
  catch.

Measured after: a video stored at 18s reopens and is at 26s ten seconds later;
pressing next on a video stored at 60s starts it at zero.

## Six more from the phone, and the player changes shape again (2026-08-30)

### The control bar is YouTube's, not the web app's

Asked for by name, with a screenshot. The previous version copied the *web* app's
single bottom bar — right for a page, cramped on a phone, where six controls
shared one row with the clock between them. It is now: chevron-down and gear at
the top, three transport controls on translucent discs in the middle, the clock
as a pill bottom-left, fullscreen opposite, and the progress line along the very
bottom edge.

- **The discs are load-bearing.** Over a moving picture a bare glyph disappears
  against whatever is behind it, and the middle of the frame is the one place
  that cannot be relied on to be dark.
- **A chevron, not a back arrow.** It collapses the video to the miniplayer
  rather than closing it; an arrow promises the opposite.
- **Previous and next are drawn faint when there is nowhere to go**, not removed
  — so the play button does not move under a thumb already reaching for it.
- **No cast button.** There is nothing to cast to: the library is reached over
  the house wifi by IP, and a Cast receiver is a second server this project does
  not have.
- **The trail lives in the app, not the ViewModel.** "Previous" is a fact about
  the *sitting*, and a ViewModel rebuilt for every video cannot remember what
  came before it. Not persisted either: offering to go back to something watched
  last week is not what the button says.

### The settings panel is a bottom sheet

It was anchored under the picture, which pushed the whole page down as it opened
— the title and channel row moved under a thumb already reaching for them. A
sheet rises over the page and leaves it where it was, and on a phone the bottom
is where a hand is. **No scrim**: the default dims the whole window, which would
grey out the video these settings are about.

Autoplay is real now, and fires from the ViewModel only when it is on *and* there
is somewhere to go — so the caller has no condition to re-check and the two
cannot disagree about when a video ends. "Finished" is `isPlaying` going false
with the playhead at the duration; there is no separate event on the port and
adding one would be a second way to say the same thing.

### Four things that were missing

- **The Continue watching rail had no overflow menu.** A card that looks like the
  others and has one fewer control is one somebody presses twice before deciding
  it is broken. The menu moved into `VideoCardMenu` so both cards draw the same
  one.
- **Save had nowhere to lead.** There was a Save action in every menu and no page
  showing the result — the same defect as a dead button, one step removed: the
  press did something real and nothing in the app could show it. `/api/pinned` is
  that page.
- **The channel avatar did nothing.** It is the one part of a card that *is* the
  channel; pressing it and getting the video is what people describe as "the
  avatar does nothing", because something did happen and it was not what they
  aimed at. On the watch screen the name is a target too — 40dp is small for the
  only thing on that row which is not a button.
- **Loading was a spinner.** A spinner in the middle of an empty screen says
  "wait"; the skeleton says *what* is coming, and the page then fills in rather
  than appearing. It pulses rather than sweeping a gradient: a sweep is a second
  animation to keep at 60fps on a television, and a fade between two greys says
  the same thing for one alpha.

### The feed mix

Three sliders, read from and written to the server — it is **one setting for the
household**, so a phone changing it changes everybody's Home. The fixed share is
read from the server rather than assumed: the web app carried its own copy once
and spent a release quoting a stale figure after a new fixed share took ten per
cent of the page.

**The other two shares are rescaled rather than each slider clamped.** Clamping
each to "100 minus the other two" makes the last few percent unreachable, and a
slider that stops before its end is one people push at. `rebalance` is pure and
tested, because the edges are where it goes wrong: moving one to 100 leaves
nothing to rescale, and three integers rounding to a total of 100 does not come
out even.

## The feed stopped at 48, and the chips jumped left (2026-08-30)

### `remember` with no key froze the end of the list

`atEnd` was computed inside `remember { derivedStateOf { … state.videos.lastIndex … } }`.
`derivedStateOf` re-reads *snapshot* state on every frame; `state.videos` is a
plain captured value, and a keyless `remember` captures the **first** one. So the
comparison was against the first page's size for ever.

What that looks like: `atEnd` goes true near the bottom of page one, loads page
two — and then can never go false again, because the visible index only grows.
`snapshotFlow` emits on *change*, so it never fires again. The feed stopped at 48
videos with nothing anywhere saying so.

Everything now comes from `layoutInfo`, including `totalItemsCount`, which is
snapshot state and grows with the list. There is no captured value left to go
stale. Measured: 28 swipes and still in fresh content.

### A topic switch destroyed the chip row

Pressing a chip set the state to `Loading`, which unmounts the composable holding
the chip row — so the row was rebuilt with its scroll at zero. Scroll right,
press "Science & Technology", and the row jumped back to "All" with the chip just
pressed off the screen.

`Ready` gained `switching`. The state stays `Ready` through a topic change: the
chips keep their scroll, and the skeleton is drawn **only where the videos will
go**. Measured: the row does not move and the selected chip stays in place.

`loadMore` refuses while switching — the first page of the new topic is already
in flight, and a second request would append it to itself.

## Icon's tint repaints every path (2026-08-30)

The CC button's "on" state was a filled white box with the letters knocked out in
black. `Icon` applies a **tint**, which replaces the colour of every path in the
vector — so the black letters turned white with the box and the button became a
solid white square.

The state is an underline now, and the glyph never changes. The rule is general
and worth keeping: **anything two-toned inside an `Icon` has this fault waiting
in it.** A two-colour glyph has to go through `Image`, or be expressed as
something beside the icon rather than inside it.

## Three preferences that were forgotten every video

Subtitles, narration and autoplay lived in the watch ViewModel, which is rebuilt
for every video — so all three reset on the next one.

They are per **device**, in a port of their own. The reasoning is the charter's
own for the equaliser: a phone in a pocket and a television in a room want
different answers, and none of this is a statement about taste the ranker should
hear. `ServerRepository` answers "where is the library and who is asking" —
questions settled before any request can be made — and folding these in would
leave that name true of half its members.

- **A remembered subtitle language is a language, not "the first track".**
  Remembering EN and being handed VI on the next video because that is what it
  carries is not what was asked for. A video without the remembered language
  opens with subtitles off, which is the honest answer to "show me English" when
  there is none — and the CC button is not drawn at all, because there is nothing
  to toggle.
- **Remembering narration on is the one preference with a cost**, and it is worth
  saying: opening any video then starts a server pass — translation and speech
  for every line. That is what somebody who turned it on asked for.
- **The switch and the pass are separate calls.** `toggleNarration` records what
  somebody wants; `startNarration` does the work. Folded together, the remembered
  case would have had to flip a boolean it already knew the value of just to
  reach the code that starts the pass.
- **A broadcast is never narrated on open.** ~~The pass reads a caption file, and
  one that is still being spoken has none.~~ **Wrong, and corrected on
  2026-09-03** — measured against YouTube while three streams were on air:
  Al Jazeera English carries an `en` automatic track, Sky News carries none, and
  a 24/7 music stream would not give up its metadata at all. Some broadcasts do
  have captions.

  The behaviour is unchanged and the reason is different: **a broadcast has no
  end**, which is what the pass is built on. See "A live broadcast has captions
  and no end" below.

## "Watched" belongs on the Continue watching rail

It is the only list in the app whose whole membership rule is *not finished*, so
it is the one place a way out of it belongs. Recorded as fully watched rather
than only hidden: the ranker already drops anything past 95% from Home, so
telling it the truth is what makes the press outlive the app it was made in — the
local removal only covers the seconds until the feed is next fetched.

## A white status bar, and back finally means something (2026-08-30)

### The strip above the app is white

Measured before changing anything: the status bar, the top bar and the page were
all `#0F0F0F` — identical, no seam, nothing broken. So this was a preference, not
a fault, and it was asked for by name.

**It is two settings, not one.** The app paints the strip (`Tokens.statusBar`),
and `MainActivity` tells the system to draw its clock, battery and signal in
*dark* ink — `SystemBarStyle.light` means a light background. Painting the strip
alone leaves white glyphs on white. They must move together, and the token's
comment says so where somebody would change it.

### The system back gesture was never handled

Pressing back anywhere left the app. It is now **one handler in `App`**, and one
is the point: back is a question about the whole navigation state, and every
screen knows only its own part — the watch layer sits over a tab, the tab sits
inside a route. A handler on any of them would guess about the others.

Ordered outwards from the most recently opened thing: an expanded video collapses
to the miniplayer, then a screen returns to Home, then a tab returns to the first
one. After that the handler is **disabled** rather than doing nothing, so the
system closes the app as every other app does.

- **Every condition that enables it must have a branch.** It did not, for one
  build: a *collapsed* video counted as backable with nothing to do, so back was
  swallowed and the app could not be left. Measured — three presses, still on
  screen.
- **A collapsed video is deliberately not backable.** The miniplayer survives
  changing tabs and is closed by its own X; back closing it too would make the
  one control that means "stop" ambiguous.
- `ui-backhandler` is a separate artifact. It was already in the Gradle cache —
  something resolves it transitively — and is not on the classpath until asked
  for by name. Worth using rather than Android's: what "back" means is the same
  on both platforms, and `expect/actual` there would be a seam with nothing
  different on either side of it.

### Saved had no way out

Reached from Settings, with no tab bar of its own. Same back arrow as the channel
page, drawn over every state — a shelf that would not load was otherwise a dead
end, and iOS has no system back at all.

## The card takes YouTube's shape, and the white strip moves to one place (2026-08-30)

### The feed card

The reference for Home and History changed from the web app to the **YouTube
app**, with screenshots. Measured off them (iPhone, 1170px wide) rather than
eyeballed:

| | web card (before) | YouTube app (now) |
|---|---|---|
| thumbnail | 12dp radius, side margin | **edge to edge, square** |
| meta | two grey lines | **one**: `channel · views · age` |
| pressed | ripple over the card | `#272727` on the **meta row only**, full width |

- **Edge to edge is what makes a feed read as a column of pictures** rather than
  a list of tiles. Measured: the thumbnail reaches x=0 and x=1169.
- **One meta line, because two is four lines of text per card** under a two-line
  title, and on a narrow screen that turns the column of pictures into a wall of
  writing.
- **The pressed fill is on the row, not the card.** Measured by diffing the two
  screenshots: `#0F0F0F` → `#272727` across the whole meta band, with the
  thumbnail unchanged. A ripple over a photograph is invisible anyway.
- The bottom padding moved *inside* the meta row, because the fill has to reach
  the bottom of it — space between cards would leave a gap the highlight stops
  short of.

### One place paints the status bar

Painting it per screen was wrong twice in one sitting.

- **Three screens painted it and three did not.** Channel, Saved and Setup only
  *reserved* the height. That was invisible until the system glyphs were told to
  draw dark, and then the clock vanished on exactly those three — measured,
  `#0F0F0F` under dark ink.
- **Then it was painted at the root, above the watch overlay** — and the watch
  layer draws over the tabs with its own background, so the clock went
  dark-on-dark again the moment a video was open. It is now the **last child of
  the root Box**.

Sized from `WindowInsets.statusBars`, which is zero while the bar is hidden, so
fullscreen gets no white band without a condition saying so.

### The status bar names a background, and the root Box was drawn twice (2026-08-30)

Two faults shipped in one build, both from one line-based edit that removed the
white status-bar strip.

- **`SystemBarStyle.light`/`dark` describe the strip behind the glyphs, not the
  glyphs.** `light` was correct while that strip was white; with it gone the bar
  is transparent over `Tokens.bg` (#0F0F0F), where the dark ink `light` asks for
  is invisible. `dark` is what gives white ones. The two settings were always one
  decision and had to move together — only one of them moved.
- **A duplicated root `Box` swallowed every touch.** The deletion left the whole
  route `when` standing twice, the first copy trailed by a stray `when` that
  mutated `route`, `tab` and `watching` *during composition*. Nothing looked
  wrong: the second Box drew the same screens over the first. But a full-screen
  Box takes the touches that land on it, so the tab bar and the miniplayer were
  both dead while the pixels were correct. **A UI fault with no visual symptom is
  the argument against line-number edits** — the compiler was happy, the tests
  were green, and the only way to find it was to tap.

### iOS builds, and has never run (2026-08-30)

`iosApp/iosApp.xcodeproj` is hand-written rather than generated: the three Swift
files it wraps were already correct, and the KMP wizard would have replaced them.

- Measured: `xcodebuild -sdk iphonesimulator26.5` → **BUILD SUCCEEDED**,
  `Mytube.app` at 74 MB with 952 Kotlin symbols in the binary.
- **The framework is static**, so there is no `Frameworks/` directory and the
  74 MB is the executable. An empty embed step is the expected shape here.
- **The Kotlin build phase sources `env.sh`.** The toolchain is on the external
  volume and Xcode inherits no `JAVA_HOME` from the Finder, so without it the UI
  build fails where the terminal build succeeds — a difference that reads as a
  broken project.
- **No iOS runtime is installed** and the connected iPhone reports `iOS 26.5 is
  not installed`. Compiled and linked is all that has been shown; nothing has
  been run, and the several-gigabyte platform download is still the open
  decision.

## The drag had no destination, and the glass had two colours (2026-08-31)

Two faults reported from the phone, with screenshots of the web app beside them.
Both were about the same few pixels at the bottom of the screen.

### Nothing arrived; the layer underneath merely came into focus

`MiniPlayer` was composed only once `session.minimised` was already true, so for
the whole length of the drag **there was no bar**. The one thing changing on
screen was `WatchLayer`'s own ground: a `hazeEffect` whose blur ran down from
28dp to zero, revealing the tab out of focus and sharpening as the finger
landed. Described from the outside, accurately: *"kéo xuống thì nó không show
background của mini player, thay vào đó cái layer ở dưới bớt mờ dần."*

The web app does the opposite and it is the whole difference: the feed is sharp
from the first pixel, and the video visibly shrinks **into a bar that is already
there**.

- **The uncover blur is gone.** It was written to keep the video the thing being
  looked at, and what it actually produced was a screen where the destination
  does not exist until the gesture ends. All the layer does now is thin its
  paint, which is the honest description of one screen being uncovered by
  another.
- **The bar is drawn by `App.kt`, not by the layer.** Only `App.kt` knows where
  it lands — it already computes `landingFromBottomPx` from the navigation
  inset, the tab bar's height and how far that bar has scrolled away. So the
  layer reports its progress outward (`onDragProgress`) and `App.kt` draws the
  bar underneath it, alpha ramping linearly with the drag.
- **One modifier, two call sites.** The bar drawn under the drag and the bar left
  behind by it share the `align`/`offset`/`padding` chain. They have to land on
  the same pixel, because `landingFromBottomPx` is built from those same three
  terms; a placement that differed between them would put the picture down where
  the bar is not.
- **`showSurface` is false during the drag, and has no default.** Both platforms
  bind a player to exactly one surface — Android's `PlayerView`, iOS's
  `AVPlayerLayer` — so two `VideoSurface`s on one player means the second steals
  it and the first goes black. The watch screen holds it while the drag runs, and
  the real picture is travelling into precisely that box, so the black box is
  never seen empty. No default on the flag for the reason `startAtBeginning`
  lost its own: a flag defaulted to the common case is a flag the one call site
  that needed the other value forgets, silently.
- **The title that flew down is deleted.** `WatchScreen` drew its own title and
  channel tracking the shrinking thumbnail's right edge. With the bar present
  from the first pixel that is the same text twice, one copy sliding over the
  other. Text already in its final place does not need a second copy flying to
  meet it.

### Two tints stacked on one another

The miniplayer asked for `TINT_PANEL` 0.86 and the bars for `TINT_CHROME` 0.74,
on the reasoning that a panel carrying text wants more of the app's colour over
it than an edge content merely passes under. Fine in isolation, wrong in place:
the miniplayer *rests on* the tab bar and shares an edge with it, so the two read
as two surfaces that happen to be adjacent.

One constant now, `TINT_GLASS`, and it is the **higher** value — unifying
downward would have made the miniplayer's two lines less legible over a passing
thumbnail, while 10sp tab labels have room to spare at 0.86. Measured after: the
miniplayer band and the tab bar band both read 18–19 with no step at the seam.

### iOS has now actually run

The charter above says it never had. That is out of date: an iOS 26.5 runtime is
installed, and this was measured on the **iPhone 16e simulator** — the drag,
the spring-back with the video still playing, the bar landing under the picture,
and the seam. The Release build is signed and installed on the phone itself.

- **Gestures on the simulator are drivable from the terminal**, which is what
  made the above measurable rather than described. `simctl` has no touch input;
  synthesised `CGEvent` mouse drags over the Simulator window do. The device
  screen sits inside the window at 1:1 points with a bezel offset — calibrate by
  finding one landmark (the red mark in the top bar) in both a `simctl io
  screenshot` and a `screencapture` of the window, rather than assuming the
  screen fills it.

## Glass on the player, and a sheet that is finally made of it (2026-08-31)

Reported from the phone with a screenshot of YouTube's own player beside it.

### The seek bar had no frame to be the edge of

In fullscreen the bar stayed on screen after the controls had faded — a red
stripe across the bottom with nothing to explain it. The cause was a decision
that is still right everywhere else: the bar is drawn *outside* the scrim, so a
video playing with the controls hidden still says how far through it is. That
works because the bar is the **bottom edge of the picture**. Fullscreen has no
picture edge, so the same line is a stripe floating over the film.

- **It follows the controls in fullscreen and only there.** Outside fullscreen
  the hairline stays, because the reason for it is intact.
- **And it moves in from the edges**: 16dp at the sides, and the real
  `navigationBars` inset plus 16dp at the bottom. Not 34dp — that is an iPhone
  with a home indicator, and a phone with buttons reports 0. At the very bottom
  the bar's 32dp target overlaps the home-indicator swipe, so a finger seeking
  would leave the app.

### One material for everything over the picture

The controls carried three different fills — 0.45 for the transport discs, 0.55
for the clock pill, nothing at all behind the corner buttons. Three shades of
black on one frame is the fault corrected between the miniplayer and the tab bar
a day earlier, one screen over. `Modifier.glassSurface(shape)` is now the only
answer: 0.45 black with a 0.12 white hairline, which is what makes it read as
glass rather than as a hole punched in the picture.

- **It is not a blur and cannot be.** The picture behind these controls is a
  `UIKitView` on iOS and a `SurfaceView` on Android; Compose draws neither into
  its own layer, so Haze has no video pixels to sample. Worth stating because
  the request was for "liquid glass" — and the reference screenshot turns out
  not to be frosted either. `BarBackdrop` can frost the bars because what passes
  under *those* is a Compose-drawn feed.
- **CC and the gear share one pill**; the three transport discs stay separate,
  as in the reference. Two glyphs with nothing around them read as two unrelated
  marks; in a pill they read as one cluster, which is what they are — and the
  pill is where the extra width comes from.
- **The buttons are 56dp wide and still 48 tall.** The gear was reported as hard
  to hit and the room to fix that is horizontal: the row has width to spare,
  while growing downward reaches into the frame and, at the bottom, into the
  seek bar's own target.
- **Fullscreen gains the title and channel**, top left. Only there: everywhere
  else they are already the first thing under the picture.

### The sheet is glass, after a file explaining why it could not be

`SheetBackdrop.kt` recorded the failure honestly and drew the wrong conclusion
from it. `ModalBottomSheet` renders into its own popup layer with its own
coordinate space, so Haze — which positions from `positionInRoot` — drew the
slice of the app from the *top of the screen* into the sheet's place. That is
not a tuning problem and no parameter fixes it: **the sheet is not in the scene
Haze recorded.** The conclusion drawn was "a sheet is not made of glass". The
right one was "then do not use a popup layer".

`GlassSheet` is an ordinary child of the caller's full-screen `Box`, at real
coordinates. Measured: the settings sheet frosts the watch page behind it, and
the profile sheet frosts the feed.

**The profile picker is no longer a sheet** (corrected 2026-10-03). It is a
page, `Route.Profile`, opened from the Profile row in Settings — so the profile
lines below describe what was true when this was written, not what the app
draws now. The player's settings are the sheet this entry's rules still govern.

- **Everything the platform sheet gave away had to be rebuilt** — the rise,
  tap-outside, drag-down, back. A sheet missing any one of them is a trap. All
  four are measured except back, which iOS does not have.
- **Drawn last, and that is now load-bearing.** A popup layer is on top wherever
  it is written; a child of a Box is on top only if it is written last. Left
  where it was, `ProfileSheet` opened underneath every screen and the miniplayer.
- **Always composed, told whether it is showing.** An `if` around it removes the
  node the exit animation would play on, so the sheet would vanish rather than
  slide away. Same reason `MutableTransitionState` drives it: composed already
  visible, there is nothing to animate *from*.
- **The back handler is local, against the one-handler rule.** That rule is
  about *navigation* state, which each screen knows only part of. Whether a
  sheet is open is not navigation — `settingsOpen` is a `remember` inside
  `WatchScreen` — and `ModalBottomSheet` handled its own back for the same
  reason. The innermost enabled handler wins.
- **The scrim is a parameter, not a constant.** The player's settings sit over
  the video they adjust, so dimming it would grey out the thing being changed;
  the profile sheet covers a feed it has no relationship with and dims it like
  any modal. One material, two answers about what is behind.
- **The watch screen registers its own haze source.** `hazeSource` wraps only
  `AppShell`'s content, and the watch layer is a sibling drawn over it — a sheet
  reading the ambient `LocalHaze` would frost the feed hiding behind the video.

### The glass was dark, not glassy; and the sheet stretched when the phone turned

Both reported after the first build reached the phone.

- **A single flat fill reads as a hole, not a pane.** 0.45 black with a 0.12 rim
  is *dark*, which is not the same thing. It is three layers now: a lighter base
  (0.32) that still keeps a white glyph legible, a diagonal white sheen fading
  out across the shape, and a brighter rim (0.22) over both. The gradient is what
  does the work — a flat translucent fill has no direction, and direction is what
  says light is landing on a surface rather than a window being cut in the
  picture. Diagonal rather than vertical: a vertical ramp on a 48dp disc reads as
  a shadow under it.
- **The blur was asked for again, and costed rather than refused.** It is
  reachable — a `UIVisualEffectView` inside `VideoContainer` above the
  `AVPlayerLayer` on iOS, a TextureView plus `RenderEffect` on Android. Both work
  by pushing the position and shape of every one of these controls down into the
  platform layer, which is a crack straight through the seam §3 exists to keep,
  and the Android half is unverified. Not done, for an effect the reference
  screenshot does not itself have.
- **The sheet kept its height and lost its proportion.** Content sized for
  portrait is ~246dp: a third of a portrait phone and two thirds of a landscape
  one, where it covered the video it is about. Capped on **both** axes, because
  they are two faults: `widthIn(max = 480.dp)` — above any phone in portrait, so
  that orientation is untouched — stops an 844dp band of glass holding two
  switches; `heightIn(max = 45%)` stops it swallowing the screen. The content
  scrolls when the cap bites, below the drag handle rather than around it, or the
  scroll container would take the dismiss gesture.

### Driving the simulator: activate first

Synthesised `CGEvent` clicks are swallowed while the Simulator window is not
frontmost — the first click only focuses it. Every measurement above needed
`osascript -e 'tell application "Simulator" to activate'` before the click, and
half an hour went into taps that appeared to do nothing. Note also that a tap
made while the controls are hidden only reveals them, so reaching a button is
two taps, not one.

### Still not done

Preview frames while scrubbing, asked for in the same round. The server has no
storyboard — grep of `services/` finds no sprite, VTT storyboard or preview
route — so it is a change in both repositories: sprites at ingest, a route, a
DTO, and the drawing here. Deliberately deferred, not forgotten.

## Liquid Glass on the tab bar, without splitting the app (2026-08-31)

The tab bar is drawn by SwiftUI on iOS 26 so it can be made of the system's
Liquid Glass. Everything else is still the one Compose tree it was.

### The measurement that decided the architecture

JetBrains' guide for this (`multiplatform/ios-liquid-glass.html`) is explicit:
*"you need a native SwiftUI shell, because Liquid Glass effects are rendered by
the system through native `TabView`, `NavigationStack`, and toolbar APIs"*, and
its worked example gives **each tab its own `ComposeUIViewController`**.

That is right for an app whose tabs are independent and wrong for this one.
`App` holds the watch session, the sitting's trail, one scroll position per tab,
the feed mix and the household's profile in a single composition; the miniplayer
crosses tabs precisely because it is a *sibling* of the shell rather than a child
of any tab; and the watch screen is a layer over the tab with Home composed
underneath it. Four compositions means all of it leaves the tree.

So the load-bearing question was asked as an experiment rather than assumed:
**does `.glassEffect()` sample a Compose scene rendered underneath it?** A
throwaway capsule over the feed answered yes — the thumbnails behind it are
visibly frosted. The charter's earlier finding still stands and is a different
arrangement: a `UIVisualEffectView` *inside* Compose through `UIKitView` punches
a hole in the scene and ends up looking at the window's background. Over the top
of the whole hosting view there is no hole.

With that, nothing had to move. `ShellBar.swift` draws one bar over the Compose
view and `ShellBridge` carries the four facts the two sides must agree on.

### What crosses, and what deliberately does not

- **Labels come from Kotlin.** A Swift `Localizable.strings` beside the `Strings`
  interface would be a second place a translation can go missing, which is the
  one thing §7 builds that interface to make impossible.
- **The selected tab crosses both ways.** Compose changes it too — switching
  profile resets to Home, and so does back — and without the push the platform
  bar would keep a highlight over a screen that had moved on.
- **Pressing the current tab still scrolls to the top.** Written on the Kotlin
  side of the bridge as well, because the platform bar cannot reach `tabScroll`
  and leaving it out would make the two bars differ on one gesture.
- **Swift runs the slide, Kotlin decides it.** Kotlin already reduces the scroll
  to a boolean; pushing the animated fraction instead would put a layout value
  across the language boundary every frame. The cost is that 220ms is written
  twice, and both copies say so.
- **The bar's height stays Kotlin's.** Every list in the app ends above it,
  computed from `Size.topBar`; Swift asks for the number rather than keeping one.

### `present` is the whole difference between a bar in the scene and a bar over it

A platform bar is on top of everything Compose renders. So it is taken away — not
merely covered — wherever Compose draws something that owns the bottom of the
screen: the search, channel and saved screens, which never had a tab bar; an
expanded video; and an open `GlassSheet`. Getting this wrong is a modal sheet
with a tab bar floating on it.

### Two things measured after the first build

- **Glass takes its tone from what is behind it.** `.regular` over a pale
  thumbnail turned the pane nearly white and the four white labels vanished into
  it. It carries `.tint(Color.black.opacity(0.55))` now — the platform's version
  of `TINT_GLASS`, and the same lesson.
- **The home indicator's inset belongs inside the glass.** Compose reserves the
  bar's row *plus* the inset; leaving the inset outside the pane left a strip of
  unfrosted feed along the bottom edge.

### The debt, stated

**Two shells now live side by side**: iOS 26 gets the SwiftUI bar, everything
below it keeps the Compose one, chosen by a single `#available` in
`ContentView.swift` and carried by one defaulted parameter,
`App(nativeTabBar =)`. `MainActivity` does not pass it, so the Android shell is
provably the one it always was.

The alternative was raising the deployment target to an iOS released this year,
in a house with more than one phone. Worth revisiting when that stops being true.

### Haze is gone; the glass has a lens now (2026-08-31)

`dev.chrisbanes.haze` is replaced by **Backdrop** (`io.github.kyant0:backdrop`,
Apache-2.0), a Compose Multiplatform library that draws a copy of a recorded
layer with effects on it. Haze blurred; this refracts.

- **The version is not the newest, and the reason is this project's toolchain.**
  2.0.1 needs Kotlin 2.4.10 and Compose 1.12.0; 2.0.0 needs `compileSdk 37`,
  which is past what AGP 8.11.1 supports at all — and AGP cannot move, because
  AGP 9.x is incompatible with the KMP plugin outright. `2.0.0-alpha03` is the
  last version published before the library moved to a toolchain this project is
  locked out of: Kotlin 2.3.10, Compose 1.10.1, `minCompileSdk=36`. Both floors
  are *below* ours, which is the safe direction. It is an alpha and that is a
  fact about support, not about the code.
- **`lens()` is the point.** A blur says the content continues underneath; a lens
  bends what is behind the pane's edges the way thick glass does, and that is the
  difference between frosted and *liquid*. It needs `RuntimeShader`, so it is
  **Android 13+**; blur is Android 12+. Below that the library draws what it can,
  which is what the app looked like before.
- **The effect order is fixed and the docs say so**: colour filter, then blur,
  then lens. Reversed, the lens refracts an unblurred image and the blur then
  smears the refraction flat.
- **The backdrop must have the page's background drawn into it.**
  `rememberLayerBackdrop { drawRect(Tokens.bg); drawContent() }` — without the
  first line the recording has transparent pixels wherever a screen does not
  paint, and the glass shows them as holes. It is the first thing the library's
  own guide warns about.
- **`shape` must be a `CornerBasedShape`**, because the lens refracts along the
  corners. A square bar is `RoundedCornerShape(0.dp)`.
- **Measured on the iOS 26.5 simulator**: it runs, and the thumbnail behind the
  miniplayer is visibly soft where it was sharp. It did **not** reproduce the
  `SkRecordCanvas::onDrawTextBlob` segfault the hand-rolled `GraphicsLayer`
  attempt hit, which was the risk worth checking first — this library manages the
  recording rather than re-recording a layer mid-frame.
- **Still not the video.** Like Haze, it samples a Compose layer, and the picture
  is an `AVPlayerLayer` in a `UIKitView` on iOS and a Media3 `PlayerView` on
  Android. The player's own controls keep `glassSurface`, which is paint.

**Not yet run on Android.** The lens is the half of this that only Android has,
and it is the half that has not been seen.

## Everything floats: capsules, and one glass in two kinds (2026-08-31)

The reference stopped being YouTube for this part and became **Apple Music on
iOS 26**, screenshot by screenshot. Its bars are not bars: they are capsules
inset from the edges with the page running underneath and down both sides.

### The three panes

Top bar, miniplayer and tab bar are now floating capsules sharing one margin and
one shape (`GLASS_MARGIN`, `GLASS_SHAPE` in `BarBackdrop.kt`). Three panes
stacked up one edge of the screen, and a different inset on any of them reads as
a mistake rather than as a margin.

- **A true capsule, `percent = 50`.** A fixed radius was tried first on the worry
  that a 28dp curve would eat the outer items; it does not, because a capsule's
  left edge is at x=0 across the whole middle of its height and everything in
  these rows is vertically centred. What it *does* eat is the corner of anything
  reaching the pane's top or bottom edge — which is why the miniplayer's picture
  is inset further from the left than from the top.
- **The status bar left the top bar.** The clock and the battery sit on the page
  now, which is what every iOS 26 app does and what a floating capsule forces.
- **The chip row left it too**, and that reverses "one bar, one material, one
  movement" — right while the bar was a full-width band, impossible now: a
  horizontally scrolling row inside a 28dp radius is clipped at both ends every
  time it moves. The chips lose nothing, each being its own pill already, and the
  movement is still shared because the offset is on the Box around both.
- **`consumeTaps` moved onto the panes.** It used to swallow every touch across
  the full width; beside a capsule there is now page, and a tap there belongs to
  the page.

### The miniplayer's round window

The picture in the bar is a circle, which needs `VideoSurface(fill = true)` —
`RESIZE_MODE_ZOOM` on Android, `AVLayerVideoGravityResizeAspectFill` on iOS.
Fitted instead of filled, a 16:9 frame inside a circle is a stripe with two black
caps, which reads as a broken image.

- **The drag lands on it.** The travelling picture now lerps its aspect ratio
  from 16:9 to square and crops from the first pixel of the gesture, and its
  fraction is *measured* against the layer's real width rather than the
  hard-coded 0.3 that was "derived against a phone's width". Without that the
  video arrives as a wide frame and is replaced by a round one in a single
  frame — the handover the whole gesture exists to hide.
- **The progress line sits on the capsule's bottom edge, inset by the corner
  radius.** That number is arithmetic, not taste: a `percent = 50` capsule's
  bottom edge is straight only between its corners, exactly `height / 2` in from
  each side. Less and the line runs into the curve and is clipped; more and it is
  short of the shape for no reason.

### One material, two kinds — and the rule for choosing

- **`BarBackdrop` samples**, and belongs to surfaces that float *over* the page
  and are outside the recording the shell makes: the two bars, the miniplayer,
  the sheet.
- **`glassControl` paints**, and belongs to everything *on* the page: the action
  pills, the chips, the description box, the up-next header, the sort options,
  the sheet's own rows. A sampled material is impossible for these — they are
  inside the layer the shell records, so a button would be sampling a recording
  of itself.
- **`glassSurface` paints too, but from black**, for the controls over the video.
  Same idea, inverted, because the backdrop there is bright and moving.
- **Selected is a change of *kind*, not of shade.** `glassControl(selected =
  true)` swaps to the solid inverted surface. That is the lesson the Like button
  cost: `surface` and `surfaceHover` are six units apart, which is invisible as a
  state.

### The player's scrim is gone

Black at 0.4 over the whole frame, and the note beside it already knew it was
wrong: *"darkening the whole picture to fix that is punishing the video for the
controls."* It was the only answer available before the controls were made of
glass. Measured after removing it: the picture is untouched and every glyph still
reads, because each one now sits on a pane that does the work the scrim was
doing.

Two things had been legible only because of it and gained panes in the same
change — **the chevron**, and **the fullscreen title and channel**. They were the
last bare glyphs on the screen, and finding them is the check to repeat before
adding anything to this screen: if it is not on a pane, the scrim is not coming
back for it.

`GLASS_BASE` went back up to 0.40 (from 0.45 → 0.32 when the sheen and rim were
added, then → 0.40 here). The pane is now the only thing between a white glyph
and a sunlit shot.

## The glass over the picture is finally glass, on iOS 26 (2026-08-31)

Reported from the phone: the player's controls have Liquid Glass turned on and
**do not blur**. That was true, it was documented, and the documentation drew the
wrong conclusion from a correct measurement — the same shape of mistake
`SheetBackdrop.kt` made about bottom sheets a day earlier.

The correct part: `BarBackdrop` samples a layer Compose records, and the picture
is an `AVPlayerLayer` in a `UIKitView`, which Compose never draws into that
layer. No parameter changes that, and `glassSurface` is paint because of it.

The part nobody had tried: **the same `.glassEffect()` that draws the tab bar,
laid over the whole hosting view, samples the video.**

- **Measured before a line of it was written**, with a throwaway capsule over a
  playing video and **two screenshots 1.2 seconds apart**. The two-shot part is
  the measurement: the content inside the capsule was blurred *and it changed*.
  One screenshot cannot tell a live sample from a stale snapshot, and a snapshot
  would have been worse than no glass — a frozen frame of a video that is still
  playing, sitting under the pause button.
- The failure the charter already records is the opposite arrangement and still
  fails: an effect view *inside* Compose through `UIKitView` punches a hole in
  the scene and looks at the window's background.

### Compose owns the layout; the platform owns the paint

`GlassPane` and `GlassItem` are the seam, and the rule is one sentence: **Swift
is told where to draw, never how big a thing is.** The composable is still
composed — it measures and places exactly as it does on Android — and
`drawWithContent {}` suppresses only its painting. What crosses is the rectangle
it landed on.

That is what makes this different from the two routes costed and refused
before (a `UIVisualEffectView` inside `VideoContainer`, a TextureView plus
`RenderEffect`): those work by pushing *the position and shape of every control*
down into the platform layer. This pushes a rectangle Compose computed.

- **The content has to cross too, and that is the real cost.** The platform layer
  is above everything Compose renders, so a glyph left in Compose would be
  blurred by the pane it belongs to. So `GlassItem` names an SF Symbol, and these
  seven controls look slightly different on iOS 26 than on Android — the debt
  "iOS first" already accepted, now visible.
- **A readout is not a Button.** The clock and the fullscreen title cross as text
  with `interactive = false`; wrapping them in a `Button` would draw a control
  that looks pressable and does nothing.
- **Disabled is faint *and* dead.** `onPress = null` for a transport disc with
  nowhere to go, so the platform cannot report a press Kotlin would act on.
- **The live badge's red travels as `0xAARRGGBB`.** A Swift copy of `Tokens.brand`
  is a second place it can be wrong.
- **Every piece of state is a key on the publish, not just the position.** A
  rectangle that has not moved fires no `onGloballyPositioned`, so a clock keyed
  only on its bounds would show the time it had when the controls appeared.
- **A pane leaves the platform layer when its composable leaves the tree**, and
  it fades on the way out. Without the fade the glass stays solid through
  Compose's own fade and then pops, which reads as the picture blinking.
- **The underline is drawn over the glyph, never stacked above it.** A `VStack`
  was the first version and was reported at once: the mark takes a row of its
  own, so the glyph sits off the centre of its own button whether or not the mark
  is showing. This is Compose's `Box(contentAlignment = BottomCenter)`, and the
  two have to agree because Kotlin sized the rectangle.

### What it is not for

A pane inside a scrolling list *works* — it is an ordinary layout node — and it
is the wrong tool twice over: it pushes a rectangle across the language boundary
on every frame of the scroll, and the platform layer is not clipped by the list
it appears to be inside, so a card scrolled under the top bar is still drawn over
it. **Everything on the page keeps `glassControl`**, which is paint and costs
nothing. The division in "One material, two kinds" now has a third entry:
sampled (`BarBackdrop`), painted (`glassControl`, `glassSurface`), and
platform-drawn (`GlassPane`) — the last only for chrome that stays still over a
picture Compose cannot see.

### Measured on the iPhone 16e simulator

Seven panes: chevron, the CC/gear cluster, three transport discs, the clock, the
zoom button. The picture behind each is visibly soft — the pause disc smears the
face under it, the clock pill smears the shirt — where the painted version was
flat black.

And the two things a platform layer breaks if it is wrong, both checked because
a UI fault with no visual symptom is the one this arrangement invites:

| | |
|---|---|
| tap between the discs | controls hide, and the panes leave with them |
| drag down | the video collapses to the miniplayer, still playing |

`./gradlew jvmTest :composeApp:compileDebugKotlinAndroid :composeApp:compileKotlinIosSimulatorArm64` is green, so the Android shell is provably the one it always was.

**Not on Android, and not below iOS 26.** `LocalNativeGlass` is false there and
every pane paints `glassSurface`, which is what this looked like yesterday.

## The tab bar came back to Compose, and the glass stopped being frosted (2026-08-31)

Reported from the phone, in one sentence each: the miniplayer is a different
material from the tab bar, and the chips are transparent with no blur at all.
Both were true, and the fix for the first was to undo the day's other decision.

### A platform bar is one pane of a set

`ShellBar.swift` drew the tab bar with iOS 26's own material, and the entry
recording that is still right about what it measured. What it missed is that the
bar has **three siblings** — the top bar, the chip row and the miniplayer —
stacked up the same two edges of the same screen. The other three cannot be
platform-drawn: the miniplayer holds a live `AVPlayerLayer` and the chip row is
a horizontally scrolling list, and both would have to leave the Compose tree.

Four panes in two materials reads as a mistake, which is how it was reported. So
the tab bar is Compose's again, `ShellBar.swift` and `ShellBridge.kt` are
deleted, and `App(nativeTabBar =)` became `App(nativeGlass =)` — the flag now
means the one thing that is still platform-drawn, the panes over the video, which
stay that way because a video is the one backdrop Compose cannot sample.

**The tab bar loses the system's material and the app gains one that is the same
everywhere, Android included.** That is the trade, and it is the right way round:
the panes are read against each other, not against another app.

### Liquid glass is mostly not blur

The material was `blur(16dp)` against `lens(12, 24)` — inherited from Haze, where
blur was the only tool there was — and beside the platform's own bar it read as
*frosted*. The first two attempts at fixing that raised the blur, to 12 and then
to 20, and both were wrong.

**Measured, in one screenshot carrying both bars at once**: under iOS 26's tab
bar a map showed through with the road numbers and "Peterborough" perfectly
legible. The system's material barely blurs. It is a tint, a refraction at the
rim and a specular edge — what makes it read as glass is that you can still see
through it. The library's own bottom-bar tutorial says the same in numbers: 4dp
of blur against a 16/32 lens.

So: `blur(8dp)`, `lens(16, 32, depthEffect = true, chromaticAberration = true)`.
The last two are what the earlier version never turned on — the depth bends the
middle of the pane as well as its edges, and the aberration splits colour at the
rim the way thick glass does.

- **`refractionHeight` is capped at the shape's smallest corner radius.** The
  library's own constraint, and it is why a 32dp chip cannot carry the bars'
  16dp refraction: there is nothing to bend along a corner tighter than it.
- **The blur is 8 rather than the tutorial's 4 because of what passes under each
  pane.** The tab bar crosses thumbnails, where 4 already reads as glass; the
  miniplayer crosses the feed's own captions, and 13sp text under 4dp is still
  sharp enough that the pane looks like a clear window with writing behind it.
  Reported exactly that way, twice.
- **`GLASS_BLUR` is one constant, like `TINT_GLASS`.** A chip that blurred less
  than the bar above it is the same seam in a different parameter.

### The chips could always have sampled

They were `glassControl` — paint — on the reasoning that anything *on the page*
is inside the layer the shell records, so a control would be sampling a recording
of itself. That reasoning is right about the page and wrong about the chips:
`AppShell` records `content()` alone, the screens, and the chip row is a sibling
of the top bar drawn over that recording and outside it.

`Modifier.liquidGlass` is that material for a control rather than a bar. The
watch page's action pills, the description box and the sort options keep
`glassControl`, because those genuinely are inside the recording.

**Selected is still a change of kind**, not a brighter pane: a selected chip is
the app's inverted surface, solid and light. The Like button's lesson, unchanged.

## A downloaded video said YouTube had refused it (2026-08-31)

Reported from the phone: search "phuong", open *PHƯƠNG MỸ CHI x DTAP | 'THIÊN
ĐƯỜNG VỚI NGƯỜI THƯƠNG'*, and the watch screen says **"YouTube will not hand this
video over"**.

Measured against the running gateway, that video answers:

```json
{"local":{"url":"/media/pYTHEpMod8E/1080p.mp4","mimeType":"video/mp4","seekable":true}}
```

`mediaState` is `READY` — the household has **downloaded** it — so the server
offers the file and no HLS ladder at all. `StreamDto` declared `local` and
`toDomain` never read it, so it fell through to `NothingPlayable`.

**This is the third time a tier has been declared and not read**, and the second
time it has shipped: `live` was the first, corrected on 2026-08-29, and the note
there says the fault is *"a lie in the worst direction"*. This one is worse than
that one. The earlier lie named an upstream refusal for a video upstream was
serving; this named an upstream refusal for **a file on the household's own
disk**, in the house, over the LAN.

- **Local plays now, and it is the last tier tried.** The order is live → hls →
  local. Not because local is worse but because the tiers are not equivalent:
  HLS is adaptive and carries the phone's 720 ceiling on the URL, while this is
  one whole file at whatever height was downloaded, usually 1080. On house wifi
  that is fine, and it is still the wrong default when a ladder was offered.
- **No `?max=` on it.** There is nothing to cap: it is a file, not a playlist.
- **§2 of the charter said local was phase 3.** That scope decision is what
  produced the message, so it is revised here rather than worked around — a video
  in the library that cannot be played, with a sentence blaming YouTube for it,
  is not a smaller feature. Downloading *to the phone* is still not done and is
  still the thing §2 refuses.
- **`StreamMappingTest` now covers all five answers**, with bodies copied from the
  running server rather than invented. Nothing in the type system catches a
  `when` branch that was never written; three times is enough to write the test
  that does.

### Two more from the same screen

- **The avatar on a search result did nothing.** `VideoCard` has taken
  `onOpenChannel` since the feed learned this lesson; the search screen was
  written afterwards and never passed it, so every avatar in the list opened the
  video. The charter's own words for it: *"something did happen and it was not
  what they aimed at"*.
- **The keyboard stayed up over the results.** It comes up on arrival, which is
  right — somebody who pressed a search box meant to type — and it has to leave
  at the first sign that typing is over. Scrolling is that sign, and half the
  screen is keyboard. It is dismissed on scroll and again when a result is
  opened, because this screen stays composed under the watch layer and a keyboard
  left up is drawn over it.

## The bars flickered under a resting thumb (2026-09-01)

`rememberBarsVisible` was `listState.lastScrolledForward`, which is the list's
own answer to "which way did the last movement go" — and it answers that about
**the last pixel**. A finger resting on a moving list wobbles a pixel each way,
so the bars came back and left again under a thumb whose owner was holding
still. Reported as the scroll not being smooth.

**The fix is not a debounce or a throttle.** Both are about *time*, and nothing
here is too fast: a bar that appeared 200ms after the wobble is the same fault,
late. What is wrong is that a movement of any size counts as a change of mind.

So the bars now need a **distance**: 48dp of travel one way to flip them, and
48dp back to flip them again. It accumulates and **resets on a reversal** rather
than summing, so a slow drift never adds up to a flip while a decisive short
flick always does.

- **48dp is about a finger's width**, and a third of a card's thumbnail: past
  anything a resting thumb does, short of a real flick.
- **A change of item counts as one decisive movement, not as a number.** Within
  one item `firstVisibleItemScrollOffset` is a real distance; across items the
  next one has its own height and its own zero, so the delta there is a value
  this cannot know. It is scored as exactly one threshold in that direction.
- **The top still wins outright.** `!canScrollBackward` is checked before any of
  this, and it is still `derivedStateOf` for the original reason: it is read on
  every frame of every fling.

## The controls became a design system (2026-09-01)

Reported in one batch, and all of it the same thing: the glass arrived one
surface at a time — the bars, then the player, then the chips — and every
control the *platform's* widgets drew stayed where it was. A Material slider
with a gap in its track, an outlined text field with a notched border, a
dropdown with a 4dp corner, a pull-to-refresh disc in default grey with the only
drop shadow in the app. Beside a floating capsule of glass each of those reads
as a control borrowed from another app.

`GlassComponents.kt` is where the shapes and surfaces live now, so a screen asks
for a control rather than for a Material one it then has to talk out of its own
appearance. The next time the material changes, it changes in one file.

- **`GlassRadius`**: `control` (a true capsule — chips, fields, buttons, bars),
  `panel` (20dp — a menu), `sheet` (28dp top corners). The sheet's radius is
  larger than the panel's because it is the width of the screen: the same number
  that reads as generous on a 200dp menu reads as almost square on a 390dp sheet.
- **`GlassSlider`** replaces Material's `Slider` *and* the hand-rolled
  `LevelSlider` written to escape it. That one already had the right argument —
  one bar filled to the value, not two bars with a gap — and then drew the bar in
  a flat surface colour, which is the same argument left half finished. The track
  is glass; **the knob is solid**, because a translucent knob on a translucent
  track is two panes that disappear into each other.
- **`GlassTextField`** is `BasicTextField` on a pane, with the label above it
  rather than floating in a notch — there is no border for a Material label to
  notch into.
- **`GlassRefreshIndicator`** grows with the pull and carries a determinate ring
  while the finger is still deciding, spinning only once there is something to
  wait for. It also had to be told what else floats under the top bar: on Home
  the chip row is pinned there, and the old fixed offset drew the disc *behind*
  the chips — measured, peeking out from under "Gaming".
- **The overflow menu is paint, not a sampled backdrop**, and that is the third
  place this rule has come up. A popup renders in its own layer with its own
  coordinate space, so a backdrop read there draws the slice of the app from the
  top of the screen — the failure `SheetBackdrop.kt` recorded. A sheet was worth
  moving out of a popup to escape it; a menu of three rows is not.
- **`GlassOption` was written and then deleted.** Nothing in the app is shaped
  like it: the two lists that exist are a tick list (Settings' languages, which
  is what the platform's own Settings does) and a chip row. A design system with
  a component nobody calls is the dead button one level up.

### The tab bar's labels sat high

Reported as the top padding being smaller than the bottom, and it was — but not
in any padding. A `Text` with no line height carries the font's own leading, and
for 10sp that is about 14sp with more slack under the glyphs than over them. The
column is centred in the bar, so the *box* was centred while the ink sat high in
it. `lineHeight = 10.sp` is the fix.

### The drag rounds, crops and lands on the window

The travelling picture already shrank, moved and cropped. Two things were still
wrong at the end of it:

- **The corners were square until the last frame**, which then swapped a
  rectangle for a round window. They now round with the drag, in `percent` rather
  than dp: the box is shrinking, and a fixed radius would be a different
  proportion of it every frame. The box is square by the end, so 50% *is* the
  circle exactly when it arrives.
- **It landed a thumb's padding above the window.** `travel` ends at the
  capsule's top edge, and the round window is inset `MINI_THUMB_PAD` below that —
  so the last 8dp were crossed in one frame. `MINI_THUMB_PAD` is public now,
  because the drag is the second thing that needs it.

## Autoplay stopped at the end of a video with the screen off (2026-09-01)

Reported precisely, which is what made it findable: *"nó chỉ xảy ra khi app in
background thôi, foreground thì okie"*.

`WatchViewModel` was one instance per video, built by `remember(session.videoId)`
— and `remember` is composition. **Composition on iOS stops when the app leaves
the foreground**, so advancing meant constructing an object that could not be
constructed: the sound ran to the end and stopped, and the next video appeared
only when somebody unlocked the phone and looked at the app.

Background audio is the one thing §1 of the charter says this app exists for, so
a sitting has to be able to move on without a frame being drawn.

- **The ViewModel now owns the sitting, not one video.** `videoId`,
  `startAtBeginning` and `autoPlay` are `var`s, and `advanceTo(next,
  fromTheStart)` loads the next video into the same player. It runs in
  `viewModelScope`, which is a coroutine and not a frame.
- **`WatchSession` gained a `sittingId`**, and that is what the `remember` is
  keyed on. `copy` carries it, a fresh `WatchSession(...)` does not — so "open
  this video" starts a new sitting and "the last one finished" does not, and the
  player is never torn down between two tracks meant to run on.
- **The route is told after the fact.** `onFinished` still fires and still owns
  the trail and the session; it may simply be running while nothing is composed.
  The session is then the source of truth going the other way — a
  `LaunchedEffect(session.videoId)` calls `advanceTo`, which checks the id first,
  so the background case costs nothing when composition catches up.
- **Pressing next, picking from the rail and pressing previous all `copy` now.**
  Same sitting, same player. Previous passes `fromTheStart = false`, because
  going back means returning to where you were.

### And the panes over the video were swallowing taps

Found while testing the above: `PlayerGlass` gave each pane a `Color.clear` to
size its stack, and **a `Color` in SwiftUI is a shape that fills its space and
takes touches**. Every tap landing on a pane was eaten by it — the button under
the finger never fired, and neither did the Compose control still composed
underneath. The `.frame` that follows already sizes the stack, so the fill was
never needed.

## A sampled backdrop inside the recorded layer is a crash, not a bad look

The rule was written as an appearance problem: a control inside the layer the
shell records would be "sampling a recording of itself". Giving the
pull-to-refresh pane `liquidGlass` while it still lived inside the list measured
what it actually costs — **on launch**:

```
EXC_BAD_ACCESS  Could not determine thread index for stack guard region
SkRasterPipeline::run … SkBlurImageFilter::onGetOutputLayerBounds …
SkCanvas::internalSaveLayer …
```

A stack overflow inside Skia's image-filter bounds walk. The filter contains
itself and the walk never ends.

So the indicator moved out rather than being tuned: the screens publish how far
the pull has got (`PullGlass`) and **`AppShell` draws the pane**, as a sibling of
the recording, exactly where the bars are drawn and for exactly the same reason.
Measured after: the pane is real glass, the feed shows through it, and it grows
with the pull.

**The overflow menu on a card is still paint, and cannot be otherwise today.** It
lives in a popup — its own layer with its own coordinate space — which is the
failure `SheetBackdrop.kt` recorded, *and* its anchor is inside the recorded
layer, which is the crash above. Real glass there needs the platform route
(`GlassPane`, as the player's controls use), with an anchor rect published from
an invisible node and the rows drawn by SwiftUI. That is a piece of work with a
dismiss gesture in it, and it is deliberately not started here.

So it is `menuSurface`: **the theme's own surface at 0.92 with the panes'
hairline**, and not `glassControl`. That one is built for a control *on* a page —
white at 0.09 — and over a bright thumbnail it turned the menu into a grey smear
with sharp video showing through it. A menu is a sheet of the app's colour that
happens to be slightly see-through, which is what it now says it is rather than
imitating a material it cannot have.

### And the pane it replaced would not go away

The first version of `PullGlass` read `state.distanceFraction` **inside**
`SideEffect`. A state read there subscribes nothing — the effect runs *after* a
recomposition, it does not cause one — so the pane was only ever updated when
something else happened to recompose that slot. While a finger drags a list that
is constantly; the instant it lifts it stops, and the pane kept the last fraction
it had been handed and stayed on screen. Reported as the loading not hiding. The
read moved into composition, where it subscribes.

## Settings became a menu, and four smaller things (2026-09-01)

### A settings screen is a list of answers, not a page of controls

It was one long page: an address, a shelf, two sliders, a text field and a list
of languages, all scrolling past each other under one title. What belongs on a
phone is a **menu** — a row per subject, the subject on its own screen — which
is what the platform's own Settings does and what makes each row's *value*
legible without reading the control that sets it.

Four rows now: the server's address, the saved shelf, the Vietnamese voice
(showing the voice's name), and the language (named in its own words). Behind
them, `VoiceScreen` and `LanguageScreen`.

- **`DetailScaffold` is the third time this shape was written**, after the
  channel page and the saved shelf, so it is a function now: a title, a back
  chevron drawn over the content, and the argument both of those recorded — these
  screens have no tab bar, Android's system back leaves the app and iOS has no
  system back at all, so the way out has to be on the screen.
- **The setup screen gets the same arrow, and only when there is somewhere to go
  back to.** It is two things — the first thing on a fresh install, where an
  arrow would lead nowhere, and a row in Settings. `onBack` is null in the first
  case rather than a button that does nothing.
- **And it stopped being Material.** It drew an `OutlinedButton`, a `Button` and
  an `OutlinedTextField` — a container colour, a border and an elevation from a
  design language that is not this one, on the first screen anybody sees.
  `GlassButton` has two weights and no third: `primary` is the app's inverted
  surface, everything else is a pane of glass. A screen with three kinds of
  button is a screen where none of them means anything.
- **The miniplayer follows onto these pages**, as it does onto the saved shelf
  and a channel — the sound carrying on across screens is the point of holding
  the session above the routes.

### Save's "Saved" state was a blank white pill

`glassControl(selected = true)` swaps to the inverted surface — solid, light —
and the pill's content stayed `Tokens.text`, which is white. So the saved state
was a white capsule with an invisible bookmark and an invisible word on it. The
content follows the surface now. Every other selected surface in the app already
did this; this one was the exception.

### Like and dislike lost their count

The count was there because the web app's is, and because an empty space where a
number belongs reads as a number that failed to load. On a phone that loses to
the row it is in: the row scrolls sideways and the widest thing in it was a
figure nobody presses. The count is a fact about *other people* and it is still
on the page, under the title beside the date, where facts about the video live.

### The channel's sort row lit nothing

Pressing Popular appeared to do nothing at all. It was doing the request — what
it could not do was **stay lit**: every answer carries a fresh set of
`sortOptions` with fresh tokens, so the token that was sent matches none of the
ones that come back, and `lit = option.token == selected` was false for all
three the moment the answer landed.

Lit by **position** now. The order is the server's own and is stable within a
channel; the token is not, and was never a name for anything.

- **The list is a skeleton while a different order is on its way**, and the
  header is not. The page used to dim to 0.45 whole, which says "something is
  happening" and not *what* — and it left the old order legible underneath, so
  the first thing to change when the answer arrived was a list somebody was
  already reading.
- **What is still wrong is not in this app.** Measured against the gateway: for
  one channel all three tokens return the same thirty videos in the same order,
  while for another (`UCsT0YIqwnpJCM-mx7-gSA4Q`) Popular genuinely differs. So the
  request path here is right and the sort itself is a question for the server.

### The miniplayer was not glass on three screens

`AppShell` registers the backdrop source around the four tabs, and for a while
that was the whole app. It is not: search, a channel and the saved shelf are
routes of their own with no shell around them — and **the miniplayer floats over
all three**. There it was sampling a recording nothing was writing to, so the one
pane that crosses every screen was the one that stopped being glass whenever
somebody opened a channel.

`Modifier.glassSource()` is that registration, applied by each of those screens
and by `DetailScaffold`. Only one route is on screen at a time, which is what
makes a shared recording safe.

## Seven from one round of use (2026-09-01)

- **The setup screen slid the wrong way.** It was ground with Home in `depth`,
  on the reasoning that it is where the app starts before there is a library. It
  is also a row in Settings, and there it was the one screen in that menu whose
  animation disagreed with its neighbours. Depth 1 now; a fresh install slides in
  from the right on first launch, which is what arriving somewhere looks like.
- **The saved shelf's menu offered "Saved".** The same action needs a different
  word on that screen: in a feed the menu offers to keep something, and on the
  shelf every row is already kept, so the item stated what was already true and
  gave no verb to press. `saveLabel` is the caller's, and `removeFromSaved` is on
  the dictionary in both languages.
- **The player's settings sheet was cut off in fullscreen.** The cap is 45% of
  the screen, which is ~380dp in portrait and ~175dp on a phone turned sideways —
  and fullscreen is the one place this app is ever landscape. Two fractions now,
  0.45 and 0.8. What the cap protects is what is behind the sheet, and behind it
  is a video whose subject is in the middle of the frame either way.
- **The profile picker did nothing.** `if (profiles.size > 1)` — and the list is
  fetched once at launch, unguarded, so a server that was asleep for those two
  seconds left the household with no members and an avatar that did nothing for
  the rest of the run. The fetch is guarded, and pressing the avatar **asks
  again** rather than shrugging.
- **The chosen member was a grey band.** `surfaceHover` across the full width, a
  flat rectangle inside a sheet made of glass and the only thing on it that was
  neither. It is the same translucent pane every selected control uses, inset so
  it reads as a row picked up rather than a stripe painted behind one.
- ~~**The channel's sort row: measured, and half of it is not this app.** … That
  is a question for the gateway.~~ **Wrong, and corrected on 2026-09-01** — the
  request path was this app's fault all along; see "An ordering is a
  continuation" below. The measurement was real and the conclusion drawn from it
  was not: three tokens answering identically was the *symptom*, and testing
  `sort=`, `order=` and `sortBy=` was testing three spellings of a parameter the
  gateway does not read at all. What was
  this app's, and is fixed, is the *lighting* — see the entry above — and the
  spacing: the header's bottom padding and the row's own top padding were both
  there, so the cluster sat 24dp below the counts and 8dp above the first card.
  The header contributes none now and the row owns both sides.
- **The channel banner is drawn, and it is not a band.** It was left out because
  "a banner is 200dp of decoration above the one thing the screen is for" — right
  about the way YouTube draws one, and not what this is: the picture fills the
  space the header already occupies, cropped from its centre, ending under the
  counts. It costs no height at all. **Blurred and tinted, in that order**: a
  banner is somebody else's composition with its own text and its own focal
  point, and reading a name over it needs the picture to stop being a picture —
  while tinting before the blur would only make a pale banner paler.
  `bannerPath` had to be carried from the DTO through the domain to get here; the
  gateway had been sending it all along.
  **Reversed on 2026-09-01** — see below. It cost no height, which answered the
  objection it was drawn to answer, and produced a different one.

## Search reaches YouTube again (2026-09-01)

Reported in one sentence: search does not offer YouTube the way the web does.
It did not, and the reason recorded for that was a mistake of fact — *"the
gateway has one search route and it answers from the catalogue only"*. There are
two: `GET /api/search` reads the catalogue, `GET /api/discover?q=&limit=` drives
yt-dlp against YouTube, and the gateway's own note says it is not a fallback:
*"it runs on every search, not only when the library comes up empty — topics
decide what the feed offers, and searching is how someone deliberately looks past
that."*

A library search that cannot reach past the library is half a search, and the
half it drops is the one somebody types a name into a search box to get.

- **Two calls, two states, two failure modes.** `SearchState` for the library,
  `UpstreamState` for YouTube. One state carrying both would mean a screen that
  cannot show the half that worked — and the half that works is usually the
  local one, answered off an index in milliseconds while the other is a yt-dlp
  run over the internet. Both directions are tested.
- **`ExternalVideo` is its own domain type.** Upstream sends a different set of
  facts and every difference is visible: no channel *id*, so the name is text
  rather than a target; no avatar, and a `Video` with an empty avatar path is a
  request per row for a 404; no published date, so the meta line is two facts
  rather than three; and a `thumbnailUrl` that is **absolute**, pointing at
  YouTube rather than at a path inside the library. Squeezing it into `Video`
  would have meant inventing a `Channel` nobody sent.
- **Opening writes the row first and navigates second.** `POST
  /api/videos/external` takes the *address* — not an id this app builds a URL
  from — and answers with the catalogue id. Only metadata is written; the
  download starts when the player asks how to play it. Navigating first would
  put "YouTube will not hand this video over" on screen for a video that is on
  its way, which is the lie this app has now told twice for other reasons. So
  the card carries a spinner over its picture and refuses a second tap.
  - **`inLibrary` skips the round trip**, and it is *not* what decides whether a
    result is drawn. Hiding an upstream result already listed above is a question
    about this screen, so it is answered with the ids on this screen — the web
    app does the same.
  - **An empty `videoId` is a refusal wearing a success's clothes.** The gateway
    answers 200 with `{"videoId":""}` when it could not resolve the address, and
    navigating to an empty id opens the watch screen on nothing.
- **Upstream has no cursor.** `ytsearchN:` takes a count, so "more" is the same
  search asked for at a larger size (+20), and the answers have run out when one
  comes back shorter than what was asked for. A new query resets the size —
  without that, refining a word inherits however large the last search had grown.
- **No overflow menu on an upstream card.** Saving one means writing the row and
  *then* pinning it: two requests for one press, on a video the household has not
  decided to keep. The web app draws the button; the rule this app already
  follows — a card whose actions mean nothing draws no dot rather than a dead one
  — is the one that wins here.
- **A pasted video link already works and needed nothing.** The gateway reads an
  address out of the query itself and answers with that one video, or with
  nothing when the library already holds it. Measured against the running server:
  a `watch?v=` URL comes back as exactly one result, and the library half — which
  finds nothing for the text of a URL — hides itself.
- **A pasted channel link leaves the screen.** `GET /api/channels/resolve?q=`
  answers with a channel id or `null`, and it is asked of *every* query because
  only the gateway can tell: it reads the address and checks the catalogue's
  handles, which covers 1,626 of this library's 1,690 channels with no upstream
  request at all. Measured: `youtube.com/@mkbhd` → `UCBJycsmduvYEL83R_U4JriQ`,
  and "nothing phone" → `null`.
  - **A value the screen acts on, not a callback fired from the ViewModel.** The
    resolve runs in a coroutine that outlives a frame; navigating from there
    would navigate whether or not this screen was still on top of the app. The
    screen clears it once it has gone, or coming back would send the viewer
    straight out again.
  - **Leaving, not stacking.** Back from a channel already returns to Home, so
    there is no search page left behind that would only redirect here again —
    which is what the web's `replace` buys.
  - **A failed resolve is silence.** Nothing is wrong with a search that could
    not be checked for being an address, and the two halves that matter have
    already answered.
- **Both halves are drawn, both are tested.** `DiscoverMappingTest` parses a body
  copied from the running gateway rather than invented — the rule
  `StreamMappingTest` was written under — and `SearchViewModelTest` covers the
  debounce collapsing thirteen keystrokes into one request of each kind, each
  half failing while the other answers, the page-size arithmetic, and every
  branch of opening.

## Back from a channel, and a third avatar that did nothing (2026-09-01)

Both reported from the watch-history page, and both are faults of the same kind:
something that was made to work once, on the screen it was reported on, and then
written again from scratch on the next screen.

- **The avatar in history opened the video.** `VideoCard` has taken
  `onOpenChannel` since the feed learned this, the search screen was corrected
  for it a day later, and history — which was a tab then and is a page now — was
  never passed it. The charter's own words, now on their third screen:
  *"something did happen and it was not what they aimed at."*
- **Back from a channel always went Home.** Every other page in this app is
  reached from exactly one place, so `route = Route.Home` is right for all of
  them; a channel is reached from a feed card, a search result, the saved shelf,
  watch history and the watch screen, and sending all five to Home throws away
  the list somebody was reading.

`channelFrom` records where the page was opened from, and `openChannel` is the
**one** way to reach it — five call sites set the route by hand and four of them
would have forgotten the other line. The system back gesture reads the same
value, because it is one handler for the whole navigation state and this is part
of that state.

**One level, deliberately.** It is a `var`, not a stack: the only way to a second
channel is through a video, and opening a video leaves the route standing rather
than pushing onto it. A stack would model a history nothing here creates.

### And back from a channel slid the wrong way

The route transition reads its direction from `depth`, as `target >= initial`.
That worked while every page was reached from Home: one level in slides from the
right, and back reverses it. A channel opened from watch history is a pair at
*equal* depth, and equal counts as forward — so leaving the channel animated as
though it were another step in.

`Route.Channel` is depth **2** now, the only route that is, because it is the
only page reached from another page rather than from a tab. The fix belongs in
`depth` rather than in the transition: the direction is a fact about the pair,
and the pair was being described wrongly.

### The banner is gone again (2026-09-01)

Drawn a day earlier as a blurred, tinted ground behind the channel header, on the
argument that it costs no height. That argument was sound and the result was not:
a channel's banner is somebody else's composition, and 24dp of blur under the
page's own colour makes a smear whose only job is to sit behind a name that reads
perfectly well on plain ground. Reported in three words and they were right.

**`bannerPath` stays on the DTO and on the domain type.** It is what the gateway
sends and carrying it is the mapper's job; the decision not to draw it belongs on
the screen that would. That is also what makes drawing it again cheap, if a third
argument ever turns up.

## An ordering is a continuation (2026-09-01)

Reported again, with the right instinct attached: *"tao nghĩ là api ở mobile
sai"*. It was.

The gateway reads exactly one thing — `r.URL.Query().Get("pageToken")` — and this
app sent the ordering as `sort=` beside it, so every ordering was dropped in
silence and answered with the default one. The web app has always sent the sort
token **as the first page token**, and says why: *"that is how YouTube models it
— an ordering is just another continuation."*

Measured against the running server on `UCsT0YIqwnpJCM-mx7-gSA4Q`, the channel
whose orderings genuinely differ:

| | |
|---|---|
| `?pageToken=<popular>` | `GNZBSZD16cY, 36m1o-tM05g, …` |
| `?sort=<popular>` | the Latest list, unchanged |
| page two of that continuation | `A6Dkt7zyImk, …` — still Popular |

- **The wire has one slot; the app has two intentions.** *"Show me this ordering
  from the top"* replaces the list, *"show me more"* appends to it, and the
  screen has to keep them apart. So `channelPage(channelId, sortToken,
  pageToken)` keeps both and `channelToken` folds them at the edge, where shapes
  are allowed to differ. A cursor wins when there is one, because it already
  carries the ordering it was handed out inside — the third row of the table is
  that claim, measured rather than assumed.
- **A named function, not an expression in a request builder.** The same reason
  `wholeSeconds` is one: nothing in the type system catches a query parameter
  nobody reads — both are strings and both requests succeed with a 200 — so
  `ChannelTokenTest` holds it to the three cases without a server.
- **The lesson is about the conclusion, not the parameter.** A day earlier this
  was measured, found to answer identically for all three orderings, and written
  down as the gateway's problem. Trying `sort=`, `order=` and `sortBy=` was three
  spellings of a guess; reading the eleven lines of `handleChannelVideos` would
  have ended it. **When a request appears to be ignored, read the handler before
  varying the request.**

## The bookmark asks which collection (2026-09-01)

The bookmark wrote one bit — `POST /api/videos/{id}/pinned`, *keep this file when
the disk fills* — and there was nowhere to say **which** collection, so the
household could not keep music apart from news. Pressing it now opens a sheet.

### The database was built for this and the API was not

Migration `0015_playlists.sql` created `playlists` and `playlist_items` in
2024, with a `position` column whose comment already said it is *"appended to at
the end when somebody adds a video here"* — and above the catalog repository's
interface sat a doc comment for a `SetPlaylistItem` **declared nowhere**. The
gateway exposed two GETs. Nothing in either client could create a playlist, add
to one, or remove from one, and the running server answered `{"playlists":[]}`.

So the work is in the server repository first: four RPCs, four routes, and one
new read. That order is not a preference — neither client had anything to call.

- **`GET /api/playlists?videoId=` is the whole reason the sheet is one request.**
  Every row then carries `containsVideo`. The alternatives were costed and
  refused: `GET /api/videos/{id}/playlists` is a second request for a screen
  that is useless without the first, and merging on the client is N requests for
  one bit each. Without the parameter the flag is absent and every existing
  caller is untouched.
- **A `when` for the tiers, an `EXISTS` for ownership — and the ownership guard
  was wrong.** The first version of the add was
  `INSERT … SELECT $1, $3, COALESCE(MAX(position), -1) + 1 FROM playlist_items
  WHERE playlist_id = $1 AND EXISTS (…owner…)`. Measured against the running
  gateway, **it inserted into another member's playlist**: an aggregate SELECT
  with no GROUP BY returns one row however the WHERE went, so MAX of nothing is
  NULL and the position comes out 0. The rows come `FROM playlists` now, which
  makes "not yours" no row at all. The position is still computed inside the one
  statement, because two clients adding at once would otherwise pick the same
  number.
  - Measured after: add twice → one row; two videos → positions 0 and 1; another
    member → 404 on add, remove and delete alike; deleting the playlist takes
    its items (`ON DELETE CASCADE`).
- **Idempotent on purpose, both ways.** Adding what is already there and
  removing what is not are both success: the sheet can be saved twice, and a
  duplicate key surfacing as a failure would be the app reporting a fault where
  the outcome is exactly what was asked for.

### The sheet

`SavePlaylistSheet` over `GlassSheet` — an ordinary child of the root `Box`,
which is why `App.kt` draws it **last**, and why the sheet is hoisted there at
all: six screens open the same one.

- **Save applies the difference, one request per change.** Not one call carrying
  the final state: a tap is one or two changes, and an endpoint that takes the
  whole state is one that empties a playlist the day a client is wrong about
  what was in it. Unticking really removes — a tick that does not is a control
  that lies.
- **The first row is not a playlist.** It is the saved shelf, the pinned set,
  which is not a row in `playlists` — and *that* is why it cannot be renamed or
  deleted, rather than a rule invented for the UI. Modelling it as a `Playlist`
  with a made-up id would put a row in the list that no call can reach and make
  every call site remember which id was magic.
- **The pinned bit is passed in, not fetched.** The card that opened the sheet
  already knows it (`Video.saved`), and the watch screen's pill hands it out on
  the way in. A second request for a fact in hand is a slower sheet for nothing.
- **A new playlist arrives ticked.** Somebody who has just named a list for this
  video means to put it there; asking again is asking the same question twice.
- **An upstream result ensures first, and the *returned* id is what the adds
  use** — `SearchViewModel.openExternal`'s pattern. An empty id back is a
  refusal wearing a success's clothes, and adding with it would write rows
  naming no video, so it adds nothing.
- **`LIST_MAX_HEIGHT` is measured, not chosen.** At 280dp the Save button came
  up below the fold on a household with six playlists — the sheet caps itself at
  45% of the screen, and the title, the button and the home indicator's inset
  are the rest of it. 196dp is what is left.
- **Selected is a change of kind**, and the content colour follows the surface.
  That is the Like button's lesson and the Save pill's: six units of grey is
  invisible as a state, and white text on the inverted pane is invisible
  outright.

### The two pages, and one row in Settings

The **"Đã lưu" row became "Playlist"** — one row, not two. The shelf did not
disappear; it is the first row *on* the playlists page, which is where it
belongs once there is more than one collection.

- `Route.Playlist` is **depth 2**, like `Route.Channel` and for that entry's
  reason: it is reached from a page that is itself one level in, and at equal
  depths `target >= initial` reads leaving as going deeper.
- **Opening a video from a playlist passes the page's ids as the queue.**
  `WatchSession.queue` already existed for the channel page, so next and
  autoplay stayed inside the list with **no player code changed at all**.
- **A failed removal puts the row back**, unlike the feed's "not interested".
  That list is a ranking and the row is gone from the page either way; this page
  *is* the playlist, so a video still in it that is not drawn is the screen
  lying about its own contents.
- **The overflow is absent on the shelf** rather than present and refusing.

### The card menu no longer says "Saved"

The row's label used to follow `video.saved` — Save, then Saved. It is
"Lưu vào playlist" whatever the answer now, because a video already on the shelf
can still be wanted in a collection, and the old label would say the question had
been answered. The three per-screen `toggleSaved` methods went with it: the sheet
is the one writer of that bit, and `WatchViewModel.markSaved` only redraws the
pill from what the sheet applied.

**Upstream cards gained a menu with exactly one item.** They had none, on the
rule that a card whose actions mean nothing draws no dot — and one action does
mean something here.

## The alert is glass too, and one of them crashed the app (2026-09-02)

Reported in one batch after the first playlists build reached the phone. The
interesting half is not the alert; it is where an alert may be drawn.

### A sampled backdrop inside the recorded layer is still a crash

The charter already records this from the pull-to-refresh pane — *"a stack
overflow inside Skia's image-filter bounds walk. The filter contains itself and
the walk never ends"* — and it was paid for a second time here. `GlassAlert` was
written as the last child of each screen's own
`Box(Modifier.fillMaxSize().glassSource())`, which is exactly the node that
registers the layer every floating pane samples. Measured: pressing **Rename**
dropped the app to the springboard, twice, with nothing in the console.

The fix is the shape `PullGlass` already found: the alert is a **sibling** of the
recorded box, not a child of it. Two boxes, and the nesting is load-bearing.

The save sheet never had the fault because it is drawn from `App.kt`, outside the
recording — which is why the same material worked there and crashed one screen
over.

### Everything a question needs, rebuilt

`GlassAlert` is not `AlertDialog` for the reason `GlassSheet` is not
`ModalBottomSheet`: a popup layer has its own coordinate space and a sampled
backdrop in one reads the slice of the app from the top of the screen. So the
scrim, tap-outside, back, and both halves of the animation are written here.

- **`imePadding` goes on the centring box, not on the pane.** What has to move is
  the *space the pane is centred in*. Padding the pane keeps it centred on the
  whole screen and merely pushes it up at the end, which on a short phone leaves
  the field under the keyboard — the one thing an alert with a field must never
  do. Measured with the software keyboard up: the pane sits in the middle of what
  is left.
- **The caret goes to the end of a prefilled name.** A `String`-valued
  `BasicTextField` focuses at position **zero**, so the first letter typed into a
  rename landed in front of the word being edited — measured, "test" became
  "xtest". Only the caller knows where the caret belongs, so `GlassTextField`
  gained a `TextFieldValue` overload and the alert passes the selection.
- **Return confirms.** Without it the key dismisses the keyboard and uncovers the
  button that was always going to be pressed next.
- **The keyboard is asked for rather than waited for**, keyed on `visible`: a
  `FocusRequester` fired once at composition leaves every later opening without a
  cursor, because the composable stays in the tree between them.

### The sheet's "+" creates and adds in one press

Pressing it closes the sheet and opens the alert — two panes of glass over each
other, one asking which lists and one asking for a name, is two questions at once
and the lower one is not answerable. Saving **creates the playlist and puts the
video in it**: leaving the add to a later press of the sheet's own Save would
make a named-but-empty playlist the outcome of cancelling, and that press is not
even on screen. The new row is then ticked *and* part of the diff's baseline, so
pressing Save afterwards sends nothing about it.

**It is prepended, not appended.** The sheet's list is capped and scrolls, so
appending put a playlist somebody had just named below the fold — the whole point
of showing the sheet again is that they can see it happened. It is also the
server's own order, which is `updated_at DESC`.

### Four faults of state that outlives a route

`viewModel()` stores in the activity's store, which outlives the screen. That is
what makes the miniplayer possible and it is also what these four were:

- **A deleted playlist stayed on the page**, opened nothing, and was gone only
  after a restart. `PlaylistsViewModel` is hoisted into `App.kt` now and told
  which row went — told rather than refetched, because this side already knows
  the id and a round trip would draw the stale list while it ran.
- **Both playlist screens ask again on arrival, quietly.** A playlist made from
  the sheet on Home is otherwise missing from the page until the app restarts.
  Quiet because blanking a list that is already correct, to redraw the same rows,
  reads as a page that failed and recovered.
- **The playlists page's scroll is the caller's**, for the tabs' reason: a
  collection opens *over* it, so a `rememberLazyListState` inside it dies there
  and coming back put the list at the top.
- **`Route.Saved` is depth 2 now.** It is reached from the playlists page rather
  than from Settings, and `forward` is `target >= initial` — so at equal depth
  leaving it animated as another step inward. The third time this exact trap has
  been sprung, after `Route.Channel` and `Route.Playlist`.

### The modal glass is darker than the bars'

One tint was wrong for two jobs. A bar is an edge content passes *under*, and
being able to read the feed through it is what makes it glass. A sheet is a
surface somebody stops at and answers, and at the bars' 0.75 the thumbnails
behind it competed with its own rows. `TINT_MODAL` is 0.90 — then 0.95, because
the reference given was the player's settings sheet, which is this same material
over a page that happens to be almost black. The rim and the lens still read at
the edges, which is what keeps it a pane rather than a panel.

The sheet also takes **62% of the screen** rather than the player's 45%: that one
is two switches over a video that must stay the subject, and this one is a list
somebody scans. At 45% a household of twelve collections showed three.

**The rows carry a round, centre-cropped picture** — the miniplayer's window and
its reasoning, since a 16:9 frame fitted into a circle is a stripe with two blank
caps. The saved shelf has no first video, so it draws its own bookmark; a
playlist with nothing in it yet draws the collection mark rather than an empty
grey circle.

## A sheet that was never drawn, and the tabs change hands (2026-09-02)

### The save sheet lived inside the watch session

Reported from the phone: a card's menu → *Save to playlist* did nothing, and
opening a video afterwards made the sheet rise on its own.

`SavePlaylistSheet` was written inside `if (session != null && browsing)` — the
branch that exists only while something is playing. With nothing playing the
press set the target and there was **no parent to draw it**; opening a video then
composed that branch with the target still set. It is a sibling of that branch
now, the last child of the root `Box`. Six screens open this one sheet and none
of them is about a video that happens to be playing.

### A recording inside a recording is a segfault, and now it cannot happen

Moving the playlists page from Settings to the tab bar crashed the app on sight:

```
EXC_BAD_ACCESS  SkRecordNoopSaveLayerDrawRestores → SkRecordOptimize
                → RenderNode.endRecording → LayerBackdropNode.draw
```

The page carried `glassSource()` because it *was* a route, and `AppShell` already
records every tab's content — so the same composable was correct in one place and
fatal in the other. The charter already recorded the sibling shape from
`PullGlass` and `GlassAlert`; this is the same rule failing in a new direction,
and the third time it has been paid for.

**So the rule is enforced rather than remembered.** `AppShell` provides
`LocalGlassRecording` around the tab it draws, and `glassSource()` is a no-op
when something above is already recording. A screen keeps asking whatever it is
used as, and the second ask does nothing.

### Playlists is a tab; subscriptions is a row in Settings

They swapped places. Both are lists somebody scans for one name; the difference
is how often — a household opens its own collections many times a sitting, and
opens the list of who it follows when it is looking for a channel, which is what
a menu of answers is for. New uploads from those channels already have a fixed
share of Home, so nothing about the feed changed by moving it.

- **`onBack` is nullable on the playlists page.** A tab is not reached from
  anywhere, so an arrow there leads nowhere — the setup screen's rule, and the
  same flag decides the content padding, because a tab ends above the tab bar and
  a page does not.
- **Back from a playlist or the shelf returns to the tab**, not to a route that
  no longer exists.
- **The tab icon is stroked, not `PlaylistIcon`.** That one is filled, drawn for
  a badge over a picture; a filled glyph beside two stroked ones is the icon
  fault this app has already had three times.

### The glass grew a size, a shape and a colour

- **The sheet floats.** `GLASS_MARGIN` at the sides and `max(navigationBars, 16)`
  under it, so it is inset like the three bars rather than welded to the bottom
  edge — and its corners are rounded on all four.
- **`PANEL_RADIUS` is 32dp and is the default** for anything that is not a
  capsule: the sheet and the alert. It is **concentric** with an iPhone 16e's
  47.33pt display corner across that 16dp margin — a radius of 47.33 inside a
  16dp inset draws a corner fatter than the phone's, and the gap then pinches at
  the corners and opens along the edges.
  - `GlassRadius.menu` is the one exception at 28dp, because a menu is narrow and
    the curve that reads as generous across a 390dp sheet arrives while the first
    row's text is still there.
- **The one call to action is the brand's red.** `GlassButton(primary = true)`
  used to wear the inverted surface, which is what *selected* means everywhere
  else in this app — so a button said "this is on" rather than "press this".
- **`GlassPill` is the design system's pill**, moved out of `WatchActions` when
  the playlist page needed the same one. Play all and Shuffle are two of them,
  neither louder than the other: they are two equal ways into one list, and a
  filled button on either would call the other a fallback.
- **Shuffle is an ordering, not a mode.** `queue.shuffled()` is handed over *as
  the queue*, so next and autoplay stay inside the shuffled order — a random
  first video followed by the list in its own order is what "shuffle" means to
  nobody. Nothing in the player changed.

### A playlist row says it is a playlist before it is read

The reference was YouTube's own card: a strip of the picture behind showing above
the thumbnail, and a small dark badge in the corner. The badge is
`BadgeBackground` — the same black 0.80 a video card's duration wears, because
two badges over two thumbnails in one list must not be two materials.

The saved shelf gets no strip: it is one set, not a stack of collections.

### The detail pages had two headings between them

`DetailScaffold` drew the title *beside* the arrow while Saved, History, a
channel and the search results all put a `ScreenTitle` at the head of their list
under a floating `DetailBack`. Two screens out of five in the settings menu
therefore looked like a different app. The scaffold now does what the other four
do, and `DetailTopRow` is gone.

## The chip for what was missed (2026-09-02)

Home mixes everything into one ranked page, so a new upload from a followed
channel competes with the rest of the library. **Bỏ lỡ / Missed** is a standing
answer to one question: what did the channels this household follows post in the
last day that nobody has watched?

The work was in the server repository first, because there was nothing to call —
`GET /api/feed/missed`, and its charter entry holds the ranking decisions. What
belongs here:

- **Its own repository method, not a topic.** `feed(topic =)` asks the gateway
  for the household's mix; this is a different endpoint answering a different
  question, and the mapper is the same because the gateway deliberately answers
  in the same shape.
- **`Chip.Missed` is not a `Category`**, exactly like `Chip.Live` and for both of
  its reasons: the server answers it from another endpoint, and **the chip is
  absent when the answer is empty**. "Nothing was missed" is a true and useful
  answer, and it is said by the chip not being there rather than by a blank grid.
- **One request, two jobs.** `missed()` is asked on every load — that is what
  decides whether the chip exists — and when the chip is the selected one, that
  same answer *is* the page. Nothing is fetched twice, and the two can never
  disagree about what is in the list.
- **A failure there leaves Home standing.** It is asked to decide whether one
  chip is drawn, and a feed that will not render because of that is a screen lost
  to a decoration.
- **The window is the server's**, read from its config per request. The app sends
  no `hours`: a number the app carries is a number that needs a release to change.
- `loadMore` is the one place the kind of chip decides where a page comes from.
  Everything else reads a token it was handed.

**The refresh gesture is answered on the server.** The app sends no page token on
a load, and the gateway mints a new rotation for the channel round-robin each
time — so pulling the list down leads with a different channel while every
channel still gets a row before any gets a second. Nothing on this side changed
to get it.

## What a finger gets back, and a mark for the app (2026-09-02)

### Glass moves when it is touched

Every control here is a pane of glass and pressing one did **nothing at all**:
`indication = null` everywhere, because Material's ripple is ink spreading
through paper and this app is not made of paper. That removed the wrong answer
and left no answer — a button with no acknowledgement is one people press twice.

There is no library for this. No Compose Multiplatform package draws an
iOS-26-style press, and the version of `backdrop` this project is pinned to
cannot move — 2.0.0 wants `compileSdk 37`, which is past what AGP 8.11.1
supports, and AGP cannot move because 9.x is incompatible with the KMP plugin.
So it is written here, on the library already in use.

- **`drawBackdrop` takes lambdas for everything** — shape, effects, highlight —
  and they are read at *draw* time. A press therefore costs a redraw and no
  recomposition, which on a chip row is the difference between 2% of movement
  and re-composing a `LazyRow` item at 120fps.
- **`GlassPress` is a holder, not a modifier**, because two things read it from
  two places: the layout scales the node and the *material* deepens its lens.
  One object is what keeps the halves in step.
- **Two springs, not one.** Pressing is quick and damped — meeting a surface;
  releasing overshoots — a sheet under tension let go. One symmetric curve reads
  as an animation playing rather than as a material responding.
- **Painted surfaces brighten instead**, since paint cannot refract.
- **`pressableGlassControl` and friends fold the material, the squash and the
  click into one modifier.** Written apart, the next control written gets the
  material and no press — which is exactly how fifteen of them ended up silent.
- **Measured**: holding the Share pill takes it from mean 0.436 to 0.486 while
  the Save pill beside it does not change by a single pixel. On the tab bar, the
  held item differs by RMSE 0.055 against 0.003 for its neighbours.

Cards keep their own 0.98 spring and are deliberately untouched: a card is a
picture, and that number says "the touch landed here", not "this is a button".
The player's controls over the video are untouched too — on iOS 26 they are
drawn by SwiftUI, so a Compose squash would show on Android only.

### The overflow menu is real glass now

It was `DropdownMenu` with a painted surface, and the two reasons written down
for that were both true and both about *where a popup draws*: its own coordinate
space reads the wrong slice, and its anchor sits inside the recorded layer where
sampling is a segfault. Neither is a fact about menus. So the menu moved to where
the sheets and the alert are — an ordinary child of the root `Box` — and
`MenuHost` carries the one open menu and the rectangle of the button it hangs
from. `menuSurface` and `DropdownMenu` are gone from the codebase.

- **The dismiss watcher is a modifier on the root, not a full-screen sibling.**
  Not consuming the event is not enough: Compose hit-tests siblings in reverse
  draw order and **stops at the first one hit**, so a node covering the screen
  takes the gesture from everything beneath it whether it consumes anything or
  not. Reported as the menu blocking the scroll, and measured — menu closed,
  feed motionless. An *ancestor* sees the Initial pass first and the list still
  receives it: one is a lid, the other a doorbell.
- **It grows from the button**, `TransformOrigin` computed from the anchor, so it
  is correct when the pane flips above rather than below.
- **Rows are 40dp with the pane carrying 10dp**, because a label centred in a row
  leaves half a row above and half below — so *between* two labels is a whole
  row's leftover and at an edge it is half of one. Measured before: 37dp against
  19dp, reported as uneven padding. And rows fill the pane's width: one that
  answers only where the letters are is one people press twice.

### The sheet's frame, measured off the platform

A screenshot of iOS's share sheet (591×1280, 1.5 px per point) puts its left edge
at x=14 and its right at 577 of 591 — 9.3pt each side — and its bottom edge
10.6pt above the screen. So `SHEET_MARGIN` is 10dp, **even on all three sides**;
the home indicator is cleared *inside* the pane instead. The corner follows: the
same screenshot's arc is ~35pt, which is 47.33 − 10 — the platform draws its
sheet concentric with the display, exactly the rule this app used for 32dp when
the margin was 16.

### Two bugs the phone found

- **A channel's uploads come from YouTube, so most have no catalogue row** — and
  pressing one navigated to a watch screen that answered *"gateway answered 404
  for /api/videos/bnNMULP-Ftc"*. `ChannelViewModel.openVideo` writes the row
  first and opens the id the server answers with, which is `SearchViewModel`'s
  path for the same reason. Measured on the reported video: `POST
  /api/videos/external` → `{"videoId":"bnNMULP-Ftc"}`, then 200 and an HLS
  stream.
- **The two "fetching this one" overlays were different spinners.** One
  composable now, `OpeningOverlay`: the search results and the channel page have
  the same state for the same reason and must not look like two apps.

### The app has a mark

The web app's own favicon — a house with a play in it, and its comment says why
it is not YouTube's rounded rectangle: that is a trademark rather than a layout.
iOS gets a 1024 asset catalogue entry, inset to 75% because a favicon read at
16px runs to its edges and an app icon is masked. Android gets an **adaptive icon
as a vector** rather than ten PNGs, with a monochrome layer for Android 13's
themed icons.

## Five from the narration, the lock screen and one changed tab (2026-09-02)

### A slot with no slack, and a client that starts late

Reported as every narration line being cut short. Neither half was wrong on its
own, and together they lose the end of every sentence.

The server fits each clip's audio to the gap before the next line —
`tempoFor` stretches it to fill the slot exactly — so **there is no slack in the
slot at all**. The client then started a clip up to a tick late and had it
replaced by the next one exactly on time, so the tail lost precisely what the
start had cost: the 250ms tick, plus fetching a WAV over the LAN.

- **Fixed on the client, because that is where the delay is.** Making the server
  fit into 92% of the slot would have worked by speaking faster to pay for
  something slow somewhere else, and would have meant regenerating every clip
  already cached.
- **`NarrationHost.prepare(url)`, and two players used in turn.** One player
  cannot buffer the next line while playing this one — loading a new item is
  what stops the current one, on both `ExoPlayer` and `AVPlayer`. So the clip
  after this is prepared on the idle player and starting it is a swap.
- **One ahead, not a queue.** A platform holding several is a platform deciding
  when they play, which is the one thing `Narrator` exists to keep in one place.
- **The tick is 100ms**, and `nextClipAfter` reads from the playhead rather than
  from the clip now speaking, so a seek lands on the right answer with no
  special case — the reasoning that makes the whole loop poll rather than
  schedule.

`NarrationClip.durationSeconds` is no longer what stops a clip. Its comment said
ducking must end when the line's time is up rather than when its file stops;
that is right about ducking and was wrong as the rule for the audio.

### The narration was read one sentence ahead, and it was the server's

Recorded here because it was diagnosed from this side and reported as an app
fault. `services/translate_server.py` asked the model for N numbered lines and
checked only that N came back; a model that merged two cues into line 1 repeated
a line to keep the count, and from there every cue carried the next cue's words.
The server's own changelog holds the measurement. **Nothing in this app was
wrong**, and the two clients differed only in that the web app had already been
fed the same cache.

The lesson worth keeping is the shape of the first fix considered: numbering the
lines by hash instead of by position. It would have changed nothing — the model
returned every number correctly and put the wrong text under it. **A check on
the envelope cannot catch a fault in the contents.**

### A screen that changes what it is used as loses the two-box trick

Pressing "+" on the playlists tab killed the app. The alert was already wrapped
in the two boxes this charter prescribes — a sampled backdrop drawn *outside*
the node that records the layer — and that arrangement is only load-bearing
while the screen records its own layer. As a **tab** it is composed inside
`AppShell`'s recording, where `glassSource()` is deliberately a no-op, so both
boxes were inside the layer the alert would sample and Skia's image-filter
bounds walk recursed until the stack went.

`PlaylistNameAlert` is drawn from `App.kt` now, beside `SavePlaylistSheet`, for
exactly the reason that sheet is. **The rule is not "wrap it in two boxes", it
is "draw it outside every recording"** — and the two are the same sentence only
for a route.

### `MPRemoteCommandCenter` is process-wide and its targets accumulate

Play video A, background it, play video B, then press Play on the lock screen:
**both were heard.** `NowPlaying` had a `registered` flag, which stops one
instance registering twice and says nothing about a second instance registering
beside it — and nothing ever removed a handler. Two players, eight targets, one
button, two answers.

`resign()` removes this instance's own handlers and is called from `release()`
as well as `stop()`. That is the one place the release/stop split does *not*
apply: releasing hands back this app's hold on the picture while the sound
carries on, but a player that has let go must not still answer the lock screen.

### The lock screen had no scrubber, and a comment claimed otherwise

`describe()` runs the moment the item is handed to the player, when the duration
is still zero — and a zero duration is written out as `MPNowPlayingInfoPropertyIsLiveStream`,
which is how iOS is told there is nothing to scrub. The comment beside it said
*"`progress` corrects it on the first tick"*. It did not: `progress` sent the
elapsed time and the rate and never the length. So every video was a live stream
with no length for its whole duration, and the lock screen offered no seek.

**A comment that describes what another function does is a claim about code
somebody else can change.** The length now travels on every tick beside the
position, where the two cannot disagree.

- **The artwork is fetched, reversing the decision recorded above.** *"A lock
  screen with a title and no picture is complete"* does not survive contact with
  the real thing — every other app has one, and its absence reads as an entry
  that failed to load. The objections it was refused on are answered rather than
  ignored: the fetch is asynchronous, a failure leaves the text untouched, and
  "unreachable off the house wifi" is equally true of the video.
- **A picture that lands late is only applied if it is still the right picture.**
  A viewer can press next while it is in flight, and without the check the lock
  screen shows the previous video under the new title.

## A pass that begins where the viewer is (2026-09-03)

Reported by comparing the two clients: on the web, seeking to 1:20 and turning
narration on starts translating and speaking **at 1:20**; on mobile it always
started at 0:00, so the first thing heard was the opening of a video the picture
had long left behind. A pass takes minutes, and every one of those minutes was
being spent on lines already gone past.

The endpoint had no way to say otherwise — `runNarration` ran cue 0 to the end,
full stop. So the work is in the server repository first, again, for the reason
it was the last two times: there was nothing here to call.

- **From the position to the end, then back for the beginning.** Not a filter,
  and nothing is skipped: the earlier half is wanted by anybody who seeks
  backwards or watches it again tomorrow, and by then it is already paid for.
- **`start(videoId, fromSeconds)` has no default.** A caller that omits it is a
  caller that has silently asked for the beginning, which is the exact fault
  being fixed — the lesson `startAtBeginning` cost, applied before it could be
  paid for a second time.
- **A seek retargets a running pass, and the threshold lives on the server.**
  The app asks again on every seek; the gateway answers a request for a place it
  is already working from by doing nothing. Putting a "far enough" number on
  both sides would be two rules that can disagree about what far means.
  - Thirty seconds is what separates *skipping* from catching a line again. A
    nudge of the bar must not reorder a pass.
  - **The clips survive a retarget.** The client replaces its whole list from
    every poll, so emptying `Clips` on the server would silence a narration that
    is playing perfectly well. What resets is `Done`, which counts this run.
  - **A cancelled run must not write over its replacement.** It is between two
    cues when the cancel lands, and every registry write would otherwise report
    the *new* pass as idle. A generation number on the pass is what each
    goroutine checks before touching anything.
  - **The manifest is kept sorted by start, one clip per cue.** A retargeted pass
    walks the cues in a different order and some of them twice. `clipAt` scans
    and does not care; `nextClipAfter` takes the *first* clip starting after the
    playhead in order to buffer it, and on an unsorted list that buffers the
    wrong file — which is the fault the buffering was added to fix.

## Double tap to jump, and the tap it must not steal (2026-09-03)

- **One `detectTapGestures` carrying both, not a `clickable` beside it.** Two
  recognisers each see the first tap, so the controls would appear *and* the
  video would jump. That is the same shape as the seek bar's rule — two
  `pointerInput`s there because the gestures are genuinely different — and the
  opposite conclusion, because here they are the same gesture read two ways.
- **The cost is stated rather than hidden: showing the controls now waits ~300ms**,
  the double-tap window, because until it expires nobody knows which gesture this
  was. That is what the reference does too, and it is the price of the two never
  firing together.
- **A double tap does not touch the controls.** Double-tapping a bare picture
  jumps and leaves it bare; showing the controls would put the transport discs
  under a finger that is still tapping — and the third tap of a run is exactly
  the one somebody is making when they mean to keep going.
- **The badge accumulates, and only in one direction.** Four taps on the right is
  one request for forty seconds; a badge flashing "10" four times leaves somebody
  counting flashes. A tap on the other side is a new intention rather than twenty
  seconds off this one.
- **How long it shows and how long it may be added to are two durations.** The
  fade is 260ms and the run stays open for 700, so a badge on its way out can
  still be caught. Tying them together makes a total that cannot be reached.
- **The ripple takes no pointer events.** It is drawn over the picture while a
  finger is still on it, and anything there that consumed a touch would eat the
  next tap of the run.
- **One arrow, mirrored.** Two vectors for a shape that must stay identical is
  two places for it to stop being.
- **Which side was tapped is stored, not derived from the sign of the jump.**
  Hiding the badge sets the seconds to zero, and zero is not positive — so a
  derived side flipped to *left* for the whole of the fade-out, and a forward
  jump ended by darkening the wrong half of the picture. The side has to outlive
  the number because it is still being drawn after the number has gone.

  The same shape as the lock screen's `IsLiveStream` one day earlier: a fact
  computed from another fact, where the source's edge value means something the
  derived one reads as an answer.

## Closing a video stops the server spending on it (2026-09-03)

`NarrationRepository` had `start` and `state` and no way to say stop, so
pressing the close button ended the *polling* and left the gateway translating
and speaking to the end of a video nobody was watching. On a three-hour film
that is hours of model calls and speech for two minutes of viewing. The route
to cancel had existed all along; nothing here called it.

That was not a decision anybody made — it was the shape of a missing method —
and the line it should follow was already drawn one layer down.

- **Only the close button.** `stop()` on the player means the viewer is done;
  `release()` means this screen is done and the sound carries on. Narration
  takes the same split: switching the toggle off does not cancel, because the
  pass is writing lines to disk that the next viewing would otherwise pay for
  again, and shrinking to the miniplayer does not cancel, because that is still
  watching.
- **Nothing is lost.** Everything translated and spoken is on disk and skipped
  by the next pass. What ends is the work still to come.
- **`NonCancellable`, and the reason is a fact about the caller.** This request
  is sent at the exact moment the screen goes away. `viewModelScope` survives
  that *today* only because the watch ViewModel is held in a `remember` and
  nothing calls `clear()` on it — which is the wrong thing for a request to
  depend on. Without it, the day this moves into a `ViewModelStore` the server
  carries on spending and nothing anywhere says why.

### And the fault reported as "seek does not start narration" was a stale binary

Measured before changing a line: the gateway answering on :8180 was built
**2 Sep 15:37**, and `?from=` was committed **3 Sep 11:33**. The old binary read
no such parameter, saw a pass already running, and returned it — so every seek
did nothing, exactly as reported, with correct code on both sides.

Rebuilt and swapped the gateway process alone, reusing the running one's
environment. Measured after, against the library:

| | |
|---|---|
| `?from=600` | first clip at **599.5s** |
| 600 → 610 | no reorder; `done` carries on 123 → 139 |
| → 1800 | reordered; nine clips around 1800 within 14s |
| the manifest | still sorted, and the 136 clips already made were kept |

**A version is part of the measurement.** Two days were nearly spent reading
correct code because nobody asked what was actually running.

## A live broadcast has captions and no end (2026-09-03)

The note above said a broadcast has no caption file. Measured, that is false:
YouTube publishes automatic captions for some live streams and not others, and
what came back was the words being spoken.

| stream | automatic captions, while live |
|---|---|
| Al Jazeera English `gCNeDWCI0vo` | **`en`, vtt** |
| Sky News `YzWg-1a-uZA` | none |
| a 24/7 music stream `jfKfPfyJRdk` | metadata refused outright |

Pulling Al Jazeera's returned 85 KB of real speech — and it arrived as
`frag 365/720` with four minutes to go, because it is not a file being
downloaded. **It is a feed keeping pace with the broadcast**, a few seconds of
speech per fragment.

So the reason narration is refused for a broadcast is not that there is nothing
to read. It is that **three things the pass is built on are missing**, and each
would be missing even with a perfect transcript:

- **No zero.** `X-TIMESTAMP-MAP=LOCAL:00:00:00.000,MPEGTS:8478079648` — the
  times count from when *this listener* started, not from when the broadcast
  did. Every cue index, every resume position and every clip's `startSeconds` is
  an offset from a beginning that a live stream does not have.
- **No next cue, so no slot.** `slotFor` is the gap to the line that follows,
  and that line has not been said yet. Without it there is no tempo to fit the
  speech to, which is the whole mechanism that keeps a spoken line inside the
  gap it belongs in.
- ~~**The text rewrites itself.**~~ **Wrong, and corrected the same day.** That
  was measured on yt-dlp's *concatenated* output, which is the VOD auto-caption
  format, not what a live segment contains. Read from the segments themselves,
  consecutive ones do not revise each other: a cue that spans a boundary is
  **split**, appearing at the end of one and again at the start of the next with
  the same words — `"shows the aftermath of"` at 3→5s and then at 0→1s. So the
  join is a de-duplication, and the real third obstacle is smaller than the one
  written here: **the lines arrive as fragments**, not sentences, and
  translating "shows the aftermath of" on its own is what machine translation
  handles worst.

**Narrating a broadcast is therefore a second architecture, not a parameter on
this one**: follow a cue feed, translate each line as it settles, speak it at a
default tempo because there is no slot to fit, and accept running a few seconds
behind the original — which is simultaneous interpreting, and is not what the
pass does. Recorded as designed-against rather than forgotten.


## Narrating a broadcast (2026-09-03)

Built after the entry above recorded why it could not be, and one of that
entry's three reasons turned out to be measured from the wrong place. What
stood was decisive enough on its own: a broadcast has no zero and no next cue.

### The feed is a playlist, which is why this was possible at all

The load-bearing measurement, and it arrived after the design questions had been
settled — reversing one of the answers. YouTube's live caption "URL" is a
**rolling HLS playlist**, the same shape `live.go` already proxies for video:

```
#EXT-X-TARGETDURATION:5
#EXT-X-MEDIA-SEQUENCE:616251
#EXT-X-PROGRAM-DATE-TIME:2026-09-03T11:55:35.032+00:00
```

- **`EXT-X-PROGRAM-DATE-TIME` is an absolute wall clock**, and the *video*
  playlist carries one too. The gateway rewrites only address lines and passes
  every `#` tag through, so it reaches the player untouched.
- So the time base is two additions and no presentation timestamps:
  `segment(sq) = PDT + (sq − MEDIA-SEQUENCE) × EXTINF`, and a cue's clock is its
  segment's plus its own offset — cue times inside a segment run 0..5s relative
  to it. Confirmed independently: consecutive segments' `X-TIMESTAMP-MAP` values
  differ by **450000** ticks of a 90 kHz clock, exactly the five seconds the
  playlist claims.
- **The earlier design gave up on anchoring and was wrong to.** It had concluded
  the feed carried no absolute time, having only seen `X-TIMESTAMP-MAP`, which
  counts from when this listener started. Anchoring on the clock costs one small
  platform call per side — `AVPlayerItem.currentDate()`, and ExoPlayer's
  `windowStartTimeMs` plus the position — and avoids reaching into PTS, which
  would have cracked the seam §3 exists to keep.

### What the pass does differently

`runLiveNarration` is beside `runNarration`, not inside it. Every step of the
recorded pass is indexed against a caption file that exists in full.

- **A clause waits for the clause after it.** The gap between their starts *is*
  its slot, and without a slot there is no tempo — the whole mechanism that
  keeps a spoken line inside its gap. One clause of latency, bought knowingly.
- **A line further behind than 25 seconds is dropped, not queued.** Translation
  and speech can fall behind a broadcast, and a queue that drains slower than it
  fills never recovers. Same judgement as `tempoFor`'s `errTooFast`: one line
  lost beats two spoiled.
- **Clauses, not cues.** Live captions arrive as fragments, so `clauseBuilder`
  and `firstClauseBoundary` are reused exactly as the recorded path uses them.
- **The manifest gained a clock, not a second manifest.** `startsAtUnixMillis`
  is set for a live clip and `startSeconds` for a recorded one, and
  `narrationClip.order()` sorts by whichever is present — the sort matters
  because `nextClipAfter` buffers the *first* clip after the playhead.
- **`translateLines` and `spokenClip` were split out** of the recorded path so
  both callers share one cache partition and one tempo rule rather than growing
  a second copy that drifts.

### Two decisions about cost

- **The toggle is absent, not disabled, when a broadcast has no captions.** The
  server answers `liveCaptions` on the stream response — it genuinely varies,
  and a control that fails on press for half of live streams is the dead button
  §5 of the server charter refuses. A disabled switch invites a second press.
- **A remembered preference does not start a broadcast narrating.** A recorded
  pass ends; this one does not, so a switch left on from yesterday would
  translate and speak for as long as the stream stayed open.

### Measured, and it reversed the placement

Run against Al Jazeera English on air, the pass produced Vietnamese from live
English — and the two numbers beside the first lines settled a question the
design had got wrong:

| | |
|---|---|
| first line, behind the moment it was said | **33s** |
| second | **44s** |

That delay is not a fault to tune away; it is the sum of the design. A clause
runs about eleven seconds, the clause *after* it must begin before there is a
slot, then translation and speech. Thirty seconds is the floor.

**And a viewer of a broadcast sits at the live edge, which is *now*.** A clip
whose window closed twenty seconds ago never contains the playhead, so matching
on the wall clock plays nothing at all — the placement was correct and
unusable, right for the one viewer who has seeked back into the DVR window and
wrong for everybody else.

So a broadcast's lines are **said in turn as they arrive**. That is simultaneous
interpreting, which is what narrating live speech has always been: the voice
runs behind the picture and does not catch up. `startsAtEpochMillis` still
decides the order and what is new; it no longer decides the moment, and
`videoEpochMillis` was removed from the port rather than left as a reading
nobody takes.

- **The queue skips rather than trails.** A phone in a pocket for two minutes
  comes back to a pile, and reading it in order puts the voice further behind
  with every line. Anything more than 30s behind the newest line is passed over
  — the same judgement the server makes when it drops one that arrived late.
- **The countdown is in ticks, not on a clock.** The tick is the only time this
  class has, and a wall clock inside it would be a second idea of "now" that
  every test would have to fake separately.

### Two faults the first run found

- **A caption playlist is not a thirty-second window.** Measured: **2880
  segments**, four hours of DVR. The first poll read all of it, produced 203
  clauses, and then worked through them one at a time while the feed ran away.
  A pass now places itself at the live edge and reads nothing from the first
  playlist — the recorded pass's "start where the viewer is", arriving from the
  other direction.
- **A backlog must never block the poll.** Stale lines are dropped in one sweep
  before any request is made, and at most one line is spoken per poll. Reaching
  a stale line only after translating the ones in front of it is how a pass that
  has fallen behind stays behind.

### And the test that flattered the code

`TestFeedJoinsACueSplitAcrossSegments` was written with a full stop in its
sample text — one that does not exist. **YouTube's live ASR carries no
punctuation at all**, so `firstClauseBoundary` never fires and every clause is
closed by the word count instead. Inventing the data made the test pass on a
path the real feed never takes.

## A repeated row is a crash, not a repetition (2026-09-06)

Reported as: on the Missed chip, scrolling far enough closes the app on its
own. It was not memory and not the glass — 190 driven swipes on the simulator
never fell over, and the machine's own footprint sat flat at ~360 MB.

The phone's crash report is what settled it. `xcrun devicectl device info files
--domain-type systemCrashLogs` lists a device's `.ips` files and `device copy
from` pulls one off, which is worth writing down on its own: two days earlier
the only crashes anybody had read were this Mac's simulator ones, and they were
from an instrumented build nobody was running any more.

```
exception: EXC_CRASH / SIGABRT          (not EXC_BAD_ACCESS, so not Skia)
lastExceptionBacktrace:
  kfun:androidx.compose.foundation.lazy.LazyListMeasuredItemProvider#getAndMeasure
  kfun:androidx.compose.ui.layout.LayoutNodeSubcompositionsState.Scope.subcompose
```

An unhandled Kotlin exception thrown **out of `subcompose` while measuring the
list** — which is what a `LazyColumn` does when a key arrives twice.

- **The server is not wrong.** `/api/feed/missed` pages by offset, so a video
  ingested between two requests shifts the window and hands back a row that is
  already on screen. Measured against the running gateway at 13:00 the seven
  pages were clean, which is why this only ever happens while a scan is running
  — reported at 07:18 and again at 07:19, and never since.
- **`loadMore` was `current.videos + it.videos`.** A list that is keyed is a
  promise of unique keys, and appending two pages the caller has not compared
  is making that promise without checking it. `appendNew` keeps the row already
  drawn — somebody may be looking at it — and drops the repeat.
- **Both feeds that append had it**, Home and the channel page, and the search
  screen's upstream half now has `distinctBy` for the same reason: those rows
  come from yt-dlp, which this app does not get to promise anything about.
- The regression test is at the ViewModel, not the list: the invariant is
  *state has unique ids*, and it is checkable in milliseconds without a
  measure pass. It was red before the fix — `[one, two, two, three]`.

## The miniplayer answers a finger, and CoreAnimation was in the way (2026-09-06)

Reported in one sitting: the bar acknowledges nothing when it is pressed, its
round window sits off-centre, it is a different height from the tab bar it rests
on, the two buttons are too far apart, and the video crops "like an animation"
during the drag — carrying on after the finger has stopped.

### The window was never off-centre by clearance, it was just off-centre

`MINI_THUMB_START` was 14dp against `MINI_THUMB_PAD`'s 8, and the comment
justifying it was sound about the wrong shape: a true capsule's left edge curves
away from the corners of anything reaching its top and bottom, **so a square
would be clipped**. This is a circle. A circle of radius `H / 2 − p` centred on
the capsule's own left arc centre is *concentric* with that arc — the gap is
exactly `p` the whole way round and nothing is clipped — and its bounding box
therefore starts `p` from the left. So the six extra units were not clearance.
One `MINI_THUMB_PAD` for all four sides now.

- **The right end is an arc too, so what mirrors the window is its *centre*.**
  The two buttons were 48dp boxes around 22dp glyphs, which left the X's glyph
  13dp from the capsule's edge against the window's 8, and 26dp of nothing
  between the two glyphs. `BAR_ROW_END` is written as the subtraction that puts
  the last glyph's centre the same distance from the right as the window's is
  from the left, so the two sides cannot drift apart.
- **44dp wide and still 48 tall.** The row has width to spare, and 48dp of
  *height* is what makes a near miss unlikely in the direction a thumb strays —
  the gear on the player learned the same thing from the other side.
- **`MINI_HEIGHT` is `Size.topBar`.** It was 64 against the tab bar's 56, and
  eight units between two panes sharing an edge is the seam these same two bars
  were unified to remove once already, in tint rather than in height. `MINI_GAP`
  moved to `Size.miniGap` so `Size.miniPlayer` is built from both — the charter
  records the web app learning four times that a bar's height belongs in one
  place, and this is that rule applied to the space *around* one.

### The title scrolls, and only when it has to

`basicMarquee` measures the text against the space it was given and animates
nothing when it fits, so the condition is the layout's rather than a boolean
this composable would have to keep in step with the width. The channel keeps its
ellipsis: two lines travelling the same way inside a 56dp bar is two things
asking to be followed.

### The press, and a knock rather than a tick

`pressSquish` on the capsule and on each button, each with its own
`MutableInteractionSource` so a press on pause does not squash the bar behind it
— pressing pause has to look like pressing pause. The haptic is
`rememberLandingKnock()`, not the tick: `Haptics.kt` draws that line as
*arrival* against *a value moving through positions*, and nothing here is being
chosen from several.

**The squash on the bar is unverified.** `idb ui tap --duration` does not hold a
touch — proved by raising `PRESS_SQUASH` to 20% and measuring: neither the bar
nor a chip moved by a single pixel while held, and a chip certainly squashes. So
whether the native video surface follows a `graphicsLayer` scale is still open,
and `WatchScreen`'s own comment is the reason to doubt it: *"a scaled interop
layer is not a resized one"*.

### A quarter-second animation nobody wrote

`playerLayer` is a sublayer this file adds with `addSublayer` — **not** a
`UIView`'s backing layer. UIKit switches CoreAnimation's implicit animations off
for the second kind and not the first, so every `setFrame` here started a
default **0.25s** animation to the new value. The drag resizes the view on every
frame, so every frame began a fresh quarter-second animation toward a target
that had already moved: the picture *eased toward* the finger instead of
following it, and carried on easing for a quarter of a second after the finger
stopped. Reported exactly that way, and confirmed by the fix.

`withoutImplicitAnimation` wraps the two `setFrame` sites and `videoGravity`,
which animates for the same reason.

- **Compose had the geometry right the whole time.** `dragOffset` is one to one,
  `travelProgress` is linear and `lerp` is linear, each with a comment saying
  why. Nothing in Kotlin was interpolating anything; a layer below it was.
- **The lesson generalises past this file**: any `CALayer` added by hand carries
  implicit animations, and a layer driven by a gesture must have them off. The
  symptom is not a wrong value, it is the right value arriving late — which
  reads as jank rather than as a bug.

### The measurement that could not be made, recorded as such

No automated loop caught this. `idb` cannot hold a touch mid-drag; a recording
of the expand gesture was contaminated because autoplay had moved to a video
still loading, so the black frames in it were a load rather than a lag. What
identified the cause was reading for a mechanism that explains **both**
symptoms — the lag *and* the tail after the finger lifts — and only the implicit
animation does. A recomposition-per-frame theory explains the first and not the
second, and stays on the shelf.

### Media3 was drawing the captions too (2026-09-06)

`useController = false` removes `PlayerView`'s *controls* and says nothing about
its text. It keeps a `SubtitleView` and renders the selected track into it, so
every cue was drawn twice — once by Media3 and once by this app's
`SubtitleOverlay`, which is Compose and shared with iOS. The two disagree about
where a line breaks, so the screen carried one sentence and most of the sentence
before it, stacked.

- **Only Android.** `AVPlayerLayer` draws no text at all.
- **Found mid-drag, and that is what made it unmistakable.** Media3 sizes
  captions in absolute `sp`, so a `PlayerView` shrunk to a third of the screen
  still drew them at full size, spilling out of the picture and riding it down.
  Doubled text on a full-width player reads as a rendering artefact; text that
  does not scale with the thing it is on names its own cause.
- **The track stays selected**, and only the view is hidden. Turning the track
  off would stop the drawing by taking away what `SubtitleOverlay` draws from.
- Set in `update` as well as `factory`, the lesson `videoGravity` cost on iOS:
  a property assigned once at construction is one that reverts when the view is
  rebuilt, with nothing reporting it.

The drag itself was measured on Android in the same sitting and is **correct
there**: holding the finger still mid-gesture, the picture's edges are
pixel-identical at +0.5s and +1.5s while its content goes on playing. No easing,
no tail. That is the control the iOS diagnosis needed and could not have —
`adb shell input motionevent` holds a touch down, and `idb` has no equivalent.

## Two rows of arithmetic (2026-09-06)

### A pill with a word in it stood taller than one without

Share and Save were 43.8dp against like/dislike's 40.0 — measured on Android at
420dpi, 115px against 105. All three carry `vertical = 10.dp`, so the difference
was the content: like/dislike is a 20dp glyph and nothing else, while a labelled
pill also holds a `Text`, and a 14sp line left to the font measures about 24dp.
The row takes the tallest thing in it.

`GlassPill`'s label now carries `lineHeight = 20.sp` — the icon's height, so the
two things beside each other measure the same. Measured after: all three pills
1220..1324, exactly 105px on every one.

- **In the design system, not at the call site.** Every labelled pill in the app
  had this, and the playlist page's Play all and Shuffle are the same component.
- **20 against 14 is a ratio of 1.43**, comfortably above what Vietnamese needs:
  the diacritics stack above and below, and they are the first thing a tight
  line height cuts.

### The clock touched Previous, and the fixed number was at the wrong end

The pill's bottom padding was 34dp, set to clear the seek bar's **32dp target**
rather than its 3dp line. That reasoning missed something: this pill takes no
touches at all — no `clickable`, and on iOS it crosses as
`GlassItem(interactive = false)` because a readout is not a button. It cannot
steal the bar's target. What it has to clear is the line that is *drawn*.

What forced the change is at the other end of the picture. The discs are centred
and a fixed size; the picture's height is `width × 9 / 16`. So the gap between
them is a function of the screen's width in dp, and nothing about the clock:

| screen | picture | gap, disc to pill |
|---|---|---|
| 411dp emulator | 231.4dp | 27.7dp |
| ~360dp phone | 202.5dp | **13.3dp** |

24dp now, which buys exactly 10dp at both ends. **A number fixed against the
bottom cannot answer a squeeze coming from the top** — if this closes again on a
narrower phone, the disc size is the term to look at, not this one.

### Two sections, two spacers, one of them larger for no recorded reason (2026-09-07)

Reported as a question rather than a bug: why is the gap above Comments bigger
than the gap above Up next? It was, by 8dp, and the cause is two constants.

`Spacer(Space.xl)` before the comments section and `Spacer(Space.lg)` before the
rail. Both gaps also carry 8dp that is not theirs — `CommentsHeading` pads
`vertical = Space.sm` *outside* its pane — so what reached the screen was 32dp
against 24dp. Measured on the reported phone at 3x: 96px and 72px.

Now `lg` in both places, measured after on a 2.625x emulator: 63px each, 24.0dp.

- **The larger one looked deliberate and was not.** It has an `item` key of its
  own, `"comments-gap"`, which reads as somebody adding a section break on
  purpose. If that were the intent the rail would carry the same break, and it
  never did. Nothing in the file gave a reason for either number.
- **Padding outside a pane is a gap nobody counts.** The 8dp belongs to the
  heading and shows up as space above *and* below the comments pane, so a spacer
  written next to it is never the whole distance. `CommentSection` already
  records the same trap for the space the section opens into.

## The description was never there to draw (2026-09-07)

Reported as: why does it not show the video description? It did not, and
`DescriptionBox` was right — `video.description` was the empty string, so the
box drew the view count and the date and stopped.

The measurement chain, all of it against the running gateway:

| | |
|---|---|
| `GET /api/videos/{id}` over the feed's first 24 | **0 of 24** had a description |
| `catalog.videos` | **2761 of 43295** rows, 6.4% |
| the reported video `l5XJnEpGpDo` | 0 characters in the database |
| who ever writes the column | `ytdlp/downloader.go`, reached only by the **download** path |
| the web app | reads the same field, so it was equally blank |

So 6.4% is exactly the share that has been downloaded. A flat listing carries no
description, and nothing else ever filled one in.

**The work was in the server repository first**, as it was for narration, the
missed chip and playlists: there was nothing here to call. `RefreshVideoMetadata`
is a new RPC and `POST /api/videos/{id}/metadata` the route. Measured: first call
`{"updated":true}` in 1.86s, 0 → 906 characters; second call
`{"updated":false,"skipped":true}` in 16ms.

- **The guard is on the server, not here.** One call is one full metadata fetch,
  and that library has been blocked once by YouTube for asking too often — the
  note on its `BackfillTopics` records the cost, which was every full metadata
  request answered with "Sign in to confirm you're not a bot", taking stream
  resolution down with it. The server can see the row, so it refuses in
  milliseconds when a description is already there. A second guard here would be
  a copy of the row going stale on the side that cannot check.
- **`fillDescription` runs in its own coroutine.** The caller's block has
  `awaitSubtitles` behind it and the viewer is waiting on that; a round trip to
  YouTube in front of it would be the up-next rail's lesson in a new place.
- **The id is checked before the state is written.** The fetch takes seconds and
  pressing next takes one, so without it a video's description lands under the
  next video's title.
- **A failure is silence.** The page is whole without this, which is the same
  judgement `loadComments` already makes.
- **Six fakes stopped compiling**, which is the port doing its job: a method
  added to `VideoRepository` cannot be forgotten by an implementation.

Measured end to end on the emulator: opening *This is genuinely f***ed..*
(`dtli77ZzhT0`) took its row from **0 to 582** characters and the box drew the
text, clamped to two lines with `…more` under it.

**The server's backfill is the right way to fill in the rest and is deliberately
not what answers this.** Its pass is bounded, paced and prioritised because it
walks forty thousand rows; a video somebody has just opened cannot wait for it.

### A `remember` inside a lazy item is not state, it is a cache (2026-09-07)

Reported: press "more", scroll down until the description is out of sight,
scroll back, and it has collapsed to two lines again.

`DescriptionBox` held `var expanded by remember(video.id)`, and that composable
is an **item of the watch page's `LazyColumn`**. A lazy list disposes an item
once it leaves the viewport, and every `remember` inside it goes with it, so
scrolling back composes it fresh at `false`.

**The same file already had the answer twice.** `commentsOpen` and
`expandedReplies` are `rememberSaveable`, declared above the list rather than
inside an item, which is why the comments section survives exactly the journey
that lost the description. `descriptionOpen` now sits beside them.

- **Hoisted rather than made saveable in place.** `rememberSaveable` inside the
  item would also have worked — a lazy list keeps a `SaveableStateHolder` per
  item key — but it would leave three pieces of the same page keeping the same
  kind of state in two different ways, and the one that is different is the one
  that will be copied next.
- **No regression test, and that is the finding.** The bug is composition
  lifetime inside a lazy list; §8 rules out Compose UI tests, and a ViewModel
  test cannot reach a `remember`. What caught it is a driven emulator: expand,
  six swipes down, eight back, screenshot. The script is the loop and it went
  red before the fix and green after.
- **The rule generalises**: anything inside an `item { }` that must outlive
  scrolling belongs above the list. A `remember` there is a cache for as long as
  the row happens to be on screen, not a place to keep an answer somebody gave.

**And it opens the way the sections around it do.** `SECTION_SPRING` is the one
spec the comments and the up-next rail already share, and its own comment gives
the reason: two things a thumb's width apart that fold at different speeds read
as two different controls. The description takes it through
`animateContentSize` rather than `AnimatedVisibility`, because those two fold
content that is either there or not while this is the *same* text at two
heights — `maxLines` changes and the box has to travel between them. Measured
at 30fps: the box passes through 330, 507 and 644px, none of which it rests at.

## The queue was a list of ids the catalogue had never heard of (2026-09-08)

Reported: open the Hoài Lâm channel, play `XSAw8ya7zxM`, press **next** —
*"gateway answered 404 for /api/videos/DJv6T34qPAs"*.

A channel's uploads come from YouTube, so most of its rows have no catalogue
entry, and `ChannelViewModel.openVideo` has written the row before navigating
since the day that fault was first reported. Its own doc comment then said of
the rest of the page: *"It is a list of upstream ids and every one of them takes
this same path when it is reached."* **Nothing took it.** `WatchSession.queue`
was `List<String>`, and `advanceTo` handed the next id straight to
`videos.video(id)`.

So this is the fourth time the app has blamed YouTube for a video YouTube was
serving — after `live`, after `local`, and after the channel page's own first
row. The three before it were a tier declared and not read; this one is a claim
in a comment that no type held anyone to.

- **The queue carries what the decision needs**, not an id somebody has to look
  the answer up for. `QueueItem` is the id, the address, and whether the row is
  already there — `Video.sourceUrl` and `Video.inLibrary`, which have existed
  for exactly this since the channel page was written.
- **`ensureInCatalogue` runs inside `load`'s own `runCatching`.** A row that
  could not be written is a video that cannot play, and that is the message the
  screen is already for.
- **The row just written is marked on its way out of `openVideo`.** Without it
  the watch screen writes it a second time on arrival, and one call is one full
  metadata fetch upstream — the same cost the server's own guard on
  `refreshMetadata` exists to refuse.
- **The playlist page needed no thought.** Its rows are catalogue rows, so
  `asQueueItem` carries `inLibrary = true` and nothing is written.
- **The regression test is at the ViewModel**, with a fake catalogue that
  throws the gateway's own 404 for an id it has no row for. It was red on the
  reported symptom — `Failed(message=gateway answered 404 for /api/videos/second)`
  — before the fix. A test on `openVideo` alone would have stayed green
  throughout, because that is the one path which was always correct.

## The loading screen drew two pictures, one on top of the other (2026-09-08)

Reported from the phone with a screenshot: the skeleton is pushed a whole
picture's height down the page. Measured off that screenshot, at 1170 wide —
**658px of black and then 658px of grey**, and 1170 × 9 / 16 is 658 to the
pixel. Two 16:9 boxes stacked.

The black one is the player's own slot. `WatchScreen` holds it open in every
state, and that is load-bearing for the drag: *"the outer box holds the full
16:9 slot open for the whole gesture, so nothing under the picture moves at
all"*. `WatchSkeleton` then opened with a 16:9 shade box of its own, under a
comment saying *"the picture keeps its 16:9 box in every state, so nothing
below it moves when the video arrives"* — which was true, and was already
true without it.

- **Two comments, each correct, describing the same slot.** Neither file was
  wrong on its own; they were wrong about each other. The skeleton draws only
  the page *under* the video now, and says so where somebody would add a
  picture back.
- **The loop was a screen recording, not a screenshot.** Loading lasts a few
  hundred milliseconds and `screencap` takes longer than that, so a burst of
  stills missed it every time — fourteen frames, all of them the video already
  playing. `screenrecord --time-limit 4` plus `ffmpeg -vf fps=15` catches it
  without having to slow the network down, which the emulator's own
  `adb emu network delay` did not do anyway.
- **What the loop asserts is the symptom, not the fix**: walk the middle column
  of every frame, and go red if two adjacent uniform bands are each 16:9 tall.
  It named the bug on the reporter's own screenshot before any code was read —
  `136..744 (0,0,0) then 744..1352 (19,19,19)` on the emulator — and is green
  after, with the title bars now starting 42px under the picture.
- **No unit seam, and that is the finding.** §8 rules out Compose UI tests and a
  ViewModel cannot see a layout; the driven recording is the whole check.

### And then it was a page nobody's app has (2026-09-08)

Reported next, and it is the same failure one level up: with the extra picture
gone, what was left was two bars, a circle and a third bar — a stand-in for a
screen this app stopped being months ago.

`FeedSkeleton` already carries the rule and its own scar: *"Every measurement
here is `VideoCard`'s, and that is the whole point"*, written after a skeleton
with its own idea of a card made the feed visibly change geometry the instant
it loaded. `WatchSkeleton` had never been held to it.

It now draws the page in the order the page is in — title, channel row with its
Subscribe pill, the three action pills, the description pane, Comments, the
up-next header, its two chips, and two rail rows with 168dp thumbnails — with
every measurement taken from the composable it stands in for.

- **The panes are drawn in the same shade as what is inside them.** A skeleton
  that picks the text out more strongly than the pane says the wrong thing
  about which of the two is the surface.
- **The pills are the row's real widths**, not three of one size: a row of
  equal pills is a different picture from the one that arrives.
- **`SkeletonLine`, `SkeletonPill`, `SkeletonPane`.** Written out longhand this
  was fifteen near-identical `Box` chains, which is how the next screen's
  skeleton gets a corner radius nothing else has.

The loop needed one thing said out loud: **the trigger has to be a cold video.**
Opening one from the feed is often instant, so the run went green on a build
that still had the bug — a loop green for the wrong reason, which is worse than
a red one. Pressing the first row of the up-next rail is a video the app has
not touched, and it always passes through Loading. Verified both ways against
the previous commit: 3 red frames at `136..744 (0,0,0) then 744..1352
(19,19,19)`, and green after.

### A Column that runs out of room stacks what is left (2026-09-08)

Reported as a light band inside the bottom rail thumbnail, with the right
instinct attached — *"có phải là bug ko?"*. It was, and the band is what two
translucent copies of one shape look like: `skeletonShade` is `Tokens.surface`
at an alpha, so a second thumbnail drawn over the first reads brighter than
either.

Measured on the reported screenshot before any code was read: the band is
`x 48..552` — 16dp of margin and then exactly 168dp — and 80px tall, sitting at
the foot of a thumbnail whose own height is 168 × 9/16 = 94.5dp to the pixel.
The same fault on the emulator was **4px**, which is why nobody saw it there.

**A `Column` does not clip what does not fit.** It measures the children that
are left with a maximum height of zero, and they then draw at their natural
size anyway — on top of each other. So the overlap is exactly the overflow, and
the two numbers say so: an 844dp phone overlaps by 80px where a 914dp emulator
overlaps by 4.

The experiment that settled it was one command: `adb shell wm density 320`.
With everything smaller the whole skeleton fits, and the gap between the two
thumbnails came back — 32px of background, no band at all. It is scrollable
now, which is what the real page is.

- **The loop is about the shape below a thumbnail.** What follows one is
  background; a *brighter* band there is the next one lying on top of it. That
  is the reported symptom rather than a restatement of the fix, and it went red
  at `4px of doubled shade at y=2177` before the change and green after, with
  the thumbnail measuring 248px — 94.5dp at 2.625 — and 42px of background
  under it.

## A video that has ended is not a stalled one (2026-09-09)

Reported first as *"bấm pause rồi để đó, 5–10s nó tự play"*, and neither the
Android emulator nor the iOS simulator would do it — a paused video sat still
for twenty seconds on both. What made it findable was the reporter coming back
with the real sequence: **let a video play to its end**, and a few seconds
later it jumps back about four seconds and plays the tail again, over and over.

The watchdog. `recoverIfStalled` knew two things about a picture that has
stopped — *it broke* and *somebody pressed pause* — and a video that has simply
run out is neither. `wantsToPlay` is still true, the playhead stops, and six
seconds later the stream is reattached and started.

Measured on the simulator with a tagged build:

```
[DEBUG-p1a3] recover id=3705 failed=false stalledFor=7.99 pos=1526.67
[DEBUG-p1a3] recover id=3705 failed=false stalledFor=6.00 pos=1526.67
```

`failed=false` — nothing was wrong. And the four seconds are not a number
anywhere in this app: `recoverIfStalled` seeks to the position it was handed,
and **an HLS seek lands on the start of the segment containing it**.

- **The loop is the seek bar, not the picture.** A pixel diff of the video was
  the first attempt and it is too blunt: the replay is a few seconds of a
  half-hour video, so the frame barely changes — measured, a mean difference of
  0.90 where playing scores 4.10 and a still frame 0.00, which no threshold
  separates honestly. The red hairline is drawn whether or not the controls are
  showing and *is* the playhead: it fell 1169px → 1155 and climbed back, twice
  inside a minute. After the fix, 110 samples over two and a half minutes, all
  1169.
  - And the end has to be *reached*, not guessed at. "Two equal samples in a
    row" fires on a plateau while it buffers, so the check also requires the
    fill to be at the right-hand edge — without that the run is green about a
    video that never finished.
- **`shouldRecoverStall` is a named pure function**, for the reason
  `wholeSeconds` and `levelsFor` are: every one of its answers is a judgement
  somebody has to be able to check, and nothing in the type system catches one
  being wrong — the player reattaches either way, and the fault shows up as a
  video behaving oddly a minute later. The bookkeeping stays with the platform,
  which is the only side that knows when the playhead last moved.
- **A broadcast is untouched**, because it declares no duration and therefore
  never ends. That is the case the watchdog exists for, and the whole of §1:
  iOS suspends an app within seconds of its sound stopping, so a stream that
  stalls overnight is the app ending.
- **The first report was not wrong, it was incomplete.** A pause a few seconds
  before the end looks exactly like this, and so does walking away. Two hours
  went into a symptom that could not be reproduced because the trigger named
  was not the trigger.


## The tab bar collapses, and every control answers a finger (2026-09-20)

Asked for against Apple Music on iOS 26, video by video. Three changes, all in
`ui/shell`, and the last one is the only design system in this app that is about
*movement* rather than about paint.

### The bar narrows to make room for the bar beside it

Scrolling down does not merely hide the tabs any more: the row shrinks to
`[the selected tab, as a circle] [miniplayer] [search]`, and scrolling back up
opens it again. One number, `collapse`, animated by `App.kt` because the
miniplayer is a *sibling* of the shell and has to walk into the berth on the
same number — a spring living inside `AppShell` is a number the bar beside it
cannot read. That is `barsHidden`'s own reasoning, applied a second time.

- **The geometry is arithmetic in a `BoxWithConstraints`, not three states.**
  `tabsWidth` lerps from the whole row to one circle, and everything else is a
  share of it. Written as states, the halfway frame is whatever the transition
  happened to interpolate, and the reference video's whole point is the halfway
  frames.
- **The berth is `Spacer(weight(1f))`, and it had to be.** It was arithmetic
  first, and the gaps came out uneven — reported exactly that way — because the
  *number of gaps* changes with `collapse`, so a sum written for the open row is
  one gap short of the collapsed one. A weight has no count in it.
- **The label's height is measured, not a constant.** `LABEL_HEIGHT = 10.dp`
  was the first version and it clipped the descenders of "Playlists" and
  "Settings" — reported as "Plavlists". `Modifier.layout` scales the height the
  child *reports* by `1 - collapse` and `clipToBounds` does the rest, so the
  icon centres in the circle without anything inventing a number the font owns.
- **The lit pill leaves when the room it marks leaves.** A highlight behind a
  tab that has narrowed to a circle is a second pill inside the first;
  `alpha(1f - collapse)` is the whole fix.

### The selection pill stretches between two springs

One spring is a pill sliding; two springs of different stiffness are a pill that
*stretches* — the leading edge arrives first and the trailing edge catches up.
`lead` at 900 and `trail` at 380, both `DampingRatioNoBouncy`, with the pill
drawn from `min` to `max + 1`. The ink crosses with it,
`lerpColor(Tokens.text2, Tokens.brand, lit)`, so the label lights up as the pane
reaches it rather than a frame after.

### The tab glyphs are SF Symbols on both platforms

`TabGlyph` is `expect/actual`. iOS asks `UIImage.systemImageNamed` at the
display's own density and remembers the bitmap on `(name, density)`; Android
draws five PNGs rendered from the same symbols by an AppKit script at 192pt.

**This is a licence decision and it is the household's, stated here rather than
implied.** Apple's terms restrict these glyphs by *platform*, not by
distribution, and that was said once. The answer given was that this app is
neither shipped to a store nor open-sourced, so the exposure is nil — and it is
recorded so nobody rediscovers the question and quietly reverses it.

### A press blooms, and it is one object everything shares

Every control in the app grew a press on 2026-09-02, and that press was a
*squash*. Measured against the reference video frame by frame — brightness and
bounding box on frames 6 onward — a pressed Liquid Glass control **grows**. It
was read backwards, corrected from the measurement, and the correction is the
entry.

`GlassPress` now carries a bloom: `PRESS_INSET` of 6dp past each edge, taken as
the smaller of the two axis ratios so the scale stays uniform.

- **A distance, not a ratio.** 6dp is a fifth of a small disc and a fiftieth of
  a wide pill, so small controls feel springy and large ones barely move —
  without anybody deciding per control that they should.
- **Two springs, and the second one wobbles.** Down is `StiffnessHigh` with
  `DampingRatioMediumBouncy`; up is `StiffnessMedium` with
  `DampingRatioLowBouncy`, which is the "nhúc nhích" that was asked for. One
  symmetric curve reads as an animation playing rather than as a material
  responding.
- **A pressed control is drawn over its neighbours.** `zIndex` flips on the way
  down and back only when the release spring has finished — otherwise the pane
  beside it bites the part that has bloomed. The tab capsule stopped clipping
  for the same reason, and its comment says so.
- **`Modifier.pressable` is the one call site.** Material, squash and click
  folded together, because written apart the next control written gets the
  material and no press — which is precisely how fifteen of them were silent.
- **`PressGuardTest` scans every `clickable(` call site**, not every file: a
  file-granularity check was fooled once by `WatchActions.kt`, which held a
  compliant pill beside a bare `clickable` on a pill *half*. The window is ±34
  lines and an exemption is a `press-guard: <reason>` comment in place.
  **Proven to fail** — it was red on that exact line before the half was fixed.
- **iOS's seven platform-drawn panes cannot go through it.** They are SwiftUI,
  above the whole Compose scene, so a `graphicsLayer` on the Kotlin side reaches
  a glyph that is no longer being rendered. `GlassPressStyle` in
  `PlayerGlass.swift` is the same decision written twice, and both copies say
  so: a SwiftUI response is 2π/√k, which is 0.06s and 0.16s.

## The watch page is glass, and its own ground was hiding it (2026-09-21)

Asked for in one sentence: the watch screen's background should be blurred like
the miniplayer's, so the layer underneath shows through faintly. The material
was already built — `GlassBackdrop` samples the recording every floating pane
reads — so this is one call, and it was invisible for a day.

**`WatchScreen` painted its own opaque `Tokens.bg` over it.** The glass was the
layer's first child, correct, sampling correctly; the page's own `Column`
carried `.background(Tokens.bg.copy(alpha = 1f - drag))` and covered every pixel
of it. Two grounds, one of them glass, and the one on top winning — which is
word for word the fault that line was *written* to fix, in the opposite
direction, and its comment still described that older arrangement.

Diagnosed by lowering the tint to 0.25 and finding the page still black: a tint
that low cannot be black, so the sample was never reaching the screen. **A
material that does not show is either the wrong tint or the wrong layer, and one
cheap measurement separates them.**

- **The ground belongs to the layer, not to the page.** `WatchLayer` draws it
  and fades it with the drag; `WatchScreen` is transparent outside fullscreen.
  Fullscreen keeps a solid one — there is no tab to show through and the picture
  fills the screen.
- **A third tint, `TINT_PAGE` at 0.86.** Both existing numbers were tried and
  both are wrong here, in opposite directions: `TINT_MODAL` at 0.95 shows
  nothing through at all, which is a solid page with an expensive way of being
  black, and `TINT_GLASS` at 0.75 — the miniplayer's own tone, which is what was
  asked for by name — turns out to be an *edge* number. Across a whole screen
  the feed behind it stops being a hint of a layer underneath and becomes a
  second page competing with the title, the pills and the comments. Reported
  immediately as wanting it darker, and then **0.90** after seeing 0.86 on the
  iPhone: the simulator's own screenshot is where that last step was chosen, so
  it is the platform the material was designed against that settled it. "One
  number, and it has to stay one" is a rule about panes read against each other
  along a shared edge; this one shares none.
- **The fade stays on the ground and never on the layer.** `graphicsLayer {
  alpha }` on the Box applies to the picture too, and the picture travelling
  into the bar must stay solid all the way down — the fault once reported as the
  player disappearing instead of shrinking.
- **The sheet is untouched.** It samples `sheetBackdrop`, which records this
  page with its own `drawRect(Tokens.bg)` in front, so the settings sheet reads
  the same as it always did.

Measured on the emulator: the feed's thumbnails are visibly soft behind the
channel row and the description pane, and a held drag at mid-gesture shows the
video shrunk and solid over a feed that is sharp from the first pixel.


## A release build, and the two things it showed (2026-09-21)

Asked for on both platforms at once, which is why this is one entry: the same
source produced an Android APK that could not be installed and an iOS archive
that could, and neither fact was about the code.

### Android had no release key, so `assembleRelease` made something inert

`composeApp/build.gradle.kts` declared no `buildTypes` and no `signingConfigs`
at all, so the release APK came out **unsigned** — a file that builds, reports
success, and cannot be put on a phone.

- **The key lives beside the toolchain, not in the repository.**
  `/Volumes/Data2/dev/mytube-release.jks`, named by a gitignored
  `keystore.properties`. §9 already treats Data2 as this machine's half of the
  project; a key committed here is a key anybody who clones can sign with.
- **Absent is a supported state.** A fresh clone still builds and the APK simply
  comes out unsigned. The alternative considered and refused was falling back to
  the debug key: that produces something which installs, says `release` on it,
  and is signed by a key every Android SDK on earth has a copy of.
- **`isMinifyEnabled = false`, written down rather than defaulted.** R8 strips
  what it cannot see referenced, and this app reaches for three such things —
  Ktor's serializers, Media3's session service through the manifest, and every
  `expect/actual`. Each fails at *runtime*, on the build nobody exercises as
  hard as the debug one, and §8's rule is that nothing is done because it
  compiled. Nothing here is paying for the megabytes.
- Measured: 14 MB, `apksigner verify` naming the household certificate, and it
  launches. Installing it needed an **uninstall first** — a different signing
  key is a different app to Android, so the debug install's stored server
  address went with it.

### And the release build is where three Material buttons were still hiding

The first launch of the signed APK is a fresh install, which is the one state
nobody had looked at for months: *"No server yet"* under a **blue** `Button` —
Material's default primary, on the first screen anybody sees.

The charter already records this being fixed once, on the setup screen: *"it
stopped being Material… a screen with three kinds of button is a screen where
none of them means anything."* That change reached the screen it was reported
on. Five call sites elsewhere kept `androidx.compose.material3.Button`, all of
them in states somebody only reaches when something has gone wrong — no server,
a failed feed, a video that would not load.

**A state nobody can reach on a good day is a state nobody has looked at.** They
are `GlassButton(primary = true)` now, which is the brand's red, and
`material3.Button` is gone from `ui/` entirely.

### iOS archives and exports; only the phone is missing

`xcodebuild archive` for `generic/platform=iOS` with `-allowProvisioningUpdates`,
then `-exportArchive` with `method: debugging` — **not `development`**, which is
the name Xcode 26 no longer takes. 12 MB `Mytube.ipa`, `Apple Development` over
team `XW5H2HDYS8`, bundle `com.xtube.com`.

- **`-sdk iphonesimulator` alone does not build for the simulator.** With no
  destination it builds every arch the SDK knows, x86_64 included, and the
  Compose resources task stops with `Unknown iOS simulator arch: 'x86_64'`.
  `-destination 'platform=iOS Simulator,id=<udid>'` is what narrows it.
- **`idb`'s tap does not reach this Compose scene.** Four taps on the simulator
  did nothing at all, with and without activating the window. What works is the
  charter's own earlier finding — a synthesised `CGEvent` click over the
  Simulator window — and the calibration is one AppleScript call:
  `position, size of window 1` gives `1197, 58, 390, 896` for an iPhone 16e, and
  the screen's origin is that position plus the 52pt title bar. Verified rather
  than assumed: a `screencapture -R` of that rectangle against a resized `simctl
  io screenshot` came back at RMSE 0.029, the difference being the video still
  playing.
- **Not installed.** `devicectl list devices` reports *Nguyen Luc's iPhone* as
  `unavailable`, so the `.ipa` is built, signed and waiting in `dist/`.


## The weekly re-signing, and the build step that was causing half of it (2026-09-21)

Asked as a question about the build — *"auto sign cái ios app, ko cần phải
build lại vào mỗi tuần được ko?"* — and the build was only half of the answer.

Measured off the archive's own `embedded.mobileprovision` before anything was
said about it:

| | |
|---|---|
| provisioning profile | created 17 Sep, expires **24 Sep** — seven days |
| signing certificate | 30 Aug 2026 → 30 Aug 2027 — a year |
| team | `XW5H2HDYS8`, `Luc Nguyen`, `IsXcodeManaged` |

**Seven days is the free Apple ID's number.** A paid membership's
Xcode-managed development profile lasts a year. So no flag and no
`-allowProvisioningUpdates` changes it — the thing that expires is not
something this repository owns.

Three routes were put up and the household chose the free one:
**AltServer on the Mac that already runs the gateway.** It re-signs over wifi
rather than removing the seven days, and as of AltStore Classic 2.3
(14 September 2026) *Remote AltServer* refreshes from anywhere on wifi rather
than needing that Mac awake on the same network. Its floor is iOS 17.4 and
this app's `MinimumOSVersion` is 16.0, so nothing here had to move.

### What did change: the export step is gone

`tools/ios-ipa.sh` archives and then **packages the IPA by hand** — a zip with
`Payload/Mytube.app` in it, which is all an IPA is.

- **`xcodebuild -exportArchive` signs, and that is the step that expires.** It
  embeds the seven-day profile, so an export is a build step that starts
  failing a week after it last worked for a reason that has nothing to do with
  the code. That is precisely the complaint.
- **AltStore re-signs whatever it is handed**, with the Apple ID on the phone.
  So the signature the export was adding is one that gets thrown away.
- **The archive still signs and that is fine**: the *certificate* signs there
  and it is good for a year. It is the profile added on export that is good for
  a week.
- `cd` into the staging directory before zipping. An IPA carrying the whole
  path from the root of the disk is one no installer opens.

Verified: 12 MB, one top-level `Payload`, the binary and `Info.plist` where
they belong.

**The first install is still a GUI flow on the Mac with the phone plugged in**
— AltServer's "Install AltStore", the Apple ID, Wi-Fi sync, trusting the
profile, Developer Mode. Recorded as not automatable rather than forgotten.


## A page has no rim, and one frame in which the layer is not there (2026-09-21)

Two things reported off one screen recording of the phone, and only one of them
is fixed.

### The ground was wearing a pane's edges

*"màn watch cho nó blur thôi, ko có viền đc ko"* — right, and the reason is a
distinction this charter already draws and had not applied here. `GlassBackdrop`
is built for something that **floats**: a bar, a capsule, a sheet. Its `lens`
and its default highlight are what make those read as a *piece* of glass —
light bending at the rim is how an eye is told where the material stops. A
full-screen ground has no rim to bend at, so the same effects draw a bright
line up both sides of the screen and a refracted band across the top and
bottom, which reads as a frame somebody put around the page.

`PageBackdrop` is `drawPlainBackdrop` — the library's own entry point for a
sample with no shape furniture on it — carrying `GLASS_BLUR` and the tint and
nothing else. `vibrancy` stays: it is not an edge, it is what stops a blurred
thumbnail going grey.

It is also cheaper by a whole `RuntimeShader`, which matters here in a way it
does not for the panes: this one is the size of the screen and is redrawn on
every frame of the drag.

### The flicker is measured, iOS-only, and not yet fixed

Reported as *"nó bị chớp chớp khi kéo xuống + lên"*. Measured off the reporter's
own recording rather than described: mean luminance per frame, 30fps, and five
frames spike **+0.09 (about 42% brighter)** and are undone by the very next
frame — f002, f011, f016, f027, f063 of 70.

Reading those frames says what the spike *is*: **the entire watch layer is
missing for one frame.** Not the ground thinning, not the page fading — the
Home feed, sharp, at full brightness, with no glass and none of the page's own
title, pills or comments on it.

What is known, and what is not:

- **The check is the symptom, not a fix.** A one-frame spike that the next
  frame undoes; a ground thinning across a drag moves both neighbours with it
  and scores nothing.
- **Android does not do it.** A held drag driven by `adb shell input
  motionevent`, 171 frames down and back up: zero spikes. So this is not the
  backdrop library being wrong about arithmetic; it is something about how the
  iOS scene is composited.
- **The simulator is a bad reproducer and that is recorded rather than worked
  around.** Six runs of a `CGEvent` drag on the old build produced it **once**;
  five runs of the new build produced none. That is not a difference anybody
  should believe, so the `PageBackdrop` change is **not** claimed as the fix
  even though it is the obvious suspect. The phone did it five times in 2.3
  seconds; the phone is where this has to be measured.
- **The loop's first version was green about a gesture that never happened.**
  It dragged from the middle of the page, which is the `LazyColumn` — so the
  list scrolled and the layer never moved. The drag has to start on the
  picture. A loop that passes for the wrong reason is worse than one that fails.
- **What the spike frame contains is the finding.** Read against its
  neighbours it is `AppShell`'s own tree and nothing after it: the feed and the
  chip row are there, and the watch layer *and the miniplayer* — both siblings
  drawn later — are both gone. So this is not the ground fading early; it is a
  frame in which the scene stopped being drawn part of the way through.
- **One nested layer removed, on that reading.** The ground was a
  `Modifier.graphicsLayer { alpha }` wrapped around a node that samples another
  layer — an offscreen alpha layer containing a backdrop consumer. The fade now
  goes through `drawPlainBackdrop`'s own `layerBlock`, so there is one layer
  where there were two, and it is read at draw time rather than costing a
  recomposition per frame. **Not claimed as the fix**: nothing here can
  reproduce it, so the next recording from the phone is the check.
- The remaining suspicion, untested: the watch page holds a **second**
  `rememberLayerBackdrop` (`sheetBackdrop`, for the settings sheet) and records
  it on every frame whether or not that sheet is open — so a drag frame is two
  layer recordings plus a consumer plus an interop view being resized. That is
  the cheapest thing to remove if the next recording still flickers.


## What blooms is what is painted (2026-09-21)

Four things reported in one message, and three of them turned out to be one
sentence: **a press must move the thing that is drawn.**

Every press in this app scales the node it is written on. For a control that
draws its own pane — a chip, an action pill, a card — that node *is* the pane,
so the right thing always happened. For a control whose pane is drawn by
something above it, the node holds a glyph and nothing else, so all a press
could ever move was the glyph. Three places had that shape and all three were
reported at once:

| | reported |
|---|---|
| the tab bar | *"bấm vào item thì ko zoom icon, phải zoom toàn bộ cái tabbar như media mini player"* |
| like / dislike | *"bấm vào Like dislike thì icon zoom, nó phải zoom cái button cơ"* |
| the player's controls | *"Same với mấy cái buttons trên Media player"* |

The first of those is also the clearest statement of the rule, and it names the
one bar that already did it right: the miniplayer, where the press is on the
capsule because the capsule is what is painted.

### `LocalPressHost`

A container claims the bloom, every `pressable` inside routes its interactions
there instead of squashing itself, and the container wears the movement for all
of them. **Nothing at the call sites changed** — a control keeps asking for a
press exactly as it did, and where it sits decides what grows. Three containers
claim it: `GlassPane`, the like/dislike pill, and the tab capsule.

- **`PressGuardTest` went red on this, correctly, and was then taught.** Taking
  `pressSquish` off `TabItem` left a bare `clickable`, which is precisely what
  that guard exists to catch. `LocalPressHost` is now one of the things that
  counts as answering a finger — the press still exists, it is worn one level
  up. That failure is this guard's proof for the release.
- **iOS had the same fault in its own half.** `GlassPressStyle` scaled
  `configuration.label`, which is the glyph; `.glassEffect()` is applied to the
  stack around it, so the glass never moved. It is `PaneTouchStyle` now, which
  reports the press upward and draws nothing, and the pane carries the scale.

### And the bloom was being bitten by the rows that hold it

*"Nút All | From XXX, bấm vào nó zoom lên nhưng bị cut off bên trái và phải."*
Two scrolling rows, two axes, one cause: **a scroll container clips at its
viewport, and neither had left the bloom anywhere to go.**

- `ChipRow` is a `LazyRow` whose viewport was exactly one chip tall, so a
  pressed chip had its rounded top and bottom sliced flat. Measured by holding
  a touch: the changed box reached the chip's own edges and no further, while
  the sides had 16dp of `contentPadding` and used it.
- The up-next rail's filter chips are a `horizontalScroll` Row starting at x=0,
  so the bloom went straight into the clip at both ends — which is the report,
  on the other axis.

Both now carry `PRESS_INSET` as padding inside the scroll. It is the distance
the press blooms by, so it is the distance that has to be there.

### The measurement that made all of this cheap

`adb shell input motionevent DOWN` holds a touch, which `input tap` cannot, and
which no iOS tool here can do at all. Hold, screenshot, diff against the resting
frame, take the bounding box of what moved — and the box *is* the answer:

| | before | after |
|---|---|---|
| Like | 55x55 — the icon's own bounds to the pixel | 289x117 — the pill |
| Share (already correct) | 277x117 | unchanged |
| the player's chevron | the glyph | 152x126 — the disc |

**Pause the video first.** The first attempts measured a bounding box the size
of the whole crop window, because the picture behind the controls changes every
frame and a diff cannot tell that from a control growing.


### Installing over a running app does not replace what is running (2026-09-21)

`devicectl device install app` swaps the bundle on disk and leaves any running
process alone — including a suspended one, which on iOS is most of them. So an
install with no launch after it can be followed by a session on the *old*
binary, and the fix that was just measured on the simulator gets reported as
still broken.

It cost a round trip here. `--terminate-existing` on the launch, or a terminate
before it, and the check is that the app comes back under a **different bundle
path**: `6B7CAC77-…` before, `27C1FA53-…` after. The version string says nothing
— `CFBundleShortVersionString` has been 1.0 since the project began.


## The tab bar never leaves (2026-09-21)

Reported as *"Chip và bottombar luôn luôn hiện, ko auto hide khi scroll nữa"*
and fixed as one thing, which was half right and had to be split.

**What was wrong.** `barsHidden` was computed once —
`if (barsShowing || collapsing) 0f else 1f` — and handed to *both* bars, so the
term that exists to keep the **bottom** bar (the miniplayer rests on it, and
sliding it away takes the player with it) pinned the top bar and the chip row
as well. Anything playing, and neither ever left again. Measured through
Compose's own semantics: with the miniplayer up the chip "All" sat at y=147
before three flings and y=147 after; with it closed, both nodes were gone.

**What was then wrong in the other direction.** Splitting them made the tab bar
slide off the bottom whenever nothing was playing — and seen on the phone that
was immediately reversed: *"tao muốn khi ko mini player, nó vẫn hiện dù
scroll"*. The reason it reads wrong is that this bar is not chrome over the
content, it is **how somebody leaves the page**. A reader half way down a feed
who wants Settings should not have to flick back up to find the way there. It
is also what this app's own reference does — Apple Music's tab bar collapses
around a playing track and never disappears.

So the rule is two sentences and they are not the same sentence:

| | |
|---|---|
| the top bar and the chip row | leave whenever the reader is moving down |
| the tab bar | **never leaves**; it narrows for a player, or stays whole |

- **`bottomHidden` was deleted rather than pinned to false.** A value nothing
  can ever set is a value somebody will one day wire up again.
- `barsHidden` stays as a `0f` constant where the miniplayer's offset and the
  drag's landing point read it, so the day that bar earns a reason to leave it
  is one value to change rather than four call sites to find.
- **`barTravel` is a named pure function with a test**, for the reason
  `wholeSeconds` and `shouldRecoverStall` are: nothing in the type system
  catches a float handed to one consumer too many — both bars took a `Float`
  and both were happy. The test was red on exactly the reported case before the
  first fix, and its assertions changed with the second.


### A press on the collapsed bar was opening it by accident (2026-09-21)

Reported the day the bar learned to collapse: *"khi cái menu bị collapse lại,
bấm Home → nó tự expand ra rồi scroll list lên top"*, and the wanted rule stated
with it — open the bar, move nothing; scroll to the top only when the bar is
already whole and the press lands on the tab already selected.

The loop is Compose's semantics again, two nodes and no pixels: `text="Playlists"`
exists only while the bar is whole, so its presence *is* "expanded"; and
`text="Continue watching"` is the feed's first heading, so its return *is* the
scroll-to-top. Red on the first run, twice in a row.

**The interesting half is why the fix could not be a deleted `if`.**
`rememberBarsVisible` returned `atTop || !hidden`, so the only two ways to put
the bars back were reaching the top of the list or scrolling 48dp against the
grain. **Nothing could simply tell them to come back.** So the press was opening
the bar *by scrolling the list to the top* — the open was a side effect of the
journey, not something anybody had written.

Measured rather than assumed: with the scroll taken away and nothing else
changed, the list stayed where it was and the bar **stayed collapsed**. That is
the whole reason `BarsVisibility.reveal()` exists.

- **The accumulator resets on a reveal.** `travelled` is not a number about the
  past, it is how close the list is to flipping the bars — and after a reveal
  the honest answer is "not at all", or the next nudge downward takes them
  straight back off.
- **`tabPress` is a named pure function**, like `barTravel` beside it: three
  outcomes, one per state the bar can be in when the press lands. The test was
  red on exactly the two reported cases before the rule changed.


### The third row that clipped a bloom, and the guard that ends it (2026-09-22)

*"2 chips Off | EN (auto) ở Player settings đang bị crop"* — on press, and the
same fault as `ChipRow` and the up-next rail: `PlayerSettingsPanel`'s subtitle
row is a `horizontalScroll` whose content began at x=0, so "Off" bloomed into
the clip and came back with a slice off its left end.

Three times is enough, so `ScrollRoomGuardTest` makes it a build failure: **a
horizontally scrolling row in `ui/` carries `padding` or `contentPadding`,
whatever is inside it.** Deliberately blunter than "…if it holds something
pressable": a chip is its own composable defined elsewhere in the file, so no
window around the row can see the press, and a guard that cannot see the thing
it is about is a guard that passes for the wrong reason. Padding on a skeleton
row costs nothing.

**Proven to fail, and the first failure was the guard's own bug.** It flagged
`ChipRow`, whose `contentPadding` sits eleven lines below the `LazyRow(` under a
comment explaining what it is for. Comments are dropped from the window now, and
the window counts lines of code.

Measured after: holding "Off" changes a 157x125 box starting at x=68, outside
the chip's own left edge of 84 — it grows outward instead of being cut.

### And the page takes the sheet's tint (2026-09-22)

*"tăng cái tint lên hay gì đó cho màn watch như cái bottomsheet, tao muốn thấy
mờ mờ như bottonsheet"*. `TINT_PAGE` lasted one day and is gone: a number named
after the same look as another number, four hundredths apart, is two places for
one decision. The ground is [TINT_MODAL] now.

Worth writing down because it sounds backwards — 0.95 shows *more* through than
0.90 seemed to. The sheet reads as glass because of what is behind it, not
because of its tint: it floats over the watch page, which is nearly black, so
its own rows win easily and the shapes underneath still show. This ground floats
over the **feed**, whose thumbnails are bright, and at 0.90 the two competed —
which is a muddier picture than a darker one.


## Drag across the tab bar to pick a tab (2026-09-22)

The third of three things asked for against iOS 26's own tab bar, and the only
one that needed designing rather than fixing. Eleven decisions were settled
before a line was written, and the one that mattered most was settled by a
**screen recording of the real thing** — which arrived after the design was
agreed and reversed part of it.

### What the reference actually does

The video is a 1170x324 strip of a real iOS 26 tab bar, 692 frames. Read frame
by frame rather than described:

| | |
|---|---|
| on touch | the capsule **grows and lights up**, with a prismatic fringe along its curve |
| dragging | the selected pill is a **bubble**: its rim carries a full spectrum and the smear travels with it |
| the glyph | **filled** while the pill is on it, **outline** the moment it leaves |

Measured: the capsule's left edge moves 22px at 3x, which is **7.3pt** — close
enough to this app's existing `PRESS_INSET` of 6dp that no second number was
invented.

### The rules, and where they live

- **The pill follows the thumb; the screen waits for the release.** This app
  holds one scroll position per tab and a tab switch rebuilds the content, so a
  live switch would build Playlists, then Settings, then Playlists again inside
  one gesture. `shownIndex` is the dragged tab while a finger is down and the
  selected one otherwise, which is a one-line change: the two springs and every
  `lit` derived from them come along, and *that* is what makes the glyph fill
  and the ink cross with the pill rather than after it.
- **`tabAt` and `dragOutcome` are named pure functions**, beside `barTravel`
  and `tabPress` and for their reason: nothing in the type system catches an
  off-by-one in "which tab is under this thumb", and a drag that commits the
  tab *beside* the one under the finger is invisible in a screenshot. Both were
  red before they were right — `tabAt` on a finger sliding off the end, and
  `dragOutcome` on the case the whole gesture turns on.
- **The three outcomes are not two.** Landing elsewhere is a switch. A thumb
  that wobbled past the slop threshold and never left its tab is still a
  **press**, and keeps its scroll-to-top — routed through `onSelect` so it
  reaches `tabPress`. Going somewhere and coming back is a **cancel**, and
  cancels nothing else: changing your mind must not scroll a feed to the top.
  Both of the last two end where they started, and only one of them went
  anywhere; `leftItsTab` is the whole difference.
- **Collapsed, the drag does not exist.** The capsule is one circle and the
  other two tabs are zero wide, so there is nowhere to drag *to* — and a press
  there already means "open the bar". The recogniser returns before reading
  anything.
- **The capsule's press is emitted by the gesture, not inherited.** A tab's own
  `clickable` cancels its press the moment this recogniser consumes a move, so
  the bar would have deflated half way through the drag. `PressInteraction` is
  emitted into the same source the tabs feed, and the capsule cannot tell which
  of them sent it.
- **One tick per crossing.** `Haptics.kt` draws that line: a value moving
  through positions, which is a tick, against something arriving, which is the
  knock.

### `selectionLens`, and the one place the reference cannot be followed

The pill was `background(Tokens.text at 0.12f)` — a flat wash that moved. It
samples now, with the `chromaticAberration` the bars already carry and the
chip's smaller refraction, keeping the wash because that is what says *lit*.

**The glyph does not distort, and cannot.** In the recording it does: the pill
is a lens over the whole bar. Here the pill samples the layer `AppShell`
records — the page *behind* the bar — and the tabs are drawn over that, not into
it. Refracting them would mean recording the bar's own contents and putting a
consumer inside that recording, which is the Skia stack overflow this charter
has paid for twice. So the pill bends the feed behind it and the glyph rides on
top. Said before it was built rather than discovered after.

`BarBackdrop` also takes a press now, so the capsule's *material* answers a
finger and not only its size — which, measured off the video, is the louder half
of what happens when a thumb lands.

**And then the pill was too much glass to read.** Reported at once: *"cái pill
cho nó đục đục tí đc ko? do ko nhìn rõ icon + text"*.

The pill samples the raw recording rather than the capsule's tinted result, so
it needs a tint of its own whatever the capsule wears: `TINT_GLASS` under the
wash, which knocks the sample back to the bar's own level and leaves the pane it
always was with the refraction added.

**Then it was taken too far, and the how is the lesson.** `TINT_MODAL` with
`vibrancy` removed went in next — the darker tone a surface somebody *reads*
takes, and on paper this pane qualifies, since it carries a glyph and a word. On
screen it read as a hole punched in the bar: the glass was gone and only the rim
was left. Shown side by side, the first one was chosen.

**Two variables changed in one build**, so the first measurement could not say
which of them had done what — and the answer turned out to be that neither
needed doing as hard as both together. The two screenshots settled it in one
message; the build that produced them could not.

### The bar tells accessibility which tab is on, which it never did

Found because the loop needed to know which tab was selected and there was no
way to ask — the same gap a person using TalkBack or VoiceOver had. Measured
with `uiautomator dump` at each step:

- unmerged, `selected` reached the platform tree on **no node at all**;
- merged, it arrives — but Compose puts the flag and the name on **two sibling
  nodes**, and moving the modifier to either end of the chain does not join
  them. Recorded rather than fought; both facts are in the tree now.
- `isSelected`, not `selected`, as the parameter name: inside a `semantics`
  lambda the bare name is the property itself, so `this.selected = selected`
  reads the receiver rather than the argument.

### Three loops went red for the wrong reason, and that is the lesson

None of these were the app:

1. **The screen-detector looked for `text="Server"`**, a string this app does
   not contain, and reported "Home?" for a screen that was plainly Settings.
2. **Content markers cannot answer while the feed is scrolled** — "Continue
   watching" is off screen, so Home was unidentifiable in exactly the state the
   cancel case needs. That is what sent me to the semantics above.
3. **Adjacent tabs share an edge**, and a closed upper bound matched the tab
   *before* the right one: the loop reported Playlists for a drag that had
   landed on Settings. Half-open now. The app had been correct the whole time,
   and one `println` of the drag's own arithmetic said so — `x=688 w=828 at=2`.

And both guards learned the same thing in one sitting: **a comment must not
change a verdict.** `ScrollRoomGuardTest` failed on `ChipRow`, whose
`contentPadding` sat eleven lines below the `LazyRow(` under a comment
explaining it; `PressGuardTest` then failed on a tab whose `LocalPressHost` had
been pushed out of the window by twenty lines of comment added above it. Both
count lines of code now — with one asymmetry worth stating: `PressGuardTest`
reads the **press from the code and the exemption from the prose**, because
`press-guard:` is deliberately written in a comment where the exception is.
Dropping comments from both broke three surfaces that had said perfectly clearly
why they do not move.


## Three from one round, and two loops that lied (2026-09-22)

### The chip row stays, which it has now been asked both ways

*"cái chips ở màn home mày chặn ko cho nó hide khi scroll nhé"* — and a day
earlier the opposite, as a bug report that they were **not** hiding. Both are
reasonable and this is the one that survives contact: on Home the top bar *is*
the chip row, and the chips are the feed's filter. This charter already records
why they were pinned into the bar in the first place — *"a filter that scrolls
away means changing your mind costs a journey back to the top"* — which is an
argument against hiding them that was sitting there the whole time.

`barTravel.topHidden` is `false` now. **Kept as a field rather than deleted**,
unlike `bottomHidden`: a rule that has been asked for in both directions inside
two days is worth being able to state either way, and the test says which way it
is.

### Collapsing the watch screen reveals the bars

*"ở màn watch bấm hide thì ban đầu nó sẽ nằm lên trên sau đó auto move xuống
tabbar"* — the miniplayer lands on a whole bar and then the capsule shuts
underneath it on its own.

The cause is an ordering, not a number. `collapsing` is
`!barsShowing && playerRestsOnBar`, and while the video is expanded the second
term is false — so `collapse` is pinned at 0 however far the feed was scrolled.
Press hide and both terms turn true in the same frame, so the spring runs 0 → 1
against a picture that has only just arrived. The drag has the same problem one
level worse: `landingFromBottomPx` is computed from a **whole** bar, so a bar
that narrows on arrival puts the picture down beside itself.

`collapseWatch()` is the one way to put an open video on the bar, and it
reveals the bars first. A function rather than four `copy(minimised = true)`
calls — the back gesture, the chevron, the drag and opening a channel all
collapse a video, and three of them would have forgotten the reveal.
`openChannel` exists for that reason too.

### The description grew its text instead of its box

`.glassControl(shape).then(pressable(…))`. Written in that order the squash sits
**inside** the node that paints the pane, so a press grew the writing and left
the box where it was. Measured by holding a touch: the changed box was 540x258 —
the text block — inside a pane 996 wide. Afterwards it starts at the pane's own
left edge and is 380 tall.

It is `pressableGlassControl` taken apart rather than called, because this box
has targets *inside* it: "…more" opens it, "Show less" closes it, and the box
itself takes clicks only while closed. `LocalPressHost` is provided around the
content so whichever of the three is hit, the pane is what moves.

**And then the pane bloomed into a clip, which I called a success.** The squash
went *inside* `animateContentSize`, and that modifier reports an animated size
and clips its content to it — so the pane grew into a box that would not let it
out and its four rounded corners came back flat. It is outside it now.

The finding is how that shipped. `press.sh` measures a **bounding box**, and a
bounding box is the same whether the shape inside it is a rounded rectangle or
one with its corners sliced off. It reported the pane growing, which was true,
and I read that as correct. The person who found it was looking at the very
screenshot I had attached to say it was fixed.

A numeric check was attempted and abandoned rather than left half-working: a
brightness threshold over the pane's corner is fighting a *textured* page —
the glass ground samples the feed — and two attempts found the pane's top edge
on the window's first row. **For a question about shape, the instrument is a
magnified before-and-after crop**, and that is what settled it: at rest a
rounded corner in both builds, and under a finger square in the old one and
round in the new.

**This is the fourth place the same seam has failed**, after the tab bar, the
like pill and the player's controls — and the second time `pressableGlassControl`'s
own comment turned out to be about it. That comment warned of a control getting
the material and *no* press; this is the material and the press landing on
different nodes.

### Both new loops went red while the app was right

Worth more than the fixes.

- **`labels=0` is ambiguous.** The watch layer covers the tab bar, so a chevron
  tap that missed looks exactly like a bar that collapsed. The loop said RED
  twice on a build whose own log said `showing=false → true`, which is the
  reveal working. It proves it left the watch screen now — `content-desc="Like"`
  gone — and retries the chevron up to three times, finding it in the tree each
  time rather than assuming a position, because a tap on the picture only
  *reveals* the controls and they fade.
- **A fresh launch does not mean nothing is playing.** The playback service
  survives `am force-stop`, so a miniplayer from the previous run was still on
  the bar and every scroll collapsed the capsule — which fired the loop's own
  setup check on a state that was correct. It closes any stale miniplayer first.

That is three loops in two days that were green or red for the wrong reason.
The pattern in all of them is the same: **a signal that is absent in two
different situations cannot tell them apart.** A missing label, a missing
heading, a missing node — each time the fix was to assert the *other* half of
the state as well.


## The search row moves to the bottom, and Android was counting the keyboard twice (2026-09-22)

Asked for as a layout change against a screenshot of Slack's search, with
*"kiểm tra android version luôn nha"* attached — and that instruction is the
reason this entry is mostly about Android.

### What changed

- **No chevron at the top.** `DetailBack` was the same arrow the saved shelf and
  a channel draw, and on this screen it was in the wrong place: the thumb that
  opened search is at the bottom of the phone, the field is at the bottom of the
  phone, and the one control for leaving was at the top.
- **The way out is an X in the row**, on the right, where the reference puts
  it. Its own circle, and it closes the **screen**; the mark inside the pill still empties the query. Two
  actions must not share a surface, so they do not share a circle either — and
  §7 made the difference explicit the moment it was needed: `strings.clear`
  had to be added beside `strings.close`, in both languages, or nothing
  compiled. The charter's rule that **the way out has to be on the screen** —
  Android's system back leaves the app, iOS has none — is still met. It moved;
  it did not go.
- **Air above the keyboard**, `GLASS_MARGIN` rather than a number of its own,
  because it is the same margin the row already keeps at its sides. `Space.md`
  was tried first and measured 12dp against the sides' 16 — the kind of
  four-unit difference nobody can name and everybody can see.

### The Android fault: `adjustNothing` is the other half of `imePadding`

On Android the row floated a few hundred pixels above the keyboard with the
miniplayer in the gap, where on iOS it sat flush. Both wrong, differently.

`AndroidManifest.xml` declared no `windowSoftInputMode`, so the window resized
for the keyboard **and** `enableEdgeToEdge` dispatched the inset — the parent
already stopped at the keyboard's top, and `imePadding()` then lifted the row by
a keyboard again. `android:windowSoftInputMode="adjustNothing"` makes the window
keep its size, which is what `imePadding()` assumes, and Android now matches iOS.

**The measurement that settled it was a red background.** Every indirect reading
disagreed with itself:

| | |
|---|---|
| `uiautomator` hint bounds | y=685, then y=964 on the next dump |
| `positionInRoot` on the row | `1391..2400` — a box whose top is below where the pill was drawn |
| a red background on that node | rows **834..1508**, and 1508 is the keyboard's top |

The last one is the only one that cannot be wrong about which node it is, and it
says the parent had already stopped at the keyboard. Two of the three others
sent me chasing a floating row that was a measurement artefact.

- **`uiautomator` bounds of `[0,0][0,0]` do not mean "not drawn".** The back
  chevron, the Idle title and its subtitle all reported zero bounds while a
  screenshot showed all three on screen. I read that as three broken nodes and
  it was three bad readings.
- **A pixel-only detector for the pill was built twice and abandoned.** "The
  first bright row above the keyboard" caught the keyboard's own top edge and
  reported a 1px gap for a pill 300dp higher; looking for a band 48dp tall then
  found nothing, because the pill is *glass* and differs from the page it floats
  on by a few grey levels. Recorded so nobody builds it a third time — for this
  screen the honest instruments are Compose's own coordinates and a marker
  colour.


## Three about the search screen's bottom row (2026-09-22)

Asked for after the row moved down there, and the first one is a reversal
inside the same message: the miniplayer had been excluded from search
altogether and then kept.

### The miniplayer arrived narrowed on screens with no tab bar

The narrowed capsule exists to open a berth **in the tab bar** for the player to
walk into, and there is no tab bar on a channel, a playlist or search. The
player read the same `collapse` anyway, so on those pages it sat as a
half-width bar with nothing beside it.

The fix is to put the **bars** back rather than force `collapse` to zero off
Home, and the second half of the request is what decides that: *"nếu quay về
lại home vẫn expand"*. Forcing the fraction would leave `hidden` still set
underneath, so returning to Home would snap the capsule shut again. Revealing
means the state is genuinely open and the next scroll is what closes it.
`LaunchedEffect(route) { bars.reveal() }` — one place, where four call sites
would each have had to remember.

### The keyboard could not be dismissed before anything was typed

It watched `results.isScrollInProgress`, which is a fact about the **results
list** — and on the screen's opening state there is no list, so a drag did
nothing. Reported with the miniplayer as the distinguishing detail; the
miniplayer was a coincidence and the results were the difference.

`hideKeyboardOnDrag` is an **observer on the root**: it reads the `Initial`
pointer pass and consumes nothing, so the list underneath still gets every
pixel. That is the shape the overflow menu's dismiss already established here —
*one is a lid, the other a doorbell* — and it fires once per gesture, because
what the caller needs to know is that a drag started.

### The row is the miniplayer's height

`Size.topBar`, not 48dp. The old number came with a good argument — this is the
one control the screen exists for, and a chip's 40 is sized for a row of chips —
and 56 serves that argument better. The real reason is the one the tab bar and
the miniplayer already share: two floating panes stacked up the same edge of the
same screen, and eight units between two of those is the seam this app has
unified twice, once in tint and once in height.

### Four detectors for one height, and the reason none worked

Worth more than the change. The row's pill **is not clickable** — only the
`BasicTextField` inside it is — so its height does not appear in the clickable
tree at all, and four attempts went looking for it there:

| | |
|---|---|
| two shell versions | returned an empty string; the loop went RED on its own arithmetic |
| a python version | found a 126px square and called the row 48dp — that node was the **miniplayer's own X button**, which is 48dp square and sits above the row |
| the same, filtered to "below the capsule" | found nothing |

"The square one" was not a unique description until "below the capsule" was
added, and by then the thing being described was not in the tree. The height is
answered by a crop of the row, where the two capsules' edges are flush, and by
both being laid out from one constant. **A check that keeps failing for its own
reasons is worse than no check**, so it was removed from the loop and the reason
written where it was.


## The drag aimed at Home's arithmetic on a screen with no tab bar (2026-09-22)

*"khi kéo video xuống, video ko rơi đúng vào chỗ mini player"*, recorded on the
**search** screen: the shrinking picture came down straddling the gap between
the miniplayer and the search row instead of arriving in the bar's round window.

Two expressions have to agree about one number to the pixel — the **padding**
that places the bar, and the **landing point** the watch layer aims the picture
at. This charter said so the day the drag was written: *"they have to land on
the same pixel, because `landingFromBottomPx` is built from those same three
terms."* They drifted anyway, because only one of them ever learned that the
search screen has no tab bar and a field row instead:

| | the bar's padding | the drag's landing |
|---|---|---|
| Home | nav inset + tab bar | nav inset + tab bar + bar height |
| search | nav inset + **field row** | nav inset + bar height |

So on search the picture was aimed a whole field row low — and it got worse the
same day, when that row grew from 48dp to `Size.topBar` plus its margins, from
48 to 88dp of error.

`miniPlayerBottomInset` is the one term now, with both call sites reading it and
a test for its three answers. The rule the comment carried was right and a
comment was not enough to keep it: **when two places must agree about a number,
the number is a function.** That is the same conclusion `barTravel`, `tabPress`
and `tabAt` reached, each after the same kind of drift.

Measured by holding a drag at its end with `input motionevent` and looking at
where the picture sits: inside the bar's round window on search, and inside it
on Home, which is the regression that mattered.


### The miniplayer's gap belongs to the miniplayer (2026-09-22)

*"khoảng cách mini player vs search bar như khoảng cách nó với bottom bar luôn
nha."* It was 22dp on search where the tab bar shows 6.

`MINI_GAP` is applied **inside** `MiniPlayer`, as part of its own bottom
padding, so the six units between the bar and whatever is under it travel with
the bar to every screen. What the search row's reservation has to be is
therefore the distance to the row's *top* edge and nothing more:
`SEARCH_FIELD_GAP + SEARCH_FIELD_HEIGHT`. The row itself pads only downward,
against the keyboard.

**The first version added `Size.miniGap` to that sum and was a double count** —
caught before it shipped, and only because the constant was read rather than
assumed. That is the third double-counted inset on this one screen in a day,
after the keyboard being both resized and inset, and the field row being in the
padding but not the landing point. A number that is already applied somewhere
is the hardest kind to see.


### The caret came back to the front of a surviving query (2026-09-22)

*"bấm search gõ text, xong bấm close, rồi bấm search quay lại, cái dấu nháy nó
trỏ ở đầu text search thay vì sau text."*

A `String`-valued `BasicTextField` focuses at position **zero**. The query
survives the close — the ViewModel holds it — so reopening put the cursor in
front of it and the next letter landed at the front.

**This charter already recorded the same fault, in the rename alert**, where
"test" became "xtest", and the fix there was a `TextFieldValue` overload on
`GlassTextField`. The lesson was encoded in the design system's field, and this
row does not use it: it is a pill with a magnifier and a clear button in it, so
it drives `BasicTextField` directly. That is how a lesson gets paid for twice —
and the general form is worth keeping: **a fix that lives in a component is only
as wide as that component's callers.**

- **The caller still owns the text; the row owns the caret.** Synced from a
  `LaunchedEffect` rather than during composition, and only when the two differ
  — typing updates the local value first and the query follows, so the common
  case does nothing.
- **Not `remember(query)`.** That is the obvious one-liner and it drags the
  caret to the end on every keystroke, which makes it impossible to type in the
  middle of a word. Checked rather than argued: tapping between the `o` and the
  `n` of "iphone" and typing produced `iphoZne`.

The loop reads a **typed character's position**, not the caret's pixels: type
one letter and read the field back, where the start gives `xiphone` and the end
gives `iphonex`. A cursor is a few pixels wide and blinks; the text it produces
is unambiguous.

Its own first version tapped the wrong X. Both the search row's close and the
miniplayer's carry `content-desc="Close"`, and with the keyboard up the row is
lifted above it while the bar stays behind the keyboard — so "the lowest one"
was the miniplayer's, and taking it closed the video and left the loop
reporting that the query had not survived. The row's is the one sharing the
field's band of the screen.


## Four version numbers, none of them agreeing (2026-09-22)

Found while cutting a tag. There are four places this project says which
version it is, and they had drifted apart with nothing to notice:

| | |
|---|---|
| newest git tag | `v0.1.1` |
| `versionName` | `0.1.0` |
| `versionCode` | `1`, never moved |
| `CFBundleShortVersionString` / `CFBundleVersion` | `1.0` / `1`, never moved |

**Nothing in the app shows the number**, which is why nothing caught it — and
it had already cost something real earlier the same day: with the iOS string
stuck at `1.0` there was no way to tell which build was on the phone, so a fix
measured on the simulator was reported as still broken because the running
binary was the previous one. The bundle *path* had to be used as a proxy.

The rule now: **one number per release and all four say it.** `versionName` is
the tag without its `v`; `versionCode` and `CFBundleVersion` are the release
count, which has to rise for a platform to accept an install over the last one.

Read back rather than assumed: `aapt2 dump badging` reports
`versionCode='2' versionName='0.1.2'`, and `dumpsys package` agrees after the
install.

## Two right changes that together drew no captions at all (2026-09-22)

Reported in one sentence: *"trên Android bật sub thì nó ko hiện"*. The track was
there, the sheet offered **Off / VI (auto)**, the menu showed it chosen, and the
picture carried nothing.

Neither change that caused it was wrong, and they were made on different days:

| | |
|---|---|
| `VideoSurface.android.kt` | hides Media3's `SubtitleView` — it and `SubtitleOverlay` disagreed about line breaks and drew every cue twice, stacked |
| `ExoVideoPlayer.rendersSubtitles` | `true`, and `WatchViewModel.loadCues` reads that as *"the player has this covered"* and never fetches the .vtt |

So the view that would draw a caption was hidden, and the code that would fetch
one was told not to bother. **Both ways of putting words on the screen were
removed by two changes that each fixed something.** Android draws them from the
Compose overlay now, which is what hiding the view was for, and
`SubtitleGuardTest` holds the two files to each other: *if the view is hidden,
the flag is false*.

- **No unit seam, and the reason is the shape of the fault.** It is a
  contradiction between two files; a ViewModel test is green throughout, because
  its fake player answers `false` — which is the case that works.

### A guard that reads source at run time is a task Gradle thinks is up to date

The guard was written, proved to fail, and then **did not run**: `jvmTest`
reported success on a tree whose `rendersSubtitles` had been flipped back to the
value that shipped the bug. All five guards here — architecture, untranslated,
press, scroll-room and this one — scan the tree with `File(...).readText()`, and
none of that is a declared input. It is worst for `androidMain`, which `jvmTest`
does not compile, so nothing else invalidates the task either.

`tasks.withType<Test> { inputs.dir(src) }` is what makes a guard a guard rather
than a test that sometimes happens to run.

### The loop lied three times, and each lie is a fact about this app

- **The clock is text.** `0:14 / 25:26` ticks every second, so a plain
  before/after diff of the semantics tree calls it new — the first run reported
  GREEN and what it had found was the player's clock.
- **A remembered preference means a toggle has no known direction.** Subtitles
  are a per-device preference, so the app opens with them *on*; the loop's one
  tap turned them off and reported RED on a build that draws them perfectly
  well. A one-sided check cannot tell *"turning it on did nothing"* from *"it was
  already on and I turned it off"* — so both states are read, and the run is
  green only when the words are in one and gone in the other.
- **The watch screen is a layer, so the feed is in the tree behind it.** Reading
  prose inside the player's rectangle picked up a Home card's meta line at those
  very coordinates. What is behind does not change when CC is pressed, so the
  loop takes what is in *every* sample of both states as the background and
  subtracts it.

Measured both ways on the phone's own release build: with the shipped
contradiction, nothing over the picture in either state; with the fix, a caption
in one and none in the other.

## One margin under the player's clock and zoom (2026-09-22)

Reported as the padding around the clock pill and the zoom button being too
large. Measured from Compose's own coordinates before anything was changed —
`Modifier.padding` is part of the row's own node, so its bounds *are* the box
and all three gaps come off one probe each:

| | |
|---|---|
| left | 8.0dp |
| right | 8.0dp |
| **under** | **24.0dp** |

One edge three times deeper than the other two. It is `Space.sm` on all three
sides now, and the two numbers it replaces were each answering something real
that did not need this much room:

- **34 cleared the seek bar's 32dp *target*.** The wrong thing to clear: this
  pill takes no touches at all — no `clickable`, and on iOS it crosses as
  `GlassItem(interactive = false)` because a readout is not a button — so it
  cannot steal that target. What it has to clear is the 3dp line that is drawn.
- **24 bought room at the other end**, where the transport discs are centred in
  a picture whose height is `width × 9 / 16`: 27.7dp of gap on a 411dp emulator
  against 13.3dp on a 360dp phone. Moving the row *down* is what opens that gap,
  so 8 serves that argument better than 24 did.

Fullscreen keeps its own arithmetic, computed from the same three terms the bar
is placed with — there the bar is not the picture's bottom edge but a floating
control inset from the screen.

- **The loop measures the three gaps, not the fix.** Red at `left 8.0 right 8.0
  under 24.0 — the gap under is 3.0x the gap at the sides`, green at 8/8/8, both
  on the phone's own release build.
- **Compose's coordinates answer both platforms at once.** The report was *"nó
  xảy ra trên cả iOS + Android"*, and this is one layout with one set of
  numbers — so a measurement on the emulator is a measurement of the iOS build's
  arithmetic too. Pixels would not have been: on iOS 26 these two panes are
  drawn by SwiftUI from rectangles Kotlin computed.

### What it is not: the two panes are different heights, deliberately

The same measurement showed the clock pill at 32.4dp against the zoom's 48.0,
and that is not a fault to even out. The zoom is a **button** and 48dp of height
is what keeps a near miss unlikely — the same rule the miniplayer's own buttons
follow, and the reason `ControlButton` grew sideways rather than downward when
the gear was reported as hard to hit. The clock is a readout and has no target
to protect. Evening them would either shrink a control below the platforms'
minimum or grow a readout into the picture.

## Four from one round, and three of them were a hole (2026-09-23)

Reported together, and three of the four are the same shape: **something was
drawn and nothing underneath it was claimed.** A screen that needs the display
awake and never asks; a form that needs room and never takes it; a pill that
looks like a field and answers nowhere but the line of text inside it.

### The screen slept on top of a playing video

*"trên android khi bật video, để lâu màn hình vẫn tự động tắt"*, in both modes.
Nothing in this app has ever asked for the display —
`grep -r 'keepScreenOn\|idleTimer' composeApp/src iosApp` came back empty.

The trap is that something *is* holding a lock, and it is the wrong one.
Measured with a video playing:

```
Wake Locks: size=2
  PARTIAL_WAKE_LOCK  'ExoPlayer:WakeLockManager'
  PARTIAL_WAKE_LOCK  'AudioMix'
fl=LAYOUT_IN_SCREEN LAYOUT_INSET_DECOR SPLIT_TOUCH HARDWARE_ACCELERATED …
```

Media3's lock keeps the **CPU** awake so the sound survives the screen going
off, which is §1 of this project's entire reason for existing. It says nothing
about the display, and the window's flags carried no `KEEP_SCREEN_ON` at all.
Neither platform can tell that the picture is moving: no touch arrives for
twenty minutes of a film, so the display timeout fires over somebody watching.

- **`KeepScreenOn` is `expect/actual`**, beside `ApplyFullscreen` and for its
  reason: no object with methods, only a call into whatever owns the platform's
  window. A composable because finding that owner is the work, and the **state**
  rather than an event, so a screen torn down mid-video cannot leave a display
  pinned on — `ApplyFullscreen`'s lesson about being left sideways, in a form
  nobody would see until the battery was gone.
- **The window flag, not a wake lock of this app's own.** The system releases a
  window flag the moment the app stops being what is on screen; a
  `SCREEN_BRIGHT_WAKE_LOCK` needs a permission and has to be released by hand
  from every path out, and the path that gets forgotten leaves a phone lit in a
  pocket. iOS's `idleTimerDisabled` is process-wide, so it is set from the state
  and put back on dispose for the same reason.
- **Playing, not open.** A paused video is a still frame and somebody who paused
  to read the comments has left the phone to its own timeout. Measured both
  ways: pause and the flag goes, press play and it comes back.
- **The expanded player, not the miniplayer.** The bar plays on across tabs and
  with the screen off — that is the feature — so holding the display awake for
  it would be this app spending battery on the one case it exists to make cheap.
- The loop reads the window's flags, and its first version read *ExoPlayer's*
  wake lock as "is it playing". That lock is held while paused too, so the loop
  could not tell a fault from the correct answer. It reads the player's own
  Play/Pause button now.

### The clock and the zoom button cleared the wrong thing in fullscreen

*"ở mode zoom nó có khoảng cách với timer slider dưới hơi cao"* — 40.0dp against
the 8.0dp the same row keeps windowed, measured through Compose's own
coordinates on a landscape emulator: row bottom 933px, seek line 1038px.

The sum was `navigationInset + Space.lg + SEEK_TARGET + Space.sm`, and
`SEEK_TARGET` is the bar's 32dp **touch target** while the line is drawn along
that target's **bottom** edge. So the row stood off the whole target and the
viewer saw the target as empty space. The same mistake the windowed number made
twice before — *"what it has to clear is the line that is drawn"* — in the one
place that had not been corrected.

- **Two places had to agree about one number and drifted**, so the number is a
  function: `seekLineFromBottom(navigationInset)` is read by the bar's padding
  and by `controlRowBottom`, and `PlayerControlRowTest` asserts the invariant
  the bug broke — *the gap above the line is the same margin in both modes*. It
  was red on exactly `Space.sm + SEEK_TARGET` before the change. This is the
  conclusion `miniPlayerBottomInset`, `barTravel` and `tabAt` each reached after
  the same drift, and a comment already saying so was not enough.
- **Compose's coordinates answer both platforms at once**, which is what the
  report needed — *"xảy ra cả Android + ios"* — since on iOS 26 these two panes
  are drawn by SwiftUI from rectangles Kotlin computed.

#### And lowering the row uncovered a dead half nobody had reported

With the row 8dp above the line, the 48dp zoom button overlaps the bar's 32dp
target by 24. The bar is written after the controls, so it was hit-tested first
and **won** — which was already true windowed, and measured: a tap at the zoom
button's own centre did nothing at all while one 35px higher entered fullscreen.
Half of that button had never worked.

`zIndex(1f)` on the controls block puts them above the bar for touches as well
as paint. Nothing is painted over — the line is below every pane, and the knob
only exists while `scrubbing`, which is one of the conditions that takes the
block off the screen — and a `Box` and a `Row` with no `clickable` consume
nothing, so the bar keeps everything between and around the two panes.

### The server-address form had no room and nowhere to go

*"ko có scroll lên trên Android, keyboard nó đè luôn input text, nghi ngờ ios
cũng thế"* — and it is one screen, so the suspicion was right.

Measured on a 1080x2400 emulator with the keyboard up, its top edge at y=1517:
Save at **1575..1638**, the one control the screen exists to reach, entirely
underneath it. The form had neither `imePadding` nor a scroll.

**Two halves and neither is correct alone.** The manifest declares
`adjustNothing`, so the window keeps its size and the inset is dispatched to be
applied in the layout — the search row's own comment records what happens when
both are done, which is the keyboard counted twice. This was the other side of
that coin: neither done at all. And even lifted, a short phone has less room
above a keyboard than this form needs.

`BoxWithConstraints` plus `heightIn(min = maxHeight)` keeps both. A
`verticalScroll` measures its content against an unbounded height, so
`Arrangement.Center` inside one has nothing to centre in and the form would sit
at the top of a fresh install — which is the look this screen was given on
purpose. The minimum puts the viewport's height back: centred while it fits,
scrolling the moment it does not. Verified at 680dpi, where it genuinely
overflows: `scrollable=true`, and Save reachable at 1056..1158 under a keyboard
whose top is 1180.

### The search pill was a hole in the shape of a field

*"ở màn search, bấm vào search field thì cái item dưới nhận action"*, and it did.

Only the `BasicTextField` answered. A single-line one is as tall as a line plus
the platform's minimum target and as wide as the box it is given, so inside a
56dp pill with a magnifier at its left, the icon, the pill's padding and a strip
above and below the text belonged to nothing — and neither did the gap before
the close circle or the margins at both edges of the floating row. Driven and
measured: a tap 50px left of the field's own node opened the video that happened
to be under the pill.

- **The pill is the field**, all of it, focusing it and asking for the keyboard.
  `press-guard:` rather than a bloom — what answers the finger is the caret
  arriving, and a pill that grew under a thumb placing a cursor is the wrong
  acknowledgement for the gesture.
- **The row is the floor of a bar**, exactly as `AppShell` draws one and for the
  same reason. It had every reason to have been written that way the day the row
  was moved to the bottom, and the charter's own note from that day records the
  clue nobody read: *"the row's pill is not clickable — only the
  `BasicTextField` inside it is — so its height does not appear in the clickable
  tree at all"*, written down as an obstacle to measuring rather than as the
  fault it was.

### Driving Android found three of its own

None of these were the app, and each cost a wrong verdict first.

- **Gboard's clipboard panel is not in the app's window.** `uiautomator dump`
  showed the Save button present and clickable while a screenshot showed a
  clipboard suggestion card covering the bottom half of the screen. Four taps
  went nowhere and were read as a broken button. **When a control that is in the
  tree does not respond, take a screenshot before reading any code.**
- **A video that has ended is not one that is paused, and not one that is
  playing.** A loop opened an 8-second video, pressed play, and reported RED on
  a build that was correct — the flag had been cleared because the video
  finished between the two readings.
- **Disabling the IME does not retract its inset.** `ime disable` plus a
  force-stop left `mInputShown=true` and an 883px inset still being dispatched,
  so the search row floated mid-screen and every coordinate taken from it was
  about a keyboard that was not there.

## The fullscreen title and its channel did not share a left edge (2026-09-23)

Reported from the phone with a screenshot: *"cái title và cái description trên
màn zoom mode nó ko đều kìa"*. Measured off that screenshot — title at x=398,
channel at x=365, **33px, 11pt apart** on an iPhone 16e at 3x.

Nothing was misplaced. A probe printing what Kotlin publishes to the platform
settled it in one line:

```
[DEBUG] title         x=119.0  w=413.0
[DEBUG] title-channel x=119.0  w=104.0
```

**The same edge, to the point.** So the gap opened while SwiftUI drew text
inside a rectangle Compose had measured — `GlassPane`'s whole contract is that
Compose owns the layout and the platform owns the paint, and this is the seam
between them failing in the only way it can.

`.frame(width:height:)` centres by default, and the rectangle is Compose's
measurement in **Compose's** font metrics. SwiftUI renders the same string
narrower — unambiguous on the clock, where a 74pt frame held 65.3pt of text and
the words sat 4.3pt in, half the 8.7pt surplus to the tenth. Every line
therefore drifts right by half a difference that **grows with its own length**,
which is nothing on `CNN` and 12pt on a seventy-character headline.

- **It hid because a long title truncates.** A truncated line fills its frame and
  lines up perfectly; only a title that *fits* has a surplus to be centred in.
  Four videos in a row on the simulator truncated, and each one measured green.
- **Leading everywhere was the first fix and it is wrong for the clock.** That
  pill would have gone from 14.4pt of padding on each side to 10 and 18.7 —
  trading an invisible fault for a visible one. So the choice crosses as
  `alignStart`, decided by the caller, because the caller is the one that knows
  whether anything is stacked beside it. Two call sites set it: the fullscreen
  title and the channel under it.
- **A symbol ignores it.** Compose centres those already — an icon lives in a
  box the size of its *button*, not of its glyph.

Measured after, on a title that fits: title 360px, channel 361px, both ~1pt into
a frame at 357 — which is the glyphs' own left side bearing. The clock's text
still sits 4.0pt in, unchanged.

### The loop, and what it took to make it honest

`panealign.py` reads the two left edges out of a screenshot and compares them.
Three things had to be fixed in the instrument before it told the truth, all of
them the same lesson in different clothes — **a fixed threshold cannot tell a
glyph from the picture behind the glass**:

- Its window reached past the pane, where the video is often brighter than the
  text, and it reported the title starting left of its own frame.
- The pane's rim is a bright diagonal a few pixels wide that reaches further
  left than any glyph, so the leftmost lit pixel in a row was the rim.
- `CNN` is short enough that a minimum run length written for the title threw
  the channel's band away entirely, and the script then said "one band" on an
  image with two lines plainly in it.

The window is given per image now and kept inside the glass, where the ground is
flat. Red on the reporter's own screenshot, green on the simulator after.

## The tab bar borrowed the system's inset and kept no margin of its own (2026-09-23)

Asked as a question from an Android phone — *"hình như Android cái bottom
tabbar ko có padding đúng ko?"* — and the answer is half yes. It cleared the
navigation inset, which is right for a row of touch targets, and added nothing
on top of it. So the frame around the one bar that is always on screen was
whatever the phone happened to say:

| | sides | bottom |
|---|---|---|
| Android, gesture navigation | 16dp | **24dp** |
| Android, three buttons | 16dp | **48dp** |
| iPhone 16e | 16pt | **34pt** |

Measured through the tab bar's own semantics rather than from pixels, and the
overlay switch (`cmd overlay enable …navbar.threebutton`) is what made the
middle row measurable without a second device.

**On gesture navigation the inset is exactly the strip the gesture pill is drawn
in**, so the capsule was resting straight on top of it with nothing between —
which is what "no padding" looks like. And on a device reporting no inset at all
the bar would sit on the screen's edge.

This is the fault `GlassSheet` was corrected for, and the tab bar was the last
floating pane still carrying it. That note says it already: *"It used to be
GLASS_MARGIN at the sides and the navigation inset below… beside the platform's
sheet that produced 34dp below against 16 at the sides, and an uneven frame is
what the eye actually reads."*

- **`Size.miniGap`, not a new constant.** The miniplayer keeps exactly this gap
  between itself and whatever is under it, the two bars rest on each other, and
  one number is what stops them drifting — the lesson this charter has now
  recorded for a bar's height, its tint, and the space around it.
- **Three places had to move together**, because three read "the tab bar's
  bottom is the navigation inset": the bar's own padding, `tabContentPadding`
  (a list that stops at the bar's pane stops six units low, and the last row of
  a feed is the one nobody can reach), and `miniPlayerBottomInset`, which is
  both where the bar is drawn and where the drag aims the shrinking picture.
- **The gap does not lerp away with `collapse`.** The term beside it does — the
  player moves into the row next to the tab circle — but a narrowed bar is still
  a bar at the same height, and dropping its margin would put the player 6dp
  low, resting on the thing it floats above. `BarTravelTest` holds that case
  separately.

Measured after, on the emulator: 16dp at both sides, **30.1dp** below; the
miniplayer 5.9dp above the bar with no overlap; and a drag held at its end puts
the picture inside the bar's round window.

## Below Android 11 nothing at all answered the keyboard (2026-09-23)

Reported after an Android 10 phone was tried, and the version is the whole
finding: *"tao test thì bị lỗi keyboard trên mỗi Android 10 thôi, vào search bấm
vào search thì keyboard hiện ra và che luôn search, tương tự server address"*.

Both screens, and only those two, because both are the only ones that move for a
keyboard. Measured on an API 29 emulator — the same element positions with the
keyboard up as with it down, to the pixel:

| | no keyboard | keyboard up |
|---|---|---|
| Server address | y 979 | y 979 |
| Check | y 1368 | y 1368 |
| Save | y 1515 | y 1515 |

`mInputShown=true` throughout, and the keyboard's top edge at ~1550. **Nothing
moved.** On API 36 the same form shifts up by a keyboard.

**Two mechanisms, and this app had neither on Android 10.** `WindowInsets.ime`
arrived in **API 30**; below it the platform reports no such inset, so
`imePadding()` adds zero. And the manifest declares `adjustNothing`, which is
right from 30 up — the search row's own note records what happens when the
window resizes *and* the inset is applied, which is the keyboard counted twice.
Under 30 that leaves the window not resizing and nothing to apply.

So `MainActivity` asks for `SOFT_INPUT_ADJUST_RESIZE` when `SDK_INT < R`, which
is the mechanism that predates the inset. The two cannot double-count, because
the inset that would be the second term is exactly the one that does not exist
there. Measured after, same emulator: the form rises 371px and Save lands at
1144..1207, clear of the keyboard; the search row sits on it the way it does
everywhere else. API 36 takes no new code path and measured unchanged.

- **`adjustNothing` in the manifest, overridden in code.** The manifest cannot
  say "it depends on the version", and the value that belongs there is the one
  that is right for every phone the household will buy next.
- **The charter's earlier entry was true and incomplete.** It said
  *"`android:windowSoftInputMode="adjustNothing"` makes the window keep its
  size, which is what `imePadding()` assumes, and neither is correct without the
  other"* — correct, and it never asked which Android versions have the other.

### Two things about driving old emulators

- **`-gpu swiftshader_indirect` dies on rotation.** Entering fullscreen killed
  both emulators mid-run with `Failed to find ColorBuffer`. `-gpu host` survives
  it.
- **The glass is not glass below Android 12.** `blur` needs API 31 and `lens`
  needs 33, so on Android 10 the bars and the watch page's ground are a flat
  tint with the content behind them perfectly sharp — measured, the feed's
  headline reads through the page at 54 against a ground of 43. The tint is
  doing its job; what is missing is the blur that destroys the letterforms.
  Recorded rather than fixed: it is the documented fallback, and the household's
  phones are newer.

## The AltStore install is guided rather than automated (2026-09-23)

The entry above ends *"The first install is still a GUI flow on the Mac with the
phone plugged in — AltServer's 'Install AltStore', the Apple ID, Wi-Fi sync,
trusting the profile, Developer Mode. Recorded as not automatable rather than
forgotten."* That is still true of the clicking and it was never the whole
story: the parts around it are checkable, and checking them is most of what
makes the flow survivable.

`tools/altstore-setup.sh` walks the seven steps. What it does *not* do is the
one thing that matters most: **the Apple ID password is typed into AltServer's
own dialog and the script never asks for it.** It says so on the screen where
somebody might otherwise offer it.

What it does instead is answer, from the Mac, the questions a person would
otherwise have to guess at:

- whether the IPA is older than the source — `versionName` against the built
  `CFBundleShortVersionString`, with an offer to rebuild, because AltStore
  spends seven days on whatever it is handed
- whether the Mac can see the phone, after the Finder step
- whether AltServer is running, and starting it if not — it has no window and
  no Dock icon, which is the first thing that confuses anybody
- **whether AltStore actually arrived**, by polling
  `devicectl device info apps` for `com.rileytestut.AltStore` rather than
  asking. A wizard that asks what it could check is one that believes a tired
  yes.
- whether the app is on the phone afterwards, and what version
- and it offers to add AltServer to Login Items, which is what makes the weekly
  refresh happen without anybody thinking about it

Three faults were fixed by reading it rather than running it, and all three are
the same kind — a shell that exits or lies where nobody would look:

- `[[ -f pid ]] && { kill … }` as a stage's last command **exits the script**
  under `set -e` when the file is not there, which is the ordinary case.
- `( cd X && python3 -m http.server & echo $! )` records the *subshell's* pid,
  not the server's, because `&` binds to the whole AND-list. The little server
  would then have outlived the wizard.
- `open_url "x-apple-finder://"` is a scheme nobody verified. `open -a Finder`
  is the one that exists.

## Pinch to fill the screen, and the crop that was never asked for (2026-09-26)

Reported from the phone: in fullscreen, a two-finger pan makes the video cover
the whole device — *"nhưng khi thả ra thì nó trở về original size"*.

The first finding is that **the app has no pinch gesture at all**. Nothing in
`composeApp/src` or `iosApp` calls `detectTransformGestures`, and there is no
`UIPinchGestureRecognizer` on the iOS side. So whatever was filling the screen
was not a zoom, and the number of fingers was incidental — a *one*-finger drag
did exactly the same thing.

`WatchScreen` drew the picture as `fill = drag > 0f`. That expression is right
everywhere it was written for: outside fullscreen the picture is travelling into
the miniplayer's round window, and a 16:9 frame fitted inside a circle is a
stripe with two black caps, so it crops from the first pixel of the gesture. In
fullscreen there is no journey — the box is `fillMaxSize` and never shrinks — so
the same expression meant *any* drag cropped the picture to the whole screen,
and the spring back to zero handed it straight back.

Measured on the emulator, as the width of the letterbox at each side of a
2400x1080 screen:

| | |
|---|---|
| at rest | **240px** — a 16:9 picture on a 20:9 screen |
| while the finger was down | **0** |
| two seconds after it lifted | **240** again |

- **Two questions, and one number was answering both.** `fill` is now
  `if (fullscreen) zoomedToFill else drag > 0f`. The drag keeps the crop it was
  written for and fullscreen gets a state of its own, because covering the
  screen there is something somebody asks for and expects to keep.
- **It is a fact about this sitting, not a device preference.** Subtitles,
  narration and autoplay are answers meant for every video; this one is about
  *this* film on a phone held sideways, and a 2.39:1 film cropped to a handset
  loses a third of every shot. Remembering it would mean a choice made for one
  video quietly cutting the edges off the next. It is given back on the way out
  of fullscreen from **one** place — a `LaunchedEffect(fullscreen)` — because
  two call sites leave fullscreen and the second one is the one that forgets.
- **`detectTransformGestures` could not be used**, and the reason is the whole
  design of this screen. That detector reports a pan for a *single* finger too
  and consumes what it reads, so it would have taken away the one-finger drag
  that collapses the video into the miniplayer — and the two are indistinguishable
  from the outside: the video would simply stop being draggable in fullscreen.
  `pinchToFill` waits for a **second** pointer before it consumes anything, which
  leaves the drag, the tap that shows the controls and the double tap that seeks
  exactly as they were. Once two fingers are down it consumes every change, and
  that is what stops the collapse drag running underneath a pinch: the fingers'
  centroid moves as they open.
- **The accumulator starts where the picture already is.** `calculateZoom`
  reports the change since the previous event, so the gesture keeps its own
  total; starting that total at 1 would make undoing a fill cost 11% when asking
  for it cost 12%, while the same reversal *within* one gesture costs the whole
  26%. Starting it at the threshold the current state sits on makes both the same
  movement, and leaves the clamp as the only thing holding the memory.
- **`fillFromPinch` is a named pure function with a test**, for the reason
  `wholeSeconds`, `barTravel` and `shouldRecoverStall` are ones: both directions
  compile, and a threshold the wrong way round shows up as a gesture that feels
  sticky rather than as anything that fails.

### Two fingers on an emulator

`adb shell input` is one pointer — `motionevent` has no second — so the pinch is
written straight at the panel's multi-touch protocol with `sendevent`, which
needs `adb root`. Two things cost time and are worth keeping:

- **This panel declares no `BTN_TOUCH`.** `getevent -pl` lists only
  `BTN_TOOL_RUBBER` and `BTN_STYLUS` under KEY, with `ABS_MT_PRESSURE` under
  ABS — so pressure is what says a finger is down, and the `BTN_TOUCH` every
  tutorial sends is silently dropped.
- **The rotation to use is not the rotation reported.** The panel stays portrait
  while the app is landscape, and Android reported `ROTATION_90` while the
  mapping that actually lands is the other one. Found by injecting a tap at the
  exit-fullscreen button's own coordinates and checking whether the app left
  fullscreen — a landmark with an unambiguous answer, rather than a derivation.
- **`getevent` buffers when its output is redirected**, so a partial capture
  read a moment later looks like events being dropped by the kernel. It was the
  file, not the input core.

Measured after: pinch out and the bars go to 0 and **stay** 0 two seconds after
the fingers lift; pinch in and 240px comes back; a one-finger drag in fullscreen
leaves 240px throughout; and a drag past the threshold still collapses the video
into the miniplayer.

## The scrub bar grew a picture (2026-09-27)

Reported as: dragging shows no image of the moment being aimed at, with the
suspicion that yt-dlp was at fault. It was not, and the charter's own note from
2026-08-31 had the shape of it right — *"the server has no storyboard… it is a
change in both repositories"* — while being wrong about what that costs. There
are no sprites to cut at ingest: YouTube publishes the whole ladder and yt-dlp
has always extracted it. The server repository's entry holds the measurements.

**What was here**: a readout, centred over the picture, saying the time. That
was the whole of it, and the charter's own words for this fault elsewhere fit —
*a readout is not a control* — except that here the readout was right and
incomplete.

- **The still covers the player.** It was a 90dp card floating in the middle
  first, and that was reported in one sentence — *"ủa nó ko fill player như
  youtube ở mobile hả"* — which is right, and the reason is that a card reads as
  a thumbnail *about* the video rather than as the video moving. Somebody
  scrubbing is looking for a scene, and a scene is easiest to recognise at the
  size it is normally watched.
- **So the rung had to go up, and that is a decision in the other repository.**
  Filling a 1080-pixel picture from a 160-pixel tile is a 6.75x enlargement:
  blocky, not soft. The server copies the 180-tall rung now, at 3.4x, and pays
  for it in disk. The card version did not need that and the full-bleed version
  cannot do without it — one change forced the other, which is worth saying
  because the two look unrelated in a diff.
- **Shaped like the picture, which is not the same as fitted.** The first
  version always fitted, with the right argument attached: a portrait upload is
  letterboxed in the same 16:9 box while it plays, so a still cropped to fill
  would be a different shape from the picture it replaced. True, and it answers
  the wrong question — the shape to match is whatever the *video* was asked to
  do, and in fullscreen the viewer can pinch it out to cover the screen.
  Reported from the phone: *"ở mode zoom, dùng 2 ngón tay pan ra để cho nó fit
  với màn hình, khi drag timer thì nó ko khít như video"*. Measured on the
  emulator at the time: the video's black bars were **0px** and the preview's
  **240px**.
  - `scrubPreviewScale` is a named pure function with a test, for the reason
    `fillFromPinch` and `barTravel` are ones: `min` and `max` both compile, both
    draw a picture, and the wrong one is only visible beside the frame it stands
    in for.
  - **The clip is an intersection, and both halves of it are load-bearing.**
    Fitted, the cell is smaller than the box and the clip stops the tiles around
    it bleeding into the letterbox; filled, the cell is larger and the clip stops
    it spilling over the page below.
- **Opaque.** A translucent still over a moving video is two frames of the same
  film at once, unreadable in exactly the moment it has to be read.
- **The clock moved to the foot of the picture.** Centred was right while the
  middle was empty — this charter's own reason, that it is where the eye already
  is. It is not empty any more, and a pill over the middle of a frame hides the
  subject of the one picture somebody is reading. It takes `controlRowBottom`,
  so it sits exactly where the corner clock sits.
- **`zIndex(-1f)`, and it is load-bearing.** The seek bar is written *before*
  this block, so a still filling the picture covers it. The bar is the one
  control that must survive its own gesture: it is what says where the finger
  is, and hiding it under the answer leaves nothing to aim with.
- **`frameAt` is a named pure function with a test**, for the reason
  `wholeSeconds`, `barTravel` and `fillFromPinch` are ones: nothing in the type
  system catches an off-by-one, and getting it wrong does not fail — it draws a
  confident picture of the wrong scene for the whole video. Read column-major
  instead of row-major and every moment shows the still five places away.
- **Clamped to the last cell of the last sheet.** The last sheet is usually only
  partly filled, so a moment near the end lands in a cell that exists while the
  one after it does not. Without the clamp the final seconds of every video have
  no picture — exactly where somebody hunting the closing scene drags to.
- **`StoryboardState`, not a nullable board.** Most of this library has no
  ladder, so "not asked yet" and "this video has none" are two answers the bar
  draws the same thing for, and a state makes that a decision rather than a
  coincidence. A `Ready` board is already known to be drawable, so no screen
  asks twice.
- **Its own port.** `StreamRepository` answers "how can this be played" — asked
  when somebody presses play, may involve talking to YouTube, and can answer
  differently a minute later. This asks what a *control* can draw, once per
  video, and its answer never changes. `NarrationRepository` is the other
  on-demand server asset and is not the place either: that one drives a job.
- **Every failure is "no preview".** A 404 means no ladder, which is most of the
  library; a refused connection means the video is not playing either and the
  screen already says so. The cost is stated rather than hidden: a preview that
  fails for a reason worth knowing fails silently, and the gateway's log is
  where it is written.
- **Asked for on opening the video, not on first touching the bar.** The first
  ask is the slow one, and the moment somebody wants a preview is the moment
  they are already dragging. The up-next rail's rule, applied to a control.
- **A broadcast is skipped**: no zero and no end, which is why narration refuses
  one too.

### The crop is a drawing instruction, because a layout could not be

The obvious construction is the browser's: the sheet as a child sized to the
whole grid, shifted by a negative offset, clipped by a box one cell wide. It was
built first, and it **fails past a distance**.

Measured, with the node reporting its full `2100x1181` and Coil reporting
`Success`: a shift of one tile (`-420px`) drew the right still; `-1260px` on the
same sheet a moment later drew **black**. Both `Modifier.offset` and a
`graphicsLayer` translation behave the same way, and the black is total rather
than partial. Whatever culls it lives below Compose.

A preview that works for the first column of every sheet is worse than none, so
the crop is now `drawBehind { clipRect { translate { painter.draw() } } }` —
no layer to place and nothing to cull. It is also the cheaper of the two for
what this does: the still changes on every frame of a drag, and this costs a
redraw where a modifier carrying a new offset costs a relayout.

- **`requiredSize` was a real fix and not this one.** `Modifier.size` is coerced
  into the parent's constraints, so the sheet was first squashed to one cell and
  then shifted by an offset measured for a sheet five times wider. It is gone
  with the layout approach, and the lesson stands for the next thing that has to
  be larger than the box clipping it.

### Measured on the emulator, on the release build

Open a video, hold a drag on the bar, screenshot: the picture is replaced by
the still of the moment under the finger, the time pill sits at its foot, the
red bar is still drawn along the bottom, and the still **changes with the
position**. The sheets are copied on opening the video.

The loop is a held touch (`adb shell input motionevent DOWN`, which `input tap`
cannot do) plus a screenshot, and it was read as an image rather than scored:
the first three attempts at a numeric check compared crops of crops, because
**macOS is case-insensitive and `a.png` had quietly overwritten `A.png`** — the
same trap this charter records from the KLIB hunt. For a question about what is
drawn, the instrument is the picture.

### Driving a pinch on the emulator, and a rotation that lies

Reproducing that took two things this charter had recorded in harder forms.

- **Two fingers go through `ABS_MT_SLOT` on one device.** The emulator lists a
  device per finger (`virtio_input_multi_touch_1..11`) and only the first is
  routed: measured, a tap injected on `event1` reveals the controls and the same
  tap on `event2` does nothing at all. `event1` declares slots 0..10, so both
  fingers belong on it. Measured after: the video's bars went 240px → 0.
- **The rotation to use is not the rotation reported.** `dumpsys` says
  `ROTATION_90` and the mapping that actually lands is ROTATION_270's —
  `(X, Y) → (1080 − Y, X)`. Found by injecting a tap at the exit-fullscreen
  button and checking whether the app left fullscreen, which is a landmark with
  an unambiguous answer.
- **In fullscreen the bar follows the controls, so the loop has to reveal them
  first.** A run that skipped it measured "both fill" on a drag that never
  registered — green for the wrong reason, and the reason the loop now asserts
  the overlay is up before it believes either number.

### The web app has it too, from the same numbers

`storyboardFrame` in `web/src/features/watch/domain/storyboard.ts` is the same
function in TypeScript, with the same tests, and the still is a
`background-position` on one `<div>` — so the browser holds one decoded sheet
however many stills come off it. There the gesture is **hover**, before anything
is pressed, which is why the bar tracks the pointer separately from the range
input's value: reading that would follow the playhead rather than the cursor.

**The taller rung reaches the web as a sharper picture, not a bigger one.** A
pointer hovering a bar wants nothing like a full-player still, so the scale
there now allows going *below* 1: the same 160x90 box, drawn from a 320-pixel
tile at half size. Measured after: `background-size: 480px 270px` in a box still
160x90.

Measured with Playwright against the running gateway: storyboard 200, a preview
element carrying `/media/4xil_0qwrKY/storyboard/0.webp` at
`background-position: -320px -180px` over `background-size: 800px 450px`, drawn
160x90 above the bar with the time under it.

**`npx tsc --noEmit` does not check that project.** It exits 0 on a file with an
unresolved identifier in it; `tsc -b`, which is what `npm run build` runs, finds
it. An unresolved `mediaURL` nearly shipped behind a green typecheck.

## A QA pass over the whole app, and three it found (2026-10-03)

A tester working from the charter wrote `docs/qa/test-cases.md` (122 cases) and
ran what the iOS Simulator allows; three bugs came back, all three fixed, and a
second pass confirmed them with no new ones. Not run, and recorded as such:
pinch, sound, the lock screen and rotation — the simulator has one pointer and
no ears.

- **Back from a channel opened inside a channel did nothing.** Channel → video →
  the channel's name, and `openChannel` remembered the route it was on — a
  channel — as where back should lead. Back then landed on a channel, and from
  there on itself, on a page with no tab bar. `channelOrigin` keeps the first
  origin: "one level, deliberately" was the right rule, and the level it kept
  has to be one that is not a channel.
- **The playlist page went stale two ways.** The header read `itemCount` from
  the first answer, so removing the last row left "1 video" over an empty page;
  and the page is composed under the watch layer, so a save from the watch
  screen's sheet reached it by no arrival of its own. `remove` moves the count
  with the row, and the sheet bumps `playlistEdits`, which both playlist screens
  refresh on. *Arrival* is not the only way a page's contents change, which is
  the general form of the second half.
- **A YouTube result with a custom thumbnail was a grey box**, and that was the
  server: it stripped the query from every still, and `hq720_custom_N.jpg` is a
  404 without the signature YouTube handed out. Fixed there; its changelog has
  the measurement.

### One sighting that would not come back

While the simulator was being set up, a screenshot six seconds after a cold
launch showed **Settings** with profile **KuTeo**, and a tap a minute later
landed on **Home** — while the device's stored profile is Tuấn Khanh, which
only the profile page writes. Four cold launches from Settings afterwards,
sampled through the accessibility tree every 0.4s, and a ten-frame screenshot
burst, all went straight to Home with nothing before it. No loop, so no cause
is claimed. The cheapest explanation is a stale picture of an older session
shown while a freshly installed Debug build was still starting; the thing to
check, if it is ever seen on the phone, is whether the profile name changes
with it.

### Driving the simulator, written down at last

This charter has described synthesised `CGEvent` clicks three times and never
kept the code. `tools/sim-touch.swift` is it — tap, drag with a hold at the end,
long press, all in device points, finding the Simulator window itself — and
`tools/sim-ui.py` reads every element's label and centre from `idb ui
describe-all`, which *does* see this Compose scene where `idb`'s tap does not.
Together they are the loop the test cases were run with.

- **Labels before coordinates.** The first tap of this pass landed on a feed card
  instead of a Settings row, because the app had moved from Settings to Home
  between the screenshot and the tap. Finding the element by label at the moment
  of the tap is what made every later step trustworthy.
- **A process started from a tool's shell dies with that shell.** Swapping the
  ingest service with `nohup … &` left it dead a second later; it has to start in
  a session of its own (`start_new_session=True`), with the environment read
  from the old process through `sysctl KERN_PROCARGS2` rather than retyped.

## A whole-project review, and four it found (2026-10-03)

Two reviewers read the whole tree at v0.1.10 against this charter, one for the
rules it states and one for the behaviour it asks for. Five findings came back
marked HIGH; four were confirmed by reading and fixed, one was not HIGH.

- **The last video's narration played over the next one.** `advanceTo`
  cancelled the poll and never told the player, which outlives the video and so
  kept its clips — lines of one video at that video's times, ducking the next
  until its own pass started after its captions. `player.narrate(emptyList())`
  on the way out; red in `WatchQueueTest` first.
- **Android ignored `autoPlay = false`.** `ExoVideoPlayer.start` called
  `play()` on every load, so the port's contract — `load` buffers, `play` is
  separate — held on iOS only, and the restored miniplayer started talking on
  launch. `play`/`pause` record the intent, `load` clears it, and `start` sets
  `playWhenReady` from it — *set*, because `playWhenReady` survives
  `setMediaItem`. Remembered rather than forwarded because the first load lands
  before the service connection does. Measured: PLAYING on launch before,
  PAUSED after, and a video opened from the feed still plays.
- **"(auto)" was English in the Vietnamese sheet.** `trackLabel` held it as a
  literal; it takes `Strings` now, like every formatter. The untranslated guard
  cannot see a literal outside a composable, which is the gap it slipped
  through.
- **A broken playback said nothing.** Both players wrote `PlaybackState.error`
  and nothing in `ui` read it. `failed` names the case — an error with nothing
  playing and nothing buffering, so a recovery in progress is not one — both
  players clear the error once playing resumes, and the watch screen draws
  "could not play" with Try again *in place of* the controls: over them, on iOS
  26, it would sit under the SwiftUI discs.
  - **Not reproduced end to end.** Cutting the emulator's network only buffers:
    Media3 keeps retrying past two minutes and never reports. The overlay was
    verified by forcing the state on both platforms, and Try again by the
    gateway logging one more stream request per press.

**Not HIGH, and why:** English fallbacks in ten ViewModels' error states. Only
Home and Watch draw that text, and there it is a diagnostic — usually the
exception's own message — under a translated title. The MEDIUM and LOW findings
(a `ui → data` import of `ServerNotConfigured`, defaulted flags on
`WatchSession`, wire spellings reaching `UnavailableCopy`, playlist and channel
ViewModels piling up in the activity store, three screens without previews,
`X-User-Id` attached by hand at forty call sites) are recorded here and not
fixed in this round.

## The glass forgot the page after a detail page, and six MEDIUMs (2026-10-03)

### Only the arriving page records

Reported with exact steps: Home → Search → close, and every pane on Home — the
tab bar, the miniplayer, the search button — turned flat grey and stayed that
way. QA then found the same on Channel back, Watch history back,
Subscriptions back and Search → channel → back, on iOS and on Android alike.

All pages share one `LayerBackdrop`, and the library's `LayerBackdropNode`
clears that backdrop's coordinates in `onDetach` — read off the bytecode,
since the artifact ships without sources. A page leaving by an animated
transition detaches *after its exit animation*, by which time the arriving
page has set them, so the leaving page wiped them and nothing set them again:
the arriving page's node only reports a position when it moves, and scrolling
a list does not move it.

`LocalGlassSourceActive` is provided by the route switch as `current ==
route`, and both `glassSource()` and `AppShell`'s recording withdraw when it is
false. The leaving page detaches as the transition starts, before the arriving
page is placed.

- **Why some pages never showed it** — Saved, a playlist, Voice, Language — is
  not established. The fix does not depend on it: no page records while it is
  leaving.
- **The loop is a tab-bar PSNR against a fresh-launch shot** of the same page:
  `inf` when the glass still shows Home, 17–27 dB when it does not. A baseline
  taken after other navigation can already be broken, which QA found by having
  a whole pass come out green.
- **Measured**: all five paths `inf` on iOS after, and the Search case twice on
  Android; the miniplayer by eye, since its marquee defeats a pixel compare.

### Six MEDIUMs from the review, each red first

- **Progress after a seek back.** `position - lastReported` went negative and
  nothing was reported until the playhead passed the old place; and the
  baseline was the stored position even when a finished video restarted at
  zero. `progressDue` is a distance in either direction.
- **Off, then close, left the server narrating.** The switch is not evidence of
  a pass — off leaves it running on purpose — so the close button now cancels
  the pass this sitting *asked for*.
- **Search said the library was unreachable while somebody typed.** A search
  cancelled by the next keystroke was caught by `runCatching` as a failure.
  Cancellation is rethrown, as `WatchViewModel` already did.
- **Home: the last answer won, not the last question.** `loadMore` wrote back a
  snapshot from before its request (a "not interested" row returned) and `load`
  kept no job (a slow chip landed over the one moved to). Every chip switch
  abandons what is in flight, a page is merged into the state as it is now, and
  a switch clears the `loadingMore` an abandoned request can no longer clear —
  a third test, written when the first fix uncovered it.
- **The save sheet reported success over a refusal.** Only accepted changes
  become the baseline, refused rows are put back, and the sheet stays open
  saying so.
- **The server address stopped the video.** The watch ViewModel lived under
  `session != null && browsing`; it is held whenever there is a session and
  `browsing` only decides what is drawn. No unit seam — measured on the
  emulator by counting the gateway's `stream offered`: 110 → 111 before, 107 →
  107 after.

### A QA pass picked a profile it was told not to

The glass pass left the simulator as KuTeo, which is what changed the
playlists it saw. Put back through the Profile page. And `simctl spawn defaults
write com.xtube.com …` does **not** reach an app's own preferences — it reported
the new value back while the app went on reading the old one from its
container.

## Android TV, built for a remote rather than shrunk from a phone (2026-10-24)

The household's television is a **Chromecast with Google TV** — Android 14,
1920×1080 at 320dpi, so 960×540dp — and it installs the same APK the phones do.
The server's Phase 3 `/tv` web UI is replaced by it (server charter §7); the
decisions below were settled up front with the household and then measured on
that Chromecast, driven over `adb` at `10.25.113.114`.

**One APK, one flag.** `LEANBACK_LAUNCHER` and a banner put the app on the TV's
home screen; `touchscreen` and `leanback` are declared not-required so phones
keep installing it. `MainActivity` asks `UiModeManager` whether this is a
television — never the window's size, which a tablet beats — and passes
`television` to `App` with **no default**. `LocalTelevision` carries it. iOS
passes `false`.

**What differs on the TV, and nothing else.**
- `TvShell`: a rail on the left (Search, Home, Playlists, Settings) that opens
  with labels while focus is in it, instead of the phone's bottom bar.
- `TvHomeScreen`: every phone chip as a shelf — Continue watching, Missed,
  Live, Recommended, then each topic, fetched as the remote reaches it
  (`TvHomeViewModel`, `shelvesFrom`). An empty shelf is not drawn.
- `TvWatchScreen`: the picture fills the screen, always; no miniplayer and no
  drag. The phone's `WatchViewModel` drives it unchanged except for a ceiling
  parameter (`maxHeight`, no default: 720 on a phone, **1080** on the TV, the
  screen's own height — above it the server's ladder is AV1 only).
- `WhoIsWatchingScreen`: asked on every launch when the household has more than
  one member (`asksWhoIsWatching`), the last viewer focused.
- `TvSearchScreen`: a keyboard on the page, YouTube's TV app's seven columns,
  with a Vietnamese layout (ă â đ ê ô ơ ư and five tone keys — `withTone` puts
  the mark where spelling puts it, including *qu*, *gi* and *ươ*) and the
  remote's microphone through `RecognizerIntent` (`rememberVoiceSearch`, null
  and undrawn where there is no recogniser). The system keyboard on this
  Chromecast covered the results and asked to be typed on from a phone.
- The phone's list pages (search results, a channel, a playlist, saved,
  history) are reused: `VideoCard` and `ExternalVideoCard` draw a `TvVideoRow`
  on a television, because the phone's full-width picture is half a 960dp
  screen.
- Home's button pauses (`LifecycleEventEffect(ON_STOP)` → `watch.pause()`, never
  a toggle). Measured: PLAYING → Home → PAUSED, and still paused on return.

**Focus is the press's other half.** `clickable` is focusable and answers OK, so
every control that goes through `pressable` was reachable from a D-pad without
being touched. Focus is worn by `GlassPress` beside the press: a rise of up to
`FOCUS_SCALE` (1.08) capped at 16dp past each edge (`focusScale`), and a white
rim with a dark hairline inside it, so it reads on a selected (white) row too.
Only in keyboard input mode — a phone never shows it. Measured fixes on the way:
- A shelf card is nearly square, and the rim's shape-from-size rule ringed it
  with a **circle**; now only small squares are circles, and cards pass their
  shape (`rimShape`).
- A full-width settings row grown 3% lost both ends of its rim to the list's
  clip; anything 480dp or wider keeps its size and wears the rim only.
- **Every row on Home rose four to six dp and settled back with each left or
  right press**, measured frame by frame off a `screenrecord`: the focus target
  sat inside the rise's `graphicsLayer`, so it reported its bounds part-way
  grown and the list scrolled to fit them. `pressable` now orders lift → target
  → bloom (`pressLift`, `pressBloom`). An override of the TV's pivoting
  `BringIntoViewSpec` was tried first and was not the cause; it was removed,
  and with it the focused row centring that the household had noticed was gone.

**The floating back arrow was a trap.** `DetailBack` floats over a page's list,
and Compose's two-dimensional search does not count the list as *below* it, so
a remote that landed on the arrow could go nowhere — down and right did nothing
on every page reached from a menu. A remote has a Back key; on a television the
arrow is not drawn.

**The picture.** A SurfaceView shows through a hole punched in the window, and
on this Chromecast the hole is punched only where a frame redraws. With the
controls hidden at the start of a video, a 1024px tile and then jagged patches
of `#101010` — Home's ground, measured by pixel — sat over the film. Removing
the window background looked like a fix once, only because a full-screen
overlay had happened to redraw everything. The TV's `PlayerView` uses a
**TextureView** (`tv_player_view.xml`; only an XML attribute can choose it);
the phone keeps its SurfaceView.

**Back, one layer at a time, from one handler.** On the TV a video opens with
nothing over it; down brings the controls with focus on the suggestions; Back
takes away the panel, then the controls, and only then closes the player —
which on a television is the close button (stop, and cancel narration). It was
a second `BackHandler` inside the player first, and the same press hid the
controls on one run and closed the video on the next: which of two handlers is
asked first is not a thing to rely on. The player hands `App` a step instead
(`onBackStep`), and `App`'s one handler asks it before closing.

**Focus comes back to where it was.** Closing the player handed focus to each
page's first control, and the page scrolled up to meet it — reported as every
list "resetting". `focusRestorer` did not do it. Every `pressable` and
`focusStop` writes itself into a `FocusMemory` as it gains focus (TV only);
`App` marks it when the player opens and restores it two frames after it
closes. Measured: the screen before opening and after closing are byte-for-byte
identical on Home and on a playlist.

**Measured against YouTube's own TV app**, on the same Chromecast, by the height
of a capital in its screenshot: shelf cards 264dp (360dp on the first shelf),
18dp apart; titles 18sp on a 24sp line; channel and views 13sp on two lines;
the rail's glyphs centred 39dp in and the shelves starting at 78dp. Shelf
headings are 20sp rather than its 16, at the household's request — beside 18sp
titles, 16 read as lost.

**Painted glass only.** No sampled backdrop on the TV: `LocalBackdrop` is null
there, so every glass falls back to its painted form, and the search field —
sampled glass on a phone — gets a solid floor, because painted glass over a list
is the list showing through.

**Guards.** `FocusGuardTest`: a pointer gesture (`detectTapGestures` and the
drags) needs a key handler in its chain or a `focus-guard: <reason>` beside it.
Proven to fail on the level slider before the slider learned left and right.
Six guards, 349 tests.

## The television's second evening: back, focus, grids and a second activity (2026-10-24)

Reported by the household from the Chromecast while it was being built, each
measured there before and after.

**Two narration voices were two activities.** Narration on, Home, the app's
tile again, play: two voices on the same line, and the switch silenced only one.
`dumpsys activity activities` showed the task holding **two** `MainActivity`s —
the launcher's intent did not match the task's, so Android stacked a second one,
and each composed its own player with its own pair of narration speakers over
the one shared video. `android:launchMode="singleTask"`; `ManifestGuardTest`
went red on the manifest first. After: one activity.

**Back from a page put focus on the wrong thing — the same cause everywhere.**
Settings → Subscriptions → back landed on the first row (and once on the rail),
and every list "reset" when a video was put away. Three faults under one
symptom:
- *The covered page was rebuilt.* The tabs are now composed under every page
  opened from them on a television, the way pages stay under the player, so
  coming back is uncovering. Nothing covered may take focus (`onEnter` →
  `cancelFocusChange()` while covered).
- *Not every control said where focus was.* `FocusMemory` was written from
  `pressable` alone; Settings' rows hold their own `GlassPress`, so the memory
  still held the rail and restored focus there — measured with a logged build:
  the restore "succeeded", onto the rail item. It is written in `pressLift` now,
  which every press goes through. The memory is a **stack**: a page covers a
  tab, the player covers the page, and each uncover restores its own mark.
- *A page arriving asked for focus before it had any.* Two frames in, the
  playlist page showed only its skeleton, the request found nothing, and focus
  stayed on the hidden tab — the remote moved through a page nobody could see.
  Focus is cleared from the covered tabs at once and the page is asked every
  frame until a control takes it.
Measured: the screen before opening a page and after coming back are
byte-for-byte identical on Settings and on a playlist.

**Layered back in the player.** A video now opens with nothing over it; down
brings the controls with focus on the suggestions; Back takes away the panel,
then the controls, then closes. A video that ends with autoplay off brings the
suggestions up on its own, as down would.

**Grids.** The playlists tab, a playlist, the saved shelf, history and a
channel are grids of the shelves' cards on a television (`TvGrid`), three
across — `GridCells.Adaptive(264dp)` fitted two once the gaps were counted.
~~A grid scrolls only to uncover the focused card: the TV's pivot, kept for
Home's shelves, pulled a channel's grid up and cut its avatar off.~~
**Superseded the same night** — the household wanted the focused card held
where Home holds it; the grids pivot again and a page's heading brings itself
whole (`headingItem`). See "The television's third evening". Pages keep
no bottom margin, so a grid runs off the screen's edge as the shelves do.
Their loading skeleton is the grid's, not the phone's column of full-width
pictures — on a television one grey block the height of the screen.

**Search** is two columns — the query and an on-screen keyboard held still on
the left, results scrolling on the right — because stacked, the Vietnamese
keyboard's six rows walked the query off the top of the screen.

**Narration from the controls.** A speaker button beside the player's settings
on the television; on the **phone** it replaces the captions button by the gear
(captions stay in the gear's sheet), at the household's request. Filled and
outline glyphs for on and off.

**Smaller measured fixes.** The rail's rows 12dp apart, so the focused row's rim
and the selected row's white pill no longer touch; a card's title holds no blank
second line before its channel; the up-next row in the player is smaller and
without meta lines, which were cut off at the bottom.

**Cleanup** after a four-angle review: one `TvThumbnail` for the card, the row
and the playlist tile; `TvVideoRow` overloads for a library video and an
upstream one; one section title; `tabLabel` shared by both shells; the watch
callbacks shared by both players; the TV backdrop decided once; dead TV branches
removed from the phone's search components.

## The television's third evening: rows keep their place, Home catches up, long press (2026-10-24)

Reported from the sofa; fixed on the TV emulator (`mytube_tv`, 1920×1080) while
the set was off for the night, each measured there by screenshot.

**Down landed on the next shelf's second card, every time.** Compose's default
search is geometric, and a shelf that has scrolled holds its focused card a
third of the way across — over the next shelf's second card. Each row now
remembers the card it was left on (`RowMemory`, hoisted above the column) and
focus *moved* into a row goes there, followed by id if the row has reordered,
or its first card if never visited (`rowEntryIndex`, `entersAt`). Up next in
the player always enters at its first video. Measured: right twice on the first
shelf, down → the second shelf's first card; up → the card left on.
- **Only a move is redirected.** A card asked for by name arrives as
  `FocusDirection.Enter` and is let through — the first build sent the save
  sheet's focus hand-back to up next's first card instead of the one it was
  opened from.

**Up past the seek bar did nothing.** With up next showing, up walked to the
seek bar and stopped there; the controls stayed. Up that finds nothing above it
now takes the controls away, as Back does — handled in `onKeyEvent` on the
player, after the focused control and before the root moves focus.

**Home did not refresh after a video.** Home stays composed under the player,
so nothing asked again: Continue watching and Missed were the launch's.
`TvHomeViewModel.catchUp()` asks again as the player goes, with the shelves left
on screen — fixed shelves taken whole, topic shelves already asked for kept
(`caughtUp`), a failure leaving what was there. Test red first on the reported
symptom.
- **The card focus was handed back to could vanish.** Watched from Missed, the
  video left Missed in the new answer; the focused node left the composition and
  Compose gave focus to the first thing on screen — the rail, which opened over
  the shelves (screenshot). The focused card stays in its row until focus leaves
  it (`keptInPlace`), and a shelf that empties while focused stays too.

**The rail's current tab picked again goes to the top**, as YouTube's TV app
does: Home scrolls every shelf and the column to the start, focuses the first
card and catches up; the playlists grid and Settings scroll to the top
(`ReturnToTop`). Two traps on the way: `scrollToItem` on a shelf scrolled out of
the column waits for a layout that never comes (`requestScrollToItem` instead),
and picking a tab moved focus right *after* Home had taken it, stepping off its
first card — the rail now moves focus only if it still has it.

**Grids pivot like Home** (`TvGrid`), reversing the evening before at the
household's request. The heading is what the pivot cut off, so the heading
asks for itself: `headingItem` wraps a page's heading in a
`BringIntoViewResponder` that answers any focused control inside with the
heading's whole rectangle, and since the heading is the grid's first item the
grid can only stop at its top. A channel's sorts moved into its heading item —
as a second item, its own top would have been held a third of the way down.
Measured on 3Blue1Brown: subscribe and the sort chips both show the avatar.

**A card's menu from the sofa: hold OK.** A card on a television has no dots a
remote can aim at. `pressable(onLongClick)` uses `combinedClickable`, which times
a held OK the way it times a held finger (only when there is a long press — every
other control still goes through `clickable`). Every TV card and row offers the
phone's menu for the same video, from one list (`videoMenu`): save to playlist,
or remove on the saved shelf and a playlist; search's upstream rows save from
the address. The menu is a solid pane on a television — the painted fallback let
the card title under it read through, a word from its own label. The player's
controls stay up while focus is outside them (a sheet opened from up next), or
the card focus returns to would have been hidden and gone.

**QA and cleanup.** A test agent added 34 tests and found two real faults in
`catchUp`, both red before the fix: it cancelled the fixed shelves' next pages
*before* knowing the new answer would arrive, so a failed catch-up left a row
`loadingMore` for ever; and a next page asked for *during* the catch-up was
never cancelled, appending the old ranking's second page to the fresh first.
The cancel now happens as the new answers land, over whatever is in flight then.
A four-angle review: each shelf's card left on is plain fields with a requester
per card chosen as focus arrives (as snapshot state, every left or right
recomposed every card on the shelf), menus remembered per video, a menu anchor's
bounds computed when it opens rather than on every scroll frame of every card,
`saveTargetOf`, `videoMenu` for the phone's upstream dots too, and
`FocusMemory` handing focus back to the control focused before the marked one
when that one has gone — a card removed from the saved shelf by its own menu.
Skipped: a solid fallback for every sheet on the TV (not reported), moving
`catchUp` into the player-close effect (it is declared before the profile it
needs), refetching only two of Home's five answers (Recommended changing after
a video is wanted).

390 tests, all green; phone checked on the `mytube` emulator — Home, the dots
menu — unchanged.

**A second review, of the whole television branch.** Applied:
- `pressLift`'s lift is set at placement, not by `zIndex(...)` in composition —
  every press of the remote recomposed the control losing focus and the one
  gaining it.
- The three `pressableGlass*` variants are one body with the material passed in;
  `pressSquish`'s unused rim parameter is gone.
- `FocusMemory.mark()` returns a `FocusTrail` the caller keeps. The shared stack
  could hand one effect another's mark: opening a channel from the player closes
  the player and changes the route in the same frame.
- One `claimFocus` for "clear, then ask every frame for ten seconds", which the
  page and the modal had each written out.
- `WatchState.Playing.canNarrate`, which the doc had named and nothing defined;
  the television's row and its settings panel had drifted apart (`live` against
  `isLive`).
- Up next's and search's menus remembered per video (the playhead tick and every
  key of the keyboard recomposed those rows); the watch screen waits two frames
  (`awaitPlaced`) before moving focus, not one; `commitDraft`/`showControls`.
- `TvGridCard` for the four pages of videos, and a card in a grid fills its cell
  itself; `saveTargetOf` for an upstream result; the phone skeleton's line
  reused on the television.
- The phone `VideoCard`'s television branch was dead — every page that draws it
  returns its own grid first on a television — and went, with `TvVideoRow`'s
  `trailing`.
Skipped: one `pressTarget` primitive for the nine controls that still squash
around their click (phone components, beyond this branch); `TabScaffold`
drawing `TvMessage` (changes the error screens); a `TvWatchActions` holder;
one load-ahead helper for three list types; `switchProfile` shared by the two
profile pickers (different jobs: only the Profile page clears a sitting).

## The television, walked through case by case (2026-10-25)

Forty-five cases written down and run by hand on the TV emulator, a screenshot
at each check — the cases and every result are in [`docs/tv-qa.md`](tv-qa.md).
38 passed first time; of the 7 that failed, 6 are fixed and re-checked.

- **A channel's sort stuck on its skeleton for good.** While a sort is out the
  grid has no cards, so its "near the end" check asks for the next page — of the
  old order — and that answer was written over the state as it had been when it
  was asked, `sorting = true` included. `loadMore` waits while sorting and merges
  into the state as it is now, only if the order is still the same. Red test
  first: `aNextPageAskedForDuringASortDoesNotUndoTheSort`.
- **A focused card that a new answer moves takes the row with it** — Continue
  watching puts the video just watched first, and the card sat cut off at the
  left edge.
- **The narration button lost its rim when switched**: on and off were two
  modifiers, two remembered presses and two focus targets.
  `pressableGlassSurface(selected)` is one.
- **Closing the player's side panel hands focus back to the button that opened
  it**, not to play.
- **Captions are not drawn under the player's controls**, where they read
  through up next's scrim.
- **A modal pane with nothing to sample is solid** (`GlassBackdrop`'s fallback at
  `TINT_MODAL`): on the television the save sheet let the card titles behind it
  read through.
- **Search opens on the keyboard**, not the microphone: a page may name its
  first control (`LocalPageEntry`), asked before the page itself.

Open: a page reached from a page starts from its first control when it is come
back to — it is composed again. Keeping each page's saved state is the fix and
is larger than this pass.

391 tests, all green.


## The profile question once, the spinner until the picture, a refusal read right (2026-10-25)

- **The television asks who is watching once.** It asked on every launch, and
  the same person answered it every evening. `asksWhoIsWatching` now also takes
  the stored profile id: asked only while it names nobody in the household —
  never answered, or the member chosen was removed on the server. Changing hands
  is Settings → Profile, as on a phone. Red first on the reported symptom
  (`a television that has been answered for does not ask again`); checked on the
  TV emulator — straight to Home, and a profile switched in Settings survived a
  relaunch.
- **A video opening keeps its spinner until the first frame.** Reported: a
  spinner, then seconds of black, then the picture. Measured on the TV emulator
  with Media3's `EventLogger` on the service's player: BUFFERING 0.19s after the
  press, the first frame 3.24s later, READY a millisecond after that — and the
  spinner shown only for the 0.2s the stream took to resolve. The player's
  buffering report arrived while `WatchState` was still `Loading`, was dropped
  ("nowhere to go"), and `Playing` was then built with `playback =
  PlaybackState()`, a blank that says nothing is loading. Media3 reports nothing
  more until READY. `Playing` now starts from `player.state.value`. The test
  (`WatchBufferingTest`) first passed for the wrong reason: its fake settings
  answered at once, so the report never fell in the gap; on a device those reads
  suspend, and with a `delay` they do in the test too — red, then green.
  Re-recorded: the spinner in every frame until the picture.
- **The iPhone, the same request, three faults.** Recorded on the simulator
  at 4 fps, a cold video opened to 1.5s of black with nothing on it, then the
  "Loading video…" badge, then the picture; one opened from up next showed the
  *pause* icon over black for 2.5s.
  - The phone's player slot drew nothing while the stream resolved: the
    comment said the skeleton draws the picture, and the skeleton's own KDoc
    says it deliberately does not. The badge is drawn there now, in the place
    the buffering badge takes, so it stays put from the tap to the first frame.
  - `AvVideoPlayer` never set `isBuffering`.
  - AVPlayer's own `Playing` is not a picture — that was the pause icon over
    black. `isWaitingForBytes(wantsToPlay, waitingToPlay, playedSinceLoad,
    itemFailed)` decides: asked to play, and either AVPlayer is waiting or the
    playhead has not advanced across two ticks since the last load, seek or
    reattach. A failed item is never waiting, or `failed` (withheld while
    buffering) would trade "could not play" for an endless spinner. Six cases,
    red first. Re-recorded: the badge from the first black frame to the first
    frame of picture, gone on the next.
- **A private video said "Illegal input: Unexpected JSON token at offset 15".**
  Found while driving the simulator: the gateway has answered a refusal as
  `{"unavailable":{"reason":"private"}}` since 2026-08-15 (server `0af7dc3`), and
  `StreamDto` read `unavailable` as a Boolean with `reason` beside it. The
  mapping test fed `{"unavailable":true,"reason":"members_only"}` — a body
  nobody had seen the gateway send, in a class whose KDoc forbids exactly that.
  The test now carries the running gateway's body (red, the same parse error),
  and the DTO reads the object. The phone and the television both now say the
  video is private on YouTube.

400 tests, all green.

## The television, measured on the Chromecast (2026-10-25)

Reported: Home's shelves slow for a moment and then fine; the picture catching
as the controls and up next came up. Measured on the household's Chromecast
(Android 14, 4 cores, 2 GB, armeabi-v7a, Mali GPU) with `dumpsys gfxinfo` over a
scripted run — Home's first scroll after a cold start (six down, six right), the
same rows again, and the first and second Down in the player — and Perfetto
traces read with `trace_processor`.

| | Home, first scroll | Home, again | Player, first Down |
|---|---|---|---|
| as installed (`status=verify`) | 52% janky, p99 350ms | 24%, p50 36ms | worst frame 350ms |
| compiled (`speed`) | 31%, p99 89ms | 24%, p50 36ms | 57ms |
| + nothing painted twice | 10%, p99 48ms | 7%, p50 22ms | 150ms (one frame) |
| + controls composed with the player | 10%, p99 69ms | 6.5%, p50 22ms | 109ms (one frame) |

- **The app had never been compiled.** `adb install` leaves `status=verify`:
  interpreted and JIT until the TV's nightly maintenance, which every install
  restarts. That is the "slow, then fine". `tools/tv-install.sh` installs and
  runs `cmd package compile -m speed`.
- **Every pixel was painted at least twice, a thumbnail's four times or more**
  (HWUI's overdraw view: the page blue, every thumbnail red). The trace said
  why it mattered: the render thread spent 7ms of each 28ms frame in
  `dequeueBuffer`, waiting on the GPU. On the TV the window's background is
  dropped (the shell paints the same colour over all of it), and a thumbnail's
  surface is Coil's placeholder rather than a background under every loaded
  picture. Afterwards: the page true colour, thumbnails blue.
- **The player's controls are composed with the player and faded.** Inside
  `AnimatedVisibility` they were built on the press that showed them — one
  218ms frame, 70ms composing, 103ms measuring, 43ms drawing, with the picture
  frozen for it. Hidden, they are at alpha 0 (not drawn), their semantics are
  cleared and focus cannot enter them; up next goes back to its start as they
  hide. Walked on the emulator: Down to up next #1, along it, hide and Down to
  #1 again, Up through Play and the seek bar to hidden, Left seeking.
  What is left is the first *draw* (64ms on the render thread), which alpha 0
  does not do.
- **Tried and reverted:** `CompositingStrategy.ModulateAlpha` for the fade —
  janky frames went from 4% to 33%: alpha on every translucent draw costs more
  than one offscreen blend on this GPU.
- **Not this app's to change:** the household's TV has Switch Access and a
  launcher's key service enabled as accessibility services, and with either on
  Compose diffs its semantics tree after every frame — 1.3s of a 14s Home trace
  (`checkForSemanticsChanges`, `sendAccessibilitySemanticsStructureChangeEvents`).
- **R8 was measured, and it is slower here.** Same source, minified and not,
  each compiled `speed`, alternated on the Chromecast with the screen held on
  (`stay_on_while_plugged_in`, restored after): R8 five runs of five at a Home
  p50 of 46–48ms and ~34% janky frames; the plain build 22ms and 6–9% in three
  of four (the fourth came straight after an R8 install). Traced side by side,
  R8's main thread ran a fifth *less* (2.8s against 3.5s of 14s) and the GPU
  work per frame was the same op for op — but its frames waited in
  `queueBuffer` 1343ms against 520ms (`waitForever` 424ms): presented more
  slowly, not drawn more slowly. Not a refresh-rate switch (60Hz throughout)
  and not overdraw (same view). Cause not found; `isMinifyEnabled` stays false,
  and the build file now says why in numbers too.

400 tests, all green.

## The loading badge is no longer under the transport discs (2026-10-25)

Reported from the iPhone: while a video loaded, the "Loading video" badge sat
behind pause, previous and next. Both live in the middle of the picture. On
iOS 26 the discs are `GlassPane`s drawn by SwiftUI above every Compose pixel,
so nothing Compose does to the badge's z-order can lift it over them. On
Android `PlayerControls` is composed after the badge, so it covered it too.

- **While `playback.isBuffering`, the middle row is not shown.** It fades with
  the controls' own duration, and `LocalGlassVisible` is and-ed so the
  platform panes leave at the start of the fade, the same as the rest. The
  top row (collapse, captions, settings) and the bottom row stay, so a video
  that never starts still has a way out. YouTube does the same: the spinner
  takes the play button's place.
- **Not verified on the simulator.** Neither `tools/sim-touch.swift` nor
  `idb ui tap` reached the simulator that day (idb: "Failed to initialize IO
  ports for device IO client"), so no picture of the fix was taken. It has to
  be seen on the phone.

## The shelf the remote is on moves to the top and grows, as on YouTube (2026-10-25)

Reported from the television: every shelf after Continue watching was too
small. Measured against YouTube's TV app on the same Chromecast, with both
apps screenshotted: YouTube's row in focus is **720px** wide per card, two and
a half across, and the rows around it are 528px. Here only the first shelf was
ever 720px (`shelfCardWidth(0)`), and every other shelf stayed 528px with the
remote on it. The user described the mechanism: a Down moves the row it lands
on up to the top and makes it larger.

- **`shelfCardWidth(shelfIndex, current)`.** Large for the shelf the remote is
  on or was last on, by key, so a shelf that empties above it (Missed) does
  not move the choice. Before any shelf has had focus, the first is large.
  Focus going to the rail leaves it as it was.
- **The column scrolls that shelf to the top** (`animateScrollToItem`).
- **The width snaps; it is not animated.** Measured on the Chromecast over the
  same run of six Downs and six Ups: animated over 250ms, 48% janky frames,
  p50 44ms, p90 200ms. Snapped, 13% janky, p50 23ms, p90 53ms. Every frame of
  the animation laid out each visible card again and re-wrapped its two-line
  title.
- **The column no longer pivots** (`OnlyIntoSight`). A television's default
  `BringIntoViewSpec` is `PivotBringIntoViewSpec`, which moves every newly
  focused card to the same height on screen. Once shelves sat at the top, a
  press of left or right pulled the row back down to the middle. This was
  reported from the television within minutes of the change. The column now
  moves only to bring a card that is out of sight back into sight. The rows
  read the platform's spec before the column replaces it and provide it
  again, so left and right still pivot. `LocalBringIntoViewSpec` is
  experimental in foundation 1.11, hence the opt-in.
- After the fix, over Downs, Rights and Ups on the Chromecast: 11% janky,
  p50 31ms, p99 65ms.

## A pass for what the code repeated, carried and recomputed (2026-10-25)

A review of the whole project from four angles: reuse, simplification,
efficiency, and whether each fix sits at the right depth. Each change below
leaves behaviour as it was unless the bullet says otherwise. Verified with the
full command (398 tests) and driven on the TV and phone emulators: Home,
shelves, rail, Settings, Voice, Subscriptions, the TV player's up next and
panels, the phone's watch page, comments and drag to the miniplayer.

- **Dead code removed.** Settings took eight parameters it never read, and App
  wired about 45 lines of handlers into them. One effect fetched the feed mix
  and threw the answer away. The feed mix UI had no caller, so it went, along
  with its port methods, gateway calls and DTOs. Also removed: ten display
  strings never shown, the skip glyphs, `PullGlass.extraTop` (always 0),
  `LocalBarsHidden` (nothing read it), and a handful of unused parameters and
  declarations.
- **`ServerNotConfigured` is the port's, in `domain/repository`.** Nine
  ViewModels mapped it to a screen state with the same five lines; that mapping
  is now `toScreenState`. `ArchitectureGuardTest.uiNeverReachesIntoData` was
  run red on the ten imports before the move, so the `ui → data` item is closed.
- **One of each, where there were copies.** These were each defined once
  instead of several times:
  - `SkeletonLine` for every skeleton bar.
  - One `filled` and one `stroke` icon builder.
  - `DetailBackIcon`.
  - `DurationBadge` and `WatchedBar` across the cards.
  - `MAX_LEVEL` in the domain.
  - One pane under both `GlassTextField`s.
  - `controlLens` for the pill and the chip.
  - `requireBaseUrl` for the repositories.
  - `GuardSources.kt` for the guards. Their copies had drifted on whether a
    line opening a block comment is code.
  - `StubVideoRepository` for ten test fakes. Each fake had spelled out every
    method, about 330 lines in all.
- **The playhead no longer recomposes what does not show it.**
  - The miniplayer collects the watch state inside itself. Read in App's own
    scope, four ticks a second recomposed the whole app for as long as anything
    played.
  - App's composition reads only whether a drag is live, not its progress. It
    had recomposed on every frame of the gesture.
  - The TV's up next row and side panel are handed the fields they read rather
    than the state, which is a new object on every tick. The phone's details
    list does the same.
  - The TV rail's animated width is read at layout.
  - The TV grids remember each card's menu.
- **Two requests concurrent, one parse off the main thread.** A channel page
  asks for the channel and its uploads together. A subtitle file is parsed on
  `Dispatchers.Default`.
- **Behaviour that changed:**
  - Subscriptions draws `ChannelAvatar`, so a channel with no picture shows its
    initial rather than a grey disc. An absolute address is no longer pasted
    after `/media/`.
  - The TV's search rows keep their 176dp picture as the row's own size.
- **Considered and left.**
  - The bars' hidden fractions as lambdas. Tried and reverted: `topHidden` is
    pinned to false by `barTravel` and `barsHidden` is a constant, so there was
    no animation to save.
  - iOS re-applying the subtitle selection on every tick. It could not be heard
    on the phone in this pass.
  - Moving `X-User-Id` and the address into the gateway. It reverses the
    gateway's own documented choice, touches forty requests, and wants checking
    against the running server rather than a cleanup pass.
- **Found, not fixed.** `ServerRepositoryImpl.profiles()` swallows a failure and
  answers an empty list. App's `.onSuccess { profiles = it }` then replaces a
  known household with nobody, which is the opposite of what the comments
  around it intend.

## Up next is entered where it was left, and keeps its titles' second line (2026-10-26)

Two reports from the television's player, both reproduced on the TV emulator
before anything was changed.

- **Down after Back landed on the first suggestion, not the fifth.** Up next
  went back to its start each time the controls went
  (`requestScrollToItem(0)`), and Down entered it at index 0 on purpose: "the
  one that plays next". Loop: Down, Right ×4, Back, Down, then read the title
  under the focused node from `uiautomator dump`. Before: left on "He's 14 and
  on the front line…", back on "The Dead's Game". After: the same title both
  times. The row now keeps a `RowMemory` for as long as one video plays, the
  same as a Home shelf: its scroll, the card it was left on, and `entersAt`
  plus `rowEntryIndex` for a move in from a control. The player's own Down
  goes through `RowMemory.enter`. A new video starts a new memory, so its
  first card, the one that plays next, is still where Down lands.
- **Suggestion titles drawn as one line with an ellipsis.** The controls are
  a column: the title block, a weighted spacer, then the bottom block (seek
  bar, buttons, up next). With a one-line title over the controls the spacer
  had 24dp left, and a two-line title adds 28dp. The column then constrained
  its last child, the bottom block, and inside it the row came last. Each
  `Text` got 44dp for two 24sp lines and ellipsized down to one. A seek's
  preview with the controls up (134dp) pushed the whole row off the screen.
  Loop: play a video with a two-line title (search "macbook"), press Down,
  then check every suggestion title's height in the dump. Before: 48px, RED.
  After: 96px, GREEN.
  - The title block is weighted (`fill = false`) and the column is
    `SpaceBetween`. A weighted child is measured after the others, so the
    bottom block always gets its full height and the title block gets what
    is left. During a seek with the controls up, the preview grows upward
    over the title and nothing below it moves.
  - The row's 8dp of bottom padding is gone. The focused card's rise is the
    picture's, and the title sits under the picture. That 8dp is what makes
    room for a two-line title over the controls.
- **No unit seam.** `rowEntryIndex` was already tested. The fault was in the
  wiring around it (a reset and a constant index) and in a layout's measure
  order, and the charter has no Compose UI tests. The two driven loops are
  the regression check.

## The phones are signed by Xcode every night, not by AltStore (2026-10-26)

AltStore stopped installing: "Apple's authentication servers returned an
error (HTTP 503)" on AltServer 1.8.2, all day. It is not ours. Since September,
Apple refuses any sign-in that introduces itself as Xcode without being Xcode
(altstoreio/AltStore #1842, #1790, #1796, still open). Xcode itself is not
refused: it had written a fresh profile for this app the day before.

- **`tools/ios-device-install.sh`** builds Release with
  `-allowProvisioningUpdates` for one phone as the destination, then installs
  it over the network with `devicectl`. With no arguments it does this for
  every phone in `ios-devices`.
- **AltStore's bundle id, not the project's.** AltStore installs the app as
  `com.xtube.com.<team>`. Built with that id, the install replaces AltStore's
  copy and keeps its data (the server address, the profile). Measured on the
  household's iPhone 16e: it went from 0.1.13 to 0.1.15 in place.
- **`ios-devices` is gitignored**, because this repository is public and UDIDs
  and team ids are the household's. The IPA script strips
  `embedded.mobileprovision` for the same reason.
- **Xcode reuses a profile until it has expired**, so a nightly run alone would
  leave the app dead from the seventh afternoon until the next night. A cached
  profile for the app with under two days left is deleted before the build,
  and Xcode then asks for a fresh week. The date arithmetic was checked against
  the real profile (167h left). The deletion itself first runs around 31 Oct.
- **A phone that is away is reported and skipped.** Tried with a made-up UDID
  in the list: that phone said "device not reachable", the real phone was still
  installed, and the run exited 1.
- **The nightly job lives on the Mac, outside the repository**:
  `~/Library/LaunchAgents/com.mytube.ios-nightly.plist` at 02:00 runs
  `~/.config/mytube/ios-nightly.sh`. That wrapper runs the script and sends the
  result to Telegram (`~/.config/mytube/telegram.env`, mode 600), one block per
  phone. It is outside the repository so it can report a missing Data2, and so
  the bot's token never reaches a public repository. Run through launchd with
  `kickstart`, it built, installed and sent.

## Narration is a speaking head, not a speaker (2026-10-29)

The household said the narration button's speaker was wrong. Over a video a
speaker reads as the video's own volume; this switch is a voice talking over
the picture. It is now Lucide's `speech` — a head in profile with its voice
coming out — drawn in outline when off and with the head filled when on, on the
phone's controls and the television's row alike. On iOS 26, where the pane is
SwiftUI's, the SF Symbols are `person.wave.2` and `person.wave.2.fill`. Seen on
the emulator over a playing video.

## A third tap in a run of jumps put the controls up (2026-10-29)

Reported from the phone: tapping the picture to jump "sometimes" left the
controls up. Measured on the emulator with bursts of taps 120ms apart on the
right half, then reading the semantics tree 1.5s later: runs of 3, 5 and 7 taps
showed the controls, runs of 2, 4 and 6 did not. `detectTapGestures` pairs taps
into double taps, so an odd run ends on a single tap, and a single tap toggles
the controls — the third tap was a toggle, not ten more seconds.

- **Inside a run every tap is one step** (`tapJump`): a single tap jumps while
  a run is open, a double tap counts as two, and a run of n taps jumps n − 1
  steps whatever its parity. Four taps on the left took 16:51 to 16:22.
- **Whether a run is open is read when the finger comes down** (`onPress`), not
  when the tap is decided: a single tap is decided a double-tap window later,
  by which time the 700ms run could have closed under a steady rhythm.
- After the fix, runs of 2 to 7 taps all left the controls down, and a lone tap
  still brought them up.

## A playlist showed its first 24 videos (2026-10-29)

Reported from the phone: a playlist of more than a hundred did not load all of
it. The gateway answered in full — "Luke Music", 139 videos, six pages of 24
with the offset as the token, no repeats — and the app, scrolled to the end on
the emulator, stopped at the 24th. `PlaylistViewModel` asked for the first page
and never followed `nextPageToken`. The rows are also the queue Play all hands
the player, so autoplay ended at 24 as well.

- **Every page is followed on load**, not on scroll: a queue cannot wait for
  somebody to scroll. The first page is drawn at once and each later page is
  appended to the state as it is *now*, so a row removed meanwhile stays gone.
- **A refresh keeps the drawn list until the whole answer is in**, and keeps it
  if a later page fails, rather than dropping 139 rows to 24 and growing back.
- After the fix the same scroll ended on the 139th video, the gateway's last.

## The library plays on the household's speakers (2026-10-31)

The server grew a `cast` service that keeps a session per speaker — the R1 and
the Google Nest speakers — and drives it; this app is one of its remotes, beside
the web app. Nothing here talks to a speaker, and there is no Cast SDK: the
charter's "Cast — there is no receiver" was true of a television receiver and
reopened for speakers, which the server reaches itself.

- **`CastStore` is held beside the container, not by a screen.** The bar is on
  every page and the remote outlives the page it was opened from, so a screen's
  ViewModel would be the wrong lifetime. It is told about the background through
  `ON_STOP`/`ON_START` and stops asking there (`castPollMillis` returns null).
- **The cast item is a null callback when it cannot act.** No speaker answering,
  or a broadcast, passes `onCast = null` and the pill draws nothing — the
  charter's rule for a dead button, not a disabled one.
- **Pressing it pauses here and sends where this was** (`handOverToSpeaker`) with
  this video and the rest of its list (`castQueue`), leaving out rows the library
  does not hold. "Stop casting" resumes in place when this phone still holds the
  video, and otherwise opens it, from the position the server wrote at handoff.
- **The picker, the remote and the end notice are drawn from `App.kt`**, last,
  outside every recording, composed always and told whether they show. The
  remote keeps the session it last showed so it slides away rather than vanish.
- **The bar uses the miniplayer's own modifier**, hoisted out of the watch
  session's block, so the two rest in exactly one place and cannot drift; it is
  drawn only when no miniplayer is.
- **A slider on the remote sends when it settles** (400ms still): `GlassSlider`
  reports every step, and a seek per step reloads the song on the R1.

Verified: 417 tests and the seven guards green, Android and iOS compile. **Not
yet driven on a phone or the simulator** — the remote has been seen only in
previews.

## While a speaker plays, the watch screen is the remote (2026-11-01)

Asked for as: *"khi đang cast thì reuse mini player … nếu đang cast mà bấm vào
video khác, thì show cast screen … cái popup của cast nên là một screen luôn, vì
nó sẽ thay thế watch nếu đang cast, nó cũng show info như cái màn watch"*. The
remote sheet and the cast bar are gone; the watch screen and the miniplayer do
both jobs.

- **The watch screen follows the speaker.** Whenever a speaker plays (and this
  phone is not playing itself), the watch session is moved to the speaker's
  song as it changes, and the screen draws `WatchCast` — the speaker's stage
  where the picture is, volume and stop under the title, the queue where up
  next is. The description and comments are the song's own page.
- **Open is open.** The watch screen expanded *is* the remote open (1s poll);
  collapsed, 5s. One effect each way in `App.kt`; nothing else keeps them in
  step. The store opening the remote (a cast started, a song picked, the app
  reopened mid-cast) expands the screen.
- **A picked video goes to the speaker, never to the phone** — every
  `onOpenVideo` goes through `openVideo`, which asks `CastStore.pick`. The song
  already playing only opens the screen. A video picked on its own takes its up
  next with it (`upNext` filtered to the library), and so does casting from the
  watch screen (`castQueue` falls back to the rail): a one-song queue was a
  speaker falling silent after one song.
- **`pending` holds the screen on the song just sent.** Until the speaker
  answers it still reports the song before, and the follow effect would have
  pulled the screen back to it.
- **The phone's paused player says nothing for the speaker.** `report()` and
  narration's remembered switch are skipped while `playsElsewhere`. Red first:
  following the speaker onto its next song wrote the phone's handover position
  ("30 seconds in") over the song the speaker had finished.
- **The miniplayer is one capsule** (`MiniBar`) with a video or a speaker's
  artwork in its window. Its play/pause and X reach the speaker with the
  remote closed — red first: commands went only to the remote's session, and
  with it closed they were sent nowhere.

Verified: 433 tests and the seven guards green, Android and iOS compile; on the
simulator against the Kitchen speaker at volume 0 — reopened mid-cast onto the
cast screen, collapsed to the speaker's miniplayer, a feed video sent with a
21-song queue and the screen opened on it, the miniplayer reopening the same
session, Stop returning to the phone's paused player.

## The speaker's screen wears the player's glass, and the volume buttons are the speaker's (2026-11-01)

Reported: *"volume sẽ sync với device đang play … cast player mấy cái button ko
blur … khi drag cast player xuống dưới, menu nó shrink từ từ … ko cần 2 button
stop casting + stop"*.

- **The same buttons as the player.** `DiscButton` and `ControlButton` are the
  player's (now `internal`), in `GlassPane`/`GlassItem`: platform glass on iOS
  26, painted on Android — the stage had painted discs of its own on both.
- **The drag is the player's.** `WatchCast` is split: the artwork shrinks into
  the miniplayer's window with the box, as the video does; the controls are in
  the overlay that fades at `OVERLAY_FADE_RATE`, as the player's are. They
  shrank with the box before.
- **Stopping is on the lit cast button**: one alert, "Stop casting" (here),
  "Stop", "Keep casting", stacked — three across cut the last to "Keep casti".
- **The phone's volume buttons are the speaker's.** `FollowVolume` puts the
  phone at the speaker's level and sends a press to the speaker; the phone's own
  level comes back when it is let go. `VolumeFollower` decides, red first: the
  phone reads back what was set on it (in its own steps, and on iOS a moment
  late), and a poll that left before a press arrives after it — either way the
  two argued. Android points the activity's volume keys at the media stream
  while following, or with nothing playing here they move the ringer.
- **A sheet or alert over the player now does switch its glass off.** The
  player's overlay provided `LocalGlassVisible = drag == 0f`, replacing the
  value from outside, so the switch-off from `App.kt` never reached the panes;
  it is ANDed now. Seen: the cast alert over the cast screen, panes hidden.

Verified on the simulator against the Kitchen speaker at volume 0: the glass
buttons, the controls gone mid-drag with the artwork travelling, the stacked
alert and Stop ending the session, Increase Volume taking the speaker from 0 to
5. **Not verified: the speaker's level coming to the phone.** The simulator has
no system volume — its `MPVolumeView` is a "No volume available" label and a
route button, no slider (seen with a tagged log, since removed). On a phone the
slider is there; that half wants a phone. Android was compiled, not run.

## The speaker's volume moves into the cast button's alert (2026-11-01)

Asked for: *"bỏ cái volume slider khi cast đi … dời volume trong cái popup khi
bấm vào nút cast"*. The slider under the title is gone from the screen; it is
in the alert the lit cast button opens (`CastVolume`), beside "Stop casting",
"Stop" and "Keep casting" — the things done to the speaker as a whole. The
phone's own volume buttons still move it (`FollowVolume`). The `controls` slot
of `WatchCast` is gone.

Then: *"button stop với stop casting như nhau chứ nhỉ, ko cần button keep
casting"*. The alert keeps one act, "Stop casting" (the speaker stops and this
phone carries on from where it was); carrying on is a tap outside, as for every
alert. `keepCasting`, `castKeep` and `castStop` are gone.

And *"ở loa R1, khi stop casting thì nó vẫn còn play"* was the R1's server, not
this app: its media stop cleared the play loop's session but not the audio
already queued for the device, which played on while the R1 reported itself
stopped (robot-esp32, `handle_media_stop`).

## A song in the speaker's queue is moved by dragging its handle (2026-11-01)

Asked for: *"sao ko làm kiểu drag item để swap nhỉ, có button [||] ở đầu item,
bấm vào nó và drag"*. The up and down buttons are gone; each row starts with a
three-bar handle, and a row held by it follows the finger while the rows it
passes step aside. Let go, it is one `CastStore.move(from, to)`.

- **Only the handle drags.** Anywhere else on the row the list scrolls; the
  handle's `detectDragGestures` consumes after slop, before the list's scroll.
- **Rows are one height**, so where a row belongs is the distance over that
  height (`queueDropIndex`).
- **The new order is shown at once.** `edit` puts the edited queue on the
  remote before the round trip, red first: without it a row let go jumped back
  for the length of the request and then jumped again. The answer, or a stale
  queue's reload, replaces it.

Verified: 446 tests, Android and iOS compile. **The gesture itself was not
seen working**: the only session to try it on was the household's own, which
was replaced mid-drag.

## Held at an edge, the speaker's queue scrolls (2026-11-01)

Reported: *"khi drag item lên top or bottom nó ko scroll nhỉ, behavior như các
app hiện nay chứ"* — and *"nhớ có haptic khi drag luôn nha"*.

- **The held row takes its new place as it goes** (`QueueDrag`), rather than
  floating over the list until it is let go. That is what lets the list scroll
  under it: a row only translated would be scrolled off the screen, and a lazy
  list disposes a row off the screen — the gesture with it.
- **Keys stay with a song** (`queueKeys`, the n-th time a song is queued), not
  with an index: the held row changes index on every step, and a new key is a
  new row.
- **Within 72dp of an edge the list scrolls**, faster the further in, up to
  18dp a frame (`edgeScrollStep`); the row keeps up by the distance actually
  scrolled. The other rows slide with `animateItem`.
- **Haptics**: a knock when a row is lifted and when it is set down, a tick
  for every new place on the way — the two kinds `Haptics.kt` already draws.
- **Seen working without a speaker**: `QueueDragGestureTest` presses the
  handle in an `ImageComposeScene`, drags to the bottom edge and holds; the
  list scrolls and the row lands past what the screen first showed. Proven to
  fail with the scroll step switched off ("the list did not scroll under the
  held row").

## The X on the speaker's miniplayer closes everything, and narration reaches the speaker (2026-11-01)

Reported: *"khi đang cast, mini player show là cho cái cast, bấm X button thì
nó show mini player cho cái watch, yêu cầu nó sẽ tắt hẵn luôn"* and *"bật
thuyết minh thì ko có work khi cast"*.

- **X stopped only the speaker**, on purpose: the bar's comment said the
  paused video under it "is the bar then". So the phone's own miniplayer
  appeared in its place and X had to be pressed twice. It now stops the
  speaker, stops the video and closes the watch session, as the phone's own X
  does.
- **Narration never reached a speaker**: it is the phone's second player
  speaking over its first, and the speaker was handed the song's `/audio`
  alone. The server now mixes the narration into the song once its pass is
  done (server CHANGELOG, "Narration plays on the speakers"); the session
  carries `narration_status` (`CastNarration`: off, preparing, on,
  unavailable).
- **The switch is the player's own**, in the cast stage's pill beside the cast
  button, drawn when the song has captions or narration is already asked for.
  Lit at once (`CastStore.narration`); the status line says *"Đang chuẩn bị
  thuyết minh…"* while the song plays as it is.
- **Narration follows the cast**: casting from a video being narrated starts
  the speaker narrated, and a video picked while the speaker narrates starts
  its new session narrated.

Verified: 456 tests (the switch pressed in an `ImageComposeScene`, proven red
inverted; `pick` carrying the flag, proven red without it), Android and iOS
compile; the server's mixer against a real video (residual matches each line
at ≥0.995). **Not yet heard on a speaker** — the only one free was the
household's, in use.

## A Nest narrates at once, and a square cover fills its frame (2026-11-01)

Reported: *"chạy loa family nhưng ko nghe thuyết minh, có thể do nó chậm hơn
phát bình thường ko? chờ cả 1 phút"* and *"cái cover image nó lúc vuông lúc
chữ nhật, yêu cầu nếu ratio vuông thì center crop sao cho fit"*.

- **Narration on a speaker waited for the whole pass.** Measured: a minute in,
  the pass for a never-narrated video was at 68 of 130 lines, and the mixed
  file needs all of them. A Nest now gets a stream mixed as it plays (server
  CHANGELOG, "A Nest narrates seconds after…"): first byte 1.9s from 60s into
  a never-narrated video, 186s of sound in 40s. The app is unchanged; the R1
  still waits for the file.
- **Five of six covers on the speaker's queue were 1280×720 with the picture
  at 720×720 or ~960×720 between black pillars** — baked into the thumbnail,
  so `ContentScale.Crop` had nothing to crop. `contentBounds` finds the
  picture (columns black but for JPEG noise, equal on both sides, so a night
  scene on one side is kept) and `trimBlackBars` cuts the cover to it before
  the frame crops it from the centre. On the six real covers it agreed with
  ffmpeg's `cropdetect` to a few pixels. Cast views only for now.

## One narration switch for the phone and the speaker (2026-11-01)

Reported: *"phần bật tắt thuyết minh của watch và cast ko đồng nhất, ví dụ
bật cho watch thì ko đồng nghĩa đã bật cho thuyết minh, yêu cầu đồng bộ"*.

There were two switches. The player's wrote the device's preference; the
speaker's only told the cast service. A video opened while a speaker played
took the *old session's* narration (`playing.narration.asked`), so a session
started from a video without captions — not narrated, whatever the switch —
kept every later song plain; and narration switched at the speaker was gone
when the speaker handed back. Three red tests, one per path:

- `CastStore.narration` writes the preference, both ways.
- `start` and `pick` read the preference, not the player's state nor the
  session before (`start` lost its `narration` parameter).
- `resumeFromSpeaker` narrates, from where the speaker was, when the switch
  was left on there, and stops when it was left off.

Verified: 465 tests, Android and iOS compile. Not yet tried on a speaker.

## A Vietnamese video opens with narration off (2026-11-01)

Asked for: *"có cách nào auto detect language trên video, từ đó auto tắt
thuyết minh trên tiếng việt và bật nó trên tiếng anh"*. Settled with the
household before any code:

- **The language spoken is the language of YouTube's automatic captions**,
  which it makes from the sound. The catalogue's `language` could not be used:
  measured, 13,736 of 68,064 videos labelled "en" have Vietnamese titles. The
  server records it from the listing every caption fetch makes anyway (no
  request of its own) and asks once at play for a video never listed; the
  title's Vietnamese letters are the last resort. Server CHANGELOG, "A video
  that speaks Vietnamese is not narrated when it opens".
- **One rule, `narratesOnOpen(preferred, spoken)`**: the switch on and the
  video not Vietnamese. Not known is narrated. Asked only once the video plays
  and only with the switch on, so a video never waits for it.
- **Pressing the switch always writes the preference**, on any video — on a
  Vietnamese one too, which it then narrates. A press while the answer is on
  its way wins over the answer (`narrationPressedFor`, cleared on moving to
  another video, so one come back to opens as the switch says).
- **On a speaker, the same**, decided by the server per song.

Verified: 472 tests (each rule red first; the press reset proven red by
removing it), Android and iOS compile.

Found in review, fixed: **nine of `domain/model`'s ten files had never been
committed** — a `model` line in a global gitignore. A fresh clone did not
compile, v0.1.18's tag included. The project's `.gitignore` now names them as
source; a clean clone compiles.

## The controls over the picture are the miniplayer's glass on Android (2026-11-02)

Reported from Android: the player's buttons were not blurred and not dark like
the miniplayer — then, the same for the watch screen and the TV's player. On
the emulator the discs were `glassSurface`, paint: a clear circle with a white
rim, the frame passing through unchanged, under a miniplayer of dark frosted
glass.

- **Why it was paint.** The phone's picture was a SurfaceView, a hole punched
  in the window that Compose never draws, so a backdrop recorded around it had
  no frame in it. `glassSurface`'s own comment said as much.
- **The picture is a TextureView on the phone too** (`player_view.xml`, which
  was the TV's layout). The window draws a TextureView, so a `layerBackdrop`
  around `VideoSurface` records the frame.
- **`pictureGlass`** is the miniplayer's material for a control over the
  picture: `controlLens` (vibrancy, blur 8dp, lens), `TINT_GLASS` over it. It
  reads `LocalPictureBackdrop`, provided by the watch screen, the cast stage
  (which records the song's artwork) and the TV's player, and falls back to
  `glassSurface` where nothing is recorded. `GlassPane`'s fallback and
  `pressableGlassSurface` both use it, so every disc over the picture on
  Android changed with one line each.
- **The recording is under the controls, never around them**: a Box around
  `VideoSurface` (or the artwork) carries `layerBackdrop`, and the controls are
  its siblings. iOS returns no backdrop (`rememberPictureBackdrop` is
  `expect`): its picture is an `AVPlayerLayer` Compose never draws, iOS 26 has
  `GlassPane`, and a recording nested in the watch page's own is the Skia crash.
- **On the TV this is the one sampled glass**, against "painted glass only":
  that rule was about panes over lists, and these are a few discs over the
  frame, shown for seconds.

Measured on the phone emulator: two screenshots 0.8s apart with the controls
up, the pause disc's interior carrying the frame's colour in each — sampled
live, not a still. Dragging to the miniplayer still shrinks the picture into
its round window. On the TV emulator the transport and action discs are the
same dark glass, the focused one still wearing its rim.

**Not measured**: the cast stage over the song's artwork (nothing was cast,
to keep the speakers silent), and the Chromecast's frame time with the
TextureView sampled — the box was not reachable over `adb`. A `gfxinfo` run
there decides whether the TV keeps this.

**Taken back on the TV the same day.** Installed on the Chromecast, the
sampled discs were too slow — reported by the household, not measured — and the
TV's player records nothing again. Its discs are `pictureGlass`'s dark tint
(`Tokens.bg` at `TINT_GLASS`) with no blur: the miniplayer's colour without the
frame bent through it. The phone keeps the sampled glass.

## The player's scrims were most of its frame on the Chromecast (2026-11-03)

Asked to check the television's performance after the blur came off its
player. Measured on the household's Chromecast with `dumpsys gfxinfo` over
a scripted run, the release build compiled `speed`, the video held paused
(the HDMI output is a full-volume device; the box cannot mute itself).

- **Home is where it was**: p50 20-28ms, 8-14% janky, as on 2026-10-25.
- **The player was not**: with its controls coming and going, 47% janky
  frames and p50 57ms, three runs alike.

Two premises failed before the cause was found, each by an alternated build:

- **Not the fade.** Snapping the controls instead of fading them: 43-45%
  janky against 46-48%, the same p50 and the same number of frames. Reverted.
- **Not the picture.** A build with no video at all was still 38% janky, p50
  53ms. The TextureView is a small part.
- **The scrims.** `gfxinfo framestats` split each frame: the player's GPU time
  after swap was 28ms against Home's 8ms, its UI thread 1.6ms. A build without
  `TOP_SCRIM` and `BOTTOM_SCRIM` drew a player frame in p50 22.9ms with 9.9ms
  of GPU, against 79.7ms and 28.5ms. Two vertical gradients, together the
  whole screen, were two thirds of the GPU's work: a gradient is a shader run
  per pixel, and this Mali is slow at it.

**The fix keeps the look**: each scrim is baked once into a 1x256 strip and
stretched over its block (`scrim` in `TvWatchScreen`), a texture lookup per
pixel. framestats p50, two alternated runs each: as it was 75-79ms (GPU
27-28ms), baked 39-43ms (GPU 10ms), a solid fill 37-38ms (GPU 9-10ms). Then
gfxinfo, three alternated runs each:

| player | janky | p50 | p90 | p99 | frames |
|---|---|---|---|---|---|
| as it was | 47.0-47.6% | 57-61ms | 77ms | 89-93ms | 208-213 |
| baked | 16.1-21.8% | 32-36ms | 48-57ms | 69-73ms | 248-261 |

Screenshots of the two builds over the same paused frame show the same
scrims. The app's own part of a frame is not all of it: SurfaceFlinger
composes on the same GPU, and the frame timeline marked many frames
"SurfaceFlinger GPU Deadline Missed". The household's Switch Access still
costs the UI thread its semantics diffing (`checkForSemanticsChanges`, ~0.3s
in a 30s run), as before.

**Not measured**: the player over a playing video, where every frame of the
film redraws the scrims under the TextureView — the box could not be muted
at night. The same saving should apply there, unmeasured.


## Search is YouTube's answer, read from its top (2026-11-03)

Two reports in one: *"phần search của app ko nên search từ thư viện, lấy trực
tiếp từ youtube luôn"* and *"khi search, scroll xuống, sau đó search text khác
thì nó vẫn search nhưng offset của scroll vẫn như cũ"*.

- **The library half is gone.** `SearchViewModel` asks `GET /api/discover` and
  nothing else; `SearchState` and `UpstreamState` are one state, whose `Ready`
  carries the query it answers. A result already on the disk is still in
  YouTube's answer and opens without a round trip (`ExternalVideo.inLibrary`).
  `VideoRepository.search` and `GatewayDataSource.search` had no other caller
  and were deleted; so were `Strings.inLibrary` and `noMoreResults`. The
  gateway's `/api/search` stays for the web app.
- **The scroll offset outlived the question.** One `LazyListState` for every
  answer kept the offset of the last: the rows were replaced, none of the old
  keys survived, and the list kept its index. Now the state is keyed on
  `Ready.query` (`rememberResultsState`, phone and TV), so a new answer starts
  at its top and a larger page of the same answer does not move.
- **Regression test**: `SearchScrollTest` (jvm `ImageComposeScene`, mouse-wheel
  scroll, read through semantics). Red on the reported symptom before the fix
  — *"the new answer opened where the old one was scrolled to"* — and red again
  with the key taken out; green with it.
- **A larger page of the old question no longer lands on the new one**: the
  page's job is cancelled by the next keystroke (`more`), the charter's "last
  question wins".
- `RenderScreens` sets Coil's loader with `setUnsafe`: the new render test can
  draw an `AsyncImage` first in the same JVM, and `setSafe` then throws.

## Up next is the channel's list (2026-11-03)

Reported: *"vào channel, bấm vào video ở popular, latest, older thì nó ko load
playlist của video đó vào watch khi play"*.

The channel page (and a playlist) did hand its rows to the watch screen as a
queue — but the queue decided only what autoplay picked, unseen. Up next always
drew the server's recommendation rail. `QueueItem` now carries the row as the
page drew it (`video`, drawn as `shown` under its current id), and
`WatchViewModel.upNextFrom` draws the rest of the queue first, then the rail
without repeats; next is up next's first card. A row picked from up next is the
same sitting, so the queue survives and its upstream rows are still written
before they are opened (`ensureInCatalogue`).

Regression test: `WatchQueueTest` "up next is the rest of the list the video
was opened from, then the rail" — red before (`[third, recommended]`, the rail
alone), green after.

## Search shows suggestions, a spinner in the field, and Home's cards (2026-11-03)

Asked for: *"khi search, show indicator ở chỗ cái search để biết đang loading,
khi ko có search thì show suggest videos với header là suggested videos, nếu
search result là ko có item nào thì show no result nằm ở giữa … sau đó là
Suggested video sections"*, and results and suggestions drawn as Home draws
them. Settled in one grilling round: suggestions are Home's first page
(`feed()`), asked once per sitting and hidden on failure; the field's clear
button becomes a spinner while a question is out and still clears; the first
question keeps the suggestions up; an empty answer and a failed one are a
200dp centred block followed by the suggestions; results lose their heading;
the TV keeps rows.

- **One card.** `ExternalVideo` and `ExternalVideoCard` are gone: a discover
  result maps to `Video` exactly as a channel page's upstream row does, and
  draws with `VideoCard` / `TvVideoRow`. `saveTargetOf(Video)` writes from the
  address when the row is not in the library — which the channel page's
  upstream rows needed too.
- **`asking` is its own flow**: refining a word keeps the last answer up as
  `Ready`, so nothing in the state says a question is out. `SearchState.Searching`
  went with it — `Idle` is "no answer yet".
- **The server first** (`services/gateway/internal/api/ingest.go`): discover
  sends `channelId`, the library's `channelAvatarPath` (a bounded, one-second
  fan-out of `GetChannel`; there is no batch call), and `publishedAt`. A pasted
  address of a video already on this disk now answers with it, marked in the
  library — it used to answer nothing because the library half showed it. A
  gateway older than this sends none of the three, and the card draws an
  initial with nothing to open.
- `QueueItem` is one `video`, rewritten by `written(id)`; the render tests share
  one `coilReady` instead of racing for Coil's singleton.

## The search page's review round (2026-11-03)

Three reviewers, one per area, then each finding read again in the code before
it was believed; each fix below went red first.

- **A channel among the videos** (ingest `searchResults`). `ytsearchN:`
  answers a singer's name with the singer's channel and with playlists, and
  ingest kept every entry with an id. Measured live: "son tung" →
  `UClyA28-01x4z60eWQ2kiNbA`, a `/channel/` address, duration 0. Only ids of
  a video's shape are kept now (`TestSearchResultsAreVideosOnly`).
- **The third page was shorter than the second** (ingest `searchLimit`): a
  limit over 50 fell back to 20, so asking for 60 answered 20 and the list
  shrank under the reader. Capped at 50 instead.
- **A larger page that failed emptied the list**: it now keeps the page read
  and asks for that size again on the next reach for the bottom.
- **"Could not reach YouTube" after a failed open stayed up** on every later
  answer; it is the last answer's, and a new question or clearing forgets it.
  The TV now says it at all.
- **Focus on the TV list went with the rows.** Search on the keyboard sends
  focus to the suggestions while the first question is out, and the answer
  removed them — taking focus to the rail. The list remembers holding focus
  and hands it to its new first row (`TvSearchFocusTest`); Search scrolls to
  the top first, because a row scrolled away is not composed. On the way:
  `scrollToItem` on a fresh list state waited for ever again —
  `requestScrollToItem`, as §11 already says.
- **Up next**: the list is drawn before the rail answers; "from this channel"
  narrows the list too; the rail never repeats a row of the list (which let
  autoplay loop it); at most `UP_NEXT_QUEUE_ROWS` (20) rows are drawn at once.

Not fixed, and why: an open still in flight when search is left can still open
the video (as before this change); a library video's Saved tick is unknown to
discover and shows unticked; Previous after a row written under a new id would
404, which no gateway does today; the web search page can flash a library
video's card without its picture while its own library half loads.

## A channel nobody has met, and a channel nobody has (2026-11-03)

Reported: *"Could not reach the library — gateway answered 404 for
…/api/channels/UCSvstDQw5-yIHVRzXkOURyg"*.

- **The gateway answered 404 for any channel the catalogue had not recorded**,
  and the channel page asks the catalogue for its header. A pasted channel
  address was learned first (`/api/channels/resolve`); an avatar on a search
  result — tappable since this morning — was not. `GET /api/channels/{id}`
  now learns a channel it does not know (`learnChannel`, shared with the
  resolve route) and answers (`TestAChannelTheLibraryHasNeverMetIsLearned`).
- **This particular channel does not exist.** Asked directly, yt-dlp says
  *"This channel does not exist"* and YouTube's own page and feed answer 404;
  the catalogue holds no video naming it. The gateway's 404 is the truth, and
  the page now says so — `ChannelMissing` from the repository, `ChannelState.Missing`,
  "This channel isn't on YouTube" — rather than blaming the library.
  Where the app found the id is not known.

## The channel and its videos are asked together, and only one learned (2026-11-04)

Reported: search "guh huub", press a result's channel avatar, and the page
says *"This channel isn't on YouTube"*.

- **Yesterday's fix taught one of two requests.** The channel page asks
  `GET /api/channels/{id}` and `GET /api/channels/{id}/videos` at once
  (`channelPage`, to save a round trip). Only the first learned an unknown
  channel; the listing read the catalogue and answered 404. Whichever
  arrived first decided the page. Measured against the running gateway on
  three fresh channels from a search, `/videos` first answered 404 three
  times out of three, `/channels/{id}` then 200, `/videos` again 200. curl
  asking them one after the other hid it: the first request had already
  written the channel down.
- **Both now go through `channelOrLearn`**, and concurrent lookups of one
  unknown channel are one upstream request (`singleflight`, as `audioCuts`
  already does), so YouTube is asked once
  (`TestTheVideosOfAChannelTheLibraryHasNeverMetAreListed`,
  `TestAChannelAndItsVideosAskedTogetherLearnOnce`, which goes red at 2
  requests without the singleflight). After the restart, 32 of 32 fresh
  channels from two searches answered 200 to both requests sent together.
- **A result without a channel id** (one in twenty for "guh huub") draws no
  tappable avatar, as before; that path never asked.

## A cast followed the phone into another profile (2026-11-04)

Reported: profile A casts video A1 to a Google speaker; Settings → Profile,
switch to B, open B1; B1 plays on A's speaker. Asked for: each profile casts
on its own; B casts only when B asks to.

- **Two things made the speaker the phone's, not the profile's.**
  `GET /api/cast/sessions` listed every cast in the house, though each
  session records `started_by`; and `CastStore`, which outlives every screen,
  kept the remote and the running list across the switch (only `watching`
  was cleared). `pick` then sent B's video to `speaker`.
- **The gateway answers `?mine=true` with the asker's casts only**
  (`started_by == userID(r)`, so an unidentified phone gets the default
  profile's). Without it the list is unchanged, for the web app's bar
  (`TestAPhoneSeesOnlyTheCastsItsProfileStarted`,
  `TestWithoutMineEveryCastInTheHouseIsListed`). The app always asks it.
- **`CastStore.profileChanged()` forgets the last profile's casts** and asks
  again, called from both profile pickers after the new id is written
  (`anotherProfileDoesNotInheritTheCastOfTheOneBefore`, red on "profile B's
  video opens on the phone" before). A's speaker keeps playing; switching
  back finds it again on the next poll, lit, with the remote closed.
- **B may still cast to A's speaker** from the picker. The cast service
  starts a new session there, and A's ends as `replaced` (`Repo.Create`).
- **Measured on the running gateway**: a cast started as KuTeo on the
  Kitchen speaker (volume 0 at once, then stopped) was listed for KuTeo
  only; Lượm's list held only Lượm's own session on Mom speaker, which was
  playing at the time and was left alone; without `mine`, both.

## The channel's name under a two-line title was cut on the television (2026-11-04)

Reported on the Chromecast, with a screenshot: the controls up over "HẺM CỤT
FULL- TRẤN THÀNH | NS NGỌC GIÀU, …", a two-line title, and under it only the
tops of "TRẤN THÀNH TOWN".

- **The title block had a screen edge's margin where there is no edge.** It
  is weighted (`fill = false`), so it gets what the bottom block leaves:
  about 124dp on a 540dp screen. It needs 27 + 2 × 28 + 4 + 20 = 107dp for
  its text, and the 27dp safe margin under it as well made 134dp. The column
  cut its last child, the channel's name.
- **The margin under it is now `Space.sm`** (115dp needed). The top is still
  `TV_SAFE_VERTICAL`. The seek bar did not move (y = 298px before and after),
  up next keeps its two-line titles, and the channel's name is drawn whole
  with the focused control's name showing as well.
- **No unit seam**, as with the last fault in this column: it is measuring
  order and padding. Before and after are screenshots of the same video on
  the TV.

## The picture is reflected under it (2026-11-05)

Asked for: on the portrait watch page, the band under the video (where the
title starts) shows the video mirrored, dark and softly blurred, live, on iOS
and Android phones. Then two faults from the user's iPhone with a prototype:
the band sat over the miniplayer during the drag down, and the video paused
when the screen locked. And the seek bar's line thinner, with the same target.

- **`PictureReflection`** is a band 0.45 of the picture's height
  (`REFLECTION_BAND`), first in the page's content box, so the title and the
  rest of the page scroll over it. It holds `ReflectedVideo` (expect/actual),
  the scrub still while a finger is on the bar, and a gradient over both from
  `Tokens.bg` at `1 - REFLECTION_PEAK` to `Tokens.bg`. 0.85 at the top edge
  was too bright, and so were 0.6 and 0.45 on the phone the next morning; it is 0.4.
- **When it is drawn is one function**, `showsReflection`: the platform blurs,
  a video plays, no speaker, not fullscreen, and `drag == 0f`. Each input is a
  test, red when that input was dropped from the rule.
- **iOS: a second `AVPlayerLayer` on the same `AVPlayer` renders the video
  live**, and the picture's own layer keeps rendering. Measured on the
  simulator and the iPhone. The layer is flipped (`scale(1, -1)`), framed as
  the whole picture, and the band clips it to its bottom 45%.
- **An interop view's hole is white where it draws nothing.** The
  `UIKitView` sits behind the Compose canvas, so the reflection's view is
  opaque in `Tokens.bg`.
- **A `CAGradientLayer` mask came out empty** (`colors` set through
  `interpretObjCPointer(CGColor)`). The fade is Compose's instead, drawn over
  the hole, which works because Compose draws over an interop view.
- **Blur on iOS is rasterized stages**, `rasterizationScale` 0.5, 0.5, 0.4,
  then 0.25 (0.025 in all), each with trilinear minification and linear
  magnification. One stage at 0.04 showed its pixels; three at 0.04 in all
  were smooth, and the stronger blur asked for the next morning is a fourth
  stage, not a smaller one. The
  band's pixels changed between two screenshots 1.5s apart, so it stays
  live. `UIVisualEffectView`, with or without a paused
  `UIViewPropertyAnimator`, hid the reflection entirely.
- **The band covered the miniplayer** (fault 1). Compose's `graphicsLayer {
  alpha }` does not reach an interop view, and one inserted later is drawn
  over the picture's own. So the page faded and the band stayed solid over the
  shrinking video. It is not faded now: `drag == 0f` disposes it on the first
  pixel of the drag, on both platforms, one rule. The page is gone by a sixth
  of the journey anyway (`CONTENT_FADE_RATE`).
- **The video paused when the screen locked** (fault 2). The picture's layer
  already let go of the player in the background; the reflection's did not,
  and one attached layer is enough for iOS to pause. `DetachInBackground` is
  now the one helper both layers go through, extracted from `VideoSurface`.
- **Android draws the recording the controls already sample**, flipped, with
  `BlurEffect` 32dp (`REFLECTION_BLUR`, 20dp before the morning's "more blur") over a `Tokens.bg` ground. Not a
  second `VideoSurface`, which would steal the player's surface. The
  `rememberPictureBackdrop()` moved up to `WatchContent` so the picture's box
  and the band read the same one.
- **No reflection below Android 12.** `RenderEffect` blur needs API 31, and
  unblurred the mirrored edges and captions under the title hurt its
  legibility (`reflectionSupported`).
- **While scrubbing, the band reflects the storyboard still** being aimed at:
  the same `ScrubPreview`, the whole 16:9 frame flipped about its middle and
  blurred, opaque over the live reflection. The scrub position moved up from
  `PlayerControls` to `WatchContent` as a state object that the page passes
  on and never reads, so a scrub recomposes only the controls and the band.
  The controls reset it when they leave, as their own state used to.
- **The seek line is thinner**: 2dp at rest and with the controls up (was 3),
  4dp under a finger (was 6), a 16dp knob (was 22). The target stays 32dp.
  `SeekBarRenderTest` draws it at density 1: two rows of line (red at 3),
  and a tap 30dp above the line seeks where it landed (red with a 24dp
  target).

**Not yet measured with this build**: the reflection, the drag and the locked
screen on the iPhone and an Android phone. The iOS facts above are the
prototype's; the Android band has only been compiled.

## One switch for blur, glass and the reflection (2026-11-06)

Settings gains "Glass and blur", per device, **on by default**. Off turns off
everything that samples or blurs: the sampled glass (`LocalBackdrop` is null, so
every material falls back to the paint the television already uses), the iOS 26
platform glass (`LocalNativeGlass` is `nativeGlass && effects.on`), Android's
`pictureGlass`, and the reflection under the portrait player (the picture's
recording is not made, so neither draws). The purpose is weak devices, and a
choice.

- **Three states, not two booleans**: `Effects { On, Off, Unavailable }`, decided
  by `effectsOf(supported, television, wanted)` and provided as `LocalEffects`.
  Unavailable shows the switch off and cannot be pressed, and its detail says
  why ("This device cannot blur"). The stored preference is kept but ignored
  there.
- **Android below 12 is Unavailable.** There is no `RenderEffect` blur below
  API 31, and the library drew sampled but unblurred glass, which reads worse
  than paint. The television never samples. `effectsSupported` (android:
  `SDK_INT >= S`, ios: true, jvm: false) replaces `reflectionSupported`.
- **An absent key means on** (`display.effects`), the one preference whose
  missing value is not false; `PreferencesEffectsTest` holds it.
- **Read before the first frame**, with the language and behind the same gate
  in `App`, so the glass does not draw for a frame on a device that turned it
  off. Changing it sets the state and writes the preference at once.
- `EffectsTest`, `PreferencesEffectsTest` and `ShowsReflectionTest` were each
  made red by flipping their rule before they were believed.

**Not yet seen on hardware**: the switch on the phone, the TV and an Android 11
device.

## The watch page redrew sixty times a second, and an ended video held the screen awake (2026-11-06)

Two reports from the household's iPhone: the phone grew hot playing a video on
the watch page, and the screen did not go off on its own with the video
stopped.

**The heat was a skeleton's pulse that never stopped.** `UpNextRail` called
`skeletonShade()` at its top for the one bar it draws while the rail loads.
That is an infinite transition read in composition, so the rail and every row
in it recomposed and redrew on every frame for the life of the watch page,
loaded or not. Measured on the iPhone 16e over USB, the same long video in
portrait, Activity Monitor 3 × 20s and Time Profiler 15s:

| | Mytube CPU | backboardd | profile samples / 15s |
|---|---|---|---|
| before, effects on | 60–63% | 27–35% | 4280 |
| before, effects off | 28–29% | 27–30% | — |
| after, effects on | 11–12% | 14–17% | 1605 |

Before the fix, with effects off, 43% of the samples under the frame clock
were `UpNextRail`'s lambda beside `InfiniteTransition`. The call moved into
`NextLineSkeleton`, composed only while the rail is missing.
`SkeletonGuardTest` fails when `skeletonShade()` is called from a function
whose name does not say it is a skeleton. It was proven red on the old file
(`UpNextRail.kt:89 in UpNextRail`). Effects off was not measured after the fix.
The first reading is also partly the glass. It was not split further, because
the fixed page with effects on is already under the old page with them off.

**The screen was held by a video that had ended.** `isPlaying` on iOS came only
from the periodic tick, and that tick runs on the playback clock. When a short
reached its end with autoplay off, the last tick still read
`timeControlStatus` Playing. No tick came after it, so `KeepScreenOn` stayed
true and Pause stayed drawn over a stopped picture. Pressing Pause changed
nothing, because the player was already paused. Measured on the simulator:
`timeControlStatus` paused and `isPlaying` true for 44 minutes. Pausing by
hand was never affected; on the phone it released the screen as it should.

- **`AVPlayerRateDidChangeNotification` is now heard as well as the tick.**
  At a video's end it is the only signal: no tick fired.
- **`isPlaying` is the rate and the status together.** When that notification
  arrived at the end, the rate was already 0 and `timeControlStatus` still
  read Playing. The status alone would have repeated the fault.
- KVO on `timeControlStatus` was the first try. Kotlin/Native's Foundation has
  no binding for `NSKeyValueObserving`, so the notification is used instead.
- Verified on the simulator: the short played to its end, then
  `keep=false`, `idleTimerDisabled=false`. Not yet seen at the end of a video
  on the phone.

## The picture arrives without its controls; the translation arrives while it is made (2026-11-07)

**The controls start hidden whenever the picture arrives.** Asked for from the
phone: opening a video from Home or Missed, tapping the miniplayer to expand
it, and pressing the zoom button each brought the buttons and the seek bar up
over the picture, when what had just been asked for was the picture. The
controls were `remember { true }`, and the watch layer stays composed under the
miniplayer, so their state outlived every one of those moments. They now start
hidden, and hide again whenever `pictureArrival(videoId, fullscreen, drag)`
changes: another video, fullscreen entered or left, or the drag come to rest
at the top. Mid-drag values are one arrival, not many. A tap brings them as
before; a paused video arriving is a still frame until tapped. The television
already opened its player with the controls hidden (`TvWatchScreen`) and is
unchanged. Checked on the iPhone 16e simulator: 2.5s after opening a video
from Home, 2.5s after the zoom button, and 2s after expanding a playing
miniplayer, the picture alone; a tap on it brings the controls.

**The Vietnamese track is offered during the first narration of a video.** The
server writes it (`*.vi-mt.vtt`, server commit 4efbe61) while that narration
runs, after the list read when the video opened, so the menu offered it only
the next time the video was opened. The narration poll asks for the video's
tracks again when the first lines arrive and once more when the pass ends, and
takes only the tracks (`adoptTranslatedTrack`, the same care as
`awaitSubtitles`). A video that already has Vietnamese is not asked again.
Checked on the simulator: an English video opened with EN only, narration
switched on, and at 2/50 lines the menu offered VI; picked, the picture
carried the Vietnamese line.

## The seek bar takes a drag, not a tap (2026-11-07)

Reported: a tap meant for the picture now and then moved the video. The bar's
32dp target runs along the bottom of the picture, and a tap anywhere inside it
sought there. `SeekBarRenderTest` was red on it, a tap 30dp above the line
seeking to 0.75.

- **Only a drag seeks.** The tap detector on the bar is gone. A tap on the bar
  now reaches the picture's own detector, so it shows or hides the controls,
  which is what a tap anywhere else on the picture does.
- **The target keeps its size.** A drag still starts anywhere in the 32dp, so
  grabbing the bar is as easy as before. A drag needs the touch slop first,
  which is what makes it a decision a stray tap cannot make.

## The Vietnamese track keeps up with the pass writing it (2026-11-07)

Reported: Vietnamese chosen on a new video showed for a while, then nothing,
until English and back. The server rewrites `*.vi-mt.vtt` after every batch it
translates (`narration_manifest.go`, atomically), and `loadCues` read the file
once, when the track was chosen, so the screen kept the lines translated by
then. `WatchTranslatedTrackTest` was red on it: three lines written, one shown.

- **The poll that hands narration clips to the player rereads a Vietnamese
  track** whenever the pass reports more lines done. Other tracks are static
  files and are not reread.
- **The last read wins** (`cueLoad` is cancelled by the next), and **a failed
  reread keeps the lines already shown** rather than blanking them.
- Checked on the simulator with an English video never narrated before:
  Vietnamese came on with 3 lines in the file, the last ending at 0:16; at
  1:24 the picture carried the line for 1:24.
- Not covered: a pass left running with the narration switch off is not
  polled, so its track is reread only on the next choice of it.

## Back from a channel opened on the watch screen goes back to the video (2026-11-07)

Reported: the watch screen, the channel's avatar, back, and Home. Opening a
channel there puts the video down on the miniplayer, and `channelFrom` held
only the page under the video, so back led to that page with the video still
put away. Reproduced on the simulator from Search: back landed on Search.

- **The origin remembers the video it was opened over** (`ChannelOrigin`,
  `watched`, "" from a page). `leaveChannel` is back for both the arrow and the
  system, and expands that video again if it is still the one playing.
- **A video opened from the channel since is not brought back up**: back has
  already put it down once, and expanding it again would be a loop.
- Autoplay that moved on while the channel was open counts as another video.
- Checked on the simulator: Home, a video, its avatar, back, and the watch
  screen expanded with the video still playing.

## Back returns to the place somebody was on (2026-11-07)

Asked for as a rule after the channel fix above: back always goes to the
previous page, not only from a channel. There was no history. One `route`
variable, and back guessed where to go with a rule per page: a channel went to
one remembered origin, a playlist or the saved shelf to the Playlists tab,
everything else to Home. Watch history opened from Settings went back to Home,
and a page opened over the watch screen put the video away for good.

- **`BackStack` of `Place`s** (`BackStack.kt`): the route, the tab under it, and
  the video expanded over it. `navigate` pushes where somebody is and puts an
  expanded video down so the page shows; `goBack` pops, restores the route and
  the tab, and expands that video again if it is still the one playing. Every
  arrow, the iOS edge swipe, the system back and a finished setup go through
  `goBack`. A profile switch or the profile question starts over.
- **This replaces the channel fix above** (`channelFrom`, `ChannelOrigin`,
  `channelOrigin` are gone). The old one-level origin existed so Channel →
  video → the same channel did not loop; a stack walks out of that one step at
  a time instead.
- **Tabs are not pages.** Switching tab pushes nothing; back from a tab other
  than Home still goes to Home's tab.
- Transitions still read `Route.depth`, so back between two pages of equal
  depth (a channel to a channel) slides the forward way. Not fixed.
- Checked on the simulator: the watch screen, its channel, back, and the video
  expanded again; Settings, Watch history, a channel, back to Watch history,
  back to Settings (it went to Home before).

## The edge swipe carries the page with the finger (2026-11-07)

Asked for with a recording of iOS Settings: the page follows the finger from
the left edge, the page under it slides in beneath, and letting go short of
the line springs it back. `edgeBack` was a trigger only, fired when the finger
lifted; its own comment named this as the next change, in `AnimatedContent`.

- **The route transition is a `SeekableTransitionState`.** `edgeBack` reports
  how far across the finger is, and `App` seeks the transition toward the top
  of the `BackStack` by that fraction, so the page under is composed and drawn
  arriving. Past a quarter of the width the release goes back and the
  transition runs on from where the finger left it; short of it, it animates
  back to the page that was showing.
- **Linear under the finger**, `FastOutSlowInEasing` otherwise: eased, the
  page stood somewhere other than under the finger.
- **Going back, the page on top is drawn on top** (`targetContentZIndex = -1`
  for the arriving page) **and neither page fades.** The default draws the
  arriving page above, which held the page underneath over the one being
  dragged, and the two fades together read as a grey wash.
- **A page on the phone paints its own ground** (`Tokens.bg`), as the
  television's already did: held half off, a transparent page showed the one
  under it through itself.
- Checked on the simulator: Watch history held at half the width shows
  Settings beneath with Watch history whole on top; released there, Settings;
  a short swipe stays on Watch history.

## Pages slide over the video, and the edge swipe lets go (2026-11-07)

Three faults from the first evening of the back stack, with two recordings.

- **Channel, a video, the channel's avatar did nothing.** `navigate` returned
  when the page asked for was the page already open, and here it was, under
  the expanded video. It now keeps the place and puts the video down, and back
  expands it again.
- **The edge swipe stuck a few points off the edge**, the page under it
  showing, for good (the recording held it 4s). The moves seeked the
  transition from one coroutine and the release animated it back from
  another; a move that landed after the release had started stopped it where
  it was. Moves and release now go through one `Channel<EdgeSwipe>` and are
  handled in order, a run of moves reduced to its latest. On the simulator,
  held at 85pt the page moved (80,819 px of the left strip changed) and after
  release the strip matched the page at rest to the pixel, every time.
- **Home showed while a channel opened from the watch screen, and the video
  rose from the bottom on the way back.** The video was put down in one frame
  and the transition ran between the pages under it. Now, while a page slides
  on or off the expanded video, the pages are drawn above the watch layer
  (`overWatch`, `zIndex` on the transition's node) and the page under the video
  (`coverRoute`) is not drawn: the video stands in for it, as the view under a
  pushed one does on iOS. The video is put down once the page covers it, and on
  the way back it is expanded under the page first, without its rise.
  Recorded at 55fps on the simulator: nine frames of the channel sliding over
  the video, and nine of it sliding off; no Home in either.
- **`zIndex` was first put on the wrong Box**: the one that holds the watch
  layer too, so it ordered nothing. Found by matching braces after
  `animateTo` was measured running its full 300ms while the screen jumped.
- **The slide direction is the act's**: `navigate` forward, `goBack` back,
  instead of comparing `Route.depth`, which slid back between two channels
  the forward way.
- **The phone's pages slide without fading**, as on iOS. The television keeps
  its fade.

## Pulling the page down puts the video in upright fullscreen (2026-11-12)

Asked for with a screen recording of YouTube: a drag on the picture still
collapses to the miniplayer, and a pull down on the page under it carries the
picture to the middle of a black screen. The owner chose upright over turning
the phone, and sent YouTube's upright menu as the reference.

- **`Fullscreen { Off, Portrait, Landscape }` replaces the boolean.** The zoom
  button still turns the phone (`Landscape`). The pull lands in `Portrait`. On
  Android that hides the bars and keeps portrait. On iOS nothing is asked of
  the window, and the top row clears the status bar.
- **The pull is the page's leftover scroll** (`FullscreenPull`, a
  `NestedScrollConnection` on the content). A finger in the comments scrolls
  them, and only what is left at the top pulls. Past 35% of the way, or a
  downward fling over 1000dp/s, commits. An upward move gives the pull back
  before the list scrolls. The page moves by `graphicsLayer` only, so the pull
  costs no layout. Measured on the simulator: the picture lands 306pt from the
  top against 312pt for a centred 16:9 frame on an iPhone 16e.
- **Leaving is the pull backwards.** A swipe down of 64dp, the shrink button,
  the chevron, or Back on Android lay the page out again with the picture
  still in the middle, then carry it up. Back used to collapse a fullscreen
  video straight into the miniplayer (QA, Android). It now leaves fullscreen
  first, through a local `BackHandler`, the way a sheet's does.
- **Upright gets a row along the bottom**: like, dislike, save and share in
  the player's glass (`PortraitActions`, the `actions` slot). The seek bar and
  the clock row stand on it (`bottomClear`). Pinch to fill is sideways only,
  since upright it would crop a 16:9 frame to its middle.
- **The save sheet opened under the controls on iOS** (QA). The platform glass
  is drawn above every Compose pixel, and only the cast sheets switched it off.
  `App.kt` now switches it off while the save sheet is open too. Measured on
  the simulator: the sheet covers the bottom half clean.
- Unit tests: 33 in `PullToFullscreenTest`, each class with a mutation seen
  red. QA ran 34 cases on the simulator and the emulator. Not run: pinch in
  landscape (no two-finger tool), a failed video, a running cast.
- **Same day, from the phone: dragging back up did nothing.** YouTube's
  upright fullscreen follows a slow drag up back to the page. The swipe was
  read on the fullscreen picture's own node, and it took only downward moves,
  so a drag up was consumed and dropped. A drag back up could not have been
  read there at all: its first move lays the page out again and removes that
  node, which cancels any gesture on it. It is now read on the screen's root
  (`fullscreenDrag`). Up follows the finger (`dragBy`) and lets go by the
  pull's own rule read the other way (`returnCommits`). Down still leaves at
  64dp. Loop: `idb ui swipe` up from the middle, then look for the
  Comments label. It was red three runs out of three before the change and
  green three out of three after. A recording shows the page following the
  finger over 16 frames.
- **Upright drops the title pill and keeps the reflection** (asked from the
  phone). The picture keeps the page's 16:9 box in the middle, because the
  reflection is a recording of that box. Recorded whole, the band would mirror
  the black under the picture.
- **The upright reflection ended in an edge** (reported with a screenshot from
  the phone). The band fades into `Tokens.bg`, `#0F0F0F`, which is the page's
  ground. Upright fullscreen's ground is `#000`. Measured on the simulator, the
  band's last rows sat at 15.3 against 0.0 under them. `PictureReflection` now
  takes the `ground` it fades into: black upright, `Tokens.bg` on the page.
  After the change the step is 0.3, and the band falls from 22 to 0 over its
  height. Loop: row means of a simulator screenshot at the band's end. There is
  no unit seam for a colour on a screen.
- **The picture froze as the pull let go** (reported from the phone, under
  half a second, then the reflection appeared). `VideoSurface` was called from
  two branches, upright and not, so the switch into upright fullscreen
  disposed one surface and built another, with a new `AVPlayerLayer` that
  held the picture still until its first frame. Turning the reflection off did
  not remove it (140, 50, 115 ms), which ruled out the reflection's second
  layer. One surface now serves every layout, changed by its box's modifier
  only. Measured on the simulator from a screen recording, as the longest run
  of recorded frames where the picture changed by less than 0.2: 115 to 181 ms
  before, 54 to 78 ms after in 5 of 5 runs, against 21 ms in steady playback.
  The drag back up keeps the same surface too. There is no unit seam for a
  frame held on screen; the loop is the recording.
- **The reflection was missing through the pull** (reported from the phone,
  the band arriving about a second after the picture). The page's band was
  hidden from the pull's first pixel, and upright fullscreen built a second
  one after letting go. One band now lives in the picture's outer box, under
  the 16:9 picture centred in it: on the page that box is the picture and
  moves with the pull, upright it is the screen. Its ground goes from
  `Tokens.bg` to black with the pull, read while drawing. `showsReflection`
  takes the `Fullscreen` mode and answers no only sideways (tested). Measured
  on the simulator as the longest time the rows under the centred picture
  stayed dark after the pull started: 439 ms before, 0 ms after in 4 of 4
  runs. The picture's longest still run fell to 20 to 52 ms in the same runs.

## The watch page's ground is black (2026-11-13)

Reported from the phone with a screenshot: on the portrait page the
reflection band ended in an edge, where upright fullscreen's faded out. The
page's ground was glass sampling the tab underneath (`PageBackdrop`), and the
band faded into `Tokens.bg`. Over a bright feed the glass came out lighter
than the band's end. Measured on the reported screenshot: the band's last
rows at 15.4, the glass under them at 19.9. The simulator's feed happened to
be darker and measured 0.1, so it could not show the fault.

- **The page's ground is solid black** (asked for on the same report), drawn by
  `WatchLayer` and faded by the drag to the miniplayer as the glass was.
  `PageBackdrop` had no other caller and is deleted, and so is the black the
  pull drew under the page, which the ground now is.
- **The band fades into black everywhere**, so `PictureReflection` lost its
  `ground` parameter.
- Measured on the simulator in the margin beside the title: the band falls
  from 65 to 0 and meets a ground of 0, a step of 0.4 to 0.6 in 3 of 3 runs.
  The drag to the miniplayer still uncovers the feed, seen in a recording.

## The seek bar takes a drag from the screen's left edge on iOS (2026-11-13)

Reported from the phone: on a new hour-long video the seek bar could not be
dragged to the middle. Not reproduced on the simulator, which seeked from
every start point tried, nor on the server, whose playlists were whole VOD
lists with `ENDLIST`. Logged on the phone instead: four drags starting 6 to
21pt from the left edge each reached `dragStart` and were cancelled at once;
one starting at 66pt was not. A new video's progress dot sits in that strip.

- **Cause.** Compose on iOS turns an enabled back handler into a pan from the
  left edge (`UIKitBackGestureRecognizer`, read in the 1.11 klib) that cancels
  every touch starting there. `App`'s Back was enabled whenever the video was
  expanded, to collapse it. 1.11 has no setting for that edge
  (`enableBackGesture` does not compile; `endEdgePanGestureBehavior` is the
  other edge).
- **Fix.** `offersBack`: over the expanded video no Back is offered where back
  is an edge swipe (`edgeSwipeIsBack`, iOS only), and the upright fullscreen
  handler follows. The video still collapses by its drag down and its chevron;
  Android's Back is unchanged. `OffersBackTest` was red first.
- Measured on the phone after: six drags, four of them starting 4 to 8pt from
  the edge, every one reaching `dragStart` and none cancelled.
- Not covered: the simulator's synthesised touches do not reach the edge
  recognizer, so no simulator loop can show this.

## A channel's page has a Playlists tab (2026-11-23)

A channel showed only its uploads. YouTube gives a channel two faces — its
videos and the playlists it published — and the second was missing. The page
now carries a two-tab row under the header: **Videos** and **Playlists**.
Opening a playlist lists its videos, and playing one keeps the playlist as the
up-next, the same promise the uploads tab makes.

Server first, as the charter's §5 requires — there was nothing to call. The
gateway (`/Volumes/Data2/git/Youtube`) grew two routes,
`GET /api/channels/{id}/playlists` and
`GET /api/channels/{id}/playlists/{playlistId}/videos`, over two new ingest
RPCs, `ListChannelPlaylists` and `ListPlaylistVideos`, read from InnerTube's
browse API the same undocumented way the uploads are.

- **The playlists tab is the browse API's Playlists tab**, selected by its own
  `params` blob beside the uploads tab's. Proven against the live API before a
  line of the stack was built: MKBHD's channel returns fifteen playlist cards,
  each with an id, a title, a cover and an "N videos" badge.
- **Opening a playlist reuses the uploads parser.** A playlist's videos arrive
  as the same lockups a channel's uploads do, so `PlaylistVideos` shares
  `collectChannelPage` and adds only the playlist's own title, read from the
  page header. The one new shape is the playlist card itself.
- **A playlist mixes channels, so each video keeps its own uploader.** The
  lockup carries the uploader's name as the metadata part that is neither a
  view count nor a date — a channel's own Videos tab drops it, a playlist keeps
  it. `parseLockup` now captures it, and the app maps a playlist's rows through
  `ExternalVideoDto` (which keeps the per-row channel) rather than handing every
  row the page's channel. Showing the owning channel's avatar on a video from
  another creator would be a lie on screen.
- **The tab is lazy and loads apart from the videos.** Nothing is fetched until
  the Playlists tab is first opened, and a playlists fetch that fails leaves the
  videos tab exactly as it was. Each tab keeps its own scroll, so returning to
  the videos lands where they were being read.
- **No Playlists tab on the television.** Browsing a channel's playlists is a
  phone act, and a focusable tab row in the TV grid's heading is a focus problem
  of its own; the set's channel page stays uploads-only, as it was.
- **Verified by layer, not yet end to end.** The server's InnerTube parsing has
  Go tests off live-captured fixtures, the gateway routes have handler tests,
  and the app has DTO-mapping tests (bodies matching the gateway's wire tags),
  ViewModel tests for the lazy tab, paging and open-a-row flows, and previews
  for every state. The whole chain has not run against a deployed gateway yet:
  the household's gateway must be rebuilt with these two repos' changes first.

## Home is a fixed chip pager, with News, Live and Charts behind More (2026-11-24)

The home chip row stopped being the server's topic list and became a fixed,
curated set the household asked for: **Missed · All · Gaming · Music · More**, in
that order. The feeds are a horizontal pager now — swipe between them, or tap a
chip — rather than a row that swaps the list in place.

- **The chips are fixed, not built from `topics()`.** `HomeChips.row` names them
  in code; the server's topic list no longer decides what the row shows. Each
  feed chip filters the catalogue by a category the `feed` endpoint reads from
  its `topic` param — Gaming and Music are YouTube categories the ingested videos
  carry, so the chip shows the catalogue's videos of that category rather than
  needing its own `topics.yaml` source.
- **The chip row follows the selection.** Swiping the pager moves the lit chip,
  and `ChipRow` scrolls to centre it so a chip off the right edge is never the
  one you are silently on. It opens on All, not the leftmost chip (Missed), so
  the app lands on its main feed.
- **`More` is a page of the pager, like YouTube's own More tab.** It is the last
  chip and the last page — swipe to it or tap the chip, and the chip row's
  selected "More" says where you are — not a button that leaves Home. Its page
  (`MoreContent`) is a short menu, each row an outlined icon and a label like
  YouTube's More tab: **News · Live · Charts**, in that order. News moved off the
  chip row to here (it is the "News & Politics" category); Live moved here off
  the row too — a place you visit, not a filter you keep switching to; Charts is
  the one new subject, a placeholder (`ChartScreen`) until the feature lands. Each
  row opens its own full page with a back arrow.
- **Search fades rather than slides.** It is a mode you flip into from the bar,
  not a page pushed onto the back stack, so the route transition cross-fades it
  in and out (`transitionSpec` special-cases `Route.Search`) where every other
  page slides.
- **One feed per page, one holder per feed.** `HomeViewModel` shrank to a
  single-chip feed holder — the fixed row means nothing decides which chips
  exist, so it only loads, pages and refreshes its own feed — and the pager makes
  one per page, keyed by chip. Each page keeps its own scroll, hoisted in
  `App.kt` so a page swiped away and back is where it was left, and the
  neighbours are not held composed (`beyondViewportPageCount = 0`), so a chip's
  feed is not fetched until it is first reached. The pager opens on All, not the
  leftmost chip, so the app still lands on its main feed.
- **Continue watching is gone from the phone's Home.** The rail and its
  `markWatched` are removed (`ContinueWatchingRail` deleted), and
  `HomeViewModel` no longer asks history. The television keeps its own
  catch-up shelf, which is a different design and untouched.
- **News and Live reuse the feed screen in a standalone shape.** `HomeScreen`
  grew an optional `onBack`/`title`: with them it is a page with a back arrow and
  the detail padding (no chip row), without them it is a pager page. One feed
  renderer, two chromes — the same tab-vs-page duality `PlaylistsScreen` uses.
- **The bar hides on scroll against the current chip's list.**
  `rememberBarsVisible` re-keys on the state it is handed, so a swipe to another
  chip hands it that page's scroll; pressing the Home tab lifts the current
  chip's feed to the top.
- **Verified** on the iPhone 16e simulator against the household's gateway: the
  chip order and default (All), swiping All→Gaming, the More page as a swipeable
  pager page with its News/Live/Charts icons, the News feed (real "News &
  Politics" videos), the Live page's empty state (no broadcast on air), the
  Charts placeholder, and Search opening by fade. `jvmTest` (581 tests, every
  guard), Android and iOS compile all green. `HomeViewModelTest` was
  rewritten for the single-chip holder.

## The bottom bar is Facebook's: icon-only and compact (2026-11-24)

Asked for against a screenshot of Facebook's bar: *"chỉnh lại nhỏ như tabbar
của facebook. Mini player cũng nhỏ bằng, search cũng thế. Chú ý ko show text,
chỉ mỗi icon, icon cũng to như facebook"*.

- **No labels, bigger glyphs.** The word under each tab is gone — only the icon
  now, drawn at 28dp rather than 24. The name still reaches a screen reader
  through each tab's semantics `contentDescription`; it is only the drawn word
  that left, so the tab's accessibility is unchanged. `TabItem` dropped the
  label `Box`, the collapse-driven fade and the measured-height clip that fitted
  it; the glyph is the whole of the cell.
- **Shorter, and the miniplayer and search with it.** `Size.topBar` went 56 → 52,
  and because the miniplayer's height and the search button's size both read
  that one number, all three shrank together and stay equal — which is what the
  ask ("mini player cũng nhỏ bằng, search cũng thế") means. The search icon took
  the tabs' 28dp too.
- **Verified** on the iPhone 16e simulator: the bar is icon-only with Home ·
  Playlists · Settings · Search, the selected tab's pill and brand tint still
  travel, and the miniplayer rests a shorter capsule above a shorter bar.
  `jvmTest` (581 tests, every guard), Android and iOS compile all green.

## Tapping the lit chip lifts its feed, and Home reopens on its default chip (2026-11-24)

Two small corrections on top of the chip pager, asked for after a round on the
phone: *"tap vào selected chip thì cho nó auto scroll up"* and *"Bug: default
selected chip là Missed thay vì All"*.

- **Tapping the chip you are already on lifts that feed to the top.** `ChipRow`'s
  select already moved the pager to the tapped chip; now when the tapped chip is
  the current page it scrolls that page's feed to item 0 instead (the scroll
  states are the ones hoisted in `App.kt`), the same "the current tab picked
  again goes to its top" the Home tab and the TV rail already do. Verified on the
  iPhone 16e simulator: the Music feed scrolled mid-list, tapping the lit Music
  chip returned it to its first card.
- **Home reopens on its default chip, not whatever page was saved.** The pager's
  state is `rememberSaveable`, so a relaunch restored the page the app was closed
  on. A `LifecycleEventEffect` on `ON_START` now requests the default chip on
  every foreground, so the app always lands on the same feed. The default was
  first set to All here and then, the same day, moved to **Missed** at the
  household's word (*"Hiện khi start app thì nó focus vào All, tao muốn nó focus
  và Missed"*) — the catch-up feed is the one they want to open on. Verified: a
  cold launch and a return from background both open on Missed.
- `jvmTest` (581 tests, every guard), Android and iOS compile all green.

## The channel header collapses, and a repeated playlist row no longer crashes (2026-11-24)

Three reports off the phone: the channel page opened with *"wrong layout, nó có
top spacing chỗ pager"*, a request for the header to collapse the way YouTube's
does, and a crash — *"Bấm 102 productions channel > chọn 1st playlist, scroll
xuống thì crash app, tao nghi do table id trùng nên crash"*.

- **The gap under the tab strip is gone.** The channel's two lists sit under a
  fixed header and the tab strip, yet each still added `detailContentPadding()`'s
  top inset (the status bar plus a `Size.topBar`), so a band of empty page stood
  between the strip and the first sort chip. They take `detailListBottomPadding()`
  now — the bottom half only — because the top chrome above them is drawn, not
  reserved by padding.
- **The header collapses, and the tab strip pins.** `CollapsingTabPager` (a new
  shell component) carries the avatar, name and subscribe button as a measured,
  collapsible block over the pager. A `NestedScrollConnection` spends the list's
  upward scroll on collapsing that block first, consuming it so the list holds
  still until the header is gone, then lets the feed scroll; the tab strip stops
  under the back-arrow row, where Home's chip row sits, and pins there. Scrolling
  back down, the list returns to its own top before the header comes back.
  - **The pager fills the screen, which is what the first build got wrong.** That
    build laid the stack out a header taller than the screen and translated it
    with a `graphicsLayer`, so the pager's list, sized from a mismeasured
    constraint, stopped short of the bottom — reported as *"mất khúc dưới khi
    scroll"*, a black band under the feed once the header collapsed. The pager
    is now a plain full-screen `HorizontalPager`, so its lists always reach the
    bottom; the header is drawn over them and the list's top padding is
    `LocalCollapsingTopInset`, which shrinks by the collapse so the content
    rises with the header. Only that inset moves during a collapse, so a deep
    scroll does not recompose.
  - A solid band the page's own colour is drawn over the top chrome and under the
    strip, so the header slides out of sight behind it, not across the status
    bar's clock. One shared header over the pager, not a copy per tab, so a swipe
    between Videos and Playlists keeps the same collapse. Verified on the iPhone
    16e simulator: the header slides away, the strip pins, the feed fills to the
    bottom, and a scroll back down restores the header.
- **A playlist that lists the same video twice no longer SIGABRTs.** Appended
  pages already dedup through `appendNew`, but the **first** page did not, and a
  YouTube playlist genuinely lists the same video more than once (besides the
  offset-paging overlap `appendNew` documents). A `LazyColumn` keyed on the id
  throws out of `subcompose` on the repeat, which reaches the phone as `SIGABRT`
  — exactly the crash reported, on scroll, when the duplicate second row came
  into view. The first page now goes through `distinctById`, the same guarantee
  `appendNew` gives a later page, in both `PlaylistVideosViewModel` and
  `ChannelViewModel` (the channel's own uploads had the same latent hole).
  Covered by a regression test: a playlist page of `[v1, v2, v1]` keeps `[v1,
  v2]`.
- `jvmTest` (582 tests, every guard), Android and iOS compile all green.

## The channel tab strip reads right, and Watch History is a tab again (2026-11-24)

A round of reports off the phone on the channel tab strip, then two features: the
watch-history shelf back on the bottom bar, and a smaller miniplayer.

- **The Videos tab is a title, not a count noun; the underline is the brand
  red.** The strip reused `strings.videos` — the lower-case word a card prints
  after a number ("56 videos") — so the tab read "videos". It has its own
  `videosTab` string now ("Videos" / "Video"), Title-cased and translated beside
  the already-fine Playlists. The selected underline went from `Tokens.text`
  (white) to `Tokens.brand`, the app's one accent, which the chip row and the tab
  bar already wear.
- **Watch History is the second tab, between Home and Playlists.** It had been
  demoted to a Settings row; the household reaches for it most after Home, so it
  is a tab again (`Tab { Home, History, Playlists, Settings }`). Its glyph is the
  "recents" clock with a counter-clockwise arrow — iOS's `clock.arrow.circlepath`
  as an SF Symbol, the matching PNG rendered for Android, and a stroked twin for
  the preview target. `HistoryScreen` gained the Playlists dual shape: a non-null
  `onBack` makes it a page with the back arrow, null (the tab) draws a
  `ScreenTitle` and tab chrome with the scroll hoisted in `App.kt`. The
  `Route.History`, its Settings row and its back-stack entry are gone, since
  nothing opens it as a route any more.
- **A fourth tab needed the width split by the tab count, not by three.**
  `itemWhole` was `tabsWhole / 3`, so the fourth tab was laid out past the
  capsule's right edge and clipped away — Settings vanished on the first build.
  It is `tabsWhole / Tab.entries.size` now. The bar had room for four all along:
  icon-only, there are no labels left to truncate.
- **The miniplayer is nine tenths of the bar.** Asked for against the equal-size
  bar from the last round: *"mini player cho nó nhỏ bằng 90% của cái tabbar"*.
  `Size.miniBar = topBar * 0.9` is the capsule's height now, and `Size.miniPlayer`
  (the room every list reserves) is that plus the air gap. The two bars do not
  share an edge — `Size.miniGap` sits between them — so a shorter capsule reads
  as a lighter pane resting on the bar, not a seam.
- **Verified** on the iPhone 16e simulator: the four tabs (Home · History ·
  Playlists · Settings) with Search beside them, the clock glyph and the "Watch
  history" title on its tab, the red Videos underline on a channel, and the
  miniplayer resting a shorter capsule above the bar. `jvmTest` (582 tests, every
  guard), Android and iOS compile all green.

## The Playlists glyph, and the miniplayer tightened (2026-11-24)

Four small polish asks off the phone, on the bottom bar and the miniplayer.

- **The Playlists tab is a music note over a list** (`music.note.list`), picked
  from a sheet of SF Symbol candidates rendered for the household. It replaces
  `list.triangle`, which read as plain and queue-like. The symbol on iOS, its
  rendered PNG for Android, and a matching stroked twin for the preview target;
  the old `ic_tab_list_triangle` PNG is deleted.
- **The miniplayer is 85% of the bar, down from 90%** (`Size.miniBar =
  topBar * 0.85`), and the air under it is 4dp, down from 6 (`Size.miniGap`), so
  it sits a little shorter and a little closer to the tab bar — both asked for by
  eye (*"chiều cao nó còn hơi cao… khoảng cách nó với tabbar nhỏ lại chút xíu"*).
- **Its two buttons sit closer.** `BAR_BUTTON_WIDTH` went 44 → 36, so a 22dp
  glyph keeps 7dp of air each side and the gap between the pause and the close
  glyph is 14dp rather than 22 (*"khoảng cách 2 button nhìn xa vậy"*). The title
  gives up its right-hand `Space.md` for a `Space.xs`, so it sits as close to the
  pause button as the two buttons sit to each other. Under the 44dp target floor
  now, but the 48dp of button height carries the hit on the axis a thumb strays.
- **The progress line is thinner, 1dp from 1.5** (*"thanh duration nhìn còn hơi
  to"*), still a readout on the capsule's bottom edge, inset by the corner radius
  so it rides the straight part of the pill.
- **Verified** on the iPhone 16e simulator: the music-note Playlists glyph in the
  bar, the shorter miniplayer resting closer to the bar with its buttons and
  title drawn tight. `jvmTest` (582 tests, every guard), Android and iOS compile
  all green.

## The collapsed miniplayer matches the circles, its track goes, and a refresh lifts the feed (2026-11-24)

Three off the phone: the miniplayer looked wrong collapsed, its progress track was
noise, and a pull-to-refresh left the feed where it was pulled.

- **Collapsed, the miniplayer is the bar's full height again.** At rest it is the
  85% capsule the household asked for, but when the bar collapses it slides into
  the row *between* the tab circle and the search circle, both a full
  `Size.topBar` tall — and a capsule shorter than the two circles flanking it
  read as a fault (reported with a screenshot). The height is
  `lerp(Size.miniBar, Size.topBar, collapse)` now: the short capsule at rest, the
  circles' height once inline. The round window and the progress inset follow it;
  the drag-landing constants stay `miniBar`-based, since the drag only ever lands
  on the resting bar.
- **The grey track is gone; only the red remains** (*"bỏ cái thanh gray timer…
  chừa màu đỏ thôi"*). The progress was a `Tokens.line` rail with a `Tokens.brand`
  fill; it is just the red played-so-far now, rounded, on the capsule's bottom
  edge. A readout, so an empty remainder is the capsule itself, not a rail that
  looks draggable.
- **A finished pull-to-refresh returns the feed to the top** (`HomeScreen`). The
  refresh keeps `Ready` on screen, so the list held its place while the videos
  under it changed — reported on Missed, where a refresh that changed the feed
  left the reader stranded mid-list. A `LaunchedEffect` on the `true → false`
  edge of the refreshing flag — which only a deliberate pull raises, never the
  Failed-state retry, which goes through `Loading` — scrolls to item 0.
- **Verified** on the iPhone 16e simulator: the collapsed miniplayer level with
  the circles, its progress a bare red line, and a pull on Missed fetching a
  changed feed ("The Floor Above" in place of the Riemann video) and landing at
  the top. `jvmTest` (582 tests, every guard), Android and iOS compile all green.

## A finished miniplayer hides, and the pull-to-top no longer animates (2026-11-24)

Two follow-ups from watching the previous round on the phone.

- **The pull-to-refresh jump to the top is instant, not animated.** The fix a
  round earlier called `animateScrollToItem(0)`; on the Missed feed, where a
  refresh swaps the list, the long animated scroll back up through the new rows
  read as the feed lurching on its own. `scrollToItem(0)` jumps instead — the
  reader is at the top the instant the refresh finishes, with no travel to watch.
- **A collapsed video that plays to its end closes the miniplayer.** Autoplay
  with a rail advances to the next video (`advanceIfFinished`); when the end is
  genuinely the end — autoplay off, or the queue run out — the capsule used to
  sit on the bar playing nothing, cleared only by its X. A `LaunchedEffect` on
  the minimised session now watches `playback.hasEnded` and calls `closeWatch()`.
  Collapsed only: the end of an *expanded* video keeps the watch layer up with
  its up-next, where stopping is a choice to make rather than a bar in the way.
- **Verified**: `jvmTest` (582 tests, every guard), Android and iOS compile all
  green.

## Subscriptions are ordered by subscribers and can be searched (2026-12-03)

The web's Subscriptions page and sidebar gained this the same day (server
v0.1.10); the phone page sorted by name and had no search, so 513 channels
were a scroll to the one wanted.

- **Largest audience first, ties by name** (`channelsForList`, tested). The
  ViewModel no longer sorts; the order and the filter are one pure decision.
- **The search ignores case and Vietnamese diacritics**: "truc nhan" finds
  Trúc Nhân. Common Kotlin has no Unicode normaliser, so `foldForSearch` folds
  by table, tone marks and the letters' own marks (ă â ê ô ơ ư đ) alike, and
  drops combining marks for a name stored decomposed. The TV keyboard's
  `withTone` table removes tones only, so it was not reused.
- **The query lives on the ViewModel**, outside `SubscriptionsState`, so a
  pull-to-refresh, which replaces the state, does not empty the field.
  Measured on the emulator: opening a channel from a search and pressing back
  returns to the same query and result.
- **The count is on every row now.** The old comment said a flat listing does
  not carry it; the gateway sends it for 512 of 513 subscriptions.
- A search that leaves nothing says so ("No channel matches"), not an empty
  page.

## Narration no longer stops for good after the gateway restarts (2026-12-08)

Reported: now and then narration went quiet for the rest of a video, and only
switching it off and on brought it back. On the phone, the TV and the web.

- **The cause**: the gateway keeps a narration pass in memory, so a restart
  forgets it, and the next poll answered `{"status":"idle","cues":[]}`
  (seen on the running gateway straight after a restart). The poll took Idle
  for the end of the pass: it handed the player the empty list, which
  silences it, and stopped polling. The gateway restarted four times on each
  of the two days before. A start that failed (a wifi blip, the gateway
  restarting) ended narration the same way, with the switch still on.
- **The fix**: Idle while narrating keeps the clips already held and asks for
  the pass again from where the video is; a failed start is retried on the
  poll interval; only Done or Failed ends the poll. Two `WatchQueueTest`
  cases, both red before the fix.
- **The last words of a line were cut** on every surface; that was the
  server fitting each clip to the whole gap before the next line, fixed there
  (server v0.1.17, `tailRoom`). The web had its own version of the stop (a
  pass that gave up on an unreachable translator), fixed in the same release.
- **Verified**: `jvmTest` (590 tests, every guard), Android and iOS compile
  all green. Not yet heard on a phone across a real gateway restart.

## The narration's translation can be improved from the player (2026-12-08)

Asked for: the background sweep translates with a local model (qwen3:8b on
.122), and its lines are sometimes poor; the household wanted the better
cloud model on demand, from the place being watched.

- **Why a line stayed wrong**: the sweep writes into the same cache partition
  the player reads, and a pass asks only for lines the cache lacks, so a line
  the local model got wrong was never asked for again.
- **The control**: a spark in the player's top-right pill, between narration
  and the gear (`ImproveTranslationIcon`, SF Symbol `wand.and.stars`). It is
  filled while the pass runs, and a second press then asks nothing. Pressing
  it sends `POST /api/videos/{id}/narration?from=<s>&improve=1` (server
  v0.1.18). The server translates every line again from the playhead, saves
  over the old ones, and the new clips replace the old as the poll hands them
  over.
- **When it is offered**: `Playing.readsTranslation`, meaning narrating, or
  the machine's Vietnamese subtitles (`vi-x-mt`) chosen. It was first drawn
  only while narrating. The household reads the same translation as
  subtitles, and asked for it there too. With only the subtitles on, it
  refreshes them and does not switch the voice on.
- **Measured on the server**, on aeCZebyhprs (18 lines, translated by qwen3
  that morning): an ordinary pass left the cache byte-identical, and an
  improving pass replaced all 18 lines in 26 s. On the emulator the spark
  appears with VI (auto) chosen and narration off.
- **Verified**: `jvmTest` (593 tests, every guard), Android and iOS compile
  all green. Three ViewModel tests: one request per press however often it
  is pressed, nothing with neither narration nor the subtitles on, and the
  subtitles alone ask without starting the voice (red first).

## YouTube's music charts on the phone, the television and the web (2026-12-10, v0.2.7)

Asked for: the charts YouTube shows on its own More tab, in the place the
phone's Charts placeholder held, on the TV and on the web too. Designed in a
grilling session; the server side is in its changelog under the same date.

- **The source**: the "YouTube Music Global Charts" channel's playlists, read
  by the gateway (`GET /api/charts/{chart}?region=`, kept on disk six hours).
  charts.youtube.com's own API answered 403. Three charts (top music videos,
  the day's music videos, top songs), two regions (Vietnam, Global). No top
  artists: it has no playlist.
- **The phone**: a chip pager like Home's (`ChipStrip`, Home's `ChipRow` made
  generic), a region pill in the title row remembered per device
  (`PreferencesRepository.chartRegion`, Vietnam first). Rows show rank and
  `RankMove` (up, down, same, new, or nothing when the gateway has no earlier
  order). A row opens through `UpstreamOpener` (written to the catalogue as it
  is opened) with the rest of its chart as up next; Play all opens the first.
  Answers are kept per chart and region, so one that lands after the region
  changed goes to its own region.
- **The first run crashed**: opening the page took the app down with a
  SIGSEGV in `RenderNode::prepareTreeImpl` on the render thread. The whole
  page recorded the backdrop and the chips sample it: §11's "a sampled
  backdrop inside the recorded layer" once more. Only the pager records now.
- **The television**: Vietnam's three charts as shelves under Continue
  watching and Missed, each card with its rank in the picture's corner.
  Asked for when the remote reaches them, like topic shelves; `AsksOnItsOwn`
  names both, so catching up keeps them and cancels neither's request in
  flight. A card YouTube refuses says so under its shelf's heading.
- **The United States**, added the same day: the global charts read as
  mostly India's (by title and label, about a quarter of each hundred and
  three or four of each top ten), India being YouTube's largest audience.
  The household picked one more country; the region pill became a menu of
  the other regions (`regionChoices`). The channel publishes all three
  charts for 68 countries, so another is three lines in the gateway's table.
- **The More page** gained a grey line under each row saying what it opens;
  three labels over an empty screen read as unfinished.
- **Known limit**: while casting, Play all sends the first song and only the
  chart's rows already in the library, because `castQueueOf` keeps only
  catalogue rows; YouTube's rows are written one at a time as they are opened.
- **Verified**: `jvmTest` (614 tests, every guard), Android and iOS compile.
  The new tests were each shown to fail against a seeded fault (5 on the
  phone's ViewModel, 8 on the TV's). On the emulator, against a second
  gateway at `:8190` and a profile of its own (the household's was casting):
  the pager swipes, the region pill switches and is stored, a row opens with
  its chart as up next, Play all opens rank 1, movement marks drawn from a
  seeded previous order, Vietnamese strings. On the TV emulator: the three
  shelves, ranks on the cards, a card opened with the next ranks as up next.


## Up next is what YouTube shows beside the video (2026-12-10, v0.2.8)

Asked for: "the suggested videos are poor, not like YouTube's". Episode one
of a drama should be followed by episode two, and a science video by science,
young people's pop by pop, bolero by bolero.

- **Measured first.** The rail came from the library's ranker, which can only
  suggest what the library holds: for the first episode of a drama its eight
  top rows were all half-watched videos (a CEO documentary, a PS5 jailbreak,
  MixiGaming). YouTube's own watch-next panel, read signed out from Vietnam,
  put the second episode first for three dramas out of three, and kept a pop
  song among pop.
- **The panel reader had been silent for months.** The server already read
  it (`innertube.Related`, for `ExpandLibrary`), but YouTube had moved the
  panel to `lockupViewModel` and the parser still looked for
  `compactVideoRenderer`, so it returned nothing and the error was swallowed.
- **Decided with the household**:
  - the panel is the answer on the phone, the television, the speakers and
    the web, signed out and as Vietnam sees it;
  - videos only, so no Mix, Short or broadcast;
  - a video the profile watched through (90%) goes to the end;
  - the next episode goes first when the page holds it (same channel, same
    series, one more; watched episodes stepped over, a missing one never
    skipped past);
  - a suggestion is written into the library only when it is played, so
    Home is not filled with them;
  - the rail pages on as it is scrolled;
  - the library's ranker stays for "from this channel" and for when YouTube
    says nothing.
- **The app's half.**
  - `VideoDto` carries `inLibrary` (absent means the catalogue's own) and
    `sourceUrl`.
  - `upNext` returns a `FeedPage`.
  - `ensureInCatalogue` reads the rail as well as the queue. A rail row
    reached by autoplay or a press was asked for by id and would have
    answered 404.
  - `loadMoreUpNext` fetches the next page when the list reaches the
    rail's end, on the phone, or when the remote is three cards from the
    end, on the TV.
  - A rail answer for a video already left is dropped.
  - The speaker's queue sends the whole rail: the gateway writes the
    suggestions it served into the catalogue before the cast service is
    handed them.
- **Verified**: 619 tests, every guard; Android and iOS compile. Before the
  code, each new rule was broken on purpose and the tests went red. That was
  14 rules in the gateway and the panel reader, and 5 in the ViewModel. The
  panel tests read a real YouTube answer, trimmed.

## The Charts title is drawn like every other page's (2026-12-10, v0.2.8)

Reported with a screenshot beside News: the Charts title sat in the back
arrow's row, its region pill was a large button, and Play all a large red
one, where every other page puts the back arrow alone on its row and the
title under it.

- **The title is `ScreenTitle` under the arrow**, the region pill beside it at
  a chip's height and material, and the chips under them.
- **It folds away as the list scrolls** on `CollapsingTabPager`, the channel
  page's header, with the chips pinned under the arrow. Asked for: any pull
  down brings it back at once (`quickReturn`), as YouTube's charts do; the
  channel page keeps returning only at its top, its header being far taller.
  Because the header comes back over rows, it paints its own ground.
- **The pager alone records the backdrop** (`pagerModifier`): the chips and
  the pill sample it and sit over it, and a sampled pane inside its own
  recording is a crash. Pinned, a chip shows a tint of the row under it;
  seen and accepted.
- **Play all is the playlist page's ▶ pill**, not the red call to action.

## The miniplayer was clear glass on iOS (2026-12-10, v0.2.8)

Reported from the iPhone: the miniplayer was not glass on News, Live, Charts
and Profile, nor on Home after the app was closed and opened again.

- **What it was.** The pane was not blurring at all. It was a dark tint with
  the page sharp behind it: on the simulator "CBC News · 8.3K views" could be
  read through the capsule on News. Android's was glass on every page, measured
  by diffing the capsule across a scroll.
- **How it was found.** Four guesses were each broken by one build:
  - the miniplayer's own video view (`UIKitView`): without it, still clear;
  - a capsule height of 44.2dp, a fractional pixel at 3x: 44dp and 52dp were
    still clear;
  - the close button: without it, still clear;
  - its width: narrowed by 120dp, still clear.
  
  What did change it was collapsing Home's bar and opening it again: the
  capsule was glass from then on.
- **The cause** (inferred from that test; the library's source was not
  read). On iOS a pane sampling the backdrop shows the page as it was when the
  pane was last drawn. A still pane is not drawn again when the page under it
  scrolls, and the miniplayer's first draw came before the page had been
  recorded, on a cold start and on every page reached since. Home's bars hid
  it by moving with the scroll, which redraws them. Android's pane holds the
  page's render node, which follows the page by itself.
- **The fix.** Every backdrop calls `BackdropRecordings.recorded()` as it
  records. Every sampled pane reads the count in its draw, so it is drawn
  again with the page. This happens on iOS only (`backdropSamplesASnapshot`).
  Seen on the simulator: News and a cold-started Home both blur now.
- **No regression test.** The jvm target, also drawn by Skia, could not be
  made to fail: a still pane over a page changing colour followed the page
  with the fix switched off, both when the page first measured zero and
  when it did not. A test that cannot go red was not kept.

## Every press is felt (2026-12-10, v0.2.8)

Reported: the Charts region pill opened its menu with no haptic. Asked for:
every control that does something answers with one.

- **The press modifiers tick for themselves**: `pressable` (and its long
  press), the `pressableGlass*` family and `GlassButton`. The bare clickables
  that act do the same: a menu row, a settings row, the miniplayer's buttons,
  the replies toggle, the description, and a double-tap seek.
- **Pressing what is already selected now ticks too**: the lit chip and the
  current tab lift their page to the top, which is an act. The rule "a tick
  only when the selection moves" is gone; a track chip already chosen ticks
  as well.
- **`PressGuardTest` holds it**: a bare `clickable` must tick or knock within
  reach, or say `haptic-guard: <reason>`. It found six on its first run, none
  of them an act: two scrims, a tap-swallower, a field placing its caret, its
  floor, and the tab item whose caller ticks.

**Corrected the same evening.** Android had the fault too. The probe that
called Android's capsule glass measured whether its pixels changed across
a scroll. A tint over a sharp page changes as much as glass does, so the
probe could not tell the two apart: a loop green for the wrong reason. Seen
in a crop on the emulator, with the miniplayer over a page on alpha03 and on
2.0.0, the page read sharp through it while the tab bar beside it blurred.
With the count switched on there too, it blurred on Home and on News after a
scroll. The platform flag is gone: every backdrop counts, on every platform.
The television samples nothing (`LocalBackdrop` is null), so it records
nothing to count.

## Backdrop 2.0.0 (2026-12-10, v0.2.8)

Asked for: is there a newer glass library. Published: rc01, 2.0.0, 2.0.1
and 2.0.2 since the alpha03 this project held. None of their release notes
mention the stale pane fixed above.

- **2.0.0 is the newest this project can take.** 2.0.1 and 2.0.2 move to
  Compose 1.12/1.13, which want AGP 9.1. rc01 and 2.0.0 declare
  `minCompileSdk=37`.
- **compileSdk 37.** Platform `android-37.0` was installed with
  `sdkmanager` (Data2 had 38 GiB free). AGP 8.11.1 says "We recommend using a
  newer Android Gradle plugin to use compile SDK version 37.0" and builds.
  `targetSdk` stays 36.
- **No code changed.** Android, iOS (simulator and device) and the jvm
  compiled, and all 620 tests passed. 2.0.0 was built with Kotlin 2.3.21
  against our 2.3.20, and the KLIB trap did not fire.
- **2.0.0 does not fix the stale pane by itself.** With the count switched
  off, the miniplayer on News was a tint over sharp ships. With it on, it
  blurred on a cold Home, on News, and after a scroll, on the simulator and
  the emulator alike.
- **Not measured on the television**: it was not connected. It samples
  nothing (`LocalBackdrop` is null), and `compileSdk` does not change what
  runs.

## A voice per video, chosen from the player (2026-12-11, v0.2.9)

Asked for: the "Improve translation" spark, as a choice of voice — the
household watches plays, stand-up, films and reviews, and wants each read
the way it is meant. Designed in a grilling session; the server side is in
its changelog under 0.1.20.

- **Four voices**, `TranslationStyle`: Nháp (the background sweep's
  local-model draft; the name the household chose for it), and the
  configured model as Chuẩn, Lầy and Bựa. The prompts are the server's;
  Lầy and Bựa follow the source's heat and never add to it.
- **The choice is the video's**, for every profile, the TV and the speakers,
  and only that video's. Voices are kept side by side on the server, so a
  voice chosen before is read straight back and one left half done carries
  on; the draft is read under any line the chosen voice lacks.
- **The control**: the spark opens a `MenuHost` menu of the four, the one in
  use ticked (`MenuAction.checked`, a tick beside the label), one left half
  done as "Lầy · 40%" (`StyleProgress.partialPercent`). Choosing the voice in
  use with every line asks nothing (`VideoTranslation.choosingAsks`). A red
  dot on the spark marks a video still in the draft: `BadgeDot` in Compose,
  and `NativeGlassItem.badgeArgb` for the iOS 26 glass, the colour sent from
  `Tokens.brand`. The transport discs step aside while a menu is open: on
  iOS 26 they are drawn above it.
- **Asked when it matters**: `refreshTranslation` when the translation comes
  into use (narration started, the machine's subtitles chosen or
  remembered), when the menu opens, and when a pass ends; an answer for a
  video already left is dropped, and a choice made while it was on its way
  wins. A plain start while a choice is still being asked for asks in the
  chosen voice (the review found the choice lost otherwise).
- **Measured on the gateway**: the standard voice on aeCZebyhprs, 18 lines
  in 17 s, 3/18 three seconds in; the real answer of
  `GET /api/videos/{id}/translation` is the shape `TranslationStyleTest`
  maps. On a cue that was only ".", the draft's voice had written a whole
  invented sentence and the standard voice wrote "." — the draft's prompt is
  the old "goofy" one, which is why Nháp and Lầy can read alike.
- **Reviewed by a Dev and a QA agent**: six faults fixed before release —
  the web not reading the lines the phone's pass wrote, the last choice not
  winning on the web, the web keeping an old voice's lines after another
  device switched it, the spark never offered with only remembered
  subtitles, a choice lost to a quick narration start, and a cancelled pass
  writing its track over its successor's — and tests added for each
  codebase's edges.
- **Verified**: `jvmTest` (634 tests, every guard), Android and iOS compile,
  the iOS simulator build. Not yet seen on a phone.

## A menu over the picture on iOS 26 is the system's (2026-12-11)

Reported from the phone with a screenshot: the translation menu was "not
right, the glass on iOS". Three faults in one picture: its glass showed a
purple smear, not the video; the fullscreen disc sat on its corner; and it
was the one Compose-drawn pane among the platform's glass.

- **The smear**: `GlassMenu` samples the shell's recording, and on iOS the
  picture is an `AVPlayerLayer`, which the recording never holds. The glass
  showed whatever Compose had under the watch layer.
- **The disc**: every pane `PlayerGlass.swift` draws sits above the whole
  Compose scene, so no Compose menu can be drawn over one.
- **The fix**: where the platform draws the control, it draws the menu.
  `GlassItem(menu = …)` hands its rows across (`NativeGlassItem.menu`), and
  Swift draws a SwiftUI `Menu` of `Toggle`s: the system's glass over the real
  picture, in a layer above every pane, the tick placed by iOS. Opening it
  presses the item, so Kotlin asks for fresh rows; a row presses
  `<item>/menu/<i>`. Android and iOS before 26 keep `MenuHost`.
- **`UIUserInterfaceStyle` is `Dark`**: the app is dark everywhere, and the
  system's menu followed the phone's light mode, a white slab over a dark
  player. Keyboards and system sheets follow too, as they should have.
- Measured on the simulator: the menu opens over the video blurred, the
  fullscreen disc under it; Draft chosen from it reached the server
  (`style` draft) and Crude chosen back restored it (`bua`).


## A system menu is opened from above the glass, not from inside it (2026-12-11)

Reported from the phone with a screen recording: a pull on the page while
the translation menu stood open left the top-right pill behind. The picture
moved down; the pill stayed at the top, faded there, and an empty capsule
showed for a moment.

- **Reproduced on the simulator**, and only with the menu open: the same pull
  with the menu closed first had the pill follow the picture.
- **Measured, not guessed**: a tagged probe printed the pill's rectangle as
  Kotlin pushed it and as SwiftUI's body read it. Both moved every frame
  (y 55 → 316), and the screen showed the old one. Nothing was late; the
  system was drawing the pane itself.
- **The cause**: a `Menu` inside a `.glassEffect` grows out of that glass on
  iOS 26 and shrinks back into it, and while it does the system holds the
  whole pane where it stood when the menu opened.
- **The fix**: the pane draws the spark like any glyph, and the `Menu` is a
  clear rectangle laid over it, outside the pane's glass
  (`PlayerGlass.menu`). Measured after: the menu closes where it was and the
  pill moves with the picture; choosing a voice still reaches the server
  (Draft, then Crude back).
- No regression test: the fault is in the system's drawing of a SwiftUI
  `Menu`, which no jvm render reaches. The simulator recording is the check.
- Seen while measuring and left alone: on arrival in upright fullscreen the
  controls show for one frame and fade (Kotlin pushes `visible` true, then
  false 16ms later). It happens with no menu at all.

## The menu goes when the page is pulled (2026-12-11)

Asked for after the entry above: when a pull on the page starts, everything
over the picture goes at once, the translation menu included. And the
controls' one-frame flash on arriving in upright fullscreen, left alone
above, was fixed with it.

- **SwiftUI's `Menu` could not do it.** It cannot be closed from outside, and
  it never says it closed: its content's `onAppear` fired on opening, its
  `onDisappear` never fired (tagged probe). So the menu is now a clear
  `UIButton` showing its menu as its primary action (`SystemMenu` in
  `PlayerGlass.swift`), still over the glyph and outside the pane's glass.
  UIKit says when it displays and when it ends, and
  `contextMenuInteraction.dismissMenu()` closes it: it closes when its pane
  stops showing, which a drag or a pull does at its first frame.
- **The controls' timer waits while the menu is open** (`hidesOnItsOwn`).
  Otherwise, with the video playing, the timer would hide the controls five
  seconds in and take the menu with them. Closing it reports back
  (`GlassItem(onMenuClosed =)`, pressed as `<item>/menu/closed`). On Android
  the same wait holds while the Compose menu is open, closed when
  `MenuHost.open` goes false.
- **The flash**: `LaunchedEffect(arrival) { visible = false }` ran after the
  frame in which the pull had ended, and in that frame the controls were up,
  so the platform's panes were pushed `visible` for one frame. The controls
  are now hidden in the composition that sees the new arrival. Not with
  `remember(arrival)`: the tap handler is a `pointerInput(Unit)` holding the
  first state object, and a new one would leave the taps toggling the old.
- Measured on the simulator: with the menu open, a pull took the menu away at
  the first frame and the pill moved down with the picture, and arriving in
  upright fullscreen showed no controls. With the video playing, the menu
  stayed open 9.5s, and once it closed the controls hid on their own. Draft
  chosen from it showed the tick and the red dot, and Crude chosen back
  restored it.

## The translation control wears a translate glyph (2026-12-11)

Asked for with a file, `Frame.svg`: the spark becomes a character and a Latin
A (Lucide's `languages`), on every platform.

- **Compose** (`ImproveTranslationIcon`): the SVG's paths, on the outlined
  set's 2-unit round stroke. While a voice is being written the A's head is
  filled (`ImproveTranslationFilledIcon`), a change of kind as the spark's
  fill was; all white, so `Icon`'s tint cannot flatten it.
- **iOS 26**: no SF Symbol draws it, so it is two template SVGs in the asset
  catalog (`Translate`, `TranslateFilled`), named across as
  `asset:<name>` in `NativeGlassItem.symbol`, and sized to the box an SF
  Symbol of the item's point size fills.
- Seen on the simulator: the glyph in the pill beside the speaker, the voice
  and the gear, at their size.

## Release 0.2.10 (2026-12-11)

The voice menu settled on iOS 26 and a translate glyph everywhere; the server
side is 0.1.21 (abbreviations said whole, each voice's pronouns kept for the
whole video, the web's subtitles following another voice).

- In this release: "A menu over the picture on iOS 26 is the system's", "A
  system menu is opened from above the glass", "The menu goes when the page
  is pulled", "The translation control wears a translate glyph", above.
- **Verified**: `jvmTest` (638 tests, every guard), Android and iOS compile,
  the simulator, and the household's iPhone 16e (installed by Xcode). The
  web's suite: 1001 tests, with one known flake under load ("puts back a
  track the browser switched on by itself"), which fails on 0.1.20 too, 2 of
  6 runs against 5 of 6 here when both run side by side. Not yet looked into.

## The equaliser plays through VLC on iOS (2026-12-11)

The household asked for the web's equaliser and room (reverb) in the app. Settled
in one sitting, every answer the household's:

- **iOS only**, every iOS version; no row on Android or the television. Settings →
  Sound, one page: the web's ten bands lying on their sides, its preamp and five
  presets, its four rooms and Dry/Wet. **Per device** (`player.audioEffects`), as
  the web keeps it in `localStorage` — an equaliser corrects for the speakers.
  Nothing said to the speakers when casting.
- **Heard at once, mid-video, on every tier** (hls, live, local). The narrator's
  voice is not shaped, as on the web.
- Charter §6 had it deliberately absent ("709 lines of Web Audio with no
  equivalent on Android"). Reopened for iOS only, which is what changed.

### Why VLC, and only while it is on

AVPlayer cannot shape an HLS stream's sound. Measured: an `MTAudioProcessingTap`
on the item's audio mix was called **0 times** in five seconds of the gateway's
HLS and **73 times** for a local file. iOS 27's `AVPlayerItemSampleBufferOutput`
does hand over HLS PCM, but only on iOS 27, and the phones are older.

MobileVLCKit 3.7.5 decodes the stream itself and carries an equaliser (libVLC's
`equalizer`, ISO bands 31 Hz–16 kHz) and Freeverb (`spatializer`). It is used
**only while the equaliser or the room is on**: with both off the video plays on
AVPlayer exactly as before, reflection included. The switch between them is a
hand-over (`AvVideoPlayer`, `Sound.Av/ToVlc/Vlc/ToAv`).

- **The hand-over is a cut, not a gap.** VLC is opened hidden and muted while
  AVPlayer plays on, sent ahead (`HAND_OVER_LEAD_SECONDS`), paused where it
  lands, and swapped in when AVPlayer reaches that frame. VLC ignores
  `:start-time` on HLS and defers a seek made while paused, so it is sought while
  playing. Measured in the app on the simulator: AVPlayer→VLC **4.0 s** to the
  swap, the two playheads **7 ms** apart at it; VLC→AVPlayer **1.8 s**, **3–7 ms**
  apart. A screen recording of off → on → off showed no still that the source
  video does not have at the same place (the source analysed with the same
  detector).
- **libVLC reports a seek's target before it is there.** "Landed" 50 ms after
  the seek, then paused at 48.8 s for a target of 55.7 s. Arrival is the clock
  moving on *from* the target (`hasMovedOn`); paused short is parked again
  (`parkedShort`).
- **The way back waits for AVPlayer's seek to finish** (its completion handler):
  swapped before, it played from where it last was, half a second back.
- **VLC's clock moves in steps of about a second** on HLS (VLCKit's `time` and
  libVLC's `get_time` alike); the bar, the lock screen and the narrator read it
  carried forward on the wall clock (`interpolatedPlayhead`), never more than
  1.5 s past the last step.
- **The room needs libVLC internals.** A media player creates its own
  "audio-filter" variable empty and without inheriting the option, and setting
  the equaliser overwrites it with "equalizer" — so `--audio-filter` and media
  options never load `spatializer`. `iosApp/iosApp/VlcInternals.m` sets the chain
  on the player and on its audio output (`var_SetChecked`, found through
  `vlc_list_children`), and Freeverb's controls are set live the same way.
  Exported symbols of 3.7.5; the version is pinned by `tools/vlckit-fetch.sh`.
- **A curve is applied at most every 150 ms** (`VlcEngine.swift`): every curve
  restarts VLC's filter chain, and a slider sends one per frame.

### Where it lives

- `VideoPlayer.shapeSound(effects)` and `VideoPlayerFactory.shapesSound` (the
  port; Android's is a no-op and its factory says false, so no row is drawn).
- `iosMain/player/VlcEngine.kt` is the narrow Kotlin interface; Swift implements
  it (`iosApp/iosApp/VlcEngine.swift`) because MobileVLCKit is linked into the
  app, not the Kotlin framework. `MainViewController(nativeGlass:vlcEngines:)`.
- The framework (233 MB packed, dynamic, embedded) is not in git:
  `tools/vlckit-fetch.sh` downloads it to `/Volumes/Data2/dev/vlckit`, checks its
  sha256 and links it to `iosApp/Vendor/` (gitignored). The device and IPA
  scripts run it.
- The narrator follows whichever engine is heard (`VideoSound`), and ducks it.
- **VLC draws into one view**: the surface that asks last holds it, as a new
  `AVPlayerLayer` does. The reflection is not drawn while VLC plays.

### Faults found on the way, both on the simulator

- **The miniplayer's picture was black on VLC**: `showsVlc` was read inside a
  `SideEffect`, which subscribes nothing (§11 already said so), so the surface
  never learned VLC had started.
- **Opening Settings → Sound crashed (SIGSEGV)**: Home's `ChipStrip` samples the
  backdrop, and the page is inside `DetailScaffold`'s recording. The page's chips
  are painted (`pressableGlassControl`).

### Not yet heard

The simulator plays muted at night and cannot say how it sounds. Still to be
checked on the iPhone: the curve and the room audible and as on the web; no
click at the swap; background audio and the lock screen with the screen off on
VLC; narration ducking through VLC; how long the hand-over takes on the phone's
wifi.

## The equaliser starts on AVPlayer, and VLC rests in the background (2026-12-12)

Reviewed against what the household asked of the player on the iPhone: it plays
in the background, answers the lock screen, zooms, keeps every function, and
does not cost battery or keep anybody waiting at play. Three of those failed on
the branch as built the night before, measured on the iPhone 16e simulator.

### A video always opens on AVPlayer

With the equaliser on, a video opened straight onto VLC. Pressing play took
**0.8–1.7 s** to move on VLC (three runs) against **0.31 s** on AVPlayer, and a
video resumed half-way **2.8 s**: VLC ignores `:start-time` on HLS, so it played
from zero, muted, and was sent to the resume point once it moved.

Now every video opens on AVPlayer, and VLC is made ready behind it, exactly as
when the equaliser is switched on mid-video; the first seconds are not shaped.
A paused video (the miniplayer restored at launch) is handed over while it is
paused, so play is pressed on a VLC already parked on its frame: the first new
frame **0.37–0.40 s** after the press (six runs, read where the picture was
black before the press; content with little motion could not be timed).

### The hand-over is a tested reducer

`AvVideoPlayer` held it as two enums, nine fields and six functions. It is now
`domain/player/EngineRoute.kt`: a `Route` (`OnAv`, `ToVlc(prep)`, `OnVlc`,
`ToAv(prep)`) moved by `opened`, `shaped`, `sought` and `ticked(Look)`, each
answering with the `Act`s for the player to perform. Sixteen tests in
`EngineRouteTest`, each from a measured case. The player went from 1163 to
about 950 lines.

### Faults found on the way

- **AVPlayer's clock says where it was until its seek lands.** Opening a video
  it says zero, so VLC aimed by it parked at 0.3 s of a video resumed half-way.
  The look now reads where AVPlayer's pending seek is going (`avGoingTo`).
- **Parking after a fixed wait gave up on a long video.** On a four-hour video
  VLC took **8.3 s** to open, and a seek fetched a far segment and decoded from
  the keyframe 6 s before the target; the 1.2 s wait paused it short, sent it
  back to the same target, and repeated until the 15 s limit, leaving the
  video unshaped. VLC is now parked only once its clock has moved on from the
  target, however long that takes, and the limit is 30 s. The same video then
  swapped **11 ms** apart. `parkedShort` could no longer happen and is gone.
- **VLC draws nothing into a view out of a window.** A paused hand-over parked
  VLC on a frame decoded out of sight, and showing it was black until play
  (recorded: AVPlayer's paused frame, then black for 12 s). `gotoNextFrame`
  when the view arrived did not draw it. The surface now holds VLC's view from
  the moment there is one, under AVPlayer's layer, and the swap is the layer's
  `zPosition`. The black miniplayer noted the night before was this, not the
  video's opening frame.

### Battery

- **The tick sleeps.** VLC was read every 50 ms for as long as it played. Now
  every 50 ms only while a hand-over is timed, four times a second while VLC
  plays (AVPlayer's own observer rate), and not at all when it is paused
  (`tickSeconds`).
- **VLC stops decoding the picture after 30 s in the background.** App CPU in
  the background, 15 s windows: AVPlayer **3.6%**, VLC **16%** before, **14%**
  with the slower tick, **5.5–5.8%** with the video track off. The rest is
  VLC's own audio decode and the filters. `currentVideoTrackIndex` read -1
  while track 3 played, so the track is taken from `videoTrackIndexes`.
- **Coming back, the picture waits for a keyframe.** Turned back on mid-GOP,
  VLC's software decoder showed grey smears for over four seconds;
  `:no-avcodec-corrupted` shows black instead, **1.6 s** in the run measured.
  Hence the 30 s grace: a return within it was seamless (recorded).

### Not yet seen

The lock screen's controls on VLC (the simulator without a passcode unlocks
straight into the app; its buttons call the same `play`, `pause` and `seekTo`
as the miniplayer, which were driven), interruptions such as a call, and every
number above on the phone, where VLC decodes the picture in hardware.

### A call pauses either engine (2026-12-12, later)

Nothing in the app listened for the audio session being taken. AVPlayer pauses
itself through a call; VLC does not: its audio output (`audiounit_ios`,
`handleInterruption:` in the binary) only goes quiet, so the video would have
played on unheard. `AvVideoPlayer` now pauses on an interruption's start and
plays again at its end when iOS says it may and it was playing. Driven on the
simulator with the notification posted by hand: paused, then playing again on
VLC. A real call is still to be tried on the phone.

Also measured that night:

- **Zoom on VLC** follows the gesture: held half-way down the pull, VLC's
  picture filled its box, cropped, as AVPlayer's does.
- **Why VLC takes 3-8 s to open**: the gateway answers both playlists in
  milliseconds, and VLC then spends 0.8 s on the audio playlist and 1.5 s on
  the 720p one before its next request (a one-hour video, about 775 byte-range
  segments each). The time grows with the video's length: libVLC's HLS parser.
  AVPlayer plays meanwhile, so it is the shaping that waits. Longer segments on
  the server would shorten it; not changed.

## The equaliser's faders put each other back, and three more from the iPhone (2026-12-12)

Heard on the iPhone the morning after the branch was installed, with a screen
recording. Six reports; four are fixed here, measured on the simulator.

- **"equalizer bị auto reset", "chỉnh eq thì room auto tắt".** In the
  recording, dragging 250 Hz moved 32, 64 and 125 Hz in the same frame back to
  values set minutes earlier. `GlassSlider` listens with `pointerInput(Unit)`,
  and Compose restarts that only for a new key or a new lambda *class*
  (disassembled `SuspendingPointerInputModifierNodeImpl.update`): the gesture
  started at a fader's first touch kept that moment's `onValueChange`, and the
  sound page's callback is `effects.withBand(…)` on the `effects` it closed
  over. So every later drag wrote the whole page as it was at that first touch,
  room included. `GlassSliderCallbackTest` drives two faders by pointer; it
  went red only once the second fader had been touched before the first moved
  (green before that, which is how the first version of the test missed it).
  Fixed in the component with `rememberUpdatedState`.
- **"video ko play next song đc".** libVLC is `.ended` for an instant and
  `.stopped` straight after (logged), so the 0.25 s tick never saw the end:
  `hasEnded` stayed false, and the stall watchdog reopened the same video at
  its last seconds, ended again, and only reached the next one by accident.
  The engine now keeps the end until it is opened or sought; the next video
  opened once, right after the end was reported.
- **"zoom mode chỉ show stretch… pin 2 ngón… ko work".** A pinch changes the
  surface's `fill` without changing its bounds, and VLC's crop was applied only
  in `layoutSubviews`: VLC never heard a pinch, and kept the crop it had when
  the page was last resized (a pull sets it, the spring back does not clear
  it). `fill` now asks for a layout. Logged: before, toggling `fill` reached
  VLC zero times; after, every time. VLC's crop itself is a crop, not a
  stretch (a forced square crop showed a centred square with black sides, and
  cleared back to 16:9).

Not fixed yet:

- **Sound gone for 0.5-1 s after the cut to VLC.** Captured from the
  simulator's audio output (ScreenCaptureKit, with the Mac muted): 1.20-1.22 s
  of silence right after the swap, three runs. VLC's clock runs through it, so
  the content is skipped, not delayed. Playing VLC muted for 1.5 s before the
  swap did not shorten it (logged: the play landed 1.5 s ahead), which rules
  out the audio unit starting late. The next hypothesis is that libVLC's mute
  is applied as samples enter the audio unit's buffer, so ~1.2 s of muted
  samples drain after an unmute; untested when the session stopped, because a
  cast to the kitchen speaker started on the same profile and the simulator
  became its remote.
- **No reflection under the picture on VLC.** The band is a second
  `AVPlayerLayer`; VLC draws into one view and has nothing to mirror. Not
  started.

## The iPhone plays every video through VLC, and the room is gone (2026-12-12)

The household asked, after the six reports from the phone: no AVPlayer, VLC
alone; no room; no reflection, a minimum to start from. The hybrid had one
fault left that could not be fixed inside it. Measured with a system-audio
capture on the simulator (the Mac muted), VLC's output starts about 1.2 s
after it is asked to, whether it is started, resumed or unmuted, and its
clock runs meanwhile. So every swap from AVPlayer to VLC was a second of
silence, warm-up or not: playing VLC muted for 1.5 s first and unmuting at
the cut still measured 1200 ms of quiet. Only two engines heard at once could
have hidden it.

What one engine removed: `EngineRoute` and its tests (the reducer timing the
hand-over), parking and `avGoingTo`, the second download during every swap,
`isWaitingForBytes`, the reflection's second `AVPlayerLayer` and
`DetachInBackground`. The room took Freeverb's chain, `ReverbRoom`, the mix,
and two libVLC internals with it; the equaliser is VLCKit's own.

What VLC needed instead:

- **A resume position is reached, not opened at.** VLC ignores `:start-time`
  on HLS and drops a seek asked for before it plays. `Arrival`: opening
  (playing from the start, muted, the view at alpha 0) until the clock moves,
  then seeking, then there once it moves again. A seek while opening only
  moves the target. Measured three times from the press on a restored
  miniplayer: moving at 1501 ms, there at 2251 ms; the HLS seek landed on the
  segment start (63 asked, 58.8 reached). Improved the same day, below.
- **The clock is read when asked** (`VlcClock`): the narrator reads the
  playhead on its own schedule, and a step noticed a tick late put lines late.
- **A video still opening is given 20 s** before the watchdog reopens it
  (`OPENING_STALL_SECONDS`): VLC took 8.3 s to open a four-hour video, and at
  six it would have been reopened for ever. The watchdog is now the tick
  itself, one timer, running only while a video is wanted.
- **Played again after its end, the end is forgotten**: the engine kept
  `.ended` until opened or sought, and a replay never ticked.

Verified on the simulator: a fresh video plays from Home; a restored one
resumes; in the background it played to its end and the next video started
on its own (positions logged every 2 s through 40 s in Settings); back in
front the miniplayer shows the picture. Not yet heard on the phone.

### Then made quicker and lighter (same day)

Each change measured on the simulator against the one before, three runs
from the press on a restored miniplayer, `[DEBUG-vlc1]` logs since removed.

- **The seek goes with the play, not after the start has moved.** The
  premise was half wrong: VLC drops a seek asked for before `play()`, and
  takes one asked for straight after. Press to there: 2501 / 3001 / 3501 ms
  before, 1751 / 2001 / 1751 after.
- **There is the clock reading the target, not the clock moving on from
  it** (`hasLanded`). libVLC reads the target the moment it is asked, then
  0.0 while the stream starts again (which a first try took for arrival,
  "there" at 251 ms reading 0.0), then the start of the target's segment, up
  to ten seconds early (577.96 for 587). 1501 / 1751 / 1751 ms: what is left
  is VLC opening the stream and fetching the segment. A seek that lands
  elsewhere while the clock moves is sent again (`wentElsewhere`).
- **`:network-caching=300` was tried and left out**: 1751 / 1501 / 1501 ms
  against 1751 three times, inside the tick's quarter second.
- **The lock screen is told only when its clock would be wrong**
  (`lockScreenStale`), and the tick runs once a second in the background.
  Tried crudely first to see whether it was worth the code: background CPU
  2.50 / 2.53% before, 2.20 / 2.30% with both off, 2.27 / 2.17% as built.
  The foreground (38-40%) is VLC decoding and did not move.

## The Sound page is the R1's, with a boost (2026-12-12)

Asked after hearing the VLC build on the iPhone: lay the page out like the
household's R1 speaker app, whose screen they know, and let the sound go
louder than it does.

- **Five bands at the R1's frequencies** (60, 230, 910, 3600, 14000 Hz,
  Android's own equaliser's), ±15 dB, no presets and no preamp: the R1 has
  neither and nobody missed them. VLC's ten bands each take the curve where
  they sit (`Equalizer.gainAt`, straight lines on a log axis, flat beyond the
  ends).
- **A boost up to +12 dB, VLC's preamp** (+8 the same day, below). Twelve
  decibels is about twice as loud to the ear, the most that was asked for. It goes with the equaliser's
  switch (the household's choice, unlike the R1's, which is always on); off,
  both are dimmed, and moving either switches the equaliser on. There is no
  limiter: past +6 dB a loud video can crackle on the phone's own speaker,
  and the note under the slider says so.
- **A notch is felt at every decibel** (`GlassSlider(notches =)`): twelve
  along the boost, thirty along a band.
- A stored ten-band line reads as flat with its switch kept: its gains are
  for other frequencies.
- Seen on the simulator: the layout, the dimming, a drag on each slider
  (`sim-touch` drops the first drag after the Simulator is activated, which
  first looked like a dead row). Not yet heard on the phone.

## Four faults from the iPhone, and the equaliser on the player's sheet (2026-12-12)

Reported after a morning on the VLC build.

- **The miniplayer's X froze the screen for most of a second.** Not the
  engine: `engine.stop()` took 0 ms. On the iPhone, with a main-thread stall
  watch, `AVAudioSession.setActive(false)` in `release()` took 593 and
  631 ms, and the main thread was held 656 and 695 ms, as the layer closed.
  The simulator showed 0 ms: only the phone has hardware to wait on. Every
  activation and deactivation now goes through one serial background queue
  (`activateSession`), in the order asked, so a close followed at once by
  another video still ends active.
- **The play button said Pause after a pause, and took two presses.**
  `refresh()` read `engine.isPlaying` straight after `engine.pause()`;
  VLC pauses on its own thread and still said it played
  (`engine.isPlaying=true` logged after the press, 2 of 2 runs on the
  simulator), and the pause stops the tick, so nothing read it again.
  Playing is now wanted *and* heard (`playing()`). Watch page and
  miniplayer both read Play after the press (simulator loop, `mini.sh`).
- **Every equaliser change was 1.6 s of silence.**
  `VLCMediaPlayer.equalizer` calls `libvlc_media_player_set_equalizer`,
  which writes the audio output's `audio-filter` and so rebuilds the output;
  VLC's output takes that long to start (system audio recorded through
  ScreenCaptureKit, the Mac muted: silence from 16.4 s to 18.0 s on a band
  drag). libVLC 3.0's `equalizer.c` listens on the output's
  `equalizer-bands` and `equalizer-preamp`, so those are now set in place
  (`vlc_internals_set_equalizer`), and the equaliser is in the chain from
  the start, flat when off. Band and boost drags: no quiet stretch; the
  switch: 100 ms at most, under the 130 ms of the speech's own pauses.
- **The boost was 12 dB short.** The same source: the filter's output is
  `preamp × (0.25 × input + bands)`, and libVLC's own Flat preset is +12 dB.
  At preamp 0, "no boost" was a quarter of the sound, and +6 dB still half.
  Unity is now preamp 12 (`unityPreamp`), and since the preamp stops at +20
  the boost's ceiling is +8 dB, about 1.75 times as loud. Measured: preamp 20
  against 12, set in place, 7 dB louder on average over four six-second
  stretches of speech.
- **Narration was late: the gateway, not the phone.** Four passes were
  running at once (two Russian videos of 4,738 and 903 lines among them,
  left running by design since only the close button cancels) on the one
  VieNeu instance: 0.4-1.1 s to make a line, 4-6 s per request waiting in
  line, about one line every 7.5 s for the video being watched. Not changed
  here; a server change (the watched pass first) is the fix.
- **The equaliser's switch is on the player's sheet** (iPhone only, a null
  callback elsewhere draws no row), under Autoplay; the curve stays in
  Settings → Sound. Both write through one function in `App` (`changeAudio`).
- Measuring on the simulator: the switch and the pill's buttons are UIKit
  views that `sim-touch`'s events do not reach, and its first touch after a
  pause is lost; `idb ui tap` reaches both, every time.

### The boost stands apart from the switch (same day)

Asked once the page was in hand: the boost is heard whether the equaliser is
on or off, as on the R1. Off, the bands are flat and dimmed and the boost
stays lit; moving the boost leaves the switch alone; the Settings row says
"Boost · +5 dB" with the switch off. The engine was already built for it:
the preamp is VLC's unity plus the boost either way.

### Narration read a line twice on iOS: VLC's clock jittered (same day)

Reported from the iPhone after the move to VLC: while watching, a line was
read part-way and then read again from its start. Android (ExoPlayer) did not.

- **Measured** on the simulator with a fully narrated video, every narrator
  tick and every VLC report logged: 30 lines started in 60 s, 14 of them
  distinct, 144 backward steps of the playhead. VLC reports the second it is
  in again between steps, a few milliseconds either side (12.530, 12.524,
  12.530); `VlcClock` took each for a step and restarted the carrying from
  the lower number, so the playhead slid back about 0.2 s several times a
  second. Across a boundary between two lines the narrator found the earlier
  line due again, and `speak` starts a line from zero.
- **Fixed in the clock**, which moved to `commonMain` as `SteppedClock` so
  the reports VLC made can be replayed: a report within 0.1 s of the step is
  the same step, and a playhead already shown is not taken back until a
  reset (an open or a seek). `SteppedClockTest` replays the captured reports
  and was red on the symptom first (12.6, 12.6, 12.6, 14.6, 12.6, 14.6…).
- **After**: two simulator runs of 60 s, 15 lines 15 distinct, no backward
  step, each line started 0-0.1 s after its cue. Android's VLC player will
  use the same clock.

## Android plays every video through VLC (2026-12-12)

The household asked for the equaliser on the Android phones and the TV too,
with VLC replacing ExoPlayer outright. ExoPlayer could shape sound only
through an `AudioProcessor` written and tuned here; VLC carries the iPhone's
equaliser, so one curve sounds the same on every device.

- **The player's logic moved to `commonMain`** (`CoarsePlayer`): the arrival
  at a resume position, `SteppedClock`, playing as wanted *and* heard, stall
  recovery, captions, narration. Each was a fault iOS paid for; Android
  shares the code instead of a second copy. iOS was re-verified on it under
  a test profile: pause/play 4/4, narration 15/15 and 25/25 distinct across
  a trip to the background.
- **What ExoPlayer did for free is done by hand**: audio focus (a call
  pauses and resumes), becoming noisy, and the session, whose player is now a
  `SimpleBasePlayer` describing VLC (`SessionPlayer`) so Media3 still keeps
  the process in the foreground. Every call into libVLC is on one thread
  (`Vlc.thread`); what it reports arrives as events and is kept, so a read
  never waits on VLC.
- **Measured on the emulator**: narration 17/17 and 18/18 lines once; 78 s
  with the screen off, 21/21 lines, foreground service with its media
  notification; the equaliser switched on, off and a band moved with no gap
  (longest quiet 10 ms, the same as with nothing touched); the boost +7.9 dB
  on the same passage played twice and aligned (correlation 0.99); all five
  bands at -12 dB gave -16 dB, VLC's bands overlapping (the same core as iOS).
- **The picture's surface**: one `VLCVideoLayout` per engine moved between
  the miniplayer and the page. Rebuilt per frame, every expand was 0.5-1.3 s
  of black (VLC waits for a keyframe on a new surface); kept, the picture is
  there at the first frame after the animation, 4 of 4. It must be built
  from the activity's context: libVLC's helper reports a new size only from
  an activity, and the page drew the picture at its first size in a corner.
  VLC's crop (`FIT_SCREEN`) drew nothing into the miniplayer's square;
  `PictureFrame` crops by growing the surface.
- **Open**: behind the lock screen for more than 30 s the picture stops
  being decoded, as on iOS; coming back, the video stalls 2-3 s while VLC
  restarts it (emulator). The APK grows from 14 to 57 MB (two ABIs). A
  broadcast's DVR window (ExoPlayer's live seek) is gone: LIVE, as on iOS.
  Not yet on the Chromecast or a real phone.
- `SubtitleGuardTest` went with Media3's `SubtitleView`.

## The voice menu over the picture, and the window's size a rotation late (2026-12-12)

Four reports from the Android phone (a Huawei RTE-AL00, Android 12) after the
move to VLC, measured on that phone over USB under the test profile.

- **The voice menu in fullscreen sat in the middle of the screen.** Logged
  as it was placed: upright, `LocalWindowInfo.containerSize` said 2676 x 1236
  (the landscape size); in fullscreen after it, 1236 x 2676, so the menu was
  pulled inside a width of 1236 in a window 2676 wide (`x=861` under a button
  at 2299-2481). The emulator's window info was right, which is why the first
  fullscreen opened on it placed the menu correctly. `GlassMenu` and
  `GlassSheet` now measure the root they are drawn in. After: upright
  1236 x 2676, fullscreen 2676 x 1236, the menu under its button (`x=2151`).
- **The menu's glass showed the wrong picture.** It sampled the shell's
  recording, which is the tab under the player: a film of tea fields behind a
  dark blue pane. A menu now samples what its button sits over
  (`LocalPictureBackdrop` on the player, the shell's elsewhere): in a crop,
  the trees and the rock under the pane blurred through it.
- **The reflection under the playing picture is gone**, as on iOS; the band
  still reflects the storyboard still while scrubbing. `ReflectedVideo` went
  with it, from every platform.
- **Opening a video was slow.** On the emulator VLC took 3-5 s against
  ExoPlayer's 0.3-0.7 s, but a proxy in front of the gateway showed every new
  connection from the emulator (VLC's and Ktor's alike) landing on a 0.5 s
  step; VLC opens one per segment where ExoPlayer keeps its connections. On
  the phone: from the start VLC 0.63-1.02 s, ExoPlayer 0.55-0.68 s; resumed
  at a place the gateway had not fetched yet, VLC 1.34-3.2 s, ExoPlayer
  0.80-1.01 s. VLC fetches the start before seeking and asks for audio and
  video one after the other, and each cold segment costs the gateway
  0.3-1.1 s from upstream. Of the VLC resume, 0.41 s was ours: the frame was
  there while the quarter-second tick had not yet seen the clock land. The
  tick runs every 50 ms while a resumed video is on its way
  (`ARRIVING_TICK_SECONDS`): cold resumes 0.98-1.73 s after. Tried and not
  kept: `--adaptive-logic=highest` (no gain from the start, 0.5 s from a
  resume, on the emulator) and `--adaptive-use-access` (no picture at all).


## The glass rim is lit at the corners, as on iOS (2026-12-12)

Reported beside the iPhone: Android's glass wore one even grey outline. The
sampled panes took their rim from Backdrop's highlight, a `RuntimeShader`
that lights an edge by its angle to the light, but on the Android 12 phone it
drew the same even outline at any falloff (screenshots with falloff 1 and 3
were identical), which says the shader does not run below Android 13. The
painted panes used one colour round the border. Every glass rim, sampled or
painted, is now one diagonal gradient (`glassRim`): lit at the top-left and
bottom-right corners, clear across the middle third, as iOS 26 lights its
glass. Seen on the phone over the player's pill and the page's pills.

## Leaving upright fullscreen stood still, then leapt (2026-12-12)

Reported from the Android phone with a screen recording: the swipe up out of
upright fullscreen stuttered. Read from the recording frame by frame, the
picture's top edge stayed put for about 200 ms of the swipe and then moved 276
of the recording's 1280 rows in one frame. The page under the picture was
removed in fullscreen (`if (fullscreen.on) return@Column`) and composed again
in the frame the finger began carrying it back. Measured with `dumpsys
gfxinfo` over the swipe, each run opening the video afresh and checked to be in
upright fullscreen first: before, the slowest frames were in the 150 and 200 ms
buckets, 3-7 janky frames a swipe; after, 13-28 ms and none. Upright, the page
now stays composed at the height it last had, placed below the screen, at
alpha 0 and without semantics; landscape still removes it.

## A premiere opened to "could not play" and nowhere to go (2026-12-12)

Jlbvdj-O2iw is a YouTube premiere ("Premieres in 2 hours" from yt-dlp). The
catalogue row has no `live_status`, so `/stream` offered hls and remux and the
master playlist answered 502 "cannot resolve media". The phone now answers
every unwatchable video (the page failed, upstream refused, not started, the
player failed) with an alert whose OK leaves it: back to the video before it,
or out of the player. Try again stays for failures that may not repeat. Seen
on the Android phone: the alert over the player, OK back to the search
results. The first build flickered: the player retries a failed load on its
own, and between tries the failure is not there to read, so the alert came and
went (OK once landed on the page's Save button). It is now held once shown,
until answered or the video plays; not yet seen on a device, because a cast
was playing on the R1. Server side still open: a premiere should answer
`upcoming`.


## A pinch to fill grows the picture instead of snapping (2026-12-12)

Reported from the Android phone with a recording, landscape: a pinch jumped
between fit and fill in one frame, with now and then a frame of the wrong
size (read from the recording, the black bands went 11 rows to 0 between two
frames, and single frames had a band on one side only). Fill made the VLC
surface larger than the frame, so VLC drew the picture again at the new size.
The surface now stays the frame's size, with the picture fitted in it, and
fill scales it about its centre by `coverScale`, animated over 250 ms, as iOS
animates its layer's gravity. On the emulator, with animations slowed ten
times and screenshots taken through a pinch, the band went 240, 212, 106, 36,
2, 0 px instead of 240 to 0. The phone itself refuses `sendevent`, so the
pinch there is the household's to feel.

## The picture follows the pinch (2026-12-12)

Still "not smooth" on the phone after the scale: the picture stood still under
the fingers until the threshold, then ran 250 ms on its own. `VideoSurface`
takes the fill as a fraction read where it is drawn (`fill: () -> Float`, 0
fit, 1 fill); a pinch in landscape fullscreen sets it from the fingers'
spread (`pinchFraction`, the whole way at x1.25) and, let go, it is carried to
the nearer end over 250 ms (`settlesFilled`). The old threshold decision
(`fillFromPinch`, x1.26 from fit with hysteresis) went: with the picture
under the fingers it disagreed with what was seen, and a pinch let go at 82%
slid back to fit. Android scales its surface by the fraction every frame; iOS
fills from a half, as before. On the emulator, a slow pinch to x1.2: the bar
went 240, 213, 187, 161, 112, 88, 65, 42 px under the fingers.

## Release 0.2.11 (2026-12-12)

Every video plays through VLC, on the iPhone, the Android phone and the TV,
with an equaliser and a boost (Settings → Sound); no server change.

- In this release: every entry above from "The equaliser plays through VLC on
  iOS" to "The picture follows the pinch".
- **Verified**: `jvmTest` (680 tests, every guard), Android and iOS compile,
  the Android phone over USB (menu, rim, upright fullscreen, the refusal
  alert, resume timing), the emulator (the pinch following the fingers; its
  settling on the nearer end after the last change not yet seen, a cast was
  playing), the iPhone with the equaliser earlier the same day. Not yet on
  the TV.


## Films: the household's Plex as a tab (2026-12-12)

Asked for as "a tab like Plex": movies and shows, the player as it is with no
subscribe or comments, next episode, subtitles and narration, a choice of
quality, phone first. Released as v0.3.0 with server v0.1.22; the TV and the
web are the next two releases.

- **Plex is the backend, behind the gateway.** The gateway holds the token,
  reads Plex every 15 minutes (and at once on a pull), and writes each movie
  and episode into the catalogue as a video of kind `movie` or `episode`, id
  `plex-<key>`. That one decision is why History, Saved, playlists, progress
  per profile and narration needed no new code: they already work on
  catalogue videos. Films are kept out of the feeds and the recommendations
  (`recordSignal` returns early for them).
- **Subtitles are Plex's, extracted once.** Sidecar files are read where they
  lie (only inside the media roots); embedded tracks, which Plex answers with
  501, are pulled out by ffmpeg. Vietnamese first, then English, then the
  first text track. A film with Vietnamese subtitles reads them as they are,
  with no voice menu (`readsOwnVietnamese`); otherwise English is translated
  in the four voices as for any video.
- **The original file through VLC by default; 1080p and 720p from Plex's
  transcoder.** Plex ignores `audioStreamID` on a transcode, so the track is
  set on the part first and the session started after; a new transcode for a
  profile stops the one it replaces. A track is switched live on the file
  (VLC's `:audio-track` by position) and by reopening on a transcode, at the
  position the player holds, never the screen's (a test caught the stale one).
- **A file with Vietnamese audio opens in it**, and narration then stays off.
- **The watch page** keeps its player and menus. Under the picture a film has
  its facts (an episode's show and `P2 · T3`, or a movie's year, length and
  genres), Save, its summary and, for an episode, the show's episodes with
  season chips, in place of the channel row, reactions and comments. The
  settings sheet gains Quality and Audio. There is no cast item, and a film
  opened while a speaker plays plays on the phone (`isFilmId` at the three
  places the cast decides).
- **The tab** is shelves: Continue watching (its posters play at once, with
  the rest of the shelf queued), then a shelf per library and the four
  largest genres with three titles or more (each poster opens its page). The
  search circle on this tab searches films only. A page has the backdrop,
  scores (IMDb and TMDB out of ten, Rotten Tomatoes in percent), Play or
  Resume naming the episode, mark watched for the film, a season or an
  episode (drawn at once, read back from the server after), cast, and tracks.
- **Plex mismatched one film**: "Project Hail Mary" is matched to a short film
  called "Hail Mary". The fix is in Plex (Fix Match), not here.
- **Measured on the iPhone 16e simulator** (profile Thử nghiệm): the tab's
  shelves, a movie's page, Play, resume from a written position (0:46 opened
  at 0:46), the settings sheet with Quality, Audio and Subtitles, 720p from
  the transcoder (its audio switched in about 12 s: Plex starts the session
  again), back to the original at the same place, a show's page and an
  episode's watch page with its season's episodes. Three faults found there:
  - **Two subtitle lines at once.** A film's MKV marks a subtitle track as
    its default, and VLC drew it under the app's overlay. No video before
    films had one. Every media now opens with `:sub-language=none`; a
    broadcast's captions are still chosen by `showSubtitles`. Measured on the
    cue at 0:56: one line, the overlay's.
  - **A show's page crashed** with "Thread stack size exceeded" in
    `SkCanvas::clipRRect` under `PictureRecorder`: the season chips were
    `ChipStrip`, which samples the backdrop, inside a page recorded by
    `glassSource()`, the rule already written for sheets. The seasons are
    painted chips now (`SeasonChips`, the up-next filters' `FilterChip`).
  - **Upright fullscreen offered like, dislike and share on a film.** It has
    Save alone there, as under its picture.
- **Not fixed here**: the gateway labels Plex's one Vietnamese track
  "Tiếng Việt Forced" in the page's technical list, because Plex marks it
  forced though it is the whole translation.

## Films, the second round: ten things from the iPhone (2026-12-13)

v0.3.1, server v0.1.23. Ten reports from a first evening with v0.3.0 on the
household's iPhone, all decided without a round of questions.

- **Narration read nothing for the first hour of a film.** Plex writes a cue
  under an hour as `MM:SS.mmm`; the gateway's VTT parser wanted hours and
  dropped those cues. Fixed in the server (a two-part timestamp is minutes and
  seconds), measured with a curl loop on a running pass: 1,433 cues from 75 s
  where there had been none before 1:00:00.
- **A film opens as it was left, on this device** (`FilmChoice`,
  `film.choice.<id>`): quality, audio track, subtitles and narration, kept
  together on every change and read before the first load. A remembered
  track the file no longer has is forgotten. Previously the server's default
  (the Vietnamese track, the TTS) came back on every opening.
- **A TrueHD track was silent.** MobileVLCKit 3.7.5 ships the `mlp`
  packetizer and no decoder; measured with desktop VLC's `volumedetect` and
  the simulator's VLC log. The server now sends each track's `codec`, and the
  app plays an undecodable track through Plex's transcoder at 1080p, which
  hands back AAC (`playableQuality`); Original is not offered while the file
  has no track the player decodes (`FilmPlaying.Film.qualities`).
- **A movie's poster plays at once** (`posterPress`): the watch page is its
  page — the facts, Save and Mark watched side by side, scores, tagline and
  summary, director, cast & crew, tracks — drawn from the pieces of the film
  page (`Ratings`, `Summary`, `Directors`, `CastRow`, `Technical`). A movie
  marked watched while it plays reports no progress over the mark. A show's
  poster still opens its page of seasons.
- **The tab is three shelves**: Continue watching, Movies, TV shows, titled
  in the app's language (`FilmShelfKind` lost its titles and its genres).
  A shelf's title opens its grid, searched from a field at the bottom drawn
  by Search's own `SearchField`: the server's film search decides what
  matches (either language, accents or not), the shelf keeps its order.
- **An English app read a Vietnamese library.** Every films call carries
  `Accept-Language`; the server answers from English metadata fetched from
  Plex's provider. The watch page takes its title and genres from the page
  once it arrives (`inPageLanguage`, in the view model, so the miniplayer
  follows). Still Vietnamese: the lock screen, set at load before the page
  is here, and the catalogue's rows in History, Saved and playlists.
- **No titles on the Films and History tabs**, the shows page has no resume
  bar, and **Playlists moved to Settings, under Profile** (`Route.Playlists`,
  with a back arrow): the phone's bar is Home · Films · History · Settings.
- **The server's own fault on the way**: Plex sends `guid` and `Guid` on one
  item and Go's decoder matches without case. Every film page answered 502 for
  three minutes, until `Guid` had its own field (server charter).

## Films, the third round: eleven things from the iPhone (2026-12-13)

v0.3.2, server v0.1.24. Eleven reports from the morning after v0.3.1, all
decided without a round of questions.

- **A TrueHD 5.1 track was silent at 1080p, the 7.1 beside it was not.**
  The server was measured first: a curl loop fetched the conversion's
  segments for both tracks and `ffprobe`/`volumedetect` found AAC stereo
  at -36 dB and -34 dB, sound in both. The cause was the player: a film is
  opened with `:audio-track=<the track's place in the file>`, and a
  conversion carries one audio track only, so the 5.1 (place 1) asked for
  a track the stream did not have and VLC opened it without sound; the 7.1
  (place 0) happened to work. A conversion is now opened in its own track
  (`FilmPlaying.Film.playerAudio`). Red first in `WatchFilmTest`.
- **Up next after an episode was in Vietnamese in an English app.** The
  catalog keeps the library's words. The gateway now writes a film's row in
  the member's language wherever one leaves it (`filmRow`: the video itself,
  up next, History, Saved, Pinned, playlists), so the lock screen and
  History read English too, which round two left open.
- **An episode's watch page is a movie's**: Save, marked watched and
  Delete, its own scores, summary, director, cast and tracks (the gateway
  serves an episode's own page now, lent its show's cast, scores and genres
  where Plex has none, with the show's seasons), then the show's episodes a
  season to a page: Home's chips, painted, over a pager that swipes from
  season to season (`SeasonPager`, also on the show's page).
- **A held poster, episode or season opens a menu**: Mark as watched, Mark
  as unwatched, and for a movie or an episode Delete. Delete asks first
  (one alert at the root, `FilmEditsViewModel`) and removes the item and its
  file through Plex (`DELETE /api/films/{id}`; the household's Plex has
  "Allow media deletion" on). A whole show or season is never deleted from
  a menu. Every page showing films reads them again when the count of edits
  moves; the player closes a film deleted under it. The watch page has
  Delete beside Save and Watched, the row scrolling when the three do not
  fit. Not exercised against a real file: the confirm was cancelled on the
  simulator and the delete is covered by the gateway's tests.
- **The watch page came back black after a while in the background**,
  paused. Reproduced on the simulator with a loop (play, pause, 45 s in
  Settings, back, the picture band's mean luma: 43.9 before, 21.7 after,
  black at 2, 5 and 10 s). VLC's video track is turned off after 30 s in
  the background and turned back on at return, and a paused decoder draws
  nothing. A paused video is now sent to where it is as the track comes
  back, which decodes and draws the frame (48.3 at 2 s, twice).
- **Search answers with the library's films first**: a row of movies and a
  row of shows that scroll sideways, then "From YouTube". A show's page and
  a film's watch page fade in and out, as Search does.
- The space under Save and Mark as watched; a sheet as tall as what it
  holds (up to 90% of the screen) rather than scrolling at 45%; no "From
  <library>" chip in a film's up next; no Settings title on the phone.

## Films, the fourth round, and Plex is set in Settings (2026-12-13)

Reported on the iPhone after v0.3.2, then a feature asked for in the same
sitting. App v0.3.3, server v0.1.25.

- **A show's page had a Mark as watched for the whole show and one for
  the season**, and nobody could tell which one a press would mark. Both
  are gone. A season or an episode is marked from its held menu (round
  three), and the episode rows keep their tick, which also says what has
  been watched. The movie and episode watch pages keep their button.
- **Search is one search.** The Films tab opened a films-only search page
  (`Route.FilmSearch`); it is deleted, and the search button on every tab
  opens the shared Search, whose films rows come first. The See-all grid
  keeps its filter box at the bottom, has no back arrow (the box's X is the
  way out) and fades in and out, as Search does.
- **A film in History said "0 views".** A row's line under the title is
  now the library and the year for a movie ("Phim ảnh · 2026") and the
  show with the season and episode for an episode ("Game of Thrones · S2 ·
  E6"), and never a view count (`metaLine`, three tests).
- **The three dots are gone from every video row**: Home, History,
  channels, Saved, a playlist, Search, up next. A held row opens the menu
  the dots did (Save to playlist, Not interested), with a film's Mark as
  watched, Mark as unwatched and Delete first. A playlist row on the
  Playlists page holds Rename and Delete; the playlist's own page lost its
  dots, and both alerts are drawn at the root (`PlaylistEdit`). Measured on
  the simulator with a throwaway playlist: renamed and deleted from the
  hold, the server agreeing each time.
- **Plex is set in Settings** (a row under the server's address), not in
  the gateway's environment. The page has the address and a token (shown
  as dots; the saved token never comes back, `hasToken` only, and an empty
  field keeps it), and a line on where Plex Web shows one. Save sends both
  to the gateway (`PUT /api/films/plex`), which asks Plex for its sections
  before it keeps anything: a wrong token, a bad address or no answer is a
  422 with its reason, shown under the fields, and nothing is written. The
  config is `data/plex.json`, mode 0600, gitignored. Disconnect
  (`DELETE`) forgets it. Any profile may change it; it is the household's.
  `PLEX_URL` and `PLEX_TOKEN` are gone from `dev.sh`.
- **Films is on the bar only while the server's Plex answers**
  (`phoneTabs`), asked when the app learns the server's address and again
  after every change on the Plex page, never in between: a Plex that drops
  for a moment does not take the tab from under somebody. On the gateway the
  film store is swapped whole (`atomic.Pointer`): each request and each
  background pass takes it once and stops when it has been replaced, so a
  Disconnect during a sync cannot dereference a store that is gone.
- Measured: the gateway refused a wrong token (422 `token`) and a closed
  port (422 `unreachable`) live, keeping the saved Plex both times; the
  simulator showed "Plex refused this token" and kept Films on the bar.

## The See-all grid's title sits where the tab's do (2026-12-13)

App v0.3.4. The grid kept the removed back arrow's row in its top padding
(`detailTopChrome`): its title stood at y=125 on the simulator against the
Films tab's 79. Its top is now the status bar and `Space.sm`, which puts the
title's text where the tab's headings start (81).

## Films on the television (2026-12-13, branch `feat/tv-films`)

Asked for after v0.3.4; the layout was the household's answer, the rest
decided while they were away and said so in the report.

- **Films is a tab on the rail** (Search · Home · Films · History ·
  Settings), only while the server's Plex answers: the rail and the phone's
  bar take their tabs from one function (`shellTabs`, was `phoneTabs`), and
  `Tab.onTelevision` is gone.
- **The tab is the library's shelves as rows of posters** (`TvFilmsScreen`),
  built on `TvThumbnail` at 2:3, so a poster rises, wears the rim and holds
  its menu like every TV card. The shelf the remote is on moves to the top
  with larger posters, Home's rule. OK plays a movie or an episode, the
  posters after it as up next, and opens a show's page, which is the
  phone's, reached by focus.
- **A held OK marks a film watched or unwatched; nothing is deleted from a
  remote.**
- **Search answers with the library's films above YouTube**, smaller posters
  than a shelf's so YouTube's answer starts on screen.
- **The player's Settings panel has a film's quality and audio tracks**,
  above the subtitles.
- Seen only in jvm renders (`Screenshots.renderTvFilms`, `tv-search-results`):
  the TV emulator would not start with Data2 full, and the Chromecast
  refused adb. Focus on the set, and the show page under a remote, are
  unmeasured.

## The equaliser crackled (2026-12-13)

Reported: raising the bass or the boost crackles. Measured with a harness
that plays a loud song (Shakira, "Dai Dai", peaks −3 dBFS) through libVLC
3.0.21 the way both apps do (`libvlc_media_player_set_equalizer`, preamp
+12 as unity) into float samples, counting those past full scale:

| | peak | past full scale |
|---|---|---|
| flat | −3.0 dBFS | 0 |
| bass +10 | +8.1 dBFS | 8.98% |
| boost +8 | +5.0 dBFS | 4.05% |

- **Bands**: the preamp now stands under unity by the highest raised band
  (`equalizerHeadroomDb`): bass +10 has none past full scale, 1.4 dB quieter
  overall. Red first in `raisedBandsAreGivenBackInThePreampSoTheyCannotClip`.
- **Boost**: no headroom makes +8 dB fit over a song mastered near full
  scale, so it goes through a limiter. A compressor given to the library is
  dropped: `set_equalizer` writes `audio-filter` back to `equalizer` alone,
  and a media option never reaches the output. Set on the audio output
  itself, `equalizer:compressor` holds (threshold −3 dB, ratio 20, attack
  1.5 ms, release 60 ms, peak): boost +8 had 0.00% past full scale and was
  still 4.1 dB louder; without those values the compressor's defaults made
  it worse (7.4%).
  - **iOS**: `vlc_internals_add_limiter` sets them on the player and its
    output once, after the flat equaliser. Measured on the simulator: one
    output took it at launch.
  - **Android** has no way to the output's variables from Java, so VLC's
    AudioTrack is given an app-made session (`--audiotrack-session-id`) and
    the boost is Android's `LoudnessEnhancer` on it, a gain with its own
    limiter. Without an enhancer the boost goes on the preamp, as before.
    Measured on the Huawei phone (Android 12): VLC's track plays in the
    app's session, the enhancer is on it, enabled with the boost at +5.5.
- Not heard yet on a phone. The harness is the measure.

## Search's first line sits where a tab's heading does (2026-12-13)

Reported from the iPhone: a blank band over "Video gợi ý". Search has had no
back arrow since its field moved to the bottom, but its list still took
`detailContentPadding`'s top, which clears the arrow's row. Measured on
the iPhone 16e simulator: "Suggested videos" at y 123 pt, now 79, the Films
tab's heading's height. The See-all grid had the same fault this morning;
both now read `arrowlessTopPadding`.

## v0.3.5 (43), 2026-12-13

The equaliser no longer crackles (bands given back in the preamp, the
boost through a limiter); search's first line sits where a tab's heading
does; Films on the television (unseen on the set). Released for the
household to hear on the phone.

## A held poster grew (2026-12-13)

Reported: held, a movie's or a show's poster grows before its menu, where a
YouTube row shrinks. The poster and the episode row went through
`pressable`, the buttons' bloom (`PRESS_INSET`); a video row settles to
0.98 with its own code, measured once against the YouTube app. Measured in
a jvm render in touch mode (`HeldFilmPressTest`): a 112dp poster painted
240 px held against 224 at rest, an episode row 264 against 240. Both now
settle (`pressableCard`, `CARD_PRESS_SCALE`, which the video row reads too);
a television's focus keeps its rise and rim. A desktop scene starts in
keyboard mode, where a press also focuses and wears the television's lift:
the test provides touch mode, or it measures the wrong thing.

## v0.3.6 (44), 2026-12-13

A held poster or episode settles like a video row. Released for the
household to try on the phone.

## Films on the television, driven on the TV emulator (2026-12-13)

With room on Data2 again, the release (v0.3.6) on the `mytube_tv` emulator,
by D-pad only, as the "Thử nghiệm" profile: Films on the rail between Home
and Watch history; the tab's shelves with the current one larger and
rimmed; down to TV shows; OK on a show opens its page with focus on Play;
Back returns to the poster; a held OK opens Mark as watched / unwatched and
no Delete; a movie plays, its Settings panel lists Quality, the file's
audio tracks (TrueHD ones and the narration track) and Subtitles; search
for "titan" answers with a TV shows row above "From YouTube".

Seen, not fixed: the last shelf cannot scroll to the top (the list ends),
and the Settings panel opens focused on Subtitles: Off with Quality scrolled
above it. Not yet on the Chromecast, which refused adb.

## The film page laid out for a remote (2026-12-13)

Asked "why is there no movie or TV-show page like the app?": on the TV a
movie's poster played at once, and its scores, summary, cast and tracks
were nowhere, because the phone keeps them on the watch page under the
picture and the TV's player is the whole screen; a show's page was the
phone's, reached by focus. The household chose a TV page for both.

`TvFilmPageScreen`, on `FilmDetailViewModel` as the phone's: the backdrop
to the right fading left and to the edges, title, facts, scores, tagline,
summary, Play/Resume (focused on arrival) and Mark watched; a show's
seasons as chips over a row of episodes, opened at the next to watch;
cast; director and tracks, a stop per row. OK on a movie or a show opens
it (`tvPosterPress`); Continue watching plays at once.

Four QA rounds on the emulator, each driven by a separate agent with a
screenshot per check, found and paid for:

- the last Films shelf could not reach the top (room under the list);
- the player's Settings panel opened on Subtitles: Off, below Quality;
  then on a non-first quality it scrolled its title away; "only into
  sight" fixed that and broke the way back up (title gone, row against
  the edge): it pivots again and is scrolled to its top once as it opens;
- closing a panel went to up next when the controls had been entered
  with down; the comments arriving dropped focus;
- a quality picked while paused reopened VLC paused: black, 0:00 (now it
  plays; the phone too);
- on the page: a section moved to the top from the focus callback was
  cancelled by the focus system's own scroll (cast names under the
  screen, the head not shown again); rows inheriting "only into sight"
  left cards clipped; Up entered the buttons by position on Mark as
  watched; thirty-five subtitle tracks made one block taller than the
  screen; the backdrop sat inside the page margins with a black band.

Open, older: search's Back puts focus on the keyboard (by design for a
page come back to) or the microphone after a video; Home's last shelf does
not reach the top; Vietnamese titles in an English app's Continue watching
and the film player's up next.

## A film's library is not a channel (2026-12-13)

Reported on the television, watching a film: the player's row of controls
ended in a round "P", and pressing it went somewhere wrong. A film is a
catalogue video whose channel is its Plex library ("Phim ảnh",
`plex-library-1`), and that "P" was the channel button every video wears.
Pressed, it closed the film and opened a channel page the gateway answers
with 500: "Could not reach the library". The phone did the same from a film
row's avatar (History, Search, Saved, a playlist).

`hasChannelPage(video)`, beside `isFilmId`, is the one answer both read: the
television draws no channel button for a film (the row ends at
Description), and a film row's avatar on the phone is not a button of its
own, so a press on it opens the film like the rest of the row. Red first:
`FilmAvatarPressTest` presses a film row's avatar in a jvm render and
counted one channel opened; a YouTube row's avatar is pressed beside it
and still opens its channel. Seen on the TV emulator (a film's row ends at
ⓘ, a YouTube video's still at its channel) and the iPhone simulator (the
"P" opens the film).

## v0.3.7 (45), 2026-12-13

A film's and a show's page laid out for the television's remote, and a
film's library no longer opens as a channel (the "P" at the end of the
player's controls). The first build on the household's Chromecast since
v0.1.21. Released for the household to try.

## A film opened ends the cast (2026-12-14)

Reported: cast a YouTube video to a speaker, then open a film, and the flow
fought itself. A film never goes to a speaker, so it played on the phone,
but the speaker went on with its song under it, and the watch screen and
the miniplayer were each the film's or the speaker's depending on which
rule read them first (`castSpeaker` skipped a film, `pick` skipped a
film, `playsElsewhere` skipped a film).

Casting films was weighed and set aside at the household's word: a film's
sound is EAC3, TrueHD or DTS inside a 3-35 GB file, and cutting it to AAC
took 64 s for a 9.2 GB film (the whole file read from disk), so a speaker
would wait one to four minutes on its first cast of each film.

Instead, opening a film ends every cast of this profile
(`CastStore.filmOpened`), as the stop button would: dropped from the
screen at once, the poll held until the speakers are told so it cannot
bring them back. A television casts nothing and stops nothing. The
miniplayer no longer skips a speaker for a film: a film only put back at
launch gave way to nothing, and the speaker played on with no remote; it
now gives way to the speaker's song like any video.

Red first: `aFilmOpenedEndsEveryCastOfThisProfile` (two running casts,
nothing stopped). Seen on the iPhone simulator with the Nest Mini at
volume 0: relaunched mid-cast over a restored film, the remote came back;
a movie opened, the session list went empty and the Nest idle; the film
closed left no miniplayer; a YouTube video then played on the phone with
the cast button off.

## The sideways title is as tall as its row (2026-12-14)

Reported with a screenshot from the iPhone: in fullscreen turned sideways,
the pane holding the title over its channel stood taller than the chevron
and the button pill in the same row. Measured in a jvm render: 60dp
against 48dp. Each line took the theme's 24sp line height whatever its
font size. The household chose to keep the pane (YouTube draws the words
bare over a darkened top band; this player darkens nothing) and keep the
type: the lines now set 18 and 16sp, the pane is `CONTROL_HEIGHT` (48dp,
shared with `ControlButton`), and a title with no channel sits in its
middle. `PlayerTitleHeightTest` was red at 120 px against 96 px first.
Seen equal on the Android emulator and the iPhone simulator.

## A show's page slides (2026-12-14)

Asked for: a show's page faded in and out, unlike every page pushed from
a tab, and unlike the shelf's See-all grid it does have a back arrow. It
is now pushed and popped. Search and the See-all grid keep their fade.
The rule is one function, `fadesBetween`, red first with the old rule.

## A press on the platform's glass is felt (2026-12-14)

Reported from the iPhone: the player's menu answered with no haptic. On
iOS 26 the controls over the picture and the rows of their menus are
pressed by the platform, which calls the Kotlin action straight from
`NativeGlassRegistry`; the tick lives in Compose's press modifiers, which
those presses never reach. `GlassItem` now registers each press and each
menu row behind a selection tick. Android presses the Compose content,
which already ticks, so nothing is felt twice. Not felt on the simulator,
which has no haptics; to be felt on the phone.

## v0.3.8 (46), 2026-12-14

Opening a film ends the phone's casts; the sideways title is as tall as
its row; a show's page slides; the controls over the picture are felt on
iOS. Released for the household to try.

## Each device chooses its narration voice from a list, with a sample (2026-12-15)

Asked for by the household: "phần voice này sửa lại bấm vào thì show danh
sách giọng, có nút play thử kế bên", on the app, the web and the TV. The
voice was a typed field on the phone and the web, and the server's own
setting was what every device without one read in.

- **Per device, the household default untouched.** An empty preference is
  the gateway's default (tts-config, "Đức Trí"); nothing in the app or the
  web edits it. The web's hard-coded "Ngọc Linh" default went, and so did
  its Save writing the browser's voice over the household's.
- **The list is the speech service's**, through the gateway
  (`GET /api/tts/voices` from VieNeu's `GET /voice`, 26 voices). A service
  without a list answers `[]` and the sheet shows a typed field; the list
  ends with "Other…" for a name it lacks. A chosen voice no longer listed
  keeps its row, marked, so the tick has somewhere to sit (`voiceRows`, the
  web's the same order).
- **The sample is one fixed sentence, made once per voice**, every voice
  made ahead in the background the first time the list is asked for:
  1.5 s cold for Mai Anh, then from disk. Fetched as bytes, so the row shows
  a spinner while it comes and the video is paused only once there is
  something to hear (`beforeSound`).
- **Every voice is its own pass** (`passKey{video, voice}` on the gateway):
  two devices on one video in two voices do not stop each other's. The
  watch screen captures the voice of the pass it started (`passVoice`), so a
  change stops that pass by name and starts the new voice from the playhead;
  `WatchTtsVoiceTest` went red with the restart removed.
- **On the TV a sample plays where focus rests**, 500 ms after the last
  move, and OK chooses. Measured on the Android TV emulator: two Downs
  250 ms apart started nothing; 1.5 s later the app's MediaPlayer was
  `started` in `dumpsys audio`. Nothing plays as the sheet opens.
- **A cast reads in the casting phone's voice** and follows its changes.
  The cast service keeps `voice` and `loaded_voice` on the session; a song
  narrated in the old voice plays on until the new one's sound is ready,
  then reloads from where it is (cast `voice_test.go`, red with the
  voice comparison removed).

## The voice sheet's field and the keyboard (2026-12-15)

Reported from the iPhone with two screenshots: Other… took two presses
before the keyboard came; Done on the keyboard did not put it away; the
field sat on the keyboard's edge. Four causes. The field asked for no
focus when it appeared. A custom `onDone` replaced the platform's own
dismissal: Done now chooses a typed name, chooses nothing when empty, and
always clears focus. Nothing listened to a finger on the list: a
nested-scroll connection clears focus on user-input scroll only, so the
list bringing the field into view does not. And iOS's default
`OnFocusBehavior` panned the whole window until the field touched the
keyboard, so the controller now leaves the keyboard to layout, as Android's
`adjustNothing` does; the sheet pads by the keyboard less the home
indicator, and the list gives up the keyboard's height. On the iPhone 16e
simulator the field sits 39pt above the keyboard and the playlist name
alert still centres above it. `VoiceSheetTypingTest` was red on the first
two first; a scroll test has no seam on the jvm, where a touch press
clears focus by itself.

## v0.3.9 (47), 2026-12-15

Each device chooses its narration voice from a list, with a sample, on
the phone, the TV and the speakers (server v0.1.28); the typed voice's
field opens with one press and its keyboard goes away. Released for the
household to try.

## The voice sheet kept its height (2026-12-15)

Reported from the iPhone with a recording, against v0.3.9: the sheet shrank
to two rows with the keyboard up, the keyboard went down and up again under
a scrolling finger, and a strip of empty room sat under the last row. The
sheet now keeps its height and rises over the keyboard, an offset read in
placement, stopping a margin under the status bar (`keyboardLift`, chosen by
the household over letting its top pass under the clock); what the keyboard
still covers of a tall sheet is padding at the foot of the list, and the
focused field is kept at its end above the keyboard. The bounce had two
causes: the field asked for focus every time it was composed, and a lazy
row is composed again each time it scrolls back, while the list scrolled
itself back to the field on every keyboard change. Focus is now asked once
per press on Other…, and the list follows the keyboard only while the field
has focus. A name half typed was lost with the row; it is hoisted, as a
`TextFieldValue` so the caret comes back where it was. The strip was the
column's 16dp floor over the home indicator's room; it is padding inside the
list now. `VoiceSheetTypingTest`'s refocus and lost-name cases were red on
v0.3.9's sheet first. Measured on the iPhone 16e simulator: the sheet's top
at 57pt, the field 31pt above the keyboard; on both the simulator and the
Android emulator a finger's scroll hides the keyboard for good.

## The miniplayer put back at launch was black (2026-12-15)

Reported from the iPhone with a recording: after the app was killed and
started again, the video put back as the miniplayer was a black circle, and
black again opened. It is restored loaded and not played, and neither VLC
draws a frame before it plays; nor does it open the stream, so nothing is
fetched at launch. The video's thumbnail now covers the window, in the bar
and opened, until the first frame (`hasPicture`: playing and not buffering,
which on iOS is VLC's clock having moved), and fades in 150ms; while it
loads, the bar's round window has a thin arc turning round its edge rather
than a spinner over the picture (the household's choice over a 0.95 alpha,
which on iOS would not have shown anything under VLC's view). Opening that
bar resumes the video, once: played or opened, it is an ordinary paused
video after (`WatchSession.resumesWhenOpened`). Measured on the iPhone 16e
simulator and the Android emulator: the thumbnail in the bar at launch;
opened, the thumbnail and "Loading video" for about four seconds, then the
picture; ▶ in the bar shows the arc, then the picture; paused and opened, it
stays paused (two captures three seconds apart identical).

## v0.3.10 (48), 2026-12-15

The voice sheet keeps its height over the keyboard, which no longer bounces;
the video put back at launch shows its thumbnail rather than black, and
opening it resumes it.

## A library is a row per genre (2026-12-16)

Asked for as the web has it: Movies and TV shows open as a row per genre
(Action, Drama, …), the genre with most films first, a film in every one of
its genres in the library's order (`genreRows`, the same rows as the web's
`browse.ts`); a genre's title opens its grid, the same shelf page narrowed
(`Route.FilmShelf(key, ShelfPart.OfGenre)`), so its fade, the field's row
and the miniplayer's resting place needed no new branch. Typing in the
field turns the library into the matches' grid, the field keeping focus.
Genres come on the gateway's cards since server v0.1.35, read in the
mapper; a film with none is in a last row, Other / Khác. The mapping test's
body was copied from the running gateway. Measured on the Android emulator
against the live gateway: Action holds 6 of the 10 movies, as the gateway
says; back from a genre returns to the library; a show opened from a genre
row opens its page.

## The search field stands where the tab bar does (2026-12-16)

Reported from the iPhone with screenshots: on Search and a film shelf the
field sat higher than the tab bar it replaces. Same height (`Size.topBar`);
the field kept `GLASS_MARGIN` (16dp) under itself where the bar keeps
`Size.miniGap` (4dp), 12dp higher (29px in the iPhone's screenshots, 31px
on the emulator). The field's gap is the bar's now, and the miniplayer
resting on the field follows (`SEARCH_FIELD_ROW`, `SearchRowTest` red at
68dp against 56dp first). Measured on the Android emulator: the close
circle on Search and on a shelf at the tab bar's search circle exactly
([901,2189][1038,2326]); with the keyboard up the field is 4dp above it.

## v0.3.11 (49), 2026-12-16

A library opens as a row per genre, a genre its grid; the search field
stands where the tab bar does.

## A video that has ended is not loading (2026-12-16)

Reported from the iPhone with autoplay off: a video played to its end
showed "Loading video…" over its picture, and for good. `CoarsePlayer`
called a still picture that is wanted to play buffering, and at the end
the picture is still while nobody has paused: the stall watchdog already
knew an ended video is not stalled (`shouldRecoverStall`), the badge did
not. `buffering()` is false once the engine has ended, so the transport
comes back too. `aVideoThatHasEndedIsNotLoading` red first. Measured on
the iPhone 16e simulator through a proxy that served an 8 s test stream
ending on a red frame and refused every write: before, the red frame with
the badge over it; after, the red frame alone, three runs, and with
autoplay on the next video opened. VLC already holds the last frame at
the end on iOS (the same red frame before the fix): the black in the
report is the teaser's own last frame (mean brightness 10/255). VLC's
`:play-and-pause` was tried and taken out again, since it changes how
the end is detected for no picture gained.

## The settings sheet stood on the home indicator twice (2026-12-17)

Reported from the iPhone with two screenshots: under the last switch of the
player's settings sheet (Equalizer) sat a band of empty glass taller than a
row, on a video and on a film alike.

**Cause.** The home indicator was cleared twice. `GlassSheet` clears it inside
every sheet (`padding(bottom = navigationInset)`, since 8272d48), and
`PlayerSettingsPanel` still took a `bottomInset` from `WatchScreen`, the same
`WindowInsets.navigationBars`, and padded `Space.xl + bottomInset` under its
own content: written when the sheet was Material's, which no longer applied.
The Save, Cast and Voice sheets pad only `Space.lg`.

**Fix.** The panel's `bottomInset` parameter is gone, so it cannot clear the
inset again, and its foot is `Space.lg` like every other sheet's.

**Measured** on the iPhone 16e simulator, a loop that opens the sheet over a
video and reads the last switch row's frame from the accessibility tree
against the pane's edge (`844 − SHEET_MARGIN`): 95.3pt before, 53.3pt after,
twice each. 34 of the 42 are the doubled indicator; 8 are `xl → lg`. What is
left is the foot plus the indicator the pane clears inside, by design (see
`SHEET_MARGIN`). No unit seam: insets are zero on the jvm, so a render test
cannot see it; removing the parameter is the guard.

## Sheets, the cast row, a movie's page and genre chips (2026-12-17)

Four requests from the iPhone, settled through questions first.

**The voice sheet's list stopped 34pt above the glass.** `GlassSheet` padded
the home indicator under its content, and the voice sheet's `LazyColumn`
has its own viewport, so the list ended there and a strip of empty glass
sat under it. `GlassSheet` now takes a `foot: SheetFoot` with no default:
`Padded` (cast, save, player settings: unchanged) or `InList` (voice), where
the sheet pads nothing and the list adds `LocalSheetFoot` to its content
padding. Measured on the iPhone 16e simulator: the row under the fold runs
to the pane's edge, clipped by its corner; scrolled to the end, "Other…"
stops above the indicator. The save sheet ends in its Save button, not its
list, and the settings sheet already scrolled with its padding inside;
neither needed it.

**The cast row's names sat left on two lines.** The phone's `Person` had no
`textAlign`; one line looked centred only because the text was narrower
than its column. Centred on the phone, and the role on the TV too. The web
was already `text-center`. Seen: "Mason / Thames" centred over "Hiccup".

**A movie opens its page.** `posterPress` is now one rule for the phone and
the television (the TV's `tvPosterPress`, renamed, the phone's deleted): a
movie or a show opens its page, Continue watching and a lone episode play
at once. From the page, Play opens the watch page with the server's up next,
not the shelf's. Seen on the simulator: Movies → How to Train Your Dragon →
its page → Play → the watch page.

**Genre chips on the phone's Films tab.** A chip pager like Home's: All
(the shelves as before) then a page per genre (`genrePages`), movies and
shows together, newest first, from the libraries read whole (the tab's
shelves hold twenty of each; `FilmsViewModel.genres`). Cards now carry
`addedAt` (mapped and tested from the gateway's answer). A chip drops
Plex's leading "Phim " (`genreChipLabel`), a refresh keeps the genre or
returns to All (`pageKept`), and the bars follow the grid
(`rememberBarsVisible` takes a `LazyGridState`). Seen: English "All ·
Action · Drama · Adventure · Comedy", Vietnamese "Tất cả · Hành Động ·
Chính Kịch · Gia Đình"; a swipe lights Drama. Phone only.

799 tests, 0 failures; Android and iOS compile.

**Then: the settings sheet's chip rows stopped 16dp short of the glass.**
Reported from Hoppers, whose audio row scrolls: the column's `Space.lg`
margin was the scroll's viewport too, so the chips were cut inside the
pane on both sides. `ChipSection`'s row now bleeds past the margin to the
sheet's width (`bleed`) and pads the margin inside its scroll, so it rests
where it did and scrolls to the glass's edge. Seen on the simulator with
Hoppers: "Thuyết minh (TTS)" runs under the right edge at rest, "English"
under the left once scrolled.

## v0.3.12 (50), 2026-12-17

A movie opens its page before it plays; the phone's Films tab has genre
chips like Home; what scrolls in a sheet reaches the glass's edge; the cast
row is centred; a video that has ended no longer says it is loading.

## Sections of posters, a heading pinned under the bar (2026-12-17)

Asked for from the iPhone, with a recording of iOS's Contacts: a shelf on
the Films tab is a grid three across, two down; a shelf with more than six
shows five and a See all tile in the sixth place, which opens its page
(`shelfPreview`; a library of more than the gateway's twenty is judged by
its total), and a heading opens nothing. A library's page is a section per
genre with every film in it, so the genre's own grid
(`Route.FilmShelf(key, ShelfPart.OfGenre)`, `withGenre`) had no way in
left and is gone. The heading of the section being read stays pinned
under the top bar, following it as it slides away, and the next heading
pushes it off (`pinnedHeading`). Compose 1.11's `LazyGridScope.stickyHeader`
was read first: its offset is `max(-beforeContentPadding, …)`, the grid's
edge, under the chips. So the pin is drawn over the grid from `layoutInfo`,
on a ground from the top of the screen to its foot; the ground is
`scrollable` on the grid's state, so a drag there scrolls and a tap opens
no poster hidden under it. A render of the tab at five scroll positions
(jvm `ImageComposeScene`) found the pin and its ground gone for the 12dp
between a section's last row and the next heading; red in
`theLineBetweenASectionAndTheNextHeadingKeepsThePushedPin` first. Not run
on the simulator: a cast was playing on the kitchen speaker.

## v0.3.13 (51), 2026-12-17

The Films tab's shelves are sections of a grid, six posters and See all;
a library's page a section per genre; the heading being read pinned under
the bar and pushed off by the next; the gaps under the chips are Home's.

## Back is a swipe from anywhere (2026-12-18)

Asked for with a recording of Telegram on iOS: "telegram ko phải vuốt mép mà
vuốt từ đâu cũng đc nếu nó có thể back đc". The page followed the finger
only from a 20dp strip at the left edge (`edgeBack`).

- **`swipeBack` claims any rightward drag on a page that nothing under the
  finger took**: past the touch slop, more across than down
  (`backSwipeStart`). A leftward drag and a list's scroll are left alone.
- **A sideways row or a pager keeps its drag while it can move**, and hands
  the rest to back when it was at its start as the touch began: the page's
  `NestedScrollConnection` takes what the row could not scroll, as a pager in
  a pager does. A row scrolled back to its start mid-drag stops there.
- **It goes back past a quarter of the width, or on a flick** (400dp/s)
  whatever the distance; a flick left stays (`backSwipeCommits`).
- Measured in a jvm scene with touch events (`SwipeBackGestureTest`, eight
  cases: plain strip, short drag, leftward, list, row at its start, row
  scrolled, pager on its first page, pager past it). Without the nested
  connection the row case went red. On the iPhone 16e simulator with
  `idb ui swipe`: a movie's page dragged from mid-screen showed Films
  beneath and went back; a short drag stayed; the cast row at its start
  went back; the cast row scrolled along scrolled back and stayed.
- `tools/sim-touch.swift` reached nothing this time (no vertical scroll
  either); `idb ui swipe` did.
- **A short swipe let go showed a black strip at the left edge** while the
  page came back (a recording from the iPhone, Settings → Vietnamese voice).
  The release sprang the page back with `routes.animateTo(route)`, which
  makes the page already showing the target at once: the page under left
  the composition while the page on top was still on its way. In a jvm
  render (`SwipeBackCancelRenderTest`) that was four frames with neither
  page, then a strip from 88px down to 3px. `seekBack` seeks the
  transition down to 0 over the rest of the width's time, both pages in it
  the whole way, then snaps; the render then held the page under on every
  frame, and so did the simulator, frame by frame at 30fps.

Then, asked in the same sitting: "support swipe khi ở màn tabbar luôn, ví
dụ ở home, swipe qua phải cho đến khi reach more, swipe cái nữa thì nó sẽ
swipe qua movie". Decided with the household: the pages slide under the
finger, a tab arrives at the edge of its chips facing the one left (Home
from Films at More), History and Settings swipe as pages, no wrap at either
end (a tab keeping its chip), the pill on the bar follows, iOS and the Android phone alike, the TV
unchanged; Search and a See-all grid slide under a back swipe (still fading
on a button).

- **The tabs are one `HorizontalPager` around Home's and Films' chip
  pagers.** A chip pager with no page left in the drag's direction hands it
  to the tabs: Compose nests pagers so (`TabSwipeGestureTest`: More swiped
  goes to the next tab, a middle chip pages the chips, Missed swiped right
  stays). The tab is the page it settles on; a tab press moves the pager
  with `requestScrollToPage`, no slide, as before.
- ~~A tab swiped into sight shows its facing edge~~ (`tabEntered`), taken
  out the same evening: Films left on All, History pressed, then swiped
  back showed War (a recording from the iPhone, "thay vì giữ nguyên trạng
  thái"). A tab keeps the chip it was left on, however it is reached.
- **Every tab's chip row is composed and measured, and placed only while
  its page is on screen**, offset with it; each page reads its own top bar
  height (`TabTopBar`, `TopBarHeights`), or History would have started
  under Home's chips mid-swipe.
- **The lit pill's springs aim at the pages' position**, a fraction while
  a finger is across, so it stretches across with the swipe.
- On the iPhone 16e simulator with `idb ui swipe`: Home at More dragged
  halfway showed More and Films' All side by side with both chip rows, the
  pill between Home and Films, and let go on Films' All; Films' All swiped
  right came back to More; Films' last genre (War) swiped left reached
  History, its list under the status bar; History to Settings; Settings
  swiped left and Missed swiped right stayed; Search dragged halfway slid
  off over Home.
- **A drag nearly half way across sprang back to its tab** (a recording
  from the iPhone, Films to Home: let go at 48% it stayed, at 67% it went).
  Compose's pager settles on the next page only past half. The tabs and
  Home's and Films' chips now take a quarter (`swipeFling`, the back
  swipe's `COMMIT_FRACTION`); a flick still decides on its own. Red first in
  `TabSwipeGestureTest`: a slow third of the width stayed on its tab and on
  its chip; a sixth still stays. On the simulator a slow 35% went from
  Films to Home and from Missed to All, and 15% stayed.
- **Then: "vuốt giữa các chips khó hơn vuốt single page"**, the back swipe
  being the single page. Measured first, in a jvm scene, the least drag
  that went on for each at six speeds: identical (7% in 64ms, 15% in 150ms,
  about 25% slow), nested or not; on the simulator Home's chips were no
  harder than History. No cause found the household's phone could show and
  these could not. Asked, the household chose chips and tabs easier than a
  back swipe: `swipeFling` is now our own `TargetedFlingBehavior`, landing
  where `pageAfterSwipe` says (a sixth of the width, or a 250dp/s flick; a
  flick back against a long drag returns), from the page the pager last
  rested on, since a drag handed on from a chip pager moves the tabs with
  no scroll of their own. A flick past a chip pager's last page returns its
  velocity, so the tabs take it. Red first: a fifth slowly and a 300dp/s
  flick of a tenth stayed; a tenth slowly still stays. On the simulator a
  slow 80pt went from All to Gaming and 30pt stayed; `idb ui swipe`'s
  flicks went or stayed alike for chips and the back swipe, so speed is
  judged by the jvm scene.

## No back arrow on a page (2026-12-18)

"giờ xoá toàn bộ top navigation (có < button) và chỉnh padding nhá, tao muốn
tắt hết", against a screenshot of the server address page. With a swipe right
from anywhere going back, the arrow was a second way to do one thing, and it
cost every page a 52dp band under the status bar. `DetailBack` and its
chevron are gone, from the twelve pages that drew it, `DetailScaffold`'s
three and the server address form; `detailTopChrome` is now
`arrowlessTopPadding` on the phone (the TV keeps its band, where the arrow
was never drawn). The pages' `onBack` parameters that only fed the arrow went
with it, so no callback is wired with nothing drawn; Home, History and
Playlists keep theirs, which still say whether they are a page or a tab.
Kept: the player's arrow over a video that will not play (the watch layer is
not swiped back), Search's and a See-all grid's X, and the two forms (server
address, Plex) centred as they were, a look given deliberately for a fresh
install. On the simulator: Profile, Playlists, Language, Subscriptions, News
and Charts have their title under the status bar, the channel's header and a
film's backdrop start at the top.

## No overscroll on iOS (2026-12-18)

"tắt dùm tao toàn bộ overscroll của app trên ios", with three recordings: the
Home feed and the watch page stretched and sprang back when pulled past their
top. Compose's iOS overscroll is that rubber band on every scrollable, list,
row and pager. `MainViewController` provides `LocalOverscrollFactory` as null
around `App`, so no scrollable in the app has one; iOS only, Android keeps its
stretch, as asked. Pull to refresh is a nested scroll and is untouched. On the
simulator, recorded: a pull down at the top of Home's All leaves the first
card where it was, and the refresh spinner still comes.

## The hidden page under upright fullscreen took the touches (2026-12-18)

Reported with a recording: pulled into upright fullscreen, a drag up on the
black did not bring the page back, a stray tap did something "from below",
and the time readout and seek bar would not drag. Already in v0.3.13: the
main build on the simulator did the same.

Two faults. The page under the picture is kept composed in upright
fullscreen so the drag back has nothing to build, at alpha 0, with
`requiredHeight` of its old height in a column with no room left, so it was
centred over the bottom of the screen. Alpha 0 is still hit-tested: its
lists took the drag up before `fullscreenDrag` on the screen's root, its
buttons took taps, and it lay over the seek bar. It is now placed a screen's
height down (`offset`), where no finger reaches. And `fullscreenDrag` read
the direction from the slop's overshoot, which can be exactly 0, and then a
drag up was taken for one down and did nothing; seen in the simulator's log
(`first=0.0`). The direction is now where the finger is against where it
came down. `FullscreenDragGestureTest`: a drag up meeting the slop exactly
went red on the old code. On the simulator: a drag up from the black and one
from the time readout bring the page back, the seek bar dragged 26:41 to
1:43:25.

## The tabs stood between Home and Films (2026-12-19)

Reported with a recording: swiping between Home (on More) and Films (on All)
now and then left the tabs standing a third of the way across. Reproduced on
the simulator (Home's More, a swipe to Films, another back 0.25 s later) and
read in a log of every fling: the first fling was still settling on Films
when the finger came down again; the tabs took the touch at once, as a pager
that is moving does, gave it up to Films' chip pager and flung at velocity 0
toward Films while the chip pager's drag carried them toward Home; that fling
ran its 62 px and ended at 0.38; and when the finger lifted, the chip
pager's leftover went unasked, since Compose skips a post-fling for a pager
it thinks is flinging. The log showed a second fault under it: a chip pager
consumes its fling's leftover, so the tabs were always told 0, however hard
the flick that reached them.

`swipeFling` became `SwipePaging`: a `fingers` modifier on the pager watches
the finger in the Initial pass and consumes nothing; a fling asked for while
it is down holds still, and one after it uses the velocity the finger lifted
with when the drag moved this pager from where it rested (a chip pager that
paged its own chips leaves the tabs alone). `TabSettleGestureTest`: a swipe
back at six moments of the settle lands on Home and at rest (the old fling
stopped at 0.3846 from the eighth frame on), and a short fast flick handed
on by a chip pager carries the tabs.

## Four genre chips on Films (2026-12-19)

The phone's Films tab had a chip for every genre the library holds: fourteen
for eleven films, most of them a page of one. By the household's word it now
has All and the four biggest genres (`genrePages`, `GENRE_CHIPS`), movies and
shows counted together. A tie for a place goes to the genre whose newest film
was added last, not to the alphabet: on the household's library the fourth
chip is Thriller (Gây Cấn), from the film added last of the eleven genres with
one film each, where the alphabet would have picked War. The other genres keep
their sections on the library's page and their films stay on All and in
Search; a refresh that drops the genre being read returns to All (`pageKept`).
The gateway's own `topGenres` (four, at least three films each, for the TV and
the web) is unchanged. Measured: `FilmGenresTest` red first (six chips in
alphabetical ties), then green; 844 tests, 0 failures; the iPhone 16e
simulator shows All, Action, Drama, Adventure, Thriller, the row scrolled to
its end.

## v0.3.14 (52), 2026-12-19

Back is a swipe right from anywhere on a page, and no page draws a back
arrow on the phone; the tabs page on from the chips and never stop between
two; no overscroll on iOS; the page hidden under upright fullscreen no
longer takes the touches; Films has four genre chips.

## Forward is a swipe left (2026-12-19)

Asked with a recording: Settings, Subscriptions, a swipe back, and then
Subscriptions had to be tapped again. Slack opens the page just gone back
from on a swipe left. Now every back (the swipe, Android's back, the X of
Search and of See all) keeps the page it left in `BackStack.ahead`, without
the video it was opened over (forward never brings a video back up), and a
leftward drag nothing else takes, or the rest of a pager's at its last page,
opens them again in turn, the page following the finger with back's quarter
and flick (`swipePages`, one modifier for both sides; `pageSwipeStart`,
`swipeCommits`). The way forward belongs to the tab it was left on
(`aheadOn`) and is forgotten by opening a page or taking another tab
(`leftFor`), as a browser's is. So on Home, Films and History a leftward
drag still pages the chips and tabs; on Settings and on every pushed page
it is forward.

A page is now kept per visit: `Place.visit` numbers each time on a page,
and the page is drawn in a `SaveableStateHolder` under `pageKey`, so back
and forward open it where it was read to (before this, back to a page under
also opened it at its top). A key is dropped with the place it belonged to.
`CollapsingTabPager`'s fold is `rememberSaveable`, and not clamped before
its header is measured, or a kept fold was thrown away on the first frame.
The television's pages are not kept (`KeptPage` with no key).

Measured: `BackStackTest` (forward in turn, without the video, forgotten
on a new page and on another tab), `SwipeBackTest` and
`SwipeBackGestureTest` (a leftward drag on a plain part, a pager at its
last page handing its drag on, a pager with a page ahead keeping it); 852
tests, 0 failures. On the iPhone 16e simulator: Settings → Subscriptions,
back, left: Subscriptions again; Settings → Playlists → Saved, back twice,
left twice: Playlists then Saved, a third left nothing; back to Settings,
right to History and left to Settings again: a further left stays on
Settings. A channel's playlist scrolled to its fourth row, back to the
channel (still on its Playlists tab) and left: the playlist at the same
row, within 4 points.

## Upright fullscreen is left by a drag down that follows the finger (2026-12-19)

Asked for with a recording of Safari's own player: dragged down, the picture
follows the finger, the controls go at once, the page fades in behind it, and
let go the picture flies back into its place on the page. Ours left on a
swipe of 64dp with nothing moving under the finger, then played the pull
backwards.

- **A drag down now carries the picture off** (`FullscreenPull.startLeaving`):
  the page is laid out in its place, unseen, the picture over it (`zIndex`,
  the page being the later sibling) at the middle plus the finger's travel
  (`pictureY`), and the page shows through as it goes (`pageShown`, whole once
  the picture is as far below the middle as its place is above it,
  `leaveReveal`). The reflection fades out with it, where it would shade the
  page.
- **Let go** (`leaveCommits`): 64dp below the middle, or a downward flick over
  1000dp/s, flies the picture home as the page comes in whole (`letGo`, one
  spring over both); anything shorter, or a flick back up, returns it to the
  middle and to fullscreen. The drag up is unchanged.
- `fullscreenDrag` is one path now: `onStart(up)`, `onDrag`, `onEnd(velocity)`.
- Tests: 10 in `FullscreenLeaveTest`, and the gesture test asserts the drag
  down follows the finger past the slop with a downward velocity. 862 tests.
- Measured on the iPhone 16e simulator from screen recordings: a 280pt drag
  over 2 s shows the picture moving with the finger and the page fading in
  over the frames, then the picture at its place within about 200 ms of
  letting go; a 40pt drag returns to upright fullscreen. Not yet tried on a
  phone.

## The turn into sideways fullscreen, and the fill settling, on iOS (2026-12-19)

Reported with a recording from the iPhone: the turn into landscape was not
smooth, and in landscape the pinch to fill jumped where Android's settles.

- **The turn.** Read frame by frame: the picture squashed to a strip, then
  showed twice, stretched and turning. Compose Multiplatform 1.11 lays the
  screen out again at each size through a rotation, unless a UIKit view is
  on screen: then it crossfades a snapshot of the old screen into the new
  one (`animateCrossFadeSizeTransition` against `animateSizeTransition`,
  chosen by `hasInteropViews`, read from the klib), and VLC's view is always
  there. What it snapshotted was our fault: the sideways layout was drawn the
  moment the zoom button asked for it, in a window still upright, and that
  frame was the old screen of the crossfade. Now the screen draws the layout
  of the way the window is (`turningLayout`): the page until the window is
  wide, the sideways player until it is upright again; a turn refused is
  waited out for a second. Measured on the simulator from recordings at 20
  fps: the page turns and fades into the sideways player in about 250 ms,
  and back, with no squashed frame. The crossfade itself is Compose's and
  stays.
- **Tried and dropped:** taking VLC's view out of the window for the turn,
  so Compose would lay out every size. Two frames for the view to leave,
  then the turn: a black picture for about 600 ms, worse than the crossfade.
- **The fill.** iOS cropped with VLC's `videoCropGeometry`, which is on or
  off. The engine now scales its surface to cover the box, by the fraction
  the pinch settles through (`setFill(fill: Double)`), the box clipping it,
  as Android's `PictureFrame` does; VLC's crop stays only for before the
  video's size is known. The surface is placed by bounds and centre, since a
  frame is undefined under a transform, and the fraction reaches the surface
  every frame outside composition. Checked on the simulator with the fill
  forced on in a throwaway build: the picture covers the width, cut evenly
  top and bottom; the miniplayer's round picture still covers its circle.
  The pinch itself needs two fingers, so its settling has not been seen on
  the simulator.
- Tests: 4 in `TurningLayoutTest`. 866 tests. Android draws by the same
  `turningLayout` and was not tried on a device.

## The television played no video that was not downloaded (2026-12-19)

Reported with a phone's film of the Chromecast: a new video opened to a
spinner that never ended. The TV's log said `libvlc demux: Failed to create
demuxer 0x0 Unknown` 641 times in a few minutes, and the gateway logged the
stream asked for four times a second: the player's recovery reopening it.

- The Android TV emulator played the same video. It is arm64; the
  Chromecast's userspace is 32-bit only (`armeabi-v7a,armeabi`), so the APK
  runs its armeabi-v7a libVLC there.
- A diagnostic build with `-vv` on the TV showed the master and media
  playlists fetched fine, then every segment asked with
  `Range: bytes=16054549406979982034-16054549410717972432` for `0-722`:
  the low 32 bits right, the high 32 bits garbage (a 64-bit format given
  a 32-bit value). Ingest answered 416, and VLC found no stream.
- The server's media playlists had been byte ranges of one URL since
  August (`EXT-X-BYTERANGE`). The TV played through ExoPlayer until the
  switch to VLC, which is when this began.
- Proven before the server changed: a proxy on the Mac rewrote the
  playlists to name each range in its URL and a diagnostic build sent HLS
  through it; the TV played at 1080p, its position moving, no failure.
- Fixed in the server (v0.1.38): `video-1080?bytes=2154-558339`, answered
  200, whole; a Range header is still read. Measured after the restart on
  the Chromecast with the released v0.3.14: a video from Missed plays, its
  position 15 s, then 21 s, no demuxer failure. Desktop VLC plays the new
  playlists too.

## Thumbnails on the television were blurry (2026-12-19)

Reported from the Chromecast. Measured on the Android TV emulator
(1920x1080, density 320), the same crop of a card magnified:

- The library's thumbnails are 1280x720, so the blur was the app's. A
  throwaway build decoding at the original size was sharp where 0.3.14 was
  soft, on the same card. Coil reads a picture's size from its first layout
  and keeps it: a card first laid out on a shelf the remote was not on
  (264dp, 528 px) kept that decode when its shelf became the large one
  (360dp) and bloomed (x1.08), stretched to about 780 px.
- Fixed by decoding every TV picture at the widest it is drawn
  (`thumbnailDecodeWidth`, a poster at the large poster's), once, rather
  than again at each size: a shelf would be decoded again on every move up
  or down, on the Chromecast's CPU.
- Rows from YouTube rather than the library (the charts, search, a
  channel's page) carry `hqdefault`, 480x360 with a 480x270 picture inside:
  blurry at any decode size. The TV asks for `hq720` (1280x720; present for
  the three chart videos tried, a 404 for a 2005 video) and falls back to
  the URL it came as on an error (`sharperYouTubeThumbnail`). Measured on
  the chart shelf: the picture's lettering is readable where it was a smear.
- The phone's cards are untouched; YouTube's rows there are `hqdefault` too.

## v0.3.15 (53), 2026-12-19

A swipe left opens again the page just gone back from, as in Slack;
upright fullscreen is left by a drag down that follows the finger; the
turn into sideways fullscreen and the fill are smooth on iOS; the
television's thumbnails are sharp; the watch page shows a video's whole
title. With server v0.1.38, the television plays videos not downloaded
again.

## A drag from a disc on iOS 26 (2026-12-19)

Reported from the iPhone on v0.3.15: upright fullscreen could not be left
by a swipe up. Measured on the simulator: a swipe from the picture beside
the discs left it, one from the pause disc did nothing, and the same held
for a swipe down. On iOS 26 the discs were SwiftUI `Button`s in
`PlayerGlass`, above the whole Compose view, so a touch that began on one
never reached Compose's drag; the middle of the picture, where a thumb
goes, is the pause disc.

The panes now take no touch (`allowsHitTesting(false)`). The Compose
control laid out under each one, which Android presses, is pressed on iOS
too, and its pane says so (`NativeGlassPane.pressed`, through
`LocalPressHost`) for the platform's bloom. Only a control with a system
menu keeps its clear UIKit button, which opens the menu. Measured on the
simulator after: pause and play from the disc, the gear's sheet, and a
swipe up or down from the pause disc in upright fullscreen.


## One drag from upright fullscreen goes both ways (2026-12-19)

Reported from the iPhone with a recording: dragged up, the picture stopped
at the middle and the page never came. The finger had gone down first, and
the drag's way was chosen by its first move: down carried the picture off
with the page in place, and that mode held the picture at or below the
middle for the rest of the drag. `FullscreenPull.dragBy` now reads where
the finger has carried the picture from the middle, either way and back
across it in one drag; the two modes meet at the middle with none of the
page showing, so the switch shows nothing. `fullscreenDrag` no longer says
which way it started.

## v0.3.16 (54), 2026-12-19

Upright fullscreen is left by a swipe up from anywhere on the picture,
the pause disc included, on iOS 26; one drag from it may go down and then
back up past the middle, and the page follows.

## The search agent answers from what it found, and remembers (unreleased, 2026-12-20)

Agent search v2 (server: docs/agent-search-v2-plan.md, reviewed before it
was built). The answer is written by the model after it has seen the real
results, streamed in pieces (`AgentEvent.AnswerPiece`), and points at the
cards it chose as ①②③ (`answerParts`): a tap opens that card, and the
cards wear the same numbers. The grey quick line stands only until the
answer starts. The conversation is the gateway's, per profile
(`GET /api/agent/conversation`): opening the overlay draws it, after the app
was closed or on another phone; the 30-minute reset and the history the app
sent with each question are gone.

- A passage found in a video's captions opens the video at the second it
  is said: `StartAt` (Resume, Beginning, At) replaces `startAtBeginning`,
  decided in one pure function, `openingSecond`.
- A channel suggested for a topic is a card (`AgentCard.OfChannel`) that
  opens the channel's page.
- Thinking measured on four questions: no better answers, up to twice as
  slow (bolero 8.2 s off, 16.3 s on). Left off.
- Measured on the simulator: the streamed answer with its numbers, and the
  conversation back after a relaunch. IPA agent11.

## The remote's microphone opens the search agent (2026-12-20)

Asked for: the Chromecast's microphone button opens the agent, and the answer
is read in the narration voice chosen in the app.

- **The button is the assistant's, never the app's.** Logged on the
  household's Chromecast with Mytube in front: every press started Google's
  assistant (`katniss`), which ended in 60 ms with `AccountIdMissing`; no key
  reached the app (`getevent` silent), and declaring `SEARCH` and
  `MEDIA_PLAY_FROM_SEARCH` delivered nothing. YouTube's TV app declares only
  the second; Plex and Netflix nothing.
- **So Mytube is the assistant**, by the household's choice (`cmd role
  add-role-holder android.app.role.ASSISTANT com.mytube.app`, kept across
  installs, set again by `tools/tv-install.sh`). The session starts the
  activity with `com.mytube.app.LISTEN` and hides. Measured: an `AudioRecord`
  at 16 kHz (`VOICE_RECOGNITION`) then reads the remote through the remote
  submix, the room at 100-600, a voice at 1,200-3,400, the first 200 ms the
  input switching (peaks of 32,767). The system's recogniser stays Google's.
- **Google's recogniser is not used**: it fails with the assistant. The
  gateway's `/api/agent/hear` hands the wav to the R1's speech-to-text
  (ChunkFormer); a test sentence came back word for word in 0.26 s.
- **`SpeechEnd` decides the question is over**: 1.2 s quiet after the last
  voice, 6 s with no voice, 12 s at most. A voice is two loud slices running:
  two recordings of 1.2 s with no words had stopped a pause after a lone click.
- **The answer is said once, only for a spoken question** (`says`,
  `spokenAnswer`: the words without ①② or markdown), through `/api/tts` in
  this device's voice and the clip player; closing the overlay stops it.
  Measured: about 2.6 s of synthesis per answer.
- **A press that starts the app waits for the server and the profile**: the
  first answer of a cold start was handed to the agent of the empty profile
  while the screen showed the new one.
- **The cards keep their size and the words give way**: a four-line answer
  pushed the cards' titles off the bottom of the screen.
- Search on the rail opens the same overlay; Type instead opens the old
  keyboard search, which would otherwise have no way in.

## Every question at the remote was "not heard" (2026-12-20)

Reported: the TV overlay said "Chưa nghe rõ. Bấm nút micro rồi nói lại
nhé." nearly every time. The gateway's log had the signature: most failed
recordings were exactly 44,844 bytes with no words, 1.4 s after the 400 ms
skipped at the start, so 1.8 s in all.

Measured on the Chromecast, slice by slice (100 ms, loudest sample, largest
step between neighbouring samples) on a press nobody spoke into:

| ms | 100 | 200 | 300 | 400 | 500 | 600 | 700 |
|---|---|---|---|---|---|---|---|
| loudest | 32,767 | 18,543 | 10,320 | 5,744 | 3,197 | 1,780 | 991 |
| step | 19,451 | 7 | 4 | 3 | 2 | 1 | 1 |

The input opens at full scale and drifts back, 0.557 of itself each 100 ms.
`SpeechEnd` judged a voice by the loudest sample over 1,000, two slices
running, so 500 and 600 ms were "a voice", and 1.2 s of quiet after them
ended the recording at 1,800 ms: before anyone who waits a moment has
spoken. The same trace showed the other half: a real question at the remote
peaked at only 500-1,300, so a soft one never counted at all and ended as
silence after 6 s, sent nowhere.

The step between samples separates them cleanly: a voice 110-1,200, the
quiet room 7-65, the drift under 8. `SpeechEnd.heard` now takes the slice's
samples and keeps its own clock; `loudness` is the largest step, a voice 90
or more. The remote's own audio joins 300-500 ms in (a step of 3,989-6,573,
once followed by a slice of 817), so the first 600 ms are skipped, not
400. Regression tests feed PCM shaped like the measurement (the drift, the
remote joining, a voice peaking at 700) and went red on the old measure at
1,800 and 1,700 ms. On the TV after the fix: 6 of 6 real questions made out,
then 4 of 4 with the chimes.

### Said sooner, with a chime each way

- **The answer is said a sentence at a time** (`spokenSentences`), the next
  made while one plays. Measured at the gateway: 0.4 s to make a short
  sentence, 1.7-2.1 s for a first sentence of ~95 letters, 2.9 s for a
  whole answer, so a first sentence over 60 letters is cut at its first
  comma (2.13 s to 0.56 s for the weather's). Making is about four times
  faster than playing, so the rest never waits.
- **A rising chime as listening starts, a falling one as it ends**
  (`earcon`, two 80 ms notes, faded). The recording starts once the rising
  chime has played, so it is never in the question.
- From the press to the recording: 0.5 s with the app open, 2.1 s from
  cold (0.54 s to the first frame, the rest reading the server and the
  profile); the chime says when to speak, so nothing is lost.
- What is left between a question's end and its first word: the agent
  itself, 3.0 s for the weather (its tool took 26 ms).

### Said as it is written, cut as the R1 cuts (2026-12-20, later the same day)

Reported: the answer still began slowly, and the overlay showed "…" where
it ran out of lines. Asked for: cut it the way the R1 speaker does.

- **The pieces are the R1's** (xiaozhi-server `_get_segment_text`, 80
  letters), cut from the answer while it is still streaming
  (`SpeechCutter`, fed `spokenWords` of the exchange on every piece, closed
  with the answer): the first at the earliest sentence end, after it as many
  whole sentences as fit in 80 letters, a longer sentence at its last comma
  or space inside them. ~~A long first sentence is cut at its first comma~~,
  written above an hour earlier: the R1 had tried exactly that and dropped it,
  a sentence cut at a comma being said in two breaths, so this follows the R1.
  A dot after a digit with nothing yet after it waits (it may be 3.5), the
  last dot of "..." is the end.
- `says` is one flow per spoken answer; `App` makes each piece while the one
  before it plays (a channel of one) and stops at a new question or a
  closed overlay.
- **The whole answer is shown**: it was three lines and an ellipsis so the
  cards kept their place; it now shrinks from 24sp to 16sp to fit what the
  cards leave it (`TextAutoSize.StepBased`), the question two lines.
- ~~**The whole answer is shown**, shrinking from 24sp to 16sp~~: on the
  Chromecast the cards left it one line, so it still ended in "…". **The
  answer is one line that travels** when it is longer than the screen
  (`basicMarquee`, 120dp/s, a 1.5 s pause before and between runs), as the
  phone's miniplayer title does, by the household's word.
- The gateway now says the agent's answer before a watched video's
  narration (server `tts_gate.go`): the paused video's pass, still polled,
  had kept the TTS engine in turn with it.


### An answer with nothing under it is shown whole (2026-12-20)

The travelling line is for an answer over cards. An answer with none (the
weather, a light at home) has the screen to itself and was still one line
running past: it is now shown whole, every line (`answerTravels`). Home
Assistant acts at once on the gateway's side ("tắt đèn" turns it off, no
"nhé?"), and names a device as people call it.

### The answer is read on, not stopped and started (2026-12-20)

Heard on the TV: the voice broke off mid-answer, and rested long at commas.
Measured:

| | before | after |
|---|---|---|
| a piece's lead / tail silence (VieNeu keeps 180 ms each) | 180 / 180 ms | 40 / 120 ms |
| a comma's breath inside a piece | 330-690 ms | 220 ms at most |
| "…như Thỏ Ơi Full \| Giam Sóng Gió, …" | two clips, a title broken | cut at the comma |

A sentence longer than 80 letters was cut at its last space when no comma
fell inside the 80: a title said in two breaths with a clip's gap between.
`SpeechCutter` now cuts a long sentence only at a comma, says it whole when
it has none, and cuts at a space only after 200 letters with no mark.
`tightPauses` shortens the silences of each piece before it plays.

### The answer laughs and sighs, as the R1 does (2026-12-20)

The gateway's answer is a cheerful friend's, and in Vietnamese may carry
one sound cue VieNeu v3 makes: `[cười]`, `[thở dài]`, `[hắng giọng]`
(measured: "[thở dài] Tối nay có mưa nhẹ đó bạn." is 0.68 s longer, the sigh
peaking near 4800, well above `tightPauses`' quiet level, so it is kept).
`answerParts` gives a cue as `AnswerPart.Cue`: the TV's voice says it
(`spokenWords`), no screen shows it, and a bracketed word the voice cannot
make is dropped from both. A half cue still arriving is held back, as half a
card pointer is.

## v0.3.17 (55), 2026-12-20

Search is an agent, on the phone and the television (server v0.1.39). On the
TV the remote's microphone opens it listening, with a chime each way; the
answer is said in the narration voice as it is written, cut as the R1 cuts,
its pauses short, laughing or sighing where it fits; it is one travelling
line over cards and whole without them. The house is reached through the
gateway's Home Assistant plugin, which acts at once.

## The agent's conversation rests on its end (2026-12-20)

Reported on the iPhone with the keyboard up: the newest answer's cards went
on under the chips and the field, their titles hidden, as it streamed and
again when the overlay was opened (the conversation arrives a moment after
it opens); and the streaming "lags". The list followed the newest
exchange's *top* with `animateScrollToItem`, restarted by a
`LaunchedEffect` keyed on the answer for every piece that arrived, so a
tall answer could never show its end and each piece cancelled the last
animation. The list is now laid out from the bottom (`reverseLayout`,
newest first): an answer grows upward with no scrolling, the end is in
sight when opened and when the keyboard rises, and a new question is a
`scrollToItem(0)` once. `contentTop` (a tap on the empty frost closes) reads
sizes, not offsets, so it holds whichever way the list runs. At the
household's word the microphone beside the field is gone, and the X sits
there instead of over the conversation's top; speaking stays on the search
button held.

Measured: `AgentConversationEndTest` (jvm render, 390x844 at 3x) went red
on the old layout for the newest card under the field when opened and
while streaming, and the X over the top; green after, with a tap on the
frost and a 600 px pull still closing it. On the iPhone 16e simulator with
the keyboard up: an answer with cards shows its titles and view counts
above the chips, opened again and while streaming. 944 jvm tests, Android
and iOS compile.

## The agent asked about the video being watched (2026-12-20)

Asked for through a grilling session and built the same night, on
`feat/video-agent` (app) and `feat/video-agent` (server, from
`feat/web-agent-settings`). Phone only; the TV and the web are a later round.
Only while Settings → Search agent is on.

- **A panel under the picture, never over it.** The Ask pill in the actions
  row opens it; the video plays on above. The keyboard pushes the panel up
  between the picture and the keys. Sideways, the picture keeps 60% of the
  screen and the panel the rest (`AGENT_SIDE_PICTURE`; built, not yet seen on
  a phone). Upright fullscreen is left for the page the panel stands on.
- **One conversation per profile and video**, kept by the gateway
  (`agentThread`), with every tool the search agent has plus `read_video`
  (the captions, from a time to a time, up to the playhead unless asked past
  it) and `video_comments`.
- **Spoilers**: the transcript the model reads carries a "they are here"
  line at the playhead; a moment after it is given its time and how it feels,
  never what happens. "Tell me the whole story" is a chip.
- **Times are links.** The gateway writes `⟦@s⟧` for a time inside the video
  (`timesFor`); the app draws it as `▶ 12:34` (`AnswerPart.Moment`), and each
  moment once more as a row with its storyboard still under the answer
  (`answerMoments`). The one moment an answer asks for (`seekSeconds` on
  `done`) is sought at once, and a chip goes back to where the video was.
  Measured on the simulator: the row sought to 1:03:07 and Back to 0:04
  returned. The chip did not show at first: the lambda that records the way
  back was remembered before the video id arrived and wrote into the state of
  no video (`remember(videoId)`).
- **Chapters**: the description's own when it has three or more from 0:00,
  else written by the model on the first open of a video of 15 minutes or
  more with captions, kept per language for the household, with one or two
  questions for the chips. A row of stills under the description, the one
  playing lit, a tap seeks; a break in the seek line at each start
  (`chapterMarks`), the name under the scrubbed time. The first still is
  taken three seconds in: a video's first frame is black.
- **Held, the Ask pill listens**, the video paused while it does and played
  again once the question is asked.

The overlay's render test (`AgentConversationEndTest`, from the same day)
closed its scenes with a snapshot change unsent. Compose's global snapshot
manager then read the closed overlay's transition, and the
`IndexOutOfBoundsException` in `Transition.calculateTotalDurationNanos`
surfaced as "uncaught exceptions before the test started" in the next
coroutine test, about one full verification run in two (only with the
Android and iOS compiles beside it). Sending the changes before `close()`:
four runs clean in a row. Running the tests on the AWT thread did not help.

The next morning, three faults from the household's phone:

- **The panel stayed whole while the page was dragged to the miniplayer.**
  It is drawn beside the page, outside the page's fade, so it now takes
  the same fade (`pageFade`, one function for both), and the keyboard,
  which cannot fade, goes as the drag begins. On the simulator, the chips'
  bright pixels mid-drag went from 6932 (as at rest) to 0.
- **Every moment row read the same sentence.** "Đoạn bàn về Crillion ở
  [0:36], đoạn kể về giải thưởng ở [5:17] và đoạn phỏng vấn Witcher 4 ở
  [47:36]" put that whole sentence under three pictures. A row now reads
  the phrase that names its moment, back to the last comma or full stop,
  the words after it too when that is under three words, without the
  "ở"/"at" left pointing at the time taken out.
- **"Kể hết luôn" was refused** (server, same branch): the answer was told
  to hold back what lies past the playhead "unless they ask for the whole
  video", and refused two times in three. `read_video` now takes `whole`,
  and a call with it gives the answer a rule to tell all of it instead. Five
  in five told the ending; "Tóm tắt tới đây" still stops at the playhead.

Then three more from the phone:

- **A moment row read "00 Chín quốc gia…"**: the colon inside "0:00" was
  taken for the end of a phrase. A colon, comma or point before a digit no
  longer ends one, a time written out before its button is dropped, and a
  moment named after its time ("rồi [1:02] Manhattan Project") takes the
  words after it. The gateway is told to write a time once, in its bracket.
- **A long answer rested on its row of moments**, the summary itself gone
  up out of sight. Over a video, a finished answer longer than the panel
  now rests once on its beginning (`VideoAnswerStartTest`, which went red
  with the question 300 px above the list); the search overlay, whose
  cards are what is looked for, still rests on its end.
- **A moment tapped on a paused video only sought.** A moment, a chapter or
  the chip back now plays from there (`playFrom`); on a speaker the seek and
  the resume go in one command, since two are not kept in order. On the
  simulator: paused at 7:31, ▶ 6:02 tapped, the picture moving two seconds
  later.

The chip back ("Về 8:45") is gone, at the household's word: a moment is
tapped to go there, and the seek bar is the way anywhere else.

**An answer being written scrolled what was read away** ("nó scroll xuống
hẳn thay vì giữ nguyên offset", with Claude's app as the reference). The
conversation was laid out from the bottom, so every piece of an answer
pushed the question up and out of sight. It is now laid out from the top:
a question sent goes to the top, the list's height of room under it, and
the answer grows down with nothing scrolled; its last twelve characters
fade in as the shown part chases what has come (`revealedAfterFrame`).
`AgentConversationEndTest` went red with the question at 1884 px of 2532
and held still to the pixel after; on the simulator the question stayed
put through a whole summary, its tail fading in. Search and the panel
over a video share it. The cards of a long answer are now under the
field until scrolled to, as in Claude's app.

**The television asks about the video it plays** (decided 2026-12-21): the
remote's microphone pressed while a video plays opens the same overlay,
asking with that video (`AgentAbout.Video`, so the gateway gives it the
video's tools as well as search); the video pauses while it listens and
speaks and plays on as Back closes it. The video's own questions are a row
under the microphone; the moments an answer names lead the row of cards,
each the storyboard's still with its time (`tvAgentRow`), and OK goes
there, plays and closes the overlay. Answered, the question moves up into
the top line, or the chips' row left the answer no room over the cards
(measured on the Android TV emulator: one clipped line). The chips and the
cards run to the screen's edges (`bleed`). An answer shown whole is written
in as on the phone; a travelling one is not, a line changed every frame
would start its travel again.

**The overlay went missing from the TV's home** ("lâu lâu nó ko hiện dù nó
vẫn hoạt động", random to the household). Measured on the Chromecast with a
loop (`KEYCODE_ASSIST` is the remote's microphone through the assistant;
the screen sampled for the red listening disc): pressed with the app open it
showed 4 of 4; from the TV's home or from another app it never did, 8 of 8,
while the system's microphone light said it was listening. The events log
had the answer: the press created a second `MainActivity` (a new token)
beside the stopped one. `startAssistantActivity` starts the activity in the
assistant's own kind of task, where singleTask finds no Mytube. Two
activities each collected the one `RemoteMicrophone` channel; when the
stopped one took the press it listened and spoke unseen. The session now
starts the activity as any app does: home 3/3, another app 3/3, killed in
the background 3/3, force-stopped 3/3 (a black first second, then the
disc), open 3/3, and one `MainActivity` in the task. `ManifestGuardTest`
fails on `startAssistantActivity` (red on the old code).

**The television sounds as the R1 does** (asked 2026-12-21): the speaker's
own files, not a synthesised chime: its start sound as listening begins
(the server's trimmed `start_of_request_short.wav`, 0.97 s, since listening
waits for it to end), its thinking sound (`loading.mp3`, 14 s) looped from
the moment a recording holds something until the answer's first piece is
said, and its end sound (`end_of_request.wav`) only when nothing was heard
or the gateway made nothing of it, so nothing is looked for: by the
household's word, a question heard goes straight to thinking. One
`ClipPlayer` plays them all and the answer (`AssistantCues`), so each ends
the one before it, and the loop stops only itself, never a listening
chime. Measured on the Chromecast (`dumpsys audio`): the start sound, the
loop 57 ms after it and still playing past its 14 s wrap, stopped by Back;
with nothing said, start, then the end sound 7.3 s later, and no loop, in
four presses of four. A question heard has not been measured there: no
voice reaches the remote's microphone from adb.

**The R1's sounds cost the first word, a cast held the TV's videos**
(reported 2026-12-21, three faults at once, measured on the Chromecast).

- *The first word was lost.* The gateway's log of what it heard: with last
  night's short chime every question whole ("tắt giùm đèn chỗ rửa chén"),
  with the R1's 0.97 s start sound many cut ("nhạc sơn tùng m tp", "trẻ nào
  hay", "có gì"). The recording began only once the sound had ended:
  1.16 s after the press by `dumpsys audio`, and then the remote joins
  300-500 ms late and the first 600 ms are the input switching. The sound
  and the recording now start together (0.075 s apart); nothing in the
  sound's first second is taken for a voice (`START_SOUND_MILLIS`), since
  the remote may hear it, red first: the sound alone ended a recording at
  2.2 s as a question.
- *The thinking sound now and then never played.* A question asked while
  the last answer was still being said: that piece, cut off by the start
  sound, never ended, and when the new answer began its cancellation stopped
  the player, by then playing the thinking loop. A piece cancelled stops the
  player only while it is still what it plays (`AssistantCues.say`, red
  first).
- *A video opened from the overlay or Home stayed paused at 0:00.* A song
  the profile's phone had playing on the R1 made the TV, which casts
  nothing, yield every video to the speaker (`autoPlay` false,
  `playsElsewhere`); Play pressed played it. `yieldsToSpeaker` is false on a
  television. Measured with the R1's session still running: Home's video
  and a card opened mid-question both playing.
- *The thinking sound looped over the video a card opened.* Opening a card
  closed the overlay without stopping its listening; the recording ended
  after, and its thinking sound played on (43 s in the log). The overlay
  closed any way now stops listening.

**The quick line read its sound cues aloud on screen** (reported 2026-12-21,
a TV photo: "[cười] Mình tìm lại nhạc Sơn Tùng M-TP cho bạn nha!"). The
answer has hidden its cues since they began, but the quick line the gateway
sends before it (`reply`) was shown as it came, on the TV's top line, the
phone's grey line (the search overlay and the video's panel alike) and the
web's spinner line. It keeps its cues, for the voice that may say it when
the answer has no words; every place that shows it reads `withoutCues`,
red first on the user's line.

**The controls never came after a moment played on the TV** (reported
2026-12-21: "phần nào gay cấn nhất", the moment's card pressed, the video
played from there, and no key brought the controls up). Measured on the
Chromecast: after OK on the card, up and down showed nothing; uiautomator
put focus on an invisible node, and the next OK reached Switch Access,
which opened its setup screen (it is on on this TV, and has opened it
before). The player's surface asks for focus only when its controls,
panel or entry change, and closing the overlay changes none of them: the
card that held focus left the composition and nothing took it. The player
now knows it is `covered` (the overlay open) and asks for focus again
when it is not. `TvPlayerUncoveredFocusTest` (a jvm render with keys) was
red first on the symptom; on the Chromecast after the fix, the card at
2:12 played from 2:14 and up showed the controls focused on pause, and
Back out of the overlay the same.

**The answer's own brackets are shown** (the web's QA round): "[Official
MV]" in a title was taken for a sound cue. Only [cười], [thở dài] and
[hắng giọng] are cues; the voice still says no bracket.


## The television, measured again: the box is slower, not the app (2026-12-22)

Asked to measure the app's performance, the television above all. Measured
on the household's Chromecast (release v0.3.20 compiled `speed`, screen kept
on, the video held paused) with `dumpsys gfxinfo` over the 2026-10-25 script
(six down, six right on Home), `framestats`, two Perfetto traces and the
overdraw view.

- **Every scroll is about a third janky.** Home 28-38% janky frames, p50
  38-53ms; Films' shelves, a film's page opening and its scroll the same
  (29-39%, p50 46-53ms). In November Home was 6.5-14%, p50 20-28ms.
- **The app did not get slower.** v0.1.21, the build measured at p50 22ms on
  2026-11-04, was rebuilt with versionCode 58 and alternated with v0.3.20,
  two installs of each, two runs per install: v0.1.21 31-36% janky, p50
  42-48ms; v0.3.20 32-38%, p50 44-53ms. The same box, the same numbers.
- **The frame waits on the GPU.** framestats per frame, p50: composition
  and input 6ms on the UI thread, layout and recording under 1ms, the
  render thread 11-14ms (6-9ms of it in `dequeueBuffer`), the GPU after the
  swap 13-20ms; 2026-11-03 measured Home's GPU at 8ms. Only Mytube and
  SurfaceFlinger drew on the GPU. SurfaceFlinger composed on the GPU on
  about every third frame of the scroll (69 of 208, ~9ms of GPU each): two
  full-screen layers of Switch Access (TalkBack, enabled on this TV, not
  updated since 2026-09-19) were `CLIENT` composition. The GPU sat mostly
  at 500 MHz, at 666 MHz for a third of the busy time; the board at
  50-55°C.
- **Switch Access had been left in a state that cost every frame.** With the
  household's word it was switched off and on by `adb` around the same
  script, twice each: the first runs with it on as found 19-28% janky, p50
  32-36ms; off 9-10%, p50 23-32ms, its layers gone; on again 10-12%, p50
  21-23ms, three runs more 9-11%, the full script's Home again 6%, the
  paused player 5.6% (it was 65%). Restarting the service was the fix, its
  overlays still `CLIENT` but no longer redrawn with every move; the box had
  been up 2 days 14 hours. Nobody uses it on a TV with a remote: at the
  household's word it is now off for good (the launcher's key service
  stays), measured off 9-11%, p50 30-34ms.
- **Not the sharper thumbnails.** A build decoding every TV picture at the
  small card's 528px instead of 778px (`thumbnailDecodeWidth`), alternated
  with the release: GPU p50 13.5-20.5ms against 14.7-18.1ms. Kept.
- **Nothing is drawn while nothing changes**: 0 frames in 10s on Home and in
  the paused player, controls up or hidden. Overdraw as on 2026-10-25: the
  page once, every thumbnail once. Cold start 403-626ms (`am start -W`).

## The spoken answer is heard as it is made (2026-12-22)

"TTS is slow, I want it real time." Every consumer waited for a whole
utterance before its first sound. Measured on the live VieNeu (Đức Trí):
0.55-0.64 s for 33 characters, 1.35-1.62 s for 113.

- **VieNeu streams** (vieneu-server feat/stream-audio): OpenAI's
  `stream_format: "audio"` answers a WAV header naming no length, then the
  audio block by block. First audio 0.08-0.11 s; the total is unchanged.
  The trim, shelf and boost run block by block (`shaping.py`) and give the
  same samples whole or streamed; level -0.33 dB against the old chain at
  the median, no more limited samples than before.
- **The gateway passes a line through as it is made** (`POST /api/tts`
  with `"stream": true`, only for a line of no video: narration is fitted
  to its slot with ffmpeg and needs the whole clip). Through the gateway:
  first sound 0.09-0.11 s against 0.52-1.53 s whole.
- **The TV hears it as it arrives**: each piece's bytes go through
  `TightSpeech` (the old `tightPauses`, on a stream: on 40 random pieces
  the same samples exactly, and the same however the bytes are cut) into
  one AudioTrack (`SpeechOut`), the next piece queued behind it, so the
  answer has no break between pieces where a MediaPlayer was prepared from
  a file for each. All pieces are read from the gateway at once into a
  queue: a voice still being heard never holds the gateway's TTS gate.
  Installed on the Chromecast (09:17), not yet heard there.
- **The R1 assistant streams too** (robot-esp32 perf/tts-stream, `stream:
  true` on its VieNeu provider): first opus frame 0.07-0.09 s against
  0.52-1.22 s, through its real provider against the live server.
- **Not changed, on purpose**: Home Assistant casts a file's URL to the
  Nest speakers, which would have to play a WAV of unknown length (to be
  tried on the speakers, for 0.5-1 s of 2-3 s of cast start); narration
  clips are fitted to their subtitle slot and need the whole clip.

## Up next is arranged by hand, and a queue row says what it is (2026-12-22)

Two reports in one. While casting, the speaker's queue showed a title and a
channel, never the length, the views or the age; up next (All | From X) could
be neither reordered nor trimmed, though the speaker's queue could.

- **One row for both queues** (`QueueVideoRow`, `editableQueueItems`):
  handle on the left, a 120dp picture with its length, two lines of title,
  the channel, views • age (`queueMeta`), and an X. Smaller than the old
  suggestion row, so a drag covers less ground, by the household's word.
  Every row is the picture's height; `UpNextDragRenderTest` measures eight
  rows of every shape and drags one.
- **A queued song carries its views and upload date** from the server
  (`QueueItem.view_count`, `published_at`, server v0.1.54). A gateway from
  before says neither, and the row says nothing of them rather than "0 views"
  (`CastMappingTest`).
- **Up next's edits are this viewing's**: one per chip, kept through
  switching, gone with the next video, never sent to the server (`arranged`,
  `UpNextEdit`). Once a chip's list is touched, every row it shows is the
  list played through: autoplay plays it in order and then the last video's
  own suggestions, a row pressed continues the list after it, and a speaker
  is sent it (`editedQueue`, `WatchViewModel.castQueue`).
- **A held row keeps the list's place by index**: measured on the emulator,
  a row dragged up past the first row on screen was dropped and went back
  where it was. A lazy list keeps its first row on screen *by key*, so the
  swap scrolled the list after the other row, the held one left the screen,
  was disposed, and its gesture with it. Every swap now asks
  `requestScrollToItem` for the same first index and offset; rows are one
  height, so nothing on screen moves. `aRowCarriedPastTheFirstRowOnScreenIsStillHeld`
  went red on that drop first. The speaker's queue had the same fault.
- Not added: a held up-next row opens no menu. Up next never had one.
- The TV is unchanged. The web has the same rules (server v0.1.54).

## The video already playing, opened again, plays on (2026-12-22)

Reported on the web first: the agent's card for the video already playing
did nothing there. On the phone it did something worse than nothing:
`openVideo` always built a new `WatchSession`, a new sitting, so the same
video was loaded again and went back to the second the server last kept.

- **Opened again, it is the same sitting** (`WatchViewModel.openAgain`,
  `playOnIfOpen` in `App`): expanded, playing on where it is, or from the
  second a passage card names. Measured on the emulator with the agent's
  card: 55.5 s before the press, 58.5 s and 61.5 s after, PLAYING
  throughout, no load.
- **Up next becomes the list it was pressed in**, as a fresh opening would
  make it, and keeps its arrangement when that is the list it already holds
  (`WatchOpenAgainTest`).
- A video not playing yet, a failed one included, is opened afresh: that is
  the retry a press on it means. A speaker playing keeps its own path.
- Every way of opening a video goes through `openVideo`, so a feed row or a
  search result for the video playing plays on too, on the TV as well.

## Comments a page at a time (2026-12-22)

Asked whether the proxy's comments switch would bring comments back: it was
not the proxy. Opening the comments asked the gateway to read every comment
from YouTube first, and a video with about 60,000 (IuO64sifh9o) took minutes;
the phone gave up before any arrived, the gateway logged `context canceled`,
and the section stayed empty, proxy or not. Fetching 50 directly took 2.9 s.

- **Twenty at a time, as they are scrolled to** (server v0.1.60). Opening
  reads the first twenty from YouTube; the `comments-more` item at the end of
  the list is composed only once it is scrolled to, and composing it asks for
  the next page (`WatchViewModel.loadMoreComments`, `CommentPage`). The
  gateway reads up to four pages ahead: through the proxy a read took
  15-40 s (direct, 3 s), about the same for 20 comments or 80. Measured
  through the gateway on a 60,000-comment video, eight pages scrolled slowly:
  two waits (1.8 s and 5.8 s), no comment twice.
- **The heading counts only once every comment is in** (`CommentsMore.None`):
  twenty read so far is not how many the video has. On the emulator a video
  with 31 top-level comments read 20, then 11 at the list's end, and the
  heading said "31 Comments".
- **A refusal while scrolling offers Try again** (`moreCommentsRefused`),
  under the list on the phone, a row in the TV's panel; it used to read as
  the end. The token asked for is kept to ask again.
- Replies are not read for comments read this way; the videos read whole
  before keep theirs.
- On the gateway, a bot check on the proxy's address had stopped every
  yt-dlp call for two minutes, opening videos included; the cooldown is now
  per address.

## A television page gone back to is where it was left (2026-12-23)

Reported on the Chromecast: a channel page scrolled down to its Playlists
shelf, a playlist opened and Back pressed, and the channel page was back at
its banner, focus on the first sort. Reported as a fault made often, so it
is now on the checklist for every page (CLAUDE.md §11, Television).

- **Cause, two parts.** The television's pages were not kept: `KeptPage`
  had no key on a television ("a list put back under it was never
  measured"), so a page reached from a page was composed again from nothing
  when it was come back to, scroll and all. Only the tabs stay composed
  under what they open. And no `focusRestorer` could ever bring focus back:
  `claimFocus` cleared focus forced, and Compose 1.11 runs a group's exit
  only on an unforced clear (read in `FocusOwnerImpl.clearFocus`), so a
  restorer never saved the control it was left from.
- **Fix.** Every page's state is kept with its visit on the television too
  (`pageStates.SaveableStateProvider`, as on the phone). `claimFocus` clears
  unforced first, so the restorers save, then forced. `TvShelfPage` keeps
  the shelf on top (`rememberSaveable`) and every row's scroll and card
  (`rememberRowMemories`, `RowMemoriesSaver`); `TvGrid` and the TV search's
  answer and film rows carry a `focusRestorer`; the search answer's scroll
  is saved per question (`rememberResultsState`, the phone's too), and the
  page hands its entry to the answer, not the keyboard, when it was left
  from the answer.
- **Pages checked**, each by a loop on the TV emulator that reads the
  focused node and a heading's place from `uiautomator dump` before the
  page opens and after Back: a channel → its playlist (red before: the
  Playlist shelf off the screen, focus on Latest), search → a show's page
  (red with only the pages kept: focus on the first film, the answer back
  at its top), Library → Playlists → a playlist (red without the grid's
  restorer: focus on the first card). All green after, twice each. The tabs
  were already right (they stay composed); a video opens the player, a layer
  that never takes the page away.

## Every episode of a series, numbered, to pick one from (2026-12-25)

Asked for by the household: when the agent's guess at an episode is wrong,
"toàn bộ danh sách của phim X" should list the whole series in order,
numbered, to choose from.

- **The gateway makes the list, not the model.** The model only hears the
  name (`all_episodes`). An answer it writes shows ten cards, twenty for a
  playlist, in an order of its own; the gateway sends every episode, sorted,
  with no second model call.
- **Where the episodes come from.** Plex when it has the show, by either of
  its names. Otherwise YouTube, in two steps: a search says which channel the
  series is on (the one they watch it on when it has at least half as many),
  then that channel's own search box lists it (`IngestService.SearchChannel`).
  The first build searched all of YouTube for "X tập 30", "X tập 34"…: up to
  19 yt-dlp processes and 9-17 s, and "Cạm Bẫy Tình Yêu" came back with six
  episodes once and four the next time. The channel's search is one process.
  "Tham Vọng Giàu Sang": 47 of 47. At least 200 videos are listed (3.8 s):
  YouTube orders them anew each time, and a hundred held 42 episodes one
  time in three. The whole question takes about 9 s, 1.3 s when asked again
  within ten minutes.
- **A channel is searched in Vietnamese.** With no language asked for,
  YouTube answered with some titles translated into English, and 38 of 47
  episodes were found by name.
- **A card wears its episode, not its place** (`AgentCard.number`,
  `numberAt`): with an episode missing the two differ, and the 44th card is
  episode 47. The answer cites a card only where the two agree, since an app
  from before this numbers by place, and only once something is cited.
- **"Tập 19" after the list opens it**, with no model call. A number that is
  in several seasons is answered with those episodes and which season;
  "phần 3 tập 5" picks one.
- **What it cannot do**: a channel's search lists 300 videos at most, so a
  series of 630 parts is told as partly found.

## Android plays everything but films on ExoPlayer (2026-12-25)

Every video was on VLC because the equaliser needed it. The household dropped
the equaliser, so a YouTube video, a downloaded one and a broadcast are on
ExoPlayer, on the phone and the TV; a film stays on VLC (`EngineSwitch`,
`ExoEngine`). The iPhone still plays everything on VLC.

- **Measured in the app on the Chromecast**, from the press to the picture,
  medians, 5 runs of each build (3 before and 2 after the old one):

  | | VLC | ExoPlayer |
  |---|---|---|
  | 47 min episode, from 0 / resumed | 2.09 / 1.81 s | 0.77 / 0.84 s |
  | 3 h video, from 0 / resumed | 2.59 / 8.03 s | 0.85 / 1.07 s |
  | downloaded, from 0 / resumed | 1.10 / 1.85 s | 1.17 / 1.36 s |
  | a seek | 0.77-1.72 s | 0.33-0.72 s |

  A downloaded video from its start is no faster.
- **Films stay on VLC for their sound**: of 9 films and 87 episodes most
  original tracks are E-AC3, AC3 or DTS, and "Thỏ Ơi!!" has only E-AC3.
- **A timer stopped from its own action went on for ever.** The close reading
  (0.05 s) at an opening or a seek changes to the usual one from inside its
  own tick; the runnable then posted itself again. One more loop for every
  seek: 484 frames drawn in 12 s for a 25 fps video, against VLC's 335, and
  43% of them janky against 13%. Stopped properly: 338 frames, 14%, the same
  CPU as VLC (68%), and no more after five seeks.
- **A wait for bytes was carried as playing** (`SteppedClock.carriedFrom`): the
  position read up to 1.5 s ahead on the first frame.
- **A seek turned Pause into Play** while ExoPlayer waited for bytes.
- **A broadcast's captions**: none unasked, and none carried from the last
  channel (`CoarsePlayer.load`). Seen on the Chromecast on a news channel; a
  minute of a broadcast ran without a stall.
- **On the Huawei**: page, miniplayer and back with no black, 36 s in the
  background playing and 34 s paused, fullscreen, narration.

## What the agent opens by itself plays on through its answer (2026-12-25)

Reported: a list of Tăng Duy Tân's best songs asked of the agent, and Next was
not his songs, from Home and over a video alike.

- **Pressed by hand it was right**, Play all included (driven on the Huawei:
  sixteen of his songs, in order). What the agent opened itself was queued
  alone: `opens` carried a card and `App` passed `listOf(card)`, so up next
  was YouTube's rail. It carries the answer's cards now (`AgentOpening`).
- **Over a video on the phone nothing opened at all**: only the search
  agent's `opens` was collected, never the video agent's, so "mở toàn bộ
  những bài hát này" said it was opening ten songs and did nothing.
- **A channel this member watches most has no "0 video về chủ đề này"** on
  the TV's card.
- The rest was the server's (v0.1.64, v0.1.65): channels looked up are always
  cards, music asked to play is played, the hour and the week's weather.

Driven on the Huawei: "mở những bài hay của Tăng Duy Tân" from Home and "mở
toàn bộ những bài hay của Sơn Tùng" over a playing video, each opening the
first with the rest as up next. On the Chromecast the build was installed and
opened, with the agent listening; a spoken question was not asked there.

## The iPhone plays everything but films on AVPlayer (2026-12-25)

As Android's on ExoPlayer the same day: a YouTube video, a downloaded one and
a broadcast are on AVPlayer (`AvEngine.swift`), a film stays on VLC, which
opens its MKV and decodes its sound. `IosEngineSwitch` chooses; everything
else is the shared `CoarsePlayer`.

- **Measured in the app on the iPhone 16e simulator**, one 18 min video resumed
  part-way from the miniplayer, the two engines in turn in one build, three
  runs each, from the press to the picture:

  | | VLC | AVPlayer |
  |---|---|---|
  | resumed | 1.91 / 5.65 / 8.10 s | 0.36 / 0.37 / 0.37 s |
  | ten seconds on, median of six | 0.74 s | 0.44 s |

- **A broadcast whose captions were silent never started.** YouTube sends a
  caption segment of no bytes while nobody speaks, which is no WebVTT file,
  and AVPlayer waited on it with captions off as with them on: NORAD's Santa
  tracker, nothing after 25 s; 0.39 s with the captions taken out of the
  manifest. The gateway sends an empty WebVTT file for it now (`liveCaptions`).
- **A broadcast can be gone back in again**, on Android too. VLC could not say
  how far back its stream went, so the bar was gone and a double tap, with
  nothing to be held within, went to the start of the window, an hour back.
  Both engines say it (`liveStartSeconds`, `liveEndSeconds`).
- **The headphones coming out pause the player**, not AVPlayer alone.
- **Driven on the simulator**: 12 s playing in the background, back with its
  picture at once; paused in the background, back with its frame; the end
  reached in the background and the next video started; miniplayer and back;
  sideways, whole and filled; narration (lines due at 12.6 and 14.6 s begun at
  12.70 and 14.61, the video at a fifth under them); a film on VLC and a video
  after it; a news channel's captions; the server gone for 12 s mid-seek, and
  playing again where it was asked to be.
- **Where a broadcast is live on Android is where ExoPlayer opens it**, some
  15 s behind its last segment. Measured from the last segment, a broadcast
  just opened on the Huawei said "LIVE −0:15"; it says LIVE now, and dragged
  back it said −25:48 and played on.
- **The suite failed one run in two, in a test that was not at fault.**
  Compose's global snapshot manager sends state changes on Swing's thread, and
  the render tests drew from their own: `SwipeBackCancelRenderTest` was caught
  drawing as the other thread read its transition, by a coroutine exception
  handler that wrote down every thread's stack. Every render test runs on
  Swing's thread now (`onSwing`).

## Play pressed while the video loads was lost (2026-12-25)

Reported on the iPhone: a video resumed shows it is loading, then does not
play until Play is pressed; some of the time.

- **Cause.** The bar put back at launch draws Play while its video is still
  loading, and `playPause` did nothing until the page was `Playing`. Between
  the player being handed the video and the page saying so, the device's
  choices are read, and `play()` (the bar opened) was lost there too. Whether
  either happened was a matter of how long the gateway took to answer.
- **Fixed.** Play is kept while the video loads and given to the player as
  soon as it holds the video (`handedOver`). Simulator, the stream's answer
  held 5 s and Play pressed on the bar after one: stood still 3 of 3 before,
  plays 3 of 3 after.
- **A second way to the same thing, on the phone only, inferred.** A video
  opened over another has its player before the last one is released, and the
  release closed the audio session under it. Apple's header: the session is
  closed even with sound running. On the iPhone closing takes some 600 ms, on
  the simulator none, and there it could not be made to stop the video (7
  delays tried). The session is closed now only by the last player to go
  (`holders`).
- **Ruled out**: the interruption iOS sent an app that had been suspended. It
  gives exactly this symptom, and iOS has not sent it since 16.
- `idb ui tap` through a companion left from another tool answered 0 and
  tapped nothing: press a control whose answer is known before trusting a run.

## The Android release key was lost, and a new one signs from v0.3.29 (2026-12-26)

`/Volumes/Data2/dev/mytube-release.jks` was deleted in a clean-up of Data2 and
the Trash emptied. No snapshot, backup or copy of it was found.

- **Every Android device installs v0.3.29 fresh**: Android refuses an update
  signed with another key. What the app keeps on the device is chosen again
  (server address, profile, voice, a film's choices); history, playlists,
  saved videos and progress are the server's.
- The new key is `mytube-release.jks` at the root of this repository,
  gitignored with `keystore.properties`. `tools/android-key.sh` makes it, once,
  and never over a key that is there.
- **A copy of both files is kept off this disk.** The lost key had none.

## A video that never plays is given up (2026-12-26)

Found in the server's log while reviewing its performance: on 2026-12-22 the
app opened one video YouTube refused from 10:34 to 12:53, every twenty
seconds. `CoarsePlayer`'s stall recovery had no limit, on purpose ("the wifi
coming back an hour later is the case this is for"), and made no difference
between a stream that broke and one that never started.

Now a video that has not moved since it was loaded is opened again at most six
times, further and further apart (`recoveryWait`), then given up: the engine
stopped, "could not play" with Try again. Play, from the lock screen too,
opens it again at the place it was asked for. A video that has played is
recovered every five seconds for ever, as before.

Measured on the emulators against a proxy that broke only the streams:

- Never answering, before: opened at 3, 23, 43, 63 and 83 s, a spinner and no
  word. After, phone and TV: the last request at 169 and 166 s, none in the
  minute after, the message on both.
- Try again once the stream was back: playing within 15 s on both.
- Cut off for 200 s while playing: still asking at 199 s, and playing on from
  the same second within 14 s of the stream coming back, on both.

What it costs: a video opened while the wifi or the server is away for longer
than that waits for Try again, where it used to start by itself.

The television's cover also spun for ever behind the message; it no longer
does (`TvLoadingCover(loading)`).

## A speaker plays the list that was showing (2026-12-26)

Reported from the iPhone with a recording: an agent's playlist, Play all, up
next right; cast to the speaker, another list.

Two causes. `castQueueOf` left out every row the library did not hold (three of
that answer's ten), and what followed was the server's to choose, not up next's.
And only the video's id was kept on the device, so after a kill the list was
gone.

- **A cast is up next as it is shown**, all of it: the list, then the
  suggestions. A row not in the library goes with what it says
  (`CastSong.Upstream`) and the server writes it in first. Suggestions still on
  their way are waited for, 5 s at most.
- **Any row of a list plays the whole list** (`playedFrom`): the row pressed,
  the ones after it, the ones above it, then the suggestions. An agent's
  answer, playlists, channels and their playlists, charts, Saved; phone and TV.
  Home, search and history open one video and its suggestions; the TV Library's
  history shelf, which played through, now does the same (`libraryQueue`). A
  film keeps its own queue.
- **A row further down up next passes over the rows between**, as before.
- **The list is kept on the device** (`player.lastList`), as it was left:
  dragged, pruned, or arranged on the speaker (`followList`).
- Saved is read whole; it showed its first 24.
- Up next's cap of 20 rows is gone: its rows are lazy since it is arranged by
  hand, and the cap hid what was going to play.

Driven against a gateway that reads the real one, writes nothing and is the
only speaker:

- iPhone 16e simulator: that answer, its fourth card: 5 to 10, 1 to 3, then 19
  suggestions; the speaker got the 29. One taken away on the speaker, the app
  killed twice, the cast ended: cast again, the same 28.
- Android emulator: the second of a playlist of 140, killed, reopened, cast:
  159 songs, the 140 first and in order. Scrolling it, 3 % janky frames (debug
  build).
- TV emulator: the second of a playlist of 12, up next 3 to 12, then 1.

- The household's R1 at volume 0, asked each time what it was playing. The
  gateway before this change: ten songs on the screen, eight on the R1, the
  fifth another song. After it, from the web: 27 rows, the same 27 on the R1,
  the first ten played one by one, each the right one; a song's own end, a song
  taken away, the browser restarted, the cast ended and cast again, all on the
  same list. From the iPhone app: six songs in turn, the app killed in between.
- A video several channels made, new to the library: on the R1 and playing.
- Seen once and not again in 16 tries: Next sent 22 ms after a cast opened, the
  R1 went idle and the server ended the cast as failed. Next three times in a
  row while a song played: 6 of 6.

Not listened to: at volume 0 only the speaker's own report says what played.

## The television stood still when a film was left as it opened (2026-12-26)

Reported from the Chromecast: the app froze, then was gone. Android's own record
(`dumpsys dropbox --print data_app_anr`) has it at 20:02:34, "not responding,
waited 5000ms for KeyEvent":

- 20:02:02 a film is opened. VLC loads its text renderer, whose fontconfig reads
  every font of the device: 201 files, 73 MB, 30 s of CPU by the time of the
  trace, the cache written at 20:02:48.
- 20:02:23 and :29, Back. `CoarsePlayer.release` stops VLC on its own thread,
  which holds the player's input lock until the film has finished opening.
  `dispose()` then called `detachViews()` on the main thread, which wants the
  same lock.

The cache lives in the app's data, so it is made once per install. The
Chromecast had been installed afresh at 17:08 for the new signing key, and this
was its first film. Any first film there cost 46 s before its picture.

- **`--text-renderer=none`**: VLC writes nothing here. A film's subtitles are
  the app's overlay, and a broadcast plays on ExoPlayer.
- **`dispose()` stops first, on VLC's thread, and detaches after.** The picture
  leaves the screen at once, its texture kept until VLC has stopped.

On the TV emulator, no font cache, Back 0.8 to 2.2 s after the film was asked
for: the main thread stood 3.6, 2.1, 2.2 and 1.6 s before, never the 0.5 s that
Android logs after (3 runs). `VlcGuardTest` holds both, red first. A film's
picture, subtitles, miniplayer and close, and a YouTube video after a film,
checked on the emulators. Not yet run on the Chromecast.

## A video YouTube has taken away says so as it opens (2026-12-26)

Two videos opened on the Chromecast did not play, and nothing was said. One had
been made private, the other was gone. The server's part (a video that is gone is
told apart from one blocked in this country) is in the server's changelog; this
is the app's.

**The player tried on for as long as the viewer waited.** A video's stream is
offered before anybody has asked YouTube for its bytes, so the first request for
them is where the refusal is met. From the television's log, for the private one:
409 at 20:32:29, then five more by 20:33:37, 72 s after it was opened, until it
was left. The server had known why since the first.

**The watch screen asks the server once more when an opening fails** before any
picture (`askWhy`). Told the video is unavailable, it stops the player and says
the reason; any other answer, or none, leaves the player trying as before. A
video that has shown its picture is never taken away. The web already did this.

- On the TV emulator, against a stand-in server that refuses as the real one
  does: the old build said nothing for 40 s and then only "playback failed"; the
  new one said "Video này đã bị gỡ khỏi YouTube" about 3 s after the press, two
  runs of two. Back returned to Home, and an ordinary video played.
- `WatchRefusedOnOpeningTest`: red without the question, then green. 1,053 tests.
- Not yet seen on the Chromecast or an iPhone.

## A television plays on to the next video unless told not to (2026-12-26)

Reported from the Chromecast: a video ended and the next did not play. The
server's log has it: `2LowMTP8ny0` reached its end at 20:44:58 and nothing was
opened until 20:46:20.

**Autoplay was off, because nobody had chosen.** The switch is a preference that
starts off, and the television had been installed afresh at 17:08 for the new
signing key, which forgets every preference. On the emulator a video opened 8 s
before its end stood still with nothing stored and played on with the switch on,
so up next and the end of a video were both working.

- **On a television, autoplay is on until somebody switches it off**
  (`autoplaysUnlessTold`). A choice made is kept, on or off; a phone still starts
  off. The same loop with the new build: played on with nothing stored, stood
  still with the switch off.
- `isTelevision` is asked by the container too, so it moved beside it.
- `PreferencesAutoplayTest`: red, then green. 1,055 tests.
- What the Chromecast itself had stored could not be read (a release build), so
  its switch being off is inferred from the fresh install.

## A video plays on in the television's corner (2026-12-27)

Asked for by the household: the web's mini player, on the television, reached
with a remote. The rules are in the charter ("The video in the corner"). It is
never focused because a control floating over a list is one the D-pad cannot
leave; the rail's row and a held OK reach it instead. That took the held OK
from the cards' menu, which is gone from the television: marking one episode
watched and "Not interested" are the phone's now, Save is in the player.

What Back does is one function (`backAct`), asked both to enable the handler
and to answer it. Found on the way, each by driving the app:

- **The menu pressed itself.** "Turn video off" opened under a held OK and took
  the rest of the hold as its press. The first loop was green for the wrong
  reason: `adb shell input keyevent --duration` does not hold the key. A key
  device made with `uinput` does, and showed it.
- **Down past the last search result went to the Search key**, on the other side
  of the page, once the list ended higher to clear the corner. A short answer
  did the same before.
- **Back from a channel opened in the player landed on the microphone**, not the
  card. The page marked the player's own buttons, which had gone; it now takes
  the mark made as the player opened. An older fault.

Measured on the household's Chromecast, release builds compiled ahead of time,
the same 16 keys over Home, three passes each, ranges over the passes:

| | p50 | p90 | p99 | janky |
|---|---|---|---|---|
| before, no video | 21-23 ms | 36-38 ms | 48-61 ms | 5% |
| now, no video | 22-34 ms | 38-40 ms | 61-65 ms | 6% |
| now, a video in the corner | 23-31 ms | 42-48 ms | 69-97 ms | 16-18% |

A first set taken straight after the install was three to four times worse at
p90, with and without a video, and is not counted; why was not looked into.
Expanding has two frames of about 100 ms, shrinking none over 57. The GPU's time
did not change, so the cost with a video is most likely the app drawing each of
its frames through the TextureView.

A film (VLC) and a real held OK were tried on the Chromecast too. A video card
of the agent's pressed over the corner was not tried; a film's was, and opens
its page. The Xiaomi TV has not got this build.

## The television's header shows the clock (2026-12-27)

Home and Films had the Mytube mark at the right of their header. It is the time
now, with the weekday and date under it, in Vietnam time whatever the
television's own zone is, twelve-hour with SA/CH or AM/PM by the app's language
(`clockParts`, `HeaderClock`). The microphone, the search pill and the clock
share the header's centre line, which put the pill 10dp higher than before; the
header's height and the shelves under it have not moved.

`ClockPartsTest` covers noon, midnight, the new year and leap days;
`TvHeaderRenderTest` that two lines fit the 80dp. Seen on the TV emulator with a
video in the corner, then on the household's Chromecast, where Home scrolled as
it did without the clock (three passes: p50 22 ms, p90 38 ms, 7% janky; with a
video in the corner 24-32 ms, 46-53 ms, 18-19%). 1,079 tests.

## OK held anywhere, and a card that keeps its size (2026-12-27)

Two reports from the household on the video in the corner. "Khi hold nút giữa
thì cái ô video item nó tự phóng to, bỏ nó đi": the card grew while OK was held.
"Rê vào channel or search thì ko kích hoạt": the hold did nothing off the video
cards.

- **The card.** `TvThumbnail` asked for `pressable`, a button's bloom of 6dp an
  edge. Measured on the TV emulator, a real key held and the rim read frame by
  frame: 719 px at rest, 747 held; now 719 throughout. A third kind of press,
  `PressUnder.Still`, on the video, film, playlist and channel cards, the
  Library's tiles and the Refresh card. `TvHeldCardTest`.
- **The hold** was each card's own long press, so everything else had none, and
  letting go pressed it. It is heard once now, at the app's root: a second OK
  down without an up is the hold. The rail's "Now playing" answers first with
  its menu. It does nothing under a menu or the voice sheet, which would stay
  open over the player. An OK whose letting go was lost is forgotten at the next
  key. `HeldOkTest`, `TvCornerRailTest`.
- **Back from it** gave the rail's current tab the focus instead of the row held.
  Only a move into the rail is redirected now, as rows already did.

On the TV emulator with a held key: the header, a channel, the rail, films,
Library, Settings, the keyboard search and the agent all bring the video back
playing, and Back returns to the control held. Tried there too, missing from the
entry above: the agent's video card pressed over the corner opens full screen,
and its "Type instead" opens the search with the corner playing. 1,084 tests.

On the household's Chromecast, the same held key: a card, the header, a shelf
further down, a channel and the rail each bring the video back and take focus
again on Back. Recorded with nothing in the corner, the screen drew nothing new
between the press and the letting go, so the card did not move.

## The last video of one profile was filed under the next (2026-12-27)

Found by the regression run on the household's Chromecast, before v0.3.30: a
video playing in the corner under Lượm, Tuấn Khanh picked on the Profile page,
and the video's place was sent as `u_tunkhanh`. Seen in a proxy between the TV
and the gateway that logs `X-User-Id`; every write went to the test profile, so
no real history was touched.

- **Cause**: the switch took the video off the screen and stored the new
  profile at once. The last place is reported as the screen is disposed, a
  frame later, and a request reads the stored profile as it is sent.
- **Not new, newly reachable on a television**: nothing played there with a
  page open before the corner. The phone's miniplayer goes through the same
  code (read, not measured).
- **Now** `openAs` is the one way to another profile, for the Profile page and
  the television's question alike: the video is stopped, its place is waited
  for (a second at most, for a server that does not answer), and only then is
  the profile stored and Home opened (`switchProfile`, `ProfileSwitchTest`, red
  without the wait).
- **Measured after**, on the same television: three switches, each with a report
  at the second of the switch under the profile that was watching, none under
  the next.

The same run, all on the Chromecast with real key presses from a `uinput`
remote: opening, pausing, seeking, the corner and the held OK, a film in both,
autoplay in both, Next, Previous and up next, subtitles, narration, the agent
and the keyboard search over the corner, a channel and its album, History,
Library, Films, every shelf of Home and Refresh, the corner's switch, the
server's address, the Home button, Back at Home. Frames as before the change:
p50 21-24 ms with no video, 29-30 ms with one in the corner. No crash.

- **`adb shell input keyevent` cannot leave a text field**: Compose moves focus
  out of one only for a key from a real D-pad. A `uinput` remote does it.
- **Seen, not changed**: with YouTube refusing this address ("Sign in to
  confirm you're not a bot"), the comments say "No comments yet": the first
  read ignores the gateway's `unavailable`. On the phone's code path too.

## The lunar date, and the corner in the video's shape (2026-12-27)

Asked for: the date on the television's Home by the lunar calendar with "AL"
after it, a colour behind Tết, Rằm and Nhuận, and no black bars around the
video in the corner.

- **The date**: "Chủ nhật, 19/11 AL" in place of "Chủ nhật, 27/12", in English
  too. Tết is the first three days of the first month (red), Rằm the
  fifteenth of every month (gold), Nhuận the whole of a leap month (blue,
  "1/5 Nhuận AL", next on 2028-06-23). The words add no height to the header.
- **Worked out in the app** (`lunarDateOf`): Ho Ngoc Duc's method, by Hanoi's
  midnight. Compared with the Vietnamese calendar in macOS 27 for every day of
  1970-2100: 1986 to March 2062 agree, 1984-85 and a few months after
  differ. The comparison hid one fault: both said "0/4" on 2054-05-07, where
  the moon is new just after midnight. The review found it; the test now walks
  every day from 1970 for 230 years and asks that each follows the last.
- **The corner** keeps its 135dp and takes the width of the picture
  (`cornerAspect`): 324dp for a 2.4:1 film, 202dp for a 3:2 video, 76dp for a
  vertical one. The full screen keeps its bars. A video with bars inside its
  own file keeps them.
- **The shape comes from the engine** (`pictureAspect`), known with the first
  frame, so the window is 16:9 until then and opens or closes to the picture
  over 0.3 s. The picture is laid out at its last size from the start and the
  window moves over it: VLC draws the picture again at every size it is given.
- **The review's other findings, fixed before it was merged**: the cover, sized
  by the moving window, asked for its picture again on every frame of the
  way; VLC could tell of a film's first frame before its shape, leaving the
  last film's; the spinner was wider than a vertical video's window.
- **"Sao lag thế", on the first install**: the app had been opened again at
  10:34:42, while the Chromecast was still compiling it (done at 10:36:08), and
  a process keeps the code it started with: 55% of frames late and the main
  thread still for up to a second. Opened after the compile, 12% in the
  household's own use of it (not the same presses). `tools/tv-install.sh` now
  closes the app once it is compiled.
- **On the household's Chromecast**, by a second pair of eyes (an agent that
  had not written it): 480, 360, 405, 152 and 645-648 px wide for 16:9, 4:3,
  3:2, a vertical video and four films, always 270 high, the right edge still
  through every change, the whole picture kept, the full screen as before. The
  change took 0.2-0.25 s. Frames p50 21 ms with nothing in the corner, 24-34 ms
  with a video or a film. No crash, no ANR. Not seen: autoplay *to* a vertical
  or 4:3 video.
- **Found there and fixed**: "Now playing" on the rail, OK, then Back left focus
  on Search, the line below, 4 of 4. The line was taken off the rail while its
  video was on the whole screen, so there was nothing to hand focus back to.
  It stays for as long as there is a video: 3 of 3 after. The line came with
  the corner, not with this change.
- **Accepted, the household to say otherwise**: a vertical video shows black at
  its sides for the 0.2 s the window closes on it.

## A video YouTube refuses as it is written in says so (2026-12-27)

"Nghỉ hè nghe gì?" opened to an alert reading "gateway answered 500". YouTube
had refused it to the server's yt-dlp, four months old, while it played on
YouTube; the server's side is in its own changelog (yt-dlp 2026.12.12).

- A row that is not in the library yet is written in before it is loaded, and a
  refusal there reached the alert as a status code. The gateway now answers 409
  with YouTube's reason, `ensureExternal` throws `VideoRefused`, and the watch
  page shows `Unavailable`, the same as a refusal of the stream.
- An app older than this one reads the 409 as "gateway answered 409".
- `WatchQueueTest`, red first: `Failed` instead of `Unavailable`.

## OK held on the player puts the video in the corner (2026-12-27)

Asked for: holding OK while watching should show the mini player. Held on a
page it already brought the video back to the whole screen; now the same hold
goes both ways.

- **The player answers its own hold** (`TvWatchContent.onHeldOk`), over the
  picture, on a control and in a side panel. The save sheet and the search
  agent lie beside it, not inside, so a hold there is theirs.
- **OK pauses on the way up now.** It paused on the way down, and each repeat of
  the held key then paused or played again. A short press is acted on when the
  finger lifts, as every button's is.
- With the mini player off in Settings, or a video that has ended or failed, a
  hold is one press. It never closes the video; only Back does that.
- A place being chosen on the seek bar is sent before the video leaves.
- `TvPlayerHeldOkTest`, red first: a hold over the picture gave `[pause, pause]`
  instead of `[corner]`.
- On the TV emulator with a real repeating key (`uinput`): a YouTube video and a
  film (VLC), playing and paused, over the picture, on Play, on up next and in
  the Settings panel, a five-second hold (once, no bouncing back), and the
  switch off. Not yet tried on the household's Chromecast.

## The clock on the television's player (2026-12-27)

Asked for: the clock in the watch page, as far from the right edge as the title
is from the left.

- The header's own `HeaderClock`, beside the title and coming and going with the
  controls. Home and Films keep theirs. A long title wraps before it.
- **The date is white there and the dark band reaches below it.** In the page's
  grey it was lost over a bright scene (measured on a screenshot: contrast 1.6
  to 1): the band ended with the title and was already clear by the date's line.
  The band is its own layer now, 150dp, and no longer the title's background.
- `TvPlayerClockTest`, red first: no clock was found.

## Flowers at the clock's sides around Tết (2026-12-27)

Asked for: at Tết, the household's picture of peach and apricot branches behind
the clock, the way HTV dresses its logo. Three ways were drawn over the real
Home; the one chosen has a branch at each side.

- From 23 tháng Chạp to mùng 7 (`isTetSeason`), wherever the clock is: Home,
  Films and the player. The "Tết" mark keeps its three days.
- The picture was cut in two and scaled to the size it is drawn at
  (`drawable-xhdpi/tet_peach.webp`, `tet_apricot.webp`, 68 KB together), carried
  by the app: nothing is fetched. iOS has no television and carries neither.
- **They are drawn, not laid out** (`Modifier.tetFlowers`): taller than the
  clock, they would have grown the header. Only the peach branch's width is laid
  out, so a long title on the player stops before it.
- The first build let a petal under each end of the date, and its first letter
  was lost on the yellow. They stop at the letters now.
- `ClockPartsTest` red first for the season; the header's height is asserted with
  branches taller than the clock. On the TV emulator with its date moved: none on
  22/12, there on 23/12 and 1/1, gone on 8/1.

## A television's rows run off the screen's edge, and Tết Tây (2026-12-27)

Reported: the shelves in Library and on a channel's page are cropped at both
sides, unlike Home's; look for others.

- **The cause was one**: the page stood in from the screen by the safe margin
  and the row was laid out inside it, so a card was cut at the margin as if
  broken off. Measured on 1920 px: Library stopped at 1824, a channel at 96 and
  1824, a film page's cast, seasons and episodes began at 64, the films a search
  found stopped at 1824. Home, Films, up next and the agent were right.
- **`TvEdgeRow` is the television's one sideways row**: it reaches out by the
  page's margins (`LocalPageMargins`, given by whoever pads) and puts them inside
  its scroll, so the first and last cards stand where they stood. `EdgeGuardTest`
  refuses a bare `LazyRow` in `ui/tv`.
- **The first build still cut a channel's shelves**, its test green: the page was
  in `TabScaffold`, whose Material `Surface` clips. The test held only the list.
  It goes through `ChannelContent` now, was red, and the television's channel is
  out of the scaffold.
- `TvEdgeRowTest` reads what is left of each card after every clip, red first on
  all four pages. Seen on the TV emulator, each row at both ends; Back returns
  to the card.
- The web's film rows were 4 px short on a phone and 12 on a desktop; its side is
  in the server's changelog. The phone app's rows were read in the code, not run.

**Tết Tây**, asked for with it: the clock's branches from 31 December to
3 January and a red "Tết Tây" on the first (`daysFromNewYear`), over the lunar
date it keeps. `LunarFeast` is `Feast`. Seen on the emulator with its date moved:
none on 30/12, branches on 31/12, the mark on 1/1, gone on 4/1.

## A light runs round the corner's video while it plays (2026-12-28)

Asked for, from a recording of a card with a light running round its edge: the
same on the television's corner video, always while it plays, beating as it goes.
Chosen in questions: the television only, one light from white to the brand's
red, a lap in 8 s, gone when the video is paused, kept even if it cost frames.

- `RunningRim`, over the window and outside its clip, or the glow is cut in half.
  A sweep gradient on strokes of the window's own shape: no blur, no picture. The
  light moves evenly along the edge, so each colour's angle is read from the edge
  (`PathMeasure`) at every frame, and a sweep that crosses three o'clock is cut
  there in one colour (`sweepStops`). Five beats a lap, never below 35%
  (`rimBeat`).
- **It says "playing" and nothing else** (`rimRuns`): not over the cover, the
  spinner, a pause, an end or a failure. Paused, it leaves the composition, and the
  television draws no frame at all (0 in 4 s, measured).
- 2dp and never whole, where the focused card's ring is 4dp, white and closed.
- **Measured on the household's Chromecast**, release builds compiled ahead of
  time, a live channel in the corner (a broadcast writes no history), the same 16
  keys three times, without, with, without again:

| | p50 | p90 | janky | a still Home: CPU | frames a second | GPU p50 |
|---|---|---|---|---|---|---|
| without | 23-32 ms | 40-53 ms | 15-21% | 74-83% of a core | 31 | 11-12 ms |
| with | 30-36 ms | 48-53 ms | 11-13% | 107% of a core | 61 | 15 ms |

  Scrolling is as it was, within what the runs differ by. The cost is while nobody
  presses anything: twice the frames, about a quarter of a core more. The channel
  on air was not the same in every run.
- **A measuring script opened a recording in a member's profile**: it looked for
  the word "Live" anywhere on the screen and pressed OK one shelf too high. A
  script that presses OK on the household's television reads the shelf the focus is
  on first.

## Every daily action measured on the Xiaomi (2026-12-28)

Asked for: the build with the running light on the household's weakest television,
and every action measured, not only the light. Android 11, 1.8 GB of memory, marked
low-RAM. Release builds compiled ahead of time, keys from a `uinput` remote (`input
keyevent` takes 1.76 s a key there), the test profile, muted. Medians over the runs;
a frame has 16.7 ms.

| action | before (0.3.29, no corner) | new, no light | new, with the light |
|---|---|---|---|
| Home, down and up: p50 / p90 | 16 / 48 ms | 17 / 46 | 16 / 48 |
| Home, right and left | 12 / 17 | 13 / 18 | 13 / 19 |
| the same with a video in the corner, down and up | - | 22 / 73 | 22 / 73 |
| the same with a video in the corner, right and left | - | 15 / 27 | 16 / 27 |
| a still Home, a video in the corner: CPU | - | 47% of a core | 78% |
| a video open: from OK to playing, five videos | 1.1-2.7 s | 1.0-2.1 | 1.0-2.2 |
| full screen, playing | 5 / 7 ms | 5 / 6 | 5 / 6 |

- **The light costs no smoothness**: about 30% of one core of four while a video
  plays in the corner, nothing when it is paused (no frame in 4 s).
- **Home scrolls down badly, and did before.** Asked: is it the shelf growing
  under focus? In part. A throwaway build whose shelves keep 264dp, alternated
  with the real one, ten passes each: the heavy frames went from 50 to 30 ms (p90),
  the CPU from 132 to 120%, the late frames only from 52 to 48%. The growth is not
  animated: the cards of two shelves are laid out again in one frame. In a trace, a
  press costs a frame of 34-77 ms of layout and drawing, and 41 pictures were
  decoded again on a page just scrolled through. That the picture cache is too small
  on a low-RAM device is inferred, not tried.
- **One film opens in 8-10 s, three others in 2.** The server answers any part of the
  file in under 20 ms, and the TV reads 5 MB, then nothing for 8 s while VLC keeps
  three quarters of a core busy. That film's MKV has 44 tracks and an index of
  88,788 positions; the others have 4-7 tracks and 2,600-8,200. That VLC's reading of
  the index is the time is inferred from the two together.
- **`tools/tv-install.sh` switched the Xiaomi's microphone off on every install.** It
  force-stopped the app last, and Android takes the assistant role and the key filter
  from an app that is force-stopped. The microphone is set up after it now, the filter
  written on, off and on (it counts as crashed until seen switched off), and the
  script fails when the filter is not running.

## Home scrolls down lighter on a weak television, and F1 opens in 2 seconds (2026-12-28)

The two faults the Xiaomi benchmark above left open. Measured on it, release builds
compiled ahead of time, 48 presses down and up Home in a trace, the old build and the
new ones alternated; medians, the runs in brackets.

| | before (3 runs) | after |
|---|---|---|
| pictures decoded again | 156-164 | 0 (all runs) |
| the app's CPU over the 48 presses | 26.0-27.0 s | 16.0-16.2 s (3 runs) |
| the heaviest frame of a press down | 40-42 ms | 23-24 ms |
| of a press up | 39-42 ms | 34-37 ms |
| late frames a press | 1.7-2.0 | 1.2-1.4 |

- **Every picture was decoded again each time it was scrolled back to, since
  2026-12-19.** `TvThumbnail` asked Coil for a width and no height
  (`Dimension.Undefined`), and Coil then takes any picture it already has for too
  small. Both sides are asked for now, the loading cover's too
  (`TvThumbnailReuseTest`: loaded once, it was four times).
- **The cache was not too small**, as the entry above inferred: 64 MB instead of
  Coil's 29 changed nothing once the size was right, so it was dropped.
- **Two shelves were laid out again in the frame of the press.** The shelf reached
  now grows in the frame after its ring moves (`aFrameLater`), and the one right above
  it is large as well (`isLargeShelf`): out of sight, since the shelf the remote is on
  is at the top. Going down the shelf left is not laid out again, going up the shelf
  reached already has its size. A first version that kept the shelf left large until
  the scroll ended, then shrank it, made one press up in four heavier (65-72 ms).
- What is left of a press up is the shelf left shrinking in sight, which lays out the
  two or three more cards that fit.
- Films has the same shelves: its frames went from 17 / 30 ms (p50 / p90) to 8 / 15,
  one run each. With a video in the corner Home's p90 went from 73 to 36 ms.
- Not seen elsewhere: video opening, the player, the corner and the pages are as they
  were. The Chromecast was not measured.
- **F1 opened in 7.9-8.6 s and opens in 2.0-2.2** once the server shortens the
  film's index (server `CLAUDE.md`, Films): what the entry above inferred was so.
  Tried on the Xiaomi through a throwaway proxy; the picture after seeking forward
  and back is the same frame. Server v0.1.72.
- A script that opened Films eight seconds after launch pressed OK on Home's first
  card instead when the page was slower to load, and paused the film it had opened.

## TikTok's short videos, a tab swiped as TikTok's is (2026-12-29)

Asked for by the household: short clips of the kinds each profile likes, half
from Vietnam and half from the United States, none shown twice, "as smooth as
TikTok or better". On branch `feat/tiktok`, with the server's new `clips`
service (its own changelog has where clips come from and how they are kept).

- **What it is.** A tab after Home, on the phone only and for every profile,
  switched off per device in Settings. A clip fills the page and goes round
  until it is swiped away; a tap pauses it. Like, Dislike (goes on to the
  next), Save, Follow the channel, and Share the original link; nothing is
  sent to TikTok. The button in its corner opens Saved clips, Followed
  channels and Genres. When everything has been seen the page after the last
  says so while the server finds more; nothing is played again.
- **How a swipe stays smooth.** One platform view, never added to or taken
  from during a swipe, holds three pictures, one player each, for the clip
  before, the one showing and the next (`ClipDeck`, `ClipStage`). A page's
  picture is its number modulo three (`pictureOf`), so a swipe moves pictures
  and hands no player over. The next clip is open and standing on its first
  frame before it is asked for; turning to it is `play()`, called as the
  finger lifts, never while it drags. Under a picture with no frame yet is the
  clip's cover, its own first frame cut by the server. Compose's
  `VerticalPager` has the gesture; the stage reads its position in the update
  of the interop view, so the two move in one transaction.
- **One swipe is one clip** however fast they come (`ClipPaging`): a flick
  during the last one's settling counts from the clip already headed to.
- **One place says who has the sound** (`SoundOwner`). A new `WatchSession`
  has its player before the last one's is gone, so a flag on either misses
  the other. While the clips have it, no video plays, whatever asks, and its
  entry leaves the lock screen, where a play button would have done nothing.
- **What was seen is kept on the phone until the server has it**
  (`KeptClipViews`), with the profile that saw it, and named in the next
  request for clips. One the server refuses is dropped: the simulator held a
  view of a clip the server did not know, and every view behind it waited
  for ever on that 404 (`aViewTheServerWillNeverTakeHoldsNoOtherUp`, red
  first).
- **The bars are painted on this tab, and it records nothing**: a clip is the
  platform's own view, which no recording holds. The search overlay over it
  is painted too, for the same reason.
- **With the wifi gone, one clip is passed and no more.** A clip with no
  picture is opened again after 4 s and passed after 8. Passing the next as
  well would use up every clip waiting, each counted as seen, with nobody
  watching: that one is tried until a picture is back
  (`withTheWifiGoneOneClipIsPassedAndNoMoreUntilAPictureIsBack`).
- **Found in review, before anybody saw them** (two reviewers, seventeen
  findings, a red test first wherever one could be written): a chip pager's
  drag into the tab played the clips and stopped the video with the finger
  still down, for `settledPage` names the nearest page during a drag handed
  on, so the tab is now the page the pager rests on (`restingPage`); a paused
  video did not come back to the lock screen after the tab was left; a clip
  whose player failed half way stood still; a disliked channel's clips
  already in the queue still came; Saved clips stopped at sixty.
- **Faults met on the Android emulator.** The stage drew the waiting clip over
  the tab bar (`clipToBounds`), and the tab's filled glyph was a plain square:
  `tools/tab-glyph.swift` painted every layer of a symbol white, the play mark
  cut out of it too.
- **Faults met on the simulator.** A keyed pager followed its last page, the
  "finding clips" one, down the list as clips arrived in its place, and stayed
  there: no key. White glyphs were lost over a white shirt: what stands on a
  clip has its own dark disc or a shadow.

## The clip takes the whole screen, with subtitles and the Vietnamese voice (2026-12-29)

The second round on the TikTok tab, asked for after the first evening with it:
the clip from edge to edge with the bars lying on it, nothing left over it when
it is swiped, the buttons in one group at the right, and the subtitles,
translation and narration a video has. On branch `feat/tiktok`.

- **The player's own controls, not copies.** `GlassMenuItem`, `ClockPane`,
  `ClockReadout`, `SeekBar` and `seekTaps` were taken out of `PlayerControls`
  and are used by both, so the two screens cannot drift apart. A double tap is
  5 s on a clip, 10 on a video.
- **One set of controls outside the pager** (`ClipControls`), not one a page.
  The drag is the parent's (`turnsClips`), so a swipe begun on a button turns
  the clip and presses nothing.
- **What puts them away** (`ClipChrome`): a finger going up, a tap, five
  seconds. What brings them back: a finger going down, a tap, and anything that
  leaves a still screen (a pause, the end of the list, a clip two seconds late
  with its picture). They fade and drift to their own edge, by `offset` and
  alpha only; a pane of the platform's glass is given its drift as a number
  (`LocalGlassDrift`), being placed by the layout.
- **Subtitles and narration** (`ClipReader`): the video's own two switches,
  read again by a waiting video when the tab is left
  (`WatchViewModel.readSwitches`). Nothing is asked for a clip flicked past
  (0.3 s), and the speech of the next three is made ready. The narrator speaks
  again when the clip comes round.
- **Found on the simulator.** A drag begun in the 8 dp between the seek line and
  the tab bar turned to Home (`reachBelow`). With the controls up, the picture
  and everything said of it changed in one frame, 50 to 67 ms: the words now
  come a frame later, and the next clip's avatar is read ahead, for it was a
  black disc first.
- **A clip refused outright stood black for ever on the iPhone**, from the first
  round: `AVPlayerLooper` queues nothing it could not reach, so the player had
  no item to fail, and nothing asked again when the server was back. Shown by a
  thirty-line program outside the app: refused, the queue is empty and only the
  looper says failed. `ClipPlayer` now listens to the looper.
- **A menu with nothing sampled under it is solid**, as it was on the
  television: on Android the buttons read through it.
- **Measured on the iPhone 16e simulator** (screen recorded, ten swipes up a
  run, frames later than 25 / 35 / 50 ms). The first round: 32 / 2 / 0 and
  38 / 2 / 0; this one, the same evening: 26 / 3 / 0. After the simulator was
  started again the same swipes gave three times as many, and the build before
  the last fix gave as many as the one after it (eight swipes, in turn: 93 and
  88 against 76 and 86 later than 25 ms), so a number is only good beside
  another taken in the same sitting. On the Android emulator, compiled ahead,
  3.4 to 5.8 % janky against the first round's 0.5 %, the 99th percentile 32 to
  44 ms against 34. Not measured on a phone.

## Real glass under the clips, countries, and two fingers (2026-12-29)

The third round on the TikTok tab: a tab bar that blurs the clip, the countries
clips come from, a picture shown whole or filled by two fingers and kept so,
and no pause button. On branch `feat/tiktok`.

- **The tab bar over a clip is the platform's glass on iOS 26** (`PlatformBar`).
  A clip is the platform's own view, so Compose's backdrop has none of it to
  blur, and the bar was painted. Its touches stay Compose's. Painted still
  while the tabs move, under the search overlay, and on Android.
- **Countries** (`ClipRegionsScreen`), beside Genres in the corner menu: Việt
  Nam, Mỹ, Hàn Quốc, dealt evenly, the profile's, the last tick not to be taken
  away. The queue is dealt again behind the clip on the screen; an answer that
  was on its way with the old ones is dropped (`ClipsViewModel.chooseAgain`).
  Only a country some profile ticked is read (server).
- **Two fingers in show a clip whole, out fill the screen** (`pinchToFill`,
  `PictureFill`), and a video held sideways the same. Kept on the device, each
  apart. A picture that is not wide opens whole sideways, and a pinch on it is
  for it alone.
- **The middle of a clip pauses it**, the sides are for the controls, and the
  button is gone. While it is stopped a faint mark says so.
- **Found by tests before anybody saw them**: the finger left after a pinch
  turned the clip; two quick ticks reached the server in either order, and a
  slow first read undid a tick.
- **Found on the simulator.** With nothing left to turn to, a swipe up put
  everything away and nothing brought it back (`ClipChrome`). And the bar was
  missing until the tab was left: the platform's panes had appeared on the last
  frame of the painted bar's way out, were placed with it, and were told to
  the platform 90pt down. Seen twice in some thirty tries; of the frames a test
  tries in turn the first to do it is the thirteenth (`PlatformBarTest`). They stand outside
  what moves now.
- **Measured on the iPhone 16e simulator**, the second round's build and this
  one in turn, three times each, eight swipes up a run: frames later than 25 ms
  89 / 85 / 85 against 91 / 89 / 89 of some 690, later than 50 ms none in
  either. What the bar's glass costs a real iPhone's GPU is not measured.
- **On the Android emulator** the 99th percentile of a swipe is 34 to 40 ms
  (32 to 44 in the second round, another evening). `gfxinfo`'s janky share is
  no measure of this tab: a clip playing with nobody touching it counts 77 %,
  the longest of its frames 18 ms, against 0.15 % for History scrolled.

## Pause has its button again, and Japan (2026-12-29)

Two words from the household after a morning with the third round.

- **The disc in the middle pauses a clip**, as in the second round and as in the
  player, there with the other controls and gone with them. The third round's
  tap on the bare middle was harder to use: nothing said where it was, and the
  same tap a little to the side did something else. `PlayPauseZone` and
  `PausedMark` are gone. Two fingers that land on the disc still only pinch
  (`ClipTouchTest`).
- **Japan** is a fourth country to tick; its name is all the app holds of it.
- On the server, and seen here: a country has eight clips on end rather than
  one, and clips for children and school pupils are not shown.

## A country has the share it is watched for (2026-12-29)

The household's word: the countries of the TikTok tab should follow what is
watched, on YouTube at first. All of it is the server's (its charter, "Short
TikTok videos"); the app only says so.

- A new profile has Việt Nam alone, and no country is ticked for it.
- Those ticked no longer share evenly: each has as many clips as its clips hold,
  never under a tenth. The page Countries said "evenly" and now says that those
  watched longer come more.
- They are shuffled together, no longer a run of each: one after another felt
  like a pattern.

## A clip goes on from where it was left (2026-12-29)

Reported on the iPhone: a clip playing started over when its tab was left and
come back to, and when the app was hidden and opened again.

- **Reproduced** on the iPhone 16e simulator, reading the time over the seek
  line before and after. Home, History and Settings: left at 0:32, 0:10 and
  0:10, back at 0:01 each time. The app hidden for 4 s, for 45 s, and with the
  gateway stopped meanwhile: it played on. **The hidden app starting a clip over
  was not reproduced**, and neither the phone's crash reports nor its memory
  reports of the day show the app ended while it was hidden.
- **Cause of the first.** The tabs are a pager that composes no page but the
  one showing, so the players go with the tab. Those made on the way back opened
  the clip at its start; so did those made after a video had been opened over
  the clips.
- **The first clip of the list needed a second fix**, seen only on the
  simulator: with every test green it still started over. The deck was asked for
  its neighbours before any clip had been turned to, at page -1, so it opened
  clip 0 at its start as one of them, and then had it already. The tests had
  stood on the second clip. Before a clip is turned to there are no neighbours.
- **Found beside it.** `ClipDeck` opens a clip again when it fails while it
  plays, and that was at its start as well. iOS may fail the players of an app
  out of sight, which would be what was reported of the hidden app: inferred,
  not seen.
- **Fix.** `ClipsViewModel` outlives the players and keeps where its clip was
  left (`leftAt`), until another is turned to. `ClipPicture.open` says where to
  open, and only the clip on the current page is opened part way in: its
  neighbours, and one swiped back to, start from their beginnings as before. On
  iOS its cover stays, and it is not heard, until the player is there.
- **Tests**, red first: `ClipLeftTest` (the screen left and come back to, and a
  video opened over it), `ClipDeckTest` (a clip that fails goes on, with and
  without its clock) and `ClipsViewModelTest`.

## TikTok's clips on the television (2026-12-29)

The household's word: the phone's TikTok tab on the TV, and a shelf of short
videos on its Home. The layout and the remote were agreed on a preview first.

- **What plays is the phone's.** `rememberClipSitting` was taken out of
  `ClipsScreen` and holds the pager, the players, the reader and who has the
  sound; `TvClipsScreen` draws over it. A clip is whole in the middle of the
  screen, its title on the left and its buttons on the right.
- **Measured first on the Chromecast**, three players in a bench of their own
  before any of it was written, from the turn to the next clip moving: a turn
  every 2 s, median 96 ms, p90 112, worst 134; a turn every 0.45 s, 235, 306 and
  337; with a 1080p video held in the corner, 94, 106 and 111. The next clip was
  always on its first frame when it was asked for at 2 s. Every decoder was the
  hardware's.
- **A low-RAM television has two players.** The deck gives a decoder back
  (`ClipPicture.letGo`) before it opens the next clip, so there are never three.
  Not measured on such a television.
- **The rail** is not drawn over a clip. It stays composed, unseen and without
  semantics, and Back sends focus to it (`TvBareTab`); the clip stops while it is
  open. Seen on the TV emulator and mended: the clip's title showed through the
  open rail's words.
- **Home's shelf** asks for thirty covers and shows ten, those not shown on an
  earlier Home first (`clipCovers`). It is asked for with Home's other shelves
  and holds none of them up: with no answer in three seconds Home is drawn
  without it. Its vertical scroll was measured on the Chromecast before and
  after, three runs each in turn: 5.2 to 5.4% of frames late and then 4.9 to
  6.3%, median 22 to 23 ms and then 22 to 26. The gateway's `GET /api/clips/covers` chooses them
  as it chooses the clips and writes nothing down, so a cover seen is not a clip
  seen. A clip opened from it is reported as picked: what somebody chose from
  ten pictures says nothing of the order the server would have played.
- **Clips left waiting for more than six hours** are chosen again when the tab
  is come back to: a television is left on for days.
- **A clip nobody turned** went on being counted as watched for as long as the
  television was on. What is told of one viewing stops at three rounds, or at
  two minutes for a short clip.
- **Back from a saved clip** put focus on the first cover, not the one opened.
  Traced on the TV emulator: `claimFocus` cleared focus first, Android gave it
  back to the page by itself, on the right cover, and the page asked again from
  inside itself gave its first. It is asked before anything is cleared now, for
  every television page.
- **Found in review and mended**, each red first or seen on the emulator: the
  remote's pause key moved the buttons' place without moving focus, and held it
  paused and played; Up on the first clip took the buttons away; Try again left
  focus on the rail; a paused clip had no picture when the app was come back to
  (`ClipDeck.reopen`); Home opened on the clips after a change of profile; a
  clip seen while Home was mixed came with it; a channel unfollowed and followed
  at once could be told in the wrong order.
- **Found in QA and mended**, each red first and seen on the emulator. The
  assistant closed over a clip dropped focus on the rail and the clip stood
  still under it: the clip takes focus back whenever a cover goes. Back from a
  search result never opened before put focus on the microphone, on main too
  (twice in two there, never on a video already in the library): its card was
  disabled while the video was written in, and a disabled card gives focus away
  (`TvThumbnail`). A clip saved on another device, arriving under the remote,
  left the focused cover half below the screen.
  A saved clip opened, no longer saved and gone back from took its cover, and
  focus with it: below the first row nothing on the page had focus and the
  remote was dead but for Back. The cover in its place has it now
  (`SavedCovers`, by the shelves' own `rowEntryIndex`).
- **Tests**: `TvClipsRemoteTest` (each key, each layer Back takes away),
  `TvClipShelfTest` (the remote's place on coming back), `TvClipsScreenTest`,
  `TvSavedClipsFocusTest`, `TvSearchFocusTest`, `TvHomeViewModelTest`,
  `ClipDeckTest`, `ClipsViewModelTest`, `KeptClipViewsTest`.

## A clip on the television goes to the corner, and Like is one press away (2026-12-29)

Five things said by the household after an evening with it on the Chromecast.

- **Home flashed at the clip's black sides** as a cover was opened, and again on
  Back. The page slid and faded in as every page does, and its sides are bare
  black: Home's cards showed through them for about 0.1 s (recorded on the TV
  emulator, the sides' brightness 59.8 to 0.3 over 0.12 s). A clip's page comes
  and goes in one frame now (`cutsBetween`). Cut like that, the first frames had
  no picture at all: the cover is the shelf's own, already decoded
  (`rememberCardPicture`, taken out of the player's loading cover).
- **That was not the flash that was meant.** A recording of the television showed
  it: 80 ms into the clip its first frame was drawn over the whole 16:9 screen
  under the cover, then shrank. The view heard the clip's shape with the frame
  and was laid out a frame or two later. The server has always said the shape,
  so the view is given it as the clip is opened (`DeckClip.aspect`). The emulator
  is too quick to show it: with the player's word held back 200 ms, three first
  frames of eleven were drawn at 1920x1080 before, none of ten after. On a phone too.
- **The dark foot and the time line of a sideways clip were an upright one's
  width**, 552 of 1920 pixels in the test. They are the clip's (`wholeWidth`).
- **Like took a pause first.** Left and Right moved 5 s, so the buttons were only
  reached through OK. Either brings them now with the remote on Like, the clip
  playing on, and they go by themselves after 5 s. Moving in the clip is on the
  time line, below the buttons.
- **Back leaves the clip playing in the corner**, and OK held does the same, as
  for a video. It used to bring the rail and stop the clip. The corner's clip is
  a second `rememberClipSitting` over the same view model with one player
  (`ClipAlone`), so it goes on from the second it was left at and is told to the
  server as any viewing is. Two sittings over one view model means only the one
  that was on may say that a clip was left (`setShowing`, `leave`).
- **Focus dropped on the rail over a clip comes back to it at once.** Seen on the
  emulator: Down from the time line took the controls away from under the remote,
  Android gave focus to the page's first control, and that was the unseen rail,
  which then opened over the next clip.
- **Found in review and mended.** A page leaving after its clip went to the
  corner took the window's keep-screen-on flag from the corner's
  (`KeepScreenOn`, cleared only by the one that asked). A clip in the corner as
  another member was chosen could be told as that member's: a view goes out
  under the profile its view model was made for. One still in the corner as
  another cover was opened was not told at all. Back pressed before the clips'
  page answers for itself left "Now playing" on the rail with nothing behind it.
- **Tests**: `TvClipCornerTest`, `TvClipsRemoteTest`, `TvClipsScreenTest`,
  `RouteTransitionTest`, `ClipDeckTest`, `ClipsViewModelTest`; the foot's width
  and the rail red without their fixes.

## A clip goes to the corner without a break, and TikTok is Short videos (2026-12-29)

- **The corner showed the clip's first frame, then jumped.** The corner and the
  whole screen each had players of their own, so the clip was opened again at
  the second it had been left at, under its cover: about 0.6 s of the first
  frame in a recording of the emulator, and the same again on the way back. The
  players now go with the clip (`ClipRelay`, `ClipDeck.handOver`): the same
  picture, opened once, never paused.
- **The clip above was drawn over the one showing** for 0.2 s after the corner,
  and wherever a clip was opened below another. A pager lays the pieces of a
  page end to end, and a cover was two pieces, the shelf's copy and its own: the
  second of the page above landed on the screen. A cover is one node now.
- **Right brings a clip's buttons and Left puts them away**, as Back does, from
  any button and from the pause; with none up, Left does nothing. On the time
  line both still seek. The pause is reached by OK, or up from the time line.
- **The tab, its page and its switch say Short videos**, Video ngắn in
  Vietnamese, here and on the web. A shared link is still TikTok's.
- **Tests**: `TvClipCornerTest`, `TvClipCoverTest`, `TvClipsRemoteTest`; the
  cover red without its fix. Three round trips recorded frame by frame.

## One captions menu over a video and a clip (2026-12-30)

Asked for: the player's two buttons, narration and the translate glyph, become
one, the TikTok tab's bubble with the TikTok tab's menu; and while the voice is
on, a small red slider under its row that turns the video down.

- **One menu, built once** (`captionsMenu`, from a `CaptionsChoice` each screen
  makes: `captionsChoice`). The voice's row leaves the menu open
  (`MenuAction.staysOpen`), since the slider it brings is what comes next; every
  other row closes it, as does the bubble pressed again. The slider is the
  device's `duckLevel`, 0 to 100% of the video while the voice speaks, heard as
  it is dragged, the same number Settings has (which goes on to 200%).
- **iOS 26 cannot draw it.** A `UIMenu` holds no slider and closes at every
  press, and a Compose menu there is under the platform's discs and samples a
  recording without the video. So the menu is a `GlassPane` like the others:
  Compose lays it out and takes every touch, the platform paints it, over the
  other panes and cut at its edge (`NativeGlassPane.menu`, `NativeGlassItem.bar`
  for the lines and the slider). The corner menu of the TikTok tab, plain acts,
  is still the system's.
- **Subtitles are Off, Original, Vietnamese**, not a list of tracks
  (`subtitleLanguage`); the list stays in the gear's sheet. Vietnamese is
  offered on a video not translated yet: of 60 watched lately, 11 had English
  captions and no translation. Choosing it starts a pass with the voice off
  (`PassVoice.Unspoken`), and the lines show as they are written. A voice chosen
  with nothing reading the translation is recorded (`PUT
  /api/videos/{id}/translation`) and starts nothing.
- **Seen on the way.** Every line set at the left on iOS was centred again since
  the lit pill went under a glyph (0.3.32's tab bar): the pill fills the
  rectangle, so the stack that holds both decided. A slider at nothing left its
  last red behind, an item of no width never being told of. On Android the
  page's own words stood between the menu's below the picture, which is all the
  player records: the glass has a ground there now.
- **Tests.** `CaptionsMenuTest`, `VideoSubtitlesTest`, `CaptionsMenuTouchTest` (a
  finger on the panes, upright and sideways, where the menu scrolls), and new
  cases in `WatchTranslatedTrackTest` and `WatchTranslationStyleTest`.
- **Measured** on the iPhone 16e simulator and the Android emulator: a video with
  its translation, one without (the first Vietnamese line within 12 s of
  choosing it), a Vietnamese clip and a foreign one. The voice against the
  lowered video has not been listened to: the Mac was muted.

## One dark menu, out of its button (2026-12-30)

Reported from the iPhone an hour after v0.3.33: the captions menu had lost the
system menu's animation, on the TikTok tab it lay over the buttons it opens
from, and beside it the corner's menu, still the system's, was another colour.

- **It grows from its button** (`MenuGlass` in `PlayerGlass.swift`), where it
  faded in. Taken from the system's menu, recorded at 60 frames a second on the
  simulator: a drop, round until it is half grown, a little past its size and
  back, its words coming into focus; closing, the same way in without the
  overshoot. The row the voice brings makes it taller on a spring.
- **On the TikTok tab it stands at the left of the capsule** (`MenuHost.beside`,
  `menuPlace`): feet level with its button's in the lower half of the screen,
  tops level in the upper. The bubble stays in sight to be pressed again.
- **The corner's menu is the same menu**, in the same type and the same dark
  glass. The system's (`SystemMenu`, `GlassItem(menu =)`, `pressItem`) had no
  other caller and is gone.
- A clearer glass and the system's popover, which can hold the system's slider,
  were looked at and put down at the household's word: the menu stays as it was.

## The views and the age under a video's title (2027-01-01)

Asked for as YouTube has it, on the phone, the TV and the web. Until now the
views and the date were in the description box only, and on the TV in its panel
only.

- **Phone and web**: a grey line under the title, "157K views • 3 days ago"
  (`titleMeta`, the rows' own `queueMeta`). The description box keeps the exact
  date and no longer repeats the views. The skeleton has the line too, or the
  page moved down by it as it arrived.
- **TV**: after the channel's name, on the line that was there, so nothing under
  it moves; white, for grey was lost over a bright scene.
- A part not known is left out, and a film says nothing there: its page has its
  year.

Seen on the phone and the TV emulator and in the browser, through a proxy that
lets no write reach the gateway. `TvPlayerClockTest` was red for today only: on
1 January the clock ends in "New Year", a word it did not know.

**A short video too** (the same day): the line stands under its title over the
clip, on the phone, the TV and the web, and goes and comes with the title. The
gateway had sent neither, so `viewCount` and `publishedAt` were added there
first; from a server without them nothing is drawn. Views are TikTok's as last
read, so a clip found a week ago may say less than TikTok does now.

## The clip stood still as its buttons came up on the television (2027-01-01)

Reported of short videos: the picture stops for under half a second when the
menu is shown. The fault the player had paid for before: `AnimatedVisibility`
built the buttons, the time line and the panels on the press that showed them,
and the picture is drawn on the thread that builds them.

- **Now built with the clip and hidden** (`Ready`, as the player's controls
  are): alpha 0, no semantics, focus barred. The captions' panel and the menu
  too, which ask the server for nothing until they are opened; the pages
  behind the menu are still built when they are opened.
- **What is hidden stays the last clip's** until it is asked for. Following
  every clip, it took the cost to the turn instead: 24 ms, from 10.
- Slowest frame on the UI thread, median of each round, TV emulator, old and
  new builds in turn, both compiled: buttons 24 to 27 ms, now 3 to 4; a panel
  15 to 16 ms, now 5 to 8 (before the last change); turning a clip 11 to 14 ms,
  now 13 to 17, the worst 32 to 35 and now 19 to 30.
- The phone's were already built ahead: 5 ms on the emulator.

**Installed on the Chromecast, not measured there**: it was in use. It was also running
uncompiled, having been opened while the last build was being compiled, which
makes any such stop longer. `TvClipsRemoteTest` holds both halves: built before
the press, and out of reach until it.

## The app updates itself (2027-01-02)

Asked for: a phone or a television that is a version behind says so and
installs the new one, as github.com/phantomptr/ps5upload does.

- **What it asks.** `latest.json`, a file attached to this repository's newest
  GitHub release, as the app opens and every 30 minutes while it is on the
  screen. The release's file and not `api.github.com`, which answers sixty
  questions an hour for the whole house. A check that fails says nothing except
  on the Update page, and waits for its next turn.
- **What is seen.** Settings has an Update row, first while a version waits and
  last otherwise. A phone also asks once per version (Update, Later), never over
  a video or a clip; a television, which several people share, shows a dot on
  Settings and nothing else.
- **Android and the television** download the APK once Update is pressed, go on
  from where a cut download stopped, check its SHA-256 and install it through a
  `PackageInstaller` session with the release's compile profile (`.dm`) in it.
- **An iPhone** opens the release's source in AltStore, or the IPA's address when
  nothing answers `altstore://`. The nightly Xcode install stays off.
- **The release** is described by `tools/release-manifest.py`, which writes
  `latest.json` and `altstore.json`. Every device is offered a release the
  moment it is the latest, so it is made as a draft and published once every
  file is attached.

Measured with two signed builds, 74 updating to 75, from a server on the Mac:

| | Android 14 TV emulator | Android 10 phone emulator |
|---|---|---|
| Android asked again | no | yes, its own dialog |
| assistant role, key filter, 20 s after | kept, filter bound | kept, filter bound |
| compiled as | `speed-profile`, `install-dm` | `speed-profile`, `install-dm` |

- CPU time of opening Home and eight presses of Down on the TV emulator, five
  runs each: 1,610-1,800 ms with nothing compiled, 1,060-1,110 ms as the update
  leaves it, 910-950 ms after `tools/tv-install.sh`'s `compile -m speed`. The
  libraries' profile names none of this app's code, so `baseline-prof.txt` names
  all of it.
- A download cut at 20 MB went on from byte 20,000,000. A file with the wrong
  SHA-256 is refused and thrown away. Saying no to the setting or to Android's
  dialog returns to the page as it was.
- The emulators opened Mytube again by themselves after the install, and only if
  it was in front when the install began: left for another app during the
  download, it was installed and nothing opened over that app. The Chromecast
  refused that start (below).
- Found in review: an abandoned session answers late, and its answer was taken
  for the one being installed.

**On the Chromecast** (Android 14, the same evening), from Update in Settings:
installed without a question, `speed-profile` by `install-dm`, the assistant role
still Mytube's 20 s after. The app was closed for about half a minute while
Android compiled it, and the viewer pressed it three times from the TV's home
before it opened, so the page now says how long. It did not open again by
itself: Android blocked that start (`BAL_BLOCK`). The emulators had the
key filter on and the Chromecast does not, which is most likely the difference.

Not tried: the AltStore link on a real iPhone, an update on the Xiaomi, and the
real remote's microphone on the Chromecast after its update. A version before
this one cannot update itself, so the first is installed by hand everywhere.
