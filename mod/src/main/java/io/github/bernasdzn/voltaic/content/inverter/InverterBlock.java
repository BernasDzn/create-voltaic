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
package io.github.bernasdzn.voltaic.content.inverter;

import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Tunable;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Makes 240 V AC of 100 to 2500 V DC, 10 kVA, and joins what already feeds its line. Its right knob is the frequency: set
 * below the line's, it takes power from the AC side and charges the battery on the DC side, up to the volts of the left
 * knob. A redstone signal switches it off.
 */
public class InverterBlock extends ConverterBlock {
    private static final double HZ_STEP = 0.5;
    /** Volts for a battery that is called 120 V, which it stops charging at. */
    private static final int LEAST_CHARGE = 126, CHARGE_STEP = 2, CHARGE_LAST = 12;

    public InverterBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InverterLink.Duty duty() {
        return InverterLink.Duty.SUPPLY;
    }

    @Override
    @Nullable
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        ConverterBlockEntity be = getBlockEntity(level, pos);
        if (be == null) {
            return null;
        }
        return part == 1
            ? new Dial(1, Tunable.title("inverter_charge"), CHARGE_LAST, (int) Math.round((be.charge() - LEAST_CHARGE) / CHARGE_STEP),
                i -> Component.literal(LEAST_CHARGE + i * CHARGE_STEP + " V"), true, false)
            : Dial.live(Tunable.title("inverter"), (int) ((InverterLink.MOST_SUPPLY_HZ - InverterLink.LEAST_SUPPLY_HZ) / HZ_STEP),
                (int) Math.round((be.setting() - InverterLink.LEAST_SUPPLY_HZ) / HZ_STEP),
                i -> Component.literal(String.format(Locale.ROOT, "%.1f Hz", InverterLink.LEAST_SUPPLY_HZ + i * HZ_STEP)));
    }

    /** The knob for the battery is on the DC side, the one for the frequency on the AC side. */
    @Override
    @Nullable
    public Dial dialAt(BlockState state, Level level, BlockPos pos, Vec3 hit) {
        return dial(state, level, pos, hit.subtract(Vec3.atCenterOf(pos)).dot(Vec3.atLowerCornerOf(state.getValue(FACING).getClockWise().getNormal())) > 0 ? 1 : 0);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> {
            if (part == 1) {
                be.setCharge(LEAST_CHARGE + step * CHARGE_STEP);
            } else {
                be.setSetting(InverterLink.LEAST_SUPPLY_HZ + step * HZ_STEP);
            }
        });
    }

    @Override
    public int portCount(BlockState state) {
        return 2;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.in.dc_pos";
            case 1 -> "voltaic.terminal.in.dc_neg";
            case 2 -> "voltaic.terminal.out.ac_a";
            case 3 -> "voltaic.terminal.out.ac_b";
            default -> null;
        };
    }

    /** Neither side of the AC is the live one. */
    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal == 2 || terminal == 3 ? TINT_INLINE : super.terminalTint(level, pos, state, terminal);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal < 2 ? 13 : 3, 16, terminal % 2 == 0 ? 5 : 11);
    }
}
