# M3 Hardware Qualification Report

```yaml
date: 2026-12-24
main_commit_tested: 15fdfd28c9ded6bace02f96155b39635b7f75612
ci_run: "51550642406 (Android M3 CI, SUCCESS)"
stabilization_branch: arena/4168f481-droidnux
target_device: Xiaomi 25053RT47C (Redmi Turbo 4 Pro, Snapdragon 8s Gen 4 / SM8735, Adreno (TM) 825, Android 16 / API 36, arm64-v8a)
m3_qualification_status: PARTIALLY_DEVICE_QUALIFIED
export_timestamp: 2026-12-24T09:20:56.435Z
```

## 1. Evidence Separation & Cryptographic Provenance

| Evidence Category | Status | Exact Reference & Details |
|---|---|---|
| **Source-based research** | Recorded (`ADR-0004`, `ADR-0013`) | Vulkan 1.0 `BufferBlock` compute contract; NNAPI deprecated in Android 15 (excluded as default); SoC marketing specs never prove third-party app access. |
| **CI automated verification** (`15fdfd2`) | **PASSED** (`51550642406`) | Host C11 `pty_core` / `runtime_cpu` / `spirv_validator` PASS; Khronos NDK `spirv-val --target-env vulkan1.0` PASS; `:core:test` `42/42`; `:app:testDebugUnitTest` `22/22`; `:app:lintDebug` `0E/18W`; `readelf -lW` **`0x4000` (16 KiB)** on **8/8** `.so` libs; post-merge Debug APK `17754805070` (`a644453819613345d3c744519c1171a62928deb45efaefdeb89d0969dab14555`); unsigned release `17753518700` (`bb87a08a9ad1275a5c588b05b0c40b6d2a528cea6ba6afb19c37c3cafd7fbe52`, `unsigned-release-not-installable`). |
| **Emulator verification** | NOT RUN | No Android emulator attached to CI runner or sandbox. |
| **Prior M2.x baseline upload** (`0.2.1-m2x-debug`, `51536928874`) | Supporting baseline only | `summary-2.txt`, `manifest-3.json`, `capabilities-3.json` (`pageSize=4096B`, RAM `3642/11233 MB`, thermal `NONE`). |
| **Physical-device M3 Schema v3 export** (`0.3.0-m3-debug`, `15fdfd2`, `51550642406`) | **VERIFIED 64/64 SHA-256** | `manifest-4.json` `fcd4089d50d1e613fd608ea6e122ad183e09156182278accba2a8afce95511c6`; `capabilities-4.json` `2cf5863b43983ab3d55ab860a007adda1e655d1fe50ae0d17463bf4e7d5e4a3b`; `droidnux-logs.txt` (`logs.jsonl`) `853e8fc1e49c16a375f2d64da7d13754c18cc53acf816e5a98c86d3a167b9c8c`; `summary-3.txt` `656bf834da93f150d64fec9d3cc85c8d6e44fb8c8ff88a70ce9f934cc03904f0`. `errors=[]`, `redactions_applied=[]`, zero PII/secrets. |

## 2. Backend Qualification Matrix (Xiaomi `25053RT47C` / Android 16 API 36 / `15fdfd2`)

| Backend | Observed Device Facts | Runtime Bundled | Evidence Tier on Device | Qualification Status |
|---|---|---|---|---|
| **CPU (`cpu-baseline`)** | `arm64-v8a / 8 cores`, `ARM64 NEON + DotProd + I8MM`, `native=true` (`libdroidnux_runtime.so`), RAM `3859/11233 MB`, free `58035 MB` | Yes (C11 + Kotlin JVM fallback) | `SUSTAINED_STABILITY` *(note: app promotes after 10× synthetic loop; not sustained thermal soak)* | **`CPU-01`: `VERIFIED`** (synthetic verification kernels only) |
| **GPU Graphics (GLES / Vulkan gfx)** | `OpenGL ES 3.2 V@0800.48 (GIT@2fbb164246, Date:07/01/25)`, `Adreno (TM) 825`, `vkLoader=true`, `vkApi=1.3.284`, `vkGfx=true` | Yes (read-only EGL/GLES + `dlopen` Vulkan probe) | Discovered on device | Graphics ≠ Compute (tracked separately under `HW-01`) |
| **GPU Compute (`gpu-vulkan-spirv`)** | `Adreno (TM) 825`, Vulkan `1.3.284`, `driver=2150760496`, `vkCompute=true`, `vec_transform_i32.spv` (`848 B`) executed bit-exact (`09:19:53Z`, `fallback=none`, 3 benchmark runs `stability=true`, `0` errors) | Yes (`848 B` precompiled SPIR-V 1.0, zero `shaderc`) | `CORRECT_EXECUTION` | **`GPU-01`: `VERIFIED`** (`VEC_TRANSFORM_I32` only); **`GPU-02`: `IMPLEMENTED_UNVERIFIED`** (no on-device GPU-failure→CPU fallback trace yet) |
| **NPU / DSP (`npu-unbundled`)** | `npu_hint_detected=true`, `npu_status=UNAVAILABLE`, `nnapi_default_excluded=true` | **No** (intentionally unbundled per owner decision) | `NONE` | **`NPU-03`: `VERIFIED`** (safe refusal); **`NPU-01`: `IMPLEMENTED_UNVERIFIED`** (no vendor SDK); **`NPU-02`: `NOT_STARTED`** |

