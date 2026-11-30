# Observability Guide

## Where to look

- **Dashboards:** every service has a *<Service> Overview* dashboard with request rate, error rate, p50/p99 latency and
  saturation panels.
- **Logs:** structured JSON logs are searchable in the log explorer. Always filter by `service` and `trace_id`.
- **Traces:** every request carries a `traceparent` header. Paste the trace id into the tracing UI to see the full call
  chain.

## Alert severities

| Severity | Meaning | Response |
|---|---|---|
| SEV1 | Customer-facing outage or data loss | Page immediately, incident commander assigned |
| SEV2 | Major degradation, no workaround | Page on-call within 15 minutes |
| SEV3 | Minor degradation or workaround exists | Next business day |
| SEV4 | Cosmetic or internal only | Backlog |

## Escalation

If the on-call engineer cannot mitigate a SEV1 within 30 minutes, escalate to the engineering manager on duty and open
a bridge in `#incident-bridge`.
