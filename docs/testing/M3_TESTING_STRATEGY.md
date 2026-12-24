# M3 Testing Strategy — Hardware Runtime Platform

## 1. Automated CI Verification Layers (GitHub Actions — `Android M3 CI`)

| Layer | Suite / Check | What It Proves | What It Does **NOT** Prove |
|---|---|---|---|
| Host C11 CPU kernels | `gcc -std=c11 -Wall -Wextra -Werror -O2` (`test_runtime_cpu.c`) | Bit-exact `vec_transform_i32`, `vec_dot_f32`, `gemm_f32`, null/limit rejection | ARM64 thermal throttling or NEON throughput on Xiaomi `25053RT47C` |
| Host C11 SPIR-V validator | `test_spirv_validator.c` against `vec_transform_i32.spv` | Magic, version, ID bound, alignment, `Shader` cap, `GLCompute` entry, corruption rejection | GPU driver pipeline compilation |
| Khronos `spirv-val` | `$ANDROID_HOME/ndk/29.0.14206865/shader-tools/linux-x86_64/spirv-val --target-env vulkan1.0` | Official SPIR-V 1.0 module conformance (or explicit warning if binary missing in runner image) | Real driver execution |
| `:core` JVM unit tests | `HardwareCapabilityRegistryTest`, `CpuComputeBackendTest`, `NpuRuntimeAdapterTest`, `RuntimeBrokerTest`, `RuntimeBenchmarkSuiteTest`, `DiagnosticBundleBuilderTest` | Capability separation, thermal thread caps, memory/cancel guards, `UNAVAILABLE` NPU, `AUTO`/`PREFER_GPU` routing, fallback traces, Schema v3 backward compat | Physical GPU/NPU execution |
| `:app` Robolectric & Compose tests | `VulkanGpuComputeBackendTest`, `DroidNuxHardwareIntegrationTest`, `DroidNuxPlatformTest`, `DroidNuxApiCompatTest`, `DroidNuxComposeNavigationTest`, `DroidNuxTerminalInputTest` | Graphics-only rejection, bit-exact validation, mismatch/sync/thermal errors, `RuntimeScreen` UI honesty, Schema v3 export, API 29/31/33/35 SDK guards | Physical Vulkan driver behavior or API 29–35 hardware |
| Static & Binary checks | `verify_repo_hygiene.sh`, `:app:lintDebug`, `readelf -lW` | Zero forbidden permissions/secrets, `0` lint errors, `0x4000` (16 KiB) alignment on `libdroidnux_pty.so` & `libdroidnux_runtime.so` | Runtime stability on real device |

## 2. Physical-Device Qualification (Owner Required — Xiaomi `25053RT47C`, Android 16 / API 36)

Only real-device execution can promote:
- `GPU-01` / `GPU-02` to `VERIFIED` (requires `Prefer GPU` → `Verify Compute` returning `BIT_EXACT_MATCH` on Adreno 825 with `libdroidnux_runtime.so`, plus repeated stability).
- `CPU-01` / `HW-01` / `HW-02` / `HW-03` to `VERIFIED` (requires captured Schema v3 export from `droidnux-m3-debug.apk`).
- `TERM-01` to `VERIFIED` (separate owner live-typing test).
