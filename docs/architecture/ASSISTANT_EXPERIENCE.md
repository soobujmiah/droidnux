# DroidNux Assistant, Navigation, Voice & Sound Experience

- **Status:** design contract complete; incremental Xeno X3–X6 source integration is **IN_PROGRESS** under owner-selected `x3_x7_owner`. Historical CI at `941ca8e` does not qualify the final head; final-head CI and emulator/physical-device accessibility/visual acceptance remain pending. X7 owner acceptance is **PENDING**; voice/audio and invented tool/sensor/telemetry states remain `NOT_STARTED`. Graphics labels do not claim inferred Vulkan compute capability.
- **Date:** 2026-12-27 (UTC)
- **Authoritative companions:** [DroidNux Design System](DROIDNUX_DESIGN_SYSTEM.md), [Product Blueprint](../PRODUCT_BLUEPRINT.md).
- **Owner-authorized Xeno overlay:** [Extraterrestrial UI/UX](EXTRATERRESTRIAL_UI_UX.md) records the X0–X7 track and X2 prototype. The real-state resolver remains the policy boundary; `x3_x7_owner` authorizes incremental X3–X6 implementation, while X7 still requires final-head CI and named-device acceptance.

## 1. Product information architecture

The existing routes are preserved so current workflows and saved state are not destroyed. Labels and visual hierarchy are task-oriented; no unimplemented subsystem is added as a fake tab.

| Product area | Existing destination(s) | Purpose and progressive disclosure |
|---|---|---|
| Command Center | `home` | Real assistant state, current activity, device/storage summary and quick actions. |
| AI Assistant | `ai` | Text conversation, local/remote model selection, chat history, cancellation and provider/model settings. |
| Compute & Hardware | `runtime`, `capabilities` | Real capability probes, backend selection, verification and benchmark evidence. |
| Linux & Terminal | `terminal` | App-owned Bionic PTY sessions and explicit execution-environment status; not a claim of a full Linux distribution. |
| Workspace | `workspace` | App-private files, user-authorized SAF imports and integrity controls. |
| Developer & Diagnostics | `diagnostics` | Redacted logs, reports, checklists and explicit export/share actions. |
| Settings & Security | `settings`, `about` | Appearance, language, privacy, offline/network policy, self-test and provenance. |

Agents, automation, hosting, packages, NPU/DSP/ISP and other capabilities remain in their existing honest capability/status surfaces until their own implementation milestones. They are not presented as working navigation destinations.

### Navigation behavior

- Compact screens use bottom navigation; the existing 600 dp large-screen breakpoint uses a navigation rail.
- `home` is the Command Center; `ai` is the Assistant; `workspace` is the file workspace.
- Nested runtime/capability/diagnostics/about screens retain back navigation and return to the appropriate top-level section.
- Navigation does not automatically start a process, request a permission, enable networking or perform a destructive action.
- EN/BN labels and content descriptions are maintained together.

## 2. Command Center

The Command Center is a task surface, not a decorative dashboard:

1. **Assistant presence:** layered Xeno entity with an accessible real state and a direct link to text chat; idle and reduced-motion presentations remain static.
2. **Current activity:** generation/model loading/confirmation/pause/offline state only when the corresponding UI state exists.
3. **System snapshot:** shell state, loaded model/backend, captured graphics label, RAM/thermal snapshot, power-save/low-memory signals and quick hardware access from existing `MainUiState` values. Checking/unavailable labels are explicit, captured graphics names do not establish Vulkan compute capability, and there is no inferred compute capability.
4. **Quick actions:** Terminal, Assistant, Workspace and Self-Test. Each action retains its existing authorization and lifecycle behavior.
5. **Notices:** inline dismissible status cards; no floating ticker or unexpected overlay.

No CPU utilization, GPU workload, token rate, sensor value or animation is invented. If a value is not sampled, it is labelled unavailable/stale rather than animated as live telemetry. Storage rings/progress bars, when used, represent the actual quota calculation and include units.

## 3. Assistant state model

The complete contract includes the following states. The source resolver emits only states backed by existing application state; voice-only states are not inferred from a button or animation.

| State | Visual treatment | Actual source / availability in this slice |
|---|---|---|
| `IDLE` | static core, calm teal | implemented from assistant/model readiness; no operation is implied |
| `LISTENING` | static/orbit design variant with microphone state text | **design only** — no microphone capture or voice pipeline |
| `TRANSCRIBING` | design variant with transcription text | **design only** — no STT engine |
| `PROCESSING` | restrained orbital motion | implemented for real model loading or provider model-list fetch |
| `GENERATING` | orbital motion plus Stop action | implemented from the existing local/remote generation flag |
| `SPEAKING` | design variant with speech text | **design only** — no TTS/playback pipeline |
| `TOOL_EXECUTING` | design variant with tool status | **design only** — no unified assistant tool-execution state is exposed by this slice |
| `AWAITING_CONFIRMATION` | amber core and explicit confirmation text | implemented for the existing pending model-switch confirmation |
| `PAUSED` | static muted core | implemented from the existing agent pause flag; text chat remains available unless separately stopped |
| `OFFLINE` | static ice/cyan core with offline explanation | implemented for explicit Offline Mode; local readiness is stated separately |
| `ERROR` | error-colored core and textual detail | implemented from the latest assistant message quality/error state; global unrelated banners are not mislabeled as assistant errors |

