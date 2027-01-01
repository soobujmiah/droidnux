#include "vk_pool_core.h"

#include <assert.h>
#include <stdio.h>
#include <string.h>

static void test_hash_is_stable_and_position_sensitive(void) {
    const uint8_t a[4] = {1, 2, 3, 4};
    const uint8_t b[4] = {4, 3, 2, 1};
    const uint8_t c[4] = {1, 2, 3, 4};
    uint64_t ha = dn_vk_spirv_hash64(a, 4);
    uint64_t hb = dn_vk_spirv_hash64(b, 4);
    uint64_t hc = dn_vk_spirv_hash64(c, 4);
    assert(ha == hc);         /* deterministic */
    assert(ha != hb);         /* position sensitive */
    assert(ha != 0ULL);       /* never 0 (reserved as empty) */
    assert(dn_vk_spirv_hash64(NULL, 0) != 0ULL); /* empty input still non-zero */
}

static void test_slot_exact_match_and_bump(void) {
    DnVkPipelineKey e[DN_VK_PIPELINE_CACHE_MAX];
    memset(e, 0, sizeof(e));
    e[1].spirv_hash = 42;
    e[1].used = 5;
    assert(dn_vk_pipeline_cache_slot(e, 42) == 1);
    assert(e[1].used == 6); /* hit bumps the counter */
}

static void test_slot_first_empty_then_lru_victim(void) {
    DnVkPipelineKey e[DN_VK_PIPELINE_CACHE_MAX];
    memset(e, 0, sizeof(e));
    e[0].spirv_hash = 10; e[0].used = 3;
    e[1].spirv_hash = 11; e[1].used = 1;
    e[2].spirv_hash = 12; e[2].used = 2;
    e[3].spirv_hash = 13; e[3].used = 4;
    /* Cache miss with no empty slot: slot 1 has the lowest used counter. */
    assert(dn_vk_pipeline_cache_slot(e, 99) == 1);
    /* One empty slot: slot 2 was emptied, so a miss takes it. */
    e[2].spirv_hash = 0; e[2].used = 0;
    assert(dn_vk_pipeline_cache_slot(e, 99) == 2);
    /* Brand-new cache: slot 0. */
    memset(e, 0, sizeof(e));
    assert(dn_vk_pipeline_cache_slot(e, 7) == 0);
}

int main(void) {
    test_hash_is_stable_and_position_sensitive();
    test_slot_exact_match_and_bump();
    test_slot_first_empty_then_lru_victim();
    printf("test_vk_pool_core: all assertions passed\n");
    return 0;
}
