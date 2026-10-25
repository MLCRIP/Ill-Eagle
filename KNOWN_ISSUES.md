# Ill Eagle — Known Issues & Limitations

This document tracks observed bugs, unverified behaviours, and intentional limitations in Ill Eagle. It is maintained alongside the source code so it can be read locally and on GitHub.

Last reviewed: 23 October 2026

## Confirmed observations / limitations

### IE-001 — Uncommitted final word may not be transformed when an app's Send button is tapped

- **Status:** Known limitation; low priority
- **Observed on:** Samsung Android phone, ChatGPT app, Ill Eagle debug v0.0.0.0.3, Milestone 7 test ruleset
- **Reproduction:** Type `Heavy traffic jam`, without pressing Space after `jam`, then tap ChatGPT's on-screen Send button.
- **Observed:** `Heavy traffic jam` is sent unchanged.
- **Comparison:** Pressing Space after `jam` produces `Heavy traffic extra thick jam`.
- **Likely explanation (not yet verified in code):** The app submits text while the last word is still being composed, bypassing Ill Eagle's ordinary word-commit transformation path.
- **Decision:** Acceptable missed opportunity for Alpha 1. Do not implement app-specific submission workarounds unless a broader typing issue is demonstrated.

### IE-002 — Retrospective replacements may be skipped after editing committed text

- **Status:** Intentional conservative safety behaviour
- **Observed:** If already committed text is deleted and retyped, Ill Eagle can clear context history and miss a previously available context match.
- **Reason:** Avoid rewriting text based on stale history after user edits.
- **Decision:** Missed opportunities are acceptable; text integrity is more important than triggering every rule.

### IE-003 — Retrospective changes need an unchanged editor-text match

- **Status:** Intentional safety behaviour
- **Behaviour:** If cursor movement or manual edits make the expected text differ from the actual editor content, the engine skips the retrospective replacement.
- **Decision:** Keep strict editor verification. Do not weaken it just to increase the number of transformations.

## Testing / investigation backlog

### IE-004 — 17 failing tests in the inherited full test suite

- **Status:** Existing baseline failures; not attributed to the Ill Eagle identity/licensing changes
- **Evidence:** 203 tests ran; 17 failed. The same 17 named tests also failed on earlier commit `d32e3f1` in a temporary worktree.
- **Reported groups:** 6 input, 4 parser/layout, 5 network-link/TLS, 1 Hangul, 1 emoji.
- **Engine-specific suite:** 32/32 passing as of Milestone 8 Step 2.
- **Next action:** Investigate when relevant, without hiding or deleting failing tests merely to get a green result.

### IE-005 — Leftover HeliBoard title in main settings

- **Status:** Verify in latest installed build
- **Observed previously:** Main settings header displayed `HeliBoard Settings` although About and rule settings were branded Ill Eagle.
- **Next action:** Confirm whether still present and, if so, change only the user-visible text to `Ill Eagle Settings`.

### IE-006 — Build/version and backup workflow needs a complete end-to-end check

- **Status:** Verification outstanding
- **Observed:** About showed incrementing versions through `v0.0.0.0.3`.
- **Next action:** Verify that a testing build consistently pairs embedded version name, Android versionCode, APK filename, source revision and distinct source/development backups. A source ZIP copied to another filename is not a full development backup.

## Project decisions, not bugs

- **Missed transformations are acceptable.** Ill Eagle is designed to prioritise safe typing over capturing every possible rule opportunity.
- **Context matching is bounded.** The engine uses limited, RAM-only word/sentence history rather than examining an entire document.
- **Sentence boundaries and context resets are intentional.** They reduce unwanted changes across unrelated text.
- **No typing recorder.** Keystroke/edit history capture is deliberately excluded from Ill Eagle.

## New issue template

When adding an entry, use:

```
### IE-XXX — Short title
- Status: Confirmed bug / Needs reproduction / Known limitation / Fixed
- Build and device:
- Active ruleset and relevant switches:
- Steps to reproduce:
- Expected:
- Actual:
- Severity / decision:
- Related commit or GitHub Issue (if applicable):
```

For confirmed bugs needing discussion, an optional GitHub Issue may be opened and linked here. GitHub Issues are separate from this locally tracked Markdown file.
