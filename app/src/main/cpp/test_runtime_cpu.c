#include "runtime_cpu.h"

#include <assert.h>
#include <math.h>
#include <stdio.h>
#include <stdint.h>

int main(void) {
    int32_t in_vec[4] = {0, 1, 10, 0x55555555};
    int32_t out_vec[4] = {0};
    assert(dn_cpu_vec_transform_i32(in_vec, out_vec, 4) == 0);
    assert(out_vec[0] == 7);
    assert(out_vec[1] == 10);
    assert(out_vec[2] == 37);
    assert((uint32_t)out_vec[3] == ((uint32_t)0x55555555u * 3u + 7u));
    assert(dn_cpu_vec_transform_i32(NULL, out_vec, 4) != 0);
    assert(dn_cpu_vec_transform_i32(NULL, NULL, 0) == 0);

    float a[4] = {1.0f, 2.0f, 3.0f, 4.0f};
    float b[4] = {5.0f, 6.0f, 7.0f, 8.0f};
    float dot = 0.0f;
    assert(dn_cpu_vec_dot_f32(a, b, 4, &dot) == 0);
    assert(fabsf(dot - 70.0f) < 1e-5f);
    assert(dn_cpu_vec_dot_f32(a, b, 4, NULL) != 0);

    float ma[6] = {1, 2, 3, 4, 5, 6};   /* 2x3 */
    float mb[6] = {7, 8, 9, 10, 11, 12}; /* 3x2 */
    float mc[4] = {0};                   /* 2x2 */
    assert(dn_cpu_gemm_f32(2, 2, 3, ma, mb, mc) == 0);
    assert(fabsf(mc[0] - 58.0f) < 1e-5f);
    assert(fabsf(mc[1] - 64.0f) < 1e-5f);
    assert(fabsf(mc[2] - 139.0f) < 1e-5f);
    assert(fabsf(mc[3] - 154.0f) < 1e-5f);
    assert(dn_cpu_gemm_f32(3000, 2, 2, ma, mb, mc) != 0);

    puts("ALL HOST CPU RUNTIME KERNEL TESTS PASSED");
    return 0;
}
