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
package io.github.bernasdzn.voltaic.content.lamp;

import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * What is screwed into a {@link LampBlock lamp socket}. Each bulb is a real filament lamp
 * rating: the supply it is made for, what it draws there, the light it gives there and how many
 * hours it lasts there. Everything else (inrush, dimming, flicker, wear, burnout) comes out of the
 * filament model in the solver, so the numbers here are only the maker's label.
 *
 * <p>Ratings follow ordinary general-service lamps: a 240 V filament is longer and thinner than a
 * 120 V one of the same wattage, so it gives less light per watt and heats and cools faster;
 * a low-voltage filament is short and thick, slow to heat, and the least efficient of all.
 */
public enum LampBulb implements StringRepresentable {
    NONE("none", 0, 0, 0, LampDevice.DEFAULT_TIME_CONSTANT, 0, Shape.NONE),
    V12_10W("12v_10w", 12, 10, 120, 0.12, 1000, Shape.SMALL),
    V120_60W("120v_60w", 120, 60, 860, 0.08, 1000, Shape.STANDARD),
    V120_100W("120v_100w", 120, 100, 1690, 0.12, 1000, Shape.LARGE),
    V240_60W("240v_60w", 240, 60, 710, 0.06, 1000, Shape.STANDARD),
    V240_100W("240v_100w", 240, 100, 1340, 0.09, 1000, Shape.LARGE);

    /**
     * Seconds of play in one in-game hour (1000 ticks). Bulb lives are rated in hours of the
     * world's own clock, the way crops and days are: a 1000 h bulb lasts about 42 Minecraft days
     * of burning, about 14 hours of play, at its rated voltage.
     */
    public static final double GAME_HOUR_SECONDS = 50;
    /**
     * Illuminance, lux, that sets how far light reaches: a source's light level is the distance in
     * blocks at which its light falls to this (inverse square). About bright moonlight: enough to
     * see by. A 120 V 60 W bulb (860 lm) reaches 14 blocks, like a torch; a 100 W bulb passes 15,
     * so it still gives full light when the supply sags.
     */
    public static final double VISIBLE_LUX = 0.35;

    private final String name;
    private final double volts;
    private final double watts;
    private final double lumens;
    private final double timeConstant;
    private final double lifeHours;
    private final Shape shape;

    LampBulb(String name, double volts, double watts, double lumens, double timeConstant, double lifeHours,
             Shape shape) {
        this.name = name;
        this.volts = volts;
        this.watts = watts;
        this.lumens = lumens;
        this.timeConstant = timeConstant;
        this.lifeHours = lifeHours;
        this.shape = shape;
    }

    public double volts() {
        return volts;
    }

    public double watts() {
        return watts;
    }

    /** Light output at the rated voltage, lumens. */
    public double lumens() {
        return lumens;
    }

    /** Seconds for the filament to approach a new temperature. */
    public double timeConstant() {
        return timeConstant;
    }

    /** Rated life at the rated voltage, in-game hours. */
    public double lifeHours() {
        return lifeHours;
    }

    /** Rated life at the rated voltage, seconds of simulated time. */
    public double lifeSeconds() {
        return lifeHours * GAME_HOUR_SECONDS;
    }

    public Shape shape() {
        return shape;
    }

    /** The bulb item's registry name. */
    public String itemName() {
        return "lamp_bulb_" + name;
    }

    /** "120 V 60 W". */
    public String label() {
        return String.format(Locale.ROOT, "%.0f V %.0f W", volts, watts);
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** The bulb with this rating, or null (a lamp saved before bulbs came in is a 120 V 60 W one). */
    public static LampBulb byRating(double volts, double watts) {
        for (LampBulb b : values()) {
            if (b != NONE && b.volts == volts && b.watts == watts) {
                return b;
            }
        }
        return null;
    }

    /**
     * Light level for a source giving {@code lumens}: the distance at which its light falls to
     * {@link #VISIBLE_LUX}, spread evenly over a sphere, capped at 15.
     */
    public static int lightLevel(double lumens) {
        if (!(lumens > 0)) {
            return 0;
        }
        double reach = Math.sqrt(lumens / (4 * Math.PI * VISIBLE_LUX));
        return (int) Math.min(15, Math.round(reach));
    }

    /** How a bulb looks in the socket. */
    public enum Shape {
        NONE, SMALL, STANDARD, LARGE
    }
}
