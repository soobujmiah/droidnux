#include "spirv_validator.h"

#include <assert.h>
#include <stdio.h>
#include <stdlib.h>

int main(int argc, char **argv) {
    assert(argc == 2);
    FILE *f = fopen(argv[1], "rb");
    assert(f != NULL);
    fseek(f, 0, SEEK_END);
    long sz = ftell(f);
    assert(sz > 0 && sz < 65536);
    fseek(f, 0, SEEK_SET);
    uint8_t *buf = (uint8_t *)malloc((size_t)sz);
    assert(buf != NULL);
    assert(fread(buf, 1, (size_t)sz, f) == (size_t)sz);
    fclose(f);

    char err[128] = {0};
    /* Valid precompiled compute kernel must pass. */
    assert(dn_spirv_validate_compute(buf, (size_t)sz, err, sizeof(err)) == 0);

    /* Corrupted magic must fail. */
    buf[0] ^= 0xFFu;
    assert(dn_spirv_validate_compute(buf, (size_t)sz, err, sizeof(err)) != 0);
    buf[0] ^= 0xFFu;

    /* Unaligned byte length must fail. */
    assert(dn_spirv_validate_compute(buf, (size_t)sz - 1u, err, sizeof(err)) != 0);

    /* Truncated header must fail. */
    assert(dn_spirv_validate_compute(buf, 12u, err, sizeof(err)) != 0);

    /* Zero ID bound must fail. */
    uint8_t saved = buf[12];
    buf[12] = 0;
    assert(dn_spirv_validate_compute(buf, (size_t)sz, err, sizeof(err)) != 0);
    buf[12] = saved;

    free(buf);
    puts("ALL HOST SPIR-V VALIDATOR TESTS PASSED");
    return 0;
}
