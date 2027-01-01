#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "runtime_cpu.h"
#include "runtime_vulkan.h"

JNIEXPORT jintArray JNICALL
Java_io_droidnux_app_platform_hardware_NativeRuntimeBridge_nativeCpuVecTransformI32(
    JNIEnv *env,
    jobject thiz,
    jintArray input
) {
    (void)thiz;
    if (!input) return NULL;
    jsize len = (*env)->GetArrayLength(env, input);
    if (len < 0) return NULL;
    jintArray out = (*env)->NewIntArray(env, len);
    if (!out || len == 0) return out;

    jint *in_elems = (*env)->GetIntArrayElements(env, input, NULL);
    jint *out_elems = (*env)->GetIntArrayElements(env, out, NULL);
    if (!in_elems || !out_elems) {
        if (in_elems) (*env)->ReleaseIntArrayElements(env, input, in_elems, JNI_ABORT);
        if (out_elems) (*env)->ReleaseIntArrayElements(env, out, out_elems, JNI_ABORT);
        return NULL;
    }

    int rc = dn_cpu_vec_transform_i32((const int32_t *)in_elems, (int32_t *)out_elems, (size_t)len);
    (*env)->ReleaseIntArrayElements(env, input, in_elems, JNI_ABORT);
    (*env)->ReleaseIntArrayElements(env, out, out_elems, rc == 0 ? 0 : JNI_ABORT);
    return (rc == 0) ? out : NULL;
}

JNIEXPORT jfloat JNICALL
Java_io_droidnux_app_platform_hardware_NativeRuntimeBridge_nativeCpuVecDotF32(
    JNIEnv *env,
    jobject thiz,
    jfloatArray a,
    jfloatArray b
) {
    (void)thiz;
    if (!a || !b) return 0.0f;
    jsize len_a = (*env)->GetArrayLength(env, a);
    jsize len_b = (*env)->GetArrayLength(env, b);
    if (len_a < 0 || len_a != len_b) return 0.0f;
    if (len_a == 0) return 0.0f;

    jfloat *pa = (*env)->GetFloatArrayElements(env, a, NULL);
    jfloat *pb = (*env)->GetFloatArrayElements(env, b, NULL);
    float result = 0.0f;
    if (pa && pb) {
        (void)dn_cpu_vec_dot_f32((const float *)pa, (const float *)pb, (size_t)len_a, &result);
    }
    if (pa) (*env)->ReleaseFloatArrayElements(env, a, pa, JNI_ABORT);
    if (pb) (*env)->ReleaseFloatArrayElements(env, b, pb, JNI_ABORT);
    return result;
}

JNIEXPORT jfloatArray JNICALL
Java_io_droidnux_app_platform_hardware_NativeRuntimeBridge_nativeCpuGemmF32(
    JNIEnv *env,
    jobject thiz,
    jint m,
    jint n,
    jint k,
    jfloatArray a,
    jfloatArray b
) {
    (void)thiz;
    if (m <= 0 || n <= 0 || k <= 0 || !a || !b) return NULL;
    size_t sm = (size_t)m, sn = (size_t)n, sk = (size_t)k;
    if (sm > 2048 || sn > 2048 || sk > 2048) return NULL;
    if ((size_t)(*env)->GetArrayLength(env, a) != sm * sk) return NULL;
    if ((size_t)(*env)->GetArrayLength(env, b) != sk * sn) return NULL;

    jfloatArray out = (*env)->NewFloatArray(env, (jsize)(sm * sn));
    if (!out) return NULL;
    jfloat *pa = (*env)->GetFloatArrayElements(env, a, NULL);
    jfloat *pb = (*env)->GetFloatArrayElements(env, b, NULL);
    jfloat *pc = (*env)->GetFloatArrayElements(env, out, NULL);
    int rc = -1;
    if (pa && pb && pc) {
        rc = dn_cpu_gemm_f32(sm, sn, sk, (const float *)pa, (const float *)pb, (float *)pc);
    }
    if (pa) (*env)->ReleaseFloatArrayElements(env, a, pa, JNI_ABORT);
    if (pb) (*env)->ReleaseFloatArrayElements(env, b, pb, JNI_ABORT);
    if (pc) (*env)->ReleaseFloatArrayElements(env, out, pc, rc == 0 ? 0 : JNI_ABORT);
    return (rc == 0) ? out : NULL;
}

