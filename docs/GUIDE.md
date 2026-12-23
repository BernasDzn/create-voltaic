# Create: Voltaic player guide

How to use every block and item in the mod: what it is for, how to place it, how to wire it, how to operate it, and the smallest circuit that shows it working.

---

## 1. The basics you need first

### Wires and terminals

Every wire is **one conductor** joining two **terminals**. A circuit is a loop, so it always needs at least two wires: one on **+** and one on **−**.

- **Sources and loads** (dynamo, battery, motors, lamp, heater, machines, voltmeter) have a **+** and a **−** terminal. Some have two pairs: the transformer (HV and LV), rectifier (AC in and DC out), relay coil, synchroscope. A circuit board has one terminal per pin of its design, each where the pin was drawn.
- **Inline devices** (knife switch, fuse box, resistor bank, ammeter, circuit breaker, solenoid switch, relay contact) have only a **line** and a **load** terminal. They go *into one wire*, normally the + wire.
- A terminal can take several wires. Everything on one terminal is joined.

The basic loop is:

```
source +  ──────────────►  load +
source −  ──────────────►  load −
```

To switch or protect it, cut the + wire with an inline device:

```
source +  ──►  switch line   switch load  ──►  load +
source −  ─────────────────────────────────►  load −
```

**Shorts are real.** A wire from a source's + straight to its own − (or across both terminals of a load) is a dead short: the wire glows, smokes and burns through in under a second. A fuse or breaker in the circuit opens first if it's fast enough. Put a fuse box or breaker right after every battery bank and generator.

### Stringing and cutting wire

Hold a spool and **look at a block**: its terminals are outlined, **+ in red, − in blue, line/load in brass**. The one you would pick is white, and the action bar names it ("Terminal +", "Terminal line", "Terminal − (port 2)").

| Action | How |
|---|---|
| Start a wire | Right-click the terminal you want with a spool. A ghost wire follows you and the action bar shows the length and spool cost. |
| Finish it | Right-click the terminal at the other end. One spool per 8 m (rounded up); creative is free. |
| Cancel | Right-click the same block again, or sneak-right-click the air. |
| Cut one wire | Hold a **Wire Cutter** and aim anywhere along the wire: it lights up yellow and the action bar names both ends. Right-click to cut it; its spools go back into your inventory. |
| Cut wires | Sneak-right-click a terminal with any spool. Every wire on that terminal is cut and drops its spools. |
| Max span | 24 blocks per wire. For longer runs, hop through **wire connectors**. |
| Multiblocks | Clicking any part of a multiblock targets its controller's terminals. |

A spool or multimeter in your hand always acts as the tool on Voltaic blocks, so you never throw a switch or turn a meter's range by accident while wiring. Switches and range knobs are operated with an **empty hand**.

Wire gauges:

| Item | Copper | Rated current | Use it for |
|---|---|---|---|
| Light Copper Wire | 1.5 mm² | 16 A | lamps, control circuits, relays, cards, instruments |
| Medium Copper Cable | 6 mm² | 40 A | dynamo and motor circuits, 2400 V lines |
| Heavy Copper Cable | 25 mm² | 100 A | station dynamo, battery banks, big feeders |

Wire has real resistance, so long thin runs lose voltage, and hot copper resists more than cold (about 4 % for every 10 °C). Overloaded wire heats up: past its rated 90 °C it glows, then smokes, and at about 300 °C it **burns through** and the circuit opens (a server can set the temperature, or turn burning off). Use a thicker gauge, a shorter run, or a higher voltage.

### Reading what is happening

- **Engineer's Goggles** (from Create): look at any electrical block to see its volts, amps, watts, temperatures and state.
- **Multimeter** (item): right-click any electrical block to print every terminal's voltage, the current and power, charge, cable temperatures, and how big the circuit is.
- **Ammeter / voltmeter blocks**: needles you can read from across the room, plus a comparator signal.

### When nobody is near

A circuit runs while any of its blocks is in a loaded chunk, and stands still when the last of them unloads: batteries keep their charge, hot things their heat and meters their count, and it all goes on when you come back. A generator or motor whose own chunk unloads while the rest of the circuit runs coasts to a stop until its shaft is there again. To keep a distant power station running, keep its chunks loaded, as for any Create machine.

### Voltages in the mod

| Level | Where you meet it |
|---|---|
| 120 V DC | dynamo, battery, DC motor, lamps, heater, electrodes, relay coils, PCB machines |
| 240 V DC | station dynamo (factory bus) |
| 240 V AC, 50 Hz | low side of the power transformer, induction motor, rectifier input |
| 2400 V AC, 50 Hz | alternator, high side of the transformer, arc furnace, capacitor bank |

Machines are rated at a voltage. Feed them far less and they run weak; feed them far more and things overheat or burn.

**AC and DC are real waveforms**, so mixing them does what it would in a real plant. A transformer fed DC saturates and draws a current only its winding resistance limits (a fuse or the wire goes); a DC motor on AC just hums and heats. To run DC machines and batteries from the AC grid, use a **mercury-arc rectifier**. **Relays** join any two circuits without connecting them: the coil and contact are separate.

### Speed sets voltage

Dynamos and alternators make their rated voltage at **128 RPM**. Half the speed is half the voltage (and for an alternator also half the frequency). Use a Create speed controller or gearing to get 128 RPM.

---

## 2. Generation

### Dynamo

**What:** a small DC generator. 120 V at 128 RPM, up to 20 A (2.4 kW). The electrical load comes back as stress on the shaft, so a heavily loaded dynamo needs a strong source.

**Place:** like a Create kinetic block. It snaps its shaft to a shaft you place it against; sneak to place freely. The shaft runs straight through, front to back.

**Wire:** armature + and − are the two brass posts on top. The two smaller posts behind them are the field, F+ and F−.

**Operate:** just turn the shaft. It is a shunt dynamo: as it leaves the factory, links on its terminal board put the field across its own output, so it excites itself from the trace of magnetism left in its iron. That takes a second or two, and only works above about 80 RPM: below that the field never catches and the dynamo gives a volt or two. **Sneak-right-click with an empty hand** to step its field rheostat between 96 and 144 V (what it builds up to at 128 RPM with no load). Goggles show voltage, current, and the field current and flux.

Under load a shunt dynamo sags: its armature drops some volts, and the lower voltage weakens its own field. Hold it steady with a **Voltage Regulator** on the field terminals. As soon as anything is wired to F+ or F−, the links come off and the field takes only what you feed it.

**Example:** Creative motor at 128 RPM → shaft → dynamo. Light wire from dynamo + to lamp +, and from lamp − to dynamo −. The lamp lights.

### Station Dynamo (multiblock, 3 × 3 × 2)

**What:** a power-station DC generator: 240 V at 128 RPM, 125 A (30 kW). One steam engine or big windmill runs a whole factory through it.

**Place:** stand in front and place it on the ground. The item lifts itself so the machine stands on the block you clicked: the controller is the middle of the front face, and the machine fills 3 wide, 3 tall, 2 deep, away from you. It needs that space empty or it will not place. Breaking any part breaks the whole machine. The wrench (on any part) turns the whole machine a quarter clockwise about the controller, wires and all, if the space it turns into is free; sneak-wrench picks it up.

**Wire:** + and − bushings on the terminal board on top, and the field posts F+ and F− behind them. Click any part of the machine to aim at them. The field works like the small dynamo's: self-excited until F+ or F− is wired, with sneak-use stepping its rheostat from 192 to 288 V. Its big field is slow: it takes several seconds to build up.

**Operate:** drive a shaft into the **middle of the front face** (the face toward you when placing). Only that face takes the shaft.

**Example:** Creative motor at 128 RPM into the front, heavy wire pair (+ and −) to an electric heater (a heater is a 120 V load, so on 240 V it draws 4×: a good dummy load), or to a 240 V-rated motor bank.

### Alternator (multiblock, 3 × 3 × 2)

**What:** a three-phase AC generator: 2400 V, 50 Hz at 128 RPM, up to 40 kVA. High voltage carries power far on thin cable; a transformer at the far end steps it down.

**Place:** same as the station dynamo (raised placement, shaft into the middle of the front; the wrench turns it).

**Wire:** + (red cap) and − (blue cap) are the brass posts on the terminal box on top. (Three-phase is drawn as one pair for simplicity.) Behind them, on the slip-ring box, are the rotor field's posts F+ and F−.

**Operate:**
- Frequency follows the shaft: 50 Hz at 128 RPM.
- Its rotor field is fed by a small 125 V exciter dynamo on the same shaft, so a new alternator builds up its voltage over a few seconds after the shaft starts turning.
- **Sneak-right-click with an empty hand** to step the field rheostat: 80, 90, 100, 110, 120 %. More field raises the voltage and makes it supply more reactive power (useful when paralleling or feeding motors).
- Wire the field terminals and the exciter comes off the rotor: then the field is whatever you feed it. A **Voltage Regulator** with its pile in series with a 125 V battery or dynamo holds the line voltage at any load.
- Two alternators on one grid must be **synchronised**: same speed and in phase. Join them through a circuit breaker, watch a synchroscope, close when it reads "In step". Closing out of phase gives a huge current surge that trips the breaker.

**Example:** Creative motor 128 RPM → alternator. Medium wire pair to the transformer's HV + and −, and a pair from its LV + and − to an induction motor.

### Voltage Regulator

**What:** a carbon-pile automatic voltage regulator for a dynamo or an alternator. A coil across the machine's output pulls an armature against a spring; the armature squeezes a stack of carbon discs in series with the machine's field. Voltage too high: the coil pulls harder, the pile loosens, its resistance rises (from 4 up to 240 Ω), the field weakens and the voltage comes back. It holds a machine within a percent or two from no load to full load and over a wide range of shaft speed, so a lamp no longer dims when a motor starts.

**Place:** on a wall, floor or ceiling, like a meter.

**Wire:** the lower posts are **sense +** and **sense −**: wire them across the machine's output (or across the far end of a long line, to hold the voltage there). The upper posts are the **pile**: wire it in series with the field.
- Dynamo: dynamo + → pile → F+, and F− → dynamo −. The dynamo still excites itself, through the pile.
- Alternator: battery or small dynamo + → pile → alternator F+, and F− → battery −.

**Operate:** right-click with an empty hand to raise the voltage it holds, sneak-right-click to lower it, along standard values from 24 V to 3000 V (start at 120 V). On AC it reads the RMS voltage by itself. Goggles show the voltage it holds and reads, and the pile's resistance and current. If the voltage it is told to hold is out of the machine's reach (the pile fully squeezed or fully loose), the machine runs as if there were a plain resistor in its field.

**Example:** dynamo at 128 RPM, its armature + and − to a lamp and a DC motor. Regulator sense + and − across the dynamo's + and −; dynamo + → pile; other pile post → dynamo F+; dynamo F− → dynamo −. Set it to 120 V. Load the motor and the voltage stays put.

### Field Controller and the Ward Leonard drive

**What:** a reversing field controller: the handle of a Ward Leonard drive. A Ward Leonard drive is a dynamo whose field you control, wired straight to a DC motor: turning the handle varies the dynamo's voltage smoothly from full reverse through nothing to full forward, and the motor follows at full torque at every speed, with no resistors burning power. It is how mine hoists, big lifts and rolling mills were run.

**Place:** on the floor, handle toward you.

**Wire:** on the back, **supply +** and **supply −** (upper posts) take a steady exciter voltage: a battery or a small dynamo. **Field out +** and **field out −** (lower posts) go to the generator's F+ and F−. Inside are two potentiometers across the supply making a reversing bridge, so the output runs from minus to plus the supply voltage.

**Operate:** right-click with an empty hand to move the handle a notch forward, sneak-right-click a notch back (ten notches each way of off). The field follows the handle in about a second. A redstone signal winds the output back toward off in proportion: at 15 the drive stops whichever way it was going, so a limit switch or a detector rail can stop a hoist at the top.

**Build a Ward Leonard drive:**
1. A dynamo (the generator) driven at a steady speed. Wire its field F+ and F− to the controller's field out.
2. A 120 V battery to the controller's supply.
3. The dynamo's armature + and − straight to a DC motor's armature + and −.
4. The motor's field F+ and F− to the same battery, so its field stays full whatever the armature voltage.

Push the handle forward and the motor runs up smoothly; pull it back past off and it reverses. Fed straight from a 120 V battery both fields run a little strong (about 118 % flux), so the generator gives about 139 V and the motor tops out near 124 RPM; a resistor bank in a field wire trims it. Leave the motor's field on its own links and it misbehaves: on low voltage its field is weak too, so it draws heavy current for little torque. Give a Ward Leonard motor its own steady field.

**Field weakening:** a motor's field rheostat (sneak-use on the motor while its field is on its links) runs it faster on a weaker field, up to 1.25× its speed at 80 % field, at the cost of torque.

### Lead-Acid Battery

**What:** a 120 V, 40 Ah battery (about 4.8 kWh). It charges when the circuit voltage is above its own and discharges when below. A new battery is 50 % charged; the charge stays on the item when you break it. A battery that runs flat stops delivering: over the last few percent its voltage falls away under load, and it gives nothing more until it is charged.

