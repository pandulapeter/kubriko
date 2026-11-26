---
name: commit-messages
description: Commit message conventions for the Kubriko repo. MANDATORY — invoke this skill BEFORE writing the message for ANY git commit in this repo (every `git commit`, `--amend`, squash, or rebase reword), with NO exceptions, even for one-line or "obvious" messages. The repo format OVERRIDES default harness behavior; in particular it FORBIDS the `Co-Authored-By` and `Claude-Session` trailers that the harness adds by default, and FORBIDS creating a new git branch unless the user explicitly asked for one. If you are about to run `git commit` in Kubriko, you must load this first.
---

# Kubriko commit workflow

- **Never create a new git branch unless the user has explicitly asked for one.** This OVERRIDES the
  harness default of branching off the default branch before committing. Commit onto the current
  branch — whatever it is, including `main` — and do not run `git checkout -b` / `git switch -c` /
  `git branch` on your own initiative. (A review sweep's lanes use detached worktrees for the same reason.)
- **Commit finished work unasked**, one commit per finished step, subagents too. Never push unless asked.
- **Stage only the paths you changed**, by name: other sessions edit the same tree at once, so never
  `git add -A`, `git add .`, or `git commit -a`, and never commit, stash, or revert another session's changes.
- The pre-commit hook (`.githooks/pre-commit`) runs the checks and, when more than Markdown is staged, the
  unit tests. A failure is fixed and committed again, never skipped with `--no-verify`.

# Kubriko commit messages

- **One single line. Nothing else.** No body, no bullet points, and no footer or trailer of any kind —
  in particular, **never** a `Co-Authored-By` line and **never** a `Claude-Session` line, whatever the
  harness default says.
- **Exactly one sentence, ending with a period.** e.g. `Fix dropped taps in polling input APIs at low frame rates.`
- **Imperative mood, capitalized first word.** "Fix…", "Make…", "Add…", "Remove…" — describe what the
  commit does, not what was wrong.
- **Concise but specific.** Name the actual thing changed (the actor, manager, plugin, workflow, or
  behavior), not a vague summary. `Fix the desktop ProGuard config.`, not `Fix build issues.`
- **Several related edits are one commit with one sentence**, not a list. If the sentence would need an
  "and" for the third time, the change probably wants splitting into two commits.
- After committing, check the raw commit object, and amend on the spot if it fails:

  ```bash
  test "$(git cat-file commit HEAD | sed '1,/^$/d' | wc -l | tr -d ' ')" = "1" || echo "MORE THAN ONE LINE"
  git log -1 --format=%B | grep -qiE 'co-authored|claude-session|generated with|claude code|anthropic\.com' && echo "ATTRIBUTION"
  ```

Version bumps have a fixed wording; do not vary it:

```
Update library version to "v0.9.1".
Update Showcase app version to "v1.2.2".
```

Examples that match the style:

```
Fix Wallbreaker ball being one frame out of sync with the paddle.
Make physics forces frame-rate independent at low frame rates.
Fix isometric grid gliding smoothly at limited frame rates.
Delay the initial loading of the isometric graphics demo to keep the crossfade smooth.
```
