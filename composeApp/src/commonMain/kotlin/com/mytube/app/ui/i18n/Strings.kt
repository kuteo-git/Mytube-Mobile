package com.mytube.app.ui.i18n

import androidx.compose.runtime.compositionLocalOf
import com.mytube.app.domain.model.ReleaseNotes

/**
 * Every word this app shows a person.
 *
 * ## Why an interface and not a key lookup
 *
 * The web side of this system spent a release learning that half-translating is
 * the failure mode, and built three guard layers against it. The first is typed
 * keys, so `t('nav.acount')` does not compile. This is the same idea taken one
 * step further: there are no keys at all. A string is a property, so **adding
 * one here breaks every language that has not supplied it**, at compile time,
 * with the compiler naming the class and the property.
 *
 * A resource file with keys can always be missing a key. An interface cannot.
 *
 * ## Why not Compose Resources
 *
 * Compose Multiplatform ships a string-resource mechanism, and it would work.
 * It also means XML, a code-generation step, and a lookup that fails at runtime
 * when a key is absent from one language — trading the guarantee above for a
 * familiar file format. The guarantee is worth more here.
 *
 * ## The rule this file exists to keep
 *
 * *"All source code, identifiers, comments and commit messages MUST be in
 * English"* — and separately, in-app copy is translated. English is the source:
 * every value in [EnglishStrings] is authored, and [VietnameseStrings] is a
 * translation kept beside it.
 *
 * A translation is **written, not converted**. Vietnamese drops the subject
 * wherever context carries it and English cannot, so carrying every "the" and
 * "it" across is the surest sign of a machine.
 */
interface Strings {

    // --- television clock --------------------------------------------------
    /** Seven weekday names, Sunday first. */
    val weekdays: List<String>
    /** Before noon: `AM` / `SA`. */
    val clockAm: String
    /** After noon: `PM` / `CH`. */
    val clockPm: String
    /** After a date of the lunar calendar. */
    val lunarSuffix: String
    /** A month said twice, on the second. */
    val lunarLeapMonth: String
    val lunarTet: String
    /** The first of January. */
    val newYear: String
    /** The fifteenth. */
    val lunarFullMoon: String

    // --- server setup ------------------------------------------------------
    val appName: String
    val setupSubtitle: String
    val serverAddressLabel: String
    val serverAddressHint: String
    val checkUntested: String
    val checkChecking: String
    val checkReachable: String
    val checkFailed: String
    val check: String
    val save: String

    // --- home --------------------------------------------------------------
    val noServerTitle: String
    val setTheAddress: String
    val couldNotReach: String
    val tryAgain: String
    val continueWatching: String
    val chipAll: String

    /** New uploads from followed channels, not yet watched. */
    val chipMissed: String
    val chipLive: String

    /** The last chip, which opens the More page rather than a feed. */
    val chipMore: String

    // --- the More page -----------------------------------------------------
    /** The More page's title, and the name of its row elsewhere. */
    val moreTitle: String
    /** The News row on the More page, and the title of the feed it opens. */
    val newsTitle: String
    /** The Live row on the More page, and the title of the feed it opens. */
    val liveTitle: String
    /** The Charts row on the More page. */
    val chartTitle: String
    /** One line under each row of the More page, saying what the row opens. */
    val newsSubtitle: String
    val liveSubtitle: String
    val chartSubtitle: String
    /** The chips on the Charts page, one per chart. */
    val chartTopVideos: String
    val chartDailyVideos: String
    val chartTopSongs: String
    /** The region pill on the Charts page. Each says its own name. */
    val chartVietnam: String
    val chartGlobal: String
    val chartUnitedStates: String
    /** Plays a chart from its first row, the rest as up next. */
    val chartPlayAll: String
    /** `Updated 2 hours ago`, given the relative phrase. */
    fun chartChecked(ago: String): String
    /** A row that was not on the previous chart. */
    val chartNew: String
    /** Read aloud for the movement marks, which are glyphs on screen. */
    fun chartUp(places: Int): String
    fun chartDown(places: Int): String
    val chartSame: String
    /** The television's Home shelf of Vietnam's chart, named whole: a shelf has no chips beside it. */
    val shelfChartDaily: String

    // --- television --------------------------------------------------------
    /** The question a shared screen asks before it knows whose evening it is. */
    val whoIsWatching: String
    /** The shelf of the ranked feed, which on a phone is the "All" chip. */
    val shelfRecommended: String
    /**
     * A topic shelf on the television's Home, which holds a quarter of other
     * liked topics: YouTube's TV app's "… và các chủ đề khác". YouTube's own
     * categories are named in this language; the library's own labels as they are.
     */
    fun topicShelf(topic: String): String
    val shelfMostWatchedChannels: String
    /** Under a channel on Home's channels shelf: it has posted since it was last watched. */
    val channelHasNew: String
    /** The card at the end of the television's Home that mixes it afresh. */
    val refreshHome: String
    /** The panel holding a video's description, beside the picture. */
    val description: String
    /** The on-screen keyboard's space bar. */
    val keySpace: String
    /** The on-screen keyboard's delete-one-letter key, for a screen reader. */
    val keyBackspace: String
    /** The microphone beside the search box, for a screen reader. */
    val voiceSearch: String
    /** Shown when a topic or Live has nothing in it. */
    val nothingHere: String
    /** A channel YouTube says does not exist, opened from a link to it. */
    val channelMissing: String
    val channelMissingDetail: String

    // --- watch -------------------------------------------------------------
    val couldNotPlay: String
    /** Under [couldNotPlay] when the player gave no reason of its own. */
    val couldNotPlayDetail: String
    /** The refusal alert's one button: it leaves the video. */
    val refusalOk: String
    /** Under [upcomingTitle] in the refusal alert, which leaves rather than waits. */
    val upcomingComeBack: String
    val upcomingTitle: String
    val upcomingDetail: String
    val unavailableTitle: String

    /**
     * Why YouTube refused, in words rather than in a wire token.
     *
     * The reason arrives as `members_only`, `private`, `removed` or something
     * else, and it was being printed raw under the title — a viewer reading
     * "members_only" learns that something went wrong and nothing about what.
     * These are the web app's own four sentences, carried across rather than
     * rewritten, so a household that has read the explanation once on a laptop
     * meets the same explanation on a phone.
     */
    val unavailableMembersOnly: String
    val unavailablePrivate: String
    val unavailableRemoved: String
    val unavailableGeneric: String

    /** Over the picture while the first bytes are still arriving. */
    val loadingVideo: String

    /** The two levels and the voice, in the player's settings sheet. */
    val voiceLevel: String
    val videoLevelWhileSpeaking: String
    val voiceName: String
    val voiceNameHint: String
    /** The household's default voice as a choice; [name] empty when unknown. */
    fun householdVoice(name: String): String
    val deviceVoiceHint: String
    val otherVoice: String
    val voiceNotListed: String
    val playSample: String
    val stopSample: String
    val sampleFailed: String
    val play: String
    val pause: String
    val back: String
    /** On the double-tap ripple. Takes the total, which grows as taps repeat. */
    fun seconds(count: Int): String
    val like: String
    val dislike: String
    val saveVideo: String
    val savedVideo: String

    /**
     * Taking a video off the shelf, said on the shelf itself.
     *
     * The same action as [saveVideo] and a different word, because the row it is
     * on is a different claim: in a feed the menu offers to keep something, and
     * on the saved shelf every row is already kept — so an item reading "Saved"
     * there states what is already true and gives no verb to press. Reported
     * from the phone.
     */
    val removeFromSaved: String
    val subscribe: String
    val subscribed: String
    val upNext: String
    val close: String

    /**
     * Empty the search box, which is not the same as leaving the screen.
     *
     * Two marks on that row do different things — the circle beside the
     * field closes the screen and this one clears the query — and a reader
     * who cannot see them has only these words to tell them apart.
     */
    val clear: String

    // --- channel & search --------------------------------------------------
    /** "videos", after a count. */
    val videos: String
    /** The channel page's Videos tab — a title, not the count noun [videos]. */
    val videosTab: String
    val searchHint: String
    val noResults: String
    val noResultsDetail: String
    val searchPrompt: String
    /** The heading over Home's videos on the search page, before and under an empty answer. */
    val suggestedVideos: String
    /** Said under that heading when the upstream search itself failed. */
    val youtubeUnreachable: String

    // --- narration ---------------------------------------------------------
    val narration: String

    /** The translation control's name: the voice the translation is read in. */
    val translationStyle: String
    /** The background sweep's translation, by a local model. */
    val styleDraft: String
    val styleStandard: String
    val stylePlayful: String
    val styleCrude: String
    /** "Preparing 27/242" — the count is filled in by the caller. */
    fun narrationPreparing(done: Int, total: Int): String
    /** On the speaker's remote while the song plays as it is and its narration is made. */
    val castNarrationPreparing: String
    val castNarrationUnavailable: String
    val narrationFailed: String

