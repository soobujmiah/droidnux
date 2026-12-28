# DroidNux Extraterrestrial UI/UX Transformation

- **Status:** X0 audit and X1 architecture complete; X2 prototype complete; owner-selected **`x3_x7_owner`** authorizes incremental X3–X7 work. X3 assistant, X4 subsystems and X5 interaction/motion source slices are **IN_PROGRESS**; X6 verification is **IN_PROGRESS**; X7 final acceptance is **PENDING**.
- **Date:** 2026-12-27 (UTC)
- **Branch / PR:** `arena/17035b9a-droidnux` / PR #44 (open).
- **Evidence anchors:** Xeno source CI passed at `4e6a76b` (push `52352706117`, PR `52352712058`); historical source CI at `941ca8e`; documentation head `a0e7ae8`. The source CI result does not qualify emulator/physical-device behavior or X7 acceptance.
- **Scope:** application-wide extraterrestrial assistant-workstation UI/UX, implemented incrementally with real `MainUiState` while preserving existing business logic, routes, state ownership, persistence, permissions, AI/provider integrations, terminal lifecycle, callbacks, accessibility and security controls. Voice, tool, sensor and telemetry state must never be fabricated.
- **Evidence boundary:** the HTML prototype is a design artifact; Compose source and tests are separate implementation evidence. Neither is an Android device screenshot, emulator/physical-device result, performance qualification or X7 owner acceptance.

> **বাংলা সারাংশ:** মালিকের নির্বাচিত `x3_x7_owner` সুযোগ অনুযায়ী X3–X6-এর বাস্তব Android source incrementগুলো রাখা হচ্ছে। target শুধু dark theme বা রঙ নয়; organic-mechanical, bioluminescent, holographic assistant workstation গড়ে তোলা। live routes, state, callbacks, accessibility এবং security সংরক্ষিত থাকবে; voice, tool, sensor বা telemetry state fabricated হবে না। source CI `4e6a76b` passed; owner device evidence-এর পর X7 acceptance হবে।

## 1. X0 — Existing Design Audit

### 1.1 Audit method and scope

The audit covered the PR #44 change series, application shell and navigation, every major screen entry point, shared UI components, `MainUiState` and relevant core model contracts, the core-module map, existing Compose/Robolectric tests, design documentation and the canonical feature catalog. Business logic was inspected at integration boundaries; no runtime or physical-device test was performed for this design audit.

Relevant existing anchors:

- `app/src/main/kotlin/io/droidnux/app/ui/DroidNuxApp.kt`
- `app/src/main/kotlin/io/droidnux/app/ui/DroidNuxViewModel.kt`
- `app/src/main/kotlin/io/droidnux/app/ui/navigation/DroidNuxDestination.kt`
- `app/src/main/kotlin/io/droidnux/app/ui/theme/`
- `app/src/main/kotlin/io/droidnux/app/ui/components/`
- `app/src/main/kotlin/io/droidnux/app/ui/screens/`
- `app/src/test/kotlin/io/droidnux/app/`
- `docs/architecture/DROIDNUX_DESIGN_SYSTEM.md`
- `docs/architecture/ASSISTANT_EXPERIENCE.md`
- `docs/FEATURE_CATALOG.md`

### 1.2 What PR #44 already implements and must be preserved

