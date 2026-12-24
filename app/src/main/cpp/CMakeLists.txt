cmake_minimum_required(VERSION 3.22.1)
project(droidnux_native C)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)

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
