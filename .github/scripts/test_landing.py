# This file is part of Kubriko.
# Copyright (c) Pandula Péter 2025-2026.
# https://github.com/pandulapeter/kubriko
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import os
import subprocess
import tempfile
import unittest

from landing import SMALL, brief, builds_bare, change, is_product, main, moves_main

ACTOR = "engine/src/commonMain/Actor.kt"


class LandingTest(unittest.TestCase):

    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.working_directory = os.getcwd()
        os.chdir(self.directory.name)
        self.readers = 0
        self.git("init", "-q", "-b", "main")
        self.commit(ACTOR, "".join(f"line {n}\n" for n in range(20)))
        self.git("checkout", "-q", "-b", "work")

    def tearDown(self):
        os.chdir(self.working_directory)
        self.directory.cleanup()

    def git(self, *arguments):
        subprocess.run(["git", "-c", "user.name=t", "-c", "user.email=t@t", *arguments], check=True, capture_output=True)

    def commit(self, path, content):
        os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
        with open(path, "w") as file:
            file.write(content)
        self.git("add", ".")
        self.git("commit", "-qm", "change")

    def change(self, *replacements):
        with open(ACTOR) as file:
            content = file.read()
        for old, new in replacements:
            content = content.replace(old, new)
        self.commit(ACTOR, content)

    def read(self, verdict, summary="something", reader=None):
        self.readers += 1
        main(["--read", reader or str(self.readers), *change(), verdict, summary])

    def assertLands(self):
        self.assertEqual(0, main(["--check"]))

    def assertRefused(self):
        self.assertEqual(1, main(["--check"]))

    def rebase_onto(self, *replacements):
        self.git("checkout", "-q", "main")
        self.change(*replacements)
        self.git("checkout", "-q", "work")
        self.git("rebase", "-q", "main")

    def test_product_code_is_what_a_game_or_a_user_runs(self):
        for path in (ACTOR, "app/ios/iosApp/iosApp/ContentView.swift", "app/web/src/webMain/resources/index.html",
                     "engine/consumer-rules.pro", "app/android/src/main/AndroidManifest.xml", "tools/game-testing/src/desktopMain/Kit.kt",
                     "creator/template/src/main/resources/templates/starter/build.gradle.kts.template",
                     "creator/core/src/main/resources/codegen/GeneratedCast.kt",
                     "creator/gradle-session/src/main/resources/session.init.gradle.kts", "examples/game-annoyed-penguins/src/commonMain/composeResources/files/scenes/level_1.json"):
            self.assertTrue(is_product(path), path)
        for path in ("a/src/commonTest/ActorTest.kt", "creator/src/test/resources/Game.kt.template", "creator/core/src/testFixtures/Fake.kt",
                     "tools/test-fixtures/src/desktopMain/Ticks.kt", "examples/test-audio/src/commonMain/Player.kt", "a/values/strings.xml",
                     "a/CLAUDE.md", "gradle/build-logic/src/main/kotlin/Plugin.kt", "a/build.gradle.kts", "engine/api/engine.api"):
            self.assertFalse(is_product(path), path)

    def test_a_small_change_lands_once_read_clear(self):
        self.change(("line 5\n", "five\n"))
        self.assertRefused()
        self.read("clear")
        self.assertLands()

    def test_something_found_blocks_however_many_read_it_clear_until_it_is_fixed_or_answered(self):
        self.change(("line 5\n", "five\n"))
        self.read("found", "loses the scene")
        self.read("clear")
        self.assertRefused()
        # The second reader is to read apart from the first.
        self.assertNotIn("loses the scene", brief())
        main(["--answer", "the scene is never there"])
        main(["--answer", "the scene is never there, typed again"])
        self.assertLands()
        self.read("found", "loses a layer")
        self.assertRefused()

    def test_the_reader_of_a_fix_is_told_what_was_found_however_large_the_fix(self):
        self.change(("line 5\n", "five\n"))
        self.read("found", "loses the scene")
        self.change(("five\n", "cinq\n"))
        self.assertIn("loses the scene", brief())

    def test_a_finding_outlives_a_rebase_that_conflicts_in_a_document(self):
        self.commit("engine/CLAUDE.md", "ours\n")
        self.change(("line 5\n", "five\n"))
        self.read("found", "loses the scene")
        self.git("checkout", "-q", "main")
        self.commit("engine/CLAUDE.md", "theirs\n")
        self.git("checkout", "-q", "work")
        self.git("rebase", "-q", "-X", "theirs", "main")
        self.read("clear")
        self.assertRefused()

    def test_a_fix_after_the_reads_is_read_by_one_more(self):
        self.change(("line 5\n", "five\n" * (SMALL + 1)))
        self.read("found")
        self.read("clear")
        self.change(("five\nline 6\n", "line 6\n"))
        self.assertRefused()
        self.read("clear")
        self.assertLands()

    def test_a_larger_change_takes_two_readers(self):
        self.change(("line 5\n", "five\n" * (SMALL + 1)))
        self.read("clear", reader="one")
        self.read("clear", "said again", reader="one")
        self.assertRefused()
        self.read("clear")
        self.assertLands()

    def test_much_added_to_a_small_change_that_was_read_is_read_by_two(self):
        self.change(("line 5\n", "five\n"))
        self.read("clear")
        self.read("clear")
        self.change(("line 6\n", "six\n" * (SMALL + 1)))
        self.read("clear")
        self.assertRefused()

    def test_a_line_moved_or_a_space_taken_out_after_the_read_is_unread(self):
        self.change(("line 5\n", ""), ("line 12\n", "line 5\nline 12\n"))
        self.read("clear")
        self.change(("line 5\n", ""), ("line 15\n", "line 5\nline 15\n"))
        self.assertRefused()
        self.read("clear")
        self.change(("line 5\n", "line5\n"))
        self.assertRefused()

    def test_a_read_is_of_the_commit_the_brief_named_not_of_one_made_meanwhile(self):
        self.change(("line 5\n", "five\n"))
        named = change()
        self.change(("line 6\n", "six\n"))
        main(["--read", "reader", *named, "clear", "nothing"])
        self.assertRefused()

    def test_reads_outlive_a_rebase_before_and_after_a_fix(self):
        self.change(("line 9\n", "nine\n" * (SMALL + 1)))
        self.read("clear")
        self.read("clear")
        self.rebase_onto(("line 0\n", "new\nline 0\n"), ("line 13\n", "thirteen\n"))
        self.assertLands()
        self.change(("nine\nline 10\n", "line 10\n"))
        self.rebase_onto(("line 18\n", "eighteen\n"))
        self.assertRefused()
        self.read("clear")
        self.assertLands()

    def test_a_read_outlives_a_reworded_and_a_squashed_commit(self):
        self.change(("line 5\n", "five\n"))
        self.change(("line 6\n", "six\n"))
        self.read("clear")
        self.git("commit", "-q", "--amend", "-m", "reworded")
        self.assertLands()
        self.git("reset", "-q", "--soft", "main")
        self.git("commit", "-q", "-m", "squashed")
        self.assertLands()

    def test_the_reads_of_another_change_and_of_a_landed_one_count_for_nothing(self):
        self.change(("line 5\n", "five\n"))
        self.read("clear")
        self.git("checkout", "-q", "main")
        self.git("merge", "-q", "--ff-only", "work")
        self.git("checkout", "-q", "-b", "next")
        self.change(("line 15\n", "fifteen\n"))
        self.assertRefused()
        self.git("checkout", "-q", "-b", "other", "main")
        self.change(("line 10\n", "ten\n"))
        self.read("clear")
        self.git("checkout", "-q", "next")
        self.assertRefused()

    def test_tests_texts_and_documentation_land_unread(self):
        self.commit("engine/src/commonTest/ActorTest.kt", "x\n" * 500)
        self.commit("engine/CLAUDE.md", "x\n")
        self.assertLands()

    def test_a_build_goes_through_the_queue(self):
        for command in ("./gradlew desktopTest", "cd /a && ./gradlew test", "nohup ./gradlew test &", "A=1 ./gradlew x", "ls\n./gradlew x",
                        "sh -c './gradlew x'", "/a/b/gradlew x", "if true; then ./gradlew x; fi", "(./gradlew x)", "timeout 600 ./gradlew x",
                        "nice -n 20 ./gradlew x", '"$ROOT/gradlew" test', "JAVA_HOME=$(home -v 21) ./gradlew x", "cat > a <<'E'\nb\nE\n./gradlew x"):
            self.assertTrue(builds_bare(command), command)
        for command in (".githooks/gradle desktopTest", "grep -rn './gradlew test' a", "git commit -m \"./gradlew x\"", "cat gradlew",
                        "cat > a.md <<'E'\n./gradlew x\nE\nls", "KUBRIKO_UNQUEUED=1 ./gradlew :app:desktop:run"):
            self.assertFalse(builds_bare(command), command)

    def test_a_session_moves_main_to_nothing_but_what_is_on_origin(self):
        self.commit(".githooks/land", "x")
        self.git("worktree", "add", "-q", "--detach", "tree")
        self.git("checkout", "-q", "main")
        self.git("merge", "-q", "work")
        here = os.getcwd()
        for command in ("git merge --ff-only 'abc'", "git merge $H", "git merge $(git rev-parse HEAD)", 'M=/x; git -C "$M" merge work',
                        "/usr/bin/git merge work", "git --no-pager merge work", "git reset --hard work", "git reset HEAD~1", "git rebase work",
                        "git pull ./tree HEAD", "git cherry-pick a..b", "git revert --no-edit HEAD", "git merge -m 'a; b' work 2>&1 | tail",
                        f"cd tree && git -C {here} -c a.b=c merge x", "git -C tree status; git merge work", "if git merge \\\n work; then x; fi"):
            self.assertTrue(moves_main(command, here), command)
        for command in ("git merge --continue", "git rebase --abort", "git cherry-pick --skip", "git pull", "git pull --rebase origin main 2>&1 | tail",
                        "(cd . && git pull)", "git rebase origin/main", "git merge -m 'a b' origin/main", "git reset", "git reset --hard HEAD",
                        "git reset -q HEAD a.kt", "git reset -- a.kt", "git reset engine", "cd tree && git merge main", "git -C tree reset --hard x",
                        "git log work", "echo git merge work", "git merge-base main work", "cd / && git merge x"):
            self.assertFalse(moves_main(command, here), command)
        self.git("checkout", "-q", "work")
        self.assertFalse(moves_main("git merge x", here))
        self.assertTrue(moves_main("git checkout main && git merge x", here))

    def test_a_merge_of_origin_that_met_a_conflict_is_committed_and_nothing_else_unread(self):
        self.change(("line 5\n", "five\n"))
        self.git("checkout", "-q", "main")
        self.commit("README.md", "x\n")
        self.git("merge", "-q", "--no-commit", "work")
        self.assertEqual(1, main(["--commit"]))
        self.git("update-ref", "refs/remotes/origin/main", "work")
        self.assertEqual(0, main(["--commit"]))


if __name__ == "__main__":
    unittest.main()