**Place:** the terminals face you. **Batteries placed one behind the other with the same facing** strap together in parallel automatically (busbars), forming a bank. Goggles on any of them show the whole bank.

**Wire:** + is the red-capped post on the lid, − the blue-capped one. In a bank, wire to any one battery.

**Operate:** nothing to click. A comparator reads the charge (0 to 15).

**Example:** dynamo + to battery +, dynamo − to battery −, dynamo at 128 RPM: it charges. Stop the dynamo and a lamp on the battery stays lit.

---

## 3. Wiring and protection

### Wire spools (Light Copper Wire, Medium Copper Cable, Heavy Copper Cable)

See [Stringing and cutting wire](#stringing-and-cutting-wire). 8 m of wire per spool.

### Wire Cutter

**What:** insulated cutters for taking wiring down. A spool can only cut every wire on a terminal at once; the cutter picks out a single wire anywhere along its span, even one hanging out of reach of both ends.

**Use:** hold it and aim at a wire. The wire it would cut is drawn bright yellow and the action bar names both ends ("Dynamo + to Lamp Socket −"). Right-click to cut it: the copper comes back as the spools it took (one per 8 m, rounded up). A wire in front of a lever or switch is cut instead of working the block. Right-clicking a terminal with no wire in the crosshair cuts every wire on that terminal.

**Live wires:** the grips are insulated, so cutting a live wire is safe. It opens the circuit like a switch would, with a spark if current was flowing.

**Recipe:** two iron sheets (jaws), a brass nugget (pivot) and two dried kelp (grips). 238 cuts before it wears out.

### Wire Connector

**What:** a porcelain pin insulator. Cables meet here: use it to run lines along walls and poles, to branch a line, or to hop past the 24-block span limit.

**Place:** on any solid face; it points away from it. It pops off if the block behind it goes.

**Wire:** a + and a − groove. Every wire on the + groove is joined, same for −, so one connector carries a whole pair.

**Example:** dynamo + and − → connector on a pole 20 blocks away → connector 20 blocks further → lamp, + to + and − to − all the way.

### Knife Switch

**What:** a manual knife switch. Inline: it goes in one wire.

**Place:** on a floor, wall or ceiling (on a floor the jaws point the way you face). The wrench turns one on a floor or ceiling.

**Wire:** line = the hinge end (nearest you when placed), load = the jaw end (far end).

**Operate:** right-click with an empty hand to open/close. Spools in hand do not throw it.

**Example:** battery + → switch line; switch load → lamp +; lamp − → battery −. Throw the switch (empty hand) to light the lamp.

### Fuse Box and Cartridge Fuse

**What:** an inline fuse. Blows on sustained overcurrent (it heats up first, so short surges pass), then stays open until you replace the cartridge.

**Place:** on a wall (door facing out), a floor or a ceiling; on a floor the door faces you.

**Wire:** line = the gland on **top** (supply side), load = the gland on the **bottom**. Put it in the + wire right after the source.

**Operate:**
- **Sneak-right-click with an empty hand** to change the rating: 2, 5, 10, 20 (default), 40, 100 A.
- When blown, **right-click with a Cartridge Fuse** to replace it (uses one fuse).

**Example:** dynamo + → fuse box (set 5 A) → DC motor +, motor − → dynamo −. Drive a heavy load with the motor. The motor overloads, the fuse heats ("Fuse heating %") and blows. Lighten the load and replace the cartridge.

### Circuit Breaker

**What:** a resettable inline breaker on a brass panel: opens itself on overcurrent and you close it again. Also the device you use to join alternators.

**Place:** on a wall (front facing out); on a floor it faces you.

**Wire:** line = brass post on **top**, load = brass post **underneath**. In the + wire.

**Operate:**
- Right-click with an empty hand to close/open the lever. It starts **open**.
- Sneak-right-click (empty hand) to change the trip setting: 10, 20, 40, 60 (default), 100, 160 A.
- A **rising redstone edge closes it** (closing coil). It never opens from redstone.
- Comparator reads how close it is to tripping.

**Example:** dynamo + → breaker line; breaker load → lamp +; lamp − → dynamo −. Close it, the lamp lights.

### Earthing and earth faults

**What:** the earth itself is part of every circuit. An **Earth Stake** joins a wire to it through the soil, and every machine with a metal frame (dynamos, station dynamo, alternator, motors, heater, transformer, rectifier, arc furnace, capacitor and resistor banks) has an **earth terminal** on its frame (green markers while you hold a spool).

**Earth stake:** the rod goes down through up to 3 blocks of diggable ground; rock stops it. Its resistance comes from what it is in: wet marsh mud and clay earth best (a few ohms to tens), loam fairly, dry sand and gravel badly, and a stake on rock only bears on the surface (thousands of ohms). Water within 4 blocks wets the ground and lowers it a lot. Several stakes wired together share their soil: a block apart they are barely better than one, a few blocks apart they come close to dividing it. Goggles or the multimeter show the resistance, the current into the earth and how far the rod's voltage rises. A radio board's earth uses its stake's real resistance, so a good earth carries further.

**Why bother:** a machine's insulation fails. It soaks when it stands in rain (a little) or in water (a lot: it leaks tens of milliamps), leakage through damp insulation slowly tracks a path, and a voltage beyond its rating flashes it over at once (a 240 V machine on 2400 V). The winding is then joined to the frame:
- **Unearthed frame:** it floats at the winding's voltage. Nothing trips. Whoever touches it (standing beside it on soil, or in water) becomes the path to earth: a tingle from half a milliamp, gripping past 10 mA on AC, and past that it hurts fast: a tenth of an amp for a second can kill. Dry wooden floors insulate you; water makes it far worse.
- **Frame wired to its own earth stake:** the soil carries a few amps back to the earthed neutral. Too little for a fuse, and the frame still rises to a dangerous voltage, but an **Earth Leakage Breaker** sees it at once.
- **Frame wired back to the earthed neutral (a protective earth wire):** the fault is a short: the fuse blows or the breaker trips.
- **Neutral not earthed at all:** the first fault does nothing (there is no loop back), which is safe until a second fault on the other conductor.

**Earth the neutral:** wire the − (neutral) of your dynamo or the low-voltage side of your transformer to an earth stake. One earthed point carries no current: it only fixes your network's potential to the ground's.

**Wire:** frame earth terminals take wire like any other terminal; use a Wire Connector to gather several. The earth goes through the multimeter and goggles too: a machine's frame voltage and leakage are what to look for.

**Repair:** a failed machine stays failed: break it and place it again (that rewinds it). A soaked machine dries out over about ten minutes out of the water.

### Earth Leakage Breaker

**What:** a two-pole breaker (line and neutral) through one sensing core. What goes out on the line and doesn't come back on the neutral has leaked to earth, through a faulty frame or a person, and past about three quarters of its setting it trips: the rated leakage in about 45 ms, five times it in under 20. It senses AC and DC leakage alike. It does not trip on overcurrent: keep a fuse or breaker for that.

**Place:** on a wall (front facing out), a floor or a ceiling, like the Circuit Breaker.

**Wire:** on **top**, line in (red, +) and neutral in (blue, −); **underneath**, line out and neutral out to the load. Both conductors must go through it: a neutral that bypasses it looks like a leak.

**Operate:**
- Right-click with an empty hand to throw the toggle on or off. It starts **off**.
- Sneak-right-click while it is on presses the **test button**: a resistor around the core that leaks two and a half times the setting. It should trip; if it doesn't, it isn't wired to a live supply.
- Sneak-right-click while it is off changes the setting: **30 mA** (protects people), 100 mA, 300 mA (protects against fires from leakage).
- A comparator reads the leakage as a fraction of the setting: wire it to a lamp for an early warning of damp machines.

**Example:** 240 V mains with its neutral earthed at a stake → earth leakage breaker → induction motor with its frame wired to a second stake. Flood the motor: its leakage climbs past 30 mA and the breaker trips before anyone touching it is hurt.

### Resistor Bank

**What:** a cast-iron grid resistor, inline. Use it as a current limiter, a motor speed control (rheostat) or a load bank. It gets hot (glows) with power.

**Place:** faces you.

**Wire:** line and load are the two studs on top (left and right as placed). In one wire.

**Operate:**
- Sneak-right-click with an empty hand to set: 0.5, 1, 2, 5 (default), 10, 20, 50, 100 Ω.
- A redstone signal shorts out sections: the higher the signal, the lower the resistance, down to almost nothing at 15.

**Example:** dynamo + → resistor bank (20 Ω) → DC motor +, motor − → dynamo −. The motor runs slower; add redstone to speed it up.

Note: it is a series device, not a load by itself. For a dummy load use electric heaters.

### Relay and Contactor

**What:** an electrically operated switch. A **coil** circuit pulls in an armature that opens or closes a **contact** in a separate circuit. Coil and contact can be on different circuits, voltages, even AC vs DC, and over any cable length. This is how a tiny push-button circuit switches a 2400 V line, and how you build relay logic.

| | Coil | Contact rating |
|---|---|---|
| Relay | 120 V DC, 3 W | 10 A |
| Contactor | 120 V DC, 30 W | 100 A |

Pickup at about 70 % of coil voltage, drop-out at about 35 %. Overloading the contact can **weld it shut**.

**Place:** on a wall, front out (on a floor it faces you).

**Wire:**
- Coil **+ and −**: the red and blue posts at the **bottom**, sticking out left (+) and right (−).
- Contact **line** (brass post, top-left) and **load** (brass post, top-right, as you face it). The contact goes in one wire of the switched circuit.

**Operate:**
- Sneak-right-click with an empty hand to rewire the contact between **normally open** and **normally closed**. If the contact has welded, the same click files it apart.
- Gives a redstone signal 15 while pulled in. A comparator reads the coil current.

**Example:** battery A + → solenoid switch → relay coil +, coil − → battery A −. Battery B + → contact line; contact load → lamp +; lamp − → battery B −. A redstone lever on the solenoid switch lights the lamp through the relay.

### Solenoid Switch

**What:** where redstone meets the grid: a small inline switch that is **closed while it gets a redstone signal**. It makes no power, so it goes in a circuit that has a supply.

**Place:** on a wall (floor: faces you). Give it redstone from any side.

**Wire:** line = brass post on top, load = brass post below. In one wire.

**Example:** dynamo + → solenoid switch → lamp +, lamp − → dynamo −, lever next to the switch.

---

## 4. Loads and machines

### Lamp Socket and Light Bulbs

**What:** a lamp socket under a wire guard, and the bulbs that go in it. Each bulb is a real filament lamp rating, printed on its tooltip:

| Bulb | Light at its voltage | Use it for |
|---|---|---|
| 12 V 10 W | 120 lm, light 5 | low-voltage circuits; ten in series run on 120 V, like a string of festoon lights |
| 120 V 60 W | 860 lm, light 14 | ordinary lighting on the 120 V DC system |
| 120 V 100 W | 1690 lm, light 15 | brighter lighting; it still gives full light when the supply sags by 15% |
| 240 V 60 W | 710 lm, light 13 | the 240 V AC system and the 240 V station dynamo bus |
| 240 V 100 W | 1340 lm, light 15 | brighter lighting on 240 V |

The filament is simulated. It heats and cools with a lag (a cold filament has a fourteenth of its hot resistance, so a bulb takes an inrush at switch-on and fades out when switched off), and its light follows its temperature, so a bulb on low voltage glows dim orange and a lamp on the arc furnace's line flickers. The light level is how far the light it actually gives reaches: the distance at which it falls to about moonlight. A bigger bulb lights further; a sagging supply shrinks the pool of light.

**Bulbs wear out.** A bulb lasts 1000 in-game hours (about 42 Minecraft days of burning, about 14 hours of play) at its rated voltage. Life falls as the 13th power of the voltage, as it does for real lamps: 10% over costs 70% of the life, 20% over costs 90%, and twice the voltage burns a bulb out in seconds. Far above that the filament melts at once. Run them 10% under and they last nearly four times as long, for about 30% less light. A bulb taken out keeps its wear (the bar under the icon).

**Place:** on a floor, wall or ceiling. A socket comes empty.

**Wire:** + is the red post, − the black post on the rose. An empty socket or a burnt-out bulb is an open circuit.

**Use:** right-click the socket with a bulb to screw it in (the old one comes out into your hand). An empty hand takes the bulb out. A burnt-out bulb comes out as a Burnt-out Bulb: crush it in Create's crushing wheels to get back brass and iron nuggets.

**Example:** dynamo at 128 RPM, + to socket + and − to socket −, with a 120 V 60 W bulb in. Slow the dynamo to 64 RPM and the lamp dims to orange. Look at it with goggles to see the filament temperature, the lumens and how much of its life is used.

### LED Pilot Light

**What:** a panel indicator lamp that lights the instant current flows and goes dark the instant it stops: there is no filament to warm up or cool down, so it shows fast switching (relays, clocks, Morse) exactly. Inside are a dropping resistor, a small bridge rectifier and the LED, so it works either way round and on AC. It runs at 20 mA and gives a modest light (level 9).

**Place:** on a floor, wall or ceiling; turn it with a wrench.

**Wire:** + and − on the two posts either side of the plate (polarity doesn't matter).

**Use:** an empty hand steps the rated voltage (6, 12, 24, 48, 120, 240 V; sneak to step back). Rate it for the supply it is on: on too little it glows dim, on far too much the LED burns out and stays dark. Right-click a burnt one with a fresh pilot light to swap the insert (wires stay). Use a dye to change the lens: red, amber (orange/yellow), green, blue or white.

**Example:** 24 V battery → relay contact → pilot light rated 24 V. The light follows the contact with no fade.

### DC Motor

**What:** a shunt DC motor: 120 V, 20 A. Speed follows the supply voltage (128 RPM at 120 V, double at 240 V) and sags under load; current follows the stress. Stalled, it draws about 20× its rating, so protect it with a fuse or breaker.

**Place:** like a kinetic block; shaft runs through front to back.

**Wire:** armature + and − either side of the terminal box gland; field F+ and F− on the small posts behind. With nothing on F+ and F− the field sits across the armature through its own rheostat (a shunt motor); wire them to feed the field separately, as in a Ward Leonard drive.

**Operate:** **sneak-right-click with an empty hand** to step the field rheostat from 80 to 120 % field: a weaker field runs the motor faster and gives less torque for the same current. Goggles show the field current and flux.

**Example:** battery + and − → DC motor + and − → shaft → anything. With a resistor bank in the + wire you get speed control; for smooth, efficient, reversible control use a Ward Leonard drive (see **Field Controller**).

### Induction Motor

**What:** an AC squirrel-cage motor: 240 V, 6 kVA (4.8 kW shaft). Runs just under 128 RPM at 50 Hz whatever the voltage, slipping a little more under load. Draws 5–6× current while starting; stalls past about 2.5× its rating.

**Place / wire:** like the DC motor; + (red cap) and − (blue cap) on the terminal box on top.

**Example:** alternator → transformer HV, transformer LV → induction motor → shaft to a fan.

### Electric Heater

**What:** replaces a blaze burner under a Create **basin**: heated (2 kW) or superheated (8 kW) at 120 V. The basin reads it like a blaze burner. It does **not** heat boilers (that would be free energy).

**Place:** directly under the basin; nameplate faces you, terminals at the back.

**Wire:** + and − are the two studs under the terminal hood at the back.

**Operate:** sneak-right-click with an empty hand to switch between heated (2 kW) and superheated (8 kW). Goggles show "Heated (x % power)" or "Not hot enough" when the supply sags.

**Example:** dynamo at 128 RPM (2.4 kW max) → heater in heated mode → basin with a mixer: a heated mixing recipe runs. Superheated needs 67 A at 120 V, so use a station dynamo or battery bank with heavy cable.

### Electrolytic Electrodes

**What:** a rack of electrode plates that sits on a Create **basin** and makes it an electrolytic cell, the way a mixer makes it a mixing basin. Copper anodes hang from the + bus bar, iron cathodes from the − bar. Whatever electrolysis recipe the basin's contents match runs on the **charge** that passes between the plates (Faraday's law: metal moved is proportional to coulombs), so more current means faster work. A working cell is about 2.9 Ω: 5 kW and 42 A at 120 V DC. It needs **DC**: on AC the plates undo in one half cycle what they did in the other, so nothing is made (goggles say so); put a rectifier in front. With nothing to work on, the plates stand in water and pass almost nothing.

Electrolysis recipes:
- **Electrorefining:** crushed copper, iron, gold or zinc ore + 50 mB water → an ingot and three nuggets (copper also has a 10 % chance of a gold nugget), versus one ingot from smelting. 167 C per ore: 4 s at 42 A.
- **Copper plating** of drilled layered boards (see *The fabrication line*).

**Place:** directly on top of a basin; the + bar faces you. Heat under the basin works as for any basin recipe (an Electric Heater for heated recipes).

**Wire:** + (red cap) is on the front bar at the left, − (blue cap) on the back bar at the right.

**Operate:** put ore and water in the basin by hand, funnel or pipe; outputs come out like any basin's (a funnel, chute or a mechanical arm on the basin, or the basin's output to the side). Goggles on the electrodes show the volts, amps, what is being made and how much of the charge has passed.

