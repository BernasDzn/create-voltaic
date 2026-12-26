---
title: Programs on tape
group: use
order: 4
icon: magnetic_tape
summary: SAVE and LOAD with the Tape Recorder, at sixty letters a second.
tags: save, load, tape, cassette, recorder, storage, keep, program, tape error
see: radio/tape_recorder, ready/taperadio, parts/serial_port, computers/basic
---
A program is gone when the power goes, or when you type `NEW`. On a [Magnetic Tape](item:voltaic:magnetic_tape) it stays, in a chest or in a friend's pocket.

## Saving

1. Put a tape on the recorder under the TAPE sign, and wind it to where there is room.
2. `SAVE "MYGAME"`. A name has up to eight letters.
3. It says `PRESS RECORD, THEN RETURN`. Press the red key on the recorder, go back to the keyboard and press Return.
4. Wait for `SAVED. PRESS STOP`, and press stop on the recorder.

## Loading

1. Press rewind. It stops by itself at the start.
2. `LOAD "MYGAME"`, or `LOAD TAPE` for whatever comes first.
3. Press play. It says `FOUND` and the name of each program that goes by, and `LOADING` when it is yours.
4. At `READY.` press stop.

Sixty letters a second make half a minute for a game. A tape lasts five minutes, so ten of them fit on one: wind on a little after each.

## If it says TAPE ERROR

Something on the tape wasn't as it was written. Wind back and try again. If it happens each time, look whether

- the recorder was at the right speed, near 64 RPM, both times. A tape recorded at one speed and played at another loads if the two are within a tenth;
- the program was recorded over the end of another one;
- the tape ran out before it said SAVED.

## What it sounds like

The [serial port](guide:parts/serial_port) sends the bits one after another. A bit that is 1 turns the tape's magnetism round twice, a 0 once. Playing, the head gives a pulse of some 35 millivolts at each turn, and a transistor on the tape board makes logic of it. Before the program comes a steady tone, then its name and its length, and at the end two sums. The computer adds up what it reads, and the sums tell it whether every letter came through.

Load a program tape on the [voice recorder](guide:ready/recorder) and you hear it. Put it in a [tape radio](guide:ready/taperadio), and it loads on a computer a thousand blocks away.
