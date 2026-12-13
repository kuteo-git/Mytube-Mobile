// See VlcInternals.h for why this exists.

#import "VlcInternals.h"

#include <string.h>

// From libVLC 3's <vlc_common.h> and <vlc_variables.h>, which MobileVLCKit
// does not ship. Layout-stable across 3.0.x.
typedef union {
    int64_t i_int;
    bool b_bool;
    float f_float;
    char *psz_string;
    void *p_address;
    void *p_list;
    struct { int32_t x; int32_t y; } coords;
} vlc_value_t;

typedef struct {
    int i_type;
    int i_count;
    vlc_value_t *p_values;
} vlc_list_t;

#define VLC_VAR_STRING 0x0040
#define VLC_VAR_FLOAT 0x0050

extern int var_Create(void *object, const char *name, int type);
extern int var_SetChecked(void *object, const char *name, int type, vlc_value_t value);
extern vlc_list_t *vlc_list_children(void *object);
extern void vlc_list_release(vlc_list_t *list);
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

int vlc_internals_set_equalizer(VLCMediaPlayer *player, float preamp, const char *bands) {
    void *mp = player.playerInstance;
    if (!mp) return 0;
    vlc_value_t gain = { .f_float = preamp };
    vlc_value_t curve = { .psz_string = (char *)bands };
    // On the player too, for the output the next video builds.
    var_SetChecked(mp, "equalizer-preamp", VLC_VAR_FLOAT, gain);
    var_SetChecked(mp, "equalizer-bands", VLC_VAR_STRING, curve);
    vlc_list_t *list = vlc_list_children(mp);
    if (!list) return 0;
    int took = 0;
    for (int i = 0; i < list->i_count; i++) {
        void *object = list->p_values[i].p_address;
        // The first member of a vlc_object_t is its type name.
        const char *type = object ? *(const char **)object : NULL;
        if (type && strcmp(type, "audio output") == 0) {
            var_SetChecked(object, "equalizer-preamp", VLC_VAR_FLOAT, gain);
            var_SetChecked(object, "equalizer-bands", VLC_VAR_STRING, curve);
            took++;
        }
    }
    vlc_list_release(list);
    return took;
}

// Measured through libVLC 3.0.21 on a loud song, boost +8: 4% of the samples
// past full scale without it, none with it, and still 4 dB louder. Without
// these values the compressor's defaults made it worse (7%).
static const char *const limiterNames[] = {
    "compressor-rms-peak", "compressor-attack", "compressor-release", "compressor-threshold",
    "compressor-ratio", "compressor-knee", "compressor-makeup-gain",
};
static const float limiterValues[] = { 1, 1.5f, 60, -3, 20, 1, 0 };

int vlc_internals_add_limiter(VLCMediaPlayer *player) {
    void *mp = player.playerInstance;
    if (!mp) return 0;
    // On the player, which the compressor reads them from when it opens.
    for (int i = 0; i < 7; i++) {
        var_Create(mp, limiterNames[i], VLC_VAR_FLOAT);
        vlc_value_t value = { .f_float = limiterValues[i] };
        var_SetChecked(mp, limiterNames[i], VLC_VAR_FLOAT, value);
    }
    vlc_value_t chain = { .psz_string = "equalizer:compressor" };
    var_SetChecked(mp, "audio-filter", VLC_VAR_STRING, chain);
    vlc_list_t *list = vlc_list_children(mp);
    if (!list) return 0;
    int took = 0;
    for (int i = 0; i < list->i_count; i++) {
        void *object = list->p_values[i].p_address;
        const char *type = object ? *(const char **)object : NULL;
        if (type && strcmp(type, "audio output") == 0) {
            var_SetChecked(object, "audio-filter", VLC_VAR_STRING, chain);
            took++;
        }
    }
    vlc_list_release(list);
    return took;
}
