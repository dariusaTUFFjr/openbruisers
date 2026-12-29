#!/usr/bin/env python3
"""Build the test app from your own game files and your own GameMaker runtime.

    python tools/build_app.py "path/to/game" --work C:/obr-build --sdk path/to/android-sdk --gradle path/to/gradle

The runner and its Java code are copied from the GameMaker install on this PC into the work folder. They and the game
end up in the APK, so the APK is for yourself: do not share it, and do not put the work folder into a repository.
"""
import argparse
import os
import re
import shutil
import struct
import subprocess
import sys
import zipfile
import zlib
from pathlib import Path

import inspect_build

RUNTIME = "2024.13.1.242"
RUNTIMES = Path(os.environ.get("ProgramData", "C:/ProgramData"), "GameMakerStudio2/Cache/runtimes")
PACKAGE = "org.openbruisers.test"
OUR_JAVA = Path(__file__).resolve().parent.parent / "android" / "src"
ICON = "obr_icon.png"  # made by prepare_game.py, 432 px: Android shows the middle of it
OUR_ACTIVITY = "org.openbruisers.play.PlayActivity"
SKIP = {".exe", ".dll", ".original", ".bak", ".modded"}

METADATA = {  # what RunnerActivity reads from the manifest
    "OrientLandscape": 1, "OrientLandscapeFlipped": 1, "OrientPortrait": 0, "OrientPortraitFlipped": 0,
    "SplashscreenTime": 0, "SleepMargin": 4, "YYNumExtensionClasses": 0,
}

VALUES = {
    "YYAndroidPackageName": PACKAGE,
    "YYAndroidDisplayName": "OpenBruisers Test",
    "YYAndroidCompileSDKVersion": "35",
    "YYAndroidBuildToolsVersion": "buildToolsVersion '35.0.0'",
    "YYAndroidMinSDKVersion": "29",
    "YYAndroidTargetSDKVersion": "34",
    "YYAndroidGradlePluginVersion": "8.7.3",
    "YYAndroidGradleMaxHeapSize": "org.gradle.jvmargs=-Xmx1024m",
    "YYAndroidGradleRunnerDependencies": "\n    ".join([
        "implementation 'androidx.appcompat:appcompat:1.7.0'",
        "implementation 'androidx.activity:activity:1.9.3'",
        "implementation 'androidx.fragment:fragment:1.8.5'",
        "implementation 'androidx.core:core:1.13.1'"]),
    "YYAndroidGradleAndroid": "\n".join([
        "compileOptions { sourceCompatibility JavaVersion.VERSION_17; targetCompatibility JavaVersion.VERSION_17 }",
        "defaultConfig { ndk { abiFilters 'arm64-v8a' } }",
        "lint { checkReleaseBuilds false; abortOnError false }"]),
    "YYAndroidProGuardMinifyEnabled": "false",
    "YYAndroidProGuardShrinkResources": "false",
    "YYAndroidVersionCode": "2",
    "YYAndroidMajorVersion": "0", "YYAndroidMinorVersion": "1", "YYAndroidBuildVersion": "0",
    "YYAndroidInstallLocation": "auto",
    "YYAndroidManifestPermission": "\n  ".join(
        '<uses-permission android:name="android.permission.%s"/>' % p for p in ("INTERNET", "ACCESS_NETWORK_STATE", "VIBRATE")),
    "YYAndroidIsGame": 'android:appCategory="game"',
    "YYAndroidManifestMetadata": "\n    ".join(
        '<meta-data android:name="%s" android:value="%d"/>' % i for i in METADATA.items()),
}


class BuildError(Exception):
    pass


def fill(text):
    """Put our values in place of GameMaker's ${YY...}; the ones not needed become empty."""
    return re.sub(r"\$\{(YY\w+)\}", lambda m: VALUES.get(m.group(1), ""), text)


def black_png(width=640, height=360):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))
    rows = (b"\0" + b"\0" * (width * 3)) * height
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b""))


def write_project(runner, project):
    """A Gradle project from GameMaker's own template, without the game."""
    app = project / PACKAGE
    for source in runner.rglob("*"):
        rel = source.relative_to(runner)
        if source.is_dir() or rel.parts[0] not in ("ProjectFiles", "RootFiles"):
            continue
        if "jniLibs" in rel.parts and "arm64-v8a" not in rel.parts:
            continue
        parts = rel.parts[1:]
        if "YYAndroidPackageDomain" in parts:
            at = parts.index("YYAndroidPackageDomain")
            parts = parts[:at] + tuple(PACKAGE.split(".")) + parts[at + 3:]
        target = (project if rel.parts[0] == "RootFiles" else app).joinpath(*parts)
        target.parent.mkdir(parents=True, exist_ok=True)
        if source.suffix in (".java", ".gradle", ".xml", ".properties", ".pro"):
            text = fill(source.read_text(encoding="utf-8"))
            if source.suffix == ".java":  # the engine's messages in our style
                text = text.replace("import android.app.AlertDialog;", "import org.openbruisers.play.GameDialog;")
                text = re.sub(r"\bAlertDialog\b", "GameDialog", text)
            if source.name == "AndroidManifest.xml":  # Gradle takes it from `namespace`
                text = re.sub(r'(<manifest[^>]*?) package="[^"]*"', r"\1", text, count=1)
                text = text.replace('"%s.RunnerActivity"' % PACKAGE, '"%s"' % OUR_ACTIVITY)
            target.write_text(text, encoding="utf-8", newline="\n")
        else:
            shutil.copyfile(source, target)
    shutil.copytree(OUR_JAVA, app / "src/main/java", dirs_exist_ok=True)
    gradle = app / "build.gradle"
    text = gradle.read_text(encoding="utf-8")
    gradle.write_text(re.sub(r"signingConfigs \{.*?\n    \}\n", "", text, flags=re.S)
                      .replace("signingConfig signingConfigs.release", ""), encoding="utf-8")


