## Summary
Describe the user-visible or engineering change and link related issues.

## Validation
- [ ] JVM tests added or updated for new logic
- [ ] `./gradlew testDebugUnitTest`
- [ ] `./gradlew lintDebug lintRelease`
- [ ] `./gradlew assembleRelease`
- [ ] Android/device verification described accurately, or explicitly marked not performed

## Data and compatibility
- [ ] No persisted/export schema change, or migration and compatibility tests are included
- [ ] Existing user data remains recoverable
- [ ] No real user exports, device identifiers, private logs, or secrets are included

## Privacy and product boundaries
- [ ] No unnecessary permissions, network access, telemetry, or automatic sharing
- [ ] Estimates remain clearly distinguished from measurements
- [ ] No medical diagnosis, risk score, or unsupported safety claim

## Documentation and repository hygiene
- [ ] README / architecture / changelog updated where relevant
- [ ] Localization and accessibility considered
- [ ] Third-party assets and licenses documented where relevant
