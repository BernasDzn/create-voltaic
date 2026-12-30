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
package io.github.bernasdzn.voltaic.content.control;

import com.simibubi.create.content.kinetics.speedController.SpeedControllerBlockEntity;
import io.github.bernasdzn.voltaic.content.alternator.AlternatorBlock;
import io.github.bernasdzn.voltaic.content.capacitor.CapacitorBankBlock;
import io.github.bernasdzn.voltaic.content.dynamo.DynamoBlock;
import io.github.bernasdzn.voltaic.content.dynamo.StationDynamoBlock;
import io.github.bernasdzn.voltaic.content.earthing.EarthLeakageBreakerBlock;
import io.github.bernasdzn.voltaic.content.fieldcontrol.FieldControllerBlock;
import io.github.bernasdzn.voltaic.content.inverter.InverterBlock;
import io.github.bernasdzn.voltaic.content.inverter.MotorDriveBlock;
import io.github.bernasdzn.voltaic.content.solar.SolarChargerBlock;
import io.github.bernasdzn.voltaic.content.switchboard.CircuitBreakerBlock;
import io.github.bernasdzn.voltaic.content.switches.KnifeSwitchBlock;
import io.github.bernasdzn.voltaic.content.transformer.PowerTransformerBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.Signal;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.CapacitorBankDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.CurrentSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FieldControllerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InductionMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RectifierLink;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThermopileDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TransformerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.VoltageRegulatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WattHourMeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.Order;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading.Kind;
import io.github.bernasdzn.voltaic.solver.telecontrol.SenseDevice;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * How an outstation reads and works each sort of machine. All of the reading goes by the grid, which knows its devices whether their
 * chunks are loaded or not; an order is carried out on the block, as a hand would.
 */
final class Instruments {
    private Instruments() {}

    /** A hand moves a rheostat a tenth at a time, a motor on its spindle by a quarter of a percent. */
    private static final double FIELD_LEAST = 0.8, FIELD_BY = 0.0025;
    private static final int FIELD_LAST = 160;
    private static final double SET_BY = 0.5;
    private static final int SPEED_MOST = 256;
    private static final double BATTERY_HOURS = 0.5;

    /** Where a device is in the network: its terminals. {@code bn} and {@code an}: the return of each side, where it has one of its own. */
    record Ends(Terminal a, @Nullable Terminal an, @Nullable Terminal b, @Nullable Terminal bn) {}

    // ---- what it is ------------------------------------------------------------------------

    /** Whether an outstation has something to do at a block. */
    static boolean reads(ServerLevel level, BlockPos pos) {
        return kind(level.getBlockState(pos).getBlock(), LevelGrid.get(level).device(pos)) != Kind.NOTHING;
    }

    /** What sort of thing a block is, by its device where that is enough. */
    static Kind kind(Block block, @Nullable Device d) {
        if (isSpeedController(block)) {
            return Kind.KNOB;
        }
        return switch (d) {
            case null -> Kind.NOTHING;
            case BreakerDevice b -> Kind.SWITCH;
            case EarthLeakageBreakerDevice b -> Kind.SWITCH;
            case SwitchDevice s -> s.isInline() ? Kind.SWITCH : Kind.NOTHING;
            case FuseDevice f -> f.isInline() ? Kind.SWITCH : Kind.NOTHING;
            case RelayLink.Coil c -> Kind.SWITCH;
            case RelayLink.Contact c -> Kind.SWITCH;
            case MeterDevice m -> Kind.METER;
            case WattHourMeterDevice m -> Kind.METER;
            case WoundDcMachineDevice m -> block instanceof DynamoBlock || block instanceof StationDynamoBlock ? Kind.SOURCE : Kind.LOAD;
            case AlternatorDevice a -> Kind.SOURCE;
            case SolarPanelDevice p -> Kind.SOURCE;
            case ThermopileDevice p -> Kind.SOURCE;
            case SignalSourceDevice s -> Kind.SOURCE;
            case CurrentSourceDevice s -> Kind.SOURCE;
            case ThreePhaseSourceDevice s -> Kind.SOURCE;
            case BatteryDevice b -> Kind.STORE;
            case TransformerDevice t -> Kind.CONVERTER;
            case RectifierLink.AcSide s -> Kind.CONVERTER;
            case InverterLink.DcSide s -> Kind.CONVERTER;
            case SolarChargerLink.PanelSide s -> Kind.CONVERTER;
            case VoltageRegulatorDevice r -> Kind.KNOB;
            case FieldControllerDevice c -> Kind.KNOB;
            case ThreePhaseMotorDevice m -> Kind.LOAD;
            case ElectromagnetDevice m -> Kind.LOAD;
            case CapacitorBankDevice c -> Kind.LOAD;
            case TwoTerminalDevice<?> t -> t.isInline() ? Kind.METER : Kind.LOAD;
            default -> Kind.NOTHING;
        };
    }

