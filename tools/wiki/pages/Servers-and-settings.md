## Settings

They are kept with each world, in `serverconfig/voltaic-server.toml`. The server decides, for everybody on it.

| Setting | Normally | What it does |
|---|---|---|
| `cableBurnout` | `true` | Overloaded wires burn through. When off, they still glow and smoke. |
| `burnoutTemperature` | `300` | The temperature in °C at which that happens, 120 to 1000. |
| `lightningSurges` | `true` | [Lightning](guide:wiring/lightning) sends surges down wires, and burns what isn't protected. |
| `villageRepairJobs` | `3` | How often new villages have a [machine to repair](guide:fix/repair_jobs), 0 to 100. 0 is never. Needs a restart. |
| `electricTrainTopSpeed` | `100` | What [electric trains](guide:machines/electric_railway) aim for, in blocks a second, 1 to 200. |
| `maglevTrainTopSpeed` | `150` | The same for [maglev trains](guide:machines/maglev). |
| `reactorBlasts` | `true` | A [reactor](guide:nuclear/index) that bursts or melts down breaks the blocks round it. When off, only the reactor is lost. |

## For a gentler server

Set `cableBurnout`, `lightningSurges` and `reactorBlasts` to `false`. Everything still works and still shows what it suffers, but a mistake costs less.

## Commands

They need operator rights. Terminal numbers are explained under [Commands for operators](guide:fix/commands).

| Command | It does |
|---|---|
| `/voltaic grid` | lists the circuits in this dimension, and names the boards that run in slow motion |
| `/voltaic connect …` | strings a wire without a spool |
| `/voltaic job <structure> [fault]` | sets down a broken machine with a repair order |
| `/voltaic probe …` | puts an oscilloscope's lead on something |
| `/place template voltaic:machines/<name>` | sets down one of the [machines to print](guide:ready/index) |

## When it gets slow

`/voltaic grid` names what can't keep up. A circuit that takes too long runs in slow motion, and the rest of the game goes on. What costs the most, and what to do about it: [It runs slowly](guide:fix/slow).
