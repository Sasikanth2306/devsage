# Auth Service Troubleshooting

The auth-service issues JWT access tokens (RS256, 15 minute lifetime) and refresh tokens (7 days).
Public keys are published at `/.well-known/jwks.json`; downstream services cache the JWKS for 10 minutes.

## Sudden spike in HTTP 401 Unauthorized across services

1. **Signing key rotation.** If keys were rotated and the old key was removed from the JWKS immediately, tokens signed
   with the old key fail validation until they expire. Always keep the previous key published for at least one token
   lifetime (15 minutes) after rotation.
2. **Clock skew.** Validation rejects tokens whose `nbf`/`iat` is in the future. Check NTP on the nodes; services allow
   60 seconds of skew (`auth.jwt.clock-skew-seconds`).
3. **Wrong audience.** A service deployed with a new `auth.jwt.audience` value rejects every token. Look for
   `InvalidAudienceException` in the service log.

## HTTP 429 Too Many Requests on /oauth/token

Login is rate limited to 10 requests per minute per IP. A load test or a misbehaving client retry loop is the usual cause.
