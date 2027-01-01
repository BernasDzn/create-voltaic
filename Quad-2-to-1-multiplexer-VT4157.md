[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-mux.png" alt="Quad 2-to-1 multiplexer (VT4157)" width="320" align="right">

**Four two-way switches worked by one signal.**

Each output shows its A or its B. It is how a computer chooses where its next number comes from.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-mux-17.png" alt="A blinks slowly, B quickly. SEL chooses which one the LED follows.">

*A blinks slowly, B quickly. SEL chooses which one the LED follows.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Let the fast one through

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-mux-17-b.png" alt="The same circuit, solved">

</details>

Tie the inputs you don't use to ground. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **SEL** | Low passes the A inputs, high the B inputs. |
| **A1** | First switch's input for SEL low; A2 to A4 likewise. |
| **B1** | First switch's input for SEL high; B2 to B4 likewise. |
| **Y1** | First switch's output; Y2 to Y4 likewise. |
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-mux-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Quad 2-to-1 Multiplexer (VT4157) |

## See also

| | |
|---|---|
| **[8-to-1 selector (VT4151)](8-to-1-selector-VT4151)** | Picks one of eight inputs, or stands in for any gate of three inputs. |
| **[8-way analog selector (VT14051)](8-way-analog-selector-VT14051)** | A selector switch with eight positions, set by three logic levels. |
| **[4-bit register (VT4173)](4-bit-register-VT4173)** | Four bits of memory that take a new value only when told. |
