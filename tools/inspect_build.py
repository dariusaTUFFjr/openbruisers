#!/usr/bin/env python3
"""Tell whether a copy of Bruisers 2D Boxing can work with OpenBruisers.

    python tools/inspect_build.py "path/to/game folder"

It only reads data.win and the .exe. It changes nothing and goes online for nothing.
"""
import argparse
import datetime
import json
import struct
import sys
from pathlib import Path

GAME_NAME = "Bruisers 2D Boxing"
BYTECODE = 17
# Runner build date (UTC) -> GameMaker runtime. data.win itself only says "2.0".
RUNTIMES = {"2025-04-16": "2024.13.1.242"}


class BadBuild(Exception):
    pass


def read_chunks(f, size):
    """Name -> (offset of the contents, length)."""
    f.seek(0)
    head = f.read(8)
    if len(head) < 8 or head[:4] != b"FORM":
        raise BadBuild("data.win is not a GameMaker file")
    end = 8 + struct.unpack("<I", head[4:])[0]
    if end > size:
        raise BadBuild("data.win is cut short: copy it again")
    chunks, pos = {}, 8
    while pos + 8 <= end:
        f.seek(pos)
        name, length = struct.unpack("<4sI", f.read(8))
        if pos + 8 + length > end:
            raise BadBuild("data.win is damaged")
        chunks[name.decode("latin-1")] = (pos + 8, length)
        pos += 8 + length
    return chunks


def read_string(f, offset):
    f.seek(offset - 4)
    length = struct.unpack("<I", f.read(4))[0]
    if length > 4096:
        raise BadBuild("data.win is damaged")
    return f.read(length).decode("utf-8", "replace")


def count(f, chunks, name):
    if name not in chunks or chunks[name][1] < 4:
        return 0
    f.seek(chunks[name][0])
    return struct.unpack("<I", f.read(4))[0]


def link_date(exe):
    """The day the Windows runner was built, from the PE header."""
    with open(exe, "rb") as f:
        head = f.read(4096)
    if head[:2] != b"MZ" or len(head) < 64:
        return None
    pe = struct.unpack_from("<I", head, 60)[0]
    if head[pe:pe + 4] != b"PE\0\0" or pe + 12 > len(head):
        return None
    stamp = struct.unpack_from("<I", head, pe + 8)[0]
    return datetime.datetime.fromtimestamp(stamp, datetime.timezone.utc).date().isoformat()


def inspect(folder):
    folder = Path(folder)
    data = folder / "data.win"
    if not data.is_file():
        raise BadBuild("no data.win in this folder")
    with open(data, "rb") as f:
        chunks = read_chunks(f, data.stat().st_size)
        if "GEN8" not in chunks or chunks["GEN8"][1] < 104:
            raise BadBuild("data.win has no game information")
        f.seek(chunks["GEN8"][0])
        gen8 = f.read(104)
        info = {
            "name": read_string(f, struct.unpack_from("<I", gen8, 100)[0]),
            "bytecode": gen8[1],
            "code_entries": count(f, chunks, "CODE"),
            "extensions": count(f, chunks, "EXTN"),
        }
    exes = [d for d in map(link_date, sorted(folder.glob("*.exe"))) if d]
    info["runner_built"] = exes[0] if exes else None
    info["runtime"] = RUNTIMES.get(info["runner_built"])

    problems = []
    if info["name"] != GAME_NAME:
        problems.append("this is another game: " + info["name"])
    if not info["code_entries"]:
        problems.append("the game code is compiled for Windows (YYC), so no other runner can start it")
    elif info["bytecode"] != BYTECODE:
        problems.append("unknown bytecode version %d" % info["bytecode"])
    if info["extensions"]:
        problems.append("it uses %d native extensions" % info["extensions"])
    if not info["runtime"]:
        problems.append("the GameMaker runtime of this build is not known yet")
    info["problems"] = problems
    return info


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("folder")
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    try:
        info = inspect(args.folder)
    except (BadBuild, OSError, struct.error) as e:
        print("Cannot use this copy: %s" % e, file=sys.stderr)
        return 2
    if args.json:
        print(json.dumps(info, indent=2))
    else:
        for key, value in info.items():
            if key != "problems":
                print("%-14s %s" % (key, value))
        print("OK: this build is known" if not info["problems"] else "Problems: " + "; ".join(info["problems"]))
    return 1 if info["problems"] else 0


if __name__ == "__main__":
    sys.exit(main())
