[Power](Power) › Holding the voltage

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-capacitor_bank.png" alt="Capacitor Bank" width="320" align="right">

**Cancels the lagging current of motors and furnaces on a 2400 V line.**

Motors, transformers and the arc furnace draw a magnetising current that sloshes back and forth and does no work, but still heats every cable and loads the alternator. A capacitor draws the opposite current. Put one on the same line and they feed each other instead.

Four steps of 5 kVAr:

- **Hold right-click on it and drag** to put 0 to 4 steps in.
- A **redstone signal** overrides it: one step for each quarter of the signal.
- Lamps on the front show the steps that are in. A step taken out must drain through its bleeder before it can go back.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-capacitor_bank-22.png" alt="The furnace takes the same power throughout. Watch the current from the source fall as you add steps.">

*The furnace takes the same power throughout. Watch the current from the source fall as you add steps.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Bring the source's current down as far as it goes

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-capacitor_bank-22-b.png" alt="The same circuit, solved">

</details>

[Power factor](Power-factor) explains where the extra current comes from.

## Terminals

| Terminal | What it is for |
|---|---|
| **+** | Across the 2400 V line, beside the loads. |
| **−** | The other side of the line. |
| **Earth (frame)** | The steel frame. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-capacitor_bank-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Copper Sheet, 2 × Paper, 2 × Iron Sheet, Capacitor | Capacitor Bank |

## Used to make

[Maglev Power Station](Maglev-trains), [Tesla Coil](Tesla-Coil)

## See also

| | |
|---|---|
| **[Power factor](Power-factor)** | Current that sloshes to and fro without doing any work still heats the wires. |
| **[Alternator](Alternator)** | Makes 2400 V AC at 50 Hz, up to 40 kVA. 3 × 3 × 2 blocks. |
| **[Electric Arc Furnace](Electric-Arc-Furnace)** | Smelts two items a second on 2400 V AC, and melts old iron and gold gear back into metal. 3 × 2 × 2 blocks. |
