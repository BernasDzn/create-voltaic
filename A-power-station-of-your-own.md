[Challenges](Challenges) › Power

**A reactor that runs a generator, and a generator that holds the reactor's rods.**

A power station needs power to start: for its pumps, and for the magnets that hold the rods. A battery gives it that. But from then on it should live on what it makes, or one day the battery is empty, and the lights go out in the worst of places.

**Run a generator on a reactor, and the reactor on that generator.**

- [ ] A reactor makes 100 kW of heat
- [ ] A generator gives 2 kW or more
- [ ] Its rod drives hold on a generator's current

<!-- or the next list runs into this one -->

- Give the reactor at least 21 [assemblies](From-ore-to-fuel), water, and a [drive](Control-Rod-Drive) on every one of its five places. [Start it slowly](Starting-and-stopping).
- 100 kW of heat are two levels of a boiler. The boiler wants water at 180 °C and more before it makes any steam.
- Any [dynamo](Dynamo) or [alternator](Alternator) will do for the 2 kW. Turn on something that uses them: a generator with nothing on its wires gives nothing. A battery that charges counts.
- For the third step the magnets must be **on the same wires** as a generator that gives 500 W or more. A dynamo on the battery's bus does it, with a cut-out [contactor](Relay-and-Contactor) between them.
- Keep some distance from the vessel while it runs, or put [concrete](Radiation) in between.

<details><summary><b>Show me one that works</b></summary>


The [Nuclear Power Station](Nuclear-Power-Station) does all of it. Take away its walls and see how it is wired.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/challenges-critical-26.png" alt="A power station of your own, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/challenges-critical-26-b.png" alt="A power station of your own, opened">

</details>


</details>

## See also

| | |
|---|---|
| **[Nuclear power](Nuclear-power)** | A pressurised-water reactor whose pumps, rods and gauges run on your own circuits. Enormous power, as long as the lights stay on. |
| **[Starting and stopping](Starting-and-stopping)** | From cold water to full steam in ten minutes, and back down without breaking anything. |
| **[Nuclear Power Station](Nuclear-Power-Station)** | A reactor, a boiler with six engines, two lines of 2400 V, and a control room from which to start it. |
| **[When the lights go out](When-the-lights-go-out)** | The rods fall by themselves. The heat does not stop. How long you have, and how to build so that it doesn't matter. |