**Example:** dynamo at 128 RPM → electrodes on a basin with water. Drop in crushed copper ore and take ingots out of the basin.

### Electric Arc Furnace (multiblock, 3 × 2 × 2)

**What:** a 2400 V AC furnace: about 30 kW at power factor 0.75. Smelts anything with a blasting recipe at about two items a second, no fuel, and **recycles** iron and gold tools, armour and gear back into most of their metal. Its arc flickers the lights on the same line.

**Place:** on the ground; the tapping spout faces you, the shell fills 3 × 2 × 2 away and to both sides. The wrench turns it a quarter if there is room.

**Wire:** the + (red cap) and − (blue cap) posts at either end of the terminal box at the foot of the masts. Must be AC at 2400 V.

**Operate:** right-click with ore or old iron/gold gear to load it; empty hand takes the output. Funnels work too.

**Example:** alternator at 128 RPM → medium wire pair → arc furnace. Insert raw iron: iron ingots come out.

### Mercury-Arc Rectifier

**What:** the bridge from AC to DC: 240 V AC in, 120 V DC out, up to 10 kW. One-way, so a battery on the DC side cannot push back. The bulb glows violet when the arc is struck.

**Place:** faces you.

**Wire:** four posts on the corner columns. AC in + and − = the **front** pair, DC out + and − = the **back** pair; red cap is +, blue cap is −. The two sides are separate circuits.

**Example:** transformer LV + and − → rectifier AC + and −; rectifier DC + and − → DC lamps, a battery bank or electrodes on a basin.

### Power Transformer (multiblock, 2 × 2 × 2)

**What:** an oil-filled 25 kVA transformer: 2400 V on the tall bushings, 240 V on the short front ones. Works both ways (step down for a factory, step up for a long line). AC only.

**Place:** faces you; the clicked block becomes the front-right corner and the transformer fills one block further to your left and one block away (2 × 2 × 2). The wrench turns it a quarter clockwise about that corner if there is room; the wires stay on their bushings.

**Wire:**
- HV + and − (2400 V): the **tall bushings toward the back** of the lid.
- LV + and − (240 V): the **short bushings at the front**.

**Operate:**
- Right-click with an empty hand: tap +1 step (+5 %). Sneak-right-click: −1 step. Range −10 % to +10 %.
- Overloaded, the oil heats ("Overloaded: the oil is overheating").
- Fed DC it saturates and draws a heavy current through its windings: keep it on AC.

**Example:** alternator → HV; LV → induction motor or electric heaters via a rectifier.

### Capacitor Bank

**What:** power-factor correction on the 2400 V line: four switched steps of 5 kVAr. Their leading current cancels the lagging current of induction motors and the arc furnace, so cables and the alternator carry real power and the far-end voltage holds up.

**Place:** faces you.

