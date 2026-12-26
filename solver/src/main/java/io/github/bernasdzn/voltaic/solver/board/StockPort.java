/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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

/**
 * A counter where a processor asks how much there is of a thing and has things sent, from $9A00 on. It writes the name of the thing
 * on page 1 and the address on page 2, each a text with its length first, how many into bytes 1 and 2 of page 0, and then what it
 * wants into byte 0. Once that is 0 again, the answer is in bytes 1 and 2.
 */
public final class StockPort extends BusPort {
    /** What a processor can ask for. */
    private static final int COUNT = 1, ORDER = 2, NAME = 3;

    /** Whoever stands behind the counter. */
    public interface Clerk {
        /** How many there are of what is called this. */
        int count(String thing);

        /** Sends up to so many to an address; returns how many are on their way. */
        int order(String thing, int many, String address);

        /** What the {@code n}th of the things there are is called, from 1, the most plentiful first; empty past the last. */
        String name(int n);
    }

    private Clerk clerk;

    public StockPort() {
        super(2);
    }

    /** Who answers from now on; null for nobody: then whoever asks waits. */
    public void staff(Clerk clerk) {
        this.clerk = clerk;
    }

    @Override
    void started(boolean goesOn) {
        if (!goesOn) { // (else whoever asked is still waiting for the answer)
            put(0, 0);
        }
    }

    @Override
    void work() {
        int wants = get(0);
        if (wants == 0 || clerk == null || !settled()) { // (the last answer may still be on its way in)
            return;
        }
        int many = (short) (get(1) | get(2) << 8), answer = 0;
        String thing = getText(PAGE);
        switch (wants) {
            case COUNT -> answer = clerk.count(thing);
            case ORDER -> answer = many <= 0 ? 0 : clerk.order(thing, many, getText(2 * PAGE));
            case NAME -> {
                String name = clerk.name(many);
                putText(PAGE, name);
                answer = name.isEmpty() ? 0 : 1;
            }
            default -> {
            }
        }
        answer = Math.max(0, Math.min(Short.MAX_VALUE, answer));
        put(1, answer);
        put(2, answer >> 8);
        put(0, 0);
    }
}
