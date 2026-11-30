# Deployment and Rollback Guide

All services deploy through `deployctl`, which performs a rolling update with `maxUnavailable=0` and `maxSurge=25%`.

## Before deploying

- Merge only green builds from the main branch.
- Database migrations must be backward compatible with the previous release (expand, then contract).
- New required configuration must be added to the config map **before** the release that reads it.

## Deploying

```
deployctl deploy <service> --version <git-sha>
deployctl status <service>
```

A release is considered healthy when all replicas report ready and the error rate on the service dashboard stays under
1% for 10 minutes.

## Rolling back

Rollback is always safe for code changes because migrations are backward compatible.

```
deployctl rollback <service> --to previous
```

Rollback takes about two minutes. If a rollback does not clear the errors, the deployment was probably not the cause:
check upstream dependencies, the database, and recent configuration changes.

## Feature flags

Risky behaviour changes ship behind flags in the `flagd` service. Disabling a flag
(`flagctl disable <flag> --env prod`) is faster than a rollback and should be tried first when the change is flagged.

## Freeze windows

No production deployments on Fridays after 15:00 or during the end-of-month billing run (last business day).
