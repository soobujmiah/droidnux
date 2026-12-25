/* Host tests for the Vulkan dispatch grid and the bundled SPIR-V kernel shape.
 *
 * The defect that made the GPU compute rows meaningless was the grid: the element
 * count was treated as a workgroup count (one workgroup per element), so any
 * workload above maxComputeWorkGroupCount was rejected as "limits insufficient".
 * The kernel-shape scan keeps the arithmetic honest: OpIMul (132) multiplies
 * integers, while 133 is OpFMul and only accepts float types.
 */
#include "vk_dispatch.h"

#include <assert.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static const uint16_t OP_ISUB = 130;
static const uint16_t OP_IMUL = 132;
static const uint16_t OP_FMUL = 133;
static const uint32_t DEVICE_MAX_GROUPS = 65535u; /* typical Adreno value */
static const uint32_t DEVICE_MAX_LOCAL = 256u;

static uint8_t *read_file(const char *path, size_t *size_out) {
    FILE *f = fopen(path, "rb");
    if (!f) {
        fprintf(stderr, "cannot open %s\n", path);
        return NULL;
    }
    if (fseek(f, 0, SEEK_END) != 0) {
        fclose(f);
        return NULL;
    }
    long sz = ftell(f);
    if (sz <= 0 || sz > 65536) {
        fclose(f);
        return NULL;
    }
    rewind(f);
    uint8_t *buf = (uint8_t *)malloc((size_t)sz);
    if (!buf) {
        fclose(f);
        return NULL;
    }
    if (fread(buf, 1, (size_t)sz, f) != (size_t)sz) {
        free(buf);
        fclose(f);
        return NULL;
    }
    fclose(f);
    *size_out = (size_t)sz;
    return buf;
}

static uint32_t read_u32(const uint8_t *p) {
    return (uint32_t)p[0] | ((uint32_t)p[1] << 8) | ((uint32_t)p[2] << 16) | ((uint32_t)p[3] << 24);
}

int main(int argc, char **argv) {
    assert(argc == 2);

    /* --- grid arithmetic ------------------------------------------------- */
    uint32_t groups = 0;

    /* 4096 ints on a LocalSize=64 kernel need 64 workgroups, not 4096. */
    assert(dn_vk_compute_dispatch_grid(4096u, 64u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, &groups) == 0);
    assert(groups == 64u);

    /* 1 MiB of int32 (262144 elements) must fit comfortably. */
    assert(dn_vk_compute_dispatch_grid(262144u, 64u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, &groups) == 0);
    assert(groups == 4096u);

    /* Tail elements round up: 100 elements / 64 = 2 workgroups. */
    assert(dn_vk_compute_dispatch_grid(100u, 64u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, &groups) == 0);
    assert(groups == 2u);

    /* The full 1M-element cap now dispatches on real hardware limits. */
    assert(dn_vk_compute_dispatch_grid(1048576u, 64u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, &groups) == 0);
    assert(groups == 16384u);

    /* Regression: the same workload at LocalSize=1 exceeds the group limit.
     * This is exactly the old behaviour the device used to report as
     * "Device Vulkan compute limits insufficient for workload". */
    assert(dn_vk_compute_dispatch_grid(1048576u, 1u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, &groups) == -3);
    assert(dn_vk_compute_dispatch_grid(65536u, 1u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, &groups) == -3);

    /* A kernel wider than the device allows is rejected before dispatch. */
    assert(dn_vk_compute_dispatch_grid(4096u, 512u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, &groups) == -2);

    /* Invalid arguments. */
    assert(dn_vk_compute_dispatch_grid(0u, 64u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, &groups) == -1);
    assert(dn_vk_compute_dispatch_grid(4096u, 0u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, &groups) == -1);
    assert(dn_vk_compute_dispatch_grid(4096u, 64u, DEVICE_MAX_LOCAL, DEVICE_MAX_GROUPS, NULL) == -1);

    /* --- bundled kernel shape ------------------------------------------- */
    size_t spirv_size = 0;
    uint8_t *spirv = read_file(argv[1], &spirv_size);
    assert(spirv != NULL);

    uint32_t local_x = dn_vk_spirv_local_size_x(spirv, spirv_size);
    assert(local_x == 64u);
    assert(dn_vk_spirv_local_size_x(NULL, 0) == 0u);
    assert(dn_vk_spirv_local_size_x(spirv, 16u) == 0u);

    int isub_count = 0;
    int imul_count = 0;
    int fmul_count = 0;
    size_t offset = 5u * 4u;
    while (offset + 4u <= spirv_size) {
        uint32_t first = read_u32(spirv + offset);
        uint16_t opcode = (uint16_t)(first & 0xFFFFu);
        uint16_t word_count = (uint16_t)(first >> 16);
        if (word_count == 0) {
            break;
        }
        if (opcode == OP_ISUB) {
            isub_count++;
        } else if (opcode == OP_IMUL) {
            imul_count++;
        } else if (opcode == OP_FMUL) {
            fmul_count++;
        }
        offset += (size_t)word_count * 4u;
    }
    /* One integer multiply, no OpFMul (which would be a float opcode on integer operands). */
    assert(imul_count == 1);
    assert(fmul_count == 0);
    assert(isub_count == 0);

    free(spirv);
    printf(
        "vk_dispatch host test: OK (LocalSize=%u, OpIMul=1, OpFMul=0, OpISub=0)\n",
        local_x
    );
    return 0;
}