    static boolean isSpeedController(Block block) {
        return com.simibubi.create.AllBlocks.ROTATION_SPEED_CONTROLLER.is(block);
    }

    /** What its knob does, by the block alone. */
    static Knob knob(Block block, @Nullable Device d) {
        if (isSpeedController(block)) {
            return new Knob(-SPEED_MOST, 1, "RPM");
        }
        return switch (d) {
            case null -> Knob.NONE;
            case WoundDcMachineDevice m -> kind(block, d) == Kind.SOURCE
                ? new Knob(m.rating().volts() * FIELD_LEAST, m.rating().volts() * FIELD_BY, "V") : new Knob(100 * FIELD_LEAST, 100 * FIELD_BY, "%");
            case AlternatorDevice a -> new Knob(100 * FIELD_LEAST, 100 * FIELD_BY, "%");
            case VoltageRegulatorDevice r -> new Knob(VoltageRegulatorDevice.MIN_SETPOINT, SET_BY, "V");
            case FieldControllerDevice c -> new Knob(-100, 100.0 / FieldControllerBlock.NOTCHES, "%+");
            case TransformerDevice t -> block instanceof PowerTransformerBlock ? new Knob(-10, 5, "%+") : Knob.NONE;
            case CapacitorBankDevice c -> new Knob(0, CapacitorBankBlock.STEP_VAR / 1000, "kVAr");
            case InverterLink.DcSide s -> block instanceof InverterBlock ? new Knob(InverterLink.LEAST_SUPPLY_HZ, InverterBlock.HZ_STEP, "Hz")
                : new Knob(-MotorDriveBlock.RPM_STEP * MotorDriveBlock.STEPS, MotorDriveBlock.RPM_STEP, "RPM");
            case SolarChargerLink.PanelSide s -> new Knob(SolarChargerBlock.LEAST_CHARGE, SolarChargerBlock.CHARGE_STEP, "V");
            default -> Knob.NONE;
        };
    }

    /** How far its knob goes, or 0 while there is nothing to turn. */
    private static int dialLast(Block block, @Nullable Device d, Knob knob) {
        if (knob.isNone()) {
            return 0;
        }
        return switch (d) {
            case WoundDcMachineDevice m -> m.isShuntLinked() ? FIELD_LAST : 0;
            case AlternatorDevice a -> a.isSelfExcited() ? FIELD_LAST : 0;
            case VoltageRegulatorDevice r -> knob.position(VoltageRegulatorDevice.MAX_SETPOINT);
            case FieldControllerDevice c -> 2 * FieldControllerBlock.NOTCHES;
            case TransformerDevice t -> 2 * TransformerDevice.MAX_TAP;
            case CapacitorBankDevice c -> CapacitorBankBlock.MAX_STEPS;
            case InverterLink.DcSide s -> block instanceof InverterBlock ? knob.position(InverterLink.MOST_SUPPLY_HZ) : 2 * MotorDriveBlock.STEPS;
            case SolarChargerLink.PanelSide s -> SolarChargerBlock.CHARGE_LAST;
            case null, default -> isSpeedController(block) ? 2 * SPEED_MOST : 0;
        };
    }

    /** What an outstation's lead can measure to: something in one wire of a line. */
    @Nullable
    static TwoTerminalDevice<?> inline(LevelGrid grid, @Nullable Device d) {
        TwoTerminalDevice<?> t = d instanceof RelayLink.Coil c ? c.link().contact() : d instanceof TwoTerminalDevice<?> two ? two : null;
        return t != null && t.isInline() && grid.grid().device(t.id()) == t ? t : null;
    }

