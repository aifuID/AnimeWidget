#!/data/data/com.termux/files/usr/bin/bash
set -e
cd "$(dirname "$0")/.."

TAG="${1:-}"
if [ -z "$TAG" ]; then
  echo "Pemakaian: ./scripts/release.sh v1.1.8"
  exit 1
fi
VER="${TAG#v}"

# Deteksi Pre-release vs Stable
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

mkdir -p release-notes log
if [ ! -f "release-notes/${TAG}.md" ]; then
  echo "🎆 **Anime HUD Widget — ${TAG}**" > "release-notes/${TAG}.md"
fi
cp "release-notes/${TAG}.md" "log/${TAG}.md"

# NUMpuk ke log/CHANGELOG.md (prepend di atas, tidak menghapus versi lama)
python3 - "$TAG" "$IS_PRE" <<'PY'
import sys
tag, is_pre = sys.argv[1], sys.argv[2] == "true"
entry_title = f"## {tag} ({'Pre-release' if is_pre else 'Stable'})"
note = open(f"log/{tag}.md", encoding="utf-8").read().strip()
note = re.sub(r'^#+\s*.*\n?', '', note, count=1).strip() if 're' in globals() else note
entry = f"{entry_title}\n{note}\n\n---\n\n"

path = "log/CHANGELOG.md"
if not os.path.exists(path):
    content = "# Anime HUD Widget — Cumulative Changelog & Fix Log\n\n" + entry
else:
    content = open(path, encoding="utf-8").read()
    if f"## {tag}" not in content:
        # sisipkan setelah header deskripsi
        marker = "Previous versions are kept intact.\n\n"
        if marker in content:
            head, tail = content.split(marker, 1)
            content = head + marker + entry + tail
        else:
            content = content.rstrip() + "\n\n---\n\n" + entry

with open(path, "w", encoding="utf-8") as f:
    f.write(content)
print("✔ log/CHANGELOG.md updated (stacked, old versions kept)")
PY

# Commit & push main + tag (2 workflow tetap jalan)
git add -A
git commit -m "release: ${TAG}" || true
git push origin main

git tag -d "$TAG" 2>/dev/null || true
git push origin ":refs/tags/${TAG}" 2>/dev/null || true
git tag "$TAG"
git push origin "$TAG" -f

# Tunggu build tag selesai + PATCH Pre-release / Latest Stable otomatis
read -s -p "Tempel GitHub Token: " GH_TOKEN; echo ""
export GH_TOKEN
python3 - "$TAG" "$IS_PRE" <<'PY'
import json, os, sys, time, urllib.request, urllib.error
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

for _ in range(40):
    req = urllib.request.Request(
        f"https://api.github.com/repos/{repo}/actions/runs?event=push&head_branch={tag}&per_page=5",
        headers=H,
    )
    runs = json.load(urllib.request.urlopen(req)).get("workflow_runs", [])
    if runs and runs[0]["status"] == "completed":
        print(f"✔ Workflow tag {tag}: {runs[0]['conclusion']}")
        if runs[0]["conclusion"] != "success":
            sys.exit(1)
        break
    print("⏳ Nunggu workflow tag selesai...")
    time.sleep(10)
else:
    print("❌ Timeout")
    sys.exit(1)

body = open(f"release-notes/{tag}.md", encoding="utf-8").read()
rel = None
for _ in range(30):
    try:
        req = urllib.request.Request(f"https://api.github.com/repos/{repo}/releases/tags/{tag}", headers=H)
        rel = json.load(urllib.request.urlopen(req))
        break
    except urllib.error.HTTPError as e:
        if e.code == 404:
            time.sleep(5)
        else:
            raise

if rel:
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
PY
unset GH_TOKEN
echo "✅ Rilis ${TAG} selesai otomatis!"
