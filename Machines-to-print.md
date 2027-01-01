**Thirty-three finished machines, from a doorbell by radio to a factory with its own computer. Turn them, look inside, take them away.**

From the front each of these is a case with keys, knobs, lamps and numbers. Everything electrical is behind it: boards, wires and a supply. They hold no command blocks and no shortcuts. Every number they show is worked out by transistors on their boards.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-index-15.png" alt="Machines to print, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-index-15-b.png" alt="Machines to print, opened">

</details>

In the game's guide (<kbd>H</kbd>) each machine has three keys under its picture. **Look inside** takes the case away and leaves the boards hanging in their wires. **Circuit diagram** draws all of its boards and every wire between them on one big sheet. **Save its schematic** puts the machine with your schematics.

## Reading its circuit

The circuit diagram has a frame for each board, with a line or two on what that board does. The blue lines are its own copper, the orange ones the wires between boards.

- Drag to move, scroll to go nearer. A click on a title goes to that board, and so does a click on a board in the picture above.
- Point at a wire and it lights up wherever it goes, through every board. A click keeps it lit.
- Point at a part to see what it is, and at a chip's lead to see what that lead does. A click opens the part's page. Close it, and the sheet is still there.
- A thick line is a **bus**: a few wires that go the same way, such as the four bits of a digit. In the Voltaic-65 all orange lines run inside the [backplanes and ducts](Backplane-and-Bus-Duct).
- A red bar is the supply and the blue sign is ground. They stand in for the wires to the supply, which would only be in the way.

## Printing one

1. Open its page in the game's guide and click **Save its schematic**.
2. Load it at Create's **Schematic Table** onto an Empty Schematic.
3. Place it with the schematic in hand, then print it: in creative with the schematic's own *Print* tool, in survival with a [Schematicannon](Schematics). Wires and boards come with it.

## Building one in survival

- **The boards.** The cannon takes a finished [Circuit Card](Circuit-Card) for every board. Their drawings are in the drafting table's saved layouts, under *Machines*: [make them](The-fabrication-line) from there. One photomask serves for all boards that look alike; their colours, labels and programs come out of the schematic.
- **The supply.** No cannon has a creative source or a creative motor to print. Turn on its **Skip Missing Blocks**, and bring your own power to the wires that were left out:

