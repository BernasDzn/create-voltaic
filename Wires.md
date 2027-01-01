[Wiring and protection](Wiring-and-protection) › Wires

**Three gauges of copper. Each carries so many amps before it glows and burns through.**

| Spool | Copper | Carries | One ingot makes | For |
|---|---|---|---|---|
| Light | 1.5 mm² | 16 A | 16 spools | lamps, relay coils, fields, boards, meters |
| Medium | 6 mm² | 40 A | 4 spools | dynamos and motors, 2400 V lines |
| Heavy | 25 mm² | 100 A | 1 spool | battery banks, station dynamos, main feeders |

The bare [Contact Wire](Electric-railway), 100 mm² and 400 A, only hangs over [railway tracks](Electric-railway). The thick orange [Maglev Cable](Maglev-trains) only joins a power station to a [maglev track](Maglev-trains).

## Stringing it

1. Hold a spool and point at a **terminal**, the post itself. It lights up, with its name above your hotbar: **+** red, **−** blue, line and load brass, earth green. The other terminals of the block get a thin outline.
2. Right-click it. A ghost of the wire follows your crosshair and snaps to any terminal you point at: **green** if it fits, **red** if not. Above your hotbar are its length, the spools it takes and what is wrong.
3. Right-click the terminal at the other end. A spool lays 8 m, and one span reaches **24 blocks**.

To give up, right-click the first terminal again, or sneak-right-click the air. To clear a terminal, sneak-right-click it with a spool: every wire on it comes off and drops its copper. For one wire among many, use a [Wire Cutter](Wire-Cutter).

> **Note:** With a spool or a multimeter in hand you never work a switch or a range knob by accident. Use an **empty hand** for those.

## Heat

Copper resists a little, and the longer and thinner the run the more. That costs voltage at the far end and warms the wire, with the **square** of the current: twice the amps, four times the heat. Past 90 °C the insulation is over its rating. Then it glows, smokes, and at about 300 °C it burns through.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-wire-34.png" alt="24 m of light wire in the middle, heavy cable everywhere else. Past 16 A it is living on borrowed time.">

*24 m of light wire in the middle, heavy cable everywhere else. Past 16 A it is living on borrowed time.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Burn the light wire through

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-wire-34-b.png" alt="The same circuit, solved">

</details>

If a wire runs hot, use a thicker gauge, a shorter run, a second wire beside the first, or a [higher voltage](Why-high-voltage-carries-far).

A server can change the temperature at which wires burn, or turn burning off.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-wire-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Copper Ingot, Stick | 16 × Light Copper Wire |
| Crafting | Copper Ingot, Brown Wool, Stick | 4 × Medium Copper Cable |
| Crafting | Copper Ingot, Black Wool, Stick | Heavy Copper Cable |

## Used to make

[Alternator](Alternator), [Electric Arc Furnace](Electric-Arc-Furnace), Board Loudspeaker, Board Transformer, [Bus Duct](Backplane-and-Bus-Duct), Buzzer, Carbon Microphone, Coherer, [Contactor](Relay-and-Contactor), Digit Stepper, [Earth Leakage Breaker](Earth-Leakage-Breaker), [Electromagnet](Electromagnet), [Field Controller](Field-Controller), [Geiger Counter](Geiger-Counter), Headphones, Inductor, [Lifting Magnet](Lifting-Magnet), [Line Selector](Line-Selector), [Maglev Cable](Maglev-trains), [Maglev Power Station](Maglev-trains), [Maglev Track](Maglev-trains), [Magnetic Drum](Magnetic-Drum), [Mimic Board](Mimic-Board), [Outstation](Outstation), Photocell, Photodiode, [Power Transformer](Power-Transformer), [Rail Bond](Electric-railway), [Receiving Coil](Receiving-Coil), [Relay](Relay-and-Contactor), RF Ammeter, RF Coupler, [Control Rod Drive](Control-Rod-Drive), [Scope Probe](Oscilloscope), Search Coil, [Tesla Winding](Tesla-Coil), Signal Relay, [Solar Cell](Solar-Panel), [Solenoid Switch](Solenoid-Switch), [Tape Recorder](Tape-Recorder), [Telephone](Telephone), [Television Aerial](Television-Aerial), [Television Camera](Television-Camera), [Television Set](Television-Set), [Television Transmitter](Television-Transmitter), [Tesla Coil](Tesla-Coil), Thermistor, [Three-Phase Motor](Three-Phase-Motor), [Traction Motor](Electric-railway), Tuning Coil, [Voltage Regulator](Voltage-Regulator)

## See also

| | |
|---|---|
| **[Wire Cutter](Wire-Cutter)** | Cuts the one wire you point at, live or not, and gives its copper back. |
| **[Wire Connector](Wire-Connector)** | A porcelain insulator to carry lines along walls and poles, branch them, or go past 24 blocks. |
| **[Why high voltage carries far](Why-high-voltage-carries-far)** | The same power at ten times the voltage loses a hundredth in the wire. |
