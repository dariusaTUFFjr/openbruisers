#!/usr/bin/env python3
"""Make a copy of the game for the phone, with or without mods: The Undercard, Tae's Enhanced Bruiser2D, or both.

    python tools/prepare_game.py "path/to/game" "path/to/new folder" --cli UndertaleModCli.exe \\
        --mods BruisersMods.zip --roster Bruiser_Enhanced_Roster.zip

The game folder is only read. The copy also gets hooks/AndroidHooks.csx, which the app needs. The mods and the patching tool are not part of OpenBruisers:
the mods are by Hardwater, the tool is UndertaleModCli from UndertaleModTool 0.9.2.0.
The tool runs the script in the mod zip, so only use a zip from the mod's own author.
"""
import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path, PurePosixPath

import inspect_build
import roster

SCRIPT = "BruisersMods.csx"
HOOKS = Path(__file__).resolve().parent / "hooks"
REPORT = "last_patch_report.txt"
SPARE = 300 * 2**20  # left free on the disk
MAX_PACK = 2 * 2**30
SKIP = {".exe", ".dll", ".original", ".bak", ".modded"}


class PrepareError(Exception):
    pass


class ToolError(Exception):
    pass


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        while block := f.read(2**20):
            h.update(block)
    return h.hexdigest()


def unpack(pack, target):
    """Unpack the mod zip and return the folder with the patch script."""
    with zipfile.ZipFile(pack) as z:
        infos = z.infolist()
        if sum(i.file_size for i in infos) > MAX_PACK:
            raise PrepareError("the mod zip is too large")
        for i in infos:
            path = PurePosixPath(i.filename.replace("\\", "/"))
            if path.is_absolute() or ".." in path.parts or ":" in i.filename:
                raise PrepareError("the mod zip has an unsafe file name: " + i.filename)
        z.extractall(target)
    scripts = sorted(Path(target).rglob(SCRIPT), key=lambda p: len(p.parts))
    if not scripts:
        raise PrepareError("this zip has no %s: is it The Undercard?" % SCRIPT)
    return scripts[0].parent


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def pick_mods(root, without=()):
    """The mods switched on in mods.txt, in order, less those in `without`."""
    lines = (root / "mods.txt").read_text(encoding="utf-8-sig").splitlines()
    listed = [l.strip() for l in lines if l.strip() and not l.strip().startswith("#")]
    unknown = [m for m in without if m not in listed]
    if unknown:
        raise PrepareError("not in this mod zip: " + ", ".join(unknown))
    chosen = [m for m in listed if m not in without]
    for mod in chosen:
        if not re.fullmatch(r"[A-Za-z0-9_-]+", mod) or not (root / "mods" / mod / "mod.json").is_file():
            raise PrepareError("the mod '%s' is missing from the zip" % mod)
        for need in read_json(root / "mods" / mod / "mod.json").get("requires", []):
            if need not in chosen:
                raise PrepareError("%s needs %s" % (mod, need))
    return chosen


def game_files(game):
    for path in sorted(game.rglob("*")):
        if path.is_file() and path.suffix.lower() not in SKIP and path != game / "data.win":
            yield path


def check_space(game, out):
    data = (game / "data.win").stat().st_size
    # The patched file is made beside the clean copy that the tool reads.
    need = data * 2 + sum(p.stat().st_size for p in game_files(game)) + SPARE
    free = shutil.disk_usage(out.parent).free
    if free < need:
        raise PrepareError("not enough disk space: %d MB needed, %d MB free" % (need >> 20, free >> 20))


def command(cli):
    if cli.suffix.lower() == ".dll":
        return ["dotnet", str(cli)]
    return [sys.executable, str(cli)] if cli.suffix.lower() == ".py" else [str(cli)]


