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
package io.github.bernasdzn.voltaic.content.tools;

import io.github.bernasdzn.voltaic.content.creative.CreativeParam;
import io.github.bernasdzn.voltaic.content.earthing.EarthStakeBlockEntity;
import io.github.bernasdzn.voltaic.content.scope.ProbeTargets;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.network.MeterReadingPayload;
import io.github.bernasdzn.voltaic.network.MeterReadingPayload.Row;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Frame;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.CapacitorBankDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink;
import io.github.bernasdzn.voltaic.solver.grid.device.RectifierLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ReceivingCoilDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TransformerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Works out what a multimeter shows: the voltage between its leads, or how the block in front of it is doing. */
public final class MeterReader {
    private MeterReader() {}

    /** Wires warmer than this get a line, in °C. */
    private static final double WARM = 35, HOT = 90;

    /** @param pos the electrical block the player looks at, or null */
    public static MeterReadingPayload read(ServerLevel level, Player player, ItemStack stack, @Nullable BlockPos pos, int term, boolean exact) {
        MultimeterItem.Leads leads = MultimeterItem.check(player, stack);
        if (leads.black() == null && leads.red() == null) {
            return pos == null ? nothing() : block(level, pos, term, exact);
        }
        // the lead still in the hand touches whatever the player points at
        MultimeterItem.Lead touched = pos != null && exact ? new MultimeterItem.Lead(pos, term, "") : null;
        return between(level, leads.red() == null ? touched : leads.red(), leads.black() == null ? touched : leads.black());
    }

    private static MeterReadingPayload nothing(Row... rows) {
        return new MeterReadingPayload(Component.empty(), Double.NaN, Double.NaN, Double.NaN, 0, List.of(rows));
    }

    /** The voltage at the red lead over the black one. */
    private static MeterReadingPayload between(ServerLevel level, @Nullable MultimeterItem.Lead red, @Nullable MultimeterItem.Lead black) {
        if (red == null || black == null) {
            return nothing();
        }
        LevelGrid grid = LevelGrid.get(level);
        Terminal a = ProbeTargets.solverTerminal(level, grid, red.pos(), red.term());
        Terminal b = ProbeTargets.solverTerminal(level, grid, black.pos(), black.term());
        Device da = a == null ? null : grid.grid().device(a.device()), db = b == null ? null : grid.grid().device(b.device());
        if (da == null || db == null || da.network() == null || da.network() != db.network()) {
            return nothing(new Row(Component.translatable("voltaic.multimeter.apart"), "", MeterReadingPayload.WARN));
        }
        Network network = da.network();
        Network.Between v = network.between(da, a.index(), db, b.index());
        return new MeterReadingPayload(Component.empty(), v.reading(), Double.NaN, Double.NaN,
            network.isAc() && v.alternates() && v.reading() > 1e-3 ? network.frequency() : 0, List.of());
    }

    private static MeterReadingPayload block(ServerLevel level, BlockPos pos, int term, boolean exact) {
        BlockState state = level.getBlockState(pos);
        LevelGrid grid = LevelGrid.get(level);
        Device device = grid.device(pos);
        if (!(state.getBlock() instanceof ElectricalBlock eb) || device == null) {
            return nothing();
        }
        Component title = state.getBlock().getName();
        List<Row> rows = new ArrayList<>();
        if (eb.isFrameTerminal(state, term)) {
            Frame frame = device.frame();
            if (frame == null) {
                return nothing();
            }
            insulation(frame, rows);
            Network network = device.network();
            return new MeterReadingPayload(ProbeTargets.text(ProbeTargets.label(level, pos, term)), frame.frameVoltage(), frame.leakageCurrent(),
                Double.NaN, frame.isAlternating() && network != null ? network.frequency() : 0, rows);
        }
        int port = term / 2, aux = eb.auxPortStart(state);
        if (aux >= 0 && port >= aux) {
            device = grid.auxDevice(pos);
            port -= aux;
        }
        if (device == null || port >= device.portCount()) {
            return nothing();
        }
        if (eb.portCount(level, pos, state) > 1) {
            title = ProbeTargets.text(ProbeTargets.label(level, pos, term));
        }
        Network network = device.network();
        double volts = network == null ? 0
            : network.voltageBetween(device, device.positiveTerminal(port), device.negativeTerminal(port));
        boolean ac = network != null && network.isAc() && network.portSignal(device, port).isAlternating() && Math.abs(volts) > 1e-3;
        double amps = amps(device, port), watts = watts(device, volts, amps, ac);
        if (ac && device instanceof TwoTerminalDevice<?> two && Math.abs(two.power()) > 0.01) {
            rows.add(row("power_factor", String.format(Locale.ROOT, "%.2f", two.powerFactor())));
        }
        if (device instanceof BatteryDevice battery) {
            double charge = battery.stateOfCharge();
            rows.add(new Row(label("charge"), String.format(Locale.ROOT, "%.0f %%", charge * 100),
                charge < 0.2 ? MeterReadingPayload.WARN : MeterReadingPayload.PLAIN));
            double health = battery.state().health();
            if (health < 0.98) {
                rows.add(new Row(label("health"), String.format(Locale.ROOT, "%.0f %%", health * 100),
                    health < 0.7 ? MeterReadingPayload.WARN : MeterReadingPayload.PLAIN));
            }
        }
        if (device instanceof RelayLink.Coil coil) {
            rows.add(row("rated", CreativeParam.si(coil.link().ratedCoilCurrent(), "A")));
        }
        if (device instanceof EarthElectrodeDevice earth) {
            rows.add(row("earth", CreativeParam.si(earth.resistance(), "Ω")));
            if (level.getBlockEntity(pos) instanceof EarthStakeBlockEntity stake && stake.survey() != null) {
                rows.add(new Row(Component.translatable("voltaic.multimeter.soil",
                    Component.translatable(stake.survey().top().translationKey())), "", MeterReadingPayload.PLAIN));
            }
        }
        if (device.frame() != null) {
            insulation(device.frame(), rows);
        }
        double hottest = 0;
        for (CableLink c : grid.cablesAt(pos)) {
            hottest = Math.max(hottest, c.wire().temperatureC());
        }
        if (hottest >= WARM) {
            rows.add(new Row(label("wires"), String.format(Locale.ROOT, "%.0f °C", hottest),
                hottest >= HOT ? MeterReadingPayload.BAD : MeterReadingPayload.WARN));
        }
        return new MeterReadingPayload(title, volts, amps, watts, ac ? network.frequency() : 0, rows);
    }

