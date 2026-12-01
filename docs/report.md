# Expense Tracker

## Software Development Tools - CA1

**Kotlin command-line application with a reproducible Gradle toolchain**

| Student information | Details |
| --- | --- |
| Name | wangzhenyang |
| Student ID | 202583930021 |
| College | Watford College |
| Programme | Software Engineering |
| Grade and class | Grade 2025; Software Engineering Cooperation Class 01 |
| Instructor | Zhang Yuanfang |
| Date | 1 December 2026 |
| Repository | Matthew-tab/wangzhenyang-tab |
| Assessed version | v1.0.0 |

### Abstract

This project implements a small expense tracker operated entirely from the command line. It records expenses in SQLite, supports changes and deletion, and produces category totals and ranked results for a selected month. Monetary amounts are stored as integer cents so that calculations remain exact. A sorted date index and a bounded priority queue give the two reporting operations a clear data-structure basis.

The development process combines feature branches, pull requests, a committed Gradle Wrapper, automated tests and static analysis. The final local suite contains 44 successful test invocations. JaCoCo reports 92.23% line coverage and 88% branch coverage, while Detekt reports no outstanding findings under the documented configuration. A fresh clone builds and starts successfully, and GitHub Actions verifies the project on Windows and Ubuntu. Together, these checks provide evidence that the application can be rebuilt and inspected beyond the original working directory.

### Submission links

