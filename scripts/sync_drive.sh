#!/usr/bin/env bash
set -euo pipefail

MODE="${1:---termux}"
REMOTE="${RCLONE_REMOTE:-gdrive:AnimeWidget_Logs}"
RCLONE_ARGS=()
if [ -n "${RCLONE_CONFIG_PATH:-}" ]; then
  RCLONE_ARGS+=(--config "$RCLONE_CONFIG_PATH")
fi

if ! command -v rclone >/dev/null 2>&1; then
  echo ">> rclone tidak ditemukan, skip sync Drive."
  exit 0
fi

STAGE="$(mktemp -d "${TMPDIR:-/tmp}/aw_drive_sync.XXXXXX")"
trap 'rm -rf "$STAGE"' EXIT
mkdir -p "$STAGE/src_txt"

for f in AI_CONTEXT.md CHANGELOG.md RELEASE_NOTES.md docs/AI_HANDOFF.md; do
  [ -f "$f" ] && cp "$f" "$STAGE/$(basename "$f")"
done

copy_as_txt() {
  local src="$1"
  [ -f "$src" ] || return 0
  case "$src" in
    *.jks|*.b64|*keystore*|*local.properties*|*rclone.conf*|*.env*) return 0 ;;
  esac
  local rel="${src#./}"
  local dst="$STAGE/src_txt/${rel}.txt"
  mkdir -p "$(dirname "$dst")"
  cp "$src" "$dst"
}

for fixed in \
  build.gradle.kts \
  settings.gradle.kts \
  app/build.gradle.kts \
  app/src/main/AndroidManifest.xml \
  .github/workflows/build.yml \
  scripts/fetch_error_log.py \
  scripts/sync_drive.sh; do
  copy_as_txt "$fixed"
done

for dir in app/src/main/java app/src/main/res; do
  if [ -d "$dir" ]; then
    while IFS= read -r f; do
      copy_as_txt "$f"
    done < <(find "$dir" -type f \( -name '*.kt' -o -name '*.java' -o -name '*.xml' \))
  fi
done

if [ "$MODE" = "--ci" ]; then
  mkdir -p "$STAGE/ci_latest" "$STAGE/ci_history"
  MSG="${COMMIT_MSG:-$(git log -1 --pretty=%s 2>/dev/null || echo '')}"
  {
    echo "run_id=${GITHUB_RUN_ID:-unknown}"
    echo "run_number=${GITHUB_RUN_NUMBER:-unknown}"
    echo "ref=${GITHUB_REF:-unknown}"
    echo "sha=${GITHUB_SHA:-unknown}"
    echo "status=${JOB_STATUS:-unknown}"
    echo "time_utc=$(date -u '+%Y-%m-%d %H:%M:%S UTC')"
    echo "commit_msg=$MSG"
  } > "$STAGE/ci_latest/status.txt"

  if [ -f build_output.log ]; then
    cp build_output.log "$STAGE/ci_latest/build_output.log"
    grep -inE "e: file://|FAILURE:|FAILED|Unresolved reference|Type mismatch|redeclaration|duplicate|Exception|Caused by:|Execution failed|BUILD FAILED" build_output.log > "$STAGE/ci_latest/errors_only.txt" || true
    [ -s "$STAGE/ci_latest/errors_only.txt" ] || echo "(tidak ada baris error terdeteksi)" > "$STAGE/ci_latest/errors_only.txt"
    cp build_output.log "$STAGE/ci_history/run-${GITHUB_RUN_NUMBER:-0}-${GITHUB_RUN_ID:-0}-${JOB_STATUS:-unknown}.log"
  fi
else
  {
    echo "time_utc=$(date -u '+%Y-%m-%d %H:%M:%S UTC')"
    echo "branch=$(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo unknown)"
    echo "head_sha=$(git rev-parse --short HEAD 2>/dev/null || echo unknown)"
    echo "--- git status --short ---"
    git status --short 2>/dev/null || true
    echo "--- git log -n 10 ---"
    git log --oneline -n 10 2>/dev/null || true
  } > "$STAGE/termux_latest.txt"
fi

echo ">> Sync ke $REMOTE ($MODE) ..."
rclone "${RCLONE_ARGS[@]}" copy "$STAGE" "$REMOTE" --exclude "/src_txt/**" --fast-list
if [ -n "$(ls -A "$STAGE/src_txt" 2>/dev/null || true)" ]; then
  rclone "${RCLONE_ARGS[@]}" sync "$STAGE/src_txt" "$REMOTE/src_txt" --fast-list
fi
[ -d log ] && rclone "${RCLONE_ARGS[@]}" copy log/ "$REMOTE/log/" --fast-list --update
echo ">> Selesai sync ke $REMOTE!"