| Existing capability | Evidence in source | Preservation decision |
|---|---|---|
| Central graphite/teal tokens, light/dark schemes, typography and shapes | `DroidNuxDesignTokens.kt`, `Theme.kt` | Extend through a new extraterrestrial token layer; do not discard the existing theme contract. |
| Responsive two-column, trailing-row and wrapping-action primitives | `ResponsiveComponents.kt` | Retain and compose with the new spatial layouts; large-font stacking remains mandatory. |
| Shared cards, badges, banners, headers and snapshot presentation | `CommonComponents.kt`, `SubsystemHeader.kt`, `SystemSnapshotCard.kt` | Keep as compatibility surfaces while introducing original extraterrestrial surfaces; migrate screens incrementally. |
| Real-state assistant resolver | `AssistantPresentation.kt` | Keep `MainUiState` as the single state owner and `resolveAssistantPresentation` as the policy boundary. |
| Assistant state vocabulary | `AssistantVisualState` contains all 11 requested states | Retain the vocabulary, but voice/tool states remain unavailable until real pipelines exist. |
| Reduced-motion and TalkBack regression coverage | `AssistantCoreAccessibilityTest.kt`, `ResponsiveComponentsTest.kt` | Preserve existing test tags/semantics where possible and add new prototype/production coverage separately. |
| Navigation routes and adaptive rail/bottom navigation | `DroidNuxDestination.kt`, `DroidNuxApp.kt` | Routes and callbacks remain unchanged; visual shell can evolve without changing destination identity. |
| EN/BN resource catalog | Historical audit baseline: 523 strings per locale; current Xeno resources: 537 with key-set and placeholder-multiset parity | Parity is necessary but not sufficient; hard-coded screen text must also be audited and localized. |
| Existing CI evidence | Historical PR #44 runs passed at `941ca8e`; Xeno source push/PR runs passed at `4e6a76b` | Source CI does not qualify emulator/physical-device behavior or X7 acceptance; device evidence remains pending. |

### 1.3 Incomplete or generic patterns requiring architectural redesign

This gap report records the **pre-X3 audit baseline**. Subsequent incremental X3–X6 source work is tracked in section 3; it does not retroactively make this audit a device-verification report.

1. **Home is still a card-led page.** `HomeScreen.kt` composes a hero, quick-action cards, snapshot card, storage card and task card in a `LazyColumn`. It does not yet provide a dominant spatial assistant presence, an active-operation constellation or a coherent hardware/runtime environment.
2. **The assistant is still a circular orbital icon.** `AssistantCore.kt` clips a Canvas to `CircleShape` and draws arcs/ticks around a central node. It has real-state gating and reduced-motion handling, but not the requested volumetric, organic, multi-system spatial entity.
3. **The visual grammar is not yet sufficiently original.** Shared rounded cards, Material top/bottom navigation and conventional icon tiles remain dominant. A new identity must go beyond obsidian backgrounds, cyan borders and glow.
4. **Motion is localized rather than architectural.** Motion durations exist in tokens and one assistant infinite transition exists, but there is no centralized state-driven motion director for screen transitions, expansion/collapse, spatial feedback and subsystem transitions.
5. **Subsystem screens are functionally rich but visually conventional.** AI, Runtime, Capabilities, Diagnostics, Settings, Workspace and About primarily use lists, key-value rows and rounded cards. Terminal has valuable gesture/IME functionality that must be preserved inside a new execution-environment presentation.
6. **Telemetry is honest but not yet spatially composed.** Existing snapshots use captured model/hardware/RAM/thermal values and explicit unavailable states. The redesign must not invent utilization, token rate, temperature, NPU activity or other measurements.
7. **Localization needs a content audit, not just XML parity.** Examples include hard-coded English labels in About, AI, Settings, Terminal and Workspace. The new design must route user-facing text through EN/BN resources and retain platform font fallback for Bengali.
8. **Voice and sound remain design-only.** No microphone, STT/TTS, wake-word, audio playback or sound engine is implemented. The new visual work must not add those permissions or simulate those states.
9. **No device evidence exists for this transformation.** CI, Robolectric and an HTML design prototype are separate evidence classes; compact/large-font/light/dark/reduced-motion device evidence remains pending.

### 1.4 Screen-by-screen design gap report

