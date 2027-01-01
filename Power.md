**Make electricity from a turning shaft, store it, hold its voltage steady and carry it far.**

Every network needs a source. A [Dynamo](Dynamo) on a water wheel lights a lamp and fills a battery, on a windmill it runs a workshop; a [Station Dynamo](Station-Dynamo) or an [Alternator](Alternator) on a steam engine runs a factory. Where there is no shaft, a [Thermopile](Thermopile) on a campfire gives the few watts that a radio or a logic board needs, and [Solar Panels](Solar-Panel) turn a roof into a power station.

## Voltages you will meet

| Voltage | Who makes it | Who uses it |
|---|---|---|
| 12 V or 24 V DC | thermopile | circuit boards, 12 V bulbs |
| 37 V DC for each panel | solar panels | solar charger, batteries |
| 120 V DC | dynamo, battery, solar charger, rectifier, inverter that charges | lamps, DC motor, heater, electrodes, relays, board machines |
| 240 V DC | station dynamo | a factory's main bus, 240 V lamps |
| 240 V AC, 50 Hz | inverter, low side of a transformer | induction motor, rectifier, 240 V lamps |
| 2400 V AC, 50 Hz | alternator | long lines, arc furnace, capacitor bank |

Machines are built for one voltage. On much less they run weak, on much more they overheat and burn.

> **Important:** Voltage follows shaft speed. Dynamos and alternators give their rated voltage at **128 RPM**, half of it at 64. Gear the shaft to 128 before you blame the wiring.

## DC or AC?

**DC** is simple. Batteries store it and there is nothing to synchronise. It suits anything within a few dozen blocks.

**AC** can be stepped up to 2400 V by a transformer, and at ten times the voltage the same power needs a tenth of the current. Use it to cross the map. A [Mercury-Arc Rectifier](Mercury-Arc-Rectifier) turns it back into DC at the far end. [Why high voltage carries far](Why-high-voltage-carries-far) lets you try it.

## Generators

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-dynamo.png" alt="" width="32"> | **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-station_dynamo.png" alt="" width="32"> | **[Station Dynamo](Station-Dynamo)** | A power station's DC generator, 3 × 3 × 2 blocks. 240 V at 128 RPM, up to 125 A. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-alternator.png" alt="" width="32"> | **[Alternator](Alternator)** | Makes 2400 V AC at 50 Hz, up to 40 kVA. 3 × 3 × 2 blocks. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-thermopile.png" alt="" width="32"> | **[Thermopile](Thermopile)** | Makes a few watts from any fire, without a sound and with nothing that turns. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-solar_panel.png" alt="" width="32"> | **[Solar Panel](Solar-Panel)** | 200 watts from a clear sky at noon. Put them side by side and they join into a row. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-sun_tracker.png" alt="" width="32"> | **[Sun Tracker](Sun-Tracker)** | A solar panel that turns with the sun, from morning to evening. |

## Storage

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-lead_acid_battery.png" alt="" width="32"> | **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-nickel_iron_battery.png" alt="" width="32"> | **[Nickel-Iron Battery](Nickel-Iron-Battery)** | Edison's battery. Nothing you do to it ruins it, but it wants 144 V. |

## Holding the voltage

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-voltage_regulator.png" alt="" width="32"> | **[Voltage Regulator](Voltage-Regulator)** | Holds a generator's voltage steady by itself, whatever the load. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-field_controller.png" alt="" width="32"> | **[Field Controller](Field-Controller)** | A lever that swings a generator's field from full reverse to full forward. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-capacitor_bank.png" alt="" width="32"> | **[Capacitor Bank](Capacitor-Bank)** | Cancels the lagging current of motors and furnaces on a 2400 V line. |

## Changing it

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-power_transformer.png" alt="" width="32"> | **[Power Transformer](Power-Transformer)** | Trades 2400 V for 240 V and back. AC only. 2 × 2 × 2 blocks, 25 kVA. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-rectifier.png" alt="" width="32"> | **[Mercury-Arc Rectifier](Mercury-Arc-Rectifier)** | Turns 240 V AC into 120 V DC, up to 10 kW, one way only. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-inverter.png" alt="" width="32"> | **[Inverter](Inverter)** | Turns DC into 240 V AC, 10 kVA, and charges the battery back from the AC when you ask it to. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-solar_charger.png" alt="" width="32"> | **[Solar Charger](Solar-Charger)** | Takes the most out of solar panels at any hour, and charges a battery without ever overcharging it. |

## Control room

| | | |
|---|---|---|
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-control_cabinet.png" alt="" width="32"> | **[Control Cabinet](Control-Cabinet)** | The head of a control room. It draws your whole network live, works every breaker in it, shares the load and finds faults. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-outstation.png" alt="" width="32"> | **[Outstation](Outstation)** | The control room's eye and hand at one machine. Reads it, switches it, turns its knob. |
| <img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/icon-mimic_board.png" alt="" width="32"> | **[Mimic Board](Mimic-Board)** | A wall that shows your network live. Touch a breaker on it, touch it again, and it works. |
