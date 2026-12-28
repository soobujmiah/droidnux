# DroidNux Design System

- **Status:** `IN_PROGRESS` — PR #44 contains the original M2 source and incremental Xeno X3–X6 slices under owner-selected `x3_x7_owner`; source Gradle/Compose/lint/APK/GPU CI passed at `4e6a76b`, while emulator/physical-device acceptance remains pending.
- **Date:** 2026-12-27 (UTC)
- **Baseline:** `c935c5f2b402f1fe46f67473d5d971c4495f647f` (PR #43 merged), version `0.6.12-m5`, `versionCode = 31`.
- **Branch:** `arena/17035b9a-droidnux`.
- **Scope:** original visual identity, shared tokens, reusable components, motion/accessibility rules, and the visual foundation for the Command Center and assistant, plus incremental Xeno X3–X6 source integrations. This is the transformation M2 label, not the legacy execution/terminal M2 milestone.
- **Owner-authorized Xeno overlay:** [Extraterrestrial UI/UX](EXTRATERRESTRIAL_UI_UX.md) records the X0–X7 track and X2 prototype. The owner-selected `x3_x7_owner` scope authorizes incremental implementation using real `MainUiState`; X7 remains pending named-device acceptance; source CI at `4e6a76b` is not device qualification.

## 1. Design intent

DroidNux is an **intelligent onboard system**, not a generic dark Android dashboard. The visual language is original and combines:

- deep graphite surfaces and calm ivory/teal typography;
- restrained cyan/ice-blue technical accents;
- layered, translucent panels with fine borders;
- a layered organic-mechanical **Xeno assistant entity** with nested paths, orbital systems and restrained state-driven motion; idle and reduced-motion renderings remain static;
- precise instrumentation labels and readable numeric values.

The references in the owner specification are interaction principles only. No movie interface, logo, character, asset, screen composition or signature sound is copied. The interface must remain usable in light mode, with large fonts, on compact phones, landscape and large-screen Android devices.

## 2. Non-negotiable product constraints

The visual work does not change security or permission behavior:

- offline-first operation and explicit network opt-in remain intact;
- no hidden telemetry, analytics, credentials in logs/exports/backups, automatic permission escalation, root requirement, broad storage access, reboot/reset or destructive action;
- SAF remains the boundary for user-authorized external documents;
- Android sandbox boundaries and existing backup/credential controls remain intact;
- unavailable hardware, voice, agent and runtime capabilities remain honestly unavailable;
- no animation or sound may imply an operation that is not running.

## 3. Central tokens

The source of truth for implementation is `app/src/main/kotlin/io/droidnux/app/ui/theme/DroidNuxDesignTokens.kt`.

### Color

| Token role | Dark value | Light value | Use |
|---|---|---|---|
| Graphite 950 | `#070B0D` | — | application background |
| Graphite 900 | `#0B1114` | — | primary surface |
| Graphite 850 | `#10191D` | — | raised surface |
| Graphite 800 | `#162328` | — | elevated surface |
| Graphite 700 | `#213239` | — | borders/high-emphasis surface |
| Ivory ink | `#E8F1EF` | `#102A2A` | primary text |
| Muted ink | `#9BB0B2` | `#4C6667` | secondary text |
| Teal primary | `#55E6C1` | `#08745F` | primary actions and ready state |
| Cyan secondary | `#79D7F2` | `#147A96` | information and secondary actions |
| Ice accent | `#B9E9F5` | `#0B5D73` | technical highlights |
| Amber tertiary | `#F2C14E` | `#8A5A00` | attention/warning |
| Danger | `#FF8A80` | `#B3261E` | error only |

Light surfaces use `#F4F8F7`, `#FFFFFF` and `#E7EFED`. Status colors are semantic, not decorative: success/ready, information, warning and error must remain distinguishable without color alone because every badge also has text.

### Shape, spacing and elevation

| Token | Value | Use |
|---|---:|---|
| Space XS / S / M / L / XL | 4 / 8 / 12 / 16 / 24 dp | layout rhythm |
| Space XXL | 32 dp | screen-level breathing room |
| Radius small / medium / large / extra-large | 8 / 14 / 20 / 28 dp | chips, panels, cards, hero surfaces |
| Pill radius | 999 dp | status badges only |
| Card border | 1 dp, low-alpha outline | quiet separation, not neon |
| Card elevation | 0–1 dp | avoid heavy shadows |
| Optional glow | low-alpha accent, never required | assistant activation only; never a substitute for state text |

### Typography

| Role | Style | Minimum intent |
|---|---|---|
| Display/headline | Sans, semi-bold/bold | 26–32 sp; screen titles remain readable |
| Title | Sans, semi-bold | 14–16 sp |
| Body | Sans, regular | 14–15 sp; 20–22 sp line height |
| Secondary body | Sans, regular | 13 sp; 18–19 sp line height |
| Technical label | Monospace, medium | 12 sp; never below 11 sp |
| Numeric telemetry | Monospace, medium | 13–16 sp with explicit units |

Bangla and English use the platform font fallback; no decorative font is downloaded or bundled. Text scaling and system font scale remain authoritative.

### Motion

| Token | Duration | Use |
|---|---:|---|
| Fast | 120 ms | press/state feedback |
| Standard | 180 ms | panel/content transitions |
| Emphasized | 280 ms | assistant state change |
| Emphasized long | 420 ms | optional core activation |

Motion must communicate causality. Idle cores are static. Orbital motion is limited to real `PROCESSING` or `GENERATING` operations and is disabled when Android animator duration scale is zero. There is no continuous decorative background animation, expensive 3D effect or input-blocking animation. Accessibility text is always present independently of motion.

### Sound architecture (design only)

No sound engine is implemented in this slice. The future sound contract is a small original vocabulary: soft initialization, listening acknowledgement, optional processing pulse, gentle response confirmation, minimal navigation cue, completion cue, controlled warning/error and permission-attention cue. It must respect silent mode, Android audio focus, separate master/UI/voice volume controls, and never compete with assistant speech. Every sound has a visual/text equivalent. **No microphone, wake-word, STT, TTS, audio playback or sound effect is enabled by this design work.** See [Assistant Experience](ASSISTANT_EXPERIENCE.md).

## 4. Reusable component contract

| Component | Responsibility | State requirements |
|---|---|---|
| `DroidNuxCard` | shared panel surface | padding, border, shape and elevation from tokens |
| `ActionTileCard` | task-oriented shortcut | title, real subtitle, icon, accessible click target |
| `StatusBadge` | textual status | semantic colors plus explicit label; never color alone |
| `InfoBanner` | notice/error/privacy explanation | dismiss/action only when supplied |
| `KeyValueRow` | measured metadata | units and unavailable values remain explicit |
| `AssistantCore` | real assistant state presence | accessible state label, real detail, optional cancel/open action |
| `CommandCenterHeader` | task-oriented home hero | assistant state plus actual offline/network/model context |
| `SubsystemHeader` | shared responsive subsystem title/subtitle/action/leading content | action wraps below the title on compact layouts; real callback semantics |
| `SystemSnapshotCard` | captured shell/model/graphics/RAM/thermal/device-signal summary | checking/unavailable values remain explicit; graphics names never imply Vulkan compute |

Screens may add feature-specific content, but must use these shared surfaces, typography, shapes and semantic colors rather than introducing unrelated component languages.

## 5. Responsive and accessibility acceptance

- Compact phone: one primary column, bottom navigation, no horizontal page overflow.
- Large screen/landscape: navigation rail at the existing 600 dp breakpoint; content remains readable and does not stretch into unusable lines.
- Large font scale: action labels may wrap; technical values retain units; touch targets remain at least the Material recommended size where practical.
- TalkBack: assistant core exposes its state and action descriptions; icons have content descriptions; statuses are text, not just color.
- Reduced motion: animator duration scale zero produces a static core and no orbital animation.
- Empty/loading/success/failure/unavailable states remain distinct. A capability is never replaced with fabricated live data.

## 6. Implementation map

| Area | Source |
|---|---|
| Tokens and Material theme | `app/src/main/kotlin/io/droidnux/app/ui/theme/DroidNuxDesignTokens.kt`, `Theme.kt` |
| Shared surfaces/badges/cards | `app/src/main/kotlin/io/droidnux/app/ui/components/CommonComponents.kt` |
| Assistant state model and visual core | `app/src/main/kotlin/io/droidnux/app/ui/assistant/AssistantPresentation.kt`, `app/src/main/kotlin/io/droidnux/app/ui/components/AssistantCore.kt`, `XenoAssistantEntity.kt` |
| Xeno motion and telemetry | `app/src/main/kotlin/io/droidnux/app/ui/theme/XenoMotion.kt`, `XenoMotionComponents.kt`, `XenoTelemetry.kt`, `XenoCommandBackdrop.kt` |
| Command Center | `app/src/main/kotlin/io/droidnux/app/ui/components/CommandCenterHeader.kt`, `SystemSnapshotCard.kt`, `app/src/main/kotlin/io/droidnux/app/ui/screens/HomeScreen.kt` |
| Shared subsystem headers | `app/src/main/kotlin/io/droidnux/app/ui/components/SubsystemHeader.kt`, About/Capabilities/Diagnostics/Runtime/Settings/Workspace screens |
| Application shell/navigation | `app/src/main/kotlin/io/droidnux/app/ui/DroidNuxApp.kt`, `navigation/DroidNuxDestination.kt` |
| Assistant conversation integration | `app/src/main/kotlin/io/droidnux/app/ui/screens/AiPlatformScreen.kt` |
| EN/BN strings | `app/src/main/res/values/strings.xml`, `values-bn/strings.xml` |

## 7. Verification and evidence boundary

This document records design/source evidence, not a device-verified redesign. **Historical** PR #44 source at `941ca8e` passed pull-request run `52325503804` (main job `161830836238`) and push run `52325492217` (main job `161830796323`; GPU job `161830796827`): app/core unit and Robolectric/Compose tests (**core 270/270; app 62/62**, including `AssistantCoreAccessibilityTest`), lint (**0 errors / 91 warnings**), instrumentation-test compilation, debug/release APK, 16 KiB alignment, provenance and GPU checks. That source had **523 keys per locale**. Current Xeno static checks pass with **537 keys per locale**, key-set parity and no placeholder multiset mismatches. Xeno source CI passed at `4e6a76b`: push run `52352706117` (main job `161924198355`, GPU job `161924198014`) and PR run `52352712058` (main job `161924217839`; GPU skipped for the pull-request event). Exact numeric test/lint counts and APK hashes were not readable because log/artifact downloads returned `EOF`.

The snapshot reports captured graphics/RAM/thermal/power-save/low-memory state only; checking/unavailable values are explicit and GPU/Vulkan presence does not infer compute capability. The Xeno assistant, operations and telemetry likewise use real state or explicit unavailable values.

The remaining required evidence is:

1. emulator and physical-device visual checks at compact/large sizes and large font scale;
2. gesture, reduced-motion and TalkBack checks on a supported device, followed by X7 owner acceptance;
3. continued application-wide capability-specific tests; voice/audio, tool, sensor and invented telemetry states remain unimplemented.

Source CI at `4e6a76b` is complete, but device evidence is still required: X3–X6 remain `IN_PROGRESS` and X7 remains `PENDING`; existing historical `VERIFIED` feature rows are not automatically extended to this patch.
