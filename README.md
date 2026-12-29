# OpenBruisers

**An unofficial project to run Bruisers 2D Boxing on Android, from your own copy of the game.**

> [!WARNING]
> **Not playable yet.** There is no app to install. So far this repository has tools that check and prepare your
> copy of the game, and notes on how the game is built.

## How it will work

The game is made with GameMaker, and its code is stored in a form that does not depend on Windows. It needs
GameMaker's own Android runner of exactly the same version (2024.13.1.242), and an app around it. No streaming and no
Windows emulator.

**You need to own the game.** This repository has no game files. It does not have GameMaker's runner either: that
belongs to YoYo Games and comes with a GameMaker account.

## Planned

- [ ] Start the game on an ARM64 phone
- [ ] A launcher in the style of [OpenBros](https://github.com/dariusaTUFFjr/openbros) and
      [OpenWSE2](https://github.com/dariusaTUFFjr/openwse2): import, saves with backups, options, update notices
- [ ] A 16:9 picture that is never stretched, with the touch buttons beside it on wide screens
- [ ] Touch buttons that match the game and only show when they are needed
- [ ] Touch in the menus
- [ ] Gamepads and keyboards
- [ ] The Undercard mods (a tool to add them is there, see below, but has not made a real modded copy yet)

## Check your copy

You need Python 3.

```
python tools/inspect_build.py "path/to/the game folder"
```

## Add The Undercard

[The Undercard](https://bruisersmod.co.uk) is a mod pack by Hardwater. It changes the game's `data.win`, so it is added
on a PC before the game goes to the phone. You need its zip, and `UndertaleModCli` from
[UndertaleModTool 0.9.2.0](https://github.com/UnderminersTeam/UndertaleModTool/releases/tag/0.9.2.0). Neither is part
of this repository.

```
python tools/prepare_game.py "path/to/the game folder" "path/to/a new folder" --mods BruisersMods.zip --cli path/to/UndertaleModCli.exe
```

- Your game folder is only read. It must be the clean game, without mods, in the version the mods are made for.
- It takes about 1.4 GB of free disk space while it works.
- `--without online_test` leaves a mod out. Without `--mods` and `--cli` you get the plain game.
- The tool runs the script inside the zip, so only use a zip from the mod's own author.

What is known about the build is in [docs/GAME_BUILD.md](docs/GAME_BUILD.md).

## Licence

[MIT](LICENSE), for the code in this repository. Bruisers 2D Boxing and GameMaker belong to their owners, who have
nothing to do with this project.


test delete this immediately
