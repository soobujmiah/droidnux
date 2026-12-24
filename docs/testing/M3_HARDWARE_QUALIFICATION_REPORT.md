# M3 Hardware Qualification Report

```yaml
date: 2026-12-24
branch: arena/bb73afc7-droidnux
target_device: Xiaomi 25053RT47C (Snapdragon 8s Gen 4 / SM8735, Adreno 825, Android 16 / API 36, arm64-v8a)
m3_qualification_status: PENDING_PHYSICAL_DEVICE_TEST
```

## 1. Evidence Separation

| Evidence Category | Current State | Details |
|---|---|---|
| **Source-based research** | Recorded (`ADR-0004`, `ADR-0013`) | Vulkan 1.0 `BufferBlock` compute compatibility; NNAPI deprecated in Android 15 (excluded as default); Snapdragon 8s Gen 4 Hexagon NPU marketing spec does not prove app access. |
| **Owner M2.x baseline upload** (`0.2.1-m2x-debug`, commit `fd333bc7...`, run `51536928874`) | Recorded (supporting baseline only) | `summary-2.txt` SHA-256 `c8a6a06a4ac890c733c4b351c914ba5b10e6bb8de4c7f9f552b017310b88048c`, `manifest-3.json` `cff3e9ad691cf6b11a4cddc2fb69e2354e45bf61300bacbdcb8cbe932c72045a`, `capabilities-3.json` `65669a4381fefef52b7a2402415ee3e993b8f585cd59450ea61c5664cc0b19db`. Confirms RAM `3642/11233 MB`, thermal `NONE`, `pageSize=4096B`, zero errors, stale `"in M1"` strings cleared. **Does NOT verify `TERM-01` or M3 hardware backends.** |
| **CI automated verification** | See PR CI run URL | Runs host C11 CPU + SPIR-V validator, Khronos `spirv-val`, `:core` + `:app` unit/Robolectric/Compose tests, lint, 16 KiB ELF alignment, debug & unsigned release APKs. |
| **Emulator verification** | NOT RUN | No Android emulator attached to GitHub Actions runner or sandbox. |
| **Physical-device M3 qualification** | **NOT RUN (pending owner)** | Zero GPU compute, CPU C11 runtime, or benchmark measurements exist yet on Xiaomi `25053RT47C`. Zero numbers fabricated. |

## 2. Backend Qualification Matrix (Xiaomi `25053RT47C` — Current Honest Tier)

| Backend | Hardware Presence | Runtime Bundled | Current Evidence Tier | Status |
|---|---|---|---|---|
| **CPU (`cpu-baseline`)** | ARM64 (device confirmed via M2/M2.x uploads) | Yes (C11 `libdroidnux_runtime.so` + Kotlin JVM fallback) | `CORRECT_EXECUTION` *(CI JVM & host C11 only)* | **`IMPLEMENTED_UNVERIFIED`** (awaiting device export) |
| **GPU Graphics (GLES / Vulkan gfx)** | Adreno 825 (SoC spec; not yet probed by M3 app) | Yes (read-only EGL/GLES + `dlopen` Vulkan probe) | `NONE` on device | **`IMPLEMENTED_UNVERIFIED`** |
| **GPU Compute (Vulkan SPIR-V 1.0)** | Unknown until probed | Yes (`848 B` precompiled SPIR-V, zero `shaderc`) | `NONE` on device | **`IMPLEMENTED_UNVERIFIED`** |
| **NPU / DSP (`npu-unbundled`)** | Unknown until read-only probe | **No** (intentionally unbundled per owner decision; NNAPI excluded) | `NONE` | **`UNAVAILABLE`** (`NPU-02` remains `NOT_STARTED`) |

## 3. Preserved Unresolved Items
- `TERM-01`: `IN_PROGRESS` (awaiting owner live-typing acceptance on Xiaomi `25053RT47C`).
- `QUAL-01`: `IN_PROGRESS` (API 29–35 physical hardware untested; Robolectric SDK matrix is JVM-only).
- `ADR-0002` (`zproot` vs `PRoot`): `PENDING_DEVICE_SPIKE`.
- Release signing: `unsigned-release-not-installable` (secrets not configured).
