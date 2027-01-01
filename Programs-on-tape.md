[Computers](Computers) › Using one

**SAVE and LOAD with the Tape Recorder, at sixty letters a second.**

A program is gone when the power goes, or when you type `NEW`. On a [Magnetic Tape](Tape-Recorder) it stays, in a chest or in a friend's pocket.

## Saving

1. Put a tape on the recorder under the TAPE sign, and wind it to where there is room.
2. `SAVE "MYGAME"`. A name has up to eight letters.
3. It says `PRESS RECORD, THEN RETURN`. Press the red key on the recorder, go back to the keyboard and press Return.
4. It writes a dot for every 64 letters. Wait for `SAVED. PRESS STOP`, and press stop on the recorder.

## Loading

1. Press rewind. It stops by itself at the start.
2. `LOAD "MYGAME"`, or `LOAD TAPE` for whatever comes first.
3. When it says `PRESS PLAY ON THE TAPE`, do that.
4. At `READY.` press stop.

| It says | when |
|---|---|
| `LISTENING` | there is something on the tape |
| `FOUND` and a name | a program goes by |
| `READING` | it is yours. A dot for every 64 letters |
| `LOADING` | it has all of it, and learns it line by line |
| `NOT FOUND ON THE TAPE` | nothing more has come for ten seconds |

Ctrl+C gives up sooner.

> In quotes, a name is always one on the tape. `LOAD SNAKE` without them is the SNAKE that is built in, and `LOAD "SNAKE"` the one you saved.

Sixty letters a second make half a minute for a game. A tape lasts five minutes, so ten of them fit on one: wind on a little after each. If the world is too busy for the computer to keep up, the tape turns slower along with it, and nothing is lost.

## If it says TAPE ERROR

Something on the tape wasn't as it was written. Wind back and try again. If it happens each time, look whether

- the recorder was at the right speed, near 64 RPM, both times. A tape recorded at one speed and played at another loads if the two are within a tenth;
- the program was recorded over the end of another one;
- the tape ran out before it said SAVED.

## What it sounds like

The [serial port](Serial-port-VT6850) sends the bits one after another. A bit that is 1 turns the tape's magnetism round twice, a 0 once. Playing, the head gives a pulse of some 35 millivolts at each turn, and a transistor on the tape board makes logic of it. Before the program comes a steady tone, then its name and its length, and at the end two sums. The computer adds up what it reads, and the sums tell it whether every letter came through.

Load a program tape on the [voice recorder](Voice-recorder) and you hear it. Put it in a [tape radio](Tape-radio), and it loads on a computer a thousand blocks away.

## See also

| | |
|---|---|
| **[Tape Recorder](Tape-Recorder)** | Magnetises a moving tape with any small current, and gives it back as millivolts. |
| **[Tape radio](Tape-radio)** | Put a tape in one station, press play, and the other station records it. |
| **[Serial port (VT6850)](Serial-port-VT6850)** | Turns bytes into a row of bits on one wire, and such a row back into bytes. Made for tape. |
| **[BASIC](BASIC)** | The language of the Voltaic-65: every word it knows, and what it says when something is wrong. |
