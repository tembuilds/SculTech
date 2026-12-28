<p align="center"><img src="src/main/resources/logo.png" alt="SculTech"></p>

<p align="center"><b>Two paths, one body.</b><br>Grow a sculk symbiote and wear it, or build a powered suit and let the machines dress you.<br>You can own both. You can never wear both.</p>

![Two robot arms weld a suit on the gantry](docs/images/gantry.png)

A mod for **Minecraft 26.4.1** on **NeoForge 26.4.1.5-beta** or newer. JEI is supported but not needed.

## Tech suits
Powered by FE, built by machines, improved with modules and ability cards.

| RIVET | STARLING | SILT |
|:---:|:---:|:---:|
| ![RIVET](docs/images/rivet.png) | ![STARLING](docs/images/starling.png) | ![SILT](docs/images/silt.png) |
| Welded and put on you by a robot gantry. Arc lance and servo leap. | Flies to you when you call it, and lets you fly. Cutting laser. | Nanobots that live in you and grow into a suit. Fires a stream of dust. |

## Symbiotes
Take a spore from a shrieker in the deep dark, feed it ichor (liquid experience) and research which strand it becomes.

| Reaver | Stalker | Howler | Brood | Grappler |
|:---:|:---:|:---:|:---:|:---:|
| ![Reaver](docs/images/reaver.png) | ![Stalker](docs/images/stalker.png) | ![Howler](docs/images/howler.png) | ![Brood](docs/images/brood.png) | ![Grappler](docs/images/grappler.png) |
| Close combat. Heals from kills. | Fast and silent. Climbs walls. | Sonic blasts from far away. | Calls creatures that fight for you. | Four tentacles that climb, grab and throw. |

## Machines and logistics
![The tech machines in a row](docs/images/machines.png)

- **Tech:** Thermal Dynamo, Die Press, Laser Focuser, Core Drill, Nanobot Fabricator
- **Sculk:** Incubation Cradle, Sculk Researcher, Symbiote Generator, Spawner Harvester, Ichor Crystallarium
- **Moving things:** Flux Conduits, item and fluid pipes, tanks, Sculk Nodes and the Sculk Coil

## Getting started
1. Install NeoForge for Minecraft 26.4.1 and put the SculTech jar into your `mods` folder.
2. Craft the guide from a book, a copper ingot and a bone. It explains everything.
3. Point at any item of the mod in a menu and hold **G** to open its page.

| Key | What it does |
|---|---|
| **G**, hold | Suit or symbiote on and off |
| **R** | Strike |
| **V** | Move |
| **Sneak + V** | Echo of a symbiote, ability card of a suit |
| **K** | Symbiote upgrades, STARLING link |

All keys can be changed in Options, Controls.

## Building
Needs a Java 25 JDK.
```
./gradlew build
```
The jar appears in `build/libs`. See [CONTRIBUTING.md](CONTRIBUTING.md) for tests and the layout of the project, and [docs/DESIGN.md](docs/DESIGN.md) for the design.

## License
[MIT](LICENSE), Copyright (c) 2026 tembuilds. This covers the code, textures, models and texts of the mod.

Not covered, because it belongs to others:
- `libs/jei-*.jar`: Just Enough Items by mezz, MIT, with its own notice. Only used to compile and not part of the mod's jar.
- `gradlew`, `gradlew.bat` and `gradle/wrapper`: the Gradle wrapper, Apache License 2.0. Not part of the mod's jar.
- Minecraft's own sounds and textures are used from the installed game and are not included. The pictures in `docs/images` show the game, which belongs to Mojang.

SculTech is not an official Minecraft product and is not approved by or associated with Mojang or Microsoft.
