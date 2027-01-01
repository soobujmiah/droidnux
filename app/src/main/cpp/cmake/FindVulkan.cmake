# DroidNux Android-only FindVulkan shim.
#
# Upstream ggml/llama.cpp calls `find_package(Vulkan REQUIRED)` for the ggml-vulkan backend,
# which expects a desktop Vulkan SDK (`$VULKAN_SDK/include`, `$VULKAN_SDK/lib/libvulkan.so`,
# `glslc`). None of that exists for an Android cross-build, and `shaderc` (the runtime GLSL
# compiler ggml-vulkan needs) is fetched and cross-compiled separately by ggml itself, so no
# host `glslc` is required here.
#
# What Android does provide — and all that ggml-vulkan needs — is inside the NDK sysroot:
#   * headers:  <sysroot>/usr/include/vulkan/vulkan.h  (Vulkan-Headers, API 24+)
#   * stub:     <sysroot>/usr/lib/<triple>/[<api>/]libvulkan.so  (linker stub; the real loader
#                is provided by the device at runtime, so no libvulkan.so is packaged in the APK)
#
# This module resolves exactly those two paths and defines the `Vulkan::Vulkan` imported target
# that ggml imports, then reports NOT FOUND with a precise diagnostic otherwise so a broken
# toolchain fails the build loudly instead of silently producing a CPU-only shim.

set(_dn_vulkan_ndk "${CMAKE_ANDROID_NDK}")
if(NOT _dn_vulkan_ndk)
    set(_dn_vulkan_ndk "$ENV{ANDROID_NDK_ROOT}")
endif()

if(NOT _dn_vulkan_ndk AND CMAKE_TOOLCHAIN_FILE MATCHES "ndk/([^/]+)/build/cmake/android\\.toolchain\\.cmake")
    get_filename_component(_dn_vulkan_ndk "${CMAKE_TOOLCHAIN_FILE}" DIRECTORY)
    get_filename_component(_dn_vulkan_ndk "${_dn_vulkan_ndk}" DIRECTORY)
    get_filename_component(_dn_vulkan_ndk "${_dn_vulkan_ndk}" DIRECTORY)
endif()

if(WIN32)
    set(_dn_vulkan_host "windows-x86_64")
elseif(APPLE)
    set(_dn_vulkan_host "darwin-x86_64")
else()
    set(_dn_vulkan_host "linux-x86_64")
endif()

set(_dn_vulkan_sysroot "${_dn_vulkan_ndk}/toolchains/llvm/prebuilt/${_dn_vulkan_host}/sysroot")

# Map the Android ABI to the NDK target triple used by the platform library directories.
set(_dn_vulkan_triple "")
if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(_dn_vulkan_triple "aarch64-linux-android")
elseif(ANDROID_ABI STREQUAL "armeabi-v7a")
    set(_dn_vulkan_triple "arm-linux-androideabi")
elseif(ANDROID_ABI STREQUAL "x86")
    set(_dn_vulkan_triple "i686-linux-android")
elseif(ANDROID_ABI STREQUAL "x86_64")
    set(_dn_vulkan_triple "x86_64-linux-android")
endif()

# ANDROID_PLATFORM_LEVEL (e.g. "29") is set by the NDK toolchain file; the platform dir is
# optional in the sysroot layout, so both `<triple>/` and `<triple>/<api>/` are searched.
set(_dn_vulkan_api "${ANDROID_PLATFORM_LEVEL}")
if(NOT _dn_vulkan_api AND ANDROID_PLATFORM MATCHES "android-([0-9]+)")
    set(_dn_vulkan_api "${CMAKE_MATCH_1}")
endif()

# Include locations, most specific first: explicit env override (set by CI after probing the NDK),
# then the NDK sysroot, then the legacy NDK `sources/third_party/vulkan/include` tree.
set(_dn_vulkan_include_hints "")
if(DEFINED ENV{DROIDNUX_NDK_VULKAN_HEADER} AND EXISTS "$ENV{DROIDNUX_NDK_VULKAN_HEADER}")
    get_filename_component(_dn_vulkan_header_dir "$ENV{DROIDNUX_NDK_VULKAN_HEADER}" DIRECTORY)
    get_filename_component(_dn_vulkan_header_dir "${_dn_vulkan_header_dir}" DIRECTORY)
    list(APPEND _dn_vulkan_include_hints "${_dn_vulkan_header_dir}")
endif()
list(APPEND _dn_vulkan_include_hints
    "${_dn_vulkan_sysroot}/usr/include"
    "${_dn_vulkan_ndk}/sources/third_party/vulkan/include"
)