| Machine wants | Take |
|---|---|
| 12 V | a [Thermopile](Thermopile) on a campfire, up to 9 W |
| 5 V | the same, through the **5 V Supply** among the saved layouts, group *Power*. More than half an ampere: the **Regulator Card** of the Voltaic-65, on a [dynamo that turns slowly](Dynamo#feeding-the-field-yourself) |
| 48 V | four [Lead-Acid Batteries](Lead-Acid-Battery) in series |
| 120 V | a [Dynamo](Dynamo) or a battery |

An operator can skip all that: `/place template voltaic:machines/quiz`, with the machine's name at the end.

## Starting one

Every machine has one lever beside an amber lamp, the [tape radio](Tape-radio) and the [voice radio](Voice-radio) one for each station. The lever is the power: the lamp shows that it is on. Only the [radio call bell](Radio-call-bell) has none, since it waits for its button all the time, the two halls of the [Voltaic-65](The-Voltaic-65-computer) have a knife switch by the door, and the [outpost](The-outpost), the [relay for computers](Relay-for-computers), the [Computer Centre](The-Computer-Centre) and the [Voltaic Works](The-Voltaic-Works) start by themselves. The [Nuclear Power Station](Nuclear-Power-Station) has a whole control room, and wants to be started step by step.

> **Note:** The supply inside is a [creative source](Creative-DC-Supply), so that a machine runs wherever you put it. For one that lives off your own power, take the source out and bring the same voltage to its two wires.

## Making it yours

- Change a wire or a board like any other. The vault's code, for one, is four wires.
- A board that shows only its knobs is [covered](Covering-a-board). The wrench takes the cover off.
- To see how one of its boards is drawn, right-click a [Drafting Table](Drafting-Table) with it in your hand.

## Reckoning and games

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-keyboard.png" alt="" width="32"> | **[The Voltaic-65 computer](The-Voltaic-65-computer)** | A home computer you can walk into: screen, keyboard, BASIC, tape, and eight wires each way to your factory. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-prom_chip.png" alt="" width="32"> | **[The Voltaic-16 calculator](The-Voltaic-16-calculator)** | A desk calculator of four digits that adds, subtracts, multiplies and divides, built from 38 boards. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-timer_chip.png" alt="" width="32"> | **[Stopwatch](Stopwatch)** | Counts to 9 minutes 59.9 seconds, and holds a lap time while it runs on. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-horn_speaker.png" alt="" width="32"> | **[Quiz podiums](Quiz-podiums)** | Four buzzers, and whoever is first locks the others out. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-gold_nugget.png" alt="" width="32"> | **[Slot machine](Slot-machine)** | Three reels that stop one after another. Two alike pay a coin, three alike a stream of them. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-loop_aerial.png" alt="" width="32"> | **[Voltaic-65 with a radio](Voltaic-65-with-a-radio)** | The computer hall with a mast on its roof. It talks to other computers, and gives orders to an outpost. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-item_vault.png" alt="" width="32"> | **[The outpost](The-outpost)** | A hut with a small Voltaic-65 for a far place. It reports by radio what happens there, and switches what you tell it to. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-aerial_insulator.png" alt="" width="32"> | **[Relay for computers](Relay-for-computers)** | A hut to put between Voltaic-65s that are too far apart. It says again what it hears, and hands the answers back. |

## Railway and road

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-led_pilot_light.png" alt="" width="32"> | **[Pedestrian crossing](Pedestrian-crossing)** | Traffic lights that stay green for the cars until somebody presses the button. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-rail.png" alt="" width="32"> | **[Railway signal link](Railway-signal-link)** | Eight levers in the signal box set eight signals up the line, over two wires. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-seven_segment_display.png" alt="" width="32"> | **[Departure board](Departure-board)** | Four platforms, and a desk that writes their train numbers and reads them back over the same eight wires. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-magnetic_tape.png" alt="" width="32"> | **[Tape radio](Tape-radio)** | Put a tape in one station, press play, and the other station records it. |

## Doors and alarms

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-iron_door.png" alt="" width="32"> | **[Strongroom with a code lock](Strongroom-with-a-code-lock)** | Four digits open the door. Three wrong ones lock the keys and sound the alarm. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-bell.png" alt="" width="32"> | **[Burglar alarm](Burglar-alarm)** | A mat at the door and a cash box, each on a loop that trips when it is stepped on, opened or cut. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-horn_speaker.png" alt="" width="32"> | **[Gatehouse with an intercom](Gatehouse-with-an-intercom)** | Call from outside, talk through the wall, and let the caller in from inside. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-aerial_mast.png" alt="" width="32"> | **[Radio call bell](Radio-call-bell)** | A button at the gate and a bell at the house, with nothing but air between them. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-aerial_mast.png" alt="" width="32"> | **[Voice radio](Voice-radio)** | Two stations, no wires between them. Talk into one and it comes out of the other, both ways at the same time. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-aerial_insulator.png" alt="" width="32"> | **[Voice relay](Voice-relay)** | Twice the reach for the voice radio. It hears each of two stations and says it again to the other. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-telephone.png" alt="" width="32"> | **[Telephone exchange](Telephone-exchange)** | Eight lines, two phone booths, and the relays and shafts that find the number behind the front. |

## Sound and light

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-note_block.png" alt="" width="32"> | **[Beat box](Beat-box)** | Four note blocks play a pattern of eight steps that you set with switches. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-led_pilot_light.png" alt="" width="32"> | **[Colour organ](Colour-organ)** | Play its note blocks, and three coloured windows light up with the pitch and the loudness. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-led_pilot_light.png" alt="" width="32"> | **[Theatre sign](Theatre-sign)** | Twenty-eight bulbs that chase each other round a name, or sparkle. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-sea_lantern.png" alt="" width="32"> | **[Lighthouse](Lighthouse)** | Comes on by itself at dusk and flashes a pattern you set with eight switches. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-tape_recorder.png" alt="" width="32"> | **[Voice recorder](Voice-recorder)** | Talk to it, wind back, and hear yourself. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-television_camera.png" alt="" width="32"> | **[Television studio](Television-studio)** | A stage, a camera and a transmitter with its mast, and a cottage where somebody watches. |

## The workshop

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-stock_port.png" alt="" width="32"> | **[The Voltaic Works](The-Voltaic-Works)** | A whole factory, run by its own computer: river and steam power, four production cells, a warehouse, and a control room. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-power_transformer.png" alt="" width="32"> | **[Bench supply](Bench-supply)** | 120 V of mains in, five steady voltages out, one of them yours to set. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-thermistor.png" alt="" width="32"> | **[Weather station](Weather-station)** | Warmth and daylight as two bars of lamps, and one lamp that says how it is out. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-packager.png" alt="" width="32"> | **[Packing line](Packing-line)** | A belt fills a box, stops at the number you set, and a Packager wraps it. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-dc_motor.png" alt="" width="32"> | **[Goods hoist](Goods-hoist)** | UP, STOP and DOWN for a platform on a rope, with a motor that reverses by its field. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-control_cabinet.png" alt="" width="32"> | **[Grid control room](Grid-control-room)** | Two dynamos, a battery and three streets, run from a chair before a wall that shows all of it. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-network_port.png" alt="" width="32"> | **[The Computer Centre](The-Computer-Centre)** | Three Voltaic-65s on one cable. One watches the grid, one runs the machines, and one keeps the programs of both on a drum. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-reactor_vessel.png" alt="" width="32"> | **[Nuclear Power Station](Nuclear-Power-Station)** | A reactor, a boiler with six engines, two lines of 2400 V, and a control room from which to start it. |