## 3. Real-Device Benchmark Measurements (`15fdfd2`, Xiaomi `25053RT47C`, Android 16 / API 36)

| Workload | Backend | Reported Throughput | Qualification Level | Measurement Methodology & Honest Limitations |
|---|---|---|---|---|
| `vec_transform_i32_4096` (int32) | `gpu-vulkan-spirv` (Vulkan `1.3.284`, Adreno 825) | **`0.68 MOps/s`** | `CORRECT_EXECUTION` | `runtime_vulkan.c` creates & tears down `dlopen` + `VkInstance` + `VkDevice` + `VkBuffer`s + `VkShaderModule` + `VkPipeline` + `VkCommandPool` + `VkFence` **on every call**, and runs `local_size_x = 1` (`4096` single-thread workgroups). Throughput reflects per-dispatch setup/teardown overhead (~12 ms/call), **NOT** Adreno 825 shader ALU peak. Do **not** compare directly to CPU float32 MFLOP/s! |
| `vec_dot_f32_4096` (float32) | `cpu-baseline` (`libdroidnux_runtime.so`, C11) | **`181.62 MFLOP/s`** | `SUSTAINED_STABILITY` *(10× short loop)* | Synthetic micro-benchmark only; NOT LLM/vision inference throughput. |
| `gemm_f32_32x32` (float32) | `cpu-baseline` (`libdroidnux_runtime.so`, C11) | **`473.76 MFLOP/s`** | `SUSTAINED_STABILITY` *(10× short loop)* | Synthetic 32×32 matrix multiply only; NOT LLM/vision inference throughput. |

- **Stability & Cancellation:** `stability=true` and `cancel=true` recorded across 3 consecutive suite runs (`09:20:11Z`, `09:20:15Z`, `09:20:17Z`), `errors=0`.
- **Thermal caveat:** `thermal_status = NONE` is a single idle OS snapshot, **NOT** proof of sustained thermal stability or absence of throttling.
- **Export gap found & fixed (`HW-03`):** `manifest-4.json` / `summary-3.txt` did not include `median_ms`, `p95_ms`, `iterations`, `warmup`, `thermal_before->after`, or `fallback` per workload; fixed on `arena/4168f481-droidnux` (`DroidNuxViewModel.kt`).

## 4. Feature-by-Feature M3 Qualification Audit

