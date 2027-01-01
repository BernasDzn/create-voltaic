[Machines and lights](Machines-and-lights) › Tesla coils

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-receiving_coil.png" alt="Receiving Coil" width="320" align="right">

**The other half of a Tesla coil. Catches what it sends and gives 120 V DC, with no wire between them.**

Two bells of the same pitch: strike one, and the other starts to hum. Put **as many windings** on it as the sending coil has, and a toroid, and it rings along with it. The thick copper turns at its foot take the power off, a rectifier makes direct current of it.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-receiving_coil-16.png" alt="Nothing joins the two but the air and the ground. Turn the primary until both ring alike.">

*Nothing joins the two but the air and the ground. Turn the primary until both ring alike.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the lamp without a wire

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-receiving_coil-16-b.png" alt="The same circuit, solved">

</details>

## How much

A coil of three windings at 128 RPM, its point down, and a load of 60 ohms:

| Apart | Best tap | Gives |
|---|---|---|
| 4 blocks | 40 to 1 | 390 W |
| 8 blocks | 40 to 1 | 380 W |
| 16 blocks | 12 to 1 | 360 W |
| 24 blocks | 5 to 1 | 240 W |
| 32 blocks | 5 to 1 | 50 W |

That is a few percent of what the sender takes. The rest warms wires and earth. It is for places a wire can't go: a lamp on an island, a battery on the far side of a railway.

**The tap** steps the volts down. Hold right-click on the foot and drag: near the sender choose more, far away less.

- Up to four receivers share what one coil sends, within 48 blocks.
- A sender that **sparks** loses its power to the air and sends far less. Put its point down.
- A receiver with another number of windings than the sender catches next to nothing. Two pairs of different height can work side by side.
- Give it a stake of its own.

> **Tip:** A [battery](Lead-Acid-Battery) on it evens out what comes in, and takes over when the sender stops.

## Terminals

| Terminal | What it is for |
|---|---|
| **+** | Red post, up to about 130 V DC. |
| **−** | Blue post. |
| **Earth (frame)** | At the back. Wire it to an Earth Stake. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-receiving_coil-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × [Heavy Copper Cable](Wires), 2 × Copper Sheet, Bridge Rectifier, Brass Casing, Electrolytic Capacitor | Receiving Coil |

## See also

| | |
|---|---|
| **[Tesla Coil](Tesla-Coil)** | Two tuned circuits that turn 240 V into a quarter of a million. Sparks longer than you are tall, and power without wires. |
| **[Gas Tube](Gas-Tube)** | A lamp with no wires at all. It glows by itself near a running Tesla coil, on a wall or in your hand. |
| **[Resonance](Resonance)** | A coil and a capacitor hand the same energy back and forth. At their own pace, a tiny push builds up to a large swing. |
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