    /** Over a broadcast, in place of the two timestamps. */
    val live: String

    val fullscreen: String
    val exitFullscreen: String
    val notInterested: String
    /** The gear on the control bar: what belongs to this video. */
    val settingsInPlayer: String
    val subtitles: String
    val off: String
    /** Beside a caption track's language when a machine wrote it: "EN (auto)". */
    val autoGenerated: String
    val autoplay: String
    val comments: String
    val noComments: String
    /** Under the comments read so far, when YouTube refused the next ones for now. */
    val moreCommentsRefused: String
    /** "1 reply" / "5 replies" — the button that unfolds a comment's replies. */
    fun replyCount(count: Int): String
    /** The same button once they are showing. */
    val hideReplies: String
    val subscribersShort: String
    val share: String
    val showMore: String
    val showLess: String
    /** "29 Aug 2026" / "29 thg 8, 2026" — the month is spelled, never numbered. */
    fun dateFormat(day: String, month: Int, year: String): String
    /** "Next: <title>" over the up-next rail. */
    fun nextUp(title: String): String
    val nothingQueued: String
    val allSources: String
    fun fromChannel(name: String): String
    val newBadge: String
    val playNext: String
    val playPrevious: String
    /** The heading over the household's members, on the avatar's sheet. */
    val profileTitle: String

    val savedTitle: String
    val noSaved: String
    val noSavedDetail: String

    // --- playlists ---------------------------------------------------------
    /** The Settings row, and the title of the screen behind it. */
    val playlists: String

    /**
     * The menu item on a card, and the title of the sheet it opens.
     *
     * "Save to playlist" rather than "Save", because the press no longer writes
     * one bit — it opens a question about which collections this belongs in.
     */
    val saveToPlaylist: String
    val newPlaylist: String
    val createPlaylist: String
    val savePlaylist: String
    /** Above Save when the library refused part of it; the rows show what it holds. */
    val someChangesNotSaved: String

    /** Taking a video off *this* playlist page, said on the page itself. */
    val removeFromPlaylist: String
    val renamePlaylist: String
    val deletePlaylist: String
    val deletePlaylistConfirm: String
    val noPlaylists: String
    val noPlaylistsDetail: String
    /** The channel page's Playlists tab, when the channel published none. */
    val noPlaylistsHere: String
    val noPlaylistsHereDetail: String
    val emptyPlaylist: String
    val emptyPlaylistDetail: String
    val playAll: String

    /** Play the collection in a random order. */
    val shufflePlay: String
    val cancel: String

    /** "videos", after a count, on a playlist card. */
    fun playlistCount(count: Int): String

    // --- navigation --------------------------------------------------------
    val navHome: String
    val navSettings: String
    val search: String

    // --- subscriptions -----------------------------------------------------
    val subscriptionsTitle: String

    /** What the Settings row for subscriptions says under its name. */
    val subscriptionsDetail: String
    /** The Settings row that opens the playlists, under Profile. */
    val playlistsDetail: String
    /** Shown when this member follows nothing yet. */
    val noSubscriptions: String
    val noSubscriptionsDetail: String
    /** The search field over the subscriptions list. */
    val searchChannels: String
    /** Shown when a search leaves no subscription. */
    val noChannelsMatch: String
    val noChannelsMatchDetail: String
    /** "subscribers", after a count. */
    val subscribers: String

    // --- history -----------------------------------------------------------
    val historyTitle: String

    /** The television's rail: history, playlists and Saved together, as YouTube's TV app has them. */
    val libraryTitle: String
    /** What the History row in Settings says under its name. */
    val historyDetail: String
    val noHistory: String
    val noHistoryDetail: String

    // --- settings ----------------------------------------------------------
    val settingsServer: String
    /** The Plex row and page: the household's films come from it. */
    val settingsPlex: String
    val plexNotSet: String
    val plexSubtitle: String
    val plexAddressLabel: String
    val plexTokenLabel: String
    /** Which address goes in, under its field: the gateway's view of Plex, not the phone's. */
    val plexAddressHint: String
    /** The token field's placeholder once one is saved; the token itself never comes back. */
    val plexTokenSaved: String
    /** Where to find a Plex token, under its field. */
    val plexTokenHint: String
    val plexConnected: String
    val plexNotAnswering: String
    val plexRefusedAddress: String
    val plexRefusedToken: String
    val plexUnreachable: String
    val plexDisconnect: String
    /** The Profile row in Settings, which used to be the avatar in the bar. */
    val settingsProfile: String
    val settingsLanguage: String
    val settingsEffects: String
    val settingsEffectsDetail: String
    val settingsEffectsUnavailable: String

    /** The name of each language, always written in that language. */
    val languageEnglish: String
    val languageVietnamese: String

    // --- units -------------------------------------------------------------
    /** "views", after a count. */
    val views: String

    /**
     * Relative time, as two shapes rather than one shape with a substituted
     * word.
     *
     * English marks the past *before* the unit — "3 days ago" — and Vietnamese
     * *after* the phrase — "3 ngày trước". A single template with a translated
     * word produces the thing that makes a translation read as a machine's. The
     * web app records the same conclusion, and the plural is why: it appended an
     * "s" and printed "3 ngàys trước" in a language with no plural.
     */
    fun relative(value: Int, unit: TimeUnit): String
    val justNow: String

    /**
     * The scale suffixes, thousand / million / billion.
     *
     * A property rather than a hard-coded table in the formatter, because this
     * is exactly where the web app's version went wrong: its formatters carried
     * English *grammar*, appending an "s" in a language that has no plural, and
     * produced "3 ngàys trước" on every card. The unit belongs to the language.
     */
    val thousandSuffix: String
    val millionSuffix: String
    val billionSuffix: String

    // --- casting to the household's speakers ---------------------------------
    val castButton: String
    val castPickerTitle: String
    val castPickerEmpty: String
    val castKindR1: String
    val castKindGoogle: String
    fun castPlayingOn(device: String): String
    fun castLoadingOn(device: String): String
    fun castPausedOn(device: String): String
    val castPlay: String
    val castPause: String
    val castNext: String
    val castVolume: String
    val castHandoff: String
    val castQueue: String
    val nowPlaying: String
    fun queueReorder(title: String): String
    fun queueRemove(title: String): String
    val castClose: String
    val castOpenRemote: String
    val castQueueReloaded: String
    val castOffline: String
    val castLive: String
    val castFailed: String
    val castTakenOver: String
    val castStoppedOnDevice: String
    val castDeviceOffline: String
    val castQueueFailed: String
    val castReplaced: String
    // The Films tab: the household's Plex.
    val navFilms: String
    val filmsContinue: String
    val filmsMovies: String
    val filmsShows: String
    val filmsSearchHint: String
    val filmsNoMatch: String
    /** A library's row of the films Plex gives no genre. */
    val filmsOtherGenre: String
    val filmsNoLibrary: String
    val filmsNoLibraryDetail: String
    val filmsEmpty: String
    val filmsEmptyDetail: String
    val filmsSeeAll: String
    val filmPlay: String
    val filmResume: String
    /** "S2 · E3": an episode's place in its show. */
    fun episodeCode(season: Int, number: Int): String
    fun filmSeason(number: Int): String
    fun filmSeasons(count: Int): String
    fun filmEpisodes(count: Int): String
    fun filmUnwatched(count: Int): String
    /** A length in hours and minutes: "2h 16m". */
    fun filmLength(seconds: Int): String
    val filmMarkWatched: String
    val filmMarkUnwatched: String
    val filmWatched: String
    val filmDelete: String
    fun filmDeleteTitle(title: String): String
    val filmDeleteDetail: String
    val filmDeleteFailed: String
    val fromYouTube: String
    val filmCast: String
    val filmDirectedBy: String
    val filmTechnical: String
    val filmVideoTrack: String
    val filmAudioTracks: String
    val filmQuality: String
    val filmQualityOriginal: String
    val filmAudio: String
    // Rating sources are names, the same in every language.
    val ratingImdb: String
    val ratingCritics: String
    val ratingAudience: String
    val ratingTmdb: String

    // --- the search agent ----------------------------------------------------
    val agentHint: String
    val agentListening: String
    val agentThinking: String
    val agentFailed: String
    /** Said under an answer the model was too slow for: the words were searched as typed. */
    val agentFallback: String
    fun agentFilmFound(name: String): String
    fun agentFilmMissing(name: String): String
    fun agentChannelMissing(name: String): String
    val agentNothing: String
    val agentSeeMore: String
    val agentPlayAll: String
    val agentSave: String
    fun agentSaved(title: String): String
    val agentSaveFailed: String
    val agentSend: String
    val agentMicRefused: String
    val agentResume: String
    fun agentCount(count: Int): String
    /** Something to ask at this hour (0–23), for the empty overlay. */
    fun agentSuggestions(hour: Int): List<String>
    val agentFromLibrary: String
    val agentFromHistory: String
    val agentFromChart: String

