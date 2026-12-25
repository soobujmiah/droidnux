#include "vk_dispatch.h"

#include <string.h>

/* SPIR-V constants we need: header size and the two opcodes involved. */
static const size_t DN_SPIRV_HEADER_WORDS = 5u;
static const uint16_t DN_SPIRV_OP_EXECUTION_MODE = 16u;
static const uint32_t DN_SPIRV_EXECUTION_MODE_LOCAL_SIZE = 17u;

static uint32_t read_u32(const uint8_t *p) {
    /* SPIR-V is little-endian, matching every Android ABI we ship. */
    return (uint32_t)p[0] | ((uint32_t)p[1] << 8) | ((uint32_t)p[2] << 16) | ((uint32_t)p[3] << 24);
}

uint32_t dn_vk_spirv_local_size_x(const uint8_t *spirv_bytes, size_t spirv_size) {
    if (!spirv_bytes || spirv_size < DN_SPIRV_HEADER_WORDS * 4u || (spirv_size % 4u) != 0u) {
        return 0;
    }
    size_t offset = DN_SPIRV_HEADER_WORDS * 4u;
    while (offset + 4u <= spirv_size) {
        uint32_t first = read_u32(spirv_bytes + offset);
        uint16_t opcode = (uint16_t)(first & 0xFFFFu);
        uint16_t word_count = (uint16_t)(first >> 16);
        if (word_count == 0u) {
            return 0;
        }
        size_t instruction_bytes = (size_t)word_count * 4u;
        if (offset + instruction_bytes > spirv_size) {
            return 0;
        }
        /* OpExecutionMode: <opcode> <entry point id> <mode> <literals...> */
        if (opcode == DN_SPIRV_OP_EXECUTION_MODE && word_count >= 6u) {
            uint32_t mode = read_u32(spirv_bytes + offset + 8u);
            if (mode == DN_SPIRV_EXECUTION_MODE_LOCAL_SIZE) {
                return read_u32(spirv_bytes + offset + 12u);
            }
        }
        offset += instruction_bytes;
    }
    return 0;
}

int dn_vk_compute_dispatch_grid(
    uint32_t count,
    uint32_t local_x,
    uint32_t max_local_x,
    uint32_t max_groups_x,
    uint32_t *groups_out
) {
    if (!groups_out || count == 0u || local_x == 0u) {
        return -1;
    }
    if (local_x > max_local_x) {
        return -2;
    }
    uint64_t groups = ((uint64_t)count + (uint64_t)local_x - 1u) / (uint64_t)local_x;
    if (groups == 0u || groups > (uint64_t)max_groups_x) {
        return -3;
    }
    *groups_out = (uint32_t)groups;
    return 0;
}
