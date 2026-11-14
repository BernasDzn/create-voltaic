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
package io.github.bernasdzn.voltaic.content.board;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Retired: cards are now laid in the world as {@link CircuitBoardBlock}s. A frame left in an
 * old save turns into a board the first time it loads, keeping its card, facing and wires
 * (power on VCC and GND, each signal pin on its post, return wires on GND). An empty frame
 * comes apart into what it was made of.
 */
public class CardFrameBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private ItemStack card = ItemStack.EMPTY;
    /** Set while the frame turns into a board, so its wires stay on the grid. */
    private boolean converting;
    // readouts, synced to clients for goggles
    private float supplyVoltage;
    private float supplyPower;
    private final float[] pinVoltage = new float[BoardDevice.PORTS];
    private float realtime = 1;
    private String problem = "";
    private int comparator;

    public CardFrameBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        if (level instanceof ServerLevel && convertToBoard()) {
            return;
        }
        GridBlockEntityHelper.ensureDevice(this);
        syncDevice(false);
        if (level != null && !level.isClientSide) {
            updateState();
        }
    }

    /**
     * Makes the grid device match the card: the grid keeps devices across restarts, so
     * this only replaces it when they differ (a card swapped while the chunk was away).
     */
    private void syncDevice(boolean force) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        LevelGrid grid = LevelGrid.get(serverLevel);
        // the circuit as the card was made, faults and all
        BoardDesign design = card.isEmpty() ? null : CircuitCardItem.asMade(card);
        String want = design == null ? new BoardDesign().encode() : design.encode();
        boolean burnt = !card.isEmpty() && CircuitCardItem.isBurnt(card);
        if (!force && grid.device(worldPosition) instanceof BoardDevice d
            && d.design().encode().equals(want) && d.burnt() == burnt) {
            return;
        }
        grid.replaceDevice(new BoardDevice(worldPosition.asLong(), design == null ? new BoardDesign() : design, burnt));
    }

    /** Turns this frame into a placed board (or its parts, if empty). */
    private boolean convertToBoard() {
        BlockState frame = getBlockState();
        if (!frame.hasProperty(CardFrameBlock.FACING)) {
            return false;
        }
        BlockPos pos = worldPosition;
        ItemStack held = card;
        card = ItemStack.EMPTY;
        if (held.isEmpty()) {
            level.removeBlock(pos, false); // drops the wires' spools as usual
            for (ItemStack part : List.of(new ItemStack(com.simibubi.create.AllItems.BRASS_NUGGET.get(), 2),
                new ItemStack(net.minecraft.world.item.Items.COPPER_INGOT),
                new ItemStack(com.simibubi.create.AllItems.IRON_SHEET.get(), 3))) {
                Block.popResource(level, pos, part);
            }
            return true;
        }
        converting = true;
        BlockState board = io.github.bernasdzn.voltaic.VoltaicBlocks.CIRCUIT_BOARD.get().defaultBlockState()
            .setValue(CircuitBoardBlock.FACING, frame.getValue(CardFrameBlock.FACING))
            .setValue(CircuitBoardBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
        level.setBlock(pos, board, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be) {
            be.setCard(held);
        }
        return true;
    }

    void insertCard(ItemStack stack) {
        card = stack;
        syncDevice(true);
        updateState();
        level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5f, 1.8f);
        setChanged();
        sendData();
    }

    /** The card in the frame (empty if none); don't modify it. */
    public ItemStack card() {
        return card;
    }

    /** The card, for drops when the frame is broken. */
    ItemStack dropCard() {
        ItemStack out = card;
        card = ItemStack.EMPTY;
        return out;
    }

    /** Pulls the card out (empty if there is none). */
    ItemStack takeCard() {
        ItemStack out = card;
        card = ItemStack.EMPTY;
        if (!out.isEmpty() && level != null && !level.isClientSide) {
            syncDevice(true);
            updateState();
            level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.5f, 1.8f);
            setChanged();
            sendData();
        }
        return out;
    }

    private void updateState() {
        BlockState state = getBlockState();
        CardFrameBlock.Card want = card.isEmpty() ? CardFrameBlock.Card.NONE
            : CircuitCardItem.isBurnt(card) ? CardFrameBlock.Card.BURNT : CardFrameBlock.Card.OK;
        if (state.hasProperty(CardFrameBlock.CARD) && state.getValue(CardFrameBlock.CARD) != want) {
            level.setBlock(worldPosition, state.setValue(CardFrameBlock.CARD, want), Block.UPDATE_ALL);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)
            || !(GridBlockEntityHelper.device(this) instanceof BoardDevice device)) {
            return;
        }
        if (device.burnt() && !card.isEmpty() && !CircuitCardItem.isBurnt(card)) {
            card.set(VoltaicDataComponents.BURNT.get(), true);
            updateState();
            Vec3 c = Vec3.atCenterOf(worldPosition).add(0, 0.4, 0);
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 12, 0.15, 0.1, 0.15, 0.02);
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 16, 0.15, 0.1, 0.15, 0.4);
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1.2f);
            setChanged();
        }
        supplyVoltage = (float) device.supplyVoltage();
        supplyPower = (float) device.supplyPower();
        for (int k = 0; k < BoardDevice.PORTS; k++) {
            pinVoltage[k] = (float) device.portVoltage(k);
        }
        problem = device.board().problems().isEmpty() ? ""
            : device.board().problems().get(0).name().toLowerCase(Locale.ROOT);
        if (level.getGameTime() % 10 == 0) {
            LockstepSimulator.Board entry = LevelGrid.get(serverLevel).boardEntry(device);
            realtime = entry == null ? 1 : (float) entry.realtimeFactor();
            sendData();
        }
        double rated = device.design().supplyVoltage();
        int newComparator = device.running() && rated > 0
            ? (int) Math.round(Math.max(0, Math.min(1, pinVoltage[1] / rated)) * 15) : 0;
        if (newComparator != comparator) {
            comparator = newComparator;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    int comparatorLevel() {
        return comparator;
    }

    @Override
    public void remove() {
        super.remove();
        if (!converting) {
            GridBlockEntityHelper.removeDevice(this);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!card.isEmpty()) {
            tag.put("Card", card.save(registries));
        }
        if (clientPacket) {
            tag.putFloat("SupplyV", supplyVoltage);
            tag.putFloat("SupplyW", supplyPower);
            for (int k = 1; k < BoardDevice.PORTS; k++) {
                tag.putFloat("Pin" + k, pinVoltage[k]);
            }
            tag.putFloat("Realtime", realtime);
            tag.putString("Problem", problem);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        card = tag.contains("Card") ? ItemStack.parseOptional(registries, tag.getCompound("Card")) : ItemStack.EMPTY;
        if (clientPacket) {
            supplyVoltage = tag.getFloat("SupplyV");
            supplyPower = tag.getFloat("SupplyW");
            for (int k = 1; k < BoardDevice.PORTS; k++) {
                pinVoltage[k] = tag.getFloat("Pin" + k);
            }
            realtime = tag.getFloat("Realtime");
            problem = tag.getString("Problem");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        if (card.isEmpty()) {
            tooltip.add(line(Component.translatable("voltaic.goggles.card_none").withStyle(ChatFormatting.GRAY)));
            return true;
        }
        tooltip.add(line(card.getHoverName().copy().withStyle(ChatFormatting.WHITE)));
        BoardDesign design = CircuitCardItem.design(card);
        if (CircuitCardItem.isBurnt(card)) {
            tooltip.add(line(Component.translatable("voltaic.card.tooltip.burnt").withStyle(ChatFormatting.RED)));
            return true;
        }
        if (!problem.isEmpty()) {
            tooltip.add(line(Component.translatable("voltaic.board.problem." + problem).withStyle(ChatFormatting.RED)));
            return true;
        }
        double rated = design == null ? 0 : design.supplyVoltage();
        tooltip.add(line(Component.translatable("voltaic.goggles.card_supply", Units.si(supplyVoltage, "V"),
            Units.si(rated, "V"), Units.si(supplyPower, "W"))
            .withStyle(supplyVoltage < rated * 0.8 ? ChatFormatting.RED : ChatFormatting.AQUA)));
        if (design != null) {
            for (int k = 1; k < BoardDevice.PORTS; k++) {
                BoardDesign.PinKind kind = design.portKind(k);
                if (kind != null) {
                    tooltip.add(line(Component.translatable(kind == BoardDesign.PinKind.IN
                        ? "voltaic.goggles.card_in" : "voltaic.goggles.card_out", k, Units.si(pinVoltage[k], "V"))
                        .withStyle(kind == BoardDesign.PinKind.IN ? ChatFormatting.GRAY : ChatFormatting.GOLD)));
                }
            }
        }
        if (realtime < 0.95) {
            tooltip.add(line(Component.translatable("voltaic.goggles.card_slow",
                String.format(Locale.ROOT, "%.0f", realtime * 100)).withStyle(ChatFormatting.YELLOW)));
        }
        return true;
    }

    private static Component line(Component c) {
        return Component.literal("     ").append(c);
    }
}