    /** A passage found in a video's captions: where it is said. */
    fun agentSaysAt(time: String): String

    /** A channel card's kind, first on its grey line. */
    val agentChannel: String

    /** How many of the library's videos on the topic are the channel's. */
    fun agentChannelVideos(count: Int): String
    val agentFilm: String

    /** The watch page's button that asks the agent about the video. */
    val agentAskVideo: String

    /** The field's hint over a video. */
    val agentVideoHint: String

    /** What to ask about any video, first and last on the chips around the video's own questions. */
    val agentVideoFirstChips: List<String>
    val agentVideoLastChips: List<String>

    /** The heading of a video's chapters. */
    val videoChapters: String
    val settingsAgentSearch: String
    val settingsAgentSearchDetail: String
    // This app's own updates.
    val settingsUpdate: String
    fun updateVersion(version: String): String
    fun updateReady(version: String): String
    val updateNewest: String
    val updateCheck: String
    val updateCheckFailed: String
    val updateNow: String
    val updateLater: String
    /** What pressing Update does, on Android and on an iPhone, which only AltStore can update. */
    val updateHowAndroid: String
    val updateHowIphone: String
    fun updateDownloading(percent: Int): String
    val updateInstalling: String
    val updateConfirm: String
    val updateNeedsPermission: String
    val updateDownloadFailed: String
    val updateDamaged: String
    /** [reason] is the system's own words, empty when it gave none. */
    fun updateRefused(reason: String): String
    val updateNothingOpened: String
    /** The release's notes in this language, in the other when it has none. */
    fun releaseNotes(notes: ReleaseNotes): String

    val settingsMiniPlayer: String
    val settingsMiniPlayerDetail: String
    /** The rail's menu on the video in the television's corner. */
    val turnVideoOff: String
    val tvAgentHint: String
    val tvAgentHearing: String
    val tvAgentNotHeard: String
    val tvAgentType: String

    /** The TikTok tab, and the pages its corner button opens. */
    val navClips: String
    val clipsMenu: String
    /** The tab's name over its menu on a television. */
    val clipsTitle: String
    /** The subtitles and the voice together, as one button. */
    val clipsCaptionsTitle: String
    /** The clips to pick from on a television's Home. */
    val clipsShelf: String
    /** The subtitles in the language a clip is spoken in. */
    val clipsOriginalWords: String
    val clipsAsking: String
    val clipsAllSeen: String
    val clipsAllSeenDetail: String
    val clipsThatIsAll: String
    val clipsSavedTitle: String
    val clipsNoSaved: String
    val clipsNoSavedDetail: String
    val clipsFollowedTitle: String
    val clipsNoFollowed: String
    val clipsNoFollowedDetail: String
    val clipsGenresTitle: String
    val clipsGenresDetail: String
    val clipsRegionsTitle: String
    val clipsRegionsDetail: String
    val follow: String
    val following: String
    val settingsClips: String
    val settingsClipsDetail: String

    /** A genre of clips by the server's key; the key itself for one this app does not know. */
    fun clipGenre(key: String): String

    /** A country clips come from, the same way. */
    fun clipRegion(key: String): String
}

/** The units a relative time is expressed in, largest first. */
enum class TimeUnit(val seconds: Long) {
    Year(31_536_000),
    Month(2_592_000),
    Week(604_800),
    Day(86_400),
    Hour(3_600),
    Minute(60),
}

object EnglishStrings : Strings {
    override val weekdays = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
    override val clockAm = "AM"
    override val clockPm = "PM"
    override val lunarSuffix = "AL"
    override val lunarLeapMonth = "Leap"
    override val lunarTet = "Tết"
    override val newYear = "New Year"
    override val lunarFullMoon = "Full moon"
    override val appName = "Mytube"
    override val setupSubtitle = "The address of the Mac at home, on this wifi."
    override val serverAddressLabel = "Server address"
    override val serverAddressHint = "http:// is added for you if you leave it out."
    override val checkUntested = serverAddressHint
    override val checkChecking = "Looking for the library…"
    override val checkReachable = "Found it."
    override val checkFailed = "Nothing answered there. Check the address, and that the Mac is awake."
    override val check = "Check"
    override val save = "Save"

    override val noServerTitle = "No server yet"
    override val setTheAddress = "Set the address"
    override val couldNotReach = "Could not reach the library"
    override val tryAgain = "Try again"
    override val continueWatching = "Continue watching"
    override val chipAll = "All"
    override val chipMissed = "Missed"
    override val chipLive = "Live"
    override val chipMore = "More"
    override val moreTitle = "More"
    override val newsTitle = "News"
    override val liveTitle = "Live"
    override val chartTitle = "Charts"
    override val newsSubtitle = "News and politics from the library"
    override val liveSubtitle = "Broadcasts on air now"
    override val chartSubtitle = "YouTube's top music videos and songs"
    override val chartTopVideos = "Top videos"
    override val chartDailyVideos = "Daily"
    override val chartTopSongs = "Top songs"
    override val chartVietnam = "Vietnam"
    override val chartGlobal = "Global"
    override val chartUnitedStates = "United States"
    override val chartPlayAll = "Play all"
    override fun chartChecked(ago: String) = "Updated $ago"
    override val chartNew = "NEW"
    override fun chartUp(places: Int) = "Up $places"
    override fun chartDown(places: Int) = "Down $places"
    override val chartSame = "No change"
    override val shelfChartDaily = "Today's music videos in Vietnam"
    override val whoIsWatching = "Who's watching?"
    override val shelfRecommended = "Recommended"
    override fun topicShelf(topic: String) = "$topic and more"
    override val shelfMostWatchedChannels = "Channels you watch most"
    override val channelHasNew = "New videos"
    override val refreshHome = "Refresh"
    override val description = "Description"
    override val keySpace = "Space"
    override val keyBackspace = "Delete"
    override val voiceSearch = "Search by voice"
    override val nothingHere = "Nothing here"
    override val channelMissing = "This channel isn't on YouTube"
    override val channelMissingDetail = "It may have been removed, or the link names no channel."

    override val couldNotPlay = "Could not play this"
    override val couldNotPlayDetail = "This video cannot be opened right now."
    override val refusalOk = "OK"
    override val upcomingComeBack = "Open it again once it has begun."
    override val upcomingTitle = "Not started yet"
    override val upcomingDetail = "It will begin playing on its own."
    override val unavailableTitle = "YouTube will not hand this over"
    override val unavailableMembersOnly =
        "This video is members-only on YouTube. Join the channel there to watch " +
            "it — it cannot be fetched into the library."
    override val unavailablePrivate =
        "This video is private on YouTube, so it cannot be fetched."
    override val unavailableRemoved =
        "This video has been removed from YouTube, so it cannot be fetched."
    override val unavailableGeneric =
        "YouTube will not hand this video over, so it cannot be fetched."
    override val loadingVideo = "Loading video…"
    override val voiceLevel = "Voice volume"
    override val videoLevelWhileSpeaking = "Video volume while speaking"
    override val voiceName = "Voice"
    override val voiceNameHint = "The name your speech service uses"
    override fun householdVoice(name: String) = if (name.isEmpty()) "Default" else "Default ($name)"
    override val deviceVoiceHint = "This device's voice. Until one is chosen, it reads in the server's default."
    override val otherVoice = "Other…"
    override val voiceNotListed = "Not in the list"
    override val playSample = "Play sample"
    override val stopSample = "Stop sample"
    override val sampleFailed = "Could not play the sample"
    override val play = "Play"
    override val pause = "Pause"
    override val back = "Back"
    override fun seconds(count: Int) = "$count seconds"
    override val like = "Like"
    override val dislike = "Dislike"
    override val saveVideo = "Save"
    override val savedVideo = "Saved"
    override val removeFromSaved = "Remove"
    override val subscribe = "Subscribe"
    override val subscribed = "Subscribed"
    override val upNext = "Up next"
    override val close = "Close"
    override val clear = "Clear"

    override val videos = "videos"
    override val videosTab = "Videos"
    override val searchHint = "Search YouTube"
    override val noResults = "Nothing here matches"
    override val noResultsDetail = "Try fewer words, or the name of the channel."
    override val searchPrompt = "Search YouTube for a video or a channel."
    override val suggestedVideos = "Suggested videos"
    override val youtubeUnreachable = "Could not reach YouTube"

