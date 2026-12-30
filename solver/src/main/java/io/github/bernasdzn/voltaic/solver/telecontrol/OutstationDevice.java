/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.bernasdzn.voltaic.solver.telecontrol;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;

/**
 * An outstation, on the pair of wires from a control room: it lives on what the line gives it, listens for its number in the
 * line's volts, and answers by taking more current. The game's side tells it what it sees ({@link #observe}) and does what it
 * is ordered ({@link #takeOrder}). Terminals 0 and 1: the pair, either way round.
 */
public final class OutstationDevice extends Device implements StationTap.Ear {
    /** Volts it wakes at, and those it goes to sleep under. */
    static final double WAKES = 14, SLEEPS = 11;
    /** A space from the control room is this far under what the line rests at, volts. */
    private static final double DROP = 6;
    /** It says everything again after so many answers. */
    private static final int SAYS_ALL = 24;
    /** Bits of rest after which the line may be asked for, and for how long it does so. */
    private static final int QUIET_BITS = 24, ASK_BITS = 192;
    /** The longest answer there is, and the time in which those without a number answer, bits. */
    private static final int ANSWER_BITS = 300, COUNT_BITS = 36;

    /** Its own number from the works: by it a control room finds it when it has no other. */
    private final int serial;
    private int number;
    private int key = -1;

    private Reading now = Reading.NONE, told = Reading.NONE;
    private int answers;
    private Order order;

    private boolean awake;
    private double rests, volts;
    private final LineCode.Listening listening = new LineCode.Listening(Telegram::lengthOfCommand);
    private LineCode.Sending sending;
    private long busyUntil, lastMark, blinkFrom = Long.MIN_VALUE, blinkTo;
    private double sinceHeard = 1e9;
    private PowerMeter meter;

    public OutstationDevice(long id) {
        super(id);
        serial = scrambled(id) & (1 << Telegram.SERIAL_BITS) - 1;
    }

