# Database Connection Pool Troubleshooting

Services use HikariCP. The default pool size is 10 connections per replica (`spring.datasource.hikari.maximum-pool-size`).

## Symptom: "Connection is not available, request timed out after 30000ms"

This `SQLTransientConnectionException` means every connection in the pool was busy for the whole
`connection-timeout` (30 s). Causes, in order of likelihood:

1. **Slow queries holding connections.** Check the *MySQL slow query* dashboard. A missing index after a migration is the
   most common trigger.
2. **Long transactions.** Code that calls an external HTTP API inside a `@Transactional` method holds a connection for
   the whole call. Move remote calls outside the transaction.
3. **Connection leak.** Enable `spring.datasource.hikari.leak-detection-threshold=20000` temporarily; Hikari logs a stack
   trace for any connection held longer than 20 s.
4. **Too many replicas for the database.** Total connections = replicas × pool size. The `payments` cluster allows 300
   connections. Scaling payment-service beyond 25 replicas with the default pool exhausts the server limit and new pods
   fail their readiness check.

## Useful queries

```sql
SHOW PROCESSLIST;
SELECT * FROM information_schema.innodb_trx ORDER BY trx_started;
```

## Do not

Do not simply raise the pool size. A bigger pool hides slow queries and can overload the database.
