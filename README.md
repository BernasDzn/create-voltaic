# Create: Voltaic

A realistic electrical addon for [Create](https://github.com/Creators-of-Create/Create) on Minecraft 1.21.1 (NeoForge), built on a circuit solver ported from Falstad's CircuitJS1.

Work in progress: alpha. Expect bugs and world-breaking changes between builds.

## Installing

You need:

| | Version |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.x (built against 21.1.256; any recent 21.1 works) |
| Create | 6.0.10 or newer, below 6.1 (it bundles Flywheel, Ponder and Registrate) |
| Java | 21 (the launcher normally provides it) |

1. Install NeoForge 21.1.x for Minecraft 1.21.1 (installer from [neoforged.net](https://neoforged.net), or a launcher such as Prism or the CurseForge app).
2. Put the Create 6.0.x jar for NeoForge 1.21.1 in the instance's `mods` folder.
3. Download `voltaic-1.21.1-<version>.jar` from [Releases](https://github.com/BernasDzn/create-voltaic/releases) and put it in `mods` too. The **playtest** prerelease is rebuilt on every push to the playtest branch; tagged versions (`v*`) are normal releases. Don't use the `-sources.jar`.
4. The mod is needed on both client and server.

## Builds and CI

GitHub Actions (`.github/workflows/build.yml`) runs on every push to every branch: solver tests, then the full mod build. The jars are attached to each run as the `voltaic-jar` artifact. Pushes to the playtest branch also replace the `playtest` prerelease, and pushing a tag like `v0.1.0-alpha` publishes a release with the jar (a tag with a hyphen is marked prerelease).

## Layout

| Module | What it is |
|---|---|
| `solver/` | Pure-Java circuit solver (Modified Nodal Analysis), ported from CircuitJS1. No Minecraft dependency. |
| `mod/` | The NeoForge mod: blocks, the world grid, Create integration, rendering. |

## Building

Requires JDK 21 (Temurin is fine). Gradle comes from the wrapper; the first build downloads Minecraft, NeoForge and Create, so it needs network access and takes a few minutes.

```sh
git clone https://github.com/BernasDzn/create-voltaic
cd create-voltaic
./gradlew build                                   # everything; the jar lands in mod/build/libs/
./gradlew -Pvoltaic.solverOnly=true :solver:test  # just the solver, no Minecraft downloads
./gradlew :mod:runClient                          # launch Minecraft with the mod
./gradlew :mod:runServer                          # dedicated server (game dir mod/run)
```

On Windows use `gradlew.bat` instead of `./gradlew`.

## Credits

The solver is derived from [CircuitJS1](https://github.com/sharpie7/circuitjs1) by Paul Falstad and Iain Sharp. See [NOTICE.md](NOTICE.md).

## License

GPL-3.0-or-later. See [LICENSE](LICENSE).
