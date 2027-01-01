[Lessons](Lessons) › Your own boards

**High and low instead of more and less. From here it goes all the way to a computer.**

On a logic board a wire is only ever **high** (near the supply) or **low** (near ground). A **gate** looks at its inputs and answers with one or the other. Two switches in a row light a lamp only if both are closed: that is an AND.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-logic-12.png" alt="Click the inputs. This AND gate is built from single transistors.">

*Click the inputs. This AND gate is built from single transistors.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make the output high

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-logic-12-b.png" alt="The same circuit, solved">

</details>

| Gate | Its output is high when |
|---|---|
| AND | both inputs are high |
| OR | at least one is |
| NOT | its input is low |
| XOR | the two differ |
| NAND, NOR | the opposite of AND, of OR |

You needn't build them from transistors each time. A [quad NAND](Quad-NAND-gate-VT4000) has four on one chip.

- Gates with a loop back can **remember**: that is a [flip-flop](Dual-D-flip-flop-VT4074).
- Flip-flops in a row can **count**: a [counter](4-bit-counter-VT4161).
- Gates in the right order can **add**: an [adder](4-bit-adder-VT4283).
- An adder, some memory and a [clock](Glossary#clock) are a [computer](The-Voltaic-4-computer).

## See also

| | |
|---|---|
| **[Quad NAND gate (VT4000)](Quad-NAND-gate-VT4000)** | Four NAND gates: the output is low only when both inputs are high. |
| **[4-bit register (VT4173)](4-bit-register-VT4173)** | Four bits of memory that take a new value only when told. |
| **[The Voltaic-4 computer](The-Voltaic-4-computer)** | Four boards make a four-bit computer that you can program with sixteen bytes. |
