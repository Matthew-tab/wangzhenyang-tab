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

### Quality checks and course alignment

The first Detekt run failed with four long-line findings and a spread-operator finding. Long lines were split, and the required picocli varargs call received a local suppression with a reason. Adding a coverage check initially left a missing closing brace in the Gradle script; restoring it allowed configuration to compile. A later concurrent-writer test exceeded Detekt's nesting limit, so the thread coordination was moved into a named helper. These were actual failures, and the logs are retained with the experiment evidence.

The final local build passed 44 test invocations, including a separate JVM process test, two simultaneous SQLite writers and comparison of heap results with a full sort. The build now checks an 80% line-coverage threshold and runs Detekt with zero outstanding findings. GitHub Actions is configured to build on Windows and Ubuntu.

Reviewed the supplied Lectures 2, 3, 5, 6, 7 and 8. The implementation follows the course's source/test separation, dependency management, GitHub Flow, repeatable builds and versioned delivery. Gradle is used because the CA1 brief explicitly requires it. The small CLI remains the application scope. The two Lecture 5 files are byte-identical.

### Release verification

All four feature pull requests were merged. A fresh clone of main at bdf7e4b built with `clean build installDist --no-daemon` in 36 seconds and the installed launcher returned version 1.0.0. No local source files or build directory were copied into that clone; the Gradle dependency cache was shared. The working tree remained clean.

The functional run added five records, excluded the November record from the December summary, and returned 40.90 CNY. Invalid precision, an impossible date and a missing ID each returned exit code 2 without changing that total. Updating one expense and deleting another produced 38.10 CNY across three December records. The source transcript was saved. Initial full-desktop captures showed an unrelated window, so those captures were rejected; the report instead uses clearly labelled browser views of the actual saved transcript.

Windows and Ubuntu CI passed. The first workflow reported Action runtime deprecations. Checkout and Java setup were upgraded, and the uploader required a further change from v5 to v7.0.2 after checking its official Node 24 configuration. Run 46631053120 passed both matrix jobs without the earlier warnings. This is recorded in maintenance PR #5 alongside the report and evidence images.

The Markdown report was exported to PDF and its pages were rendered for visual checking. All entries here describe work performed on 1 December 2026; they do not represent earlier weekly sessions or verification on a university laboratory computer.
