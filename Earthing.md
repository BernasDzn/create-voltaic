[Wiring and protection](Wiring-and-protection) › Earthing

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-earthing.png" alt="Earthing" width="320" align="right">

**Join your network and your machines' frames to the ground, so a fault trips something instead of waiting for you.**

A machine's insulation can fail. Rain soaks it a little, standing in water soaks it a lot, and a voltage far beyond its rating flashes it over at once. Its winding then touches its iron frame. What happens next depends on your wiring.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-earthing-14.png" alt="Break the insulation without the earth wire: the frame sits at mains voltage and nothing trips. Then close the switch first.">

*Break the insulation without the earth wire: the frame sits at mains voltage and nothing trips. Then close the switch first.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Break the motor and have the breaker clear it

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-earthing-14-b.png" alt="The same circuit, solved">

</details>

| The frame is | When the insulation fails |
|---|---|
| not earthed | Nothing trips. The frame waits at the winding's voltage, and whoever touches it is the path to earth. |
| wired to its own stake | A few amps go through the soil. Too little for a fuse, but an [Earth Leakage Breaker](Earth-Leakage-Breaker) sees it at once. |
| wired back to the earthed neutral | It is a short circuit. The fuse blows. |

## Earth one point of the supply

Wire the − of your dynamo, or one side of your transformer's low winding, to a stake. That carries no current: it only ties your network to the ground's voltage. Leave it out and the *first* fault does nothing, which is safe until there is a second one on the other wire. It also leaves a line in the open to every [thunderstorm](Lightning).

## A good stake

The rod goes down through up to three blocks of diggable ground. Its resistance is that of the soil around it:

- wet clay and marsh mud: a few ohms to tens
- loam: fair
- dry sand and gravel: bad
- rock: thousands of ohms, since it can't go in

Water within 4 blocks helps a lot. Several stakes wired together only add up if they stand a few blocks apart, because close ones share the same soil. A radio's earth uses its stake's real resistance too.

## A shock

Half a milliamp tingles. Past 10 mA of AC you can't let go, and a tenth of an amp for a second can kill. A dry wooden floor insulates you; water does the opposite.

A failed machine stays failed: break it and place it again to rewind it. A soaked one dries out in about ten minutes out of the water.

## Terminals

| Terminal | What it is for |
|---|---|
| **line** | The rod. What it touches decides its resistance. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-earthing-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Iron Nugget, 2 × Copper Ingot | Earth Stake |

## See also

| | |
|---|---|
| **[Earth Leakage Breaker](Earth-Leakage-Breaker)** | Trips in a blink when current goes out and doesn't come back. It saves people. |
| **[Lightning](Lightning)** | What a thunderstorm does to your wires, and how to come through it with everything whole. |
| **[It gave me a shock](It-gave-me-a-shock)** | You touched something live, and stood on the ground. |
