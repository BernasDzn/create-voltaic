[Machines to print](Machines-to-print) › Railway and road

**Four platforms, and a desk that writes their train numbers and reads them back over the same eight wires.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-departures-10.png" alt="Departure board, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-departures-10-b.png" alt="Departure board, opened">

</details>

1. Lever down. The board shows whatever its registers woke up with.
2. Make a train's number at the desk: one key counts the tens, one the ones.
3. Switch to **SET** and press a platform's key. The number appears on that platform.
4. Switch to **LOOK** and hold a platform's key. The desk shows what stands on the board.

## Inside

The eight wires between desk and board are a **bus**: everybody is on them, and one at a time may speak.

| Board | Does |
|---|---|
| Entry | two counters and an [octal buffer](Octal-bus-buffer-VT4244), which lets go of the wires at LOOK |
| Select | a [decoder](Dual-2-to-4-decoder-VT4139) turns the key into a write line or a read line for one platform |
| Platform, four times | an [octal flip-flop](Octal-flip-flop-VT4374) keeps the number; a [bus transceiver](Octal-bus-transceiver-VT4245) puts it back on the wires when asked |
| Ten digits | two at the desk, eight on the board |

With nobody speaking, a [resistor network](Resistor-network) pulls the wires to 0, so an empty desk shows 00.

## See also

| | |
|---|---|
| **[Octal bus transceiver (VT4245)](Octal-bus-transceiver-VT4245)** | Eight buffers that work either way, to join two buses. |
| **[Octal flip-flop (VT4374)](Octal-flip-flop-VT4374)** | Eight flip-flops: they take their inputs at the instant the clock rises. |
| **[Octal bus buffer (VT4244)](Octal-bus-buffer-VT4244)** | Eight buffers in two groups of four, each group with its own enable. |
