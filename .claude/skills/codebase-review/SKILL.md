---
name: codebase-review
description: The Kubriko review sweep — an audit, by read-only area reviewers, of code that has already landed (the engine, a plugin, a tool, the Showcase, Kubriko Creator), which measures what got past the reads every landing gets, fixes the simple findings and plans the complex ones, and puts what let it through into a test or a check. Invoke this skill WHENEVER the user asks to review, audit, or sweep the codebase, an area, a platform, performance, stability, or structure, also before a release or launch, OR asks to execute, carry out, or land the plans in issues/. Not for reviewing a single diff or PR — that is /code-review.
---

# Codebase review sweeps

Every change to product code is read before it lands (`.githooks/land`, the `commit-messages` skill). A sweep audits that:
it reads code already on `main` from an angle no landing had. **Its report leads with the serious defects that got past the
landing reads**, each with the landing that let it through and the test or check that now holds it: many of them mean that
the landings are at fault, and that is what to mend.

**When to run:** at milestones only (a planned program finished, a major release) or when the owner asks.

## 1. Prepare

- Read the memory notes of earlier reviews (`MEMORY.md` lists them): what was found solid, disproven, or decided is not
  raised again.
- Choose the **angle** and the **budget** if the request leaves them open. The yield comes from a new angle (a platform
  barely run, failure injection, scale, low-end devices, the seams between parts), not from looking harder at the same
  code. A cap on time or tokens means fewer reviewers.
- Models: reviewers and fixers on the most capable one; matching text against code (section 5) on `sonnet` or `haiku`. A
  small mechanical job is done by yourself.

## 2. Find

- **Area reviewers in parallel**, one agent an area, all in one message, each told the commit, the angle, its files, what is
  settled, and to edit and build nothing. A finding is a scenario: an input or a sequence, the path through the code, the
  wrong outcome, and the platforms. Areas that work: the engine core; the plugins; the tools; the Showcase and its platform
  shells; the examples; and Kubriko Creator by its modules (`creator/CLAUDE.md` → Modules).
- **Verify each against `HEAD`** before anything is fixed: read the code again, and prove it with a failing test where one
  can. What does not hold is dropped, with a sentence why in the memory note.
- **Serious or minor**, as `landing.py`'s brief says; for the engine and the plugins an allocation or growing work in what
  runs every frame is serious.

## 3. Fix the simple, plan the complex

- **Group the findings by cause first.** Several in one class are one question about its design, and the design that
  invites them is what is changed.
- **Simple** is local, with one reasonable fix, no decision for the user, and no change to threading, timing, lifecycle, a
  file format, published API, or a contract between modules; it is fixed now, minor ones too. One that turns out otherwise is
  reverted and planned.
- **Complex** is everything else. It gets a plan, and is carried out only when the user says so: never roll from the
  review into it, unless the request asked for both.
- **A change of published API** (a signature, a default, a behaviour a consumer can observe) is asked first, with a
  recommendation, as is a file format, a product choice, or anything destructive. Before it, grep the known consumer
  (`../Tesselar`) for what changes, and trace the fix through the usage `documentation/*.md` and the KDoc examples promise:
  the headless flow of `documentation/TICK_SOURCE.md` was broken so once. The matching guide changes with it.
- The input that showed a defect enters the test of its area (`code-style`, Tests).
- One finding, one commit. **Each cause lands by itself through `.githooks/land`**: its readers are the check on the fixes,
  and the sweep has none of its own.
- Fixes may be written in parallel, one agent and one worktree a cause, but no two agents touch the same files, and each
  keeps its scratch files in a folder of its own and starts every command with `cd <its worktree> &&`: agents share the
  scratchpad, and one once committed into another's worktree through a script of the same name.

### Plans

- One file a finding in `issues/` (Kubriko Creator's in `creator/plan/`), named for the fix and self-contained: the problem
  with the quoted code, the fix with its recommended option, the tests, and every file it touches. A `README.md` beside them
  has the reviewed commit, the order, which plans share files, and the decisions awaiting the user. Plans of an earlier
  sweep still there are asked about first, and untracked ones never deleted.
- **Fresh agents challenge every plan before the report**: each API it names exists in that source set, and the fix holds
  in every caller, every documented usage, and beside the other plans, with the threads and ordering it introduces.
- Carrying one out starts once every decision has its answer and lands it as any change, its file deleted (`git rm`) in the
  same commit. One that proves wrong is left and reported, never improvised around. An agent takes at most five, three when
  they move files. After the last, `.githooks/gradle build` runs once, and an empty `issues/` is removed.

## 4. Refactoring sweeps

- No observable behaviour changes; a bug found on the way is a commit of its own.
- **A move in a published module is an API change too**: `code-style` → Files and packages says how such a file is split.
  Code that is not published (`app/`, `examples/`, Kubriko Creator, anything private or internal) moves freely.
- A move carries its tests, file annotations, script flags, and every reference in docs, `CLAUDE.md` files, and skills:
  search the whole repository for the old name, and compare the declarations before and after mechanically
  (`git diff --color-moved=dimmed-zebra`).

## 5. The CLAUDE.md files

One agent on a cheaper model checks only the `CLAUDE.md` files of the directories changed since the last sweep, and only for
false claims: `python3 .github/scripts/check_doc_names.py [paths…]` first, then a grep for each class, setting, or behaviour
named. What is false is fixed or dropped; a rule the code no longer follows is either the code's bug or the doc's. No
trimming and no reading of every file, unless the user asks.

## 6. Finish

- The memory note `<ordinal>-review.md`: date, range, and angle; the serious defects with the landing each got past
  (`git blame`; what landed before the gate existed is counted apart) and what holds it now; what was disproven and
  decided; what was not run or read.
- In the same note, the measure: serious defects in code the gate let through, over the landings since the last sweep, and
  the median minutes and rounds of a landing (`landing-log` in the git common directory: day, minutes, rounds, worktree).
  Where it has not fallen, the brief in `landing.py` or a test changes, never the wording of a rule.
- The report, in a few lines: that measure first, then the fixes, the plans with their open decisions (recommendation
  first), and what was not reached. Nothing is pushed or published,
  and no list of hand checks is left.

## Checks beyond the landing's

A landing compiles the desktop alone. A change to another platform's source sets compiles that one too, with
`.githooks/gradle :<module>:build` (or `:app:android:assembleDebug`, `:app:web:compileKotlinWasmJs` for the app's own), and
one to published API runs `checkKotlinAbi`, and one to the web bridge
`node engine/src/webMain/checkTriangleBridge.mjs`. Nothing measured (a build time, a benchmark) shares the machine with a build. A
KGP "FqNames can't be derived from DirtyData" error is a stale incremental cache, not a code error: rerun, with
`-Pkotlin.incremental=false` if it repeats.