    override val narration = "Vietnamese voice"
    override val translationStyle = "Translation"
    override val styleDraft = "Draft"
    override val styleStandard = "Standard"
    override val stylePlayful = "Playful"
    override val styleCrude = "Crude"
    override fun narrationPreparing(done: Int, total: Int) = "Preparing $done/$total"
    override val castNarrationPreparing = "Preparing the Vietnamese voice…"
    override val castNarrationUnavailable = "No Vietnamese voice for this one"
    override val narrationFailed = "The voice could not be prepared"

    // Kept in English in both dictionaries: it is what every player and every
    // television calls a broadcast, the same reasoning as the Live chip.
    override val live = "LIVE"
    override val fullscreen = "Fullscreen"
    override val exitFullscreen = "Exit fullscreen"
    override val notInterested = "Not interested"
    override val settingsInPlayer = "Settings"
    override val subtitles = "Subtitles"
    override val off = "Off"
    override val autoGenerated = "auto"
    override val autoplay = "Autoplay"
    override val comments = "Comments"
    override val noComments = "No comments yet"
    override val moreCommentsRefused = "YouTube isn’t giving more comments right now."
    override fun replyCount(count: Int) =
        if (count == 1) "1 reply" else "$count replies"
    override val hideReplies = "Hide replies"
    override val subscribersShort = "subscribers"
    override val share = "Share"
    override val showMore = "...more"
    override val showLess = "Show less"
    override fun dateFormat(day: String, month: Int, year: String): String {
        val months = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
        )
        return "$day ${months.getOrElse(month - 1) { "" }} $year"
    }
    override fun nextUp(title: String) = "Next: $title"
    override val nothingQueued = "Nothing queued"
    override val allSources = "All"
    override fun fromChannel(name: String) = "From $name"
    override val newBadge = "New"
    override val playNext = "Next video"
    override val playPrevious = "Previous video"
    override val profileTitle = "Who is watching?"
    override val savedTitle = "Saved"
    override val playlists = "Playlists"
    override val saveToPlaylist = "Save to playlist"
    override val newPlaylist = "New playlist"
    override val createPlaylist = "Create"
    override val savePlaylist = "Save"
    override val someChangesNotSaved = "Some changes were not saved"
    override val removeFromPlaylist = "Remove from playlist"
    override val renamePlaylist = "Rename"
    override val deletePlaylist = "Delete playlist"
    override val deletePlaylistConfirm = "Delete this playlist? The videos stay in the library."
    override val noPlaylists = "No playlists yet"
    override val noPlaylistsDetail =
        "The menu on any video offers to save it to a playlist, and a new one can be named there."
    override val noPlaylistsHere = "No playlists"
    override val noPlaylistsHereDetail = "This channel has not published any playlists."
    override val emptyPlaylist = "Nothing in here yet"
    override val emptyPlaylistDetail =
        "Videos saved to this playlist appear here, in the order they were added."
    override val playAll = "Play all"
    override val shufflePlay = "Shuffle"
    override val cancel = "Cancel"
    override fun playlistCount(count: Int) = if (count == 1) "1 video" else "$count videos"
    override val noSaved = "Nothing saved yet"
    override val noSavedDetail =
        "Saving a video keeps its file on the disk when the library runs out of room."

    override val navHome = "Home"
    override val navSettings = "Settings"
    override val search = "Search"

    override val subscriptionsTitle = "Subscriptions"
    override val subscriptionsDetail = "The channels this household follows"
    override val playlistsDetail = "Your playlists and Saved"
    override val noSubscriptions = "You do not follow any channels yet"
    override val noSubscriptionsDetail =
        "Channels you subscribe to on YouTube arrive here on the next account scan."
    override val searchChannels = "Search channels"
    override val noChannelsMatch = "No channel matches"
    override val noChannelsMatchDetail = "Try part of the channel's name, with or without accents."
    override val subscribers = "subscribers"

    override val historyTitle = "Watch history"
    override val libraryTitle = "Library"
    override val historyDetail = "Everything this member has played, newest first."
    override val noHistory = "Nothing watched yet"
    override val noHistoryDetail = "Videos you play show up here, most recent first."

    override val settingsServer = "Server address"
    override val settingsPlex = "Plex"
    override val plexNotSet = "Not set"
    override val plexSubtitle = "The household's films come from Plex. Films appears on the tab bar once Plex answers."
    override val plexAddressLabel = "Plex address"
    override val plexTokenLabel = "Plex token"
    override val plexAddressHint = "The address the Mytube server reaches Plex at, port 32400. Plex on the same Mac as the server: http://127.0.0.1:32400. On another machine: that machine's address on the house network."
    override val plexTokenSaved = "•••• saved"
    override val plexTokenHint = "In Plex Web, open a film's ⋯ → Get Info → View XML: the token is the end of the address, after X-Plex-Token="
    override val plexConnected = "Connected"
    override val plexNotAnswering = "Saved, but Plex is not answering"
    override val plexRefusedAddress = "The address must start with http:// or https://"
    override val plexRefusedToken = "Plex refused this token"
    override val plexUnreachable = "Plex did not answer at this address"
    override val plexDisconnect = "Disconnect"
    override val settingsProfile = "Profile"
    override val settingsLanguage = "Language"
    override val settingsEffects = "Glass and blur"
    override val settingsEffectsDetail = "Blur, glass and the picture's reflection"
    override val settingsEffectsUnavailable = "This device cannot blur"
    override val languageEnglish = "English"
    override val languageVietnamese = "Tiếng Việt"

    override val views = "views"

    override fun relative(value: Int, unit: TimeUnit): String {
        val word = when (unit) {
            TimeUnit.Year -> "year"
            TimeUnit.Month -> "month"
            TimeUnit.Week -> "week"
            TimeUnit.Day -> "day"
            TimeUnit.Hour -> "hour"
            TimeUnit.Minute -> "minute"
        }
        return "$value $word${if (value > 1) "s" else ""} ago"
    }

    override val justNow = "just now"
    override val thousandSuffix = "K"
    override val millionSuffix = "M"
    override val billionSuffix = "B"

    override val castButton = "Cast to a speaker"
    override val castPickerTitle = "Play on a speaker"
    override val castPickerEmpty = "No speaker is answering right now."
    override val castKindR1 = "R1 speaker"
    override val castKindGoogle = "Google speaker"
    override fun castPlayingOn(device: String) = "Playing on $device"
    override fun castLoadingOn(device: String) = "Starting on $device…"
    override fun castPausedOn(device: String) = "Paused on $device"
    override val castPlay = "Play"
    override val castPause = "Pause"
    override val castNext = "Next"
    override val castVolume = "Volume"
    override val castHandoff = "Stop casting"
    override val castQueue = "Up next on the speaker"
    override val nowPlaying = "Now playing"
    override fun queueReorder(title: String) = "Drag $title to another place"
    override fun queueRemove(title: String) = "Remove $title"
    override val castClose = "Close"
    override val castOpenRemote = "Open the remote"
    override val castQueueReloaded = "Someone else changed the queue. It has been reloaded."
    override val castOffline = "The speaker is not answering."
    override val castLive = "A broadcast cannot be cast."
    override val castFailed = "The speaker did not respond."
    override val castTakenOver = "The speaker switched to another source."
    override val castStoppedOnDevice = "Playback was stopped on the speaker."
    override val castDeviceOffline = "The speaker stopped answering."
    override val castQueueFailed = "The speaker could not play this queue."
    override val castReplaced = "Someone else started playing on this speaker."
    override val navFilms = "Films"
    override val filmsContinue = "Continue watching"
    override val filmsSearchHint = "Search films"
    override val filmsMovies = "Movies"
    override val filmsShows = "TV shows"
    override val filmsNoMatch = "No film matches"
    override val filmsOtherGenre = "Other"
    override val filmsNoLibrary = "No film library"
    override val filmsNoLibraryDetail = "The server has no Plex to read films from."
    override val filmsEmpty = "The library is empty"
    override val filmsEmptyDetail = "Films added to Plex appear here. Pull down to look again."
    override val filmsSeeAll = "See all"
    override val filmPlay = "Play"
    override val filmResume = "Resume"
    override fun episodeCode(season: Int, number: Int) = "S$season · E$number"
    override fun filmSeason(number: Int) = "Season $number"
    override fun filmSeasons(count: Int) = if (count == 1) "1 season" else "$count seasons"
    override fun filmEpisodes(count: Int) = if (count == 1) "1 episode" else "$count episodes"
    override fun filmUnwatched(count: Int) = "$count unwatched"
    override fun filmLength(seconds: Int): String {
        val minutes = (seconds + 30) / 60
        return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
    }
    override val filmMarkWatched = "Mark as watched"
    override val filmMarkUnwatched = "Mark as unwatched"
    override val filmWatched = "Watched"
    override val filmDelete = "Delete"
    override fun filmDeleteTitle(title: String) = "Delete “$title”?"
    override val filmDeleteDetail = "Its file is deleted from the server's disk. This cannot be undone."
    override val filmDeleteFailed = "Could not delete it. Is “Allow media deletion” on in Plex?"
    override val fromYouTube = "From YouTube"
    override val filmCast = "Cast & crew"
    override val filmDirectedBy = "Director"
    override val filmTechnical = "Technical info"
    override val filmVideoTrack = "Video"
    override val filmAudioTracks = "Audio"
    override val filmQuality = "Quality"
    override val filmQualityOriginal = "Original"
    override val filmAudio = "Audio"
    override val ratingImdb = "IMDb"
    override val ratingCritics = "Rotten Tomatoes"
    override val ratingAudience = "Audience"
    override val ratingTmdb = "TMDB"

    override val agentHint = "Watch something?"
    override val agentListening = "Listening…"
    override val agentThinking = "Looking…"
    override val agentFailed = "Couldn’t reach the agent."
    override val agentFallback = "Searched for your words as they are."
    override fun agentFilmFound(name: String) = "“$name” is in the library."
    override fun agentFilmMissing(name: String) = "“$name” isn’t in the library."
    override fun agentChannelMissing(name: String) = "Couldn’t find the channel “$name”."
    override val agentNothing = "Nothing came up."
    override val agentSeeMore = "See more"
    override val agentPlayAll = "Play all"
    override val agentSave = "Save as playlist"
    override fun agentSaved(title: String) = "Saved as “$title”"
    override val agentSaveFailed = "Couldn’t save the playlist."
    override val agentSend = "Send"
    override val tvAgentHint = "Press the microphone on the remote and ask."
    override val tvAgentHearing = "Making out what you said…"
    override val tvAgentNotHeard = "Didn’t catch that. Press the microphone and say it again."
    override val tvAgentType = "Type instead"
    override val agentMicRefused = "The microphone isn’t allowed yet."
    override val agentResume = "Carry on watching"
    override fun agentCount(count: Int) = if (count == 1) "1 video" else "$count videos"
    override fun agentSuggestions(hour: Int) = when (hour) {
        in 5..10 -> listOf("Calm music for the morning", "Today’s news", "Something short to watch")
        in 11..13 -> listOf("Something funny for lunch", "What to cook today", "Music to relax")
        in 14..17 -> listOf("Music to focus", "New tech reviews", "A good documentary")
        in 18..21 -> listOf("A good film tonight", "Chill music for the evening", "Something funny")
        else -> listOf("Soft music to sleep", "A podcast before bed", "Rain sounds")
    }
    override val agentFromLibrary = "Library"
    override val agentFromHistory = "Watched"
    override val agentFromChart = "Chart"
    override fun agentSaysAt(time: String) = "Said at $time"
    override val agentChannel = "Channel"
    override fun agentChannelVideos(count: Int) = if (count == 1) "1 video on it" else "$count videos on it"
    override val agentFilm = "Film"
    override val agentAskVideo = "Ask"
    override val agentVideoHint = "Ask about this video"
    override val agentVideoFirstChips = listOf("Summary so far", "The most gripping part")
    override val agentVideoLastChips = listOf("What was just said?", "Chapters", "What do the comments say?", "Tell me the whole story")
    override val videoChapters = "Chapters"
    override val settingsAgentSearch = "Search agent"
    override val settingsAgentSearchDetail = "Ask in your own words. Off: the plain search page"
    override val settingsUpdate = "Update"
    override fun updateVersion(version: String) = "Version $version"
    override fun updateReady(version: String) = "Version $version is ready"
    override val updateNewest = "This is the newest version"
    override val updateCheck = "Check now"
    override val updateCheckFailed = "Could not ask GitHub for a new version"
    override val updateNow = "Update"
    override val updateLater = "Later"
    override val updateHowAndroid = "Mytube closes for about half a minute to install it, and what is playing stops"
    override val updateHowIphone = "AltStore opens: press Update there"
    override fun updateDownloading(percent: Int) = "Downloading… $percent%"
    override val updateInstalling = "Installing. Mytube closes: open it again in half a minute"
    override val updateConfirm = "Android asks whether to install it: agree, and it starts"
    override val updateNeedsPermission = "Allow Mytube to install apps in the setting that opened, then come back"
    override val updateDownloadFailed = "The download stopped. Press Update to carry on"
    override val updateDamaged = "The download was damaged. Press Update to try again"
    override fun updateRefused(reason: String) =
        if (reason.isEmpty()) "This device did not install the update" else "This device did not install the update: $reason"
    override val updateNothingOpened = "AltStore did not open, and nor did the download"
    override fun releaseNotes(notes: ReleaseNotes) = notes.english.ifEmpty { notes.vietnamese }

    override val settingsMiniPlayer = "Mini player"
    override val settingsMiniPlayerDetail = "Back, or OK held, keeps the video playing in the corner. Off: Back stops it"
    override val turnVideoOff = "Turn video off"

    override val navClips = "Short videos"
    override val clipsMenu = "Saved, channels, genres, countries"
    override val clipsTitle = "Short videos"
    override val clipsCaptionsTitle = "Subtitles, voice"
    override val clipsShelf = "Short videos"
    override val clipsOriginalWords = "Original"
    override val clipsAsking = "Finding clips"
    override val clipsAllSeen = "No new clips right now"
    override val clipsAllSeenDetail = "New ones are being fetched and will appear here."
    override val clipsThatIsAll = "That is all of them"
    override val clipsSavedTitle = "Saved clips"
    override val clipsNoSaved = "No saved clips"
    override val clipsNoSavedDetail = "Press Save on a short video and it stays here, kept at home."
    override val clipsFollowedTitle = "Followed channels"
    override val clipsNoFollowed = "No channels followed"
    override val clipsNoFollowedDetail = "Follow a channel on a clip and its new clips come first."
    override val clipsGenresTitle = "Genres"
    override val clipsGenresDetail = "Most clips are from the genres ticked here. None ticked is all of them."
    override val clipsRegionsTitle = "Countries"
    override val clipsRegionsDetail = "Clips come from the countries ticked here, more of them from those watched longer. At least one stays ticked."
    override val follow = "Follow"
    override val following = "Following"
    override val settingsClips = "Short videos tab"
    override val settingsClipsDetail = "Short clips chosen for this profile"

    override fun clipRegion(key: String) = when (key) {
        "vn" -> chartVietnam
        "us" -> chartUnitedStates
        "kr" -> "South Korea"
        "jp" -> "Japan"
        else -> key
    }

    override fun clipGenre(key: String) = when (key) {
        "animation" -> "Animation"
        "entertainment" -> "Entertainment"
        "beauty" -> "Beauty"
        "games" -> "Games"
        "comedy" -> "Comedy"
        "life" -> "Everyday life"
        "drama" -> "Stories and drama"
        "fashion" -> "Fashion"
        "food" -> "Food and travel"
        "sport" -> "Sport"
        "animals" -> "Animals"
        "news" -> "News"
        "cars" -> "Cars"
        "knowledge" -> "Science and knowledge"
        "health" -> "Health"
        "tech" -> "Technology"
        "music" -> "Music"
        "trending" -> "Trending"
        else -> key
    }
}