    @Nullable
    static Ends ends(LevelGrid grid, BlockPos pos, @Nullable Device d) {
        TwoTerminalDevice<?> inline = inline(grid, d);
        if (inline != null) {
            return new Ends(inline.terminal(0), inline.terminal(1), inline.terminal(2), inline.terminal(3));
        }
        return switch (d) {
            case null -> null;
            case EarthLeakageBreakerDevice b -> new Ends(b.terminal(0), b.terminal(1), b.terminal(2), b.terminal(3));
            case TransformerDevice t -> new Ends(t.terminal(0), t.terminal(1), t.terminal(2), t.terminal(3));
            case RectifierLink.AcSide s -> across(s, grid.auxDevice(pos));
            case InverterLink.DcSide s -> across(s, grid.auxDevice(pos));
            case SolarChargerLink.PanelSide s -> across(s, grid.auxDevice(pos));
            case VoltageRegulatorDevice r -> null;
            case FieldControllerDevice c -> null;
            default -> new Ends(d.terminal(d.positiveTerminal(0)), d.terminal(d.negativeTerminal(0)), null, null);
        };
    }

    @Nullable
    private static Ends across(Device a, @Nullable Device b) {
        return b == null ? null : new Ends(a.terminal(0), a.terminal(1), b.terminal(0), b.terminal(1));
    }

    // ---- reading it ------------------------------------------------------------------------

