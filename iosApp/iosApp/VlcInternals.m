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

// Every child of the player that is an audio output. The first member of a
// vlc_object_t is its type name, a C string.
static int each_audio_output(void *player, void (^body)(void *output)) {
    vlc_list_t *list = vlc_list_children(player);
    if (!list) return 0;
    int found = 0;
    for (int i = 0; i < list->i_count; i++) {
        void *object = list->p_values[i].p_address;
        const char *type = object ? *(const char **)object : NULL;
        if (type && strcmp(type, "audio output") == 0) {
            body(object);
            found++;
        }
    }
    vlc_list_release(list);
    return found;
}

int vlc_internals_set_audio_filters(VLCMediaPlayer *player, const char *chain) {
    void *mp = player.playerInstance;
    if (!mp) return 0;
    vlc_value_t value = { .psz_string = (char *)chain };
    var_SetChecked(mp, "audio-filter", VLC_VAR_STRING, value);
    return each_audio_output(mp, ^(void *output) {
        var_SetChecked(output, "audio-filter", VLC_VAR_STRING, value);
    });
}

int vlc_internals_set_float(VLCMediaPlayer *player, const char *name, float number) {
    void *mp = player.playerInstance;
    if (!mp) return 0;
    vlc_value_t value = { .f_float = number };
    var_Create(mp, name, VLC_VAR_FLOAT);
    var_SetChecked(mp, name, VLC_VAR_FLOAT, value);
    __block int took = 0;
    each_audio_output(mp, ^(void *output) {
        if (var_SetChecked(output, name, VLC_VAR_FLOAT, value) == 0) took++;
    });
    return took;
}

double vlc_internals_time(VLCMediaPlayer *player) {
    void *mp = player.playerInstance;
    if (!mp) return 0;
    int64_t ms = libvlc_media_player_get_time(mp);
    return ms < 0 ? 0 : (double)ms / 1000.0;
}
