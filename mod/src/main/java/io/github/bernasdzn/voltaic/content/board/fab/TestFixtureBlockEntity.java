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

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardFaults;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class TestFixtureBlockEntity extends SmartBlockEntity implements FabMachine, IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    public static final double RATED_VOLTS = 120;
    /** The instrument's draw while a card is clamped. */
    public static final double RATED_WATTS = 60;
    /** Below this fraction of its rating the instrument can't make a reading. */
    public static final double MIN_FRACTION = 0.8;
    public static final int TEST_TICKS = 60;

    static ResistorDevice newInstrument(long id) {
        return new ResistorDevice(id, Heater.OFF);
    }

    private final BoardSlots slots = new BoardSlots(TestFixtureBlockEntity::untested, s -> false, this::changed);
    private float progress;
    private float voltage;

    public TestFixtureBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    static boolean untested(ItemStack s) {
        return s.is(VoltaicItems.ASSEMBLED_CARD.get()) && CircuitCardItem.design(s) != null
            && s.get(VoltaicDataComponents.TEST_REPORT.get()) == null;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public BoardSlots slots() {
        return slots;
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            sendData();
        }
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Override
    public float progress() {
        return progress;
    }

    @Override
    public boolean working() {
        return slots.hasInput();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide
            || !(GridBlockEntityHelper.device(this) instanceof ResistorDevice instrument)) {
            return;
        }
        voltage = (float) instrument.voltage();
        boolean on = working();
        double r = on ? RATED_VOLTS * RATED_VOLTS / RATED_WATTS : Heater.OFF;
        if (instrument.resistance() != r) {
            instrument.setResistance(r);
        }
        if (on && voltage >= MIN_FRACTION * RATED_VOLTS) {
            progress += 1f / TEST_TICKS;
            if (progress >= 1) {
                finish();
            }
        } else if (!on) {
            progress = 0;
        }
        TestFixtureBlock.Result result = slots.board().isEmpty() || slots.hasInput() ? TestFixtureBlock.Result.NONE
            : passed(slots.board()) ? TestFixtureBlock.Result.PASS : TestFixtureBlock.Result.FAIL;
        BlockState state = getBlockState();
        if (state.getValue(TestFixtureBlock.RESULT) != result) {
            level.setBlock(worldPosition, state.setValue(TestFixtureBlock.RESULT, result), Block.UPDATE_ALL);
        }
        if (news.due()) {
            sendData();
        }
    }

    private static boolean passed(ItemStack card) {
        TestReport r = card.get(VoltaicDataComponents.TEST_REPORT.get());
        return r == null || r.pass();
    }

    private void finish() {
        progress = 0;
        ItemStack card = slots.board();
        BoardDesign design = CircuitCardItem.design(card);
        TestReport report = TestReport.of(BoardFaults.compare(design, CircuitCardItem.asMade(card)));
        if (report.pass()) {
            slots.advance(VoltaicItems.CIRCUIT_CARD.get(), null);
        }
        slots.board().set(VoltaicDataComponents.TEST_REPORT.get(), report);
        changed();
        level.playSound(null, worldPosition, report.pass() ? SoundEvents.NOTE_BLOCK_BELL.value()
            : SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.6f, report.pass() ? 1.6f : 0.7f);
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Slots", slots.write(registries));
        tag.putFloat("Progress", progress);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        slots.read(registries, tag.getCompound("Slots"));
        progress = tag.getFloat("Progress");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.test_fixture")));
        FabTooltips.status(tooltip, slots, voltage < MIN_FRACTION * RATED_VOLTS ? "voltaic.fab.instrument_low" : null);
        TestReport r = slots.board().get(VoltaicDataComponents.TEST_REPORT.get());
        if (r != null) {
            tooltip.add(FabTooltips.line(r.pass()
                ? Component.translatable("voltaic.card.tooltip.passed").withStyle(ChatFormatting.GREEN)
                : Component.translatable("voltaic.card.tooltip.failed", r.opens(), r.shorts(), r.badJoints())
                    .withStyle(ChatFormatting.RED)));
        }
        return true;
    }

    @Override
    public float readoutVoltage() {
        return voltage;
    }
}
