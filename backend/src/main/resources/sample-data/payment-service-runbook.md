# Payment Service Runbook

Owner: Payments team. On-call rotation: `#payments-oncall`.

## Service overview

The payment-service handles card authorization and capture. It runs as 6 replicas behind the internal load balancer,
connects to the `payments` MySQL cluster through HikariCP, and calls the external card gateway over HTTPS.
Health endpoints: `/actuator/health/liveness` and `/actuator/health/readiness`.

## HTTP 503 Service Unavailable after a deployment

A 503 from the load balancer means no healthy replica is accepting traffic. After a deployment the most common causes
are, in order:

1. **Readiness probe failing.** New pods never become ready, so the load balancer has no backends. Check
   `kubectl get pods -l app=payment-service` and look for `0/1 READY`. Then inspect the readiness endpoint:
   `curl -s localhost:8080/actuator/health/readiness`. A `DOWN` status usually names the failing component
   (`db`, `gateway`, `diskSpace`).
2. **Missing or renamed configuration.** The service refuses to start if `PAYMENT_GATEWAY_URL` or
   `PAYMENT_GATEWAY_API_KEY` is absent. Look for `IllegalStateException: Missing required property` in the startup log.
   Compare the deployed config map with the previous release.
3. **Database connection pool exhaustion.** If logs show `HikariPool-1 - Connection is not available, request timed out
   after 30000ms`, follow the *Database Connection Pool Troubleshooting* guide.
4. **Failed schema migration.** A migration that did not finish blocks startup. Look for `Liquibase` lock messages.

### First five minutes

- Confirm the deployment time matches the start of the errors on the *Payments Overview* dashboard.
- If the deployment is the likely cause and customers are affected, **roll back first, investigate second**:
  `deployctl rollback payment-service --to previous`.
- Post status in `#incidents` and page the payments on-call if the error rate stays above 5% for 5 minutes.

## HTTP 502 Bad Gateway

A 502 means a replica accepted the connection but returned an invalid response, usually because the card gateway call
timed out. Check the `gateway_latency_p99` panel. The client timeout is `payment.gateway.timeout-ms` (default 3000).

## Duplicate charges

Every capture request carries an `Idempotency-Key` header. Duplicate charges almost always mean a client is generating a
new key on retry. Search logs for the order id and compare keys.
