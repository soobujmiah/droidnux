# M3 Implementation — Hardware Runtime Platform (`0.3.0-m3`, `versionCode = 4`)

```yaml
milestone: M3 — Hardware Runtime Platform
branch: arena/bb73afc7-droidnux
base_main: 046a50de0f28c5b6ef63f9aa8aa6770501d3d12d
adrs: [ADR-0004, ADR-0013]
status: IMPLEMENTED_UNVERIFIED (awaiting CI green + Xiaomi 25053RT47C physical-device qualification)
```

## 1. Architecture Summary

DroidNux M3 implements a modular, evidence-graded Hardware Runtime Platform across `:core`, `:app`, and a dedicated native C11 library (`libdroidnux_runtime.so`, built with `-Wall -Wextra -Werror -Wl,-z,max-page-size=16384`):

| Workstream | Key Files | Design Highlights & Owner Decisions |
|---|---|---|
| **M3.1** Capability Foundation (`HW-01`, `NPU-01`) | `core/.../hardware/HardwareModels.kt`, `app/.../platform/hardware/AndroidHardwareDiscovery.kt` | 5-tier `EvidenceTier` (`ADR-0013`), 7-state `HardwareCapabilityState`, `/proc/cpuinfo` ISA parser, EGL/GLES pbuffer graphics probe, `dlopen` Vulkan probe, read-only NPU/DSP hint probe. |
| **M3.2** CPU Runtime (`CPU-01`) | `core/.../hardware/ComputeModels.kt`, `CpuComputeBackend.kt`, `app/src/main/cpp/runtime_cpu.{h,c}` | Mandatory deterministic baseline & fallback (`vec_transform_i32`, `vec_dot_f32`, `gemm_f32`), thermal thread capping, memory budget limit, cooperative cancellation, C11 native hook with JVM fallback. |
| **M3.3** GPU Capability Foundation (`GPU-01`, `GPU-02`) | `app/src/main/cpp/runtime_vulkan.{h,c}`, `app/src/main/cpp/spirv_validator.{h,c}` | `VK_NO_PROTOTYPES` + `dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL)` — zero mandatory `DT_NEEDED: libvulkan.so`. Separates `VK_QUEUE_GRAPHICS_BIT` from `VK_QUEUE_COMPUTE_BIT` strictly. |
| **M3.4** Precompiled SPIR-V Vulkan Compute (`GPU-01`, `GPU-02`) | `scripts/generate_spirv_kernel.py`, `app/src/main/assets/kernels/vec_transform_i32.spv` (`848 B`, SHA-256 `06073a5f...`, `LocalSize = 64`, regenerated in `0.5.3-m4` after the opcode/LocalSize defects), `runtime_jni.c`, `NativeRuntimeBridge.kt`, `VulkanGpuComputeBackend.kt` | **No `shaderc` or runtime shader compiler bundled.** Minimal Vulkan 1.0 SPIR-V (`BufferBlock` + `StorageClass Uniform`, `out[i] = in[i] * 3u + 7u`, one workgroup per 64 elements via `vk_dispatch.c`). Validated structurally before `vkCreateShaderModule`, 5s fence timeout, full reverse-order cleanup on every path, bit-exact readback check before promoting to `CORRECT_EXECUTION`. |
| **M3.5** NPU/DSP Adapter Boundary (`NPU-01`–`03`) | `core/.../hardware/NpuRuntimeAdapter.kt` | **`UnbundledNpuRuntimeAdapter` always reports `UNAVAILABLE`.** No QNN/LiteRT bundled. **NNAPI excluded as default** (deprecated in Android 15). Presence ≠ app access. `NPU-02` intentionally remains `NOT_STARTED` until M4. |
| **M3.6** Unified Runtime Broker (`HW-02`) | `core/.../hardware/RuntimeBroker.kt`, `app/.../di/AppContainer.kt` | Capability- and qualification-driven routing (**zero hardcoded SoC/GPU names**). `AUTO` never selects an unqualified backend (`< CORRECT_EXECUTION`). `PREFER_GPU` allows explicit qualification trial with mandatory CPU fallback & `FallbackRecord`. |
| **M3.7** Diagnostics Schema v3 & Compose UI | `core/.../diagnostics/DiagnosticModels.kt`, `app/.../ui/screens/RuntimeScreen.kt`, `DroidNuxViewModel.kt`, EN/BN `strings.xml` | Backward-compatible **Schema v3** adds optional `hardware_runtime` section + `summary.txt` lines. `RuntimeScreen` reachable from Home (`Hardware Runtime (M3)`) and Capabilities (`Runtime`). Zero PII/serials logged. |
| **M3.8** Benchmark & Reliability Suite (`HW-03`) | `core/.../hardware/RuntimeBenchmarkSuite.kt`, `DroidNuxHardwareIntegrationTest.kt` | Deterministic workloads (`vec_transform_i32_4096`, `vec_dot_f32_4096`, `gemm_f32_32x32`), warmup, median/p95 ms, throughput, 10× stability check, cancellation check. **Zero fabricated numbers.** |

