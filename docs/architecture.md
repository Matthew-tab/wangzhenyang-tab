# Architecture and trade-offs

## Request flow

The launcher starts `MainKt`, which passes the arguments to picocli. Each subcommand validates its options before opening a `SqliteLedger`. The ledger executes prepared SQL statements and returns ordinary Kotlin data objects. Reporting functions then operate on those objects, and the command prints the result. Each connection is closed by Kotlin's `use` block, including when an operation fails.

## Storage model

The `expenses` table has `id`, `date`, `cents`, `category` and `note` columns. SQLite assigns a stable increasing ID. The date is stored as ISO text, and money is stored as an integer number of cents. A database constraint protects the monetary range as well as the Kotlin constructor. A prepared statement binds all user data as values. Single-statement writes use SQLite's automatic transactions. A five-second busy timeout allows a brief competing writer to finish. The schema version is checked with `PRAGMA user_version`; unsupported future versions are rejected.

This application stores one currency, CNY. It does not convert currencies or round amounts with more than two decimal places. A value such as `0.10` is parsed with `BigDecimal`, converted exactly to 10 cents and displayed again as `0.10`. Monthly sums therefore do not accumulate binary floating-point rounding errors.

## Date index

`ExpenseIndex` groups entries in a `TreeMap` keyed by `LocalDate`. For December, `subMap` selects keys from December 1 through December 31 inclusively. Each day's entries are ordered by ID. Building the index costs O(n log n), including deterministic ID ordering; locating the range uses ordered-map lookup. The source records still come from a complete SQLite read. This is a conscious simplicity trade-off for a local personal ledger, not a database-scale optimisation.

## Largest expenses

The `top` command keeps a min-heap with at most k candidates. Each incoming expense enters the heap; if it grows beyond k, the smallest candidate is removed. Only the retained entries are sorted for presentation. Selection costs O(n log k), with O(k) candidate storage, plus O(k log k) for the final ordering. Ties favour smaller IDs so repeated queries give the same result. Tests compare this result with a full sort over 200 deterministic entries.

## Scope and limitations

The application is a single-user local CLI. SQLite can serialize short competing writes, but there is no shared server, authentication or currency conversion. The tests exercise two concurrent writers, while very high contention remains outside the intended workload. Large datasets are loaded into memory for reports. These limits are stated because build success and coverage do not establish every possible runtime property.
