# Project record

## 2026-12-01 - Project setup

Selected expense tracking because amount validation, persistence and monthly summaries provide meaningful command-line behaviour to test. The application uses one currency (CNY) and stores exact integer cents in SQLite. Monetary input accepts at most two decimal places. Gradle and JDK versions are fixed for reproducibility.

Work starts on this date. This record is updated alongside development and records completed checks with their actual results.

### Expense model and storage

Implemented exact-cent validation and SQLite persistence with parameterized statements. Reopening the database, updating/deleting missing IDs, a future schema version and writes through two connections are covered by tests. `gradlew test --write-locks` passed 24 tests. The Gradle distribution checksum matches the published SHA-256. The first helper invocation failed because Windows PowerShell 5 read a UTF-8 script containing a Chinese path as the local code page. Running the same helper with PowerShell 7 resolved the path issue.

### Command-line operations

Added picocli subcommands for add, list, update and delete, with inherited `--db`, standard help and version options. Validation happens before opening the database for malformed additions. Exit codes distinguish invalid requests (2) from storage failures (3). `gradlew test installDist` passed all 31 tests and generated Windows and Unix launchers with their runtime dependencies.

### Filtering and reports

Added month/category filters, exact category totals and the top-k expense command. A `TreeMap` indexes dates for inclusive range selection. A bounded `PriorityQueue` retains the largest k expenses; equal amounts are ordered by ascending ID. The index is rebuilt for each CLI invocation, a deliberate trade-off for a small local ledger. Tests cover February in a leap year, adjacent-month exclusion, empty results, exact-cent grouping and tied amounts. `gradlew test installDist` passed 40 tests.
