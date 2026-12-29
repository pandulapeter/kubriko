#!/usr/bin/env python3
# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""Tests of .githooks with the queue they wait in, over a wrapper that only writes when it runs, named by its first task."""

import os
import shutil
import subprocess
import tempfile
import time
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
WRAPPER = """#!/bin/sh
name=$1
[ "$name" != spotlessCheck ] || name=$(basename "$PWD")
echo "start $name" >> "$LOG"
while [ -e "$HOLD-$name" ]; do sleep 0.05; done
echo "end $name" >> "$LOG"
"""


class CloneTest(unittest.TestCase):
    """A clone in a temporary folder with this one's hooks and scripts."""

    def setUp(self):
        self.folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.folder, ignore_errors=True)
        self.main = os.path.join(self.folder, "main")
        self.log = os.path.join(self.folder, "log")
        self.hold = os.path.join(self.folder, "hold")
        shutil.copytree(os.path.join(ROOT, ".githooks"), os.path.join(self.main, ".githooks"))
        shutil.copytree(os.path.join(ROOT, ".github", "scripts"), os.path.join(self.main, ".github", "scripts"),
                        ignore=shutil.ignore_patterns("test_*", "__pycache__"))
        self.write(os.path.join(self.main, "gradlew"), WRAPPER)
        self.environment = {
            **{name: value for name, value in os.environ.items() if not name.startswith(("GIT_", "KUBRIKO_"))},
            "LOG": self.log, "HOLD": self.hold, "KUBRIKO_QUEUE_POLL": "0.05", "CLAUDECODE": "1",
            "GIT_AUTHOR_NAME": "a", "GIT_AUTHOR_EMAIL": "a@a", "GIT_COMMITTER_NAME": "a", "GIT_COMMITTER_EMAIL": "a@a",
        }
        self.git("init", "-q", "-b", "main")
        self.git("add", ".")
        self.git("commit", "-q", "-m", "base")
        self.git("config", "core.hooksPath", ".githooks")

    def write(self, path, text):
        with open(path, "w", encoding="utf-8") as file:
            file.write(text)
        os.chmod(path, 0o755)

    def git(self, *arguments, folder=None):
        return subprocess.run(["git", *arguments], cwd=folder or self.main, env=self.environment, check=True,
                              capture_output=True, text=True).stdout

    def worktree(self, name, path=None):
        """A worktree with a file committed: a text, which lands unread but not unbuilt, unless a path is given."""
        folder = os.path.join(self.folder, name)
        self.git("worktree", "add", "-q", "--detach", folder)
        self.commit(folder, path or f"{name}.txt", name)
        return folder

    def commit(self, folder, path, text):
        os.makedirs(os.path.dirname(os.path.join(folder, path)), exist_ok=True)
        self.write(os.path.join(folder, path), text)
        self.git("add", path, folder=folder)
        self.git("commit", "-q", "-m", path, folder=folder)

    def start(self, folder, *command):
        process = subprocess.Popen(command, cwd=folder, env=self.environment, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        self.addCleanup(process.wait)
        self.addCleanup(process.kill)
        return process

    def held(self, name):
        self.write(f"{self.hold}-{name}", "")

    def let_go(self, name):
        os.remove(f"{self.hold}-{name}")

    def lines(self):
        try:
            with open(self.log, encoding="utf-8") as file:
                return file.read().splitlines()
        except FileNotFoundError:
            return []

    def wait_for(self, line):
        end = time.monotonic() + 20
        while line not in self.lines():
            self.assertLess(time.monotonic(), end, f"never saw '{line}' in {self.lines()}")
            time.sleep(0.02)


class BuildQueueTest(CloneTest):

    def test_a_landing_waits_for_one_build_and_goes_before_those_in_line(self):
        for name in ("one", "two", "work"):
            self.held(name)
        work = self.worktree("work")
        self.start(self.main, ".githooks/gradle", "one")
        self.wait_for("start one")
        landing = self.start(work, ".githooks/land")
        # Its rebase and its first look at the reads come before it takes the lock.
        time.sleep(2)
        self.start(self.main, ".githooks/gradle", "two")
        time.sleep(0.5)
        self.assertEqual(["start one"], self.lines())
        self.let_go("one")
        self.wait_for("start work")
        self.assertNotIn("start two", self.lines())
        self.let_go("work")
        self.assertEqual(0, landing.wait(20))
        self.wait_for("start two")
        self.let_go("two")

    def test_changes_land_one_after_the_other_each_checked_once(self):
        folders = {name: self.worktree(name) for name in ("first", "second")}
        self.held("first")
        first = self.start(folders["first"], ".githooks/land")
        self.wait_for("start first")
        second = self.start(folders["second"], ".githooks/land")
        time.sleep(0.5)
        self.assertNotIn("start second", self.lines())
        self.let_go("first")
        self.assertEqual([0, 0], [first.wait(20), second.wait(20)])
        self.assertEqual(["start first", "end first", "start second", "end second"], self.lines())
        self.assertEqual({"first.txt", "second.txt", "base"}, set(self.git("log", "--format=%s", "main").split()))

    def test_scripts_land_on_their_own_tests_without_a_build(self):
        work = self.worktree("work", "a.md")
        test = os.path.join(".github", "scripts", "test_it.py")
        with open(os.path.join(ROOT, ".githooks", "gradle"), encoding="utf-8") as file:
            header = "".join(file.readlines()[1:8])
        self.commit(work, test, header + "import unittest\nclass T(unittest.TestCase):\n    def test(self): self.fail()\n")
        self.assertNotEqual(0, self.start(work, ".githooks/land").wait(20))
        self.commit(work, test, header + "import unittest\nclass T(unittest.TestCase):\n    def test(self): pass\n")
        self.assertEqual(0, self.start(work, ".githooks/land").wait(20))
        self.assertEqual([], self.lines())

    def test_a_landing_that_was_killed_holds_up_nobody(self):
        self.held("first")
        first = self.start(self.worktree("first"), ".githooks/land")
        self.wait_for("start first")
        first.kill()
        first.wait()
        second = self.start(self.worktree("second"), ".githooks/land")
        # The build the first one left running keeps its slot until it ends.
        self.let_go("first")
        self.assertEqual(0, second.wait(20))

    def test_what_a_build_leaves_running_does_not_keep_its_slot(self):
        self.write(os.path.join(self.main, "gradlew"), "#!/bin/sh\nsleep 5 &\n")
        for _ in range(2):
            self.assertEqual(0, self.start(self.main, ".githooks/gradle", "task").wait(3))

    def test_a_build_within_a_build_does_not_wait_for_it(self):
        self.write(os.path.join(self.main, "gradlew"), "#!/bin/sh\n[ \"$1\" = inner ] || .githooks/gradle inner\n")
        self.assertEqual(0, self.start(self.main, ".githooks/gradle", "outer").wait(20))

    def test_a_failed_build_fails_and_gives_its_slot_back(self):
        self.write(os.path.join(self.main, "gradlew"), "#!/bin/sh\nexit 3\n")
        self.assertEqual(3, self.start(self.main, ".githooks/gradle", "task").wait(20))
        self.write(os.path.join(self.main, "gradlew"), WRAPPER)
        self.assertEqual(0, self.start(self.main, ".githooks/gradle", "task").wait(20))


class HooksTest(CloneTest):

    def test_a_session_commits_no_unread_product_code_on_main_and_a_person_does(self):
        self.git("checkout", self.git("rev-parse", "HEAD", folder=self.worktree("work", "app/Info.plist")).strip(), "--", "app")
        self.assertNotEqual(0, self.start(self.main, "git", "commit", "-m", "x").wait(20))
        self.assertEqual([], self.lines())
        del self.environment["CLAUDECODE"]
        self.git("commit", "-q", "-m", "a person's")
        self.assertEqual(["start main", "end main"], self.lines())

    def test_a_landing_builds_again_only_for_what_a_commit_on_main_brought_to_build(self):
        for path, builds in (("NOTES.md", 1), ("built.txt", 2)):
            work = self.worktree(path)
            self.held(path)
            landing = self.start(work, ".githooks/land")
            self.wait_for(f"start {path}")
            # A person's commit waits for no build.
            self.environment["CLAUDECODE"] = ""
            self.commit(self.main, path, "x")
            self.environment["CLAUDECODE"] = "1"
            self.let_go(path)
            self.assertEqual(0, landing.wait(30))
            self.assertEqual(builds, self.lines().count(f"start {path}"))
            self.assertEqual(builds > 1, "start main" in self.lines())
            self.assertEqual(self.git("rev-parse", "HEAD", folder=work), self.git("rev-parse", "main"))

    def test_a_commit_that_builds_on_main_is_let_finish_before_a_landing_moves_it(self):
        # A session's builds in its turn, and neither waits for the other for ever.
        for options, session in (((), False), (("-a",), False), ((), True)):
            work = self.worktree(f"work{len(options)}{session}")
            self.write(os.path.join(self.main, "b.txt"), f"b{len(options)}{session}")
            self.git("add", "b.txt")
            self.held("main")
            self.held("other")
            other = self.start(self.main, ".githooks/gradle", "other")
            self.wait_for("start other")
            self.environment["CLAUDECODE"] = "1" if session else ""
            commit = self.start(self.main, "git", "commit", "-q", *options, "-m", "b")
            self.environment["CLAUDECODE"] = "1"
            time.sleep(1)
            self.assertEqual(not session, "start main" in self.lines())
            landing = self.start(work, ".githooks/land")
            self.let_go("other")
            time.sleep(1)
            self.assertIsNone(landing.poll())
            self.let_go("main")
            self.assertEqual([0, 0, 0], [other.wait(20), commit.wait(20), landing.wait(30)])
            os.remove(self.log)

    def test_nothing_lands_on_what_is_checked_out_in_place_of_main_meanwhile(self):
        self.held("work")
        landing = self.start(self.worktree("work"), ".githooks/land")
        self.wait_for("start work")
        self.git("checkout", "-q", "-b", "other")
        before = self.git("rev-parse", "other", "main")
        self.let_go("work")
        self.assertEqual(1, landing.wait(20))
        self.assertEqual(before, self.git("rev-parse", "other", "main"))

    def test_what_is_committed_in_a_worktree_is_built_as_it_lands_and_pushed_only_then(self):
        self.git("init", "-q", "--bare", os.path.join(self.folder, "origin"))
        self.git("remote", "add", "origin", os.path.join(self.folder, "origin"))
        work = self.worktree("work", "app/Info.plist")
        self.assertEqual([], self.lines())
        self.assertNotEqual(0, self.start(work, "git", "push", "origin", "HEAD:main").wait(20))
        self.assertNotEqual(0, self.start(work, ".githooks/land").wait(20))
        base, head = (self.git("rev-parse", name, folder=work).strip() for name in ("main", "HEAD"))
        self.assertEqual(0, self.start(work, ".githooks/land", "--read", "one", base, head, "clear", "nothing").wait(20))
        # Nor is code built along that git does not know.
        self.write(os.path.join(work, "left.kt"), "")
        self.assertNotEqual(0, self.start(work, ".githooks/land").wait(20))
        self.assertEqual([], self.lines())
        os.remove(os.path.join(work, "left.kt"))
        self.assertEqual(0, self.start(work, ".githooks/land").wait(20))
        self.assertEqual(["start work", "end work"], self.lines())
        self.assertEqual(head, self.git("rev-parse", "main").strip())
        self.git("push", "-q", "origin", "main")


if __name__ == "__main__":
    unittest.main()
