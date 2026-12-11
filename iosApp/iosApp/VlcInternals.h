// Two things VLCKit does not offer, reached through libVLC itself.
//
// 1. The room (reverb). libVLC 3 has a Freeverb filter, `spatializer`, but a
//    media player builds its own "audio-filter" variable empty and without
//    inheriting the option (lib/media_player.c), and setting the equaliser
//    overwrites it with "equalizer" alone. So neither `--audio-filter` nor a
//    media option ever loads the room. These functions set the chain on the
//    player and on its audio output directly, which is what the equaliser
//    does itself — measured on the simulator, changelog "The equaliser plays
//    through VLC on iOS".
// 2. A precise clock. `VLCMediaPlayer.time` is rounded; libVLC's own is not.
//
// The exported symbols used here (var_Create, var_SetChecked,
// vlc_list_children, vlc_list_release, libvlc_media_player_get_time) are in
// MobileVLCKit 3.7.5's binary. Pinned to that version by tools/vlckit-fetch.sh:
// a VLCKit upgrade has to be measured again before it is trusted.

#import <MobileVLCKit/MobileVLCKit.h>

NS_ASSUME_NONNULL_BEGIN

/// Sets the audio filter chain ("equalizer:spatializer", "spatializer", "")
/// on the player and every audio output it has. Returns how many outputs took it.
int vlc_internals_set_audio_filters(VLCMediaPlayer *player, const char *chain);

/// Sets a float option (a `spatializer-*` control) on the player, for outputs
/// made later, and on every output it has now. Returns how many outputs took it.
int vlc_internals_set_float(VLCMediaPlayer *player, const char *name, float value);

/// libVLC's own playhead, in seconds.
double vlc_internals_time(VLCMediaPlayer *player);

NS_ASSUME_NONNULL_END