def run_tool(cli, data, scripts, out=None, cwd=None, code=None):
    """Run scripts on a data.win. Returns what the tool said."""
    env = dict(os.environ, DOTNET_SYSTEM_GLOBALIZATION_INVARIANT="1", OBR_CODE=str(code))
    args = [a for s in scripts for a in ("-s", str(s))] + (["-o", str(out), "-f"] if out else [])
    run = subprocess.run(command(cli) + ["load", str(data)] + args, cwd=cwd, env=env, stdin=subprocess.DEVNULL,
                         stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")
    if run.returncode or (out and not out.is_file()):
        raise ToolError(run.stdout)
    return run.stdout


def add_roster(work, clean, pack, cli, code):
    """Join the roster mod with whatever is in work/data.win. Its scripts are in code/ours already."""
    author = code / "author.win"
    author.write_bytes(pack.apply(clean.read_bytes()))
    said = run_tool(cli, author, [HOOKS / "ExportCode.csx"], code=code / "theirs")
    author.unlink()
    said += run_tool(cli, clean, [HOOKS / "ExportCode.csx"], code=code / "base")
    roster.merge(code / "base", code / "theirs", code / "ours", code / "merged", pack.names())
    (work / "obr_boxers.json").write_text(json.dumps(pack.boxers()), encoding="utf-8")
    roster.label(work / "loc" / "loc_terms.tsv", pack.version)
    return said


def patch(work, root, cli, chosen, log, clean=None, pack=None):
    """Patch work/data.win, with the mods in root and the roster in pack if there are any.
    Returns how many edits did not fit."""
    scripts = [HOOKS / "AndroidHooks.csx"]
    report = (root or work) / REPORT
    if pack:
        scripts = [HOOKS / "ExportCode.csx"]
    if root:
        scripts.insert(0, root / SCRIPT)
        (root / "mods.txt").write_text("\n".join(chosen) + "\n", encoding="utf-8")
        report.unlink(missing_ok=True)
    made = work / "data.win.modded"
    with tempfile.TemporaryDirectory(prefix="code", dir=work.parent) as tmp:
        code = Path(tmp)
        try:
            said = run_tool(cli, work / "data.win", scripts, made, root or work, code / "ours")
            os.replace(made, work / "data.win")
            if pack:
                said += add_roster(work, clean, pack, cli, code)
                said += run_tool(cli, work / "data.win", [HOOKS / "ImportCode.csx", HOOKS / "AndroidHooks.csx"],
                                 made, work, code / "merged")
                os.replace(made, work / "data.win")
        except ToolError as e:
            log.write_text(str(e), encoding="utf-8")
            raise PrepareError("patching failed, see %s" % log)
    log.write_text(said, encoding="utf-8")
    inspect_build.inspect(work)  # still a whole data.win?
    for mod in chosen:
        files = root / "mods" / mod / "files"
        for f in sorted(files.iterdir()) if files.is_dir() else ():
            if f.is_file() and f.suffix.lower() != ".txt":
                shutil.copyfile(f, work / f.name)
    (work / "loc" / "loc_terms.tsv.bak").unlink(missing_ok=True)
    text = report.read_text(encoding="utf-8", errors="replace") if report.is_file() else ""
    if text:
        log.write_text(said + "\n" + text, encoding="utf-8")
    found = re.search(r"NEEDS A LOOK \((\d+)\)", text)
    return int(found.group(1)) if found else 0


def prepare(game, out, pack=None, cli=None, without=(), roster_zip=None):
    game, out = Path(game).resolve(), Path(out).resolve()
    if out.exists():
        raise PrepareError("the new folder already exists: %s" % out)
    if out == game or game in out.parents:
        raise PrepareError("the new folder cannot be inside the game folder")
    if not out.parent.is_dir():
        raise PrepareError("no such folder: %s" % out.parent)
    info = inspect_build.inspect(game)
    if info["problems"]:
        raise PrepareError("; ".join(info["problems"]))
    if not (cli and Path(cli).is_file()):
        raise PrepareError("no UndertaleModCli there: %s" % cli)

    tae = roster.Pack(roster_zip) if roster_zip else None
    result = {"mods": [], "warnings": [], "roster": tae.version if tae else ""}
    with tempfile.TemporaryDirectory(prefix=out.name + ".part", dir=out.parent) as tmp:
        work = Path(tmp, "game")
        root = chosen = None
        if pack:
            root = unpack(pack, Path(tmp, "pack"))
            chosen = pick_mods(root, without)
            version = read_json(root / "version.json")
            builds = [b.lower() for b in version.get("gameBuilds", [])]
            if builds and sha256(game / "data.win")[:16] not in builds:
                raise PrepareError("data.win is not the clean version that these mods are made for")
            result.update(mods=chosen, pack=version.get("version", ""))
        check_space(game, out)
        for path in game_files(game):
            target = work / path.relative_to(game)
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(path, target)
        work.mkdir(exist_ok=True)
        shutil.copyfile(game / "data.win", work / "data.win")
        log = out.with_name(out.name + "-log.txt")
        missed = patch(work, root, Path(cli).resolve(), chosen or [], log, game / "data.win", tae)
        if missed:
            result["warnings"].append("%d edits did not fit, see %s" % (missed, log))
        result["data_sha256"] = sha256(work / "data.win")
        (work / "openbruisers.json").write_text(json.dumps(result, indent=2), encoding="utf-8")
        os.replace(work, out)
    return result


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("game")
    p.add_argument("out", help="a folder that does not exist yet")
    p.add_argument("--mods", help="the zip of The Undercard")
    p.add_argument("--cli", required=True, help="UndertaleModCli")
    p.add_argument("--without", nargs="*", default=[], metavar="MOD", help="mods to leave out, such as online_test")
    p.add_argument("--roster", help="the zip of Tae's Enhanced Bruiser2D")
    a = p.parse_args()
    try:
        result = prepare(a.game, a.out, a.mods, a.cli, a.without, a.roster)
    except (PrepareError, roster.RosterError, inspect_build.BadBuild, zipfile.BadZipFile, OSError, ValueError) as e:
        print("Not prepared: %s" % e, file=sys.stderr)
        return 1
    print("Ready: %s" % a.out)
    if result["mods"]:
        print("The Undercard %s: %s" % (result["pack"], ", ".join(result["mods"])))
    if result["roster"]:
        print("Tae's Enhanced Bruiser2D %s: roster, 64 custom boxers, Holiday Pack" % result["roster"])
    for w in result["warnings"]:
        print("Warning: " + w)
    return 0


if __name__ == "__main__":
    sys.exit(main())
