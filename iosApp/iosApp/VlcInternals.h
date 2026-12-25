// What VLCKit does not offer, reached through libVLC itself: a precise clock
// (`VLCMediaPlayer.time` is rounded; libVLC's own is not).
//
// libvlc_media_player_get_time is in MobileVLCKit 3.7.5's binary. Pinned to
// that version by tools/vlckit-fetch.sh: a VLCKit upgrade has to be measured
// again before it is trusted.

#import <MobileVLCKit/MobileVLCKit.h>

NS_ASSUME_NONNULL_BEGIN

/// libVLC's own playhead, in seconds.
double vlc_internals_time(VLCMediaPlayer *player);

NS_ASSUME_NONNULL_END
