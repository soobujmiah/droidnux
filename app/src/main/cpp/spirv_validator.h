#ifndef DROIDNUX_SPIRV_VALIDATOR_H
#define DROIDNUX_SPIRV_VALIDATOR_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * Structural validation for precompiled SPIR-V compute modules prior to vkCreateShaderModule.
 * Checks magic number, word alignment, size limits, SPIR-V version (1.0–1.6), ID bound,
 * instruction framing, presence of OpCapability Shader, and GLCompute entry point.
 * Returns 0 if valid, negative error code otherwise.
 */
int dn_spirv_validate_compute(const uint8_t *bytes, size_t size, char *err_buf, size_t err_cap);

#ifdef __cplusplus
}
#endif

#endif