# Library hints, most specific first. The DROIDNUX_NDK_LIBVULKAN env hint stays FIRST but is
# now only ever exported by CI after the preflight scan verified (llvm-nm) that the stub
# actually exports the Vulkan 1.1 symbols ggml-vulkan links against. Before that scan existed,
# the hint directory was picked by arbitrary `find` traversal order and could point at an
# old API-level stub carrying only Vulkan 1.0 symbols, which failed the link with
# "undefined symbol: vkGetPhysicalDeviceFeatures2" nondeterministically on identical sources
# (2027-01-01, runs 53176625109/53181285509/53182080104). Without the env hint, the build's
# own platform-level directory is the natural next choice, then the ABI directory, then the
# plain sysroot lib dir.
set(_dn_vulkan_lib_hints "")
if(DEFINED ENV{DROIDNUX_NDK_LIBVULKAN} AND EXISTS "$ENV{DROIDNUX_NDK_LIBVULKAN}")
    get_filename_component(_dn_vulkan_lib_dir "$ENV{DROIDNUX_NDK_LIBVULKAN}" DIRECTORY)
    list(APPEND _dn_vulkan_lib_hints "${_dn_vulkan_lib_dir}")
endif()
if(_dn_vulkan_triple)
    if(_dn_vulkan_api)
        list(APPEND _dn_vulkan_lib_hints "${_dn_vulkan_sysroot}/usr/lib/${_dn_vulkan_triple}/${_dn_vulkan_api}")
    endif()
    list(APPEND _dn_vulkan_lib_hints "${_dn_vulkan_sysroot}/usr/lib/${_dn_vulkan_triple}")
endif()
list(APPEND _dn_vulkan_lib_hints "${_dn_vulkan_sysroot}/usr/lib")

find_path(Vulkan_INCLUDE_DIR
    NAMES vulkan/vulkan.h
    HINTS ${_dn_vulkan_include_hints}
)
find_library(Vulkan_LIBRARY
    NAMES vulkan
    HINTS ${_dn_vulkan_lib_hints}
)

set(Vulkan_INCLUDE_DIRS "${Vulkan_INCLUDE_DIR}")
set(Vulkan_LIBRARIES "${Vulkan_LIBRARY}")
set(Vulkan_GLSLC_EXECUTABLE "")

include(FindPackageHandleStandardArgs)
find_package_handle_standard_args(Vulkan
    REQUIRED_VARS Vulkan_LIBRARY Vulkan_INCLUDE_DIR
    REASON_FAILURE_MESSAGE
        "Android NDK sysroot is missing Vulkan headers/libvulkan.so (NDK=${_dn_vulkan_ndk}, ABI=${ANDROID_ABI}, api=${_dn_vulkan_api})."
)

# ggml-vulkan is written against Vulkan-Hpp (`vulkan/vulkan.hpp`), which the NDK sysroot does not
# ship (it only carries the C headers). Fetch the official header-only package, sha256-pinned, and
# prefer it for includes; the loader library still comes from the NDK stub so nothing is packaged.
if(NOT Vulkan_INCLUDE_DIR OR NOT EXISTS "${Vulkan_INCLUDE_DIR}/vulkan/vulkan.hpp")
    include(FetchContent)
    set(DROIDNUX_VULKAN_HEADERS_URL
        "https://codeload.github.com/KhronosGroup/Vulkan-Headers/tar.gz/refs/tags/v1.3.296")
    set(DROIDNUX_VULKAN_HEADERS_SHA256
        "e204e0b3c19f622d197df945737f5db913d6621830999b8578d34e80a7c90585")
    message(STATUS "FindVulkan(Android): fetching Vulkan-Headers 1.3.296 for vulkan/vulkan.hpp")
    FetchContent_Declare(droidnux_vulkan_headers
        URL "${DROIDNUX_VULKAN_HEADERS_URL}"
        URL_HASH "SHA256=${DROIDNUX_VULKAN_HEADERS_SHA256}"
        SOURCE_SUBDIR "unused")
    FetchContent_MakeAvailable(droidnux_vulkan_headers)
    if(EXISTS "${droidnux_vulkan_headers_SOURCE_DIR}/include/vulkan/vulkan.hpp")
        set(Vulkan_INCLUDE_DIR "${droidnux_vulkan_headers_SOURCE_DIR}/include")
    else()
        message(WARNING "Vulkan-Headers download did not provide vulkan/vulkan.hpp")
    endif()
endif()

# GLOBAL: ggml calls find_package(Vulkan) from ggml/src/ggml-vulkan, and the imported target must
# stay visible to this top-level CMakeLists (which links it into libdroidnux_llama.so).
if(Vulkan_FOUND AND NOT TARGET Vulkan::Vulkan)
    add_library(Vulkan::Vulkan UNKNOWN IMPORTED GLOBAL)
    set_target_properties(Vulkan::Vulkan PROPERTIES
        IMPORTED_LOCATION "${Vulkan_LIBRARY}"
        INTERFACE_INCLUDE_DIRECTORIES "${Vulkan_INCLUDE_DIR}"
    )
endif()

mark_as_advanced(Vulkan_INCLUDE_DIR Vulkan_LIBRARY)
