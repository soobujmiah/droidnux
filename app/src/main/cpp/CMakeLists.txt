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
    set(GGML_VULKAN OFF CACHE BOOL "" FORCE)

    add_subdirectory(${LLAMA_SRC} ${CMAKE_CURRENT_BINARY_DIR}/llama-build EXCLUDE_FROM_ALL)

    # Optimize ggml/llama kernels even in debug APKs so real on-device token generation is fast.
    foreach(_opt_target ggml ggml-base ggml-cpu llama)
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
else()
    message(STATUS "third_party/llama.cpp not found; skipping libdroidnux_llama.so (runtime reports UNAVAILABLE)")
endif()
