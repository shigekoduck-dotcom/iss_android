// SPDX-License-Identifier: GPL-2.0-or-later
#pragma once
#include "common/arch.h"
#include "common/rdtsc.h"
#include "common/types.h"
namespace Common { inline void HostPause() {
#if defined(ARCH_X86_64)
 asm volatile("pause");
#elif defined(ARCH_ARM64)
 asm volatile("yield");
#endif
}
/// Unfenced cycle-ish counter for statistics: RDTSC on x86-64, the virtual counter on ARM64.
/// Only differences are meaningful, and units differ per host (do not compare across hosts).
inline u64 HostTicks() {
#if defined(ARCH_X86_64)
 u32 lo, hi;
 asm volatile("rdtsc" : "=a"(lo), "=d"(hi));
 return (u64(hi) << 32) | lo;
#elif defined(ARCH_ARM64)
 u64 v;
 asm volatile("mrs %0, cntvct_el0" : "=r"(v));
 return v;
#else
 return 0;
#endif
} }
