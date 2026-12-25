#ifndef DROIDNUX_VK_DISPATCH_H
#define DROIDNUX_VK_DISPATCH_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * Reads the local workgroup size (x dimension) declared by the kernel via
 * OpExecutionMode ... LocalSize. Returns 0 when the module does not declare a
 * compute LocalSize, which callers must treat as an unusable kernel.
 */
uint32_t dn_vk_spirv_local_size_x(const uint8_t *spirv_bytes, size_t spirv_size);

/**
 * Computes the workgroup grid for `count` elements executed by a kernel whose
 * local size is `local_x`.
 *
 * This is the piece that used to be wrong: the element count was compared with
 * maxComputeWorkGroupCount and dispatched as if one workgroup processed one
 * element, so anything above ~65k elements was rejected with a misleading
 * "limits insufficient" error.
 *
 * Returns 0 on success and writes the workgroup count to `groups_out`.
 * Returns -1 on invalid arguments, -2 when the kernel's local size exceeds the
 * device limit, and -3 when the resulting grid exceeds the device limit.
 */
int dn_vk_compute_dispatch_grid(
    uint32_t count,
    uint32_t local_x,
    uint32_t max_local_x,
    uint32_t max_groups_x,
    uint32_t *groups_out
);

#ifdef __cplusplus
}
#endif

#endif /* DROIDNUX_VK_DISPATCH_H */
