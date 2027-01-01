[Things to build](Things-to-build) › Boards

**Heat, dark, noise, speed and iron. Five boards that are ready in the drafting table.**

Open the saved layouts at a [Drafting Table](Drafting-Table) (the folder) and choose from the group *Sensors*. They all run on 12 V and give about 10 V at OUT when they mean yes. A comparator beside the board reads that; so does a transistor with a relay behind it.

They share one idea. The sensor and a resistor divide the supply, a potentiometer sets another voltage, and an [op-amp](Dual-op-amp-VT358) says which is higher. A resistor back from its output keeps it from dithering on the edge.

## Thermostat

On while the air at the board is colder than you set. Put it beside the furnace it watches.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-sensor_boards-18.png" alt="Boards that notice things">

<sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Warm it until it switches off

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-sensor_boards-18-b.png" alt="The same circuit, solved">

</details>

## Daylight switch

On in the dark. Lamps count as light too, so keep it away from the ones it switches.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-sensor_boards-32.png" alt="Boards that notice things">

- [ ] **Try:** Switch it on

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-sensor_boards-32-b.png" alt="The same circuit, solved">

</details>

## Speed governor

A small dynamo on the shaft tells it the speed. OUT rises smoothly above half speed. Feed it to whatever brakes or loads the shaft.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-sensor_boards-46.png" alt="Boards that notice things">

- [ ] **Try:** Half open: 4 to 7 V

## Metal detector

Its search coil is part of an oscillator, and iron near it pulls the pace off. Turn **NULL** until the LED just goes out with nothing near.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-sensor_boards-64.png" alt="Boards that notice things">

- [ ] **Try:** Silence it, with no iron near
- [ ] **Try:** Now find iron

## Sound trigger

A bang, a bell or a note block close by switches it on for two or three seconds. Try that one in the world.

## See also

| | |
|---|---|
| **[Dual op-amp (VT358)](Dual-op-amp-VT358)** | Two amplifiers that multiply the difference of their inputs by a very large number. |
| **[Thermistor (NTC)](Thermistor-NTC)** | Its resistance falls as it warms. Half a thermometer. |
| **[Photocell (LDR)](Photocell-LDR)** | Its resistance falls in the light. Tells day from night. |
| **[Feedback](Feedback)** | Let a machine see what it does. The other way round, let it egg itself on. |
