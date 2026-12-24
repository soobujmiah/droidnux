# Linux Environment, Graphical Desktop, Floating UI & GUI Automation Architecture

- **Document status:** Product & architecture design expansion — **documentation ONLY (implementation NOT started beyond verified L0 Bionic PTY baseline).**
- **Cross-references:** [`LINUX_ENVIRONMENT.md`](LINUX_ENVIRONMENT.md) · [`ADR-0001`](decisions/ADR-0001-android-capability-broker.md) · [`ADR-0002`](decisions/ADR-0002-linux-userspace-engine.md) · [`ADR-0003`](decisions/ADR-0003-background-lifecycle.md) · [`ADR-0005`](decisions/ADR-0005-local-agent-authority.md) · [`ADR-0014`](decisions/ADR-0014-multi-domain-agent-tools-and-extensions.md) · [`FEATURE_CATALOG.md`](../FEATURE_CATALOG.md) (`LNX-*`, `DSK-*`, `FLT-*`, `GUI-*`).

> **Core honesty constraint:** DroidNux prioritizes **non-root Android compatibility**. A PRoot/`zproot` environment shares the Android kernel (`6.6.118` on `25053RT47C`), UID, SELinux, and seccomp — it is **NOT** a real Linux kernel, root identity, or VM security boundary.

---

## 1. Android Linux Execution Methods Comparison

| Method | Root Req. | Bootloader | Kernel Dep. | Android 16 Compat. | Security Isolation | Perf. | HW Access | Storage | GUI Support | Complexity | Key Limitations |
|---|---|---|---|---|---|---|---|---|---|---|---|
| **L0 Bionic Native (`/system/bin/sh`)** *(VERIFIED)* | No | No | Standard | Full | `APP_SANDBOX_ONLY` | Native (1×) | App SDK only | Minimal | No (CLI) | Low | No glibc/GNU packages |
| **PRoot (`v5.5.0`, GPL-2.0)** | No | No | Standard | Good (ptrace caveats) | `APP_SANDBOX_ONLY` (ptrace is **not** sandbox!) | ~0.2–0.6× syscall-heavy | App sandbox + KGSL (OEM-dep) | 0.2–4 GB/distro | Yes (X11/VNC/Turnip) | Med | GPL-2.0 compliance; ptrace overhead; W^X/seccomp issues |
| **`zproot` (`12de5d196953`, MIT)** | No | No | Standard | **Spike pending** | `APP_SANDBOX_ONLY` | Target faster than PRoot | Same as PRoot | 0.2–4 GB/distro | Pending L1 | High | Dynamic guest execution unverified on device (`ADR-0002`) |
| **Native Termux Execution** | No | No | Standard | Good (external app) | Separate app UID | Native Bionic | Separate app | Separate | Via Termux:X11 | Low (adapter) | Violates standalone policy if mandatory (optional adapter only, `INT-02`) |
| **`chroot` (root-dependent)** | **Yes** | Often unlocked | Standard | Only rooted | Shared kernel (no namespaces unless LXC) | Native (1×) | Direct `/dev` | 0.2–8 GB | Yes (X11/Turnip/native) | Med | Root excluded from core; Play/security incompatible |
| **Linux Containers (LXC/Docker/namespaces)** | **Yes** (+ kernel cfg) | Usually | `CONFIG_NAMESPACES`, `CGROUPS`, `VETH` | **Blocked** on stock Android | Namespace/cgroup (still shared kernel) | Native (1×) | Configurable | High | Yes | High | Stock kernels often lack required configs; root required |
| **AVF / Microdroid / VM (`pKVM`)** | No (OS API) | No | Android 13–16 pKVM | **Restricted (`MANAGE_VIRTUAL_MACHINE`)** | Real VM boundary | Near-native | Virtio | High (GBs) | Virtio-GPU (future) | Very High | Privileged permission unavailable to normal Play apps |
| **Android-compatible Userland (custom musl/Bionic port)** | No | No | Standard | Good | `APP_SANDBOX_ONLY` | Native (1×) | App SDK | Small | Limited | Very High | Huge package maintenance burden |

---

## 2. Linux Distribution & Lifecycle Management (`LNX-03`, `LNX-10`–`16`)

Using Ternux/Termux PRoot workflows strictly as **functional requirements reference** (zero Termux code/path coupling), DroidNux targets modular, isolated, multi-instance roots inside `files/workspace/runtime/rootfs/<id>/`:

- **Target ARM64 distributions:** **Alpine** (`apk`, smallest ~5–50 MB musl), **Debian** (`apt`, broad stability), **Ubuntu** (`apt`, desktop/dev ecosystem), **Arch Linux ARM** (`pacman`, rolling latest), **Fedora** (`dnf`, optional/heavier). Each carries explicit SHA-256 provenance, license, ABI (`arm64-v8a`), and per-distro compatibility matrix (`LNX-08`).
- **Lifecycle capabilities:** Multi-instance install/remove, rootfs quota enforcement (separate from workspace/model quotas!), package manager adapters (`APT`, `Pacman`, `APK`, `DNF`), backup/restore, import/export (`tar.zst`/SAF), copy-on-write/tar **snapshots** (honestly tar-based unless filesystem supports reflinks — no fake `btrfs`/`overlayfs` claims!), per-instance env/locale/DNS config, interactive PTY shell, optional loopback-only SSH server (`M7`), supervised service profiles (`M5`), and crash-safe staging/atomic rename (`LocalRootfsStore` already implements zip-slip & zip-bomb defenses!).
- **Package source security (`PKG-04`):** TLS pinning/GPG signatures where supported, explicit Online Mode consent before fetching packages, and honest warning that distro post-install scripts execute as untrusted code inside the app UID.

---

## 3. Graphical Desktop Environments & Display/Rendering Separation (`DSK-01`–`08`)

> **Crucial architectural split:** **Display Transport** (getting pixels & input between guest apps and Android UI) is completely separate from **Rendering Acceleration** (how guest OpenGL/Vulkan commands draw into buffers).

| Layer | Technologies | Android Reality |
|---|---|---|
| **Desktop Environments / WMs** | **XFCE** (balanced), **LXQt** (Qt, crisp), **LXDE** (ultra-light), **MATE** (classic), WMs (**Openbox/i3/labwc**) | Lightweight WMs & LXDE/XFCE fit 12 GB RAM best; GNOME/KDE Plasma are heavy and not baseline |
| **Display Transport** | **X11** (guest `Xvfb`/`Xorg`/custom DroidNux `XServer` surface), **XWayland**, **Wayland** (`wlroots`/headless compositor), **VNC / RFB** (loopback socket + Android canvas/noVNC) | **Android `WebView` CANNOT natively render X11.** Options: (a) native Kotlin/C++ X11/Wayland compositor rendering into Android `SurfaceView`/`TextureView` (zero Termux:X11 dep, high effort); (b) loopback RFB/VNC rendered in a native Compose/C++ client (`TextureView`/`Canvas`, medium effort, works across L1); (c) optional noVNC over loopback WebView **only as fallback** (adds HTTP overhead + latency) |
| **Rendering Acceleration** | **Software (`llvmpipe`/`pixman`)** (universal fallback), **VirGL** (`virglrenderer` socket over host GLES), **Zink** (GL-over-Vulkan), **Mesa/Turnip/Freedreno** (`26.3+`, Adreno 825 supported per `lfdevs/mesa-for-android-container`, direct KGSL), **Vulkan / GLES** | Turnip/Freedreno eliminates Zink translation overhead on Adreno 6xx–8xx if `/dev/kgsl-3d0` is accessible inside the Android app SELinux domain (must verify on HyperOS API 36!). Software rendering always remains the deterministic fallback |

Desktop management features (`DSK-03`–`08`): multi-session start/stop/persist, dynamic resolution & HiDPI scaling, touch-to-pointer + IME + hardware keyboard/mouse, bidirectional clipboard bridge (explicit user consent — no silent clipboard scraping!), **PulseAudio/PipeWire → `AAudio`/Oboe loopback bridge**, scoped SAF file transfer, desktop diagnostics (FPS/transport/renderer/mem), and clean session crash recovery.

---

## 4. Three Desktop Interaction Modes & Floating DroidNux UI (`FLT-01`–`06`)

### Mode A — Full Desktop
Full-screen immersive Linux desktop (`SurfaceView` + X11/Wayland/RFB client), landscape/portrait scaling, collapsible terminal/extra-keys drawer, external mouse/keyboard pointer capture (Android 8+ `requestPointerCapture`).

### Mode B — Embedded Mini Desktop (In-App PiP-like Viewport)
Compact resizable Linux desktop viewport **inside** DroidNux Compose UI — e.g., watching a Linux browser, IDE, or chart while chatting with the local AI agent or running terminal commands. Supports window resize/drag, multi-window switcher, launcher, touch scroll/zoom, minimize/restore, expand to Mode A, embedded Linux browser tabs (e.g., Chromium/Firefox inside guest), and persistent guest session across Compose navigation tabs. **Implementation note:** uses a native `AndroidView` (`TextureView` preferred for transform/clip/animation inside Compose, or `SurfaceView` when frame latency dominates) backed by DroidNux's RFB/X11/Wayland client — **NOT** raw Android `WebView` trying to parse X11.