object VietnameseStrings : Strings {
    override val weekdays = listOf("Chủ nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy")
    override val clockAm = "SA"
    override val clockPm = "CH"
    override val lunarSuffix = "AL"
    override val lunarLeapMonth = "Nhuận"
    override val lunarTet = "Tết"
    override val newYear = "Tết Tây"
    override val lunarFullMoon = "Rằm"
    override val appName = "Mytube"
    override val setupSubtitle = "Địa chỉ của máy Mac ở nhà, trong cùng wifi này."
    override val serverAddressLabel = "Địa chỉ máy chủ"
    override val serverAddressHint = "Không gõ http:// cũng được, tự thêm."
    override val checkUntested = serverAddressHint
    override val checkChecking = "Đang tìm thư viện…"
    override val checkReachable = "Thấy rồi."
    override val checkFailed = "Không có gì trả lời. Xem lại địa chỉ, và xem máy Mac đã bật chưa."
    override val check = "Kiểm tra"
    override val save = "Lưu"

    override val noServerTitle = "Chưa có máy chủ"
    override val setTheAddress = "Nhập địa chỉ"
    override val couldNotReach = "Không kết nối được tới thư viện"
    override val tryAgain = "Thử lại"
    override val continueWatching = "Xem tiếp"
    override val chipAll = "Tất cả"
    override val chipMissed = "Bỏ lỡ"
    // Kept in English: it is what every player and every television calls a
    // broadcast, and "trực tiếp" is longer than the chip it sits in.
    override val chipLive = "Live"
    override val chipMore = "Thêm"
    override val moreTitle = "Thêm"
    override val newsTitle = "Tin tức"
    override val liveTitle = "Live"
    override val chartTitle = "Bảng xếp hạng"
    override val newsSubtitle = "Tin tức và thời sự trong thư viện"
    override val liveSubtitle = "Những buổi phát trực tiếp đang diễn ra"
    override val chartSubtitle = "MV và bài hát hot nhất trên YouTube"
    override val chartTopVideos = "Top MV"
    override val chartDailyVideos = "Hằng ngày"
    override val chartTopSongs = "Top bài hát"
    override val chartVietnam = "Việt Nam"
    override val chartGlobal = "Toàn cầu"
    override val chartUnitedStates = "Mỹ"
    override val chartPlayAll = "Phát tất cả"
    override fun chartChecked(ago: String) = "Cập nhật $ago"
    override val chartNew = "MỚI"
    override fun chartUp(places: Int) = "Lên $places hạng"
    override fun chartDown(places: Int) = "Xuống $places hạng"
    override val chartSame = "Giữ hạng"
    override val shelfChartDaily = "MV hằng ngày Việt Nam"
    override val whoIsWatching = "Ai đang xem?"
    override val shelfRecommended = "Đề xuất"
    override fun topicShelf(topic: String) = "${youtubeCategoryVi[topic] ?: topic} và các chủ đề khác"
    override val shelfMostWatchedChannels = "Những kênh bạn xem nhiều nhất"
    override val channelHasNew = "Có video mới"
    override val refreshHome = "Làm mới"
    override val description = "Mô tả"
    override val keySpace = "Dấu cách"
    override val keyBackspace = "Xoá một chữ"
    override val voiceSearch = "Tìm bằng giọng nói"
    override val nothingHere = "Chưa có gì ở đây"
    override val channelMissing = "Kênh này không có trên YouTube"
    override val channelMissingDetail = "Kênh có thể đã bị xoá, hoặc đường dẫn không trỏ tới kênh nào."

