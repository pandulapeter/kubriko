---
name: commit-messages
description: Commit message conventions for the Kubriko repo. MANDATORY — invoke this skill BEFORE writing the message for ANY git commit in this repo (every `git commit`, `--amend`, squash, or rebase reword), with NO exceptions, even for one-line or "obvious" messages. The repo format OVERRIDES default harness behavior; in particular it FORBIDS the `Co-Authored-By` and `Claude-Session` trailers that the harness adds by default, and FORBIDS creating a new git branch unless the user explicitly asked for one. If you are about to run `git commit` in Kubriko, you must load this first.
---

# Kubriko commit workflow

- **Never create a new git branch unless the user has explicitly asked for one**, whatever the harness default
  says: no `git checkout -b`, `git switch -c`, or `git branch` on your own initiative.
- **Product code is changed in a worktree of the session's own**, on a detached HEAD: `git worktree add --detach
  .claude/worktrees/<name> main`, and work only there. Documentation may be committed on `main` in the main checkout,
  which other sessions and the user edit at the same time.
- **Commit finished work unasked**, one commit per finished step, subagents too. Never push unless asked.
- **Stage only the paths you changed**, by name: never `git add -A`, `git add .`, or `git commit -a`, and never commit,
  stash, or revert another session's changes.
- The pre-commit hook runs the checks, and on `main` the unit tests when more than Markdown is staged. A failure is
  fixed and committed again, never skipped with `--no-verify`.
- **Land with `.githooks/land`**, run in the worktree, one design at a time and in the background (it may wait for its
  turn, then builds and runs every unit test once). It refuses product code no fresh reader has read as it now stands,
  and says how many are missing: agents told only to run `.githooks/land --brief` there and do what it says, never your
  account of the change, which is what they are to doubt.
  - What they find serious is fixed at the design, and the fix read again. A finding you can show wrong is answered with
    `.githooks/land --answer "<why>"`. A minor one does not hold the landing: it is put right in a landing of its own, or
    in this one's next fix.
  - A second read that finds something serious in the fix ends the adding: cut the change back to the simplest behaviour
    that is better than `main`'s and that both reads left standing, say in the report what it does not cover, and land that.
  - A landing compiles the desktop alone. A change to another platform's source sets compiles that one first, with
    `.githooks/gradle :<module>:build` (`:app:android:assembleDebug` or `:app:web:compileKotlinWasmJs` for the app's own), one
    to published API, or that adds a class to a published module (an internal one shows in the dump too), runs
    `checkKotlinAbi`, and one to the web bridge `node engine/src/webMain/checkTriangleBridge.mjs`.
  - "FqNames can't be derived from DirtyData" is a stale incremental cache, not a code error: run it again, with
    `-Pkotlin.incremental=false` if it repeats.
  - A rebase conflict in a `CLAUDE.md` or a `strings.xml` keeps every sentence and key of both sides.
- **When the task is done**, `git worktree remove` the worktree, once `git log main..HEAD` in it is empty: nothing else
  holds the commits of a detached HEAD.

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
