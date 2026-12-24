#include "runtime_cpu.h"

#include <limits.h>

int dn_cpu_vec_transform_i32(const int32_t *in_data, int32_t *out_data, size_t count) {
    if (count == 0) {
        return 0;
    }
    if (!in_data || !out_data || count > (size_t)INT_MAX / 4u) {
        return -1;
    }
    for (size_t i = 0; i < count; ++i) {
        /* Unsigned arithmetic matches SPIR-V OpIMul/OpIAdd wraparound identically (no UB). */
        uint32_t x = (uint32_t)in_data[i];
        uint32_t y = x * 3u + 7u;
        out_data[i] = (int32_t)y;
    }
    return 0;
}

int dn_cpu_vec_dot_f32(const float *a, const float *b, size_t count, float *out_result) {
    if (!out_result) {
        return -1;
    }
    if (count == 0) {
        *out_result = 0.0f;
        return 0;
    }
    if (!a || !b || count > (size_t)INT_MAX / 4u) {
        return -1;
    }
    double acc = 0.0;
    for (size_t i = 0; i < count; ++i) {
        acc += (double)a[i] * (double)b[i];
    }
    *out_result = (float)acc;
    return 0;
}

int dn_cpu_gemm_f32(size_t m, size_t n, size_t k, const float *a, const float *b, float *c) {
    if (m == 0 || n == 0 || k == 0 || !a || !b || !c) {
        return -1;
    }
    if (m > 2048 || n > 2048 || k > 2048) {
        return -2;
    }
    for (size_t row = 0; row < m; ++row) {
        size_t row_a = row * k;
        size_t row_c = row * n;
        for (size_t col = 0; col < n; ++col) {
            double sum = 0.0;
            for (size_t t = 0; t < k; ++t) {
                sum += (double)a[row_a + t] * (double)b[t * n + col];
            }
            c[row_c + col] = (float)sum;
        }
    }
    return 0;
}