The core never shows a fake processing animation while idle. It never shows `LISTENING`, `TRANSCRIBING` or `SPEAKING` without a real voice operation. Motion and color are supplementary; the state name and detail are always available as text.

## 4. Conversational interface

The existing AI screen remains the complete text interface:

- text input and streaming local/remote responses;
- conversation history and multiple chat sessions;
- model/provider selection and configuration;
- cancellation, retry/fallback behavior already implemented by the runtime;
- offline/online consent and privacy explanations;
- visible text even when a future voice feature speaks an answer.

The Xeno assistant presence is a state layer around that interface, not a replacement for the composer, transcript or existing safety controls. Model switching confirmation remains explicit; no voice command can bypass it.

## 5. Voice interaction contract (design only)

### Modes and permissions

The future voice design supports capability-aware push-to-talk, tap-to-listen, explicitly active continuous conversation, optional wake-word only after a separate technical/security review, and text fallback. The microphone must never activate silently. No `RECORD_AUDIO` permission is added by this design slice.

A future implementation must provide:

1. audio capture with Android lifecycle and permission handling;
2. speech-to-text, including Bengali/English support where actually available;
3. language detection where supported;
4. typed intent routing and unknown-command clarification;
5. response generation using the existing local/remote policy;
6. text-to-speech and cancellable audio playback where supported;
7. explicit text fallback and visible state for every operation.

Offline and external-service paths must be labelled separately. Background wake-word is not claimed unless Android lifecycle, permissions, service requirements, battery impact and device tests prove it.

### Typed command registry and safety

Potential commands include navigation, device status, hardware information, authorized benchmarks, model availability/selection, terminal/workspace access, diagnostic summaries, error explanation, supported settings and cancellation. Commands must be understandable in Bengali and English where the selected pipeline supports them.

High-impact actions require the existing risk/authorization flow: recognize intent → explain operation and impact → present confirmation → execute only after authorization → report result. A spoken confirmation is not sufficient when the existing security model requires a stronger interaction. Unknown commands clarify instead of assuming an unsafe action.

## 6. Sound design contract (design only)

The future original sound vocabulary is intentionally small:

| Event | Direction |
|---|---|
| Assistant activated | soft synthetic initialization tone |
| Listening started | short, clear acknowledgement |
| Processing | optional subtle ambient pulse; never continuous beeping |
| Response received | gentle confirmation tone |
| Navigation | minimal transition cue |
| Task completed | distinct completion cue |
| Warning / error / permission required | controlled, unmistakable but non-intrusive cue |
| Assistant speaking | no competing UI sounds |

Requirements: short sounds, master sound toggle, separate voice/UI volume, Android audio focus, silent-mode/device-volume respect, appropriate haptics only, and visual/text equivalents for every essential cue. No copyrighted movie sound effects or continuous background audio.

**Implementation status:** no audio capture, playback, STT/TTS, wake-word or UI sound engine is implemented in this design slice. `AI-07`, `DSP-01..03` remain `NOT_STARTED`.

## 7. Subsystem design review matrix

Every existing subsystem must eventually receive the same attention: purpose, current implementation, runtime capability, actions, state model, empty/loading/success/failure/unavailable states, permissions, security constraints, tests and documentation link.

| Subsystem | Current design treatment | Remaining acceptance work |
|---|---|---|
| CPU/GPU/NPU/DSP/ISP/Sensors | shared cards, badges and honest capability values through Runtime/Capabilities | per-subsystem device states, missing-sensor and large-font review |
| AI models/inference/providers/chat | shared surfaces plus assistant core; existing model/chat workflows preserved | visual device review, empty/error/unavailable states and accessibility checks |
| Linux/Bionic/Terminal | existing terminal behavior and key controls retained | terminal-specific contrast, font scaling and device review |
| Workspace | shared cards/banners and existing SAF/integrity controls | empty/error states, large-font and SAF device review |
| Agents/automation/hosting/packages | not presented as implemented; capability/status surfaces remain honest | separate implementation and security milestones |
| Diagnostics/developer tools | shared surfaces and explicit export/privacy actions | redacted content and device export review |
| Settings/security | shared tokens and existing controls | EN/BN, large-font and permission-flow review |

## 8. Verification boundary

Source integration is not device qualification. Current static EN/BN checks pass with **537 keys per locale**; historical CI at `941ca8e` does not qualify the Xeno head. Required evidence includes final-head push/PR unit/Robolectric tests for state resolution, Compose navigation/render tests, EN/BN parity, lint/APK/CPU/GPU CI, and physical-device/emulator checks for responsive layout, gestures, large fonts, reduced motion, TalkBack and performance. X7 acceptance follows that evidence. Voice, sound, tool, sensor and invented telemetry states remain unimplemented until their own authorized slices and acceptance tests exist.