    override val couldNotPlay = "Không phát được"
    override val couldNotPlayDetail = "Video này hiện không mở được."
    override val refusalOk = "OK"
    override val upcomingComeBack = "Đợi nó bắt đầu rồi mở lại nhé."
    override val upcomingTitle = "Chưa bắt đầu"
    override val upcomingDetail = "Tới giờ nó sẽ tự phát."
    override val unavailableTitle = "YouTube không cho lấy video này"
    override val unavailableMembersOnly =
        "Video này chỉ dành cho thành viên trên YouTube. Muốn xem thì tham gia " +
            "kênh bên đó — không tải về thư viện được."
    override val unavailablePrivate = "Video này để riêng tư trên YouTube nên không tải được."
    override val unavailableRemoved = "Video này đã bị gỡ khỏi YouTube nên không tải được."
    override val unavailableGeneric = "YouTube không cho lấy video này nên không tải được."
    override val loadingVideo = "Đang tải video…"
    override val voiceLevel = "Âm lượng giọng đọc"
    override val videoLevelWhileSpeaking = "Âm lượng video khi đang đọc"
    override val voiceName = "Giọng đọc"
    override val voiceNameHint = "Tên giọng mà dịch vụ đọc của bạn dùng"
    override fun householdVoice(name: String) = if (name.isEmpty()) "Mặc định" else "Mặc định ($name)"
    override val deviceVoiceHint = "Giọng của máy này. Chưa chọn thì đọc bằng giọng mặc định của server."
    override val otherVoice = "Khác…"
    override val voiceNotListed = "Không có trong danh sách"
    override val playSample = "Nghe thử"
    override val stopSample = "Dừng nghe thử"
    override val sampleFailed = "Không phát thử được"
    override val play = "Phát"
    override val pause = "Tạm dừng"
    override val back = "Quay lại"
    override fun seconds(count: Int) = "$count giây"
    override val like = "Thích"
    override val dislike = "Không thích"
    override val saveVideo = "Lưu"
    override val savedVideo = "Đã lưu"
    override val removeFromSaved = "Bỏ lưu"
    override val subscribe = "Đăng ký"
    override val subscribed = "Đã đăng ký"
    override val upNext = "Xem tiếp"
    override val close = "Đóng"
    override val clear = "Xoá"

    override val videos = "video"
    override val videosTab = "Video"
    override val searchHint = "Tìm trên YouTube"
    override val noResults = "Không có gì khớp"
    override val noResultsDetail = "Thử ít chữ hơn, hoặc gõ tên kênh."
    override val searchPrompt = "Tìm video hoặc kênh trên YouTube."
    override val suggestedVideos = "Video gợi ý"
    override val youtubeUnreachable = "Không tới được YouTube"

    override val narration = "Thuyết minh"
    override val translationStyle = "Bản dịch"
    override val styleDraft = "Nháp"
    override val styleStandard = "Chuẩn"
    override val stylePlayful = "Lầy"
    override val styleCrude = "Bựa"
    override fun narrationPreparing(done: Int, total: Int) = "Đang chuẩn bị $done/$total"
    override val castNarrationPreparing = "Đang chuẩn bị thuyết minh…"
    override val castNarrationUnavailable = "Bài này không có thuyết minh"
    override val narrationFailed = "Không chuẩn bị được giọng đọc"

    override val live = "LIVE"
    override val fullscreen = "Toàn màn hình"
    override val exitFullscreen = "Thoát toàn màn hình"
    override val notInterested = "Không quan tâm"
    override val settingsInPlayer = "Cài đặt"
    override val subtitles = "Phụ đề"
    override val off = "Tắt"
    override val autoGenerated = "tự động"
    override val autoplay = "Tự động phát"
    override val comments = "Bình luận"
    override val noComments = "Chưa có bình luận"
    override val moreCommentsRefused = "YouTube tạm thời chưa cho xem thêm bình luận."
    // No plural: Vietnamese does not inflect a noun for number, and the web
    // app's own version once printed "3 ngàys trước" by assuming it did.
    override fun replyCount(count: Int) = "$count phản hồi"
    override val hideReplies = "Ẩn phản hồi"
    override val subscribersShort = "người đăng ký"
    override val share = "Chia sẻ"
    override val showMore = "...thêm"
    override val showLess = "Thu gọn"
    // "29 thg 8, 2026" — the form ICU gives for vi-VN, and the one the web app
    // settled on rather than a table of month names.
    override fun dateFormat(day: String, month: Int, year: String) = "$day thg $month, $year"
    override fun nextUp(title: String) = "Tiếp theo: $title"
    override val nothingQueued = "Chưa có gì tiếp theo"
    override val allSources = "Tất cả"
    override fun fromChannel(name: String) = "Từ $name"
    override val newBadge = "Mới"
    override val playNext = "Video kế tiếp"
    override val playPrevious = "Video trước"
    override val profileTitle = "Ai đang xem?"
    override val savedTitle = "Đã lưu"
    override val playlists = "Playlist"
    override val saveToPlaylist = "Lưu vào playlist"
    override val newPlaylist = "Playlist mới"
    override val createPlaylist = "Tạo"
    override val savePlaylist = "Lưu"
    override val someChangesNotSaved = "Một số thay đổi chưa được lưu"
    override val removeFromPlaylist = "Bỏ khỏi playlist"
    override val renamePlaylist = "Đổi tên"
    override val deletePlaylist = "Xoá playlist"
    override val deletePlaylistConfirm = "Xoá playlist này? Video vẫn còn trong thư viện."
    override val noPlaylists = "Chưa có playlist nào"
    override val noPlaylistsDetail =
        "Menu trên mỗi video có mục lưu vào playlist, và có thể đặt tên playlist mới ngay ở đó."
    override val noPlaylistsHere = "Không có playlist"
    override val noPlaylistsHereDetail = "Kênh này chưa đăng playlist nào."
    override val emptyPlaylist = "Playlist này còn trống"
    override val emptyPlaylistDetail =
        "Video lưu vào playlist này sẽ hiện ở đây, theo thứ tự đã thêm."
    override val playAll = "Phát tất cả"
    override val shufflePlay = "Phát ngẫu nhiên"
    override val cancel = "Huỷ"
    // Vietnamese has no plural form, so one string covers both — the web app's
    // "3 ngàys trước" is what happens when a suffix travels between languages.
    override fun playlistCount(count: Int) = "$count video"
    override val noSaved = "Chưa lưu video nào"
    override val noSavedDetail = "Lưu một video là giữ file của nó lại khi ổ đĩa đầy."

    override val navHome = "Trang chủ"
    override val navSettings = "Cài đặt"
    override val search = "Tìm kiếm"

