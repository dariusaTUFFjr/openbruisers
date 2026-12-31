# OpenBruisers

**An unofficial project to play Bruisers 2D Boxing on Android, built from your own copy of the game.**

It runs the real PC version with GameMaker's own Android engine: no streaming and no Windows emulator. OpenBruisers adds
touch controls drawn like the game's pixel art, support for two big mods, and the fixes the game needs on a phone.

> [!WARNING]
> **This is a beta.** Whole fights have been played on a real phone, but only on one phone so far.

> [!IMPORTANT]
> **There is no APK to download, and there won't be one.** A finished APK holds the whole game, the mods and GameMaker's
> engine, which belong to their makers. You need to own the game, and you build the app yourself on a PC.
> Please don't share the APK you build.

## What works

- Menus and full fights, tested with v0.8 (build 27483139)
- A 16:9 picture that is never stretched. On wider phones, black bars fill the sides.
- Touch buttons that change with the screen: the menus, fights, corner breaks and training games each have their own,
  named like the prompts in the game
- An editor for those buttons, inside the game's own options
- [The Undercard](https://bruisersmod.co.uk) by Hardwater, and the roster and Holiday Pack from Tae's Enhanced
  Bruiser2D, alone or together
- Crash messages in the style of the game, with a button to copy the details

## Touch controls

In a fight, with the game's default controls:

| Button | Does | Button | Does |
| --- | --- | --- | --- |
| **X** | Jab | **LT** | Plant your feet |
| **Y** | Cross | **LB** | Duck |
| **A** | Left hook | **RB** | Overhand |
| **B** | Right hook | **RT** | Block |
| Left stick | Move | **SLIP** stick | Slip punches |
| **BUTT**, **PUSH**, **CLINCH** | Headbutt, push, clinch | **R3** | Wipe off blood |

L3 does nothing with these controls, but other control schemes in the game use it. The triggers and shoulder buttons are
at the top, so that you can use a claw grip.

To change the buttons, open **Options > TOUCH CONTROLS** from the main menu:

- **Drag** a button to move it. **Tap** it, then use **SMALLER** and **BIGGER** to change its size.
- The **OPACITY** slider goes from 0% to 100%. At 0% you don't see the buttons, but they still work.
- **PREV** and **NEXT** switch between the screens. Each has its own layout.
- **RESET** puts the buttons of that screen back.

## Build it

You need a Windows PC, a 64-bit ARM phone with Android 10 or newer, and:

- your own clean copy of the game, without mods
- [Python 3](https://www.python.org/), [Git](https://git-scm.com/) and a Java JDK 17
- [GameMaker](https://gamemaker.io/) with runtime **2024.13.1.242** and its Android part installed. It has to be exactly
  this version, the one the game was made with.
- the Android SDK with platform 35 and build tools 35.0.0, and [Gradle 8.10.2](https://gradle.org/releases/)
- `UndertaleModCli` from
  [UndertaleModTool 0.9.2.0](https://github.com/UnderminersTeam/UndertaleModTool/releases/tag/0.9.2.0)
- if you want the mods, their zips from their own authors

**1. Check your copy**

```
python tools/inspect_build.py "path/to/the game folder"
```

**2. Prepare the game files**

```
python tools/prepare_game.py "path/to/the game folder" "path/to/a new folder" --cli path/to/UndertaleModCli.exe --mods BruisersMods.zip --roster Bruiser_Enhanced_Roster.zip
```

- Your game folder is only read, never changed.
- Leave out `--mods` or `--roster` if you don't want that mod. `--without online_test` leaves out one part of The Undercard.
- Tested with The Undercard 2026.12.20.2 and Tae's Enhanced Bruiser2D v0.8.0. Other versions may not fit.
- The tool runs a script from inside The Undercard's zip, so only use the zip from its own author.

**3. Build the app**

```
python tools/build_app.py "path/to/the new folder" --work C:/obr-build --sdk path/to/android-sdk --gradle path/to/gradle-8.10.2
```

**4. Install it** with `adb install -r C:/obr-build/openbruisers-test.apk`, or copy the APK to the phone and open it.

Keep the work folder: it has the key your app is signed with. Without it, a newer build can't be installed over the old
one, and uninstalling the old one deletes your saves.

## Known limits

- The controls editor opens from the main menu, not from the pause menu.
- Online features of the mods don't work: they use an unencrypted connection, which Android blocks.
- From Tae's mod, the launcher, cheats, boxer creator and career converter are not included.
- Real gamepads and keyboards are not tested.
- The menus are used with the touch buttons. Tapping an entry directly doesn't work.
- Saves can't be imported or exported yet.

## Planned

The longer list, with what is planned for our own mod, is in [PLANS.md](PLANS.md).

- [ ] A launcher in the style of [OpenBros](https://github.com/dariusaTUFFjr/openbros) and
      [OpenWSE2](https://github.com/dariusaTUFFjr/openwse2): import, saves with backups, options, update notices
- [ ] Tests on more phones, and with gamepads

Notes on how the game is built are in [docs/GAME_BUILD.md](docs/GAME_BUILD.md). The tests are the `tools/test_*.py` files;
they need no game files.

## Licence

[MIT](LICENSE), for the code in this repository. Bruisers 2D Boxing, GameMaker, The Undercard and Tae's Enhanced Bruiser2D
belong to their owners, who have nothing to do with this project.