## 2. Preserved Security & Scope Invariants
- Zero new Android permissions (`INTERNET`, broad storage, and `AccessibilityService` remain absent/excluded).
- Zero M4–M8 features implemented (no LLM weights, no model downloads, no cron, no hosting).
- `TERM-01` and `QUAL-01` remain `IN_PROGRESS`; `ADR-0002` (`zproot` vs `PRoot`) remains `PENDING_DEVICE_SPIKE`; release APK remains unsigned (`unsigned-release-not-installable`).
- Existing M1/M2/M2.x PTY, terminal, workspace, SAF, settings, localization, and diagnostics remain intact.

## 3. GPU-03 Slice A — Persistent Vulkan Compute Context (`2027-01-01`, PR #53)

`runtime_vulkan.c` no longer creates and destroys `VkInstance`/`VkDevice`/shader module/pipeline on every dispatch. Exec now uses a process-wide persistent context, serialized by a `pthread_mutex`:

- **Cached for the process lifetime:** loader handle, instance, physical-device selection, logical device + compute queue, all function pointers, and the command pool.
- **Pipeline cache:** up to 4 entries keyed by FNV-1a-64 over the SPIR-V bytes; exact-hit reuse, first-empty or approximate-LRU victim on miss (host-testable core in `vk_pool_core.h`; `test_vk_pool_core.c` runs in CI with `-Wall -Wextra -Werror`).
- **Buffer pool:** one host-visible `HOST_VISIBLE|HOST_COHERENT` buffer pair, persistently mapped, grow-only capacity; uploads/downloads are `memcpy` on the persistent mappings.
- **Per-call objects (cheap, uncached):** descriptor pool + set, command buffer, fence.
- **Failure policy (unchanged honesty):** the exec error-code family is identical, so `RuntimeBroker` CPU fallback and all `UNSUPPORTED` reporting behave exactly as before. A Vulkan error on a cached object destroys the context after a confirmed device-idle drain and the next dispatch rebuilds it transparently; unconfirmed GPU completion quarantines the context (never reused, never destroyed) exactly like the pre-pool deliberate-retain policy.
- **Drill API:** `dn_vulkan_context_reset()` (JNI: `NativeRuntimeBridge.resetVulkanContext()`) destroys an idle context so the rebuild path is testable; quarantined contexts are retained.
- **Emulator instrumentation:** `VulkanPersistentContextAndroidTest` runs a 33-dispatch soak with varied sizes (including buffer-pool growth), a reset/rebuild drill, and a post-reset probe. It skips honestly (`assumeTrue`) on environments without a Vulkan compute device.
- **Still open (unchanged):** GPU timestamp queries (transfer vs compute split), the 1M-element/4 MiB cap raise, and reference-device throughput comparison vs the per-dispatch baseline.
