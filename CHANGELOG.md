# Changelog

Versions are numbered `major.minor.patch`, with `-beta` behind a version that is published to be tried out.
The release job takes its notes from the section of the version it publishes (see [docs/RELEASING.md](docs/RELEASING.md)).

## 1.0.1

- Create's wrench now turns nearly everything. New: lamp sockets, wire connectors, electromagnets, lifting magnets and gas tubes, which couldn't be turned at all, and everything that hangs flat on a wall, such as switches, breakers, relays, meters and circuit boards, which could only be turned on a floor or a ceiling. They turn a quarter on the spot and their wires stay on. What you have built stays as it is.
- A lamp socket or wire connector you put down has its + terminal on your left and its - on your right.
- Fixed: a wrench opened or worked the CNC Router and the Tape Transmitter instead of turning them, and lamps and connectors on a floor or ceiling didn't turn along with a schematic.
- Relays on the drafting table are drawn as relays: a case round the whole part, its coil, and its contacts marked NO and NC. Point at a lead to read what it is for.
- Fixed: with a shader pack on, the shadows and unlit digits in the mod's menus could turn white.
- Fixed: with Photon, Bliss and some other shader packs, the glass over the gauges, tubes and relays on circuit boards was drawn solid and hid what is behind it, and the glow of lamps and LEDs became solid blots. Seen working with Photon, Bliss, BSL, Complementary Reimagined, Sildur's Vibrant, MakeUp Ultra Fast and Solas.
- Fixed: with Photon and some other shader packs, the outline round the wire terminal you point at didn't show, and the ghost of the wire you are stringing was drawn solid. Seen working with Photon, Bliss, BSL and Complementary Reimagined.
- Fixed: with Photon and some other shader packs, the sparks of the Tesla coil lost their violet glow, its spark gap was a solid white ball, and the oscilloscope's grid was far too bright. Seen working with the same four.

## 1.0.0

The first public version, for Minecraft 1.21.1 with NeoForge and Create 6.0.10.

More updates are coming, so back up your world before you install a new version. Bugs and ideas are welcome in the [issues](https://github.com/BernasDzn/create-voltaic/issues).

### Electricity
- A circuit simulator that runs while you play: DC, and AC as a real waveform. Loads sag, motors surge, shorts draw a fault current, wires heat and melt.
- Dynamos, alternators, a thermopile, solar panels, batteries, transformers, rectifiers, inverters and motor drives. 1 SU of stress is 1 watt, both ways.
- Switches, relays, fuses, breakers, regulators, earthing, surge arresters, and lightning that finds the line you left bare.
- Motors, heaters, electrolysis, an arc furnace, electromagnets, lamps, gas tubes and a Tesla coil.
- Electric trains under a contact wire, and maglev.
- Multimeter, panel meters, watt-hour meter, synchroscope and a four-channel oscilloscope.

### Circuit boards
- A drafting table on which a board runs while you draw it, up to four copper layers, and a way to make it that mostly uses Create's own machines.
- Well over a hundred parts, from resistors and vacuum tubes to logic chips and a microcontroller you program in a few lines of BASIC.
- Chips of your own, drawn as transistors and made from sand.

### Radio, sound and pictures
- Transmitters and receivers with real carriers, aerials, range and static: Morse, data, tapes and voices.
- Microphones that hear the world, a tape recorder, telephones with a relay exchange, and television.
- Voices of the players nearby, with Simple Voice Chat installed.

### Machines to print
- Thirty-three finished machines as schematics, among them the Voltaic-65 home computer with BASIC, a cable network of them, a factory run by one, a grid control room, and a nuclear power station.

### In the world, and to learn
- Broken machines in villages and ruins, with a repair order that pays for mending them.
- A guide in the game (press **H**): a path from the first lamp to your first circuit board that ticks itself off, lessons, a page for every block and part, circuits that run on the page, and eighteen challenges that watch what you build.

### Known limits
- No converter to FE or RF. A shaft is the way across to other mods.
- When there are more circuits than the processor has time for, they run in slow motion and the game goes on.
- A circuit board sees the television signal only as its average, so boards can't change the picture yet.
