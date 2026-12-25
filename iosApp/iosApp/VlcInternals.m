// See VlcInternals.h for why this exists.

#import "VlcInternals.h"

extern int64_t libvlc_media_player_get_time(void *player);

// VLCKit keeps the libvlc_media_player_t private (VLCMediaPlayer+Internal.h).
@interface VLCMediaPlayer (MytubeInternals)
@property (readonly) void *playerInstance;
@end

double vlc_internals_time(VLCMediaPlayer *player) {
    void *mp = player.playerInstance;
    if (!mp) return 0;
    int64_t ms = libvlc_media_player_get_time(mp);
    return ms < 0 ? 0 : (double)ms / 1000.0;
}
