/* Presentation admission, ported from the GoW3 Daedalus 3.0.0 presenter (GPL-2.0-or-later).
 * When the game renders faster than the display refreshes, keep only one transaction with
 * SurfaceFlinger and hand unseen frames straight back, so the compositor never holds every
 * buffer and throttles the game. Never releases a buffer already handed to SurfaceFlinger.
 * All operations are serialized by the present server mutex. */
#pragma once
#include <stdint.h>

typedef struct {
    unsigned target, display, pending, peak;
    uint64_t epoch, received, submitted, completed, discarded;
} IssPacing;

static inline int iss_pacing_bounded(const IssPacing* p, unsigned buffers) {
    return buffers >= 3 && p->display > 0 && p->target > p->display;
}
static inline int iss_pacing_drop(const IssPacing* p, unsigned buffers) {
    return iss_pacing_bounded(p, buffers) && p->pending != 0;
}
static inline void iss_pacing_reset(IssPacing* p) {
    ++p->epoch;
    p->pending = 0;
}
static inline uint64_t iss_pacing_submit(IssPacing* p) {
    ++p->submitted;
    ++p->pending;
    if (p->pending > p->peak) p->peak = p->pending;
    return p->epoch;
}
static inline void iss_pacing_complete(IssPacing* p, uint64_t epoch) {
    if (p->epoch == epoch && p->pending) {
        --p->pending;
        ++p->completed;
    }
}
