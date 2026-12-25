cmake_minimum_required(VERSION 3.22.1)
project(droidnux_native C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(droidnux_pty SHARED
    pty_core.c
    pty_jni.c
)

target_compile_options(droidnux_pty PRIVATE
    -Wall
    -Wextra
    -Werror
    -fvisibility=hidden
)

# Explicit 16 KB ELF LOAD segment alignment for Android 15/16+ flexible page sizes.
target_link_options(droidnux_pty PRIVATE
    -Wl,-z,max-page-size=16384
)

find_library(log-lib log)
target_link_libraries(droidnux_pty ${log-lib})

# M3 Hardware Runtime native library: deterministic C11 CPU kernels, SPIR-V validator,
# and dlopen()-based Vulkan 1.0 discovery + minimal compute dispatch (zero mandatory libvulkan link).
add_library(droidnux_runtime SHARED
    runtime_cpu.c
    spirv_validator.c
    vk_dispatch.c
    runtime_vulkan.c
    runtime_jni.c
)

target_compile_options(droidnux_runtime PRIVATE
    -Wall
    -Wextra
    -Werror
    -fvisibility=hidden
)

target_link_options(droidnux_runtime PRIVATE
    -Wl,-z,max-page-size=16384
)

target_link_libraries(droidnux_runtime ${log-lib} dl)

# M4 Local LLM Inference library (pinned ggml-org/llama.cpp v1.2.0, MIT license).
# Fetched cleanly in CI into third_party/llama.cpp (never committed to Git).
# Offline-only build: zero OpenSSL, zero subprocess, zero server/tools, zero network calls.
set(LLAMA_SRC "${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/llama.cpp")

# ---------------------------------------------------------------------------------------------
# GPU-04: ggml-vulkan LLM offload (opt-in at build time, opt-in again at runtime).
#
# Default OFF so every existing CI/release artifact stays byte-for-byte CPU-only. When ON:
#   * ggml-vulkan is compiled into libdroidnux_llama.so (linked through ggml, static),
#   * the runtime GLSL->SPIR-V compiler (shaderc + glslang + SPIRV-Tools, sha256-pinned by ggml)
#     is cross-compiled for the target ABI and statically linked; shaders are embedded as source
#     and compiled on first use, so no host `glslc` and no external .so are needed,
#   * libvulkan.so is linked from the NDK sysroot stub (device loader at runtime, never packaged).
#
# The Kotlin side still requires the GpuOffloadGuard crash latch + explicit user opt-in, so a
# GPU-enabled build never offloads by default.
# ---------------------------------------------------------------------------------------------
option(DROIDNUX_GPU_OFFLOAD "Build the ggml-vulkan backend into libdroidnux_llama.so (GPU-04)" OFF)
set(DROIDNUX_GPU_OFFLOAD_ACTIVE OFF)

if(DROIDNUX_GPU_OFFLOAD)
    if(NOT ANDROID)
        message(WARNING "DROIDNUX_GPU_OFFLOAD ignored: only the Android NDK build links ggml-vulkan")
    else()
        list(APPEND CMAKE_MODULE_PATH "${CMAKE_CURRENT_LIST_DIR}/cmake")
        set(DROIDNUX_GPU_OFFLOAD_ACTIVE ON)
        message(STATUS "DROIDNUX_GPU_OFFLOAD=ON: ggml-vulkan backend enabled for ${ANDROID_ABI} (api ${ANDROID_PLATFORM_LEVEL})")
    endif()
endif()

if(EXISTS "${LLAMA_SRC}/CMakeLists.txt")
    message(STATUS "Building DroidNux llama.cpp JNI bridge from ${LLAMA_SRC}")
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_APP OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_UI OFF CACHE BOOL "" FORCE)
    set(LLAMA_OPENSSL OFF CACHE BOOL "" FORCE)
    set(LLAMA_SUBPROCESS OFF CACHE BOOL "" FORCE)
    set(LLAMA_CONNECT OFF CACHE BOOL "" FORCE)
    set(LLAMA_BUILD_MTMD OFF CACHE BOOL "" FORCE)
    set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
    set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
    set(GGML_BACKEND_DL OFF CACHE BOOL "" FORCE)
    set(GGML_CPU_ALL_VARIANTS OFF CACHE BOOL "" FORCE)
    set(GGML_CPU_KLEIDIAI OFF CACHE BOOL "" FORCE)
    set(GGML_VULKAN ${DROIDNUX_GPU_OFFLOAD_ACTIVE} CACHE BOOL "" FORCE)
    # Runtime-compiled SPIR-V: no host glslc, no separate shader .so to package.
    set(GGML_VULKAN_SHADERC_SHARED OFF CACHE BOOL "" FORCE)
    set(GGML_VULKAN_CHECK_RESULTS OFF CACHE BOOL "" FORCE)
    set(GGML_VULKAN_VALIDATE OFF CACHE BOOL "" FORCE)
    set(GGML_VULKAN_RUN_TESTS OFF CACHE BOOL "" FORCE)

    add_subdirectory(${LLAMA_SRC} ${CMAKE_CURRENT_BINARY_DIR}/llama-build EXCLUDE_FROM_ALL)

    # Optimize ggml/llama kernels even in debug APKs so real on-device token generation is fast.
    foreach(_opt_target ggml ggml-base ggml-cpu llama ggml-vulkan)
        if(TARGET ${_opt_target})
            target_compile_options(${_opt_target} PRIVATE -O3 -DNDEBUG)
        endif()
    endforeach()

    add_library(droidnux_llama SHARED
        llama_jni.cpp
    )

    target_include_directories(droidnux_llama PRIVATE
        ${LLAMA_SRC}/include
        ${LLAMA_SRC}/ggml/include
    )

    target_compile_options(droidnux_llama PRIVATE
        -O2
        -fvisibility=hidden
        -Wno-deprecated-declarations
    )

    target_link_options(droidnux_llama PRIVATE
        -Wl,-z,max-page-size=16384
    )

    target_link_libraries(droidnux_llama llama android ${log-lib})

    if(DROIDNUX_GPU_OFFLOAD_ACTIVE)
        if(NOT TARGET ggml-vulkan)
            message(FATAL_ERROR "DROIDNUX_GPU_OFFLOAD=ON but the ggml-vulkan target was not created "
                                "(find_package(Vulkan) failed or llama.cpp dropped the backend).")
        endif()
        if(NOT TARGET Vulkan::Vulkan)
            message(FATAL_ERROR "DROIDNUX_GPU_OFFLOAD=ON but Vulkan::Vulkan is undefined; "
                                "the NDK sysroot has no usable libvulkan.so stub.")
        endif()
        target_link_libraries(droidnux_llama Vulkan::Vulkan)
        target_compile_definitions(droidnux_llama PRIVATE DROIDNUX_GPU_OFFLOAD_BUNDLED=1)

        # Shaderc + glslang + SPIRV-Tools get their own -O3/N DEBUG pass: they are the hot path of
        # the first-token shader compile and are otherwise built at debug -O0 inside a debug APK.
        foreach(_vk_target ggml-vulkan ggml-vulkan-shaderc)
            if(TARGET ${_vk_target})
                target_compile_options(${_vk_target} PRIVATE -O3 -DNDEBUG)
            endif()
        endforeach()

        get_target_property(_vk_libs droidnux_llama LINK_LIBRARIES)
        message(STATUS "DROIDNUX_GPU_OFFLOAD=ON: libdroidnux_llama.so links ${_vk_libs}")
    else()
        target_compile_definitions(droidnux_llama PRIVATE DROIDNUX_GPU_OFFLOAD_BUNDLED=0)
    endif()
else()
    message(STATUS "third_party/llama.cpp not found; skipping libdroidnux_llama.so (runtime reports UNAVAILABLE)")
endif()
