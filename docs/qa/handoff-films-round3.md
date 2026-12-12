# Films round 3 (user's 11 iPhone reports, 2026-12-13)

Branches: app `fix/films-round3`, server `fix/films-round3`. Decide alone; report in Vietnamese.

1. Space between Save|Mark watched row and ratings. 
2. Up next for a film: only "All" chip, no "From <library>". 
3. TrueHD 5.1 silent: DONE (playerAudio: conversion opens FileDefault, not file position; test in WatchFilmTest).
4. Player settings sheet scrolls instead of wrapping its content. 
5. Episode watch page like movie (Save + watched, ratings, summary, cast, tech) + Episodes with Home-like chips, swipe pager between seasons; Next = next episode.
6. Back from long background: watch picture black.
7. Long-press card menu: Mark watched | Unwatch | Delete (confirm, delete from Plex disk). Movies, episodes, movie page.
8. Up next rows of an episode in Vietnamese while app is English.
9. Mark watched/unwatched season/episode (long-press menu on episode rows, season chips).
10. No "Settings" title on Settings tab.
11. Show page / movie page open with a fade like Search; Search gets Movies + TV shows rows (horizontal) above "From YouTube".

Status log (append):
- 1 done (Spacer md after Save row). 2 done (UpNextRail hides fromChannel chip for isFilmId). 10 done (Settings title TV only).
- 3 done: root cause = VLC `:audio-track=<file position>` on a one-track conversion = silence (server measured fine: both tracks AAC 2ch ~-35 dB).
- 8 done server-side: `filmRow(r,&dto)` (films_watch.go) replaces placeEpisode; localizes title/summary/show name for Accept-Language en in GetVideo, up-next, History, Saved, Pinned, playlist. Test TestUpNextAfterAnEpisodeIsInTheMembersLanguage. NOT yet committed / gateway not restarted.
- Plex prefs: allowMediaDeletion=True -> DELETE /library/metadata/{key} usable for item 7.
- Server committed 5305458 on fix/films-round3 + stack restarted (live): episode page GET /api/films/{episode}, DELETE /api/films/{id} (movie/episode), filmRow English.
- App: 4 done (GlassSheet MAX_HEIGHT_FRACTION 0.9). 5 done (episode loads its own page; FilmWatchSection same layout for movie/episode + SeasonPager). 7/9 done (FilmEdits.kt: FilmEditsViewModel, LocalFilmMenus/LocalFilmDelete; long-press PosterCard, EpisodeRow, SeasonChips; DeleteAction on watch page; ConfirmAlert in App.kt). All jvm tests green.
- TODO: 11 (Search film sections + fade for Route.Film), 6 (black after long background), previews, docs/changelog, verify cmd, sim QA, release 0.3.2 / server 0.1.24, install iPhone.