| Area | Current implementation | Required architectural redesign | Must remain intact |
|---|---|---|---|
| Application shell | Material `Scaffold`, `TopAppBar`, bottom navigation and 600 dp navigation rail | Introduce an original spatial navigation spine while retaining adaptive behavior, routes, back stack, insets and IME handling | All destination routes, callbacks, test tags where practical, large-screen behavior |
| Command Center / Home | Hero + quick-action cards + snapshot + storage/task cards | Dominant assistant organism, current-operation ribbon, capability/runtime constellation, radial storage/memory visualization, contextual quick zones and expandable provenance regions | Existing `MainUiState` values, notices, onboarding, integrity actions and navigation callbacks |
| AI Assistant | Large functional screen with chat, sessions, model store, provider settings and composer | Immersive conversation environment, advanced message hierarchy, responsive composer, distinct real streaming states, elegant session management and provider/model controls | Chat behavior, streaming/cancellation, sessions, model/provider integrations, privacy and confirmation flows |
| Compute & Hardware | Runtime and Capabilities key-value/card lists | Visual hardware architecture, backend/evidence states, capability constellation, benchmark/thermal presentation and explicit unsupported states | Capability probes, backend selection, benchmarks, fallback and honest graphics-vs-compute semantics |
| Linux & Terminal | Functional multi-session PTY UI with tabs, keyboard, gestures, zoom and environment inspector | Execution-chamber presentation and session/state visualization without sacrificing terminal usability | PTY lifecycle, ANSI buffer, input/IME behavior, keyboard shortcuts, resize, signals and session controls |
| Workspace | Storage summary, class filters, file rows, SAF grants and integrity controls | Spatial file exploration where practical, file-type/integrity visualization and storage visualization | Android SAF boundaries, app-private storage, protected paths, import/revoke/delete behavior |
| Diagnostics | Reports, checklists, logs and export controls in cards | Technical monitoring/evidence interface with health/failure hierarchy and structured report presentation | Redaction, export/share/save behavior and audit semantics |
| Settings & Security | Appearance, language, quotas, offline/network, self-test and permission-related controls | Intelligent configuration hierarchy, privacy/offline visualization and accessible appearance controls | Persistence, permission flows, offline-first policy and existing callbacks |
| Capabilities | Domain-filtered capability cards and audit events | Distinct hardware/software capability representations with evidence tiers and unavailable states | Capability discovery, permission rationale and audit behavior; no fictional NPU/DSP/ISP/GPU support |
| About | Build/SDK provenance and invariant cards | Compact technical provenance view within the same ecosystem | Build metadata and invariant disclosures |

## 2. X1 — Design Architecture

### 2.1 Naming and milestone isolation

The repository already contains historical execution/terminal **M2/M3** documents. This visual transformation therefore uses a separate **X0–X7 design track** so those historical execution milestones are not confused with the new UI work:

- **X0:** existing design audit.
- **X1:** visual, component, motion and rendering architecture.
- **X2:** high-fidelity Command Center prototype.
- **X3:** assistant experience implementation.
- **X4:** application-wide subsystem transformation.
- **X5:** interaction and motion implementation.
- **X6:** verification and visual evidence.
- **X7:** final acceptance.

### 2.2 Original visual grammar

The proposed identity is **DroidNux Xeno Workstation**: an organic-mechanical intelligence interface, not a movie HUD copy and not a generic cyberpunk dashboard.

- **Environment:** deep obsidian and graphite with dark metallic depth.
- **Energy:** spectral teal/cyan, restrained ultraviolet and selective ion-green.
- **Material:** layered translucent holographic surfaces, fine instrumentation traces and asymmetric clipped/organic geometry.
- **Assistant:** a volumetric-looking, layered energy organism with nested asymmetric paths, multiple orbital systems and reactive particles. It is not a simple rotating circle.
- **Information:** spatial constellations, radial indicators and expandable regions rather than ordinary rectangular card grids.
- **Restraint:** glow is selective and state-bearing; no continuous decorative background animation or expensive idle rendering.
- **Light mode:** mineral/porcelain surfaces with dark spectral accents, preserving contrast and the same spatial grammar rather than merely inverting colors.

### 2.3 Central token contract

The existing `DroidNuxDesignTokens` remains the compatibility source. The proposed extension below is now partially centralized in the X3 source slice; source compilation/CI passed at `4e6a76b`, and device/layout verification remains pending.

| Token role | Dark proposal | Light proposal | Purpose |
|---|---|---|---|
| Obsidian / background | `#05070B` | `#F3F6F4` | Primary environment |
| Graphite / primary surface | `#0B1118` | `#E7EEEB` | Layered workstation surface |
| Metallic / raised surface | `#131B26` | `#FFFFFF` | Holographic/control surfaces |
| Spectral teal | `#63F5D2` | `#08745F` | Primary intelligence/ready energy |
| Ion cyan | `#72D9FF` | `#147A96` | Information and secondary energy |
| Ultraviolet | `#A78BFA` | `#6545B5` | Controlled spatial/highlight accent |
| Ion green | `#B6F36A` | `#4E7500` | Selective energy/success accent |
| Ivory ink | `#EAF4F2` | `#10252A` | Primary text |
| Muted ink | `#91A4B2` | `#4C6263` | Secondary text |
| Amber | `#F2C14E` | `#8A5A00` | Confirmation/attention only |
| Danger | `#FF8A80` | `#B3261E` | Error/failure only |