Repository: [github.com/Matthew-tab/wangzhenyang-tab](https://github.com/Matthew-tab/wangzhenyang-tab)

Version: [v1.0.0](https://github.com/Matthew-tab/wangzhenyang-tab/tree/v1.0.0)

This PDF is exported from `docs/report.md`. The repository contains the complete source, tests, build configuration, branching model and dated project record.

<!-- pagebreak -->

## 1. Purpose and application design

The selected domain is expense tracking with categories and monthly totals, one of the examples in the assessment brief. It is small enough to keep the interface understandable, but it also requires decisions about validation, persistence, ordering and error handling. The application therefore provides a useful setting for demonstrating the toolchain rather than adding unrelated features.

The CLI supports `add`, `list`, `update`, `delete`, `summary` and `top`. Each command can select a database through `--db`; otherwise, the application uses `data/expenses.db` relative to the working directory. The standard help and version options do not create a database. Filtering by month and category can be combined, so the same stored records support both a complete ledger and a focused spending report.

### 1.1 Structure and responsibilities

```text
wangzhenyang-tab/
  .github/workflows/build.yml
  build.gradle.kts, settings.gradle.kts, gradle.lockfile
  gradlew, gradlew.bat, gradle/wrapper/
  config/detekt.yml
  src/main/kotlin/com/wangzhenyang/expenses/
    Expense.kt       - validated data and money formatting
    SqliteLedger.kt  - SQLite storage and schema handling
    Main.kt          - parsing, CRUD commands and errors
    Reports.kt       - filters, totals and top-k selection
  src/test/kotlin/com/wangzhenyang/expenses/
    ExpenseTest.kt, SqliteLedgerTest.kt, CliTest.kt
    ReportsTest.kt, ProcessTest.kt
  docs/              - design, process record and report
```

Picocli parses arguments and dispatches a command. The command validates its values, opens the ledger when needed, and passes records to the reporting functions. Separating these responsibilities allows domain rules and reporting algorithms to be tested without launching a terminal. A separate process test checks the boundary that those direct calls do not cover.

### 1.2 Data integrity and persistence

An expense has an automatically assigned ID, an ISO date, an amount in cents, a normalized category and an optional note. Valid amounts range from 0.01 to 999999999.99 CNY, with at most two decimal places. Categories contain 1-40 permitted characters and are trimmed and converted to lowercase. Notes are limited to 200 characters and cannot contain control characters. Invalid calendar dates are rejected by `LocalDate` parsing.

SQLite stores these fields in one `expenses` table. Prepared statements keep supplied values separate from SQL syntax. Each mutation is one database statement and uses SQLite's transaction handling; a five-second busy timeout allows short periods of writer contention. Resources are closed through `use` blocks, and a schema version check rejects an unsupported future version. Updating replaces the expense fields while retaining its ID; omitting a note clears it. Deleted IDs are not reused.

<!-- pagebreak -->

## 2. Data structures and algorithm choices

### 2.1 Ordered date index

`ExpenseIndex` groups expenses in a `TreeMap<LocalDate, MutableList<Expense>>`. Dates are the keys, and the list at each key contains the expenses for that date. A tree is useful here because a month is a continuous date range. The implementation obtains an inclusive view from the first to the last day of the month:

```kotlin
dates.subMap(month.atDay(1), true, month.atEndOfMonth(), true)
```

This also avoids hard-coding the number of days in February. Entries are ordered by ID before insertion, so results are stable when several expenses share a date. The test suite checks a leap-year February, records on both sides of a month boundary and empty results.

For an already constructed tree with d distinct dates, locating the range boundaries takes O(log d), followed by traversal of the selected dates and records. However, the current CLI reads all n records from SQLite and rebuilds the index on each invocation. It also sorts records by ID. Consequently, construction takes O(n log n) time overall and O(n) space; a command is not an O(log n) database query. This trade-off keeps a personal ledger simple, while a larger application should filter and aggregate in SQL.

### 2.2 Bounded priority queue

The `top` command uses a `PriorityQueue` to retain only the k largest expenses. Its comparator puts the smallest candidate at the head. On equal amounts, the larger ID is removed first, leaving the lower ID as the preferred result. Each record is inserted, and the head is removed whenever the queue exceeds k elements. The remaining candidates are sorted into display order at the end.

```kotlin
val order = compareBy<Expense> { it.data.cents }
    .thenByDescending { it.id }
val candidates = PriorityQueue(order)
expenses.forEach {
    candidates.add(it)
    if (candidates.size > count) candidates.poll()
}
return candidates.sortedWith(order.reversed())
```

For m filtered records, selection takes O(m log k) time, followed by O(k log k) sorting. The queue uses O(k) candidate space, although the surrounding command still holds the loaded ledger and filtered list. The allowed range of k is 1-100. Tests compare the result with a full sort and explicitly check tied amounts, so the implementation is checked against an independent way of obtaining the expected ordering.

### 2.3 Exact totals

Amounts are parsed through `BigDecimal` and converted exactly to `Long` cents. Category totals are accumulated in a sorted map for predictable output. `Math.addExact` detects arithmetic overflow instead of silently wrapping. Thus, 12.30 plus 0.10 is displayed as 12.40, without binary floating-point rounding. The application uses one currency throughout; currency conversion is outside its scope.

<!-- pagebreak -->

## 3. Environment and reproducible build

| Component | Version or configuration |
| --- | --- |
| Local operating system | Windows 11, build 26100, 64-bit |
| Java | Eclipse Temurin 17.0.21.1+2; JVM target 17 |
| Kotlin / Gradle Wrapper | Kotlin 2.1.21 / Gradle 8.14.3 |
| CLI / persistence | picocli 4.7.6 / sqlite-jdbc 3.47.2.0 |
| Logging binding | slf4j-nop 2.0.16 |
| Tests | JUnit Jupiter 5.11.4; Platform Launcher 1.11.4 |
| Quality tools | JaCoCo 0.8.12 / Detekt 1.23.8 |

The Wrapper scripts and Wrapper JAR are committed, so a separate Gradle installation is unnecessary. The distribution URL selects one version and includes its SHA-256 checksum. Dependencies have explicit versions, and the committed lockfile records resolved versions. JDK 17 is configured as the Kotlin toolchain. The first build still needs network access to obtain the distribution and dependencies; an offline build is not assumed.

```sh
git clone https://github.com/Matthew-tab/wangzhenyang-tab.git
cd wangzhenyang-tab
./gradlew clean build installDist --no-daemon
```

On Windows PowerShell, the equivalent build command begins with `.\gradlew.bat`. `build` compiles sources, runs JUnit, verifies the 80% line-coverage gate, runs Detekt and packages ZIP/TAR distributions. `installDist` creates launchers alongside their runtime libraries. The ordinary project JAR is not a standalone fat JAR, so the complete distribution is the runnable package.

![Figure 1. Browser view of the saved fresh-clone build log and launcher version output.](images/clean-clone.png)

The fresh clone of commit `bdf7e4b` completed the build in 36 seconds and the installed launcher printed `1.0.0`. Its Git working tree remained clean. A shared Gradle dependency cache was used, but no project build directory or untracked source was copied into the clone.

<!-- pagebreak -->

## 4. Repository workflow and traceability

The repository follows a small GitHub Flow model: `main` contains completed work, each feature has a focused branch, and merge commits retain the relationship between a branch and its pull request. The model is written in `docs/branching.md`. The feature branches remain available remotely so that the progression can be inspected.

| Pull request | Feature branch | Work and validation at that stage |
| --- | --- | --- |
| [#1](https://github.com/Matthew-tab/wangzhenyang-tab/pull/1) | feature/expense-storage | Validated model and SQLite CRUD; 24 tests passed |
| [#2](https://github.com/Matthew-tab/wangzhenyang-tab/pull/2) | feature/cli-commands | Commands, parsing and explicit errors; 31 tests passed |
| [#3](https://github.com/Matthew-tab/wangzhenyang-tab/pull/3) | feature/monthly-reports | Date filtering, totals and ranking; 40 tests passed |
| [#4](https://github.com/Matthew-tab/wangzhenyang-tab/pull/4) | feature/quality-checks | Quality gates, process/concurrency tests and CI; 44 tests passed |

![Figure 2. GitHub shows all four required feature pull requests merged.](images/merged-prs.png)

The first feature established storage before the CLI depended on it. The second added user operations, and the third added reports on persisted records. Quality checks then made verification part of the regular build. This sequence makes the history explain the construction of the application rather than show a single upload of finished code. The pull requests document changes and checks; they are not presented as independent peer reviews.

A final maintenance pull request, [#5](https://github.com/Matthew-tab/wangzhenyang-tab/pull/5), updates deprecated CI actions and adds release verification and the report. It leaves the four feature stages visible. The final tag is `v1.0.0`, which identifies the source and documentation submitted for assessment. Build outputs, databases and the exported PDF are ignored by Git; the Markdown source and supporting report images are retained.

### Project record

`docs/project-record.md` was updated as the stages were completed on 1 December 2026. It records decisions, actual failures and test results. All development recorded here took place on that date. It is therefore a dated implementation record, not evidence of work spread across earlier teaching weeks. No earlier dates or weekly entries have been invented.

<!-- pagebreak -->

## 5. Automated verification on GitHub

The assessment centres on a reproducible individual toolchain. GitHub Actions provides an additional check that the same commands work outside the local computer. Every push and pull request runs a matrix containing `ubuntu-latest` and `windows-latest`. Each job checks out the repository, selects Temurin 17, builds through the Wrapper and uploads the generated test and analysis reports.

```yaml
jobs:
  verify:
    strategy:
      matrix:
        os: [ubuntu-latest, windows-latest]
    runs-on: ${{ matrix.os }}
    steps:
      - uses: actions/checkout@v5
      - uses: actions/setup-java@v5
        with:
          distribution: temurin
          java-version: '17'
          cache: gradle
      - name: Build, test and analyse
        shell: bash
        run: ./gradlew clean build --no-daemon
      - name: Save test, coverage and analysis reports
        if: always()
        uses: actions/upload-artifact@v7.0.2
        with:
          name: verification-${{ matrix.os }}
          path: build/reports/
```

The workflow requests only repository read permission. Report upload runs even when a preceding check fails, which helps identify the failing test or analysis finding. Its success does not imply that every possible input has been checked; it means the committed build and configured verification tasks completed on both runners.

![Figure 3. Successful GitHub Actions verification after the CI action updates.](images/ci.png)

The [recorded run](https://github.com/Matthew-tab/wangzhenyang-tab/actions/runs/46631053120) completed both jobs successfully. Earlier runs reported deprecated Action runtimes. Updating checkout and Java setup removed their warnings; the artifact uploader required a further update to the verified Node 24 version. Both jobs were then repeated successfully.

<!-- pagebreak -->

## 6. Functional results: recording and reporting

The installed Windows launcher was run repeatedly against a separate demonstration database. Each invocation was a new process, and its exit code was checked. Five records were added: 50.00 CNY in November, followed by December expenses of 12.30, 3.50, 25.00 and 0.10 CNY. The December total was 40.90 CNY across four records, so the preceding month's expense was correctly excluded.

![Figure 4. Saved execution transcript showing the five additions and the December summary.](images/cli-monthly.png)

The top-two query returned 25.00 and 12.30 CNY in descending order. Combining the December filter with the food category returned only the 12.30 and 0.10 entries. These results connect the index and priority-queue implementation to observable CLI behaviour.

![Figure 5. Saved execution transcript showing month filtering, ranking and category filtering.](images/cli-filters.png)

Figures 4-7 are browser screenshots of sections of the actual `functional-demo.log`, not simulated terminal sessions. The displayed `$db` denotes the same demonstration database throughout. The complete log is retained with the local experiment evidence.

<!-- pagebreak -->

## 7. Functional results: errors and persistent changes

Three invalid operations were checked against the populated database: an amount with three decimal places, the impossible date 2026-02-30, and deletion of ID 999. Each produced a specific message and exit code 2. A subsequent summary still returned 40.90 CNY and four December records, showing that these rejected operations did not change the stored data.

![Figure 6. Invalid input is rejected, and a later query confirms that the total is unchanged.](images/cli-validation.png)

Next, expense 2 was changed from 12.30 to 13.00 CNY and expense 3, worth 3.50 CNY, was deleted. A new invocation returned three December records and a total of 38.10 CNY. This agrees with 40.90 + 0.70 - 3.50. The food subtotal became 13.10 CNY, and the retained IDs remained 2, 4 and 5.

![Figure 7. Updates and deletion persist across subsequent launcher invocations.](images/cli-changes.png)

The interface distinguishes successful execution (0), invalid requests or missing IDs (2), and database/filesystem failures (3). Other execution failures return 1. Automated tests also cover unknown commands, missing required arguments, malformed IDs and an unusable database path. These cases complement the selected manual transcript without claiming that the screenshots show every tested path.

<!-- pagebreak -->

## 8. Tests and coverage

The build executes five JUnit test classes. The count of 44 refers to test invocations, including parameterized cases. Temporary directories isolate the databases, so tests do not depend on the demonstration data or an existing user ledger.

| Test class | Count | Principal checks |
| --- | --- | --- |
| ExpenseTest | 19 | Amount limits and precision, date parsing, normalization, invalid notes |
| SqliteLedgerTest | 7 | CRUD, reopening, schema version, SQL-like text, two concurrent writers |
| CliTest | 8 | Parsing, help, CRUD, filters, exit codes and database path errors |
| ReportsTest | 9 | Month boundaries, leap year, exact totals, top-k ordering and ties |
| ProcessTest | 1 | Separate JVM invocations, persisted data and process exit status |
| Total | 44 | Zero failed and zero ignored |

![Figure 8. Gradle's generated HTML report records 44 successful test invocations.](images/tests.png)

JaCoCo's XML counters show 190 covered lines out of 206, giving 92.23% line coverage. Branch coverage is 88 of 100 branches, or 88%. The HTML overview also shows 86% instruction coverage; that value is a different counter and should not be read as line coverage.

![Figure 9. JaCoCo overview: 16 missed lines out of 206 and 12 missed branches out of 100.](images/coverage.png)

The build enforces an 80% line-coverage threshold as a project quality gate. Coverage helps locate unexercised code, but it is not proof of correctness. Expected totals, stable ordering and unchanged data after errors are asserted directly. The child JVMs in the process test do not inherit the test JVM's JaCoCo agent, so their execution is not added to the reported coverage counters. No production classes were excluded to raise the result.

<!-- pagebreak -->

## 9. Static analysis and problems resolved

Detekt runs as part of the build with a maximum of zero findings. The final HTML report shows no outstanding findings across the nine Kotlin source and test files. This is a result under the selected rules, rather than a claim that the code has no possible defects.

![Figure 10. Generated Detekt report showing zero findings.](images/detekt.png)

The default configuration is extended in `config/detekt.yml`. The `MagicNumber` style rule is disabled because numeric CLI limits and test examples are expressed directly; the long-parameter threshold is seven. One local `SpreadOperator` suppression is used at the required picocli Java-varargs call and has an explanatory comment. There is no baseline file suppressing a backlog of findings.

| Observed problem | Diagnosis and correction |
| --- | --- |
| Initial analysis failed with four long-line findings and one spread-operator finding | Split long expressions. Documented the one necessary Java-varargs suppression. Re-ran analysis successfully. |
| Gradle failed to compile the build script after the coverage gate was added | A closing brace was missing. Restored the block boundary and repeated the build. |
| Concurrent-writer test triggered NestedBlockDepth | Thread coordination made one test too deeply nested. Extracted a named helper and re-ran all checks. |
| A helper could not resolve a path containing Chinese characters | Windows PowerShell 5 interpreted the UTF-8 script using the local code page. Executing the helper with PowerShell 7 corrected the path handling. |
| Successful CI runs still showed deprecated Action runtimes | Checked the official Action configuration, updated the affected versions and repeated both matrix jobs. |

These failures were encountered during the work, not introduced to create a troubleshooting section. Their original logs were kept. In particular, the analysis findings led to changes in the code structure, while the missing brace was a build configuration error rather than an application calculation defect.

<!-- pagebreak -->

## 10. Evaluation and conclusion

The final application supports the required command-line operations, explicit validation and persistent data. Its two main data structures have concrete roles: a tree organizes date ranges, and a bounded heap selects the largest expenses. The implementation remains small enough to inspect, with four production files and a clear boundary between parsing, domain rules, storage and reports.

The main benefit of the toolchain is that verification can be repeated through one build command. Early tests established the storage rules before commands and reports were layered on top. Later, the coverage gate and Detekt made it harder to overlook an untested change or leave an analysis finding unresolved. Feature pull requests also provide a readable route through the work, while the clean clone and platform matrix test assumptions that a successful IDE run alone would not reveal.

There are practical limits. Every reporting command loads the ledger into memory, which is suitable for a personal expense list but not a very large dataset. The application supports only CNY and local storage, with no authentication, exchange rates, automatic backup or undo. A two-writer test checks a small contention case; it is not a throughput benchmark or a guarantee under sustained concurrent load. The SQLite file should therefore be treated as ordinary user data that needs its own backup.

Validation was performed on the local Windows computer and GitHub-hosted Windows and Ubuntu runners. The exact final tag still needs to be built on the university laboratory machine to satisfy that location-specific submission condition. Likewise, the actual dated record covers this implementation session and cannot establish earlier weekly progress. These limits are kept separate from the checks that have been completed.

Overall, the project demonstrates a working Kotlin CLI and a repeatable process for building, testing, analysing and versioning it. The strongest evidence is the agreement between stored results, automated assertions and independently rebuilt outputs. Future changes should preserve that process while improving only the areas justified by a larger workload or a new requirement.

### References

- Course assessment brief: *Software Development Tools: Continuous Assessment Brief, 2026-2027*, Sections 3, 5, 7, 8 and 10.
- Supplied Lectures 2, 3 and 5: development tools, build management, and continuous integration.
- [Kotlin JVM documentation](https://kotlinlang.org/docs/jvm-get-started.html).
- [Gradle Wrapper](https://docs.gradle.org/8.14.3/userguide/gradle_wrapper.html) and [Application plugin](https://docs.gradle.org/8.14.3/userguide/application_plugin.html).
- [picocli manual](https://picocli.info/) and [Xerial SQLite JDBC](https://github.com/xerial/sqlite-jdbc).
- [SQLite transactions](https://www.sqlite.org/lang_transaction.html).
- [JUnit 5 user guide](https://junit.org/junit5/docs/5.11.4/user-guide/).
- [JaCoCo counters](https://www.jacoco.org/jacoco/trunk/doc/counters.html) and [Detekt configuration](https://detekt.dev/docs/1.23.8/introduction/configurations/).
- [GitHub Actions documentation](https://docs.github.com/en/actions).

### Development assistance

AI was used to explain selected programming concepts and provide illustrative examples. For example, the explanations covered how a TreeMap supports date-range filtering, how a bounded PriorityQueue selects the largest expenses, and how integer cents avoid floating-point rounding errors. This support helped clarify the reasoning behind these techniques during learning.
