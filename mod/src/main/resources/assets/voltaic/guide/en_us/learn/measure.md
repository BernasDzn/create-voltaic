---
title: See what is going on
group: first
order: 4
icon: ammeter
summary: Goggles, a multimeter, or needles on the wall.
tags: measure, meter, goggles, multimeter, ammeter, voltmeter
see: instruments/multimeter, instruments/ammeter, instruments/voltmeter
---
Electricity is invisible, so look at it through something.

| With | You see |
|---|---|
| **Engineer's Goggles** | look at anything: volts, amps, watts, temperature |
| [Multimeter](item:voltaic:multimeter) | hold it and look at anything, or clip its two leads on and read the volts between them |
| [Ammeter](item:voltaic:ammeter), [Voltmeter](item:voltaic:voltmeter) | a needle for everyone, and a comparator signal |
| [Oscilloscope](item:voltaic:oscilloscope) | how it changes from one thousandth of a second to the next |

Two meters, two ways to connect them:

- **Amps flow through**, so an ammeter goes **into** the wire.
- **Volts are between two points**, so a voltmeter goes **across** the thing.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: am ammeter[face=wall,facing=south] 1 1 0
block: vm voltmeter[face=wall,facing=south] 3 1 0
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 3 0 0
wall:
wire: bat.+ am.line
wire: am.load lamp.+
wire: lamp.- bat.-
wire: lamp.+ vm.+ light
wire: lamp.- vm.- light
read: am.reading | Ammeter, A
read: vm.reading | Voltmeter, V
read: am.reading * vm.reading | The two multiplied, W
warm: 2
caption: Volts times amps: the lamp's watts.
```

> [!WARNING]
> An ammeter is nearly a plain wire. Put it **across** a battery and it is a short circuit.