Token groups centralized in the incremental Xeno source:

- **Spacing:** 4 / 8 / 12 / 16 / 24 / 32 dp, with compact and expanded spatial variants.
- **Geometry:** asymmetric aperture, clipped-corner and organic radii; pills only for genuinely compact status controls.
- **Depth/material:** translucent surface alpha, 1 dp technical traces, controlled glow and optional parallax layers; no heavy shadows as the primary depth cue.
- **Typography:** platform sans for prose, monospace for technical values, explicit technical-label and numeric styles; Bengali uses platform fallback and system font scale.
- **Motion:** fast 120 ms, standard 180 ms, emphasized 280 ms, emphasized-long 420 ms; active entity motion is state-driven and bounded.
- **Interaction feedback:** press/expand/selected states, optional haptics only where justified, and no input blocking during animation.

### 2.4 Component architecture

| Proposed component | Responsibility | Compatibility rule |
|---|---|---|
| `XenoSurface` | Organic/clipped holographic surface with semantic elevation | Can wrap existing content during migration; does not replace callbacks or state. |
| `XenoAssistantEntity` | Canvas-based layered organism, multiple orbital systems, particles and state-specific geometry | Receives `AssistantPresentation`; never creates voice/tool/generation state. |
| `CommandCenterSpatialLayout` | Dominant assistant, operation ribbon, capability/runtime constellation, storage and contextual actions | Reads only existing `MainUiState` values and existing navigation callbacks. |
| `TelemetryConstellation` | Real capability/backend/storage/memory visualization with unavailable states | Graphics, compute, NPU and qualification remain separate. |
| `SubsystemConstellation` | Shared spatial header/content grammar for subsystem screens | Existing screens can migrate one region at a time. |
| `MotionDirector` | Central state-driven transition and animation policy | No idle infinite animation; reduced-motion policy is centralized. |
| `AccessibilityMotionPolicy` | Animator duration scale observation and static fallback | Existing reduced-motion behavior remains covered. |
| `LocalizedUiText` / resources | EN/BN labels, content descriptions and technical values | No hard-coded user-facing English in new screens. |

### 2.5 Living assistant state contract

Every visual state must have a real application source. The current resolver already prevents voice/tool states from being fabricated; the new entity must preserve that rule.

| State | Real source / availability | Visual and interaction treatment |
|---|---|---|
| `IDLE` | Resolved from assistant/model readiness | Static asymmetric organism; calm spectral energy; no orbital animation. |
| `LISTENING` | **Design only — no microphone pipeline** | Never resolve or animate without real capture state. |
| `TRANSCRIBING` | **Design only — no STT pipeline** | Never resolve or animate without real transcription state. |
| `PROCESSING` | Real model loading or provider model-list fetch | Bounded active orbital/pulse system plus explicit text. |
| `GENERATING` | Real local/remote generation flag | Active energy system and existing Stop action; text remains authoritative. |
| `SPEAKING` | **Design only — no TTS/playback pipeline** | Never resolve or animate without real speech state. |
| `TOOL_EXECUTING` | **Design only — no unified tool state** | Never resolve or animate without real tool lifecycle state. |
| `AWAITING_CONFIRMATION` | Existing `pendingModelSwitchId` | Static confirmation geometry, amber/violet treatment and explicit text. |
| `PAUSED` | Existing `agentsPaused` | Static muted organism; no fake resume action. |
| `OFFLINE` | Existing `settings.offlineMode` | Static ice/cyan organism with offline explanation. |
| `ERROR` | Existing assistant/chat quality error | Static error geometry and textual detail; global unrelated banners are not mislabeled. |

### 2.6 Command Center information architecture and data provenance

The prototype uses an **assistant-first spatial hierarchy**, not a rearranged card grid:

