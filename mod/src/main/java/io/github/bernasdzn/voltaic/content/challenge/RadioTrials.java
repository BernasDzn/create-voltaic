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
package io.github.bernasdzn.voltaic.content.challenge;

import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.challenge.Site.Station;
import io.github.bernasdzn.voltaic.content.radio.HornSpeakerBlockEntity;
import io.github.bernasdzn.voltaic.content.telegraph.MorseRegisterBlockEntity;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;

/** The challenges on the air. A key goes up and down, so what a transmitter did a moment ago counts as well. */
final class RadioTrials {
    private RadioTrials() {}

    /** Watts an aerial must radiate to count as sending, more than an oscillating receiver leaks; and to be well on the air. */
    private static final double SENDING = 1e-6, WELL = 20e-6;
    /** Ohms of the poorest earth that counts: a stake is about 25, none at all 100. */
    private static final double EARTH = 80;
    /** Ticks for which a transmitter that has fallen silent still counts as on the air. */
    private static final int LATELY = 200;

    static Marks carrier(Site site, Memory memory) {
        Marks best = new Marks(3);
        for (Station s : site.stations()) {
            if (s.pos().getCenter().distanceTo(site.centre) > Site.REACH) {
                continue;
            }
            boolean aerial = s.air().hasAerial(), earth = aerial && s.air().earthOhms() < EARTH;
            double watts = s.air().radiatedWatts();
            best = Marks.better(best, new Marks(3).set(0, aerial)
                .set(1, earth, aerial ? String.format(Locale.ROOT, "%.0f Ω", s.air().earthOhms()) : "")
                .set(2, earth && watts >= WELL, power(watts)));
        }
        return best;
    }

    /** An aerial's few millionths of a watt, or its many. */
    private static String power(double watts) {
        return watts >= 1e-3 ? Units.si(watts, "W") : String.format(Locale.ROOT, "%.1f µW", watts * 1e6);
    }

    private static final class Sender {
        long at = Long.MIN_VALUE / 2;
        double watts;
        /** Whether its carrier is up now, and since when. */
        boolean up;
        long since;
    }

    private record Sending(Station station, Sender was) {}

    /** The transmitters that are, or a moment ago were, on the air. */
    private static List<Sending> senders(Site site, Memory memory) {
        List<Sending> out = new ArrayList<>();
        for (Station s : site.stations()) {
            Sender was = memory.of(List.of("sender", s.pos()), Sender::new);
            double watts = s.air().radiatedWatts();
            boolean up = watts >= SENDING;
            if (up != was.up) {
                was.up = up;
                was.since = site.now;
            }
            if (up) {
                was.at = site.now;
                was.watts = watts;
            }
            if (site.now - was.at < LATELY) {
                out.add(new Sending(s, was));
            }
        }
        return out;
    }

    /** How loud a receiver was while the key was down and while it was up. */
    private static final class Heard {
        double emf;
        final Deque<Double> down = new ArrayDeque<>(), up = new ArrayDeque<>();

        static double mean(Deque<Double> of) {
            return of.stream().mapToDouble(d -> d).average().orElse(0);
        }
    }

    /** Blocks from the transmitter to who hears it, and from the transmitter to the register. */
    private static final int HEAR_BLOCKS = 50, MESSAGE_BLOCKS = 64;
    /** Looks kept of each kind, and how many there must be: a second and a half. */
    private static final int KEPT = 60, ENOUGH = 15;

    static Marks hear(Site site, Memory memory) {
        Marks best = new Marks(3);
        List<Sending> senders = senders(site, memory);
        List<Station> all = senders.isEmpty() ? List.of() : site.stations();
        for (Sending tx : senders) {
            String watts = power(tx.was.watts);
            best = Marks.better(best, new Marks(3).set(0, true, watts));
            for (Station rx : all) {
                double away = rx.pos().getCenter().distanceTo(tx.station.pos().getCenter());
                Circuit c = away < HEAR_BLOCKS ? null : site.circuitOf(rx.pos());
                if (c == null || c.parts.stream().anyMatch(p -> p.pos().equals(tx.station.pos()))) {
                    continue;
                }
                Heard h = memory.of(List.of("hear", tx.station.pos(), rx.pos()), Heard::new);
                double emf = rx.air().emfOf(tx.station.air());
                h.emf = tx.was.up && emf > 0 ? emf : h.emf; // (with the key up only what the valve leaks)
                double loud = 0;
                for (Circuit.Part p : c.parts) {
                    loud = Math.max(loud, p.entity() instanceof CircuitBoardBlockEntity b ? b.loudness()
                        : p.entity() instanceof HornSpeakerBlockEntity horn ? horn.played() : 0);
                }
                // (a receiver takes a moment to fall silent, or to swing in)
                if (site.now - tx.was.since >= 10) {
                    Deque<Double> of = tx.was.up ? h.down : h.up;
                    of.add(loud);
                    if (of.size() > KEPT) {
                        of.poll();
                    }
                }
                double down = Heard.mean(h.down), up = Heard.mean(h.up);
                boolean both = h.down.size() >= ENOUGH && h.up.size() >= ENOUGH;
                best = Marks.better(best, new Marks(3).set(0, true, watts).set(1, h.emf > 0, h.emf >= 1e-3 ? Units.si(h.emf, "V") : String.format(Locale.ROOT, "%.0f µV", h.emf * 1e6))
                    .set(2, both && down > 0.002 && down > 2.5 * up, both && down > 0
                        ? String.format(Locale.ROOT, "× %.1f", Math.min(99, down / Math.max(1e-4, up))) : ""));
            }
        }
        return best;
    }

    private static final class Strip {
        /** Where on it the watch began. */
        int from = -1;
        /** Looks at which it was inking, and at which a far transmitter had just then been on the air. */
        int marks, onAir;
    }

    static Marks message(Site site, Memory memory) {
        Marks best = new Marks(3);
        List<Sending> senders = senders(site, memory);
        for (Sending tx : senders) {
            String watts = power(tx.was.watts);
            best = Marks.better(best, new Marks(3).set(0, true, watts));
            for (MorseRegisterBlockEntity register : site.registers) {
                BlockPos pos = register.getBlockPos();
                Circuit c = site.circuitOf(pos);
                if (register.isRemoved() || c != null && c.parts.stream().anyMatch(p -> p.pos().equals(tx.station.pos()))) {
                    continue; // wired to it: a telegraph
                }
                double away = blocks(pos, tx.station.pos());
                Strip s = memory.of(List.of("strip", pos, tx.station.pos()), Strip::new);
                int length = register.ink().length();
                if (s.from < 0 || length < s.from) {
                    s.from = s.from < 0 ? length : 0; // (0: torn off)
                }
                if (register.armatureDown()) {
                    s.marks++;
                    s.onAir += tx.was.up || site.now - tx.was.at <= 20 ? 1 : 0;
                }
                boolean there = away >= MESSAGE_BLOCKS;
                int right = there && s.onAir >= 0.6 * s.marks ? MorseInk.sos(register.ink().subSequence(s.from, length)) : 0;
                best = Marks.better(best, new Marks(3).set(0, true, watts)
                    .set(1, there && register.hasPaper(), String.format(Locale.ROOT, "%.0f m", away))
                    .set(2, right == MorseInk.SOS, right + " / " + MorseInk.SOS));
            }
        }
        return best;
    }

    private static double blocks(BlockPos a, BlockPos b) {
        return Math.sqrt(a.distSqr(b));
    }
}
