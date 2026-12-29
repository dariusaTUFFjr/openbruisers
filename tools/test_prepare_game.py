import json
import tempfile
import unittest
import zipfile
from collections import namedtuple
from pathlib import Path
from unittest import mock

import prepare_game as pg
from test_inspect_build import make_game

# Stands in for UndertaleModCli: copies data.win, and adds to the texts as the real script does.
FAKE = """
import shutil, sys
from pathlib import Path
_, load, data, *scripts, o, out, f = sys.argv
assert set(scripts[::2]) == {"-s"}
scripts = scripts[1::2]
script = scripts[0]
assert Path(scripts[-1]).name == ("AndroidHooks.csx" if len(scripts) < 3 else "") and Path(scripts[-1]).is_file()
assert (load, o, f) == ("load", "-o", "-f")
if %(fail)r: sys.exit("no")
shutil.copyfile(data, out)
if len(scripts) == 1: sys.exit()
loc = Path(data).parent / "loc" / "loc_terms.tsv"
Path(str(loc) + ".bak").write_text(loc.read_text())
loc.write_text(loc.read_text() + "credits " + Path(script).with_name("mods.txt").read_text())
Path(script).with_name("last_patch_report.txt").write_text("NEEDS A LOOK (%(missed)d)")
"""


class PrepareTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.dir = Path(tmp.name)
        self.game, self.out = self.dir / "game", self.dir / "out"
        (self.game / "loc").mkdir(parents=True)
        make_game(self.game)
        (self.game / "loc" / "loc_terms.tsv").write_text("texts\n")
        (self.game / "a.ogg").write_bytes(b"sound")
        self.before = self.snapshot()

    def snapshot(self):
        return {p: p.read_bytes() for p in self.game.rglob("*") if p.is_file()}

    def tearDown(self):
        self.assertEqual(self.before, self.snapshot(), "the game folder was changed")
        self.assertFalse(list(self.dir.glob("*.part*")), "temporary files were left")

    def cli(self, fail=False, missed=0):
        path = self.dir / "cli.py"
        path.write_text(FAKE % {"fail": fail, "missed": missed})
        return path

    def pack(self, build=None, extra=None):
        path = self.dir / "mods.zip"
        mods = {"core": [], "league": ["core"], "fixes": []}
        with zipfile.ZipFile(path, "w") as z:
            z.writestr("B/BruisersMods.csx", "")
            z.writestr("B/mods.txt", "# list\nfixes\ncore\nleague\n#old\n")
            z.writestr("B/version.json", json.dumps(
                {"version": "1", "gameBuilds": [build or pg.sha256(self.game / "data.win")[:16].upper()]}))
            for name, needs in mods.items():
                z.writestr("B/mods/%s/mod.json" % name, json.dumps({"requires": needs}))
            z.writestr("B/mods/league/files/belt.png", "belt")
            if extra:
                z.writestr(extra, "x")
        return path

    def fails(self, text, *args, **kw):
        with self.assertRaisesRegex(pg.PrepareError, text):
            pg.prepare(self.game, self.out, *args, **kw)
        self.assertFalse(self.out.exists())

    def test_plain_copy_leaves_out_windows_files(self):
        result = pg.prepare(self.game, self.out, cli=self.cli())
        self.assertEqual(([], []), (result["mods"], result["warnings"]))
        self.assertEqual(self.before[self.game / "data.win"], (self.out / "data.win").read_bytes())
        self.assertTrue((self.out / "a.ogg").is_file())
        self.assertFalse((self.out / "game.exe").exists())

    def test_mods(self):
        result = pg.prepare(self.game, self.out, self.pack(), self.cli(missed=2))
        self.assertEqual(["fixes", "core", "league"], result["mods"])
        self.assertIn("2 edits", result["warnings"][0])
        self.assertTrue((self.out / "belt.png").is_file())
        self.assertIn("credits", (self.out / "loc" / "loc_terms.tsv").read_text())
        self.assertFalse((self.out / "loc" / "loc_terms.tsv.bak").exists())

    def test_leaving_mods_out(self):
        result = pg.prepare(self.game, self.out, self.pack(), self.cli(), ["league"])
        self.assertEqual(["fixes", "core"], result["mods"])
        self.assertFalse((self.out / "belt.png").exists())

    def test_refusals(self):
        self.fails("league needs core", self.pack(), self.cli(), ["core"])
        self.fails("not in this mod zip", self.pack(), self.cli(), ["nope"])
        self.fails("no UndertaleModCli", self.pack())
        self.fails("patching failed", self.pack(), self.cli(fail=True))
        self.fails("not the clean version", self.pack(build="0" * 16), self.cli())
        self.fails("unsafe", self.pack(extra="../evil.txt"), self.cli())

    def test_full_disk(self):
        usage = namedtuple("usage", "total used free")(1, 1, 1)
        with mock.patch.object(pg.shutil, "disk_usage", return_value=usage):
            self.fails("not enough disk space", None, self.cli())

    def test_existing_or_inner_folder(self):
        with self.assertRaisesRegex(pg.PrepareError, "already exists"):
            pg.prepare(self.game, self.dir, cli=self.cli())
        with self.assertRaisesRegex(pg.PrepareError, "inside the game"):
            pg.prepare(self.game, self.game / "new", cli=self.cli())


if __name__ == "__main__":
    unittest.main()
