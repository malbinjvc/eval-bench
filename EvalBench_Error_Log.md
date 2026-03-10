# EvalBench - Error Log

## Project: EvalBench
**Tech Stack**: Scala 3.3.4 / http4s / Cats Effect
**Date**: 2026-03-10

---

## Build Errors

### Error 1: `sbt --no-daemon test` Invalid Flag
- **Error**: `Not a valid command: --` when running `sbt --no-daemon test`
- **Cause**: `--no-daemon` is a Gradle flag, not valid for sbt
- **Fix**: Used `sbt test` without the flag
- **Status**: RESOLVED

### Error 2: `IO.traverse` Not Found
- **Error**: `value traverse is not a member of object cats.effect.IO` (2 errors)
- **Files**: `Services.scala` lines 59 and 88
- **Cause**: Cats Effect IO object does not have a `traverse` method; need cats syntax import
- **Fix**: Added `import cats.syntax.all.*` and changed `IO.traverse(list)(f)` to `list.traverse(f)`
- **Status**: RESOLVED

---

## Security Audit Findings (10-Point)

| # | Area | Status | Notes |
|---|------|--------|-------|
| 1 | Hardcoded Credentials | PASS | No secrets in source; only tokenCount references |
| 2 | Sensitive File Exposure | PASS | .gitignore covers target/, .env, IDE files |
| 3 | SQL Injection | PASS | N/A - Ref-based in-memory storage |
| 4 | XSS & Input Validation | WARN | Minimal validation; request models accept arbitrary strings |
| 5 | Authentication | FAIL | No auth on any endpoint; binds to 0.0.0.0:8080 |
| 6 | CORS & Headers | FAIL | No CORS, no security headers |
| 7 | File Upload Security | PASS | N/A - no file operations |
| 8 | Docker Security | PASS | Multi-stage build, non-root user, healthcheck |
| 9 | Infrastructure | PASS | CI with pinned actions, temurin JDK 21 |
| 10 | Dependencies | WARN | http4s 0.23.30, circe 0.14.10; no sbt lock file mechanism |

**Critical**: No authentication - all endpoints publicly accessible
**Note**: Acceptable for portfolio demo; add auth before production use

---

## Final Status
- **Tests**: 40/40 passing
- **Build**: Successful
- **Docker**: Builds successfully
- **CI/CD**: Configured
