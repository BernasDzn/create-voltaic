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
package io.github.bernasdzn.voltaic.content.dynamo;

import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * What the wound-field DC machines (dynamo, station dynamo, DC motor) share: the field
 * terminals F+ and F- beside the armature's, the built-in shunt field rheostat that
 * sneak-use steps while the shunt links are in, and the goggle line for the field.
 */
public final class FieldTerminals {
    private FieldTerminals() {}

    /** Terminal names: armature + and -, field F+ and F-. */
    public static String label(int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.armature_pos";
            case 1 -> "voltaic.terminal.armature_neg";
            case 2 -> "voltaic.terminal.field_pos";
            default -> "voltaic.terminal.field_neg";
        };
    }

    /** Sneak-use: steps the shunt field rheostat, or says the field is wired out. */
    public static InteractionResult stepRheostat(Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel serverLevel
            && LevelGrid.get(serverLevel).device(pos) instanceof WoundDcMachineDevice machine) {
            if (!machine.isShuntLinked()) {
                player.displayClientMessage(Component.translatable("voltaic.dc_machine.field_wired_out")
                    .withStyle(ChatFormatting.GRAY), true);
                return InteractionResult.SUCCESS;
            }
            double[] settings = WoundDcMachineDevice.RHEOSTAT_SETTINGS;
            double next = settings[0];
            for (int i = 0; i < settings.length; i++) {
                if (Math.abs(settings[i] - machine.rheostat()) < 1e-6) {
                    next = settings[(i + 1) % settings.length];
                }
            }
            machine.setRheostat(next);
            level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f, 1.2f);
            player.displayClientMessage(Component.translatable("voltaic.dc_machine.rheostat",
                rheostatText(machine.rating().generator(), machine.rating().volts(), next))
                .withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A dynamo's rheostat is marked in the volts it builds up to; a motor's in field strength. */
    public static Component rheostatText(boolean generator, double ratedVolts, double setting) {
        return generator
            ? Component.literal(Math.round(setting * ratedVolts) + " V")
            : Component.translatable("voltaic.dc_machine.rheostat_field", Math.round(setting * 100));
    }

    /** The goggle line for the field: its current and flux, and how it is fed. */
    public static void addGoggleLine(List<Component> tooltip, float fieldAmps, float flux, boolean linked,
                                     boolean generator, double ratedVolts, float rheostat) {
        String amps = String.format(Locale.ROOT, "%.2f A", Math.abs(fieldAmps));
        String fluxPct = String.valueOf(Math.round(flux * 100));
        Component line = linked
            ? Component.translatable("voltaic.goggles.dc_field_shunt", amps, fluxPct,
                rheostatText(generator, ratedVolts, rheostat))
            : Component.translatable("voltaic.goggles.dc_field_external", amps, fluxPct);
        tooltip.add(Component.literal("     ").append(line.copy().withStyle(ChatFormatting.GRAY)));
    }
}
