[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-adder.png" alt="4-bit adder (VT4283)" width="320" align="right">

**Adds two four-bit numbers.**

Four full adders, 28 transistors each, one handing its carry to the next, exactly as you add on paper.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-adder-18.png" alt="Click the inputs. The green lights read 8, 4, 2, 1 from the left, and the yellow one is the carry: 16.">

*Click the inputs. The green lights read 8, 4, 2, 1 from the left, and the yellow one is the carry: 16.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Add 5 and 6

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-adder-18-b.png" alt="The same circuit, solved">

</details>

- **More bits:** COUT into the next one's CIN.
- **Subtract:** turn every B round with a [quad XOR](Quad-XOR-gate-VT4086) and set CIN high.
- **Count:** its sums into a [register](4-bit-register-VT4173), the register's outputs back to A, and a 1 on B. That is how the [Voltaic-4](The-Voltaic-4-computer) steps through its program.

## Leads

| Lead | What it is for |
|---|---|
| **A1** | First number's ones. A2, A3 and A4 count 2, 4 and 8. |
| **B1** | Second number's ones; B2 to B4 as for A. |
| **CIN** | Carry in from the digits below. To ground when there are none. |
| **S1** | The sum's ones; S2 to S4 count 2, 4 and 8. |
| **COUT** | Carry out: 16. |
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-adder-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 4-Bit Adder (VT4283) |

## See also

| | |
|---|---|
| **[Quad 2-to-1 multiplexer (VT4157)](Quad-2-to-1-multiplexer-VT4157)** | Four two-way switches worked by one signal. |
| **[4-bit register (VT4173)](4-bit-register-VT4173)** | Four bits of memory that take a new value only when told. |
| **[4-bit magnitude comparator (VT4085)](4-bit-magnitude-comparator-VT4085)** | Compares two 4-bit numbers: smaller, equal or greater. |
| **[The Voltaic-4 computer](The-Voltaic-4-computer)** | Four boards make a four-bit computer that you can program with sixteen bytes. |
