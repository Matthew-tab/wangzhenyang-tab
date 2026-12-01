# Expense Tracker

[![Build and verify](https://github.com/Matthew-tab/wangzhenyang-tab/actions/workflows/build.yml/badge.svg)](https://github.com/Matthew-tab/wangzhenyang-tab/actions/workflows/build.yml)

A Kotlin command-line application for recording expenses in CNY, filtering entries and reviewing monthly category totals. The repository and distribution are named `wangzhenyang-tab`.

## Build and test

Install JDK 17 and point `JAVA_HOME` to it. The first build needs internet access for the fixed Gradle distribution and Maven Central dependencies. Gradle itself does not need a separate installation.

```sh
git clone https://github.com/Matthew-tab/wangzhenyang-tab.git
cd wangzhenyang-tab
./gradlew clean build
./gradlew installDist
```

In Windows PowerShell, use `.\gradlew.bat clean build` and `.\gradlew.bat installDist`. In IntelliJ IDEA, open the project directory, import the Gradle build and select JDK 17 for the Gradle JVM. Production sources are in `src/main/kotlin`, and JUnit tests are in `src/test/kotlin`.

`build` compiles the project, runs JUnit tests, checks the 80% line-coverage threshold, runs Detekt and produces ZIP/TAR distributions. The `installDist` task creates launchers and runtime JARs in `build/install/wangzhenyang-tab/`. All runtime dependencies belong together in that directory.

## Run

On Windows PowerShell, define the launcher once:

```powershell
$app = '.\build\install\wangzhenyang-tab\bin\wangzhenyang-tab.bat'
& $app --help
& $app add --date 2026-12-01 --amount 12.30 --category food --note "Lunch"
& $app add --date 2026-12-02 --amount 3.50 --category transport
& $app list --month 2026-12
& $app summary --month 2026-12
& $app top --count 3
& $app update 1 --date 2026-12-01 --amount 13.00 --category food --note "Updated receipt"
& $app delete 2
```

On Linux/macOS, invoke `./build/install/wangzhenyang-tab/bin/wangzhenyang-tab` with the same arguments. `--db path/to/expenses.db` selects a different database and may appear before or after the subcommand. The default is `data/expenses.db` relative to the current directory. Each invocation opens the same file, so entries survive process termination.

### Command reference

| Command | Required arguments | Optional arguments |
| --- | --- | --- |
| `add` | `--date`, `--amount`, `--category` | `--note`, `--db` |
| `list` | None | `--month`, `--category`, `--db` |
| `update ID` | `--date`, `--amount`, `--category` | `--note`, `--db` |
| `delete ID` | Positive ID | `--db` |
| `summary` | None | `--month`, `--category`, `--db` |
| `top` | None | `--count` (1-100, default 3), `--month`, `--category`, `--db` |

`update` replaces all fields and keeps the ID. Omitting `--note` during an update clears that note. Deletion is immediate. IDs are never recycled. Empty queries produce a clear message or a zero total.

Amounts range from 0.01 to 999999999.99 CNY and accept at most two decimal places. Categories are trimmed, converted to lowercase and limited to 40 characters. Notes allow at most 200 characters without control characters. Dates and months use ISO forms such as `2026-12-01` and `2026-12`. Exit codes are 0 for success, 2 for invalid arguments or missing IDs, 3 for database/filesystem errors and 1 for other execution failures.

## Architecture and data structures

`Expense.kt` defines validated expense data and exact-cent formatting. `SqliteLedger.kt` stores and retrieves that data through JDBC prepared statements. `Main.kt` handles command parsing and output. `Reports.kt` filters records and computes reports. This keeps calculation and persistence testable independently of terminal output.

A `TreeMap<LocalDate, MutableList<Expense>>` indexes dates and selects inclusive month ranges. A bounded `PriorityQueue<Expense>` keeps the largest k entries using O(k) candidate space, with the lower ID first on equal amounts. The date index is rebuilt from SQLite for each invocation, so the overall read still loads all n records. This is acceptable for a personal ledger; SQL-side filtering would be preferable for a much larger dataset. See [architecture and trade-offs](docs/architecture.md).

## Test and analysis results

The local verification completed 44 JUnit test invocations with no failures. The suite covers input boundaries, CLI parsing, persistence across processes, concurrent SQLite writers, month boundaries, totals and ranking. Generated reports are available after a build:

- `build/reports/tests/test/index.html`
- `build/reports/jacoco/test/html/index.html`
- `build/reports/detekt/detekt.html`

Detekt uses the default rule set plus the configuration in `config/detekt.yml`. There is one documented `SpreadOperator` suppression at the picocli Java-varargs boundary. The `MagicNumber` style rule is disabled because this small application expresses CLI limits and test examples directly; correctness checks remain active. The long-parameter threshold is seven. There is no analysis baseline hiding findings. The coverage threshold is a project decision, not a claim of exhaustive testing.

## Development and release

Feature branches are merged through pull requests. See [the branching model](docs/branching.md) and [the dated project record](docs/project-record.md). GitHub Actions runs the same build on Windows and Ubuntu. Version `v1.0.0` identifies the first complete release. Build outputs and databases are ignored by Git. The final report is maintained as Markdown under `docs/` and exported to PDF for submission.

The tooling changed the development process by making tests and analysis part of the build command. For example, Detekt initially rejected long lines and a deeply nested concurrency test. Those findings led to smaller expressions and an extracted test helper. The test suite also provides repeatable checks for cases that would otherwise need manual re-entry, such as leap-day filtering and exact decimal totals.

## References

The assessment report is available as [Markdown](docs/report.md). The checked local result is 92.23% line coverage (190/206) and 88% branch coverage (88/100), with zero Detekt findings. A fresh clone and the Windows/Ubuntu CI matrix passed. Validation on the university laboratory machine remains a separate submission check.

AI was used to explain selected programming concepts and provide illustrative examples. For example, the explanations covered how a TreeMap supports date-range filtering, how a bounded PriorityQueue selects the largest expenses, and how integer cents avoid floating-point rounding errors. This support helped clarify the reasoning behind these techniques during learning.

- Kotlin JVM documentation: https://kotlinlang.org/docs/jvm-get-started.html
- Gradle Wrapper and application plugin: https://docs.gradle.org/8.14.3/userguide/gradle_wrapper.html and https://docs.gradle.org/8.14.3/userguide/application_plugin.html
- picocli manual: https://picocli.info/
- SQLite transactions: https://www.sqlite.org/lang_transaction.html
- Xerial SQLite JDBC: https://github.com/xerial/sqlite-jdbc
- JUnit 5 guide: https://junit.org/junit5/docs/5.11.4/user-guide/
- JaCoCo counters: https://www.jacoco.org/jacoco/trunk/doc/counters.html
- Detekt configuration: https://detekt.dev/docs/1.23.8/introduction/configurations/
- GitHub Actions documentation: https://docs.github.com/en/actions
