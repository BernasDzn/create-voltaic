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

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink.Duty;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink.Status;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The settings of an inverter or a motor drive, and what its door shows. */
public class ConverterBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 5);
    /** Hertz for an inverter, revolutions a minute of the motor for a drive. */
    private double setting;
    /** Volts at which an inverter stops charging a 120 V battery. */
    private double charge = 132;
    /** The redstone signal, and whether one says to turn the other way. */
    private int signal;
    private boolean turned;
    private int comparator;
    // synced to the client
    private Status status = Status.NO_SUPPLY;
    private float dcVolts, dcAmps, volts, amps, watts, hertz, rpm, burning, celsius = 20;

    public ConverterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setting = duty() == Duty.SUPPLY ? InverterLink.HZ : 0;
    }

    public Duty duty() {
        return getBlockState().getBlock() instanceof ConverterBlock b ? b.duty() : Duty.SUPPLY;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        listen();
        apply(); // a printed one's new device doesn't know its settings
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    double setting() {
        return setting;
    }

    void setSetting(double to) {
        setting = to;
        changed();
    }

    double charge() {
        return charge;
    }

    void setCharge(double volts) {
        charge = volts;
        changed();
    }

    int comparator() {
        return comparator;
    }

    private void changed() {
        apply();
        setChanged();
        sendData();
    }

    /** What the redstone round it says. */
    private void listen() {
        if (level == null || level.isClientSide) {
            return;
        }
        Direction side = duty() == Duty.DRIVE ? MotorDriveBlock.turningSide(getBlockState()) : null;
        signal = 0;
        for (Direction d : Direction.values()) {
            if (d != side) {
                signal = Math.max(signal, level.getSignal(worldPosition.relative(d), d));
            }
        }
        turned = side != null && level.getSignal(worldPosition.relative(side), side) > 0;
    }

    private void apply() {
        if (GridBlockEntityHelper.device(this) instanceof InverterLink.DcSide dc) {
            command(dc.link(), setting, charge, signal, turned);
        }
    }

    /** Tells the two devices what the knobs and the redstone say. */
    public static void command(InverterLink link, double setting, double charge, int signal, boolean turned) {
        if (link.duty() == Duty.SUPPLY) {
            link.acSide().setHertz(setting);
            link.acSide().setOn(signal == 0);
            link.dcSide().setChargeVolts(charge / 120);
        } else {
            link.acSide().setHertz(setting / MotorDriveBlock.RPM_PER_HZ * (15 - signal) / 15 * (turned ? -1 : 1));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || !(GridBlockEntityHelper.device(this) instanceof InverterLink.DcSide dc)) {
            return;
        }
        listen();
        apply();
        CompoundTag t = new CompoundTag();
        readings(dc.link(), t);
        readReadings(t);
        ConverterBlock.Lamp lamp = ConverterBlock.Lamp.of(status), was = getBlockState().getValue(ConverterBlock.LAMP);
        if (lamp != was) {
            level.setBlock(worldPosition, getBlockState().setValue(ConverterBlock.LAMP, lamp), Block.UPDATE_ALL);
            boolean on = lamp == ConverterBlock.Lamp.ON;
            if (on || was == ConverterBlock.Lamp.ON || lamp == ConverterBlock.Lamp.FAULT) { // its contactors
                level.playSound(null, worldPosition, on ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.15f, 2);
            }
        }
        if (lamp == ConverterBlock.Lamp.ON && level.getGameTime() % 80 == 0) {
            level.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS,
                0.08f + 0.15f * (float) Math.min(1, dc.link().acSide().load()), 1.7f);
        }
        int says = (int) Math.min(15, Math.round(15 * dc.link().acSide().load()));
        if (says != comparator) {
            comparator = says;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (news.due()) {
            sendData();
        }
    }

    /** What a client is told. */
    public static void readings(InverterLink link, CompoundTag tag) {
        tag.putInt("Status", link.status().ordinal());
        tag.putFloat("DcV", (float) Math.abs(link.dcSide().volts()));
        tag.putFloat("DcI", (float) link.dcSide().amps());
        tag.putFloat("V", (float) link.acSide().volts());
        tag.putFloat("I", (float) link.acSide().amps());
        tag.putFloat("W", (float) link.acSide().watts());
        tag.putFloat("Hz", (float) link.acSide().signedHertz());
        tag.putFloat("Rpm", (float) (link.acSide().motorHertz() * MotorDriveBlock.RPM_PER_HZ));
        tag.putFloat("Burning", (float) link.dcSide().burning());
        tag.putFloat("TempC", (float) link.acSide().temperatureC());
    }

    private void readReadings(CompoundTag tag) {
        Status[] all = Status.values();
        status = all[Math.floorMod(tag.getInt("Status"), all.length)];
        dcVolts = tag.getFloat("DcV");
        dcAmps = tag.getFloat("DcI");
        volts = tag.getFloat("V");
        amps = tag.getFloat("I");
        watts = tag.getFloat("W");
        hertz = tag.getFloat("Hz");
        rpm = tag.getFloat("Rpm");
        burning = tag.getFloat("Burning");
        celsius = tag.getFloat("TempC");
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Setting", setting);
        tag.putDouble("Charge", charge);
        if (clientPacket) {
            tag.putInt("Signal", signal);
            tag.putBoolean("Turned", turned);
            tag.putInt("Status", status.ordinal());
            tag.putFloat("DcV", dcVolts);
            tag.putFloat("DcI", dcAmps);
            tag.putFloat("V", volts);
            tag.putFloat("I", amps);
            tag.putFloat("W", watts);
            tag.putFloat("Hz", hertz);
            tag.putFloat("Rpm", rpm);
            tag.putFloat("Burning", burning);
            tag.putFloat("TempC", celsius);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Setting")) {
            setting = tag.getDouble("Setting");
            charge = tag.getDouble("Charge");
        }
        if (clientPacket) {
            signal = tag.getInt("Signal");
            turned = tag.getBoolean("Turned");
            readReadings(tag);
        }
    }

    /** The figures in the window, or null for a dark one. Four at most, with a point that takes no room of its own. */
    public String figures() {
        return switch (status) {
            case NO_SUPPLY -> null;
            case OVER_VOLTS -> "HI";
            case OVERLOADED -> "OL";
            case HOT -> "HOT";
            case STARVED -> "LO";
            case FILLING -> "----";
            case AT_REST, MATCHING -> duty() == Duty.DRIVE ? "0" : "--.-";
            default -> duty() == Duty.DRIVE ? String.valueOf(Math.round(rpm))
                : String.format(Locale.ROOT, "%.1f", hertz);
        };
    }

    public boolean atFault() {
        return ConverterBlock.Lamp.of(status) == ConverterBlock.Lamp.FAULT;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean drive = duty() == Duty.DRIVE;
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        ChatFormatting colour = switch (ConverterBlock.Lamp.of(status)) {
            case OFF -> ChatFormatting.DARK_GRAY;
            case READY, ON -> status == Status.LIMITING ? ChatFormatting.GOLD : ChatFormatting.GREEN;
            case FAULT -> ChatFormatting.RED;
        };
        String key = "voltaic.goggles.inverter." + status.name().toLowerCase(Locale.ROOT);
        line(tooltip, status == Status.AT_REST && !drive ? key + "_redstone" : key, colour,
            status == Status.NO_SUPPLY ? (int) InverterLink.LEAST_VOLTS : (int) InverterLink.MOST_VOLTS);
        if (status == Status.NO_SUPPLY) {
            return true;
        }
        boolean gives = dcAmps < -0.5;
        line(tooltip, gives ? "voltaic.goggles.inverter.dc_gives" : "voltaic.goggles.inverter.dc", ChatFormatting.AQUA,
            Units.si(dcVolts, "V"), Units.si(Math.abs(dcAmps), "A"), Units.si(Math.abs(dcVolts * dcAmps), "W"));
        if (ConverterBlock.Lamp.of(status) == ConverterBlock.Lamp.ON) {
            line(tooltip, "voltaic.goggles.inverter.ac", ChatFormatting.AQUA, Units.si(volts, "V"), Units.si(amps, "A"),
                Units.si(Math.abs(watts), "W"), String.format(Locale.ROOT, "%.1f", Math.abs(hertz)));
            double load = 100 * amps / duty().ratedAmps();
            line(tooltip, "voltaic.goggles.inverter.load", load > 105 ? ChatFormatting.GOLD : ChatFormatting.GRAY,
                String.format(Locale.ROOT, "%.0f", load), String.format(Locale.ROOT, "%.0f", celsius));
        }
        if (drive) {
            double asked = setting * (15 - signal) / 15 * (turned ? -1 : 1);
            line(tooltip, asked == 0 ? "voltaic.goggles.motor_drive.stop" : asked > 0 ? "voltaic.goggles.motor_drive.forward"
                : "voltaic.goggles.motor_drive.reverse", ChatFormatting.GRAY, Math.round(Math.abs(asked)));
            if (signal > 0 && setting != 0) {
                line(tooltip, "voltaic.goggles.field_controller_redstone", ChatFormatting.RED, signal);
            }
            if (turned && setting != 0) {
                line(tooltip, "voltaic.goggles.motor_drive.turned", ChatFormatting.RED);
            }
        }
        if (burning > 100) {
            line(tooltip, "voltaic.goggles.inverter.burns", ChatFormatting.GOLD, Units.si(burning, "W"));
        }
        return true;
    }

    private static void line(List<Component> tooltip, String key, ChatFormatting colour, Object... args) {
        tooltip.add(Component.literal("     ").append(Component.translatable(key, args).withStyle(colour)));
    }

    @Override
    public float readoutVoltage() {
        return volts;
    }

    @Override
    public float readoutCurrent() {
        return amps;
    }

    @Override
    public float readoutPower() {
        return Math.abs(watts);
    }

    @Override
    public float readoutFrequency() {
        return Math.abs(hertz);
    }
}
