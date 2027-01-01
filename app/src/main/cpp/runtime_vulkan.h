#ifndef DROIDNUX_RUNTIME_VULKAN_H
#define DROIDNUX_RUNTIME_VULKAN_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct DnVulkanProbeResult {
    int loader_present;
    int instance_created;
    uint32_t device_count;
    char device_name[256];
    char device_type[32];
    uint32_t vendor_id;
    uint32_t device_id;
    uint32_t api_version_major;
    uint32_t api_version_minor;
    uint32_t api_version_patch;
    uint32_t driver_version;
    int graphics_queue_supported;
    int compute_queue_supported;
    uint32_t max_compute_work_group_x;
    uint32_t max_push_constants_bytes;
    char extensions_sample[512];
    char error[256];
} DnVulkanProbeResult;

/**
 * Destroys the persistent Vulkan compute context (GPU-03 slice A) if one
 * exists and the GPU is confirmed idle; the next dispatch rebuilds it.
 * A quarantined context (unconfirmed GPU completion) is deliberately retained
 * and never reused. On non-Android host builds this is a no-op.
 */
void dn_vulkan_context_reset(void);

/**
 * Dynamically probes libvulkan.so (dlopen, zero mandatory link dependency).
 * Separates graphics queue discovery from compute queue discovery strictly.
 * Returns 0 if loader probe executed (even if Vulkan unavailable); inspects struct fields.
 */
int dn_vulkan_probe(DnVulkanProbeResult *out_result);

/**
 * Executes precompiled minimal SPIR-V 1.0 vec_transform_i32 kernel via Vulkan compute.
 * Validates SPIR-V structure before vkCreateShaderModule, executes bounded dispatch with
 * fence timeout, and reads back output. Objects are destroyed only after completion is
 * confirmed (or a device-idle drain succeeds); uncertain completion deliberately retains them.
 *
 * Returns:
 *   0   success
 *  -1   invalid arguments
 *  -2   SPIR-V validation failed
 *  -3   Vulkan loader or instance unavailable
 *  -4   No physical device with compute queue / insufficient push constant limit
 *  -5   Logical device / pipeline / descriptor creation failed
 *  -6   Buffer or memory allocation / mapping failed
 *  -7   Command submission or fence wait/sync failed
 */
int dn_vulkan_exec_vec_transform_i32(
    const uint8_t *spirv_bytes,
    size_t spirv_size,
    const int32_t *in_data,
    int32_t *out_data,
    uint32_t count,
    char *err_buf,
    size_t err_cap
);

#ifdef __cplusplus
}
#endif

#endif
