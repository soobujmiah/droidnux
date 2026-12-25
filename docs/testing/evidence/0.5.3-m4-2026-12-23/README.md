# `0.5.3-m4` — GPU kernel correctness + honest capability rows (`2026-12-23`)

Increment built on top of `0.5.2-m4` (`main` `4d4e962`). It exists because the owner was
re-running the same three CPU/GPU rows every build and the milestone did not move. Reading the
second diagnostic export (`2026-12-25T08:25:07.862Z`, build `4d4e9623e46f`, run `51742743771`)
showed why: **the GPU rows were measuring our own defects**, and the benchmark hid the reason
behind a red `FAILED` count instead of naming it.

## What the owner's export actually contains

| Observation | Value |
|---|---|
| Self-Test | not in this export |
| Extended suite, Standard preset | `verified=24 failed=4 unsupported=1 unavailable=1 notTested=1 cases=37` in `66,428 ms` |
| Extended suite, Quick preset | `verified=24 failed=4 unsupported=1 unavailable=1 notTested=2 cases=37` in `5,875 ms` |
| Real LLM generations | 5 (`30/32/69/152/158` tokens; `1.04–2.80 tok/s`; `language=ENGLISH`, `qualityOk=true`, `retried=false`) |
| Bangla generation | **none** — the Bangla answer path stays unverified in that export |
| Qualification checklist | `pass=0 pending=16` (nothing marked by the owner yet) |

The four `FAILED` cases were never attributed to case ids, because the export only logs counts.
The root causes below explain them.

## Root causes found (all ours, none of them the Adreno driver)

1. **The bundled kernel computed the wrong function.**
   `app/src/main/assets/kernels/vec_transform_i32.spv` emitted `OpISub` where the CPU reference
   (`x * 3 + 7`) needs `OpIMul`, i.e. the GPU produced `(x − 3) + 7 = x + 4`. Any readback
   validation had to fail, no matter the device.
2. **The dispatch grid treated elements as workgroups.**
   `runtime_vulkan.c` compared `maxComputeWorkGroupCount[0]` (65535) against the element count and
   dispatched one workgroup per element (`LocalSize = 1,1,1`). Result: every workload above 65535
   elements was rejected with `rc=-4: Device Vulkan compute limits insufficient for workload`, and
   the 4096-element case ran dispatch-bound at ~`0.53–0.75 MOps/s` (`11–15 ms`).
3. **The broker hid the rejection.**
   `RuntimeBroker` falls back to CPU when the GPU dispatch fails, so the benchmark saw a successful
   CPU result with `fallback != null`, flagged "validation failed", and reported `FAILED` without a
   reason — which is why the export showed four failures and no explanation.

## Fixes in this increment

| Area | Change |
|---|---|
| Kernel | `scripts/generate_spirv_kernel.py` (fixed) now emits `LocalSize = 64` and uses the real `OpIMul` opcode (133, not 132 = `OpISub`); the asset is regenerated from it and CI verifies the checked-in binary matches the generator; the asset is now 64 elements/workgroup and computes `x * 3 + 7` |
| Dispatch | `app/src/main/cpp/vk_dispatch.c/.h` (new): `dn_vk_spirv_local_size_x()` reads the kernel's `LocalSize`, `dn_vk_compute_dispatch_grid()` converts elements → workgroups and rejects only genuine limit violations with the numbers in the message |
| Native test | `app/src/main/cpp/test_vk_dispatch.c` (new, wired into CI): grid arithmetic for 4096/262 144/1 048 576 elements, the old `LocalSize = 1` rejection as a regression case, and a scan proving the asset has `OpIMul` and no `OpISub` |
| Benchmark honesty | GPU cases preflight the real dispatch: a rejection or a CPU fallback is reported as `UNSUPPORTED` with the backend's own message, never as `FAILED`; new `gpu_supported_vector_cap` row records the largest configured size that dispatched |
| Diagnostics | Every `FAILED`/`UNSUPPORTED` case is now written to the log store with its reason, so the next export names the failing case instead of only counting it |
| Bangla evidence (`QUAL-01`) | New `ai_answer_language_bangla` benchmark case runs the real assistant path (`AssistantPrompt` + `AnswerQualityGuard` + one strict retry) and records `expected_language`, `quality_ok`, `issues`, `retried` and an excerpt — so every benchmark run produces Bangla evidence instead of waiting for a manual question |

Host verification available without a device (all pass locally with `gcc 12.2.0`):

```
vk_dispatch host test: OK (LocalSize=64, OpIMul=1, OpISub=0)
ALL HOST SPIR-V VALIDATOR TESTS PASSED
ALL HOST CPU RUNTIME KERNEL TESTS PASSED
```

## What the next device build must show

1. `gpu_int_vector_4096_ops` (and `65 536 / 262 144 / 1 048 576` in the Standard preset) `VERIFIED`
   with matching output, at a throughput no longer dominated by one-workgroup-per-element dispatch.
2. `gpu_supported_vector_cap` = `1048576 ints` if the safety cap is reached, or the largest size the
   device accepted, with an explicit reason for anything below it.
3. `ai_answer_language_bangla` `VERIFIED` with `quality_ok=true` — this is the evidence `QUAL-01`
   has been missing since `0.5.1-m4`.
4. No `FAILED` GPU row without a logged reason.

## Still open after this increment

- `GPU-03` (persistent pipeline / buffer pool, GPU timestamp queries) — the per-dispatch latency is
  still host-round-trip bound.
- FP16/FP32/INT8 and GEMM kernels need a bundled `shaderc` toolchain; they stay `UNSUPPORTED` with a
  reason rather than being faked.
- `GPU-04` (`ggml-vulkan` offload) stays behind the crash latch and opt-in.
