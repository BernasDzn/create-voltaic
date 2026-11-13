# Create: Voltaic

A realistic electrical addon for [Create](https://github.com/Creators-of-Create/Create) on Minecraft 1.21.1 (NeoForge), built on a circuit solver ported from Falstad's CircuitJS1.

Work in progress: Phase 1 (DC core) is being built.

## Layout

| Module | What it is |
|---|---|
| `solver/` | Pure-Java circuit solver (Modified Nodal Analysis), ported from CircuitJS1. No Minecraft dependency. |
| `mod/` | The NeoForge mod: blocks, the world grid, Create integration, rendering. |

## Building

Requires JDK 21.

```sh
./gradlew build                                   # everything
./gradlew -Pvoltaic.solverOnly=true :solver:test  # just the solver, no Minecraft downloads
./gradlew :mod:runClient                          # launch Minecraft with the mod
```

## Credits

The solver is derived from [CircuitJS1](https://github.com/sharpie7/circuitjs1) by Paul Falstad and Iain Sharp. See [NOTICE.md](NOTICE.md).

## License

GPL-3.0-or-later. See [LICENSE](LICENSE).