    /** How well a machine's windings are kept from its frame. */
    private static void insulation(Frame frame, List<Row> rows) {
        if (frame.isFaulted()) {
            rows.add(new Row(label("frame_fault"), "", MeterReadingPayload.BAD));
        } else {
            double ohms = frame.insulationOhms();
            rows.add(new Row(label("insulation"), CreativeParam.si(ohms, "Ω"), ohms < 1e6 ? MeterReadingPayload.WARN : MeterReadingPayload.PLAIN));
        }
    }

    /** The current through one of a device's ports, or NaN for a device that can't tell. */
    private static double amps(Device device, int port) {
        return switch (device) {
            case BatteryDevice battery when Math.abs(battery.current()) < 1e-4 -> 0;
            case TwoTerminalDevice<?> two -> two.current();
            case TransformerDevice t -> port == 0 ? t.primaryCurrent() : t.secondaryCurrent();
            case ThreePhaseSourceDevice s -> port == 0 ? s.phaseCurrent(0) : Double.NaN;
            case CapacitorBankDevice bank -> bank.current();
            case RectifierLink.AcSide side -> side.current();
            case RectifierLink.DcSide side -> side.current();
            case InverterLink.DcSide side -> side.amps();
            case InverterLink.AcSide side -> side.amps();
            case SolarChargerLink.PanelSide side -> side.amps();
            case SolarChargerLink.BatterySide side -> side.amps();
            case ThreePhaseMotorDevice motor -> motor.current();
            case TeslaCoilDevice coil -> coil.amps();
            case ReceivingCoilDevice coil -> coil.amps();
            case RelayLink.Coil coil -> coil.current();
            case ElectromagnetDevice magnet -> magnet.current();
            case EarthElectrodeDevice earth -> earth.earthCurrent();
            case BoardDevice board -> board.pinCurrent(port);
            default -> Double.NaN;
        };
    }

    private static double watts(Device device, double volts, double amps, boolean ac) {
        return switch (device) {
            case TwoTerminalDevice<?> two -> Math.abs(two.power());
            case CapacitorBankDevice bank -> Math.abs(bank.power());
            case RectifierLink.AcSide side -> Math.abs(side.power());
            case InverterLink.AcSide side -> Math.abs(side.watts());
            case SolarChargerLink.PanelSide side -> side.watts();
            case SolarChargerLink.BatterySide side -> side.watts();
            case ThreePhaseMotorDevice motor -> Math.abs(motor.power());
            case TeslaCoilDevice coil -> Math.abs(coil.watts());
            case ReceivingCoilDevice coil -> Math.abs(coil.watts());
            case ElectromagnetDevice magnet -> Math.abs(magnet.power());
            // volts times amps is the power only where nothing alternates
            default -> ac ? Double.NaN : Math.abs(volts * amps);
        };
    }

    private static Component label(String key) {
        return Component.translatable("voltaic.multimeter." + key);
    }

    private static Row row(String key, String value) {
        return new Row(label(key), value, MeterReadingPayload.PLAIN);
    }
}
