# OpenBruisers

**An unofficial project to run Bruisers 2D Boxing on Android, from your own copy of the game.**

> [!WARNING]
> **Not playable yet.** There is no app to install. So far this repository has a tool that checks your copy of the
> game, and notes on how the game is built.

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
- [ ] The Undercard mod

## Check your copy

You need Python 3.

```
python tools/inspect_build.py "path/to/the game folder"
```

What is known about the build is in [docs/GAME_BUILD.md](docs/GAME_BUILD.md).

## Licence

[MIT](LICENSE), for the code in this repository. Bruisers 2D Boxing and GameMaker belong to their owners, who have
nothing to do with this project.


test delete this immediately
