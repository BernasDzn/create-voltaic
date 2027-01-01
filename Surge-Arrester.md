[Wiring and protection](Wiring-and-protection) › Earthing

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-surge_arrester.png" alt="Surge Arrester" width="320" align="right">

**Stands between your line and the earth, does nothing for years, and swallows a lightning stroke.**

Each wire of the line gets a stack of varistor discs to earth. At the line's own voltage they pass microamps. When lightning pushes the line to a hundred thousand volts they pass thousands of amps, and the line stays under a thousand.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-surge_arrester-16.png" alt="Let lightning into the pole with the switch open: it goes through the heater's winding. Mend the heater, close the switch, and strike again.">

*Let lightning into the pole with the switch open: it goes through the heater's winding. Mend the heater, close the switch, and strike again.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Have the line struck and the heater still whole

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-surge_arrester-16-b.png" alt="The same circuit, solved">

</details>

## Putting one up

1. Mount it **right beside what it protects**. In the time a surge takes, ten blocks of wire are a wall: an arrester at the far end of the line comes too late.
2. Wire its two top posts to the machine's + and −.
3. Wire its earth to the stake that the machine's **frame** is on, with two or three blocks of wire at most. Then frame and line go up together, and there is nothing between them to break through.
4. **Hold right-click on it and drag** to the voltage of the line. Set too low, it leaks, runs hot and fails.

A second one where the line comes in, at the generator, protects that end.

## What it tells you

The counter in its foot counts every surge that went to earth. Goggles show the last one and the greatest in amps, and how much is left of its discs. A comparator reads that too: 15 as new, 0 when it is spent.

An ordinary stroke takes a sixth of it or less, the greatest ones all of it. Spent, it is a short to earth until its foot blows off, and the wheels turn red. A [fuse](Fuse-Box) before it clears that short sooner. **Right-click with 4 [varistors](Varistor)** to put in new discs.

## Terminals

| Terminal | What it is for |
|---|---|
| **line A** | One wire of the line, on top. Which of the two doesn't matter. |
| **line B** | The other wire of the line. |
| **earth** | To an earth stake, the same one the machine's frame is on. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-surge_arrester-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × Copper Sheet, 2 × Varistor, White Terracotta, 3 × Iron Sheet | Surge Arrester |

## See also

| | |
|---|---|
| **[Lightning](Lightning)** | What a thunderstorm does to your wires, and how to come through it with everything whole. |
| **[Earthing](Earthing)** | Join your network and your machines' frames to the ground, so a fault trips something instead of waiting for you. |
| **[Varistor](Varistor)** | Lets nothing through below its voltage, and swallows anything above. |
