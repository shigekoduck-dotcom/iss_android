#pragma once
#include <algorithm>
namespace IssFramePacing {
// Keep the guest's 0/1 flip divider intact, but clock it at the requested source rate.
// 30 FPS still uses a 60 Hz VBlank; 120/240 must not remain on the desktop 60 Hz default.
// 40/45 FPS (Shigeko): the lowest whole multiple of the source rate from 60 Hz up (80/90 Hz),
// so every frame gets the same number of VBlanks instead of alternating 1 and 2 at 60 Hz.
inline int VblankHz(int fps, int flip_rate) {
    if(fps!=30 && fps!=40 && fps!=45 && fps!=60 && fps!=120 && fps!=240)return 60;
    const int step=fps*(std::clamp(flip_rate,0,2)+1);
    int hz=step;
    while(hz<60)hz+=step;
    return hz;
}
}
