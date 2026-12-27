# Actions Error Logs

This folder stores extracted error logs from failed GitHub Actions runs.

- `INDEX.md` — list of saved error logs
- `run-<run_id>-<tag>.log` — extracted failed steps + key error lines + log excerpt

Use `scripts/fetch_error_log.py <run_id> [tag]` to fetch any failed run manually.