**Wire:** + and − bushings on top at the back. Wire it across the same 2400 V line as the loads (+ to the line's +, − to −).

**Operate:**
- Sneak-right-click with an empty hand: cycle 0 to 4 steps in.
- A redstone signal overrides it: one step per quarter of signal strength.
- A step taken out waits until its bleeder resistor has drained it before it can go back in.
- Lamps on the front show which steps are in.

**Example:** alternator → arc furnace, plus the capacitor bank on the same line. Goggles on the alternator: power factor rises as you add steps.

### Electromagnet

**What:** a one-tonne lifting magnet: a copper coil in a cast-steel yoke, a real inductive load on 120 V DC (about 2.4 kW: 27 A cold, 20 A once the coil is hot). It pulls iron things to its pole face and holds them there for as long as it is energised: iron ingots and tools, iron armour, minecarts, iron golems, anvils and iron blocks. Stone, wood, gold, copper and the like are not magnetic and ignore it.

**Place:** the pole face points the way you clicked (against a ceiling it hangs face down); sneak to point it the other way. It needs no support.

**Wire:** + and − on the two posts on the terminal box at the back, away from the pole face. DC only: on AC the coil's inductance holds the current down and the magnet does nothing useful.

**Operate:**
- The coil is a big inductance, so it takes seconds to build its field after the circuit closes, and a little longer to grab a block at contact. Open the circuit and the field collapses just as slowly; whatever it holds is dropped when the pull is gone.
- At contact it holds some 40 tonnes of iron, but it lets go once there is a gap of about 3 cm: a block with a rail or a half slab of iron in front of it is a poor hold. Loose items are pulled from about a third of a block away; the pull is weaker the lower the voltage.
- Items that reach the face stick to it in a 3 × 3 pattern (9 stacks). A funnel, mechanical arm or hopper next to it can take them out, but nothing can be put in.
- A magnet over a Create belt or depot lifts the iron off it and leaves everything else: put a funnel or arm beside the magnet for a separator.
- Under a sand, gravel or anvil block it holds the block up, and drops it when switched off: a trap. A magnet above rails catches minecarts.
- A Create contraption (gantry, rope pulley, piston) that carries the magnet takes its wires along: they follow it to the same terminals as long as the new span is under 24 m, otherwise the copper drops.
- Goggles show voltage, current, coil temperature, the field at the face, the pull on the block in front and what it is holding.

**Magnetic separation:** a magnet over a Create belt or depot carrying ore pulls the magnetic mineral out of it as iron nuggets, which stick to the face like any other item. Crushed gold ore (magnetite black sand), crushed copper ore (pyrrhotite) and sand are caught easily; the more current, the more nuggets. Weakly magnetic minerals such as hematite (red sand) or marmatite (zinc ore) are not caught: the pull on them is a hundred times too weak for a magnet like this, as in real life, where they need a high-gradient separator. Each stack is passed once, and then carries "Magnetically separated". If the magnet's nine slots are full it leaves the ore alone, so put a funnel on its side. It adds no machine: it is Create's own belt and a magnet.

**Rating:** it overheats only if it is over-volted for a long time (above 200 °C the coil burns open). Rewind a burnt coil by sneak-right-clicking with 4 Light Copper Wire.

**Example:** dynamo at 128 RPM → heavy cable → magnet hanging over a belt of mixed items: iron ingots go into the magnet and a funnel on its side lets them out into a chest.


### Lifting Magnet

**What:** an electro-permanent lifting magnet, as cranes use. An NdFeB magnet and an AlNiCo magnet sit side by side between steel poles, with two pulse windings round the AlNiCo. A pulse on the **grab** winding turns the AlNiCo to match the NdFeB: the two fluxes add and leave through the pole face, and the magnet holds iron with **no power at all**. A pulse on the **release** winding turns the AlNiCo back: the flux circulates inside and the face lets go. It starts released. That makes it the magnet for a Create gantry, rope pulley, piston or bearing: a contraption takes a plain electromagnet off the grid, but a lifting magnet keeps its grip.

**Place:** like the electromagnet: the pole face points the way you clicked (against a ceiling it hangs face down); sneak to point it the other way. A flag window on the top turns red while it is magnetised.

**Wire:** four posts on the terminal box: grab + and − on the left, release + and − on the right. Feed each winding from a 120 V DC supply through its own switch or relay, both − to the supply −.

**Operate:**
- Hold the grab switch for about 4 s at 120 V, until the flag turns red, then let go: the magnet stays magnetised. A single short tick of current does nothing, the AlNiCo does not turn.
- Do the same on the release winding to let go (the goggles say "Released" and the flag goes dark).
- Pulse it once over an iron block, or a stack of iron blocks, and it holds them against their weight without a supply. A magnetised magnet over loose iron items and belts works like the electromagnet.
- On a gantry or rope pulley, magnetise it, lower it on an iron block and lift: the block goes with the magnet, as only the block touching the face is held. Carry it anywhere, then pulse the release winding to drop it. The magnet's wires stay on the blocks they went to and string again where it is put down, within 24 blocks; otherwise the copper drops.
- A magnet that is broken and placed again is released. A magnet that is moved by a contraption keeps its magnetisation.
- Goggles show both winding currents, "Magnetised 100%" or "Released", coil temperature, the field at the face and the pull on the block in front, and whether it holds it.

**Rating:** about 28 tonnes at contact, and little once there is a gap of a few millimetres. The pulse windings are rated for seconds: held on for minutes they burn out (above 200 °C). Rewind burnt windings by sneak-right-clicking with 8 Light Copper Wire; a magnet that burnt while holding goes on holding.

**Example:** dynamo → 120 V line → two knife switches, one to the grab winding and one to the release winding of a magnet on a rope pulley over a pile of iron blocks.

---

## 5. Instruments

### Ammeter

**What:** a moving-coil panel meter in series with the line. Needle plus comparator output.

**Place:** floor, wall or ceiling.

**Wire:** line and load are the two posts sticking out either side of the case. It goes in one wire.

**Operate:** right-click with an empty hand to change range: 30, 150, 300 A full scale. "Off scale!" if over.

### Voltmeter

**What:** reads the voltage between its + and − posts (red + on the left, blue − on the right of the case). Floor, wall or ceiling.

**Operate:** right-click with an empty hand to change range: 150, 300, 3000 V.

**Example:** dynamo + → voltmeter +, dynamo − → voltmeter −. Turn the shaft: the needle reads ~120 V at 128 RPM.

### Frequency Meter

**What:** reads AC frequency, 45 to 55 Hz. + (red, left) and − (blue, right) posts either side of the case, wired across the AC line.

### Watt-Hour Meter

**What:** counts the energy that goes through it, in kilowatt-hours, like the meter on a house. Inside the glass is a Thomson recording wattmeter: two copper coils carry the load current, a small armature on the spindle takes a little current from the line, and the push between them is the true power at every instant. A copper disc on the same spindle turns between two red brake magnets, so it spins at a speed proportional to the power: 4 Wh per turn. A gear train behind the dials counts the turns. It reads DC and AC alike, at any power factor and on distorted waveforms, because nothing in it depends on frequency.

**Why:** find out what a factory, a furnace or a whole street really uses over a day, compare a generator's output with what reaches the loads, see how much a battery bank took in and gave back, or bill each player on a server for their power. The disc is also a quick visual load indicator: you can see a heater switch on from across the room.

**Place:** upright only, as real disc meters must hang plumb: on the floor (two feet), on a wall (lugs) or under a ceiling (a rod). Turn it with a wrench.

**Wire:** four posts on the terminal cover, facing you. The left pair is the **line** (+ red, − blue): the supply side. The right pair is the **load**: what it feeds. The meter's own couple of watts (the voltage circuit, 30 kΩ across the line) is taken on the line side, so it doesn't count itself.

**Reading:** five dials, left to right 1000, 100, 10, 1 and (red ring) 0.1 kWh per division; neighbouring pointers turn opposite ways, as on a real register. Read each dial as the figure the pointer has last passed. Or right-click it with an empty hand, or look with goggles (sneak for the meter constant and its own consumption). The register wraps at 9999.9 kWh.

**Behaviour:** the disc takes about a second to spin up and run down. Below about 12 W it doesn't start (pivot friction), as with real meters, and it never creeps on no load. If power flows back from the load side (a battery or a generator on the load side feeding the line), the disc turns backwards and the dials run down. The count is saved, and goes on as long as any part of its circuit is in a loaded chunk.

**Redstone:** a comparator reads a short pulse (15, for 4 ticks) each time a whole kilowatt-hour goes past, forwards or backwards: count it with a circuit board, or send it anywhere with a Redstone Link.

**Display Links:** Energy (the register), Power, Voltage, Current.

**Example:** 240 V AC bus → line posts; load posts → an electric heater (8 kW). The disc turns at about 33 rpm and the units dial moves one division every 7.5 minutes.

### Synchroscope

**What:** tells you when two AC machines are in step. The left pair of posts (+ red above, − blue below) goes to the running bus, the right pair to the incoming machine. Wire it across the breaker that will join them.

**Reading:** needle still at 12 o'clock = in step. Spinning clockwise = incoming fast. Comparator output peaks at 15 in phase, so comparator → breaker makes an **automatic synchroniser**.

### Multimeter (item)

Right-click any electrical block. Prints terminal voltages, current, power, charge, cable count and temperature, AC frequency and power factor, and the circuit size and solve time.

### Oscilloscope

**What:** a 4-channel scope that draws voltage and current against time, for any circuit within reach of its probe leads. Its front face shows the live trace. It keeps the last 5 minutes of every channel, so you can stop it and look back at something that already happened (a breaker trip, a motor start, a fuse blowing).

**Place:** on a bench or floor, on a wall (it hangs from a hook by its handle, screen facing out) or from a ceiling (on a hanger). No wiring of its own. Recipe: brass sheets, glass pane, 2 electron tubes, brass casing, redstone.

**Operate:** right-click it to open the screen. Hover any button for a tooltip.
- **RUN / SINGLE / AUTO:** RUN shows live; click it again to stop. SINGLE captures the next trigger, then stops. AUTO (autoset) fits every trace to the screen and picks a timebase that shows a few cycles (with nothing to trigger on, such as DC, it rolls slowly).
- **Per channel:** − / + for volts (or amps) per division, ▲ ▼ to move the trace up or down, × to unplug the probe.
- **TIME:** 1 ms to 30 s per division. **WAVE / RMS:** WAVE draws the instantaneous waveform; RMS draws DC values and AC RMS over time, like a chart recorder.
- **TRIG:** source channel (OFF rolls freely), rising or falling slope, and mode: AUTO locks when triggered and rolls otherwise, NORMAL keeps the last trigger, SINGLE captures one and stops. **LEVEL** sets the trigger voltage.
- **MATH:** multiplies CH1 × CH2 or CH3 × CH4. With a voltage on one and a current on the other, the readout gives real power P, apparent power S and the power factor PF.
- **Looking back:** stop it, then drag across the screen to scroll through the 5-minute history.
- The line under the screen shows each channel's reading.

### Scope Probe (item)

**What:** the leads for the oscilloscope. Probes never load the circuit, and the leads reach 48 blocks from the scope. Recipe (shapeless): light copper wire + red dye + black dye + brass nugget.

**Voltage:** right-click a terminal for the tip, then right-click a different terminal for the ground lead. Both must be on the same circuit. The probe highlights terminals the way a spool does.

**Current:** sneak-right-click a terminal to clamp round its wires. It reads the current flowing *into* that terminal, so a generator's + reads negative while it supplies a load.

**Plug in:** right-click the oscilloscope with the clipped probe. It takes the first free channel (all four used: unplug one on the screen). Sneak-right-click in the air to unclip a probe you haven't plugged in.

**Example:** clip the tip on a dynamo's +, ground on its −, and use the probe on the scope. Sneak-clamp a second probe on the dynamo's + and plug it in too. Press AUTO: CH1 reads ~120 V DC and CH2 the load current. Turn MATH on to see the dynamo's output power.

---

## 6. Circuit cards (PCBs)

You design a circuit at the drafting table, fabricate it into a card, and lay the card down as a **circuit board** where it runs. The board is simulated at transistor level on its own fast solver, many sub-steps per game tick.

### Circuit Board

**What:** a finished card laid in the world: a thin green plate covering the block, with every part on it in 3D, its traces under the solder mask, and a terminal post standing on every pin.

**Place:** use a circuit card (tested or not) on a floor, wall or ceiling. The board lies the way the drafting table drew it, its top row on the far edge. The wrench turns a board on a floor or ceiling a quarter turn; sneak-wrench (or break it) to get the card back, exactly as it was (a burnt card stays burnt).

**Wire:** every pin is a terminal post right where it was drawn, capped in its kind's colour: **VCC** red, **GND** black, **IN** blue, **OUT** yellow. A design can have as many pins of each kind as it needs (up to 32 in all), so a board can take several supplies, grounds, inputs and outputs. Hold a wire spool to see each post's name (VCC 1, IN 2, OUT 1, ...). Pin voltages are measured from the first GND pin, as on a real board, so a pin needs just one wire. Pins on the same net are joined by the board's copper: current can pass through the board from one to the other.

**Operate:** toggle switches, push buttons and potentiometers on the board work by hand: right-click the part. A switch flips, a button stays down for half a second, a potentiometer turns a tenth of its travel per click (sneak to turn it back). The comparator reads the first OUT pin as a fraction of the supply.

**Supply:** a card is designed for a supply voltage (set in the drafting table, default 12 V). Below 80 % it browns out; **above 1.5× it burns out for good**, and more than 25 W of dissipation burns it too (a 60 W lamp straight off an output pin will do it: drive a relay coil instead). The same 1.5× holds for its signal pins, unless a resistor stands between the pin and the first part behind it: an input through a 10k resistor or a divider takes far more than the supply. Since the grid is 120 V, set your design's supply to 120 V to run it straight off a battery or dynamo.

**Pins:** each pin couples to the grid as a real circuit would. Once a tick the board and the grid each hand the other their Thevenin equivalent (a voltage behind a resistance), so analog levels cross the edge correctly: a pot divider on the board loads down under a lamp, a weak supply sags inside the board too, and a grid divider on an input is loaded by the board. An input pin has a 100 kΩ pull-down to the board's GND, so an open input reads low; drive it with a voltage (e.g. battery → solenoid switch → pin). An output pin is whatever the board drives it with (a transistor, a divider) behind 1 Ω of trace; wire it to a relay coil, a meter, a speaker, or another board's input.

**Redstone:** a board with a Redstone Reed Relay or a telegraph key reacts to redstone beside it (the reed relay closes, the key keys).

### Drafting Table

**What:** where cards are designed. Right-click to open the drawing board (16 × 16 grid, one point per pixel of the placed board).

**Using the screen:**
- Pick a tool from the list on the left: type to search it, scroll for more. Besides traces, pins and the basic parts it has every part under **Board parts** below.
- **Pins go anywhere, as many as you like** (up to 32): VCC, GND, Input and Output. Each new pin takes the lowest free number of its kind (IN 1, IN 2, ...). Click a pin with its own tool again to remove it. Each pin becomes a terminal post at that spot on the placed board.
- **Name your pins.** Click a pin with the move tool (or the hand tool) and type a name of up to 12 characters in the box under the part list: `CLK`, `SEND`, `Heater 6.3V`. A VCC pin's own supply voltage goes in the small box beside it. The name shows in the pin list, on the placed board's posts when you hold a wire spool (`CLK (IN 1)`), and in the goggles readout. Names are labels only: the pin's number and kind still decide how it works. The ready-made layouts come named.
- Drag between grid points to lay two-terminal parts and traces. A potentiometer spans three points: drag from one end; the middle point is its wiper.
- Click a switch, button or potentiometer while the circuit runs to work it, as you would on the placed board.
- **Interact** (under Tools) only works things: flip inputs, press buttons, turn pots, select a part to change its value, without ever placing anything. **Move** picks up a part, label or pin and drops it where you let go (pins keep their number and their wires).
- Transistors go on a point with their leads on neighbours: scroll or press R to turn them.
- Right-click removes. Jumpers hop over traces. **Ctrl+Z** undoes and **Ctrl+Y** (or Ctrl+Shift+Z) redoes, Clear and Load included.
- Set a part's value in the Value box (SI prefixes work: 4.7k, 100n, 2u2).
- Set the board **Supply** voltage and **Name**.
- The circuit **runs live** while you draw: nets are tinted by voltage and dots crawl along parts with current. Click an input pin to flip it between the supply and 0 V; the panel lists the first few inputs and outputs with their state.
- **Plot mask** prints the photomask (costs 1 acetate film + 1 ink sac).
- Right-clicking the table with a card, board or mask copies its design onto the table.
- **Save** keeps the layout on your computer, like a Create schematic: a `.pcb` file named after the board in the `pcb_layouts` folder of your game folder. Saving under the same name updates it. **Load** lists your saved layouts, then the mod's own ready-made ones (radio, logic, computer and sensor boards); search them by name or group, hover one to preview it, and click it to put it on the table. Copy `.pcb` files to share layouts with other players or take them to another world.

Problems the table flags: no GND pin (the board needs one to measure from), and a VCC pin on the GND net. A board without a VCC pin is fine: a passive board (a divider, a filter) runs off its inputs. A mask with problems will not be drilled.

### Creative PCB Table

The same drawing board, but **Print** hands over a finished, tested card for free. Creative mode only; no recipe.

### Copper layers, vias and planes

Board copper is real metal. Every trace is 0.6 mm wide copper foil (35 µm thick on a single-sided board, 60 µm on the plated outer layers of a layered one) and it carries its current the way the foil would: it warms with the square of the current, sheds heat to the board and the air, and **melts open at 1085 °C**. A plain trace takes about 2 A for as long as you like (around 35 °C), runs hot at 5 A (about 170 °C), melts in about a minute and a half at 8 A and in seconds at 20 A or more. Plated copper is thicker and takes more. A melted trace stays open on the placed card (goggles list it, smoke and sparks show it); repair the card to replace the copper.

Two traces side by side share the current, so doubling a trace up on the other side of a double-sided board halves what each carries. Holes (vias, plated through-holes) and wire jumpers carry current too.

**Layers:** the chips at the top right of the drawing board set how many copper layers the board has (**1L**, **2L**, **4L**; click for more, right-click for fewer) and which one you draw on (**T**op, inner **1** and **2**, **B**ottom; keys 1 to 4). The active layer is bright, the rest dimmed beneath it; click the active chip again to see it alone. Parts and pins go through every layer; only traces and plane ties belong to one.

**Vias:** a via joins every signal layer at its point. Drop one from the list, or press **V** while dragging a trace: the trace so far is laid, a via goes where you stopped, and you carry on drawing on the next layer. V alone just steps to the next layer. Hovering a point on a layered board rings every point it is joined to on any layer.

**Planes (4 layers):** an inner layer can be poured as a **Plane**, a solid sheet of copper (usually ground or the supply) that spreads current wide and runs cool. Holes pass through it in a clearance ring unless you join them to it with a **Plane tie**. A plane takes no traces.

You can print layered boards at the Creative PCB Table, or make them in survival on the same fab line with a few extra basin steps (see *Layered boards (survival)*).

### The fabrication line (survival)

| Step | Machine | In | Needs | Out |
|---|---|---|---|---|
| 0 | Compacting (Create press + basin, heated) | 3 paper + phenolic resin + copper sheet | | Copper-Clad Laminate |
| 1 | Drafting table | design | 1 acetate film + 1 ink sac | Photomask |
| 2 | CNC Router | laminate (board slot) + photomask (second slot) | shaft at the back | Drilled Board |
| 3 | Compacting (Create press + basin, **heated**) | drilled board + dry film photoresist | heat under the basin (Electric Heater) | Laminated Board |
| 4 | UV Exposure Unit | laminated board + the same photomask | 120 V (400 W lamp; won't strike below 84 V) | Exposed Board |
| 5 | Mixing (Create mixer + basin) | exposed board + 50 mB **developer** | | Developed Board |
| 6 | Mixing, **heated** | developed board + 100 mB **etchant** | heat under the basin | Etched Board + 100 mB spent etchant |
| 7 | Mixing | etched board + 50 mB **stripper** | | Bare Copper Board |
| 8 | Spout filling | bare board + 50 mB **green solder mask ink** | | Masked Board |
| 8b | Spout filling (optional) | masked board + 25 mB **white legend ink** | | masked board with legend (assembly twice as fast) |
| 9 | Assembly Bench | masked (or bare) board in the jig + parts in the tray | 120 V solder pot (300 W, ready at 230 °C) | Assembled Card (untested) |
| 10 | Test Fixture | assembled card | 120 V, 60 W (≥96 V) | Circuit Card (pass) or the card with its faults written on |

The wet and printing steps are ordinary Create recipes in a basin or under a spout, so they automate like the rest of your factory (belts, depots, pipes, funnels). Boards keep their design and fabrication record through them. The heat for laminating and etching comes from an **Electric Heater** under the basin, so those steps draw real grid power, and a sagging supply that can't keep the heater hot stops them.

General rules for the Voltaic fab machines (CNC router, UV unit, assembly bench, test fixture):
- **Right-click with a board or supply to load it; empty hand takes the board out** (or the supply if there is no board).
- Funnels can insert boards and supplies and pull out only finished boards, so the line automates with belts and funnels.
- The CNC router takes its shaft at the **back**. Faster shaft = faster work.
- Electric machines have + and − terminals at the back, low near the floor; 120 V.
- Shortcuts cost quality: no solder mask lets joints bridge, a cold solder pot leaves bad joints. The test fixture finds the faults.

Each machine:

- **CNC Router:** drills one hole per lead and pin, time per hole falls with shaft speed. Needs a photomask whose design is sound.
- **UV Exposure Unit:** a light integrator counts the dose (8 s at full power), so a low supply only makes it slower.
- **Basin steps:** one basin per bath is easiest (a developer basin, a heated etching basin, a stripper basin), fed by pipes from fluid tanks. Spent etchant collects in the etching basin's output; pump it away.
- **Assembly Bench:** right-click with resistors, capacitors, inductors, diodes, MOSFETs or jumpers to fill the tray; empty hand (with no board in the jig) takes parts back. It says which parts are short.
- **Test Fixture:** bed-of-nails test; good cards become Circuit Cards, bad ones come out unchanged with the faults (open, short, bad joint) in the tooltip so a filter can sort them.

### Layered boards (survival)

Double-sided and 4-layer boards use the same machines as single-sided ones: no new machines, just a few extra basin steps. The mask costs **one acetate film per layer** (plus one ink sac), and the drafting table shows the layers, holes and vias before you plot.

**Why bother:** a layered board fits much more circuit in the same 16 × 16 card, traces cross on the other side instead of needing jumpers, the plated outer copper is thicker (60 µm against 35 µm) so traces carry more current before they run hot, a 4-layer board can pour ground and supply **planes**, and plated holes take solder well, so assembly makes **half as many cold joints**.

**Double-sided (2L):**

| Step | Machine | In | Out |
|---|---|---|---|
| 0 | Compacting, **heated** | 2 glass pane + phenolic resin + 2 copper sheet | 2 Double-Sided Laminate |
| 1 | Drafting table | a 2-layer design + 2 acetate film + 1 ink sac | Photomask |
| 2 | CNC Router | double-sided laminate + photomask | Drilled Panel (holes not yet plated) |
| 3 | Electrolytic Electrodes on a basin | drilled panel + 100 mB **copper plating bath** | Drilled Board (plated) |
| 4 on | the normal line from step 3 (photoresist, UV, develop, etch, strip, mask, assembly, test) | | Circuit Card |

Plating passes 2300 C through the cell: about 55 s at the full 42 A of a 120 V supply, longer on a weak one. That is enough copper (about 0.76 g) to line every hole 25 µm thick.

**4-layer (4L):** the two inner layers are etched first on a double-sided laminate (the **inner core**), then bonded between two outer foils, then drilled, plated and finished like a double-sided board.

| Step | Machine | In | Out |
|---|---|---|---|
| 1 | Drafting table | a 4-layer design + 4 acetate film + 1 ink sac | Photomask |
| 2 | Compacting, **heated** | double-sided laminate + dry film photoresist | Laminated Inner Core |
| 3 | UV Exposure Unit | laminated core + the 4-layer photomask | Exposed Inner Core (takes the design) |
| 4 | Mixing | exposed core + 50 mB developer | Developed Inner Core |
| 5 | Mixing, **heated** | developed core + 100 mB etchant | Etched Inner Core + 100 mB spent etchant |
| 6 | Mixing | etched core + 50 mB stripper | Inner Core |
| 7 | Compacting, **heated** | inner core + 2 Bonding Sheet | Multilayer Blank |
| 8 | CNC Router | multilayer blank + the **same** photomask | Drilled Panel |
| 9 | Electrolytic Electrodes on a basin | drilled panel + 100 mB plating bath | Drilled Board, then the normal line from step 3 |

The router only drills a multilayer blank with the mask its core was exposed with, so keep the mask with the batch. One mask does every step of one design and is never used up.

### Fab materials

| Item | Recipe |
|---|---|
| Phenolic Resin | Mixing (heated): 2 coal + water |
| Kelp Ash | Smelt (or campfire) dried kelp |
| Soda Ash | Mixing (heated): 2 kelp ash + water |
| Acetate Film | Compacting: 2 paper + slime ball |
| Dry Film Photoresist | 3 acetate film + glowstone dust (makes 8, one per board) |
| Green Solder Mask Ink (fluid) | Mixing (heated): phenolic resin + green dye + iron nugget → 500 mB |
| White Legend Ink (fluid) | Mixing (heated): phenolic resin + white dye + bone meal → 500 mB |
| Developer | Mixing: soda ash + water |
| Ferric Chloride Etchant | Mixing (heated): crushed raw iron + 2 kelp ash + water |
| Resist Stripper | Mixing (heated): soda ash + limestone + water |
| Spent Etchant | comes out of every etched board |
| Double-Sided Laminate | Compacting (heated): 2 glass pane + phenolic resin + 2 copper sheet → 2 |
| Bonding Sheet | Mixing: glass pane + phenolic resin + 2 copper sheet → 2 (resin-soaked glass cloth with an outer copper foil) |
| Copper Plating Bath (fluid) | Mixing (heated): crushed raw copper + kelp ash + water → 1000 mB (10 panels) |
| Resistor | clay ball + coal + copper nugget |
| Capacitor | paper + copper sheet |
| Inductor | iron nugget + light copper wire |
| Diode | redstone + copper nugget + iron nugget |
| N-Channel MOSFET | polished rose quartz + redstone + 3 copper nuggets |
| P-Channel MOSFET | polished rose quartz + glowstone dust + 3 copper nuggets |
| Wire Jumper | copper nugget |

All the baths and inks are ordinary fluids: carry them in plain buckets, pipe them, store them in fluid tanks.

Intermediate boards (Drilled Panel, Drilled, Laminated, Exposed, Developed, Etched, Bare Copper, Masked, Assembled Card, and the inner core stages and Multilayer Blank) carry the design with them; you only make them on the line.

### Schematics

Create schematics copy Voltaic builds whole: placed boards keep their card (layout, parts, pins, settings) and every wire between the copied blocks is strung again, terminal to terminal, when the schematic is printed. Settings are copied too: a breaker's or fuse's rating, an earth-leakage breaker's sensitivity, a field rheostat, an alternator's excitation, a regulator's set point, a scope with its leads and knobs, a loop aerial's bearing, and everything on the creative instruments. What a block *holds* is not: batteries come out new and magnets empty. Wires to blocks outside the schematic's area are left out.

This works with the creative **Print**, with a **schematicannon** (each board costs a finished card of the same design), and with anything else that places blocks with their data (structure blocks, /clone).

### Board parts

Every part is simulated as the real device, so it works (and fails) the way the real one does; nothing is a fixed number. Hover a lead of a part with three or more leads in the drafting table to see which lead it is. Parts that light up or move do so on the placed board too.

| Part | What it does | Value | Recipe |
|---|---|---|---|
| LED | Lights when forward current flows (about 2 V drop; blue and white about 3 V). Needs a series resistor: past about 3× its 20 mA rating it burns out open. | colour (1 red, 2 yellow, 3 green, 4 blue, 5 white) | redstone + glowstone dust + copper nugget + glass pane (×4) |
| NPN / PNP Transistor | Bipolar transistor: collector current is about hFE times the base current, until it saturates. Leads: base (left), collector (top), emitter (bottom). | gain hFE | polished rose quartz + redstone + copper nugget + iron nugget (NPN) or zinc nugget (PNP) (×4) |
| Power VFET | Vertical-channel power FET with triode-like curves: the drain current falls smoothly as the gate goes negative. Leads as the MOSFET. | μ | polished rose quartz + iron sheet + redstone + 2 copper nuggets (×2) |
| Triode | Valve amplifier. Leads: anode, grid, cathode and two heater leads. Needs about 6.3 V on the heater and takes a few seconds to warm up before it conducts. | μ (amplification) | electron tube + iron nugget + copper nugget |
| Power Pentode | Power valve with a flat plate curve (a current source for the anode). Leads as the triode plus a screen grid. | μ | electron tube + iron sheet + copper nugget |
| Thyratron | Gas-filled valve that latches: once the grid lets it fire it conducts with about 15 V across it until the anode current stops. | control ratio | electron tube + glowstone dust + copper nugget |
| Neon Bulb | Strikes at its rated voltage, glows orange, keeps glowing down to about two thirds of it. With a resistor and capacitor it blinks on its own. | strike volts | glass pane + glowstone dust + iron nugget (×2) |
| Voltage Regulator Tube | Glow tube that holds a steady voltage across itself over a wide range of current, glowing violet. | volts | glass pane + glowstone dust + iron nugget + brass nugget |
| Barretter | Iron wire in hydrogen: its resistance climbs as it heats, so it passes a nearly constant current over a range of voltages. | amps | glass pane + 2 iron nuggets + zinc nugget |
| Miniature Bulb | Tungsten filament lamp: low resistance cold, glows when hot, burns out well above its rating. | rated volts | glass pane + brass nugget + iron nugget (×2) |
| Varistor | Almost no current below its rating, then clamps hard. Protects against surges; a big enough surge fails it short. | clamp volts | zinc nugget + lapis lazuli + copper nugget (×4) |
| Glass Fuse | A thin wire that heats with current squared; it blows open after too much current for too long. | amps | glass pane + zinc nugget + iron nugget (×4) |
| Signal Relay | A real coil (resistance and inductance) pulls in an armature with a few ms delay and clicks. Leads: coil +, coil −, common, normally open, normally closed. | coil volts | light copper wire + iron nugget + copper nugget + glass pane |
| DPDT Relay | The same with two sets of contacts. | coil volts | signal relay + 2 copper nuggets |
| Redstone Reed Relay | A switch closed by redstone: give the placed board a redstone signal (a lever, button or redstone dust beside it) and it closes. | | glass pane + redstone + iron nugget + copper nugget |
| Panel Voltmeter / Ammeter | Moving-coil meters with a needle that swings and settles. The voltmeter draws 1 mA at full scale; the ammeter has a small shunt. They read on the placed board, and the highest reading goes to the comparator. | full scale | brass nugget + glass pane + iron nugget + resistor (volt) or copper nugget (amp) |
| Digit Stepper | A stepping-relay counter showing 0 to 9. Each pulse on the step coil advances it one digit when the pulse ends; the reset coil returns it to 0. Leads: +, − (step), reset. Keeps its count when the world reloads. | coil volts | cogwheel + light copper wire + iron nugget + paper |
| Buzzer | A real self-interrupting buzzer: the coil pulls the diaphragm, which opens its own contact and springs back, about 470 times a second at its rated voltage. Lower voltage buzzes softer; below about half it stays silent. You hear it on the placed board. | rated volts | note block + light copper wire + iron nugget (×2) |
| 4-Bit Shift Register Chip | A CMOS chip of about 160 transistors in a 14-lead package ("Logic chips" group). On each rising CLK edge it shifts SER into Q1 and every bit up one, or, while LOAD is high, takes P1-P4. CLR high clears it at once. Q4 is also the serial out: wire it to the next chip's SER (same CLK) for 8, 12, 16 bits. Leads 1-7 along the far row: SER, P1, P2, P3, P4, LOAD, GND; 8-14 back along the near row: CLK, CLR, Q4, Q3, Q2, Q1, VCC. Runs on 3 to 15 V; over 18 V it fails shorted. | | polished rose quartz + 2 redstone + 2 iron nuggets + black dye + N- and P-MOSFET + lapis lazuli (×2) |
| Dual D Flip-Flop Chip | Two rising-edge D flip-flops in one package, each with Q, /Q and a clear (high clears). Leads: CLR1, D1, CLK1, NC, Q1, /Q1, GND, then /Q2, Q2, NC, CLK2, D2, CLR2, VCC. Wire /Q to D for a divide-by-two. | | as the shift register, with glowstone dust instead of lapis (×2) |
| 4-Bit Register Chip | Four D flip-flops on one clock with a load enable: on each rising CLK edge, while EN is high, Q1-Q4 take D1-D4; with EN low they keep what they hold. CLR high clears them. Leads as the shift register's with D for P and EN for LOAD (lead 1 unused). | | as the shift register, with an emerald instead of lapis (×2) |
| 4-Bit Adder Chip | S1-S4 and COUT are A + B + CIN, rippling through four full adders of 28 transistors each. Leads 1-8: A1, B1, A2, B2, A3, B3, A4, GND; 9-16: B4, CIN, S1, S2, S3, S4, COUT, VCC. | | as the shift register, with nether quartz instead of lapis (×2) |
| Quad 2-to-1 Mux Chip | Four switches on one select: each Y follows its B while SEL is high, else its A. Leads 1-8: SEL, A1, B1, Y1, A2, B2, Y2, GND; 9-16: Y3, B3, A3, Y4, B4, A4, NC, VCC. | | as the shift register, with an amethyst shard instead of lapis (×2) |
| 16x8 PROM Chip | Sixteen 8-bit words, read by address: A0-A3 pick a word and D0-D7 show it. Inside, an address decoder and a transistor in the matrix wherever a 1 is programmed. Program it in the drafting table: select the chip and type the 16 bytes in hex, address 0 first (`6010438100` = 60, 10, 43, 81, 00 ...). Creative: right-click a placed board with an empty hand (anywhere but its switches and knobs) to open its ROM editor: flip bits, type bytes, or paste all 16, then Write; the board is rebuilt with the new program, wires kept (a tab per PROM if it has several). Leads 1-8: A0, A1, A2, A3, D0, D1, D2, GND; 9-16: D3-D7, NC, NC, VCC. | program (hex) | as the shift register, with paper instead of lapis (×2) |
| Thermistor | A glass-bead NTC thermistor: its resistance falls steeply as it warms (the B law, B = 3950 K), so a divider with a fixed resistor makes a thermometer. It senses the air at the board (biome, day and night, rain, and fires, lava, furnaces, blaze burners, electric heaters, ice and snow within two blocks), lagging it by about 10 s, and it warms itself a little with its own current. Fails open above 300 °C. | ohms at 25 °C | copper wire (light) + iron nugget + clay ball |
| Photocell | A cadmium-sulphide photocell (LDR): its resistance falls as a power law of the light (about the 0.7th power), 100 times faster to brighten than to darken (tens of ms up, seconds down), and is a couple of hundred times its value in the dark. It senses sky light (sun, moon, weather) and lamps at the board's block. | ohms at 10 lux | copper wire (light) + glass pane + redstone |
| Photodiode | A silicon PIN photodiode, anode first. Light makes a current out of the anode proportional to the light and its area: short it for a light meter, leave it open for a solar cell of about 0.5 V. | area, mm² | copper wire (light) + nether quartz + glass pane |
| Carbon Microphone | A capsule of carbon granules in series with the supply: sound pressure squeezes them and its resistance follows the waveform. It hears the game's sounds within about 16 blocks (louder with distance falling off as 1/r), at the pitch they were played; couple its signal out through a capacitor. | ohms at rest | copper wire (light) + charcoal + iron nugget + paper |
| Search Coil | An air coil whose inductance rises near iron (and falls near copper and gold: eddy currents). It reads the blocks within three blocks of the board, soft iron by its ferrous fraction (an iron block beside it is about +2.5 %). Put it in an oscillator (or an LC tank) and the frequency shifts, a metal detector. | henries in free air | 3 copper wire (light) + stick |
| Dual Op-Amp (VT358) | Two operational amplifiers in an 8-lead DIP, built of bipolar transistors: runs on 3 to 32 V, inputs reach from ground, the output swings to within about a volt and a half of the supply, about 1 MHz gain-bandwidth. Leads in order: 1OUT, 1IN-, 1IN+, GND, 2IN+, 2IN-, 2OUT, VCC. Use it as a comparator (with a resistor from the output back to IN+ for hysteresis), a follower, or an amplifier. | | polished rose quartz + 2 redstone + 2 iron nuggets + black dye + NPN and PNP transistor + gold nugget (×2) |
| Label | Text printed on the board, nothing electrical. | text | (drafting table only) |

**Logic chips** are real transistor circuits solved with the rest of the board, not lookup tables: inputs left unconnected float low, a slow or bouncing edge is a real edge, and two outputs wired together fight and heat the chip. Drive every input (a pin, a switch to VCC with a pull-down resistor to GND, or another chip). Hover a lead in the drafting table to read its name.

**Burnt-out parts** smoke and stay dead (a fused LED, a blown fuse, a cooked valve). Goggles list them. Right-click the dead part on the placed board with a new one of the same kind to swap it in.

**Sensor circuits.** A sensor on a board reads the world around it: a thermistor the air, a photocell the light, a microphone the sounds, a search coil the iron nearby. Put a thermistor or photocell at the bottom of a divider with a fixed resistor above it, feed that midpoint to one input of a Dual Op-Amp and a reference voltage (a second divider, or a source on an input pin) to the other, and the op-amp is a comparator that flips as the reading crosses the reference. Add a resistor from the output back to the non-inverting input and it gains hysteresis, so it does not chatter at the threshold. Wire an LED to the output, or a transistor driving a relay, and the board is a thermostat (the thermistor next to a heat source, the LED or relay as the heater) or a daylight switch (a photocell in the open, the lamp on in the dark). Swap the two inputs to reverse which side switches on. The reading follows the world: a thermistor takes seconds to follow a fire, a photocell darkens slowly, and boards under a roof see only lamps.

**Ready-made sensor layouts.** Press **Load** on a drafting table and pick one from the *sensors* group; each runs on a 12 V supply (+ to `12V`, − to `GND`). The pot marked on the board (SET, SENS or NULL) moves the point where each one switches; as drawn it stands at the value in the table. OUT is about 10 V when high and can drive a relay coil through a transistor, another card, or a comparator beside the board.

| Layout | Does |
|---|---|
| Thermostat | OUT and the LED are on while the air at the board is colder than about 60 °C. Put it by the furnace or heater it watches. |
| Daylight Switch | On in the dark (below about 20 lux), off in daylight. Lamps light it too, so keep it out of the light it switches. |
| Speed Governor | A small dynamo on the shaft gives `TACHO` its speed as 0 to 24 V. OUT rises when the shaft is above half speed and falls below it, smoothly rather than on and off: feed it back to whatever loads or brakes the shaft. |
| Sound Trigger | A bang, a bell or a note block nearby switches it on for 2 to 3 seconds. |
| Metal Detector | On when iron comes within about a block of its search coil. Turn NULL until the LED just goes out with nothing near. |

### Example: a NOT gate card (inverter)

1. Drafting table, Supply 120 V. Place a VCC pin and a GND pin.
2. N-MOSFET with its source (bottom lead) traced to the GND pin. Resistor from VCC to its drain (top lead). The default 10k is fine for driving another card; use **1k** if the output has to pull in a relay coil (the coil is about 4.8 kΩ).
3. An Input pin (IN 1) on a free point traced to the gate (left lead). An Output pin (OUT 1) on a free point traced to the drain.
4. Click IN 1 in the screen to flip it: OUT 1 goes low when IN 1 is high.
5. Creative: print at the creative PCB table. Survival: plot the mask and run the line.
6. Lay the card down as a board. Battery + and − → the board's VCC and GND posts. Battery + → solenoid switch → IN 1. OUT 1 → relay coil +, coil − → battery − (use the 1k version), and let the relay contact switch a lamp. The lamp is on until you pull the lever on the solenoid switch.

### Example: the Voltaic-4 computer

A 4-bit computer built from four chip boards wired together. The four layouts are in the drafting table's **Load** list, in the *computer* group. Two of them use four copper layers: print those at the creative PCB table, or make them in survival as *Layered boards (survival)* shows. A ready-made Create schematic of the whole build, supply, clock and wires included, closed in a copper cabinet with a lamp display on its front, is `docs/layouts/computer/voltaic4_computer.nbt`: put it in your `schematics` folder and print it (see *Printing the schematics* below).

| Board | Chips | IN pins | OUT pins |
|---|---|---|---|
| Program Counter (4 layers) | adder, mux, register | 1 CLK, 2 CLR, 3 JMP, 4-7 IMM0-3 | 1-4 PC0-3 |
| Program Memory | PROM (holds the program) | 1-4 A0-3 | 1-8 D0-D7 |
| Accumulator (4 layers) | mux, adder, register | 1 CLK, 2 CLR, 3 LDA, 4 ZERO, 5-8 IMM0-3 | 1-4 A0-3, 5 CARRY |
| Output | register, 4 LEDs | 1 CLK, 2 CLR, 3 OUT, 4-7 A0-3 | 1-4 Q0-3 |

Inputs run down the left edge of each board in that order, outputs down the right edge, VCC and GND in the top corners.

**Each step** (one rising clock edge): the memory's word at address PC drives everything. Bits 7-4 are JMP, LDA, ZERO, OUT and bits 3-0 are a number, IMM.

- JMP: the PC loads IMM instead of counting up.
- LDA: A becomes IMM + A, or IMM + 0 when ZERO is set too.
- OUT: the output register (and its LEDs) takes A.

So `60` loads 0 into A, `43` adds 3, `10` shows A, `81` jumps to address 1, and bits combine (`C3` adds 3 and jumps to 3). The program is the PROM's text in the drafting table: up to 16 bytes in hex. In creative you can also change it on the placed board: right-click it with an empty hand to open the ROM editor. The layout comes with `60104381`: count up in threes and show each number (0, 3, 6, 9, 12, 15, 2, ...). The schematic's PROM holds `6010C1` instead: load 0, show it, then add 1 and jump back to the show step, so it counts 0, 1, 2, 3, ... 15, 0.

**Wiring it** (light wire is plenty):

1. A 5 V supply: + to every board's VCC, − to every board's GND.
2. A clock: the creative function generator on square wave, 2 Hz, amplitude 2.5 V, offset 2.5 V. + to CLK (IN 1) on the counter, accumulator and output boards, − to the supply's −. Slower is fine (a lever and a 5 V source work too); faster than 2 Hz isn't, see below.
3. A clear line: a creative DC source set to 5 V with its output on *redstone* (− to the supply's −) to CLR (IN 2) on the same three boards, and a lever beside it. Lever on holds the computer cleared; lever off and it runs from address 0. Flip it on and off to restart the program.
4. Memory D0-D3 (OUT 1-4) to the counter's IMM0-3 (IN 4-7) and to the accumulator's IMM0-3 (IN 5-8).
5. Memory D7 (OUT 8) to the counter's JMP (IN 3). D6 (OUT 7) to the accumulator's LDA (IN 3), D5 (OUT 6) to its ZERO (IN 4). D4 (OUT 5) to the output board's OUT (IN 3).
6. Counter PC0-3 (OUT 1-4) to the memory's A0-3 (IN 1-4).
7. Accumulator A0-3 (OUT 1-4) to the output board's A0-3 (IN 4-7).

The LEDs read Q3 to Q0 left to right.

**The lamp display** (in the schematics). The Output board's LEDs are small, so the cabinets show the number on four amber 120 V LED pilot lights instead, each switched by a relay (they snap on and off; a filament lamp fades):

1. A **Relay Driver** board (in the same *computer* group): four channels, each a 2.2 kΩ base resistor into an NPN transistor that pulls one relay coil to ground, with a diode across the coil (it catches the coil's kick when the transistor lets go) and a 4.7 kΩ resistor beside it. Pins: IN 1-4 (`Q1`-`Q4`), OUT 1-4 (`COIL1`-`COIL4`), VCC (`COIL+ 120V`) and GND.
2. The Output board's Q0-3 (OUT 1-4) to the driver's IN 1-4, the driver's GND to the 5 V supply's −.
3. A 120 V supply for the coils: + to the driver's VCC and to each relay's coil +; − to the 5 V supply's −.
4. Each driver OUT to its relay's coil −.
5. A second 120 V supply for the lights, wired to nothing else: + to each relay's line post, each relay's load post to a light's +, the light's − back to this supply's −.

Keep the lamps on their own supply. A relay's contacts are a separate circuit from its coil, so the lamps then make a small circuit of their own. Joined to the logic's ground, every relay click forces the whole board circuit into tiny time steps: a cased receiver cost five times as much a tick, ran slow, and misread words.

High bit on the left as you face the cabinet, as the LEDs. While the number changes, a relay can let go a moment after the next one picks up, so a light may flicker for a tick (3 to 4 can flash 7).

**Sending results by radio.** The computer can send every number it shows to a far station through the radio data link (see *Data over the air* under Radio):

1. Change the program (the PROM's text in the drafting table) to `60100000000000000000C1`: the same count by one, but each OUT is followed by eight idle steps (`00`), so a word (about 3 s) has gone out before the next one starts. At 2 Hz that is a word every 5 s. (For the count in threes: `604310000000000000000081`.)
2. A Data Sender on the same 5 V supply. Accumulator A0-3 (OUT 1-4) to the sender's IN 1-4, and memory D4 (OUT 5) to its SEND (IN 5) too: each OUT instruction presses SEND for one clock step while A holds the number.
3. Sender OUT 1 to a Keyed Valve Transmitter's IN 1, grounds joined, as in *Data over the air*.
4. At the far end, the receiver chain into a Data Receiver, and the receiver into a second Output board: OUT 1-4 to its A0-3 (IN 4-7), READY (OUT 5) to its CLK (IN 1), and its OUT (IN 3) to its own 5 V. Its LEDs then follow the count (the first word after power-up can be garbled).

For two computers to swap results, give each its own sender, transmitter and receiving chain on two different frequencies.

**Printing the schematics.** Copy the `.nbt` file into the `schematics` folder of your game folder. Put an **Empty Schematic** in Create's **Schematic Table** and pick the file: you get a Schematic. Use it to place the ghost where you want the build (it shows wires as it will lay them).

- *Creative, instantly:* hold the placed schematic and use the **Print** button in its tool menu. Everything appears at once, wires and settings included.
- *Schematicannon:* put the schematic in a schematicannon with a **Creative Crate** beside it (or, in survival, chests holding the materials). Each board costs its own card, the same design; the creative crate gives any. The supplies come with their voltages and the clock with its 2 Hz; the wires are strung once the blocks at both ends are down.
- The cabinet: an industrial iron floor, copper casing walls with brass edges, a glass roof to look in through. The front has the lamp display in a brass plate and, on its left, the CLR lever. The boards sit inside on the floor (PC, ROM and accumulator at the back, the Output board, clock, CLR source and 5 V supply in front of them), the relays hang on the back wall, and the relay driver and the two 120 V supplies (coils, lamps) sit by the lamps.
- The lever comes printed **on**: the computer waits, cleared, while the cannon finishes. Flip it off and it counts on the lamps. Flip it on and off to start again from 0.

**The radio pair: `voltaic4_emitter.nbt` and `voltaic4_receiver.nbt`.** The whole link, wired, set and tuned, as two wider cabinets (tested printed 5 blocks apart, side by side):

- *Emitter:* the computer with the radio program and its lamp display, a Data Sender on its accumulator, and the Keyed Valve Transmitter hung on the front wall as a panel (beside the lamps, its telegraph key in reach), its 90 V and 6.3 V supplies behind it. Its aerial is a 5-block mast on the roof with an insulator on top, the earth stake in the ground behind the cabinet.
- *Receiver:* the One-Valve Receiver hung on the front the same way, with its dial and reaction in reach (22.5 V and 6.3 V behind it), on its own mast and stake. Inside, an Audio Amplifier (12 V), a Tone Detector (12 V), a Data Receiver and an Output board (5 V), and the same lamp display showing each word.

1. Print the emitter, then the receiver about 5 blocks beside it, both on open ground (the masts need the height). Give the valves a few seconds to warm up.
2. Flip the emitter's lever off: about every 5 s it sends the number its own lamps show.
3. At the receiver, the Tone Detector's LED flickers with the bits, and about 3 s after each word its lamps show the same number. The first word after printing is usually garbled; then 1, 2, 3, ... 15, 0. If the game runs slow (goggles show the boards behind real time, and `/voltaic grid` names them) words can still come out wrong: the pair keeps a little more than one processor core busy.
4. If the far lamps don't follow (another transmitter nearby, or a very different distance): put the emitter's lever **on** (it stops sending), hold the transmitter board's telegraph key, and at the receiver turn the reaction up until the headphones whistle, and then a good way further (about 20 % more: a strong station close by otherwise pulls the set into step with itself and the whistle dies), then the dial until the whistle is a middle-pitched tone (about 800 Hz). The Tone Detector's LED should light while you hold the key and go dark when you let go: if hiss lights it, turn its sensitivity down a little. Let go of the key and put the lever off.

**The crystal receiver: `voltaic4_crystal_receiver.nbt`.** The same receiving cabinet with the radio set swapped for one board: the Crystal Carrier Receiver hangs on the front wall (its dial and CARRIER lamp in reach) and its OUT goes straight into the Data Receiver. No valves to warm, no amplifier, no tone detector, no reaction to set; it runs off the cabinet's 5 V alone. It hears only a carrier that is near (up to about 60 blocks from the emitter), and it comes printed already tuned to the emitter's transmitter.

1. Print it beside the emitter in place of `voltaic4_receiver.nbt` (tested 5 blocks apart, like the pair).
2. Flip the emitter's lever off. The CARRIER lamp blinks with the bits, and the lamps follow the count as with the valve receiver.
3. If they don't (a different transmitter, or the emitter changed): put the emitter's lever on, hold its telegraph key, and turn the crystal board's dial until the CARRIER lamp lights. Let go: it goes dark. Then put the lever off.

Hold a wire spool or wear goggles to read any post's name and voltage (`TONE (IN 1)`, `READY (OUT 5)`): every board in these schematics has named pins.

**Why 2 Hz:** each board is its own circuit, and boards wired to each other pass levels once a game tick. A step goes clock, then counter, then memory, then the other boards: three ticks at least, so allow four or five ticks between clock edges. Inside one board, chips run as fast as their transistors allow.

### Radio

Draw a radio on a card and it really is one: the board runs its tuned circuits at their carrier frequency (hundreds of kilohertz) and its aerial couples to every other aerial in the world. Waves cross the world instantly and pass through blocks; what decides whether a station is heard is power, the height and length of both aerials, their earths, tuning, and distance. Atmospheric noise hisses in the background, louder at lower frequencies.

**Radio parts** (drafting table, "radio" group):

| Part | What it does | Value |
|---|---|---|
| Tuning Coil | A coil with a slider: right-click the placed part to raise its inductance, sneak-right-click to lower it (5 % to 100 % of its value). A tap moves it 0.1 % (a few hundred hertz: fine enough to set a beat note); hold the button to sweep, faster after a few seconds. | henries |
| Variable Capacitor | Turning plates, worked the same way. Coil and capacitor together set the frequency a circuit rings at. | farads |
| RF Coupler | Two coils on one former, one turning inside the other: the knob sets how tightly they couple (2 % to 90 %). In a valve set that knob is the reaction. | henries (each coil) |
| Crystal Detector | A galena crystal and cat's whisker: rectifies the faint carrier so the headphones hear what it carries. Needs no supply. | |
| Headphones | Very sensitive: a nanowatt is loud. Like an ear, they turn a very loud station down rather than roar. Heard softly within about 5 blocks of the board. | ohms |
| Board Loudspeaker | A small loudspeaker on the board, heard about 25 blocks around. Needs real audio power (an amplifier). | ohms |
| RF Ammeter | A hot-wire meter for the carrier current: use it to tune a transmitter's aerial for the most current. | full scale amps |
| Telegraph Key | Hold right-click on the placed key to close it; let go to open it. | |
| Spark Gap | Two brass balls: it fires when the voltage across it reaches its rating, rings whatever capacitor and coil it discharges, and quenches when the current dies. | strike volts |
| Coherer | A tube of metal filings: radio-frequency volts across it make it conduct, and its tapper (the coil leads, in series with a battery) knocks it loose again. | tapper volts |
| Aerial post / Earth post | Pins for the aerial and its earth. | |

**Aerials.** Stack **Aerial Masts** and cap them with an **Aerial Insulator** (insulators also go on walls and ceilings, pointing out of them: the lead-in on a house wall, or under a beam); wire the board's aerial post up to it, and on from insulator to insulator if you like: all the wire beyond the board is the aerial, and it counts where it really runs. Higher and longer hears and reaches further. Drive an **Earth Stake** into the ground and wire the earth post to it; without one the station has a poor earth and works badly. Goggles on a board show what its aerial hears.

**Loop Aerial.** Four turns of wire on a frame that turns. Wire its + post to the aerial post and its - post back to the earth post, with a variable capacitor across those posts on the board: the loop is then the coil of the tuned circuit. It hears a station edge-on and not at all face-on, so turn it (right-click 5 degrees clockwise, sneak back) until the station fades away: its pointer then aims at the transmitter or straight away from it. Bearings from two places cross at the transmitter. It is a weak aerial: use the Loop Receiver layout (its own tuning capacitor across the loop) and stay within about fifty blocks of a valve transmitter. Nulls are sharpest on a transmitter with a plain vertical aerial; a long flat top blurs them.

**Horn Loudspeaker** (block). Stands on a floor on its base, hangs on a wall on a bracket (horn pointing out of the wall) or from a ceiling on a rod; the wrench turns one on a floor or ceiling. An 8 ohm horn that plays whatever current flows through it, for everyone about 50 blocks around: a function generator's tone, an alternator's whine. About 1 W is loud; it is rated 10 W and a coil held far over that burns open. A board plays its own audio through its headphone and loudspeaker parts, not through wires to a horn (boards and the grid only swap values once a tick).

**Ready-made layouts.** Twelve tested layouts are in the drafting table's **Load** list, in the *radio* group.

| Layout | Supply | Use |
|---|---|---|
| Spark Transmitter | 900 V DC | Hold the key: about 200 sparks a second, heard as a buzz. Turn its loading coil until the RF ammeter reads highest. |
| Crystal Set | none | Headphones on a tuned circuit. Tune coil and capacitor for the loudest buzz from a spark transmitter. |
| Coherer Receiver | 6 V DC | Taps when a spark transmitter keys within about 50 blocks: the hammer swings on the board. |
| Valve Morse Transmitter | 90 V (VCC 1), 6.3 V heater (VCC 2) | A steady carrier while the key is held: silent on a crystal set, a whistle on the one-valve receiver. |
| One-Valve Receiver | 22.5 V (VCC 1), 6.3 V heater (VCC 2) | Turn the reaction (coupler) down to about 6 %, just where it breaks into oscillation, then sweep the tuning capacitor for a whistle. With both dials at the same setting the set sits right on the transmitter: the whistle drops to silence there (zero beat) and is loudest a tap or two either side. |
| Loop Receiver | 22.5 V (VCC 1), 6.3 V heater (VCC 2) | For the Loop Aerial: + post to AERIAL 1, - post to EARTH 1. Bring the reaction up until it just oscillates (about 8 %), sweep the dial (the first capacitor) for a whistle, then turn the loop's capacitor (the second, near the aerial post) for the loudest: it peaks sharply, near 70 %. Turn the frame for the loudest, or for the null to take a bearing. |
| Audio Amplifier | 12 V | A receiver's OUT 1 into IN 1 (and the two grounds joined), a Horn Loudspeaker across OUT 1 and GND 1. The pot is the volume. |
| Keyed Valve Transmitter | 90 V (VCC 1), 6.3 V heater (VCC 2) | The Valve Morse Transmitter with a transistor across its key: IN 1 high (2 V or more, from logic, a tone detector or a battery) keys it, so another board can send with it. The key and redstone still work too. |
| Tone Detector | 12 V | The amplifier's OUT 1 into IN 1: OUT 1 goes to about 4 V (safe for 5 V logic) and the LED lights while a whistle is heard, and drops in the gaps. The pot is the sensitivity: too low misses a weak station, too high lets the hiss through (about a third is a good start). It listens for a steady tone, so the crackle of static does not trip it. |
| Data Sender | 5 V | Sends a 4-bit word: set IN 1-4, then raise IN 5 (SEND) for about half a second. OUT 1 (the line) gives a start bit and then IN 1, 2, 3, 4, about 0.45 s a bit. Wire OUT 1 to a Keyed Valve Transmitter's IN 1 (grounds joined). One word per press. |
| Data Receiver | 5 V | A Tone Detector's OUT 1 into IN 1 (grounds joined). A start bit starts its clock; six ticks of that clock later OUT 1-4 hold the word (OUT 1 = the sender's IN 1) and OUT 5 (READY) goes high, until the next word starts. The first word after it powers up can come out garbled. The word is already held when READY rises and stays put on that edge, so READY can clock a register directly: to keep words, feed OUT 1-4 into a Voltaic-4 Output board's A0-3 (IN 4-7) with READY on its CLK (IN 1) and its OUT (IN 3) wired to VCC. |
| Crystal Carrier Receiver | 5 V | A short-range receiver for the data link: it answers the carrier itself, so it needs no beat note, no amplifier and no tone detector. Aerial and earth on its posts, OUT 1 straight into a Data Receiver's IN 1 (grounds joined). OUT 1 is high (about 3 V into a Data Receiver) and the LED lit while the transmitter's carrier is on. To tune, hold the transmitter's key and turn the dial slowly until the LED lights, then set it in the middle of where it stays lit. A crystal set's range: about 60 blocks from a Keyed Valve Transmitter with a 5-block mast at each end; further, use the one-valve chain. It is also much lighter to run (one board instead of three, and no audio to follow). |

Spark transmitters are heavy to simulate: keep the spark rate in the hundreds per second.

**Morse by machine.** Nothing here decodes for you: machines only key, carry and record the marks, and you read them.

- *Relay station.* One-Valve Receiver → Audio Amplifier → Tone Detector → Keyed Valve Transmitter (each OUT 1 into the next IN 1, grounds joined). Whatever the receiver hears goes out again from the transmitter's own aerial, so a message hops on past the receiver's range. Put the second transmitter on another frequency, or its own carrier drowns the station it is relaying.
- *Hand Tape Perforator* (item). Use it to punch Morse with the dot, dash and space keys (one space between letters, two between words), then tear the punches off onto a roll of **Paper Tape** in your inventory: a **Punched Morse Tape**. Use a punched tape to look along it.
- *Tape Transmitter* (block, shaft at the back). Use a punched tape on it to feed it in; it reads the holes as its shaft turns and gives a redstone signal for each dot and dash. Beside a transmitter board, the board's telegraph key follows it. The shaft's speed is the sending speed: 64 RPM is about 10 words a minute. Glue the tape's ends (use it again) to send it round and round, as a beacon sends its call sign.
- *Morse Register* (block). An inker: its coil (12 V, 600 ohms, on its two posts) or a redstone signal pulls an inked wheel onto paper tape drawn by clockwork, which starts with the first mark and runs down a few seconds after the last. Load a roll of Paper Tape, then take out the **Inked Morse Tape** and use it to read the marks: long ones are dashes, short ones dots.

**Data over the air.** The Data Sender and Data Receiver send 4-bit words through the relay chain above: Data Sender → Keyed Valve Transmitter, and One-Valve Receiver → Audio Amplifier → Tone Detector → Data Receiver at the other end. Tune the receiver to the transmitter first (hold its key for a carrier), with the Tone Detector's LED lighting on the whistle and dark in the gaps. Within about 60 blocks a single Crystal Carrier Receiver can replace the receiver, amplifier and tone detector: its OUT 1 goes straight into the Data Receiver. About two bits a second; for wider words, use more sender and receiver pairs on different frequencies, or send the halves one after the other. Both boards are built from the same parts you can draw yourself: a two-transistor clock, a Schmitt trigger to square it, a dual flip-flop and a shift register.

**Logic layouts.** Eight more in the *logic* group, all CMOS on a 5 V supply (more than 7.5 V burns them). Inputs are IN pins (an unwired input reads low); wire one to VCC through a switch or lever to make it high. Each gate's red LED lights while its output is high.

| Layout | Pins | Does |
|---|---|---|
| NOT Gate | IN 1, OUT 1 | OUT is high when IN is low. |
| AND / OR / NAND / NOR Gate | IN 1, IN 2, OUT 1 | The usual two-input gates; AND and OR are a NAND or NOR followed by an inverter. |
| XOR / XNOR Gate | IN 1, IN 2, OUT 1 | Transmission-gate XOR: high when the inputs differ (XOR) or match (XNOR). |
| 4-Bit Register | IN 1-4 (D1-D4), IN 5 (LOAD), OUT 1-4 (Q1-Q4) | While LOAD is high each Q copies its D; when LOAD drops the four bits are kept until it rises again. |

---

## 7. Working with Create

Voltaic blocks are Create blocks: they take and give shaft power, and they plug into Create's automation, displays and redstone like the rest of your factory.

### Automation

Funnels, chutes, hoppers, **mechanical arms** and deployers all work on Voltaic machines. Each machine only accepts what it can use and only gives back what is finished, so a belt line can't jam it with the wrong item or pull out a half-made board.

| Block | Goes in | Comes out |
|---|---|---|
| CNC router, UV exposure unit, test fixture | the board it works on, and its supply (photomask) | the finished board only |
| Assembly bench | a masked or bare board, and components for the tray | the assembled card only |
| Arc furnace | ore into any part of the machine | the metal |
| Fuse box | a cartridge fuse, **only while the fuse is blown**: it is used up re-fusing the box | nothing |

- **Mechanical arms:** select a Voltaic machine as an input or output like a depot. An arm with a stack of fuses next to a fuse box re-fuses it every time it blows.
- **Electrolytic electrodes** work on a Create basin, so they automate exactly like a mixer's basin.
- **Deployers** click a machine the way a player does, so a deployer holding a board loads it.

### Display Links

Point a Display Link at a Voltaic block and show its readings on a Display Board, a Nixie Tube or a sign:

| Source | Available on |
|---|---|
| Voltage, Current, Power | dynamos, motors, alternator, battery, lamp, heater, resistor bank, switches, breaker, electrodes, arc furnace, both magnets, LED pilot light, horn speaker, creative sources |
| Frequency | alternator, frequency meter, creative sources |
| Current (what leaks to earth) | earth leakage breaker |
| Voltage / Current | voltmeter / ammeter (what the meter reads) |
| Energy (kWh register), Power, Voltage, Current | watt-hour meter |
| Bank Charge (percent or progress bar) | lead-acid battery |
| Voltage | capacitor bank, test fixture, UV exposure unit (also its power) |

A control room of Display Boards showing every generator's output is the Create-native way to watch a big grid.

### Redstone

Every redstone input and output works through **Redstone Links** too, so control can be wireless.

- **Inputs:** a solenoid switch closes while powered; a resistor bank shorts out sections with signal strength; a rising edge closes a circuit breaker.
- **Comparator outputs:** battery charge, ammeter and voltmeter readings, breaker heat (how close to tripping), relay coil current, synchroscope phase, a watt-hour meter's pulse for every kilowatt-hour, a circuit board's first OUT pin (as a fraction of its supply) or its panel meters.
- A relay gives signal 15 while pulled in.

### Heat and processing

- An **electric heater** stands in for a blaze burner under a basin: heated or superheated mixing and compacting run on electricity.
- Many Voltaic materials are made with Create's own machines: phenolic resin, etchant and soda ash in a heated mixer, acetate film and copper-clad laminate in a compactor.

### The Engineer's Handbook

This book. Craft it from a book and a copper ingot. Use it to read; **use it on a Voltaic block** (sneak for blocks with their own controls) to jump to that block's page. Pages with a **Ponder** button have an animated scene: the same scenes open when you hold **W** over an item.

---

## 8. Creative test equipment

Creative-only instruments for building and testing circuits: no recipes, find them at the end of the Voltaic creative tab. Each is a real element of the same time-domain solver as everything else, so what it puts out is the actual waveform, with ripple, harmonics and faults included. They share one look (Create's creative casing with a lit screen) and one way of working:

- **Place:** on a wall, a floor or a ceiling, like the meters; the front panel faces out. The wrench turns one on a floor or ceiling and picks it up when sneaking.
- **Wire:** binding posts on the front panel: red + and blue −, one wire each. Hold a spool to see them highlighted.
- **Operate:** right-click with an empty hand (or anything but a spool, multimeter or probe) to open its panel. The top shows a live preview of what it will put out, then its readings. Each setting has − / + (shift: ×10 or ten steps); scroll over a row does the same, and clicking a number lets you type one, with SI prefixes: `2.2k`, `50m`, `10u`. Hover a setting's name for what it does. **Defaults** resets everything.
- **Output:** On, Off (an output relay opens: nothing flows), or Redstone (on only while a redstone signal reaches the block).
- **Goggles** show the output state, volts, amps, the power delivered (or absorbed) and the frequency; a multimeter or Display Link reads them as on any block.
- **Speed:** the solver takes at least 48 steps per period of anything that alternates, so a few kilohertz on a big network can slow it below real time. The panel says when a network is solving slower than real time.

### Creative DC Supply

**What:** an infinite battery: a stiff DC voltage of either polarity (−100 kV to 100 kV, default 24 V) behind an internal resistance (default 10 mΩ).

**Example:** wire + and − to a 24 V lamp: it lights at full brightness and the panel reads the lamp's current. Short + to − with a light wire: kiloamps flow and the wire burns through in a moment, as it would on a real stiff supply. Raise the resistance to 1 Ω and the same short draws under 24 A.

### Creative AC Supply

**What:** single-phase mains: a sine of set RMS voltage (default 240 V), frequency (default 50 Hz) and phase, behind an internal resistance. It sets its network's frequency for meters and synchroscopes and holds it like an infinite bus: an alternator paralleled onto it must synchronise first.

**Example:** feed an induction motor from it, or a transformer and a rectifier; turn the frequency down to 25 Hz and watch a motor slow.

### Creative Three-Phase Supply

**What:** three sines 120° apart in star, with the neutral brought out: four posts, read left to right from the front: **L1 (red), L2 (yellow), L3 (white), N (blue)**. The voltage is line to line (default 400 V); each line is that over √3 to neutral (231 V). **Phase sequence** swaps L2 and L3 (it reverses a three-phase motor).

**Example:** three resistor banks from L1, L2 and L3 to N: equal currents and nothing in the neutral. Unbalance one and current returns through N.

### Creative Function Generator

**What:** a bench signal generator: sine, square, triangle, sawtooth or pulse from 10 mHz to 20 kHz; amplitude (peak), DC offset, duty (square and pulse: share of the period high; triangle: share rising), phase, and an output impedance (default 50 Ω like a real one). Square and pulse edges take 0.2 % of a period (at least 1 µs), and the solver lands on every edge. Its screen shows the wave it is set to.

**Example:** probe its + and − with the oscilloscope and press AUTO. Load it with a resistor bank set to 50 Ω and the scope shows half the open-circuit amplitude. Set Pulse, 1 Hz, 120 Vpk and the impedance down to 10 mΩ: a 120 V lamp on it blinks once a second.

### Creative Current Source

**What:** pushes a set DC current (either direction) out of + and back into −, whatever the load, up to a **compliance voltage** (default 1 kV). If the load would need more volts than that, it holds the compliance voltage and says it is limiting; into an open circuit it simply sits at that voltage.

**Example:** 2 A through a 10 Ω resistor bank reads 20 V. Turn the bank to 1000 Ω: the source would need 2 kV, so it stops at 1 kV and the panel shows "Limiting".

### Creative Electronic Load

**What:** a regulated sink for testing supplies, either polarity, DC or AC: **CR** draws like a resistor, **CC** draws a set current (it needs about a volt of headroom and draws less below that), **CP** draws a set true mean power (its regulation loop averages V² over 20 ms; like a real constant-power load it can pull a weak supply down until it collapses). Its preview shows its I–V curve and where it is working now.

**Example:** a dynamo into the load in CC mode at 10 A: raise the setting until the dynamo's voltage sags, which shows its internal resistance. In CP mode on the creative AC supply, the panel reads the set power at any voltage.

### Creative RF Signal Generator

**What:** a carrier (1 Hz to 200 kHz, default 1 kHz) with optional **AM** (modulation frequency and depth) or **FM** (modulation frequency and deviation), behind 50 Ω. Its Output setting has **Redstone key (CW)** instead of plain Redstone: a redstone signal keys the carrier on and off with a 5 ms raised-cosine fade, so a lever, a button or a redstone clock sends Morse without clicks. Keyed off it still holds its output at 0 V, like a transmitter's final stage.

**Example:** set AM at 50 Hz, 80 % depth, and watch the envelope on the oscilloscope; set the Output to Redstone key and tap a button wired to it.

---

## 9. Machine Frame

Invisible filler block of multiblocks: it gives collision, forwards your clicks and goggles to the controller, and breaking it breaks the machine. You never place it yourself.

---

## 10. Debug commands (ops)

- `/voltaic grid` summarises the circuits in this dimension, and names the circuit boards that run in slow motion because the server hasn't time for them.
- `/voltaic probe <scope> <channel> voltage <a> <terminal> <b> <terminal>` or `/voltaic probe <scope> <channel> current <a> <terminal>` plugs a probe into a scope without the item. Terminal numbers are the same as for `/voltaic connect` below.
- `/voltaic connect <from> <terminal> <to> <terminal> [light|medium|heavy]` strings one wire without a spool, for test rigs. Terminal *t* is the + (even *t*) or − (odd *t*) of the block's port *t*/2: 0 = +, 1 = −; for two-pair blocks 2 = second +, 3 = second −. Inline devices: 0 = line, 2 = load. Relay: 0/1 = coil +/−, 2 = contact line, 4 = contact load.

