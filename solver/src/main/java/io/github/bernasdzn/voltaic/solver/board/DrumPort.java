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
package io.github.bernasdzn.voltaic.solver.board;

import java.util.Arrays;

/**
 * A drum with a magnetic skin that turns under a row of heads, one for each of its {@link #TRACKS} tracks: whatever is to be read or
 * written has to come round to its head first. It keeps what is on it without any power, and is as fast as it is turned.
 *
 * <p>For a processor from $9C00 on: byte 0 is what to do, 1 to read and 2 to write, and 0 again once that is done; 1 and 2 the first
 * sector, 3 how many of them in a row, up to 4; 4 how it went (0 well, 1 it turns too slowly, 2 there is no such sector); 5 its
 * revolutions a minute; 6 is 1 for a drum. The sectors' bytes are on pages 4 to 7.
 */
public final class DrumPort extends BusPort {
    public static final int TRACKS = 32, SECTORS = 16;
    /** Bytes on it. */
    public static final int BYTES = TRACKS * SECTORS * PAGE;
    /** Below so many revolutions a minute what the heads give is lost in the noise. */
    public static final double LEAST_RPM = 16;
    private static final int READ = 1, WRITE = 2, DATA = 4 * PAGE, MOST = 4;

    private final byte[] skin;
    private double rpm;
    /** How many sectors have gone by, and what is being done: how many of them, from when on, how many are through. */
    private double turned;
    private double began;
    private int doing, through;
    private int changes;
    private int busy;

    /** @param skin what is on it, {@link #BYTES} bytes, written to as the processor has it */
    public DrumPort(byte[] skin) {
        super(4);
        this.skin = skin.length == BYTES ? skin : Arrays.copyOf(skin, BYTES);
    }

    /** What is on it now, not a copy. */
    public byte[] skin() {
        return skin;
    }

    /** Counts up with every sector written. */
    public int changes() {
        return changes;
    }

    /** Has it turn so fast from now on, either way round. */
    public void turn(double rpm) {
        this.rpm = Math.abs(rpm);
    }

    /** Whether it reads (1) or writes (2), or did a moment ago; else 0. */
    public int busy() {
        return isOn() && busy > 0 ? doing : 0;
    }

    @Override
    void started(boolean goesOn) {
        doing = 0;
        if (!goesOn) {
            put(0, 0);
        }
        put(5, 0);
        put(6, 1);
    }

    @Override
    void work() {
        double was = turned;
        turned += rpm / 60 * SECTORS * BoardDevice.EXCHANGE_SECONDS;
        busy = Math.max(0, busy - 1);
        int shown = (int) Math.min(255, Math.round(rpm));
        if (!settled()) {
            return;
        }
        if (get(5) != shown) {
            put(5, shown);
        }
        int asked = get(0);
        if (asked != READ && asked != WRITE) {
            began = Double.NaN;
            return;
        }
        int first = get(1) | get(2) << 8, many = Math.max(1, get(3));
        if (rpm < LEAST_RPM) {
            done(1);
            return;
        }
        if (many > MOST || first + many > TRACKS * SECTORS) {
            done(2);
            return;
        }
        if (Double.isNaN(began)) {
            began = was;
            through = 0;
        }
        doing = asked;
        busy = 4;
        // each one that has gone by from its beginning to its end
        for (long s = (long) Math.max(Math.floor(was), Math.ceil(began)); s + 1 <= turned; s++) {
            int sector = first + through;
            if (through < many && Math.floorMod(s, (long) SECTORS) == sector % SECTORS) {
                transfer(sector, DATA + PAGE * through++, asked == WRITE);
            }
        }
        if (through == many) {
            done(0);
        }
    }

    private void transfer(int sector, int at, boolean write) {
        for (int i = 0; i < PAGE; i++) {
            if (write) {
                skin[sector * PAGE + i] = (byte) get(at + i);
            } else {
                put(at + i, skin[sector * PAGE + i]);
            }
        }
        if (write) {
            changes++;
        }
    }

    private void done(int how) {
        began = Double.NaN;
        put(4, how);
        put(0, 0);
    }
}