def sharpen(library):
    """The game's pictures lie on sheets of 8192 pixels. The engine's own shaders ask for medium precision, which on many
    phones can only point at every fourth pixel there: letters get slices of their neighbours. Ask for high precision."""
    data = library.read_bytes()
    if data.count(b"precision mediump float;") != 2:
        raise BuildError("the engine's shaders are not as expected in " + library.name)
    library.write_bytes(data.replace(b"precision mediump float;", b"precision highp   float;"))


def set_icon(app, icon):
    res = app / "src/main/res"
    for folder in res.glob("drawable-*-v26"):
        if folder.name != "drawable-xxxhdpi-v26":
            shutil.rmtree(folder)
    shutil.copyfile(icon, res / "drawable-xxxhdpi-v26" / "adaptive_icon.png")


def game_assets(game):
    """(name in the app, file). The runner looks for lower-case names."""
    seen = set()
    for path in sorted(game.rglob("*")):
        if not path.is_file() or path.suffix.lower() in SKIP or path.name in ("openbruisers.json", ICON):
            continue
        name = path.relative_to(game).as_posix().lower()
        name = "game.droid" if name == "data.win" else name
        if name in seen:
            raise BuildError("two files have the same name: " + name)
        seen.add(name)
        yield "assets/" + name, path


def add_assets(shell, game, out):
    """Copy the empty app and put the game in, not compressed, so that it can be read in place."""
    shutil.copyfile(shell, out)
    with zipfile.ZipFile(out, "a", zipfile.ZIP_STORED) as z:
        for name, path in game_assets(game):
            z.write(path, name)
        z.writestr("assets/splash.png", black_png())
        z.writestr("assets/portrait_splash.png", black_png())


def java_tool(name):
    """Java's Windows installer only puts java and javac on the PATH, so ask java where its other tools are."""
    found = shutil.which(name)
    if found:
        return found
    said = subprocess.run(["java", "-XshowSettings:properties", "-version"], capture_output=True, text=True).stderr
    home = re.search(r"java\.home = (.+)", said)
    found = home and shutil.which(name, path=str(Path(home.group(1).strip(), "bin")))
    if not found:
        raise BuildError("%s is missing: install a JDK" % name)
    return found


def run(args, **kw):
    print("> " + " ".join(Path(str(a)).name if i == 0 else str(a) for i, a in enumerate(args[:3])), flush=True)
    result = subprocess.run([str(a) for a in args], stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace", **kw)
    if result.returncode:
        raise BuildError("%s failed:\n%s" % (Path(str(args[0])).name, result.stdout[-6000:]))
    return result.stdout


def tool(folder, name):
    for suffix in (".bat", ".exe", ""):
        if (folder / (name + suffix)).is_file():
            return folder / (name + suffix)
    raise BuildError("%s is missing in %s" % (name, folder))


def build(game, work, sdk, gradle, runtime):
    info = inspect_build.inspect(game)
    if info["name"] != inspect_build.GAME_NAME or not info["code_entries"]:
        raise BuildError("; ".join(info["problems"]))
    runner = runtime / "android" / "runner"
    if not (runner / "ProjectFiles/src/main/jniLibs/arm64-v8a/libyoyo.so").is_file():
        raise BuildError("install the Android module of runtime %s in GameMaker first" % RUNTIME)
    project = work / "project"
    write_project(runner, project)
    sharpen(project / PACKAGE / "src/main/jniLibs/arm64-v8a/libyoyo.so")
    if (game / ICON).is_file():
        set_icon(project / PACKAGE, game / ICON)
    env = dict(os.environ, ANDROID_HOME=str(sdk), GRADLE_USER_HOME=str(work / "gradle-home"))
    run([tool(gradle / "bin", "gradle"), "assembleRelease", "--no-daemon", "--console=plain"], cwd=project, env=env)
    shells = list((project / PACKAGE / "build/outputs/apk/release").glob("*.apk"))
    if len(shells) != 1:
        raise BuildError("Gradle made no app")
    raw, apk = work / "raw.apk", work / "openbruisers-test.apk"
    add_assets(shells[0], game, raw)
    tools = sdk / "build-tools" / "35.0.0"
    run([tool(tools, "zipalign"), "-f", "-p", "4", raw, apk])
    raw.unlink()
    key = work / "test.keystore"
    if not key.is_file():
        run([java_tool("keytool"), "-genkeypair", "-keystore", key, "-storepass", "android", "-keypass", "android", "-alias", "test",
             "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000", "-dname", "CN=OpenBruisers Test"])
    run([tool(tools, "apksigner"), "sign", "--ks", key, "--ks-pass", "pass:android", "--v4-signing-enabled", "false", apk])
    return apk


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("game")
    p.add_argument("--work", required=True, help="a folder outside any repository, with a short path")
    p.add_argument("--sdk", required=True)
    p.add_argument("--gradle", required=True)
    p.add_argument("--runtime", default=str(RUNTIMES / ("runtime-" + RUNTIME)))
    a = p.parse_args()
    try:
        apk = build(*(Path(x).resolve() for x in (a.game, a.work, a.sdk, a.gradle, a.runtime)))
    except (BuildError, inspect_build.BadBuild, OSError) as e:
        print("Not built: %s" % e, file=sys.stderr)
        return 1
    print("Built %s (%d MB)" % (apk, apk.stat().st_size >> 20))
    return 0


if __name__ == "__main__":
    sys.exit(main())
