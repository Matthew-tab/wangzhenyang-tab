# Branching model

`main` holds completed, verified work. Each feature starts from the latest main branch and has one focused pull request with implementation notes and actual validation results. Merge commits preserve the relationship between the feature branch and its pull request. Branches are kept on the remote for inspection.

The planned branches are `feature/expense-storage`, `feature/cli-commands`, `feature/monthly-reports` and `feature/quality-checks`. Small fixes discovered during verification stay with the relevant feature. The release is tagged only after a fresh clone builds and passes the final checks.
