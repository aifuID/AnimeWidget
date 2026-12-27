#!/usr/bin/env python3
import datetime, json, os, re, subprocess, sys, urllib.request, zipfile

repo = "aifuID/AnimeWidget"
token = os.environ.get("GH_TOKEN")
if not token:
    print("❌ GH_TOKEN belum di-set")
    sys.exit(1)
if len(sys.argv) < 2:
    print("Pemakaian: python3 scripts/fetch_error_log.py <run_id> [tag]")
    sys.exit(1)

run_id = sys.argv[1]
tag = sys.argv[2] if len(sys.argv) > 2 else "unknown"

H = {
    "Authorization": f"Bearer {token}",
    "Accept": "application/vnd.github+json",
    "X-GitHub-Api-Version": "2022-11-28",
    "User-Agent": "AnimeWidget-Termux",
}

def api(url):
    req = urllib.request.Request(url, headers=H)
    with urllib.request.urlopen(req) as r:
        return json.load(r)

try:
    run = api(f"https://api.github.com/repos/{repo}/actions/runs/{run_id}")
except Exception as e:
    print("❌ Gagal ambil info run:", e)
    sys.exit(1)

try:
    jobs = api(f"https://api.github.com/repos/{repo}/actions/runs/{run_id}/jobs").get("jobs", [])
except Exception:
    jobs = []

failed_steps = []
for j in jobs:
    for s in j.get("steps", []):
        if s.get("conclusion") == "failure":
            failed_steps.append(f"- Job `{j.get('name')}` / Step `{s.get('name')}` (number {s.get('number')})")

zip_path = f"/tmp/gh_logs_{run_id}.zip"
log_url = f"https://api.github.com/repos/{repo}/actions/runs/{run_id}/logs"
subprocess.run(
    ["curl", "-sL", "-H", f"Authorization: Bearer {token}", "-o", zip_path, log_url],
    check=False,
)

full_lines = []
if os.path.exists(zip_path) and os.path.getsize(zip_path) > 0:
    try:
        with zipfile.ZipFile(zip_path) as z:
            for name in z.namelist():
                if name.endswith("/"):
                    continue
                try:
                    data = z.read(name).decode("utf-8", errors="replace")
                except Exception:
                    continue
                for line in data.splitlines():
                    if len(full_lines) < 4000:
                        full_lines.append(f"[{name}] {line}")
    except Exception as e:
        full_lines.append(f"[zip-error] {e}")
else:
    full_lines.append("(log zip kosong / gagal diunduh)")

pat = re.compile(
    r"(error:|Error:|FAILURE|FAILED|Unresolved reference|e: file://|Exception|Caused by:|Type mismatch|ParseError|Execution failed|Could not|not found)",
    re.I,
)
err_lines = [l for l in full_lines if pat.search(l)]
if len(err_lines) > 500:
    err_lines = err_lines[:500] + ["... (truncated) ..."]

os.makedirs("log/errors", exist_ok=True)
ts = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
fname = f"log/errors/run-{run_id}-{tag}.log"

with open(fname, "w", encoding="utf-8") as f:
    f.write(f"# Actions Error Log — {tag}\n")
    f.write(f"- Run ID: {run_id}\n")
    f.write(f"- Run URL: {run.get('html_url')}\n")
    f.write(f"- Head branch: {run.get('head_branch')}\n")
    f.write(f"- Head SHA: {run.get('head_sha')}\n")
    f.write(f"- Conclusion: {run.get('conclusion')}\n")
    f.write(f"- Saved at: {ts}\n\n")
    f.write("## Failed Jobs / Steps\n")
    f.write("\n".join(failed_steps) if failed_steps else "- (none detected)")
    f.write("\n\n## Key Error Lines\n```\n")
    f.write("\n".join(err_lines) if err_lines else "(no matching error lines)")
    f.write("\n```\n\n## Full Log Excerpt (truncated)\n```\n")
    f.write("\n".join(full_lines[:1500]))
    f.write("\n```\n")

print("✔ Error log saved:", fname)

idx = "log/errors/INDEX.md"
if not os.path.exists(idx):
    open(idx, "w", encoding="utf-8").write("# Actions Error Log Index\n\n")
s = open(idx, encoding="utf-8").read()
entry = f"- `{tag}` | run `{run_id}` | {ts} | [`{os.path.basename(fname)}`]({os.path.basename(fname)}) | {run.get('conclusion')}\n"
if f"run `{run_id}`" not in s:
    lines = s.splitlines()
    out = ([lines[0], ""] if lines else []) + [entry] + lines[1:]
    open(idx, "w", encoding="utf-8").write("\n".join(out).strip() + "\n")
print("✔ Index updated:", idx)
