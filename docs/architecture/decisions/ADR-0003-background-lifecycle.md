# ADR-0003: Android Background Lifecycle and Persistence

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** android-app

## Context

DroidNux needs scheduled jobs, supervised local services, reboot recovery and persistent user-visible status. Android and OEMs control background execution and can restrict jobs, alarms, boot broadcasts and foreground service starts.

## Decision

Use a scheduler abstraction over WorkManager/JobScheduler, justified AlarmManager use, correctly typed Foreground Services and minimal boot restoration. Persistent notifications expose state and controls but are not process locks.

On Android 16 (API 36), jobs started from a Foreground Service still count against their applicable runtime quotas. Long-running WorkManager workers use JobScheduler and can exhaust the app's job quota. For user-initiated network transfers, evaluate the user-initiated data transfer job API rather than assuming a long-running Worker or Foreground Service provides quota-free execution.

## Alternatives considered

- Permanent background daemon: rejected as a guaranteed architecture because Android can stop or restrict it.
- Foreground service for every task: rejected due to policy, user experience, battery and service-type restrictions.
- AlarmManager for all schedules: rejected because exact alarms are special access and are not appropriate for all work.

## Rationale

Use the platform mechanism matching urgency, duration and user visibility. Durable state survives process death; execution remains subject to platform rules.

## Trade-offs

Some jobs execute later than requested or are deferred by the OS. The UI must report scheduler state honestly.

## Consequences

Test Android API/target SDK behavior, Doze, restricted battery state, force-stop, reboot, notification denial and OEM policies.

## Evidence

- https://developer.android.com/develop/background-work/tasks/persistent
- https://developer.android.com/develop/background-work/services/fgs
- https://developer.android.com/develop/background-work/services/fgs/changes
- https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running
- https://developer.android.com/topic/performance/background-optimization
- https://developer.android.com/about/versions/15/behavior-changes-15



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
