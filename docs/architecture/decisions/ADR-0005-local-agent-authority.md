# ADR-0005: Local Agent Tool Authority and Safety

- **Date:** 2026-12-24
- **Status:** accepted
- **Type:** ai-ml

## Context

Local AI agents may operate terminal, workspace, scheduler, hosting, Android capability adapters and integrations. Model output is untrusted and may be influenced by prompt injection from files, repositories or network content.

## Decision

Propose a separate permission broker with typed allow-listed tools, explicit capability scopes, risk classes, confirmations, audit records, cancellation and resource quotas. The model cannot grant itself or another agent authority.

## Alternatives considered

- Give the model unrestricted shell access: rejected due to destructive and exfiltration risk.
- Treat local inference as inherently safe: rejected because local execution can still modify data or expose services.
- Let agents share one broad service identity: rejected because it prevents least-privilege separation.

## Rationale

Tool authority must be independent from model quality and model location.

## Trade-offs

Some workflows require user interaction and may be slower. This is intentional for high-impact actions.

## Consequences

Build deterministic policy tests, prompt-injection tests, secret redaction, confirmation flows and audit/rollback behavior.

## Evidence

- https://developer.android.com/topic/security/best-practices
- https://github.com/RikkaApps/Shizuku
- https://owasp.org/www-project-top-10-for-large-language-model-applications/



## Owner acceptance

- Accepted by repository owner in ChatGPT conversation on 2026-12-24.
- Scope: the documented architecture baseline and its stated constraints are approved for implementation planning.
- This acceptance does not waive physical-device qualification, security testing, licensing review, or release acceptance criteria.
