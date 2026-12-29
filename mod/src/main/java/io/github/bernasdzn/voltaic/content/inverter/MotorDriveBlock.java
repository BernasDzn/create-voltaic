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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Runs three-phase motors at any speed, either way, from 100 to 2500 V DC, 12 kVA; what a motor gives back as it slows down
 * goes back into the DC side. Its knob is the speed, stop in the middle. A redstone signal winds the speed down, to a stop
 * at 15, as on a field controller; one on its right-hand side turns the motor the other way.
 */
public class MotorDriveBlock extends ConverterBlock {
    /** Revolutions a minute of a {@link ThreePhaseMotorBlock} for each hertz. */
    public static final double RPM_PER_HZ = ThreePhaseMotorBlock.SYNC_RPM / ThreePhaseMotorBlock.RATED_HZ;
    private static final int RPM_STEP = 8, STEPS = 32;

    public MotorDriveBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InverterLink.Duty duty() {
        return InverterLink.Duty.DRIVE;
    }

    /** The side that a signal turns the motor round on: the reader's right. */
    public static Direction turningSide(BlockState state) {
        return state.getValue(FACING).getCounterClockWise();
    }

    @Override
    @Nullable
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        ConverterBlockEntity be = getBlockEntity(level, pos);
        return be == null ? null : Dial.live(Tunable.title("motor_drive"), 2 * STEPS, (int) Math.round(be.setting() / RPM_STEP) + STEPS,
            i -> text((i - STEPS) * RPM_STEP));
    }

    private static Component text(int rpm) {
        return Component.translatable(rpm == 0 ? "voltaic.motor_drive.stop" : rpm > 0 ? "voltaic.motor_drive.forward"
            : "voltaic.motor_drive.reverse", Math.abs(rpm), Math.round(Math.abs(rpm) / RPM_PER_HZ));
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> be.setSetting((step - STEPS) * RPM_STEP));
    }

    @Override
    public int portCount(BlockState state) {
        return 3;
    }

    /** Ports 1 and 2 are the three lines; the fourth pole is not there. */
    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal != 5;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return switch (terminal) {
            case 0 -> "voltaic.terminal.in.dc_pos";
            case 1 -> "voltaic.terminal.in.dc_neg";
            case 2, 3, 4 -> ThreePhaseMotorBlock.lineLabel(terminal - 2);
            default -> null;
        };
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return terminal >= 2 && terminal <= 4 ? ThreePhaseMotorBlock.lineTint(terminal - 2)
            : super.terminalTint(level, pos, state, terminal);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return terminal < 2 ? placement().pixel(state, 13, 16, terminal == 0 ? 5 : 11)
            : placement().pixel(state, 3, 16, 3 + 5 * Math.min(2, terminal - 2));
    }
}