### Mode C — Floating Desktop (Outside DroidNux)
When leaving DroidNux, user can optionally detach the desktop into a floating window:
- **Option 1 — Android Picture-in-Picture (PiP):** Public API, zero `SYSTEM_ALERT_WINDOW` permission, **but** no free-form interactive touch/keyboard controls inside PiP (view-only + max 3 `RemoteAction` buttons; non-resizable past OS bounds). Good for passive monitoring.
- **Option 2 — `SYSTEM_ALERT_WINDOW` Overlay (`TYPE_APPLICATION_OVERLAY`):** Required for interactive resize/drag/minimize/restore/expand/detach floating desktop. **Strict Android 15–16 rules:**
  - Must declare `SYSTEM_ALERT_WINDOW` (user-granted special access; currently **NOT** declared in DroidNux — requires ADR amendment & prominent opt-in disclosure!).
  - **Android 15+ `FGS_SAW_RESTRICTIONS`:** holding `SYSTEM_ALERT_WINDOW` allows starting a foreground service from background **ONLY while an overlay window is actively visible**!
  - **Android 15+ `dataSync`/`mediaProcessing` FGS 6-hour/24h timeout** (`Service.onTimeout()`).
  - Never used to bypass background-activity-launch or process-kill restrictions.

### Messenger-Style Floating DroidNux Bubble & Panel (`FLT-04`–`06`)
- Movable draggable bubble (configurable size/opacity/visibility, edge snapping), badge for active agent/task status, tap to open compact overlay panel (quick switch: AI Agent, Mini Desktop, Running Tasks, Terminal, Full App).
- **Honest Android background continuity:** Uses explicit `ForegroundService` (correct Android 14+ typed declaration, e.g., `specialUse` with Play justification or `dataSync` within 6h quota), truthful stop/pause notification (`AND-09`), `WorkManager` for deferrable tasks, transactional state checkpoints, and clean process-death recovery. **Zero** hidden persistence, **zero** fake silent audio tricks, **zero** battery-killer bypasses. Users are shown OEM (HyperOS/MIUI) battery-restriction diagnostics (`AND-10`) honestly.

---

## 5. GUI Automation & Autonomous Agent Control (`GUI-01`–`04`)

| Surface | Tools / APIs | Scope & Limitations | Play Policy / DroidNux Status |
|---|---|---|---|
| **X11 Desktop Automation** | `xdotool`, `XTest`, `xwd`/`scrot`/`import`, `wmctrl` | Mouse move/click, key input, window focus/resize/switch, screenshot, app launch **strictly inside DroidNux's own guest X11 display** | **Allowed** (app-owned guest display; zero cross-app snooping!) |
| **Wayland Guest Automation** | `ydotool` (`/dev/uinput` — **often blocked without root!**), `wtype`/`zwlr_virtual_pointer`, `grim` (compositor protocol) | Requires compositor-supported virtual-input & screencopy protocols (`wlroots`/labwc) | **Conditional** (guest compositor protocol, NOT `uinput` on non-root) |
| **Linux Accessibility Tree** | `AT-SPI2` (`pyatspi` / D-Bus inside guest) | Semantic UI tree without expensive vision tokens | **Allowed** inside guest desktop |
| **ADB UI Automation** | `adb` / `uiautomator` (explicit user-paired wireless debug) | External/developer testing only; requires user authorization | Optional dev mode only |
| **Android `AccessibilityService`** | `BIND_ACCESSIBILITY_SERVICE` | Cross-app screen reading & gestures | **EXCLUDED for autonomous AI agents** per [Google Play Accessibility policy](https://taku.ai/blog/ai-agent-for-android) & `ADR-0001`/`ADR-0005`/`ADR-0014`. Rule-based assistive flows would require separate policy review + prominent disclosure + affirmative consent. |

**Autonomous guest-desktop agent loop (bounded & audited):**
1. Observe guest display (`AT-SPI2` first, X11 screenshot fallback only with explicit session scope).
2. Model proposes **typed** action (`gui.window.focus`, `gui.pointer.click`, `gui.key.type`, `gui.app.launch`, `terminal.exec`).
3. Central `AgentPolicyBroker` evaluates risk (`R0` screenshot/read → `R2` app launch/typing → `R4` external send/delete), checks prompt-injection guard, enforces step/time/token quotas and **per-action confirmation**.
4. Execute inside guest sandbox, record redacted audit log, support immediate user **Pause / Kill Switch**, and report results with failure recovery.
