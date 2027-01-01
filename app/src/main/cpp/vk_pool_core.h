#ifndef DROIDNUX_VK_POOL_CORE_H
#define DROIDNUX_VK_POOL_CORE_H

/*
 * Vulkan-independent core of the persistent pipeline cache (GPU-03 slice A).
 * Deliberately free of any Vulkan include so the host C unit test
 * (test_vk_pool_core.c) can compile it with plain gcc in CI.
 */

#include <stddef.h>
#include <stdint.h>

#define DN_VK_PIPELINE_CACHE_MAX 4

typedef struct DnVkPipelineKey {
    uint64_t spirv_hash; /* FNV-1a 64 over the SPIR-V bytes; 0 = empty slot */
    uint32_t used;      /* times this slot was selected */
} DnVkPipelineKey;

/* FNV-1a 64 over the SPIR-V bytes. A hash of 0 (possible in theory) is
 * treated as "empty slot"; callers must re-populate after selection anyway. */
static inline uint64_t dn_vk_spirv_hash64(const uint8_t *bytes, size_t size) {
    uint64_t h = 1469598103934665603ULL; /* FNV offset basis */
    for (size_t i = 0; i < size; ++i) {
        h ^= (uint64_t)bytes[i];
        h *= 1099511628211ULL; /* FNV prime */
    }
    return (h == 0ULL) ? 1ULL : h;
}

/*
 * Selects the cache slot for a hash:
 *  - exact match -> that slot (bump its used counter),
 *  - no match, empty slot exists -> first empty slot,
 *  - no match, cache full -> the slot with the lowest used counter
 *    (approximate LRU victim; ties resolve to the lowest index).
 * Returns the slot index in [0, DN_VK_PIPELINE_CACHE_MAX).
 */
static inline int dn_vk_pipeline_cache_slot(DnVkPipelineKey *entries, uint64_t hash) {
    /* Pass 1: an exact live match always wins, wherever it sits. */
    for (int i = 0; i < DN_VK_PIPELINE_CACHE_MAX; ++i) {
        if (entries[i].spirv_hash != 0ULL && entries[i].spirv_hash == hash) {
            entries[i].used += 1u;
            return i;
        }
    }
    /* Pass 2: first empty slot, else the least-used (approximate LRU) victim. */
    int victim = -1;
    for (int i = 0; i < DN_VK_PIPELINE_CACHE_MAX; ++i) {
        if (entries[i].spirv_hash == 0ULL) {
            return i;
        }
        if (victim < 0 || entries[i].used < entries[victim].used) {
            victim = i;
        }
    }
    return victim;
}

#endif /* DROIDNUX_VK_POOL_CORE_H */