    static Reading read(ServerLevel level, LevelGrid grid, BlockPos pos, Block block, @Nullable SenseDevice sense) {
        Device d = grid.device(pos);
        Kind kind = kind(block, d);
        if (kind == Kind.NOTHING) {
            return Reading.NONE;
        }
        Knob knob = knob(block, d);
        int last = dialLast(block, d, knob), dial = last == 0 ? 0 : Math.max(0, Math.min(last, dial(level, pos, block, d, knob)));
        if (d == null) { // a speed controller
            return new Reading(kind, 0, NAN, NAN, NAN, NAN, NAN, NAN, dial, last, NAN, NAN, NAN);
        }
        int flags = 0;
        double volts = NAN, beyond = NAN, amps = NAN, watts = NAN, hertz = NAN, level01 = NAN, rated = NAN, faultAmps = NAN, faultOhms = NAN;
        boolean ac = false;
        TwoTerminalDevice<?> inline = inline(grid, d);
        if (inline != null) {
            amps = inline.current();
            ac = inline.isAlternating();
            if (sense != null && sense.target() == inline && sense.leadWired()) {
                volts = sense.volts();
                beyond = sense.beyond();
                watts = sense.watts();
                ac = sense.alternating();
                // what alternates has no sign of its own: it is the way the power goes
                amps = ac ? Math.copySign(amps, watts) : amps;
                volts = ac ? Math.abs(volts) : volts;
                beyond = ac ? Math.abs(beyond) : beyond;
            }
        }
        switch (d) {
            case BreakerDevice b -> {
                flags |= Reading.WORKS | (b.isClosed() ? Reading.CLOSED : 0) | (b.isTripped() ? Reading.TRIPPED : 0);
                rated = b.rating();
                if (sense != null && sense.target() == b) {
                    faultAmps = sense.faultAmps();
                    faultOhms = sense.faultOhms();
                }
            }
            case EarthLeakageBreakerDevice b -> {
                flags |= Reading.WORKS | (b.isClosed() ? Reading.CLOSED : 0) | (b.isTripped() ? Reading.TRIPPED : 0);
                volts = across(d, 0);
                beyond = across(d, 1);
                amps = b.loadCurrent();
                ac = alternates(d, 0);
                watts = ac ? NAN : volts * amps;
            }
            case SwitchDevice s -> flags |= (block instanceof KnifeSwitchBlock ? Reading.WORKS : 0) | (s.isClosed() ? Reading.CLOSED : 0);
            case FuseDevice f -> {
                flags |= f.isBlown() ? Reading.BROKEN : Reading.CLOSED;
                rated = f.rating();
            }
            case RelayLink.Coil c -> flags |= (c.link().contact().isClosed() ? Reading.CLOSED : 0) | (c.link().contact().isWelded() ? Reading.BROKEN : 0);
            case RelayLink.Contact c -> flags |= (c.isClosed() ? Reading.CLOSED : 0) | (c.isWelded() ? Reading.BROKEN : 0);
            case WattHourMeterDevice m -> {
                volts = across(d, 0);
                beyond = across(d, 1);
                watts = m.power();
                flags |= Reading.CLOSED;
            }
            case MeterDevice m when !m.isInline() -> {
                volts = m.voltage();
                ac = m.isAlternating();
            }
            case MeterDevice m -> flags |= Reading.CLOSED;
            case TransformerDevice t -> {
                volts = t.primaryReading();
                beyond = t.secondaryReading();
                amps = t.secondaryCurrent();
                watts = t.throughPower();
                rated = t.ratedVa() / t.secondaryVoltage();
                ac = true;
                flags |= Reading.CLOSED;
            }
            case RectifierLink.AcSide s -> {
                volts = s.voltage();
                beyond = s.link().dcSide().voltage();
                amps = s.link().dcSide().current();
                watts = Math.abs(s.link().dcPower());
                rated = s.link().ratedWatts() / s.link().ratedDcVoltage();
                flags |= Reading.CLOSED;
            }
            case InverterLink.DcSide s -> {
                InverterLink.AcSide out = s.link().acSide();
                volts = s.volts();
                beyond = out.volts();
                watts = out.watts();
                amps = Math.copySign(out.amps(), watts);
                hertz = Math.abs(out.hertz());
                rated = out.load() > 0.01 ? out.amps() / out.load() : NAN;
                flags |= out.isOn() ? Reading.CLOSED : 0;
            }
            case SolarChargerLink.PanelSide s -> {
                SolarChargerLink.BatterySide out = s.link().batterySide();
                volts = s.volts();
                beyond = out.volts();
                amps = out.amps();
                watts = out.watts();
                flags |= out.isOn() ? Reading.CLOSED : 0;
            }
            case VoltageRegulatorDevice r -> {
                volts = r.sensedVoltage();
                ac = r.acScale();
            }
            case FieldControllerDevice c -> {
                volts = c.outputVoltage();
                amps = c.outputCurrent();
            }
            case ThreePhaseMotorDevice m -> {
                volts = m.voltage();
                amps = m.current();
                watts = m.power();
                rated = m.ratedVa() / (Math.sqrt(3) * m.ratedVoltage());
                ac = true;
            }
            case ThreePhaseSourceDevice s -> {
                volts = s.measuredLineVoltage();
                amps = s.phaseCurrent(0);
                watts = s.outputPower();
                hertz = s.frequency();
                ac = true;
            }
            case ElectromagnetDevice m -> {
                volts = m.voltage();
                amps = m.current();
                watts = m.power();
                flags |= m.isBurnt() ? Reading.BROKEN : 0;
            }
            case CapacitorBankDevice c -> {
                volts = c.voltage();
                amps = c.current();
                watts = c.power();
                ac = true;
            }
            case TwoTerminalDevice<?> t when !t.isInline() -> {
                volts = t.voltage();
                ac = t.isAlternating();
                boolean gives = kind == Kind.SOURCE || kind == Kind.STORE;
                watts = gives ? -t.power() : t.power();
                amps = Math.copySign(t.current(), Math.abs(watts) > 0.05 ? watts : 1);
                if (t instanceof BatteryDevice b) {
                    volts = b.terminalVoltage(); // (its first terminal is the negative one)
                    level01 = b.stateOfCharge();
                    rated = b.rating().ampHours() / BATTERY_HOURS;
                } else if (t instanceof WoundDcMachineDevice m) {
                    rated = m.rating().amps();
                } else if (t instanceof AlternatorDevice a) {
                    rated = a.ratedVa() / a.ratedVoltage();
                    hertz = a.sourceFrequency();
                } else if (t instanceof InductionMotorDevice m) {
                    rated = m.ratedVa() / m.ratedVoltage();
                } else if (t instanceof SolarPanelDevice p) {
                    flags |= p.isBurnt() ? Reading.BROKEN : 0;
                } else if (t instanceof ThermopileDevice p) {
                    flags |= p.isBurnt() ? Reading.BROKEN : 0;
                }
            }
            default -> {
            }
        }
        Network n = d.network();
        if (n != null) {
            flags |= n.isPaused() ? Reading.ASLEEP : 0;
            if (ac) {
                flags |= Reading.ALTERNATING;
                hertz = Double.isNaN(hertz) ? n.frequency() : hertz;
            }
        }
        return new Reading(kind, flags, volts, beyond, amps, watts, hertz, level01, dial, last, rated, faultAmps, faultOhms);
    }