    static int scrambled(long id) {
        long h = (id ^ id >>> 33) * 0xFF51AFD7ED558CCDL;
        h = (h ^ h >>> 33) * 0xC4CEB9FE1A85EC53L;
        return (int) (h ^ h >>> 33);
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    // ---- the game's side ----------------------------------------------------------------

    public int serial() {
        return serial;
    }

    /** What it is called on its line, or 0. */
    public int number() {
        return number;
    }

    /** The key of the control room that gave it its number. */
    public int key() {
        return key;
    }

    public void restore(int number, int key) {
        this.number = number;
        this.key = key;
    }

    /** What it stands at reads this now. */
    public void observe(Reading reading) {
        now = reading;
    }

    public Reading observed() {
        return now;
    }

    /** What it was ordered since the last call, or null. */
    public Order takeOrder() {
        Order o = order;
        order = null;
        return o;
    }

    /** Whether the line keeps it going. */
    public boolean isAwake() {
        return awake;
    }

    /** Whether a control room called it within the last few seconds. */
    public boolean isCalled() {
        return awake && number > 0 && sinceHeard < 6;
    }

    public double lineVolts() {
        return volts;
    }

    // ---- on the line --------------------------------------------------------------------

    @Override
    protected void build(Circuit circuit, int[] t) {
        // a new circuit begins its time from nothing: whatever was being said is lost
        StationTap tap = circuit.add(new StationTap(t[0], t[1], this));
        meter = measurePower(tap::voltageDiff, tap::current);
        listening.clear();
        sending = null;
        busyUntil = 0;
        lastMark = 0;
        blinkFrom = Long.MIN_VALUE;
        blinkTo = 0;
    }

    @Override
    protected void afterStep(double dt) {
        volts = Math.abs(meter.voltage().timeMean());
        sinceHeard += dt;
    }

    @Override
    public double ampsAt(double time) {
        long bit = LineCode.bitAt(time);
        boolean space = awake && (sending != null && sending.space(bit) || bit >= blinkFrom && bit < blinkTo);
        return StationTap.QUIET + (space ? StationTap.LOUD : 0);
    }

    @Override
    public void heard(double time, double v) {
        long bit = LineCode.bitAt(time);
        if (v < SLEEPS || !awake && v < WAKES) {
            awake = false;
            rests = 0;
            return;
        }
        if (!awake) {
            awake = true;
            listening.clear();
        }
        // what the line rests at follows it up at once and down slowly
        rests = v > rests ? v : rests + (v - rests) * 0.0005;
        boolean space = v < rests - DROP;
        if (!space) {
            lastMark = bit;
        } else if (bit - lastMark > 32) { // longer than any byte: so many volts are all there are now
            rests = v;
            space = false;
        }
        if (sending != null && bit >= sending.end()) {
            sending = null;
            busyUntil = bit + 2;
        }
        if (space) {
            busyUntil = Math.max(busyUntil, bit + QUIET_BITS);
            blinkTo = Math.min(blinkTo, bit);
        }
        byte[] telegram = listening.hear(bit, space);
        if (telegram != null && telegram.length > 0) {
            obey(telegram, bit);
        }
        askForTheLine(bit);
    }

    /** Something changed of its own accord, and nobody is asking: a long pull on the line says so. */
    private void askForTheLine(long bit) {
        if (number == 0 || now.flags() == told.flags() && now.kind() == told.kind()) {
            return;
        }
        if (sending == null && bit > busyUntil && bit >= blinkTo + 4L * ASK_BITS) {
            blinkFrom = bit + 1;
            blinkTo = bit + 1 + ASK_BITS;
        }
    }

    private void obey(byte[] telegram, long bit) {
        int head = telegram[0] & 255, what = head >> 6, whom = head & 63;
        busyUntil = bit + (what != Telegram.EVERYBODY || whom == Telegram.NAME ? ANSWER_BITS : whom == Telegram.CALL ? COUNT_BITS : QUIET_BITS);
        if (what == Telegram.EVERYBODY) {
            if (whom == Telegram.KEY) {
                int k = (telegram[1] & 255) << 8 | telegram[2] & 255;
                if (k != key) {
                    key = k; // another control room's line: its numbers are not ours
                    number = 0;
                }
                sinceHeard = 0;
                return;
            }
            if (whom == Telegram.CALL && number == 0) {
                int bits = telegram[1], prefix = threeBytes(telegram, 2);
                if ((serial & (1 << bits) - 1) == prefix) {
                    // it is heard in the middle one of three bits, as late as its next digit is high
                    int digit = serial >> bits & (1 << Telegram.CALL_BITS) - 1;
                    blinkFrom = bit + 2 + 3L * digit;
                    blinkTo = blinkFrom + 1;
                }
            } else if (whom == Telegram.NAME) {
                int given = telegram[4] & 255;
                if (threeBytes(telegram, 1) == serial) {
                    number = given;
                    sinceHeard = 0;
                    answer(true, bit);
                } else if (given == number) {
                    number = 0; // it is another's now
                }
            }
            return;
        }
        if (whom != number || number == 0) {
            return;
        }
        sinceHeard = 0;
        if (what == Telegram.ORDER) {
            order = Order.of(telegram[1], (telegram[2] & 255) << 8 | telegram[3] & 255);
        }
        answer(what == Telegram.POLL_ALL, bit);
    }

    private static int threeBytes(byte[] t, int at) {
        return (t[at] & 255) << 16 | (t[at + 1] & 255) << 8 | t[at + 2] & 255;
    }

    private void answer(boolean all, long bit) {
        int mask = all || ++answers % SAYS_ALL == 0 ? Reading.ALL : now.changed(told);
        told = now.over(told, mask);
        blinkTo = Math.min(blinkTo, bit);
        sending = new LineCode.Sending(Telegram.reply(number, now, mask), bit + 2);
    }
}