1. Dominant assistant organism and real state/detail.
2. Current-operation ribbon: task, generation/loading, terminal process state and alerts only when present.
3. Local AI model/backend status from `loadedLlamaModelName`, `loadedBackendIsGpu`, `gpuOffloadState` and runtime fields.
4. CPU/GPU/NPU capability and evidence constellation from `hardwareSnapshot`, `capabilities` and `capabilitySummaries`.
5. Runtime/execution environment from `terminalSessions`, `executionEngines` and `installedRootfs`.
6. Storage/memory from `workspaceSnapshot`, `registeredModels`, quota fields and `deviceProfile`; radial values require real fractions and units.
7. Important alerts from existing status/error/integrity/self-test state.
8. Context-aware quick actions using existing navigation callbacks only.

No value may be animated as live merely because a visual indicator exists. Missing values remain `NOT SAMPLED`, `UNAVAILABLE` or `NOT LOADED` with explanatory text.

### 2.7 Rendering, motion and performance evaluation

**Selected approach for X2/X3:** native Compose layout + Canvas 2D + existing Compose animation APIs. No new rendering dependency, shader, 3D engine or native graphics library is justified by the prototype alone.

| Option | Decision | Reason |
|---|---|---|
| Compose Canvas 2D | **Selected** | Original organic geometry, bounded drawing and no new dependency; sufficient for the prototype. |
| Compose animation APIs | **Selected with policy** | State-driven transitions and bounded active motion; animator duration scale must be respected. |
| Custom shaders | **Defer** | Requires separate correctness, GPU compatibility, thermal and maintenance evidence. |
| Optional 3D rendering | **Defer / not justified now** | APK size, memory, API compatibility and thermal cost are unjustified without a measured need. |
| Heavy blur/glow layers | **Avoid in idle paths** | Can create unnecessary GPU/thermal cost; use restrained translucent geometry and text equivalents. |

Performance requirements for later verification on the reference Redmi Turbo 4 Pro / Snapdragon 8s Gen 4 / Adreno 825 / Android 16 / 12 GB RAM:

- idle assistant and background are static; no perpetual particle or orbital invalidation;
- active animation only while a real processing/generating state exists;
- bounded particle count and simple Canvas draw operations;
- no input blocking, no animation-only information and no microphone/background service added for visuals;
- compact/large-screen and large-font layouts remain usable;
- actual FPS, thermal, memory and GPU behavior must be measured before claiming acceptable performance.

### 2.8 Accessibility, localization and security constraints

- TalkBack labels and state text are independent of color, motion and Canvas pixels.
- Large fonts stack actions/content; touch targets remain at least Material-recommended sizes where practical.
- Reduced motion produces a static but informative entity and static transitions.
- Light and dark modes require contrast review; semantic status always includes text.
- English and Bengali resources must be maintained together, including content descriptions and hard-coded legacy labels.
- Offline-first operation, explicit network opt-in, SAF boundaries, credential protection, least privilege and existing permission behavior are unchanged.
- No new permissions, background services, hidden telemetry, root requirement or broad storage access is part of this visual track.
- Voice, wake-word, STT/TTS and sound remain separate implementation slices with their own verification.

## 3. X0–X7 Implementation Roadmap

