# What is in the game build

Read from the files of v0.8 (build 27483139). The app built from them has been played on one phone.

| | |
| --- | --- |
| Engine | GameMaker, runtime **2024.13.1.242**. `data.win` does not name it. The Windows runner was built on 2025-04-16 at 16:57 UTC, 12 minutes before that release came out. |
| Code | Bytecode 17, 6,909 entries. Not YYC, so nothing has to be recompiled. |
| Native extensions | None, and no Steam DLL. |
| Size | About 615 MB: a 525 MB `data.win`, music as `.ogg`, one intro video. |

## Screen

- The game sets its GUI to a fixed **800 × 450 (16:9)** in `oInit`. Menu rooms are 800 × 450 too; fights and training
  are 600 × 400 rooms seen through a camera.
- So there is no wider view to switch on. On a wider phone, the picture has to stay 16:9 and unstretched in the
  middle. The space beside it is where touch buttons can go.
- The pictures lie on sheets of 8192 × 8192 pixels. The engine's shaders ask for medium precision, which can be too
  coarse for that and garbles letters. `build_app.py` asks for high precision.

## Input

- The game uses the *Input* library, with keyboard and gamepad bindings: directions on the D-pad and stick,
  and about eight buttons. The touch buttons act as a gamepad.
- The game was compiled for Windows, so the library has no button numbers for Android. `AndroidHooks.csx` adds them.
- The main menu (`oMenu`) moves an index with up and down and confirms with a button. No tap areas were found there,
  so tapping an entry directly needs extra work.

## Rooms

Sorted by their names only. The touch buttons follow the prompts that the game draws, not the rooms.

| Kind | Rooms |
| --- | --- |
| Menus | `rm_menu` `rm_career` `rm_quick` `rm_arcade` |
| Scenes | `rm_init` `rm_splash` `rm_intro` `rm_aftermatch` `rm_champion` |
| Fights | `rm_match*` `rm_underground` `rm_gymArena` `rm_streetArena` `rm_backyard` |
| Training and jobs | `rm_gymTutorial` `rm_heavybag*` `rm_speedbag*` `rm_treadmillTraining` `rm_skipropeTraining` `rm_woodcutJob` `rm_railworkerjob` `rm_assemblylineJob` `rm_fishing` |
