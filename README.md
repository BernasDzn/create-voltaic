<div align="center">

<img src="docs/branding/banner.png" alt="Create: Voltaic. Real circuits." width="900">

**Real electricity for [Create](https://github.com/Creators-of-Create/Create).**<br>
Turn a shaft, string a wire, design a circuit board, build a computer.<br>
Every volt is worked out by a circuit simulator, not read from a table.

[![Build](https://github.com/BernasDzn/create-voltaic/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/BernasDzn/create-voltaic/actions/workflows/build.yml)
[![Newest build](https://github.com/BernasDzn/create-voltaic/raw/badges/newest.svg)](https://github.com/BernasDzn/create-voltaic/releases)
[![Minecraft version](https://github.com/BernasDzn/create-voltaic/raw/badges/minecraft.svg)](#requirements)
[![NeoForge version](https://github.com/BernasDzn/create-voltaic/raw/badges/neoforge.svg)](#requirements)
[![Create version](https://github.com/BernasDzn/create-voltaic/raw/badges/create.svg)](#requirements)
[![License](https://github.com/BernasDzn/create-voltaic/raw/badges/license.svg)](LICENSE)

[Download](https://github.com/BernasDzn/create-voltaic/releases) ·
[Install](#install) ·
[Your first lamp](#your-first-lamp) ·
[Build from source](#build-from-source)

</div>

> [!NOTE]
> More updates are coming, so back up your world before you install a new version. Bugs and ideas are welcome in the [issues](https://github.com/BernasDzn/create-voltaic/issues).

## What makes it different

- **Circuits behave like circuits.** Batteries sag under load, motors surge when they start, long thin wires waste power, and shorts draw a fault current that blows the fuse. AC is a real waveform, not a number with "AC" written on it.
- **Shaft power and electric power are the same thing.** What a load draws comes back as stress on the generator's shaft.
- **You design the electronics.** Lay out a board part by part, watch it run while you draw, then make it and wire it into the world. Chips are simulated down to their transistors.
- **It belongs in a Create factory.** Boards are etched in basins, laminated under presses and inked by spouts. Goggles, Display Links, schematics and Ponder all work.

## What's inside

<table>
<tr>
<td width="96"><img src="docs/readme/power.png" width="80" alt="Dynamo"></td>
<td><b>Power</b><br>Dynamo, station dynamo and alternator, a thermopile that runs on a campfire, and solar panels that follow your world's sun, clouds and shadows. Lead-acid batteries, capacitor banks, a transformer up to 2400 V, a glowing mercury-arc rectifier, solar chargers, inverters that make mains from a battery, and drives that run three-phase motors at any speed.</td>
<td width="96"><img src="docs/readme/wiring.png" width="80" alt="Voltage regulator"></td>
<td><b>Wiring and control</b><br>Copper wire in three weights, switches, relays, fuses, breakers, voltage regulators, earthing that matters, and lightning that finds the line you left bare.</td>
</tr>
<tr>
<td><img src="docs/readme/machines.png" width="80" alt="Induction motor"></td>
<td><b>Machines</b><br>DC and induction motors, heaters, electrolysis, an arc furnace, lamps, and magnets that lift and sort iron.</td>
<td><img src="docs/readme/instruments.png" width="80" alt="Oscilloscope"></td>
<td><b>Instruments</b><br>Multimeter, panel meters, a watt-hour meter, a synchroscope and a four-channel oscilloscope.</td>
</tr>
<tr>
<td><img src="docs/readme/boards.png" width="80" alt="Thermostat board"></td>
<td><b>Circuit boards</b><br>More than a hundred parts, from resistors and vacuum tubes to timers, op-amps, logic chips, PROMs and a microcontroller you program in a few lines of BASIC, on boards of up to four copper layers. Or draw a chip of your own, and make it out of sand.</td>
<td><img src="docs/readme/radio.png" width="80" alt="Horn speaker"></td>
<td><b>Radio</b><br>Transmitters and receivers you draw yourself, with aerials, tuning, static, Morse tape and data links between machines.</td>
</tr>
</table>

Microphones hear what the world really sounds like: footsteps, creatures, jukeboxes, rain. With [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) installed as well, they hear the players who talk near them: amplify your voice, put it on tape, or send it by radio.

**Telephones** need nothing but two wires. Lift the handset, dial two digits, and watch the exchange work: relays click with every pulse, a shaft climbs and turns to the line you asked for, and a bell rings there. Every step of it is solved as the circuit it was a hundred years ago, your voice included.

**Television** works the way it did in the 1930s. A camera scans the world line by line, trains and creepers included. The picture goes out by radio, and a set draws it with one beam on a glowing tube. Get too far from the mast and the snow comes; turn a hold too low and the picture rolls.

Some villages, and ruins between them, have machines that no longer work: street lamps, a well pump, a mill, a beacon. Trace the fault with a multimeter, mend it, and the order on the wall pays you.

## Machines to print

Thirty-three finished machines come with the mod. The front has only the keys, knobs and lamps. The boards and wires are inside, and every number they show is worked out by those boards: no command blocks.

<table>
<tr>
<td width="33%" valign="top"><img src="docs/readme/voltaic16.jpg" alt="A wooden desk calculator with three rows of red digits and a keypad"><br><b>Voltaic-16</b>: a four-digit calculator that adds, subtracts, multiplies and divides, built from 38 boards</td>
<td width="33%" valign="top"><img src="docs/readme/vault.jpg" alt="A steel wall with a keypad beside an open vault door"><br><b>Vault</b>: four digits open the door, and three wrong ones sound the alarm</td>
<td width="33%" valign="top"><img src="docs/readme/slots.jpg" alt="A red slot machine showing three digits"><br><b>Slot machine</b>: three reels that stop one after another, and pay in coins</td>
</tr>
<tr>
<td valign="top"><img src="docs/readme/departures.jpg" alt="A station board showing platform numbers and trains"><br><b>Departure board</b>: four platforms, and a desk that writes their train numbers</td>
<td valign="top"><img src="docs/readme/theatre.jpg" alt="A theatre sign reading VOLTAIC, framed in lamps"><br><b>Theatre sign</b>: twenty-eight bulbs that chase each other round a name</td>
<td valign="top"><img src="docs/readme/organ.jpg" alt="A cabinet with red, green and blue windows above a row of note blocks"><br><b>Colour organ</b>: play its note blocks, and the windows light up with the pitch and loudness</td>
</tr>
</table>

The largest two belong together. The **Voltaic-65** is a home computer in a hall you can walk through. It has a 65C02 processor, 32 KB of memory, a colour screen, a keyboard, and BASIC to write your own games in. It reads and switches redstone, keeps programs on magnetic tape, and has free slots for boards of your own. There is no emulator in it: the processor is a chip made of transistors, like every other chip in the mod.

<table>
<tr>
<td width="50%"><img src="docs/readme/voltaic65-hall.jpg" alt="A hall with a cabinet of circuit boards for each job on either side, a bus under glass down the middle, and a screen at the far end"></td>
<td width="50%"><img src="docs/readme/voltaic65-desk.jpg" alt="A brass-framed colour screen showing a brick-breaking game, above a keyboard on a desk"></td>
</tr>
</table>

The **Voltaic Works** put that computer to use. It is a factory that keeps as many ingots, sheets and brass in stock as you tell it to: its program reads the meters and the warehouse, raises steam when there is work, starts the crusher, refinery, press and mixer one after the other, and sends each its goods by package. River and steam make the power. The program is plain BASIC, yours to change.

Several of these computers can share **one cable**. A Network Port on each sends messages, hands out readings and loads programs from a store, whose Magnetic Drum keeps them without power as long as a shaft turns it. In the **Computer Centre** one desk watches the power grid and the other runs the works: when the grid is overloaded the second desk switches a machine off, and brings it back when there is power to spare. The factory has a port too, so another computer can read its gauges and press its keys.

With a radio, one Voltaic-65 talks to another a thousand blocks away. A small **outpost** goes with it, for a mine or a farm: it reports what changes there, and switches what you tell it to from home.

<table>
<tr>
<td width="50%"><img src="docs/readme/factory-dashboard.jpg" alt="A wide screen with volts, amps, the state of four machines, the stock of each metal and a log, above windows into the hall"></td>
<td width="50%"><img src="docs/readme/factory-hall.jpg" alt="A long hall with four production cells between two conveyor belts, under a line of lamps"></td>
</tr>
</table>

**Nuclear power** is for late in the game. A pressurised-water reactor of real size heats a Create boiler for up to eighteen engines. Its neutrons, water and steam are worked out piece by piece, and nothing about it is safe by rule: the pumps that cool it and the magnets that hold its control rods run on your circuits. When the lights go out the rods fall, but the fuel stays hot, and somebody had better get those pumps going again. The printed station has a control room, two loops, and a board with two chips that holds the reactor's temperature by itself.

<table>
<tr>
<td width="50%"><img src="docs/readme/nuclear-control.jpg" alt="A control room with five meters, a lever for the control rods and a brass control board on a wooden wall"></td>
<td width="50%"><img src="docs/readme/nuclear-reactor.jpg" alt="A steel reactor vessel under five rod drives, with pipes to both sides"></td>
</tr>
</table>

Open *Machines to print* in the guide to turn each one around, look inside it, read its whole circuit diagram and save its schematic. An operator can also place one directly:

```
/place template voltaic:machines/voltaic16
```

## The guide is in the game

Press <kbd>H</kbd> on an item, while looking at a block, or inside one of the mod's screens. There are lessons for beginners and a page for every block and part. Its circuits run on the page, in the same simulator as the world, so you can throw the switches and burn things out for free.

Eighteen **challenges** lead from lighting a lamp to an SOS by radio and a power station of your own. Each one watches the circuit you built in your world and ticks its steps off as they come true.

<table>
<tr>
<td width="50%"><img src="docs/readme/guide-circuit.png" alt="A guide page with a live circuit: battery, knife switch and lamp"></td>
<td width="50%"><img src="docs/readme/guide-chart.png" alt="A guide page on resonance with a chart of two voltages"></td>
</tr>
</table>

## Install

### Requirements

| | Version | |
|---|---|---|
| Minecraft | 1.21.1 | exactly this version |
| NeoForge | 21.1.256 or newer 21.1.x | other 21.1 builds load, but this is the one we test |
| Create | 6.0.10 or newer, below 6.1 | Flywheel, Ponder and Registrate come inside it |

Sodium and Iris are optional, on the client only. Tested together: Sodium 0.8.13 with Iris 1.8.14-beta.1, and Sodium 0.6.13 with Iris 1.8.12.
Shader packs draw the shadows of wires if they draw those of block entities.

### Steps

1. Install [NeoForge](https://neoforged.net) for Minecraft 1.21.1, or let a launcher such as Prism or the CurseForge app do it.
2. Put Create for NeoForge 1.21.1 in your `mods` folder.
3. Download `voltaic-1.21.1-<version>.jar` from [Releases](https://github.com/BernasDzn/create-voltaic/releases) and put it beside Create.

The mod has to be on **both the client and the server**.

| Download | What it is |
|---|---|
| **v…** | A numbered version, and what most players want. The newest one is marked *Latest* |
| **playtest** | The newest build of `main`, replaced after each change that passes its tests |

## Your first lamp

You need a dynamo, an incandescent lamp, a 120 V bulb and a spool of light copper wire.

1. Turn a shaft at **128 RPM**. A water wheel is slower than that, so gear it up: each large cog driving a small one doubles the speed.
2. Set the dynamo's shaft end on yours.
3. Set the lamp down and put the bulb in with a right-click.
4. Hold the spool. Right-click the dynamo's **+**, then the lamp's **+**. Do the same from **−** to **−**.

It glows after a few seconds. Now press <kbd>H</kbd> and the guide shows you what comes next.

## Build from source

You need JDK 21. The first build downloads Minecraft, NeoForge and Create, and takes a few minutes.

```sh
git clone https://github.com/BernasDzn/create-voltaic
cd create-voltaic
./gradlew build            # everything; the jar lands in mod/build/libs/
./gradlew :mod:runClient   # play with the mod
./gradlew :mod:runServer   # dedicated server, in mod/run
```

On Windows, use `gradlew.bat`.

| Folder | What it holds |
|---|---|
| `solver/` | The circuit simulator, in plain Java. It doesn't need Minecraft. |
| `mod/` | The NeoForge mod: blocks, the electric grid, Create integration, rendering, the guide |
| `docs/layouts/` | Board designs, as the drafting table saves them |
| `tools/` | Generators for board layouts, printable machines and Ponder scenes |
| `art/` | Blockbench models and the scripts that make textures, the logo and the banner |

### Tests

```sh
./gradlew -Pvoltaic.solverOnly=true :solver:check   # the simulator alone
./gradlew :mod:runGameTestServer                    # in-game tests on a real server
```

GitHub Actions runs the solver tests and builds the jar on every push. When a push to `main` passes, it replaces the **playtest** release and redraws the version badges above. A tag such as `v1.0.0` publishes a numbered release, as [Releasing](docs/RELEASING.md) explains. What changed is in the [changelog](CHANGELOG.md).

### Writing guide pages

The guide is Markdown with live circuits in it. [Writing the guide](docs/WRITING_THE_GUIDE.md) explains how to add a page. Every new item needs one.

## Bugs and ideas

[Open an issue](https://github.com/BernasDzn/create-voltaic/issues). For a bug, include the build from the badge or the jar's name, the log, and a schematic of the circuit if you can save one.

## Credits and license

The simulator is derived from [CircuitJS1](https://github.com/sharpie7/circuitjs1) by Paul Falstad and Iain Sharp. The mod is an addon for [Create](https://github.com/Creators-of-Create/Create) and needs it to run. [NOTICE.md](NOTICE.md) has the details.

Create: Voltaic is free software under the [GPL-3.0-or-later](LICENSE). It isn't an official Minecraft product, and isn't approved by or associated with Mojang or Microsoft.

<div align="center"><img src="docs/branding/icon.png" alt="" width="72"></div>