JNIEXPORT jstring JNICALL
Java_io_droidnux_app_platform_hardware_NativeRuntimeBridge_nativeVulkanProbePipeDelimited(
    JNIEnv *env,
    jobject thiz
) {
    (void)thiz;
    DnVulkanProbeResult r;
    dn_vulkan_probe(&r);
    /* Fixed pipe-delimited record to avoid JSON escaping complexity across JNI. */
    char out[1280];
    snprintf(
        out,
        sizeof(out),
        "%d|%d|%u|%s|%s|0x%x|0x%x|%u.%u.%u|%u|%d|%d|%u|%u|%s|%s",
        r.loader_present,
        r.instance_created,
        r.device_count,
        r.device_name,
        r.device_type,
        r.vendor_id,
        r.device_id,
        r.api_version_major,
        r.api_version_minor,
        r.api_version_patch,
        r.driver_version,
        r.graphics_queue_supported,
        r.compute_queue_supported,
        r.max_compute_work_group_x,
        r.max_push_constants_bytes,
        r.extensions_sample,
        r.error
    );
    return (*env)->NewStringUTF(env, out);
}

JNIEXPORT void JNICALL
Java_io_droidnux_app_platform_hardware_NativeRuntimeBridge_nativeVulkanContextReset(
    JNIEnv *env,
    jobject thiz
) {
    (void)env;
    (void)thiz;
    /* Destroys the persistent GPU-03 context when the GPU is confirmed idle;
     * a quarantined context is deliberately retained (see runtime_vulkan.c). */
    dn_vulkan_context_reset();
}

JNIEXPORT jintArray JNICALL
Java_io_droidnux_app_platform_hardware_NativeRuntimeBridge_nativeVulkanExecVecTransformI32(
    JNIEnv *env,
    jobject thiz,
    jbyteArray spirvBytes,
    jintArray input,
    jobjectArray errorOut
) {
    (void)thiz;
    if (!spirvBytes || !input) return NULL;
    jsize spv_len = (*env)->GetArrayLength(env, spirvBytes);
    jsize in_len = (*env)->GetArrayLength(env, input);
    if (spv_len <= 0 || in_len <= 0) return NULL;

    jbyte *spv_ptr = (*env)->GetByteArrayElements(env, spirvBytes, NULL);
    jint *in_ptr = (*env)->GetIntArrayElements(env, input, NULL);
    jintArray out = (*env)->NewIntArray(env, in_len);
    jint *out_ptr = out ? (*env)->GetIntArrayElements(env, out, NULL) : NULL;

    char err_buf[256];
    err_buf[0] = '\0';
    int rc = -1;
    if (spv_ptr && in_ptr && out_ptr) {
        rc = dn_vulkan_exec_vec_transform_i32(
            (const uint8_t *)spv_ptr,
            (size_t)spv_len,
            (const int32_t *)in_ptr,
            (int32_t *)out_ptr,
            (uint32_t)in_len,
            err_buf,
            sizeof(err_buf)
        );
    } else {
        snprintf(err_buf, sizeof(err_buf), "%s", "JNI array lock failed");
    }

    if (spv_ptr) (*env)->ReleaseByteArrayElements(env, spirvBytes, spv_ptr, JNI_ABORT);
    if (in_ptr) (*env)->ReleaseIntArrayElements(env, input, in_ptr, JNI_ABORT);
    if (out_ptr) (*env)->ReleaseIntArrayElements(env, out, out_ptr, rc == 0 ? 0 : JNI_ABORT);

    if (rc != 0 && errorOut && (*env)->GetArrayLength(env, errorOut) >= 1) {
        char formatted[300];
        snprintf(formatted, sizeof(formatted), "rc=%d: %s", rc, err_buf[0] ? err_buf : "Vulkan compute failed");
        jstring msg = (*env)->NewStringUTF(env, formatted);
        if (msg) {
            (*env)->SetObjectArrayElement(env, errorOut, 0, msg);
            (*env)->DeleteLocalRef(env, msg);
        }
    }
    return (rc == 0) ? out : NULL;
}
