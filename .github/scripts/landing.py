# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Knows whether the product code of a change (what a worktree has committed on top of main) has been read, as it now
stands, by someone who did not write it. Run by .githooks/land, in that worktree.

A read is a line in a file every worktree of the clone shares: the two commits between which the reader read, and what
came of it. Replaying what was read onto the commit the change now starts from, and counting the lines of product code in
which the change differs from that, tells what it is worth now, whatever was rebased meanwhile: with none, it is of the
change as it stands, with a few, what changed since is a fix, and with many, it was read by nobody (missing). This makes
a read impossible to forget, not to forge.

`--brief` prints what a reader is to do, `--read` records it, `--answer "<why>"` is the author's to a finding that is
wrong, and `--check` exits 1 while something is missing. `--commit` is the pre-commit hook's, and `--hook` the Claude Code
hook's before a shell command: main moves only by landing or to what is on origin, and a build waits for its turn.
"""

import json
import os
import re
import subprocess
import sys

PRODUCT = re.compile(r"\.(kt|swift|js|cjs|mjs|html|pro|plist|xcprivacy|entitlements|template)$|/AndroidManifest\.xml$|/src/main/resources/.*\.kts$|/composeResources/files/.*\.json$")
NOT_PRODUCT = re.compile(r"(^|/)src/(\w*Test|test|testFixtures)/|^(\.github|gradle|documentation)/|^(tools/test-fixtures|creator/fixture-|examples/test-)")
# Up to this many changed lines a change, or what became of one since, is small, as half the commits were in December 2026.
SMALL = 60
# Reads of changes still under way, each of which takes tens of milliseconds to replay.
LATEST = 60

# Where a command starts, after any variables and commands that run another.
START = r"""
    (?: ^ | [;&|({`\n] | \bsh\s+-c\s+["'] ) \s*
    (?: \w+=(?: \$\([^)]*\) | "[^"]*" | '[^']*' | [^\s"';&|] )*\s+
      | (?: nohup | time | exec | command | if | then | do | ! | env | sh | bash | nice | caffeinate | timeout ) \s+ (?: -\S+\s+ | \d+\w?\s+ )*
    )*
"""
BARE_BUILD = re.compile(START + r"""["']? [^\s"';&|()=]* \bgradlew(?:\.bat)? ["']? (?= \s | ["')] | $ )""", re.VERBOSE)
WORD = r"""(?: "[^"]*" | '[^']*' | [^\s;&|"'] )+"""
MOVE = re.compile(START + rf"""(?: \S*/)?git ((?: \s+(?: -[cC]\s+{WORD} | -\S+ ))*) \s+(merge|pull|rebase|reset|cherry-pick|revert)
    (?![\w-]) ((?: "[^"]*" | '[^']*' | [^;&|\n"'] )*)""", re.VERBOSE)
CHANGED_FOLDER, GIVEN_FOLDER = (re.compile(rf"{option}\s+({WORD})", re.VERBOSE) for option in (r"\bcd", r"\s-C"))
REDIRECTION = re.compile(r"\d*>>?(?:&\d|\s*[^\s;&|]+)|\\\n")
# What a command writes to a file is no command.
HERE_DOCUMENT = re.compile(r"""<<-?\s*(["']?)(\w+)\1.*?^\s*\2$""", re.DOTALL | re.MULTILINE)

UNQUEUED = """Build with .githooks/gradle <tasks> in place of ./gradlew: it waits for its turn among all sessions. While working, build the
touched modules and run their tests; .githooks/land runs the whole once. Only what keeps running goes around the queue:
KUBRIKO_UNQUEUED=1 ./gradlew <task>."""
UNREAD = """Product code reaches main one way: made, a revert too, in a worktree (git worktree add --detach .claude/worktrees/<name>
main) and landed there with .githooks/land (commit-messages skill). What is changed here moves with: git diff HEAD --binary
-- <your paths> | git -C <worktree> apply, new files copied. In another checkout, write its path out for git -C."""

BRIEF = """You did not write this change, and it is about to reach the games built on this library, the Showcase app's players, and
Kubriko Creator's users, on Android, iOS, macOS, Windows, Linux, and the web. Break it: find an input, or a sequence of
what a game, a user, or the system does, that ends in a wrong outcome.

The change:   git -C {top} diff {base} {head} -- . ':(exclude)*.md'
The tree:     {top} (read all of every class it changes, their callers, and the nearest CLAUDE.md; edit nothing, and build nothing)
{earlier}
Report scenarios only, each with the input or the sequence, the path through the code, the wrong outcome, and whether it is
serious:
- work lost or damaged (a project Kubriko Creator edits, a saved game), a crash, or someone stuck;
- a game built on the last release that no longer compiles, or meets another behaviour than the KDoc and documentation/
  promise, unless the commits say that this is meant;
- an allocation, or work growing with the scene, added to what runs every frame (root CLAUDE.md, Performance), whichever
  platform: name the call per frame and what it costs, and whether an allocation test runs that path;
- for something people plausibly do, an outcome worse than main's today: name what they do, and what main does there.
All else is minor. Report also a second mechanism beside one that did the job, a test that would pass with its defect in
place, a new kind of input that did not enter the randomized test of its area, and, under creator/, what misses its
Definition of done (creator/CLAUDE.md). Name what you could not settle by reading.

Then record the read, with `found` if anything is serious and `clear` if not:
  cd {top} && .githooks/land --read {reader} {base} {head} clear|found "<one line>"
"""


def git(*arguments):
    return subprocess.run(["git", *arguments], check=True, capture_output=True, text=True, errors="replace").stdout


def is_product(path):
    return bool(PRODUCT.search(path)) and not NOT_PRODUCT.search(path)


def product_lines(before, after):
    """The lines of product code added or taken out between two trees, a binary file counting as one."""
    lines = 0
    for entry in git("diff", "--numstat", "--no-renames", "-z", before, after).split("\0"):
        if entry:
            added, removed, path = entry.split("\t", 2)
            if is_product(path):
                # At least one, so that a change of mode alone is a change.
                lines += max(1, int(added) + int(removed)) if added != "-" else 1
    return lines


def replayed(read_base, read_head, base):
    """The tree of what was read, brought onto the commit the change starts from now, or None where the commits are gone. A
    conflict leaves its marks in the tree, so that the file it is in counts as unread, and every other as read."""
    result = subprocess.run(
        ["git", "merge-tree", "--write-tree", f"--merge-base={read_base}", base, read_head], capture_output=True, text=True,
    )
    return result.stdout.split("\n")[0] if result.returncode < 2 else None


def reads_file():
    return os.path.join(git("rev-parse", "--path-format=absolute", "--git-common-dir").strip(), "landing-reads")


def judged_reads(base, head):
    """Every read recorded, as (lines read by nobody since, commit read, reader, verdict, summary), the last one last."""
    try:
        with open(reads_file(), encoding="utf-8") as file:
            lines = file.read().splitlines()[-LATEST:]
    except FileNotFoundError:
        return []
    unread = {}
    reads = []
    for line in lines:
        read_base, read_head, *read = line.split(" ", 4)
        if (read_base, read_head) not in unread:
            tree = replayed(read_base, read_head, base)
            unread[read_base, read_head] = product_lines(tree, head) if tree else None
        if unread[read_base, read_head] is not None:
            reads.append((unread[read_base, read_head], read_head, *read))
    return reads


def open_findings(exact):
    """What was found in the change as it stands and not answered since: an answer is to all found before it, never after."""
    found = []
    for verdict, summary in exact:
        if verdict == "answered":
            found = []
        elif verdict == "found":
            found.append(summary)
    return found


def missing(lines, reads):
    """What a change of so many lines of product code still lacks, or an empty string: one reader, or two if it is not small,
    of it as it stands but for a few lines, one of them having read exactly that and found nothing, and no open finding."""
    if not lines:
        return ""
    # A read of another change, or of one that has landed, leaves at least the whole of this one unread.
    near = {read[2] for read in reads if read[0] <= SMALL and read[3] != "answered"}
    exact = [read[3:] for read in reads if not read[0]]
    found = open_findings(exact)
    if found:
        return "A reader found: " + "; ".join(found) + ". Fix it, or answer what is wrong with .githooks/land --answer \"<why>\"."
    readers = max((1 if lines <= SMALL else 2) - len(near), 0 if any(verdict == "clear" for verdict, _ in exact) else 1)
    if not readers:
        return ""
    return (f"Its {lines} lines of product code lack {readers} read{'s' if readers > 1 else ''} as they now stand. Start "
            f"{'two fresh agents, apart' if readers > 1 else 'a fresh agent'}, told only to run `.githooks/land --brief` in "
            "this worktree and do what it says.")


def change():
    return git("merge-base", "main", "HEAD").strip(), git("rev-parse", "HEAD").strip()


def builds_bare(command):
    return "KUBRIKO_UNQUEUED=1" not in command and bool(BARE_BUILD.search(HERE_DOCUMENT.sub("", command)))


def moves_main(command, folder):
    """Whether a shell command, run in a folder, would move the main checkout's main to anything but what is on origin."""
    command = REDIRECTION.sub(" ", HERE_DOCUMENT.sub("", command))
    for match in MOVE.finditer(command):
        there = folder
        for step in CHANGED_FOLDER.findall(command[:match.start(2)]) + GIVEN_FOLDER.findall(match[1]):
            there = os.path.join(there, os.path.expanduser(step.strip("\"'")))
        # What a folder that cannot be told is, a variable's, is taken to be the main checkout.
        if os.path.isdir(there):
            asked = ("rev-parse", "--path-format=absolute", "--git-dir", "--git-common-dir", "--symbolic-full-name", "HEAD")
            found = subprocess.run(["git", "-C", there, *asked], capture_output=True, text=True).stdout.split("\n")
            if (len(found) < 3 or found[0] != found[1] or not os.path.exists(os.path.join(found[1], "..", ".githooks", "land"))
                    or found[2] != "refs/heads/main" and not re.search(r"\b(checkout|switch)\b", command)):
                continue
        words = re.sub(r"\s(-m|-X|-s|--message)\s+" + WORD, " ", match[3], flags=re.VERBOSE).rstrip(" )}`").split()
        sources = [word.strip("\"'") for word in words if word[0] != "-" or word == "--"]
        first = sources[0] if sources else "HEAD" if match[2] == "reset" else "origin"
        from_origin = first == "origin" if match[2] == "pull" else all(word.split("/")[0] == "origin" for word in sources)
        stays = match[2] == "reset" and (first in ("HEAD", "--") or os.path.exists(os.path.join(there, first)))
        if not (from_origin and match[2] != "revert" or stays or {"--continue", "--abort", "--skip"} & set(words)):
            return True
    return False


def brief():
    base, head = change()
    lines = product_lines(base, head)
    own = git("rev-list", f"{base}..{head}").split()
    # Not what another reader made of this very state: the two are to read apart.
    near = [read for read in judged_reads(base, head) if read[0] and (read[0] < min(lines, SMALL + 1) or read[1] in own)]
    top = git("rev-parse", "--show-toplevel").strip()
    earlier = ""
    if near:
        earlier = f"Read before, but for {near[-1][0]} lines: git -C {top} diff {near[-1][1]} {head} (after a rebase with what main brought)\n"
        found = "; ".join(summary for *_, verdict, summary in near if verdict == "found") or "nothing serious"
        earlier += f"Found then, and to be gone now with nothing new broken by the fix: {found}\n"
    return BRIEF.format(top=top, base=base, head=head, earlier=earlier, reader=os.urandom(4).hex())


def record(reader, base, head, verdict, summary):
    base, head = (git("rev-parse", "--verify", f"{commit}^{{commit}}").strip() for commit in (base, head))
    with open(reads_file(), "a", encoding="utf-8") as file:
        file.write(f"{base} {head} {reader} {verdict} {' '.join(summary.split()) or '-'}\n")


def main(arguments):
    if arguments == ["--hook"]:
        event = json.load(sys.stdin)
        command = (event.get("tool_input") or {}).get("command") or ""
        if builds_bare(command) and not os.environ.get("CI"):
            print(UNQUEUED, file=sys.stderr)
        elif moves_main(command, event.get("cwd") or "."):
            print(UNREAD, file=sys.stderr)
        else:
            return 0
        return 2
    elif arguments == ["--commit"]:
        merges_origin = subprocess.run(["git", "merge-base", "--is-ancestor", "MERGE_HEAD", "refs/remotes/origin/main"], capture_output=True)
        if merges_origin.returncode and product_lines("HEAD", git("write-tree").strip()):
            print(UNREAD, file=sys.stderr)
            return 1
    elif arguments == ["--brief"]:
        print(brief())
    elif arguments[:1] == ["--read"] and len(arguments) == 6 and arguments[4] in ("clear", "found"):
        record(*arguments[1:])
    elif arguments[:1] == ["--answer"] and len(arguments) == 2:
        base, head = change()
        found = open_findings([read[3:] for read in judged_reads(base, head) if not read[0]])
        if found:
            record("author", base, head, "answered", arguments[1])
        print("Answered: " + "; ".join(found) if found else "Nothing is open in the change as it stands.")
    elif arguments == ["--check"]:
        base, head = change()
        lack = missing(product_lines(base, head), judged_reads(base, head))
        if lack:
            print(lack, file=sys.stderr)
            return 1
    else:
        print(__doc__, file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
