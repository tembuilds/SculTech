# Testing, quickly

- `bash check.sh`: compiles, 5 s. `bash tools/flat_check.sh`: faces of the suits that would flicker.
- `bash all.sh SCRIPT...`: all game tests in three shares and the pictures of the scripts, four games at once, about a minute. `TESTS=0` for pictures only.
  Gradle runs once, every game then runs from a copy in `build/play/snap`, so sources can be edited meanwhile.
- `tests.sh`, `photo.sh`, `server.sh` and `lan.sh` still go through Gradle, one at a time.
- `tools/launch/*.txt` and `tools/cp.txt` hold the class path. After an update of NeoForge or a library: run `tests.sh` and `photo.sh`, take the command lines of the two java processes,
  and replace the class path. `@SNAP@` stands for the copy of the compiled mod.
- A test that looks at its surroundings (advancements, coils) needs room: `tests.apart(name, ticks, padding, body)`.

## Changing a default of the config
Raise `ModConfig.VERSION` and add a `moved(value, old, new)` line to `ModConfig.update`. Old files then follow, values somebody chose stay.

## Many pictures at once
`DIR=build/photos/NAME bash tools/sheet.sh OUT.png COLUMNS W H PERCENT PREFIX...`: W and H cut a piece out of the MIDDLE. For whole pictures: `1280 720 50`.

## Stutters and flicker
- `all.sh bondFrames`: times every frame of the first bond of a session. `MODS="FILES"` adds mods (Sodium, Iris, Jade) and `JVM="FLAGS"` options for the game.
- `client/WarmUp` loads textures and classes of the symbiote on joining a world, so the first bond does not have to.
- `all.sh joints`: pipes and nodes on blocks. The test `models_do_not_flicker` also checks a pipe end against the block it touches.

- `useItemOn` is also called with an empty hand, and `ItemAccess.forStack` throws on an empty stack: the game crashes. Check `stack.isEmpty()` first. `phase6_empty_hand` clicks every new block that way; add new blocks to it.
- `/clear` counts as a failed command when the player has nothing.
