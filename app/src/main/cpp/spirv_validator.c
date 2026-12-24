#include "spirv_validator.h"

#include <stdio.h>
#include <string.h>

#define SPIRV_MAGIC 0x07230203u
#define SPIRV_MIN_BYTES 20u
#define SPIRV_MAX_BYTES (1024u * 1024u) /* 1 MiB ceiling for safety */
#define OP_ENTRY_POINT 15u
#define OP_CAPABILITY 17u
#define CAP_SHADER 1u
#define EXEC_GL_COMPUTE 5u

static uint32_t read_le_u32(const uint8_t *p) {
    return ((uint32_t)p[0]) |
           ((uint32_t)p[1] << 8) |
           ((uint32_t)p[2] << 16) |
           ((uint32_t)p[3] << 24);
}

static void set_err(char *buf, size_t cap, const char *msg) {
    if (buf && cap > 0) {
        snprintf(buf, cap, "%s", msg);
    }
}

int dn_spirv_validate_compute(const uint8_t *bytes, size_t size, char *err_buf, size_t err_cap) {
    if (!bytes || size < SPIRV_MIN_BYTES) {
        set_err(err_buf, err_cap, "SPIR-V buffer is null or smaller than 20-byte header");
        return -1;
    }
    if (size > SPIRV_MAX_BYTES) {
        set_err(err_buf, err_cap, "SPIR-V module exceeds 1 MiB safety limit");
        return -2;
    }
    if ((size % 4u) != 0u) {
        set_err(err_buf, err_cap, "SPIR-V byte length is not a multiple of 4");
        return -3;
    }

    uint32_t magic = read_le_u32(bytes);
    if (magic != SPIRV_MAGIC) {
        set_err(err_buf, err_cap, "Invalid SPIR-V magic header");
        return -4;
    }

    uint32_t version = read_le_u32(bytes + 4u);
    uint32_t major = (version >> 16) & 0xFFu;
    uint32_t minor = (version >> 8) & 0xFFu;
    if (major != 1u || minor > 6u || (version & 0xFF0000FFu) != 0u) {
        set_err(err_buf, err_cap, "Unsupported SPIR-V version (expected 1.0..1.6)");
        return -5;
    }

    uint32_t bound = read_le_u32(bytes + 12u);
    uint32_t schema = read_le_u32(bytes + 16u);
    if (bound == 0u || schema != 0u) {
        set_err(err_buf, err_cap, "Invalid SPIR-V ID bound or non-zero schema");
        return -6;
    }

    size_t word_count = size / 4u;
    size_t idx = 5u;
    int has_shader_cap = 0;
    int has_gl_compute_entry = 0;

    while (idx < word_count) {
        uint32_t header = read_le_u32(bytes + idx * 4u);
        uint32_t op_words = (header >> 16) & 0xFFFFu;
        uint32_t opcode = header & 0xFFFFu;
        if (op_words == 0u || op_words > (word_count - idx)) {
            set_err(err_buf, err_cap, "Truncated or zero-length SPIR-V instruction");
            return -7;
        }
        if (opcode == OP_CAPABILITY && op_words >= 2u) {
            uint32_t cap = read_le_u32(bytes + (idx + 1u) * 4u);
            if (cap == CAP_SHADER) {
                has_shader_cap = 1;
            }
        } else if (opcode == OP_ENTRY_POINT && op_words >= 4u) {
            uint32_t exec_model = read_le_u32(bytes + (idx + 1u) * 4u);
            uint32_t entry_id = read_le_u32(bytes + (idx + 2u) * 4u);
            if (entry_id == 0u || entry_id >= bound) {
                set_err(err_buf, err_cap, "SPIR-V entry point ID out of bound");
                return -8;
            }
            if (exec_model == EXEC_GL_COMPUTE) {
                has_gl_compute_entry = 1;
            }
        }
        idx += op_words;
    }

    if (!has_shader_cap) {
        set_err(err_buf, err_cap, "SPIR-V module missing Shader capability");
        return -9;
    }
    if (!has_gl_compute_entry) {
        set_err(err_buf, err_cap, "SPIR-V module missing GLCompute entry point");
        return -10;
    }
    if (err_buf && err_cap > 0) {
        err_buf[0] = '\0';
    }
    return 0;
}