    override val subscriptionsTitle = "Kênh đăng ký"
    override val subscriptionsDetail = "Những kênh nhà này theo dõi"
    override val playlistsDetail = "Danh sách phát và Đã lưu"
    override val noSubscriptions = "Chưa theo dõi kênh nào"
    override val noSubscriptionsDetail =
        "Kênh bạn đăng ký trên YouTube sẽ về đây ở lần quét tài khoản kế tiếp."
    override val searchChannels = "Tìm kênh"
    override val noChannelsMatch = "Không có kênh nào khớp"
    override val noChannelsMatchDetail = "Thử gõ một phần tên kênh, có dấu hay không dấu đều được."
    override val subscribers = "người đăng ký"

    override val historyTitle = "Đã xem"
    override val libraryTitle = "Thư viện"
    override val historyDetail = "Mọi video người này đã mở, mới nhất lên trước."
    override val noHistory = "Chưa xem gì"
    override val noHistoryDetail = "Video bạn mở sẽ nằm ở đây, mới nhất lên trước."

    override val settingsServer = "Địa chỉ máy chủ"
    override val settingsPlex = "Plex"
    override val plexNotSet = "Chưa cài"
    override val plexSubtitle = "Phim của cả nhà lấy từ Plex. Tab Phim hiện ra khi Plex trả lời."
    override val plexAddressLabel = "Địa chỉ Plex"
    override val plexTokenLabel = "Token Plex"
    override val plexAddressHint = "Địa chỉ mà máy chủ Mytube gọi tới Plex, cổng 32400. Plex chạy cùng máy Mac với máy chủ: http://127.0.0.1:32400. Plex ở máy khác: địa chỉ của máy đó trong mạng nhà."
    override val plexTokenSaved = "•••• đã lưu"
    override val plexTokenHint = "Trong Plex Web, mở ⋯ của một phim → Get Info → View XML: token nằm cuối địa chỉ, sau X-Plex-Token="
    override val plexConnected = "Đã kết nối"
    override val plexNotAnswering = "Đã lưu, nhưng Plex không trả lời"
    override val plexRefusedAddress = "Địa chỉ phải bắt đầu bằng http:// hoặc https://"
    override val plexRefusedToken = "Plex từ chối token này"
    override val plexUnreachable = "Plex không trả lời ở địa chỉ này"
    override val plexDisconnect = "Ngắt kết nối"
    override val settingsProfile = "Người xem"
    override val settingsLanguage = "Ngôn ngữ"
    override val settingsEffects = "Kính và hiệu ứng mờ"
    override val settingsEffectsDetail = "Hiệu ứng mờ, kính và bóng phản chiếu của video"
    override val settingsEffectsUnavailable = "Thiết bị này không hỗ trợ hiệu ứng mờ"
    // Each language is named in its own words, always. Somebody who pressed the
    // wrong row is looking at an interface they cannot read, and "English"
    // written in English is the way back out.
    override val languageEnglish = "English"
    override val languageVietnamese = "Tiếng Việt"

    override val views = "lượt xem"

    override fun relative(value: Int, unit: TimeUnit): String {
        // No plural form of any of them, and the marker goes last.
        val word = when (unit) {
            TimeUnit.Year -> "năm"
            TimeUnit.Month -> "tháng"
            TimeUnit.Week -> "tuần"
            TimeUnit.Day -> "ngày"
            TimeUnit.Hour -> "giờ"
            TimeUnit.Minute -> "phút"
        }
        return "$value $word trước"
    }

    override val justNow = "vừa xong"

    // N / Tr / T — nghìn, triệu, tỷ. Taken from the web app's own table rather
    // than invented, so both clients abbreviate a view count the same way.
    override val thousandSuffix = "N"
    override val millionSuffix = "Tr"
    override val billionSuffix = "T"

    override val castButton = "Phát trên loa"
    override val castPickerTitle = "Phát trên loa"
    override val castPickerEmpty = "Chưa có loa nào trả lời."
    override val castKindR1 = "Loa R1"
    override val castKindGoogle = "Loa Google"
    override fun castPlayingOn(device: String) = "Đang phát trên $device"
    override fun castLoadingOn(device: String) = "Đang mở trên $device…"
    override fun castPausedOn(device: String) = "Đang tạm dừng trên $device"
    override val castPlay = "Phát"
    override val castPause = "Tạm dừng"
    override val castNext = "Bài tiếp"
    override val castVolume = "Âm lượng"
    override val castHandoff = "Ngắt cast"
    override val castQueue = "Sắp phát trên loa"
    override val nowPlaying = "Đang phát"
    override fun queueReorder(title: String) = "Kéo $title sang chỗ khác"
    override fun queueRemove(title: String) = "Xoá $title"
    override val castClose = "Đóng"
    override val castOpenRemote = "Mở điều khiển"
    override val castQueueReloaded = "Hàng đợi vừa bị người khác sửa, đã tải lại."
    override val castOffline = "Loa không trả lời."
    override val castLive = "Không phát livestream lên loa được."
    override val castFailed = "Loa không phản hồi."
    override val castTakenOver = "Loa đã chuyển sang nguồn khác."
    override val castStoppedOnDevice = "Nhạc đã bị dừng ngay trên loa."
    override val castDeviceOffline = "Loa không còn trả lời."
    override val castQueueFailed = "Loa không phát được hàng đợi này."
    override val castReplaced = "Có người khác vừa phát lên loa này."
    override val navFilms = "Phim"
    override val filmsContinue = "Tiếp tục xem"
    override val filmsSearchHint = "Tìm phim"
    override val filmsMovies = "Phim ảnh"
    override val filmsShows = "Chương trình TV"
    override val filmsNoMatch = "Không có phim nào khớp"
    override val filmsOtherGenre = "Khác"
    override val filmsNoLibrary = "Chưa có thư viện phim"
    override val filmsNoLibraryDetail = "Máy chủ chưa kết nối Plex để lấy phim."
    override val filmsEmpty = "Thư viện trống"
    override val filmsEmptyDetail = "Phim thêm vào Plex sẽ hiện ở đây. Kéo xuống để xem lại."
    override val filmsSeeAll = "Xem tất cả"
    override val filmPlay = "Phát"
    override val filmResume = "Xem tiếp"
    override fun episodeCode(season: Int, number: Int) = "P$season · T$number"
    override fun filmSeason(number: Int) = "Phần $number"
    override fun filmSeasons(count: Int) = "$count phần"
    override fun filmEpisodes(count: Int) = "$count tập"
    override fun filmUnwatched(count: Int) = "$count chưa xem"
    override fun filmLength(seconds: Int): String {
        val minutes = (seconds + 30) / 60
        return if (minutes >= 60) "${minutes / 60} giờ ${minutes % 60} phút" else "$minutes phút"
    }
    override val filmMarkWatched = "Đánh dấu đã xem"
    override val filmMarkUnwatched = "Đánh dấu chưa xem"
    override val filmWatched = "Đã xem"
    override val filmDelete = "Xoá"
    override fun filmDeleteTitle(title: String) = "Xoá “$title”?"
    override val filmDeleteDetail = "Tệp phim sẽ bị xoá khỏi ổ đĩa của máy chủ. Không thể hoàn tác."
    override val filmDeleteFailed = "Không xoá được. Plex đã bật “Cho phép xoá media” chưa?"
    override val fromYouTube = "Từ YouTube"
    override val filmCast = "Diễn viên & đoàn phim"
    override val filmDirectedBy = "Đạo diễn"
    override val filmTechnical = "Thông tin kỹ thuật"
    override val filmVideoTrack = "Hình"
    override val filmAudioTracks = "Âm thanh"
    override val filmQuality = "Chất lượng"
    override val filmQualityOriginal = "Gốc"
    override val filmAudio = "Âm thanh"
    override val ratingImdb = "IMDb"
    override val ratingCritics = "Rotten Tomatoes"
    override val ratingAudience = "Khán giả"
    override val ratingTmdb = "TMDB"

