import struct
import tempfile
import unittest
import zipfile
from pathlib import Path

import build_app as ba


class BuildAppTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.dir = Path(tmp.name)

    def write(self, name, text=""):
        path = self.dir / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
        return path

    def test_fill(self):
        self.assertEqual("a org.openbruisers.test b", ba.fill("a ${YYAndroidPackageName} b${YYNotKnown}"))
        self.assertEqual("${other} $x", ba.fill("${other} $x"))

    def test_project(self):
        base = "runner/ProjectFiles/"
        java = base + "src/main/java/YYAndroidPackageDomain/YYAndroidPackageCompany/YYAndroidPackageProduct/A.java"
        self.write(java, "package ${YYAndroidPackageName};")
        self.write(base + "src/main/AndroidManifest.xml", '<manifest xmlns="x" package="${YYAndroidPackageName}" b="1"/>')
        self.write(base + "build.gradle", "a {\n    signingConfigs {\n        release {\n        }\n    }\n"
                                          "    signingConfig signingConfigs.release\n}")
        for abi in ("arm64-v8a", "x86_64"):
            self.write(base + "src/main/jniLibs/%s/libyoyo.so" % abi)
        self.write("runner/RootFiles/settings.gradle", "include ':${YYAndroidPackageName}'")
        self.write("runner/gradle/gradlew")
        project = self.dir / "project"
        ba.write_project(self.dir / "runner", project)
        app = project / ba.PACKAGE
        self.assertEqual("package org.openbruisers.test;", (app / "src/main/java/org/openbruisers/test/A.java").read_text())
        self.assertEqual('<manifest xmlns="x" b="1"/>', (app / "src/main/AndroidManifest.xml").read_text())
        self.assertNotIn("signingConfig", (app / "build.gradle").read_text())
        self.assertEqual(["arm64-v8a"], [p.name for p in (app / "src/main/jniLibs").iterdir()])
        self.assertEqual("include ':org.openbruisers.test'", (project / "settings.gradle").read_text())

    def test_game_goes_in_uncompressed_and_lower_case(self):
        self.write("game/data.win", "data" * 100)
        self.write("game/loc/Terms.tsv")
        self.write("game/Song.ogg")
        self.write("game/Game.exe")
        shell, out = self.dir / "shell.apk", self.dir / "out.apk"
        with zipfile.ZipFile(shell, "w") as z:
            z.writestr("classes.dex", "x")
        ba.add_assets(shell, self.dir / "game", out)
        with zipfile.ZipFile(out) as z:
            self.assertEqual({"classes.dex", "assets/game.droid", "assets/loc/terms.tsv", "assets/song.ogg",
                              "assets/splash.png", "assets/portrait_splash.png"}, set(z.namelist()))
            self.assertEqual(zipfile.ZIP_STORED, z.getinfo("assets/game.droid").compress_type)

    def test_java_tool(self):
        self.assertTrue(Path(ba.java_tool("keytool")).is_file())
        with self.assertRaises(ba.BuildError):
            ba.java_tool("no-such-tool")

    def test_png(self):
        png = ba.black_png(4, 2)
        self.assertTrue(png.startswith(b"\x89PNG"))
        self.assertEqual((4, 2), struct.unpack(">II", png[16:24]))


    def test_sharper_shaders(self):
        with tempfile.TemporaryDirectory() as tmp:
            lib = Path(tmp, "libyoyo.so")
            lib.write_bytes(b"a\0precision mediump float;\0b\0precision mediump float;\t\0c")
            size = lib.stat().st_size
            ba.sharpen(lib)
            self.assertEqual((2, size), (lib.read_bytes().count(b"precision highp   float;"), lib.stat().st_size))
            with self.assertRaises(ba.BuildError):  # another engine, or done already
                ba.sharpen(lib)


if __name__ == "__main__":
    unittest.main()
