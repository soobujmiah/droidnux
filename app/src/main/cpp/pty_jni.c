#define _GNU_SOURCE

#include "pty_core.h"

#include <jni.h>
#include <signal.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

static void free_string_array(char **arr, jsize count) {
    if (!arr) return;
    for (jsize i = 0; i < count; ++i) {
        free(arr[i]);
    }
    free(arr);
}

static char **copy_java_string_array(JNIEnv *env, jobjectArray jarr, jsize *out_count) {
    if (!jarr) {
        *out_count = 0;
        char **empty = (char **)calloc(1, sizeof(char *));
        return empty;
    }
    jsize len = (*env)->GetArrayLength(env, jarr);
    char **out = (char **)calloc((size_t)len + 1, sizeof(char *));
    if (!out) return NULL;
    for (jsize i = 0; i < len; ++i) {
        jstring jstr = (jstring)(*env)->GetObjectArrayElement(env, jarr, i);
        if (!jstr) {
            out[i] = strdup("");
        } else {
            const char *utf = (*env)->GetStringUTFChars(env, jstr, NULL);
            if (!utf) {
                (*env)->DeleteLocalRef(env, jstr);
                free_string_array(out, i);
                return NULL;
            }
            out[i] = strdup(utf);
            (*env)->ReleaseStringUTFChars(env, jstr, utf);
            (*env)->DeleteLocalRef(env, jstr);
        }
        if (!out[i]) {
            free_string_array(out, i);
            return NULL;
        }
    }
    out[len] = NULL;
    *out_count = len;
    return out;
}

static void throw_runtime(JNIEnv *env, const char *msg) {
    jclass ex_cls = (*env)->FindClass(env, "java/lang/IllegalStateException");
    if (ex_cls) {
        (*env)->ThrowNew(env, ex_cls, msg);
    }
}

/* A successful spawn transfers ownership of both the fd and child to Java. If creating the
 * Java result fails, nobody can close or reap them later, so clean up here before returning. */
static void cleanup_spawned_child(int master_fd, pid_t pid) {
    int exited = 0;
    int exit_code = 0;
    int term_signal = 0;
    droidnux_pty_close(master_fd);
    droidnux_pty_signal(pid, SIGKILL);
    for (int attempt = 0; attempt < 100 && !exited; ++attempt) {
        if (droidnux_pty_wait(pid, 1, &exited, &exit_code, &term_signal) != 0) {
            break; /* ECHILD means another owner already reaped it. */
        }
        if (!exited) usleep(10000);
    }
}

JNIEXPORT jintArray JNICALL
Java_io_droidnux_app_platform_pty_NativePtyBridge_nativeSpawn(
    JNIEnv *env,
    jobject thiz,
    jstring j_exe,
    jobjectArray j_argv,
    jobjectArray j_envp,
    jstring j_cwd,
    jint rows,
    jint cols
) {
    (void)thiz;
    if (!j_exe || !j_cwd) {
        throw_runtime(env, "Executable and working directory must not be null");
        return NULL;
    }

    const char *exe = (*env)->GetStringUTFChars(env, j_exe, NULL);
    const char *cwd = (*env)->GetStringUTFChars(env, j_cwd, NULL);
    if (!exe || !cwd) {
        if (exe) (*env)->ReleaseStringUTFChars(env, j_exe, exe);
        if (cwd) (*env)->ReleaseStringUTFChars(env, j_cwd, cwd);
        throw_runtime(env, "Failed to read UTF-8 strings");
        return NULL;
    }

    jsize argv_count = 0;
    jsize envp_count = 0;
    char **argv = copy_java_string_array(env, j_argv, &argv_count);
    char **envp = copy_java_string_array(env, j_envp, &envp_count);
    if (!argv || !envp) {
        (*env)->ReleaseStringUTFChars(env, j_exe, exe);
        (*env)->ReleaseStringUTFChars(env, j_cwd, cwd);
        free_string_array(argv, argv_count);
        free_string_array(envp, envp_count);
        throw_runtime(env, "Out of memory allocating argv/envp");
        return NULL;
    }

    int master_fd = -1;
    pid_t pid = -1;
    char err_buf[256];
    err_buf[0] = '\0';

    int rc = droidnux_pty_spawn(exe, argv, envp, cwd, (int)rows, (int)cols, &master_fd, &pid, err_buf, sizeof(err_buf));

    (*env)->ReleaseStringUTFChars(env, j_exe, exe);
    (*env)->ReleaseStringUTFChars(env, j_cwd, cwd);
    free_string_array(argv, argv_count);
    free_string_array(envp, envp_count);

    if (rc != 0) {
        throw_runtime(env, err_buf[0] ? err_buf : "droidnux_pty_spawn failed");
        return NULL;
    }

    jintArray result = (*env)->NewIntArray(env, 2);
    if (!result) {
        cleanup_spawned_child(master_fd, pid);
        return NULL;
    }
    jint pair[2] = {(jint)master_fd, (jint)pid};
    (*env)->SetIntArrayRegion(env, result, 0, 2, pair);
    if ((*env)->ExceptionCheck(env)) {
        (*env)->DeleteLocalRef(env, result);
        cleanup_spawned_child(master_fd, pid);
        return NULL;
    }
    return result;
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_pty_NativePtyBridge_nativeResize(
    JNIEnv *env,
    jobject thiz,
    jint master_fd,
    jint rows,
    jint cols
) {
    (void)env;
    (void)thiz;
    return (jint)droidnux_pty_resize((int)master_fd, (int)rows, (int)cols);
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_pty_NativePtyBridge_nativeSignal(
    JNIEnv *env,
    jobject thiz,
    jint pid,
    jint sig
) {
    (void)env;
    (void)thiz;
    return (jint)droidnux_pty_signal((pid_t)pid, (int)sig);
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_pty_NativePtyBridge_nativeSignalFg(
    JNIEnv *env,
    jobject thiz,
    jint master_fd,
    jint pid,
    jint sig
) {
    (void)env;
    (void)thiz;
    return (jint)droidnux_pty_signal_fg((int)master_fd, (pid_t)pid, (int)sig);
}

JNIEXPORT jintArray JNICALL
Java_io_droidnux_app_platform_pty_NativePtyBridge_nativeWait(
    JNIEnv *env,
    jobject thiz,
    jint pid,
    jboolean non_blocking
) {
    (void)thiz;
    int exited = 0;
    int exit_code = 0;
    int term_signal = 0;
    int rc = droidnux_pty_wait((pid_t)pid, non_blocking == JNI_TRUE ? 1 : 0, &exited, &exit_code, &term_signal);
    if (rc != 0) {
        jint vals[4] = {rc, 0, 0, 0};
        jintArray arr = (*env)->NewIntArray(env, 4);
        if (arr) (*env)->SetIntArrayRegion(env, arr, 0, 4, vals);
        return arr;
    }
    jint vals[4] = {0, exited, exit_code, term_signal};
    jintArray arr = (*env)->NewIntArray(env, 4);
    if (arr) (*env)->SetIntArrayRegion(env, arr, 0, 4, vals);
    return arr;
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_pty_NativePtyBridge_nativeClose(
    JNIEnv *env,
    jobject thiz,
    jint master_fd
) {
    (void)env;
    (void)thiz;
    return (jint)droidnux_pty_close((int)master_fd);
}

JNIEXPORT jint JNICALL
Java_io_droidnux_app_platform_pty_NativePtyBridge_nativePageSize(
    JNIEnv *env,
    jobject thiz
) {
    (void)env;
    (void)thiz;
    return (jint)droidnux_pty_page_size();
}
