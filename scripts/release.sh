#!/data/data/com.termux/files/usr/bin/bash
set -e
cd "$(dirname "$0")/.."

TAG="${1:-}"
if [ -z "$TAG" ]; then
  echo "Pemakaian: ./scripts/release.sh v1.1.9"
  exit 1
fi
VER="${TAG#v}"

IS_PRE="true"
if [[ "$TAG" =~ ^v[0-9]+\.[0-9]+$ ]]; then
  IS_PRE="false"
elif [[ "$TAG" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || [[ "$TAG" == *pre* ]] || [[ "$TAG" == *beta* ]] || [[ "$TAG" == *rc* ]]; then
  IS_PRE="true"
else
  IS_PRE="false"
fi

echo "▶ Rilis $TAG | mode: $([ "$IS_PRE" = "true" ] && echo Pre-release || echo Stable)"

# Bump versionName & versionCode
python3 - "$VER" <<'PY'
import re, sys
ver = sys.argv[1]
p = "app/build.gradle.kts"
s = open(p, encoding="utf-8").read()
s = re.sub(r'(versionName\s*=?\s*)"[^"]+"', rf'\1"{ver}"', s)
s = re.sub(r'(versionCode\s*=?\s*)(\d+)', lambda m: f"{m.group(1)}{int(m.group(2))+1}", s)
open(p, "w", encoding="utf-8").write(s)
print("✔ versionCode/versionName di-bump ke", ver)
PY

mkdir -p release-notes log log/errors

# Auto-generate changelog kalau release-notes/<tag>.md belum ada / masih stub
python3 - "$TAG" <<'PY'
import os, re, subprocess, sys
tag = sys.argv[1]
path = f"release-notes/{tag}.md"

def sh(cmd):
    return subprocess.run(cmd, shell=True, capture_output=True, text=True).stdout.strip()

need = False
if not os.path.exists(path):
    need = True
else:
    s = open(path, encoding="utf-8").read().strip()
    nonempty = [l for l in s.splitlines() if l.strip()]
    has_bullet = any(l.strip().startswith(("-", "*", "•")) for l in s.splitlines())
    if len(nonempty) <= 2 and not has_bullet:
        need = True

if need:
    tags = [t for t in sh("git tag --sort=v:refname").splitlines() if t.strip() and t != tag]
    prev = tags[-1] if tags else None
    rng = f"{prev}..HEAD" if prev else "HEAD"
    commits = sh(f'git log {rng} --pretty=format:"- %s" --no-merges')
    bullets = [l for l in commits.splitlines() if l.strip() and "[skip ci]" not in l]
    if not bullets:
        bullets = [f"- Release {tag}"]
    content = f"🎆 **Anime HUD Widget — {tag}**\n\n" + "\n".join(bullets) + "\n"
    open(path, "w", encoding="utf-8").write(content)
    print("✔ auto-generated release notes:", path)
else:
    print("✔ release notes already filled:", path)
PY

cp "release-notes/${TAG}.md" "log/${TAG}.md"

# Numpuk ke log/CHANGELOG.md (versi lama tetap ada)
python3 - "$TAG" "$IS_PRE" <<'PY'
import os, re, sys
tag = sys.argv[1]
is_pre = sys.argv[2] == "true"
note = open(f"log/{tag}.md", encoding="utf-8").read().strip()
lines = note.splitlines()
if lines and (lines[0].startswith("#") or "Anime HUD Widget" in lines[0]):
    body = "\n".join(lines[1:]).strip()
else:
    body = note
header = f"## {tag} ({'Pre-release' if is_pre else 'Stable'})"
entry = f"{header}\n{body}\n\n---\n\n"

path = "log/CHANGELOG.md"
if not os.path.exists(path):
    content = "# Anime HUD Widget — Cumulative Changelog & Fix Log\n\n" + entry
else:
    content = open(path, encoding="utf-8").read()
    if f"## {tag}" not in content:
        marker = "Previous versions are kept intact.\n\n"
        if marker in content:
            head, tail = content.split(marker, 1)
            content = head + marker + entry + tail
        else:
            content = content.rstrip() + "\n\n---\n\n" + entry
open(path, "w", encoding="utf-8").write(content)
print("✔ log/CHANGELOG.md updated (stacked, old versions kept)")
PY

git add -A
git commit -m "release: ${TAG}" || true
git push origin main

git tag -d "$TAG" 2>/dev/null || true
git push origin ":refs/tags/${TAG}" 2>/dev/null || true
git tag "$TAG"
git push origin "$TAG" -f

read -s -p "Tempel GitHub Token: " GH_TOKEN; echo ""
export GH_TOKEN

python3 - "$TAG" "$IS_PRE" <<'PY'
import json, os, subprocess, sys, time, urllib.request, urllib.error

tag = sys.argv[1]
is_pre = sys.argv[2] == "true"
tok = os.environ["GH_TOKEN"]
H = {
    "Authorization": f"Bearer {tok}",
    "Accept": "application/vnd.github+json",
    "X-GitHub-Api-Version": "2022-11-28",
    "User-Agent": "AnimeWidget-Termux",
}
repo = "aifuID/AnimeWidget"

def api(url):
    req = urllib.request.Request(url, headers=H)
    with urllib.request.urlopen(req) as r:
        return json.load(r)

# 1) Tunggu workflow tag selesai
run_id = None
conclusion = None
for _ in range(40):
    try:
        runs = api(f"https://api.github.com/repos/{repo}/actions/runs?event=push&head_branch={tag}&per_page=10").get("workflow_runs", [])
    except Exception:
        runs = []
    if runs:
        r = runs[0]
        run_id = r["id"]
        if r["status"] == "completed":
            conclusion = r["conclusion"]
            print(f"✔ Workflow tag {tag}: {conclusion} (run {run_id})")
            break
    print("⏳ Nunggu workflow tag selesai...")
    time.sleep(10)

if conclusion is None:
    print("❌ Timeout nunggu workflow.")
    sys.exit(1)

# 2) Kalau gagal -> simpan error log ke repo
if conclusion != "success":
    print("❌ Build gagal! Mengambil log error...")
    env = os.environ.copy()
    subprocess.run(["python3", "scripts/fetch_error_log.py", str(run_id), tag], env=env, check=False)
    subprocess.run(f'git add log/errors && git commit -m "docs: add Actions error log for {tag} [skip ci]" || true', shell=True)
    subprocess.run("git push origin main || true", shell=True)
    sys.exit(1)

# 3) Kalau sukses -> PATCH Release (Pre-release / Latest Stable)
body = open(f"release-notes/{tag}.md", encoding="utf-8").read()
rel = None
for _ in range(30):
    try:
        rel = api(f"https://api.github.com/repos/{repo}/releases/tags/{tag}")
        break
    except urllib.error.HTTPError as e:
        if e.code == 404:
            time.sleep(5)
        else:
            raise
if not rel:
    print("❌ Release tidak ditemukan.")
    sys.exit(1)

payload = json.dumps({
    "body": body,
    "prerelease": is_pre,
    "make_latest": "false" if is_pre else "true",
}).encode()
req2 = urllib.request.Request(
    f"https://api.github.com/repos/{repo}/releases/{rel['id']}",
    data=payload,
    headers={**H, "Content-Type": "application/json"},
    method="PATCH",
)
u = json.load(urllib.request.urlopen(req2))
print(f"✔ {tag} -> prerelease={u['prerelease']}")

# Kalau pre-release, pastikan stable terakhir tetap Latest
if is_pre:
    try:
        rels = api(f"https://api.github.com/repos/{repo}/releases?per_page=100")
        for cand in rels:
            t = cand.get("tag_name", "")
            if not cand.get("prerelease", False) and t != tag and t.count(".") == 1:
                p2 = json.dumps({"prerelease": False, "make_latest": "true"}).encode()
                req4 = urllib.request.Request(
                    f"https://api.github.com/repos/{repo}/releases/{cand['id']}",
                    data=p2,
                    headers={**H, "Content-Type": "application/json"},
                    method="PATCH",
                )
                st = json.load(urllib.request.urlopen(req4))
                print(f"✔ Latest Stable tetap: {st['tag_name']}")
                break
    except Exception as e:
        print("⚠ Gagal set latest stable:", e)
PY

unset GH_TOKEN
echo "✅ Rilis ${TAG} selesai otomatis (build + log + pre/stable + error log siap)!"