| Feature ID | Acceptance Summary | Previous | **New Status** | Key Remaining Criteria |
|---|---|---|---|---|
| `HW-01` | API, provider, driver & evidence level reported | `IMPLEMENTED_UNVERIFIED` | **`VERIFIED`** | Scoped to `25053RT47C` / API 36. Stale startup `capabilities-4.json` bug fixed on `arena/4168f481-droidnux`. |
| `CPU-01` | Correctness, threading & sustained tests pass | `IMPLEMENTED_UNVERIFIED` | **`VERIFIED`** | Scoped to synthetic kernels & 10× stability; sustained thermal soak = `QUAL-02`. |
| `GPU-01` | Supported API produces correct output | `IMPLEMENTED_UNVERIFIED` | **`VERIFIED`** | Scoped strictly to `VEC_TRANSFORM_I32` SPIR-V 1.0 on Adreno 825 / Vulkan `1.3.284`. |
| `GPU-02` | Resource lifecycle & fallback tested | `IMPLEMENTED_UNVERIFIED` | **`IMPLEMENTED_UNVERIFIED`** | On-device GPU-failure→CPU fallback (`last_fallback_reason` non-null) not yet exercised. |
| `NPU-01` | Provider & access verified per device | `IMPLEMENTED_UNVERIFIED` | **`IMPLEMENTED_UNVERIFIED`** | Hardware hint only; no vendor NPU SDK (QNN/LiteRT) bundled. |
| `NPU-02` | Execution backend | `NOT_STARTED` | **`NOT_STARTED`** | Intentionally deferred to M4 per owner decision. |
| `NPU-03` | Unsupported paths fail safely & observably | `IMPLEMENTED_UNVERIFIED` | **`VERIFIED`** | Scoped to unbundled `UNAVAILABLE` refusal & zero errors on `25053RT47C`. |
| `HW-02` | Routing uses capability & qualification metadata | `IMPLEMENTED_UNVERIFIED` | **`IMPLEMENTED_UNVERIFIED`** | `AUTO` selection + live fallback trace not yet captured; `capabilities-4.json` staleness fixed. |
| `HW-03` | Correctness, latency, throughput & thermals measured | `IMPLEMENTED_UNVERIFIED` | **`IMPLEMENTED_UNVERIFIED`** | Latency (`med`/`p95`) & `thermal_before->after` export added on `arena/4168f481-droidnux`; sustained thermal = `QUAL-02`. |

## 5. Runtime Page Size vs Native ELF Alignment
- **Device runtime OS page size (`sysconf(_SC_PAGESIZE)`):** **`4096 B`** on Xiaomi `25053RT47C`.
- **CI native ELF `LOAD` alignment (`readelf -lW`):** **`0x4000` (16 KiB)** across all 8 `.so` libs (`libdroidnux_pty.so`, `libdroidnux_runtime.so`, transitive).
- These are distinct properties (`osPageSize=4096B` is clarified in `summary.txt` on `arena/4168f481-droidnux`).

## 6. Preserved M2.x Items
- `TERM-01`: **`IN_PROGRESS`** (PTY availability verified; live-typing UX test report not yet submitted).
- `QUAL-01`: **`IN_PROGRESS`** (Robolectric API 29/31/33/35 only; physical API 29–35 hardware untested).
- `AND-06`: **`IN_PROGRESS`** (public SDK adapters; full version-matrix verification pending).
- `ADR-0002` (`zproot` vs `PRoot`): **`PENDING_DEVICE_SPIKE`**.
- Release signing: **`unsigned-release-not-installable`**.

## 7. Follow-Up Owner Device Confirmation (`4bef1487e02e`, PR #6 run `51558212318`, `2026-12-24T12:04:16.416Z`)
- Confirmed directly on Xiaomi `25053RT47C` (`manifest-5.json`, `capabilities-5.json`, `summary-4.txt`, `errors=[]`, `redactions_applied=[]`):
  - `Stopped 1 active session(s) reason=TERMINATED_BY_LIFECYCLE trigger=user_stop_all` logged cleanly (`11:54:00.164Z`).
  - `osPageSize=4096B (ELF LOAD alignment checked separately in CI)` rendered cleanly.
  - `workstation.compute_broker` in `capabilities-5.json` reports live `CPU=CORRECT_EXECUTION; GPU=NONE (unavailable); NPU=UNAVAILABLE` (`evidence_level=E1`), matching `manifest-5.json`.
  - Zero stale `"M1–M2 baseline"`, `"arrives in M3"`, `"M2.4"`, or `"in M2"` strings in `capabilities-5.json`.
- Two UX/observability gaps surfaced and fixed in the follow-up commit on `arena/4168f481-droidnux`:
  1. `VulkanGpuComputeBackend.syncDiscovery()` now reflects read-only `DISCOVERED` state with `"Compute queue discovered; not yet initialized (run Prefer GPU -> Verify Compute)."` instead of falsely printing `"Vulkan compute unavailable."` when `vkCompute=true` before first verification.
  2. Added **On-Device Verification Checklist** (11 checks persisted in `files/diagnostics/qualification_checklist.json`, read-only auto hints never auto-passing manual `TERM-01*` checks) and one-tap **Copy Full Report (For Dev / Agent)** (plus **Save Full (.txt)**) directly on `DiagnosticsScreen`, embedding checklist + `manifest.json` + `capabilities.json` + full redacted `logs.jsonl` + audit events + SHA-256 section checksums without requiring ZIP export.
