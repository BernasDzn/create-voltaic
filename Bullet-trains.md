[Machines and lights](Machines-and-lights) › Electric railway

**How to get a train to 70 blocks a second and more. More motors, more volts, less weight, long straights.**

No block makes a train a bullet train. Its speed is where the pull of the motors meets the drag of the air, and the drag grows with the **square** of the speed.

| Train | Line | Top speed | 3000 blocks, from stop to stop |
|---|---|---|---|
| ordinary | none | 28 blocks/s | 115 s |
| 1 carriage, 2 motors | 240 V | about 50 | 75 s |
| 3 carriages, 8 motors | 1200 V | about 80 | 62 s |
| 3 carriages, 16 motors | 2400 V | 100 | 54 s |

The top speed needs a line of many thousand blocks; the third train had reached 68 when it had to brake.

## Volts first

Power is volts times amps, and the amps are what heats the wires. Motors share the volts of the line, 240 to 300 V each, so a train with many of them takes a high voltage as it is.

| Line | Amps for 170 kW | Feeders |
|---|---|---|
| 240 V | 708 A | too much even for the contact wire |
| 600 V | 283 A | three heavy wires, to three brackets |
| 1200 V | 142 A | two heavy wires |
| 2400 V | 71 A | one heavy wire, or medium for a while |

- For 1200 V put five [Station Dynamos](Station-Dynamo) in **series**: + of one to − of the next. Each gives its 240 V, and the same current runs through all of them.
- A line of 2400 V needs eight motors or more on **every** electric train that runs on it. A train with two takes 600 V at most and stays off the line.

## The rest

- **Weight.** Every block is 5 kg. Hollow carriages of few blocks start harder; the top speed hardly changes.
- **Straights.** In curves a train slows to what Create allows. From a stand to 70 blocks/s and back takes about 2000 blocks.
- **Room to brake.** Its motors help to brake it, wire or no wire, and it starts to brake in time by itself.
- **The limit.** 100 blocks/s, unless the server sets another.

For long ways there is something faster still: [maglev trains](Maglev-trains).

## See also

| | |
|---|---|
| **[Maglev trains](Maglev-trains)** | The motor is in the track. Trains without wheels, wires or motors, up to 150 blocks a second. |
| **[Electric railway](Electric-railway)** | Create trains that start harder, run faster and give power back when they brake. |
| **[Why high voltage carries far](Why-high-voltage-carries-far)** | The same power at ten times the voltage loses a hundredth in the wire. |
| **[Station Dynamo](Station-Dynamo)** | A power station's DC generator, 3 × 3 × 2 blocks. 240 V at 128 RPM, up to 125 A. |
