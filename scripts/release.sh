#!/data/data/com.termux/files/usr/bin/bash
set -e
cd "$(dirname "$0")/.."

TAG="${1:-}"
if [ -z "$TAG" ]; then
  echo "Pemakaian: ./scripts/release.sh v1.1.8"
  exit 1
fi
VER="${TAG#v}"
DATE_STR="$(date '+%Y-%m-%d %H:%M')"

# Deteksi Pre-release vs Stable:
# - vX.Y (2 segmen) atau tidak ada pre/beta/rc => Stable
# - vX.Y.Z (3 segmen) atau mengandung pre/beta/rc => Pre-release
IS_PRE="true"
if [[ "$TAG" =~ ^v[0-9]+\.[0-9]+$ ]]; then
  IS_PRE="false"
elif [[ "$TAG" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || [[ "$TAG" == *pre* ]] || [[ "$TAG" == *beta* ]] || [[ "$TAG" == *rc* ]]; then
  IS_PRE="true"
else
  IS_PRE="false"
fi

echo "▶ Rilis $TAG | mode: $([ "$IS_PRE" = "true" ] && echo Pre-release || echo Stable)"

# Bump versionName & versionCode otomatis
python3 - "$VER" <<'PY'
import re, sys
ver = sys.argv[1]
p = "app/build.gradle.kts"
s = open(p, encoding="utf-8").read()
s = re.sub(r'(versionName\s*=?\s*)"[^"]+"', rf'\1"{ver}"', s)
def inc(m):
    return f"{m.group(1)}{int(m.group(2)) + 1}"
s = re.sub(r'(versionCode\s*=?\s*)(\d+)', inc, s)
open(p, "w", encoding="utf-8").write(s)
print("✔ versionCode/versionName di-bump ke", ver)
PY

# Pastikan file release notes & log ada
mkdir -p release-notes log
if [ ! -f "release-notes/${TAG}.md" ]; then
  echo "🎆 **Anime HUD Widget — ${TAG}**" > "release-notes/${TAG}.md"
fi
cp "release-notes/${TAG}.md" "log/${TAG}.md"

# Tambahkan entri baru di atas log/CHANGELOG.md
if [ -f log/CHANGELOG.md ] && ! grep -q "## ${TAG}" log/CHANGELOG.md; then
  { echo "## ${TAG} ($([ "$IS_PRE" = "true" ] && echo "Pre-release" || echo "Stable"))"; cat "log/${TAG}.md"; echo ""; echo ""; cat log/CHANGELOG.md; } > log/CHANGELOG.tmp && mv log/CHANGELOG.tmp log/CHANGELOG.md
fi

# Commit & push main + tag (dua workflow tetap jalan)
git add -A
git commit -m "release: ${TAG}" || true
git push origin main

git tag -d "$TAG" 2>/dev/null || true
git push origin ":refs/tags/${TAG}" 2>/dev/null || true
git tag "$TAG"
git push origin "$TAG" -f

# Tunggu workflow tag selesai, lalu set Release/Pre-release + body otomatis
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

# 1) Tunggu workflow tag selesai
run_id = None
for _ in range(40):
    req = urllib.request.Request(
        f"https://api.github.com/repos/{repo}/actions/runs?event=push&head_branch={tag}&per_page=5",
        headers=H,
    )
    runs = json.load(urllib.request.urlopen(req)).get("workflow_runs", [])
    if runs:
        r = runs[0]
        run_id = r["id"]
        if r["status"] == "completed":
            print(f"✔ Workflow tag {tag} selesai: {r['conclusion']}")
            if r["conclusion"] != "success":
                print("❌ Build gagal, release tidak dipatch.")
                sys.exit(1)
            break
    print("⏳ Nunggu workflow tag selesai...")
    time.sleep(10)
else:
    print("❌ Timeout nunggu workflow.")
    sys.exit(1)

# 2) Tunggu Release muncul, lalu PATCH body + flag pre-release
body = open(f"release-notes/{tag}.md", encoding="utf-8").read()
rel = None
for _ in range(30):
    try:
        req = urllib.request.Request(f"https://api.github.com/repos/{repo}/releases/tags/{tag}", headers=H)
        rel = json.load(urllib.request.urlopen(req))
        break
    except urllib.error.HTTPError as e:
        if e.code == 404:
            print("⏳ Release belum muncul...")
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
print(f"✔ {tag} -> prerelease={u['prerelease']} | latest={u.get('make_latest')}")

# Kalau pre-release, pastikan stable terakhir tetap Latest
if is_pre:
    try:
        req3 = urllib.request.Request(f"https://api.github.com/repos/{repo}/releases?per_page=100", headers=H)
        rels = json.load(urllib.request.urlopen(req3))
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
echo "✅ Rilis ${TAG} selesai otomatis (build + log + pre/stable flag)!"
