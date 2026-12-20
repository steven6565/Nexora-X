# Testing Guide

Unit tests run via Gradle:
```bash
gradle :core:test
```
Covered in `core/src/test/kotlin/com/nexora/x/core/CoreUnitTests.kt`:
- Proxy line parsing (HTTP, HTTPS, SOCKS5, auth redaction, validation)
- Bulk proxy import deduplication
- Country flag emoji & coordinate lookup
- Health score computation against real parameters
- Semantic version comparison for GitHub updater
- Tracker host & subdomain matching
