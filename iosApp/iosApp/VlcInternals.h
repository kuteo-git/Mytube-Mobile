// What VLCKit does not offer, reached through libVLC itself: a precise clock
// (`VLCMediaPlayer.time` is rounded; libVLC's own is not), and an equaliser
// curve changed without restarting the audio output.
//
// libvlc_media_player_get_time, var_SetChecked and vlc_list_children are in
// MobileVLCKit 3.7.5's binary. Pinned to
// that version by tools/vlckit-fetch.sh: a VLCKit upgrade has to be measured
// again before it is trusted.

#import <MobileVLCKit/MobileVLCKit.h>

NS_ASSUME_NONNULL_BEGIN

/// libVLC's own playhead, in seconds.
double vlc_internals_time(VLCMediaPlayer *player);

/// The equaliser's preamp and bands, set on the player and on every audio
/// output it has, where the equaliser filter reads them as they change.
/// `VLCMediaPlayer.equalizer` also rewrites the output's filter chain, and
/// VLC rebuilds the output for that: 1.6 s of silence (simulator). Only works
/// once the equaliser is in the chain. Returns how many outputs took it.
int vlc_internals_set_equalizer(VLCMediaPlayer *player, float preamp, const char *bands);

NS_ASSUME_NONNULL_END
