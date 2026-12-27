# AI Handoff — Anime HUD Widget

## Start a New AI Session (Copy-Paste Prompt)
Read AI_CONTEXT.md, log/CHANGELOG.md, and log/errors/INDEX.md in this repo first.
Then help me fix/add: [describe bug/feature].
Follow the release script and do not repeat past pitfalls.

## Quick Workflow
1. Read AI_CONTEXT.md
2. Check log/CHANGELOG.md (newest on top)
3. Check log/errors/INDEX.md if Actions failed
4. Fix code -> validate XML
5. Release:
   ./scripts/release.sh v1.1.9 (Pre-release)
   ./scripts/release.sh v1.2 (Stable)

## Manual Error Log Fetch
read -s -p "GitHub Token: " GH_TOKEN; echo ""
export GH_TOKEN
python3 scripts/fetch_error_log.py <RUN_ID> <TAG>
unset GH_TOKEN

## Rules
- Never change keystore/secrets.
- Keep logs stacked in log/CHANGELOG.md.
- Changelog/release notes must be English.
- Stable (v1.1) vs Pre-release (v1.x.y) OTA channels never mix.