| Track | Deliverable | Status | Exit gate |
|---|---|---|---|
| X0 Audit | PR #44/source audit, screen gap report, rendering constraints | **COMPLETE — design audit only** | This document reviewed; no runtime claim. |
| X1 Architecture | Token contract, component architecture, state/motion/rendering policy | **COMPLETE — proposed architecture** | Owner review of visual grammar and technical boundaries. |
| X2 Prototype | Interactive high-fidelity Command Center prototype | **COMPLETE — design artifact** | Owner-selected `x3_x7_owner` authorizes incremental implementation; the [HTML prototype](../design/extraterrestrial-command-center-prototype.html) has no live app wiring. |
| X3 Assistant Experience | Compose spatial entity, real-state motion and assistant integration | **IN_PROGRESS — source slice present** | Source Compose/Robolectric tests passed at `4e6a76b`; EN/BN semantics, reduced-motion and owner device review remain pending. |
| X4 Subsystem Transformation | Home, AI, Runtime/Capabilities, Terminal, Workspace, Diagnostics, Settings/About | **IN_PROGRESS — incremental source integrations present** | Source regression/screen tests passed at `4e6a76b`; coherent visual/device review remains pending; existing behavior/routes preserved by constraint. |
| X5 Interaction & Motion | Spatial transitions, expansion/collapse, meaningful gestures and optional feedback | **IN_PROGRESS — source policy present** | Source reduced-motion/interaction tests passed at `4e6a76b`; no decorative continuous rendering or input blocking; device gesture/performance checks pending. |
| X6 Verification | Static checks, builds, unit/Compose/instrumentation/lint/APK and visual captures | **IN_PROGRESS** | Static/hygiene and source CI passed at `4e6a76b`; compact/normal phone, large-font, light/dark, reduced-motion and reference-device evidence pending. |
| X7 Final Acceptance | Owner review and final qualification | **PENDING / NOT_STARTED** | All acceptance criteria require actual named-device evidence; source CI at `4e6a76b` is not device acceptance. |

## 4. Acceptance Criteria and Evidence Status

| Criterion | Current status |
|---|---|
| Recognizable original alien-tech identity | **X2 prototype and X3–X6 source direction present — final app/device review pending** |
| No generic Material dashboard appearance | **Incremental conversion present; full visual review pending** |
| Immersive sophisticated Command Center | **X2 prototype and production source integration present; source CI passed at `4e6a76b`, device evidence pending** |
| Distinctive meaningful assistant presence | **Compose spatial entity and real-state resolver present; source CI passed at `4e6a76b`, device evidence pending** |
| Useful integrated animation | **State-driven source policy and source tests present; reduced-motion/device checks pending** |
| Coherent design across major subsystems | **Incremental integrations present; complete visual review pending** |
| Functional rather than decorative interactions | **Existing callbacks preserved and pointer consumption removed; source tests passed, gesture/device verification pending** |
| Existing functionality preserved | **Required source constraint; source regression CI passed at `4e6a76b`, device verification pending** |
| Reference-hardware performance | **NOT_MEASURED** |
| Accessibility, localization, privacy and offline-first | **Constraints and source tests present; full device verification pending** |
| Evidence-supported claims | **Static checks and source CI at `4e6a76b` passed; device verification and X7 acceptance pending** |

## 5. Prototype Use and Review Boundary

Open [`docs/design/extraterrestrial-command-center-prototype.html`](../design/extraterrestrial-command-center-prototype.html) in a browser. It is self-contained and supports dark/light presentation, reduced motion, EN/BN prototype labels, compact/expanded responsive layouts and expandable provenance regions.

The prototype intentionally shows **no live telemetry**: measurements are `NOT SAMPLED`, operations are `NONE`, and model/runtime values are not connected to Android state. Its purpose remains a visual reference for the owner-authorized X3/X4 implementation; it is not a screenshot, an Android emulator capture, a physical-device test or proof of performance.

The owner-selected `x3_x7_owner` scope authorizes incremental implementation. X7 remains gated on actual named-device evidence; source CI at `4e6a76b` is complete but is not device acceptance. PR #44 stays open and existing work is not discarded.

### X2 static and interaction checks (2026-12-27)

The following checks were executed against the design artifact; they are **not** Android compilation, visual device capture, accessibility qualification or performance evidence:

- Python `HTMLParser` parse passed; SVG path-data character validation passed; no placeholder coordinates or markup-bearing localization attributes remain.
- EN/BN validation passed for **88 text bindings** and **9 accessibility-label bindings**, with paired keys and text-only localization updates.
- `node --check` passed for the inline JavaScript.
- A temporary JSDOM harness outside the repository passed interaction smoke checks for English/Bengali switching, ARIA labels, light/dark theme, compact layout, design-only assistant actions and OS reduced-motion changes. No browser engine, Android emulator or physical device was available for a visual render.
- `git diff --check` and `scripts/verify_repo_hygiene.sh` passed. These checks do not change the source CI evidence anchors above or provide device acceptance.

The prototype remains a self-contained design artifact. It does not read Android state, execute terminal/workspace operations, request permissions, or claim live telemetry.
