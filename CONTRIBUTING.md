# Contributing

Bug reports and ideas are welcome as issues. For a larger change, open an issue first so that we can agree on it.

## Setting up
1. Install a Java 25 JDK.
2. Clone the repository and open it in your IDE as a Gradle project.
3. `./gradlew runClient` starts the game with the mod.

## Before a pull request
```
./gradlew build
./gradlew runGameTestServer
```
The first compiles the mod, the second runs the game tests on a headless server. GitHub runs both for every pull request.

## Where things are
| Path | What |
|---|---|
| `src/main/java` | The mod. Client classes only under `dev.scultech.client`; common code must never load them |
| `src/main/java/dev/scultech/gametest` | Game tests. Left out of the released jar |
| `src/main/lang` | Texts, one file per part, merged into one `en_us.json` when building |
| `src/visualTest` | A small extra mod that starts the real game and takes pictures |
| `tools` | Java programs that paint the textures and check models |
| `docs` | Design and notes on each part, start with [DESIGN.md](docs/DESIGN.md) |

The `.sh` scripts, and `tools/cp.txt` and `tools/launch`, are shortcuts with the paths of the author's Windows PC in them. You do not need them: everything above works with Gradle alone.

## Rules
- No code, textures or sounds copied from Minecraft or other mods. Vanilla sounds may be referred to by name.
- Keep to the look of the vanilla game: 16x16 for blocks and items.

## Releasing
Set `mod_version` in `gradle.properties`, add it to `CHANGELOG.md`, then push a tag with the same number, such as `v0.1.0`. GitHub builds the jar and publishes the release.
