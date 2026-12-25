#ifndef VOID_RUNTIME_DISPLAY_H
#define VOID_RUNTIME_DISPLAY_H

typedef struct {
    int width;
    int height;
    float refresh_rate;
} void_runtime_display_params_t;

/* Thread-safe snapshot of the current Android display mode. */
void_runtime_display_params_t void_runtime_get_display_params(void);

#endif
