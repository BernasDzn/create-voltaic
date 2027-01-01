[Computers](Computers) › Building one

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-link_port.png" alt="Link Port" width="320" align="right">

**Sixteen Redstone Links in one block, for a program to send on and to hear.**

Put it on a [backplane or a bus duct](Backplane-and-Bus-Duct), like a board. It speaks to Create's **Redstone Links** all over the factory, without a wire.

Right-click the slot low on its front with an item. That is the first half of all its frequencies. The second half is a dye, one for each of the **16 channels**:

| 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|
| white | orange | magenta | light blue | yellow | lime | pink | gray |

| 9 | 10 | 11 | 12 | 13 | 14 | 15 | 16 |
|---|---|---|---|---|---|---|---|
| light gray | cyan | purple | blue | brown | green | red | black |

So a Redstone Link with a brass ingot and a lime dye in its slots is on channel 6 of a port with a brass ingot.

| Word | Does |
|---|---|
| `LINK 3,15` | sends 15 on channel 3, until told otherwise. `LINK 3,0` is off |
| `LINK(5)` | the strength that comes in on channel 5, from 0 to 15 |

- Strengths between 0 and 15 count. A [resistor bank](Resistor-Bank) takes out more of its sections the stronger the signal, so a program can start a motor gently.
- It hears the others, not itself.
- When the computer has no power, it sends nothing. With `RUN` all channels go to 0.
- Goggles show what it sends and hears.

## On the bus

It listens at $9900. Write 0 to $9940 once. Then $9900 to $990F are the strengths that come in, and what you write to $9910 to $991F goes out.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-link_port-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Redstone Link, 2 × 32 KB RAM (VT62256), Brass Casing, [Bus Duct](Backplane-and-Bus-Duct) | Link Port |

## See also

| | |
|---|---|
| **[A factory that runs itself](A-factory-that-runs-itself)** | Three ports with which a program reads every gauge, throws every switch, and orders from your warehouse. What a computer is for. |
| **[Redstone](Redstone)** | Which blocks obey a signal, and which give one. |
| **[Solenoid Switch](Solenoid-Switch)** | Closed while it gets a redstone signal. Where redstone meets the wires. |
