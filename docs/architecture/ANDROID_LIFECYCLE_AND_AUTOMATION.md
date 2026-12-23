# Android Lifecycle, Boot Restoration and Automation

## Objective
Provide dependable, user-controlled background services and scheduled automation, including restoration of eligible work after reboot. DroidNux cannot guarantee an always-alive process or unrestricted execution on every Android/OEM build.

## Work classes
| Work class | Android mechanism | Product behavior |
|---|---|---|
| Deferrable persistent work | AndroidX WorkManager / JobScheduler | Durable scheduling, constraints, retries and reboot rescheduling |
| Precise user-facing alarm | AlarmManager when justified and permitted | Exact timing only when special access/policy permits |
| Ongoing user-noticeable operation | Foreground service with correct type and notification | Explicit active status, stop control and resource disclosure |
| Short in-process task | Coroutines/executor | May end with process; no persistence promise |
| Daemon-like service | App supervisor plus permitted foreground execution | Best-effort lifecycle, health checks and explicit user control |

A cron-like interface is a product abstraction. It maps schedules to Android-appropriate APIs; it does not assume a continuously running Unix cron daemon.

## Boot restoration
Restore only user-enabled services/jobs. Start minimally and defer expensive initialization. Respect Android version, target SDK, foreground-service types and background-start restrictions. Detect restricted state and explain why restoration may not occur. Do not start every model, server or terminal session automatically. Record outcomes without leaking secrets.

Limitations:
- User force-stop is a deliberate stop boundary and must not be bypassed.
- Restricted battery/background state may prevent boot broadcasts, jobs, alarms and foreground services.
- OEM firmware may impose additional autostart and battery restrictions.
- Foreground services require a user-visible notification and are not a universal keep-alive mechanism.
- Some operations require explicit user interaction or special access.

## Job contract
Every job has stable identity, owner, trigger, constraints, declared action/capabilities, input schema, secret references, retry/backoff, timeout, cancellation, idempotency policy, concurrency/resource budget, notification policy and run history.

Jobs are auditable, pauseable and cancellable. Destructive or externally visible actions require explicit authorization. A job cannot silently escalate permissions.

## Service supervision
Each service declares startup policy, dependencies, health probe, resource budget, foreground-service classification, restart policy and shutdown behavior. Restart loops are bounded with backoff and circuit breaking. User stop, force-stop and system restriction are not mislabeled as crashes.

## Power and thermal management
Account for battery saver, Doze, charging, thermal status and memory pressure where APIs expose them. Work may be deferred, reduced, paused or cancelled according to user policy; the UI explains why.

## Validation matrix
Test fresh install, permission denial, reboot with restoration on/off, process kill, low-memory kill, app update, force-stop/manual launch, battery optimization, restricted state, Doze, battery saver, charging, network loss, OEM autostart settings, notification stop behavior, duplicate job delivery, retry, cancellation and crash during execution.

Record device model, Android build/API, target SDK, OEM firmware, app version, exact conditions and evidence. One successful device test does not establish a universal guarantee.

## Official platform references
- https://developer.android.com/topic/performance/background-optimization
- https://developer.android.com/develop/background-work/services/fgs
- https://developer.android.com/develop/background-work/background-tasks/persistent
- https://developer.android.com/about/versions/12/behavior-changes-12