    private static final double NAN = Double.NaN;

    private static double across(Device d, int port) {
        Network n = d.network();
        Signal s = n == null ? null : n.portSignal(d, port);
        return s == null ? NAN : s.reading();
    }

    private static boolean alternates(Device d, int port) {
        Network n = d.network();
        Signal s = n == null ? null : n.portSignal(d, port);
        return s != null && s.isAlternating();
    }

    /** Where its knob stands. */
    private static int dial(ServerLevel level, BlockPos pos, Block block, @Nullable Device d, Knob knob) {
        return switch (d) {
            case WoundDcMachineDevice m -> (int) Math.round((m.rheostat() - FIELD_LEAST) / FIELD_BY);
            case AlternatorDevice a -> (int) Math.round((a.excitation() - FIELD_LEAST) / FIELD_BY);
            case VoltageRegulatorDevice r -> knob.position(r.setpoint());
            case FieldControllerDevice c -> knob.position(100 * c.target());
            case TransformerDevice t -> t.tap() + TransformerDevice.MAX_TAP;
            case CapacitorBankDevice c -> c.steps();
            case InverterLink.DcSide s when block instanceof InverterBlock -> knob.position(s.link().acSide().setHertz());
            case SolarChargerLink.PanelSide s -> knob.position(120 * s.link().batterySide().chargeVolts());
            case null, default -> {
                if (!level.isLoaded(pos)) {
                    yield 0;
                }
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof SpeedControllerBlockEntity c) {
                    yield c.targetSpeed.getValue() + SPEED_MOST;
                }
                var dial = block instanceof Tunable t ? t.dial(level.getBlockState(pos), level, pos, 0) : null;
                yield dial == null ? 0 : dial.step();
            }
        };
    }

    // ---- working it ------------------------------------------------------------------------

    /** Does what the control room ordered. Where nobody is near, the chunk is fetched for it: a motor drive works a switch in an empty station too. */
    static void obey(ServerLevel level, LevelGrid grid, BlockPos pos, Order order) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        Device d = grid.device(pos);
        if (order.what() != Order.What.TURN) {
            boolean close = order.what() == Order.What.CLOSE;
            if (d instanceof BreakerDevice b && block instanceof CircuitBreakerBlock) {
                if (b.isClosed() != close || b.isTripped()) {
                    CircuitBreakerBlock.setClosed(level, pos, state, close, b);
                }
            } else if (d instanceof EarthLeakageBreakerDevice b && block instanceof EarthLeakageBreakerBlock) {
                if (b.isClosed() != close || b.isTripped()) {
                    EarthLeakageBreakerBlock.setClosed(level, pos, state, close, b);
                }
            } else if (block instanceof KnifeSwitchBlock && state.getValue(KnifeSwitchBlock.OPEN) == close) {
                KnifeSwitchBlock.setClosed(level, pos, state, close);
            }
            return;
        }
        Knob knob = knob(block, d);
        int last = dialLast(block, d, knob), to = order.value();
        if (to < 0 || to > last || last == 0) {
            return;
        }
        switch (d) {
            case WoundDcMachineDevice m -> m.setRheostat(FIELD_LEAST + to * FIELD_BY);
            case AlternatorDevice a -> a.setExcitation(FIELD_LEAST + to * FIELD_BY);
            case VoltageRegulatorDevice r -> r.setSetpoint(knob.value(to));
            case null, default -> {
                if (level.getBlockEntity(pos) instanceof SpeedControllerBlockEntity c) {
                    c.targetSpeed.setValue(to - SPEED_MOST);
                } else if (block instanceof Tunable t) {
                    t.tune(state, level, pos, 0, to);
                }
            }
        }
    }
}
