#ifndef DROIDNUX_RUNTIME_CPU_H
#define DROIDNUX_RUNTIME_CPU_H

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * Deterministic C11 CPU baseline kernels compiled into libdroidnux_runtime.so.
 * Return 0 on success, negative POSIX/internal code on invalid input.
 */
int dn_cpu_vec_transform_i32(const int32_t *in_data, int32_t *out_data, size_t count);
int dn_cpu_vec_dot_f32(const float *a, const float *b, size_t count, float *out_result);
int dn_cpu_gemm_f32(size_t m, size_t n, size_t k, const float *a, const float *b, float *c);

#ifdef __cplusplus
}
#endif

#endif