    override val agentHint = "Hôm nay xem gì?"
    override val agentListening = "Đang nghe…"
    override val agentThinking = "Đang tìm…"
    override val agentFailed = "Không hỏi được trợ lý."
    override val agentFallback = "Mình tìm đúng theo chữ bạn gõ."
    override fun agentFilmFound(name: String) = "Có “$name” trong thư viện."
    override fun agentFilmMissing(name: String) = "Thư viện chưa có “$name”."
    override fun agentChannelMissing(name: String) = "Không thấy kênh “$name”."
    override val agentNothing = "Không tìm thấy gì."
    override val agentSeeMore = "Xem thêm"
    override val agentPlayAll = "Phát tất cả"
    override val agentSave = "Lưu playlist"
    override fun agentSaved(title: String) = "Đã lưu “$title”"
    override val agentSaveFailed = "Không lưu được playlist."
    override val agentSend = "Gửi"
    override val tvAgentHint = "Bấm nút micro trên điều khiển rồi hỏi."
    override val tvAgentHearing = "Đang nghe rõ câu hỏi…"
    override val tvAgentNotHeard = "Chưa nghe rõ. Bấm nút micro rồi nói lại nhé."
    override val tvAgentType = "Gõ để tìm"
    override val agentMicRefused = "Chưa được dùng micro."
    override val agentResume = "Xem tiếp"
    override fun agentCount(count: Int) = "$count video"
    override fun agentSuggestions(hour: Int) = when (hour) {
        in 5..10 -> listOf("Nhạc nhẹ buổi sáng", "Tin tức hôm nay", "Video ngắn xem nhanh")
        in 11..13 -> listOf("Clip hài giờ nghỉ trưa", "Trưa nay nấu món gì", "Nhạc thư giãn")
        in 14..17 -> listOf("Nhạc tập trung làm việc", "Review công nghệ mới", "Phim tài liệu hay")
        in 18..21 -> listOf("Tối nay xem phim gì", "Nhạc chill buổi tối", "Video hài")
        else -> listOf("Nhạc êm dễ ngủ", "Podcast nghe trước khi ngủ", "Tiếng mưa")
    }
    override val agentFromLibrary = "Thư viện"
    override val agentFromHistory = "Đã xem"
    override val agentFromChart = "Bảng xếp hạng"
    override fun agentSaysAt(time: String) = "Nói ở phút $time"
    override val agentChannel = "Kênh"
    override fun agentChannelVideos(count: Int) = "$count video về chủ đề này"
    override val agentFilm = "Phim"
    override val agentAskVideo = "Hỏi"
    override val agentVideoHint = "Hỏi về video này"
    override val agentVideoFirstChips = listOf("Tóm tắt tới đây", "Đoạn nào gay cấn nhất")
    override val agentVideoLastChips = listOf("Vừa nói gì vậy?", "Mục lục", "Bình luận nói gì", "Kể hết luôn")
    override val videoChapters = "Chương"
    override val settingsAgentSearch = "Trợ lý tìm kiếm"
    override val settingsAgentSearchDetail = "Hỏi bằng lời của bạn. Tắt: trang tìm kiếm như cũ"
    override val settingsUpdate = "Cập nhật"
    override fun updateVersion(version: String) = "Phiên bản $version"
    override fun updateReady(version: String) = "Đã có bản $version"
    override val updateNewest = "Đang dùng bản mới nhất"
    override val updateCheck = "Kiểm tra ngay"
    override val updateCheckFailed = "Không hỏi được GitHub có bản mới hay chưa"
    override val updateNow = "Cập nhật"
    override val updateLater = "Để sau"
    override val updateHowAndroid = "Mytube sẽ đóng khoảng nửa phút để cài, video đang phát sẽ dừng"
    override val updateHowIphone = "AltStore sẽ mở ra: bấm Update ở đó"
    override fun updateDownloading(percent: Int) = "Đang tải… $percent%"
    override val updateInstalling = "Đang cài. Mytube sẽ đóng lại, khoảng nửa phút sau bạn mở lại nhé"
    override val updateConfirm = "Android đang hỏi có cài không: đồng ý là bắt đầu cài"
    override val updateNeedsPermission = "Cho phép Mytube cài ứng dụng ở trang cài đặt vừa mở, rồi quay lại đây"
    override val updateDownloadFailed = "Tải bị dừng giữa chừng. Bấm Cập nhật để tải tiếp"
    override val updateDamaged = "File tải về bị hỏng. Bấm Cập nhật để thử lại"
    override fun updateRefused(reason: String) =
        if (reason.isEmpty()) "Máy không cài được bản mới" else "Máy không cài được bản mới: $reason"
    override val updateNothingOpened = "Không mở được AltStore, cũng không mở được link tải"
    override fun releaseNotes(notes: ReleaseNotes) = notes.vietnamese.ifEmpty { notes.english }

    override val settingsMiniPlayer = "Thu nhỏ video"
    override val settingsMiniPlayerDetail = "Nút Back, hoặc giữ OK, cho video chạy tiếp ở góc màn hình. Tắt: Back dừng hẳn video"
    override val turnVideoOff = "Tắt video"

    override val navClips = "Video ngắn"
    override val clipsMenu = "Đã lưu, kênh, thể loại, quốc gia"
    override val clipsTitle = "Video ngắn"
    override val clipsCaptionsTitle = "Phụ đề, thuyết minh"
    override val clipsShelf = "Video ngắn"
    override val clipsOriginalWords = "Bản gốc"
    override val clipsAsking = "Đang tìm clip"
    override val clipsAllSeen = "Chưa có clip mới"
    override val clipsAllSeenDetail = "Clip mới đang được tải về và sẽ hiện ở đây."
    override val clipsThatIsAll = "Hết danh sách rồi"
    override val clipsSavedTitle = "Clip đã lưu"
    override val clipsNoSaved = "Chưa lưu clip nào"
    override val clipsNoSavedDetail = "Bấm Lưu ở một video ngắn, video sẽ nằm ở đây và được giữ ở nhà."
    override val clipsFollowedTitle = "Kênh đang theo dõi"
    override val clipsNoFollowed = "Chưa theo dõi kênh nào"
    override val clipsNoFollowedDetail = "Bấm Theo dõi ở một clip, clip mới của kênh đó sẽ được ưu tiên."
    override val clipsGenresTitle = "Thể loại"
    override val clipsGenresDetail = "Phần lớn clip thuộc các thể loại được chọn ở đây. Không chọn gì là lấy tất cả."
    override val clipsRegionsTitle = "Quốc gia"
    override val clipsRegionsDetail = "Clip được lấy từ các nước được chọn ở đây, nước nào xem lâu hơn thì ra nhiều hơn. Luôn phải chọn ít nhất một nước."
    override val follow = "Theo dõi"
    override val following = "Đang theo dõi"
    override val settingsClips = "Tab Video ngắn"
    override val settingsClipsDetail = "Clip ngắn chọn riêng cho hồ sơ này"

    override fun clipRegion(key: String) = when (key) {
        "vn" -> chartVietnam
        "us" -> chartUnitedStates
        "kr" -> "Hàn Quốc"
        "jp" -> "Nhật Bản"
        else -> key
    }

    override fun clipGenre(key: String) = when (key) {
        "animation" -> "Hoạt hình"
        "entertainment" -> "Giải trí"
        "beauty" -> "Làm đẹp"
        "games" -> "Game"
        "comedy" -> "Hài"
        "life" -> "Đời sống"
        "drama" -> "Truyện và phim ngắn"
        "fashion" -> "Thời trang"
        "food" -> "Ẩm thực và du lịch"
        "sport" -> "Thể thao"
        "animals" -> "Động vật"
        "news" -> "Tin tức"
        "cars" -> "Xe"
        "knowledge" -> "Khoa học và kiến thức"
        "health" -> "Sức khoẻ"
        "tech" -> "Công nghệ"
        "music" -> "Âm nhạc"
        "trending" -> "Đang thịnh hành"
        else -> key
    }
}

enum class Language(val code: String) {
    English("en"),
    Vietnamese("vi"),
    ;

    val strings: Strings
        get() = when (this) {
            English -> EnglishStrings
            Vietnamese -> VietnameseStrings
        }

    companion object {
        /**
         * What the device is set to, or English.
         *
         * English for a machine nobody has set up, matching the web app. The tag
         * may be `vi-VN`, so only the primary subtag is compared.
         */
        fun forTag(tag: String): Language =
            if (tag.substringBefore('-').lowercase() == "vi") Vietnamese else English
    }
}

/**
 * The strings in scope.
 *
 * `compositionLocalOf` and not `staticCompositionLocalOf`: the value changes
 * when somebody switches language, and the static variant does not recompose
 * readers when it does.
 */
val LocalStrings = compositionLocalOf<Strings> { EnglishStrings }

/**
 * YouTube's video categories in Vietnamese, the pairs joined by "&" so the
 * shelf's own "và" is the only one in its title.
 */
private val youtubeCategoryVi = mapOf(
    "Film & Animation" to "Phim & hoạt hình",
    "Autos & Vehicles" to "Ô tô & xe cộ",
    "Music" to "Âm nhạc",
    "Pets & Animals" to "Thú cưng & động vật",
    "Sports" to "Thể thao",
    "Travel & Events" to "Du lịch & sự kiện",
    "Gaming" to "Trò chơi",
    "People & Blogs" to "Mọi người & blog",
    "Comedy" to "Hài kịch",
    "Entertainment" to "Giải trí",
    "News & Politics" to "Tin tức & chính trị",
    "Howto & Style" to "Hướng dẫn & phong cách",
    "Education" to "Giáo dục",
    "Science & Technology" to "Khoa học & công nghệ",
    "Nonprofits & Activism" to "Tổ chức phi lợi nhuận & hoạt động xã hội",
)
