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
package io.github.bernasdzn.voltaic.content.board.fab;

import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * An electric heating element with a thermostat, as in the laminator's rollers and the
 * process tank: a resistor on the grid that heats a lump of metal, which loses heat to
 * the room. The power it draws is whatever the grid delivers, so a sagging supply
 * heats slower and may never reach temperature.
 */
public final class Heater {
    public static final double AMBIENT = 20;
    /** Resistance of a switched-off element. */
    public static final double OFF = 1e7;

    private final double ratedVolts;
    private final double ratedWatts;
    /** Heat capacity, J/K. */
    private double capacity;
    /** Heat loss to the room, W/K. */
    private final double loss;
    private double setpoint;
    private double temperature = AMBIENT;
    private boolean on;
    private double power;

    /**
     * @param ratedWatts what the element draws at {@code ratedVolts}
     * @param capacity   heat capacity of what it heats, J/K
     * @param maxTemp    temperature it would settle at if left on, at its rating
     * @param setpoint   the thermostat opens above this and closes 5 degrees below
     */
    public Heater(double ratedVolts, double ratedWatts, double capacity, double maxTemp, double setpoint) {
        this.ratedVolts = ratedVolts;
        this.ratedWatts = ratedWatts;
        this.capacity = capacity;
        this.loss = ratedWatts / (maxTemp - AMBIENT);
        this.setpoint = setpoint;
    }

    public double resistance() {
        return ratedVolts * ratedVolts / ratedWatts;
    }

    /** A fresh element for the grid, switched off. */
    public ResistorDevice createDevice(long id) {
        return new ResistorDevice(id, OFF);
    }

    /**
     * One tick: heat from what the element drew, loss to the room, and the thermostat.
     * {@code wanted} switches the whole heater off when the machine is idle.
     */
    public void tick(ResistorDevice element, boolean wanted, double dt) {
        power = Math.max(0, element.power());
        temperature += (power - loss * (temperature - AMBIENT)) * dt / capacity;
        boolean next = wanted && (on ? temperature < setpoint : temperature < setpoint - 5);
        if (next != on || element.resistance() != (next ? resistance() : OFF)) {
            on = next;
            element.setResistance(on ? resistance() : OFF);
        }
    }

    /** For a heater whose load changes, such as a tank being filled. */
    public void setCapacity(double capacity) {
        this.capacity = Math.max(1, capacity);
    }

    public void setSetpoint(double setpoint) {
        this.setpoint = setpoint;
    }

    public double setpoint() {
        return setpoint;
    }

    public double temperature() {
        return temperature;
    }

    public double power() {
        return power;
    }

    public boolean on() {
        return on;
    }

    public void write(CompoundTag tag) {
        tag.putDouble("Temp", temperature);
        tag.putBoolean("HeaterOn", on);
        tag.putDouble("HeaterW", power);
    }

    public void read(CompoundTag tag) {
        temperature = tag.contains("Temp") ? tag.getDouble("Temp") : AMBIENT;
        on = tag.getBoolean("HeaterOn");
        power = tag.getDouble("HeaterW");
    }

    public void addTooltip(List<Component> tooltip) {
        tooltip.add(FabTooltips.line(Component.translatable("voltaic.fab.heater",
            String.format(Locale.ROOT, "%.0f", temperature), Units.si(power, "W"))
            .withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GRAY)));
    }
}
