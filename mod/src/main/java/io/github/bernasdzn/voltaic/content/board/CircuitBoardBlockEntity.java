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
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Holds the card a placed circuit board was laid from, keeps the grid device running the
 * card as it was made, and remembers where its hand controls stand.
 */
public class CircuitBoardBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    /** How long a push button stays down after a press, in ticks. */
    static final int BUTTON_TICKS = 10;
    /** One click turns a potentiometer this far. */
    static final double POT_STEP = 0.1;

    private ItemStack card = ItemStack.EMPTY;
    /** Control positions by part index of the card's design (see Board#setControl). */
    private double[] controls = new double[0];
    private int[] buttonTimers = new int[0];
    // readouts, synced to clients for goggles
    private float supplyVoltage;
    private float supplyPower;
    /** Each pin's voltage from the reference pin, by pin index of the design. */
    private float[] pinVoltage = new float[0];
    private float realtime = 1;
    private String problem = "";
    private int comparator;
    // client cache
    @Nullable
    private BoardDesign design;
    private boolean designRead;

    public CircuitBoardBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public ItemStack card() {
        return card;
    }

    /** The card's design as drawn (not as made), or null. */
    @Nullable
    public BoardDesign design() {
        if (!designRead) {
            design = card.isEmpty() ? null : CircuitCardItem.design(card);
            designRead = true;
        }
        return design;
    }

    public boolean burnt() {
        return !card.isEmpty() && CircuitCardItem.isBurnt(card);
    }

    /** Where control {@code index} (a part of the design) stands. */
    public double control(int index) {
        return index >= 0 && index < controls.length ? controls[index] : 0;
    }

    /** Lays {@code stack} (one card) in this board: right after the block is placed. */
    public void setCard(ItemStack stack) {
        card = stack;
        designRead = false;
        resetControls();
        syncDevice(true);
        setChanged();
        sendData();
    }

    private void resetControls() {
        BoardDesign d = design();
        int n = d == null ? 0 : d.parts().size();
        controls = new double[n];
        buttonTimers = new int[n];
        for (int i = 0; i < n; i++) {
            controls[i] = d.parts().get(i).kind() == BoardDesign.Kind.POT ? 0.5 : 0;
        }
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        syncDevice(false);
    }

    /**
     * Makes the grid device match the card (the grid keeps devices across restarts, so this
     * only replaces it when they differ), then hands it the controls.
     */
    private void syncDevice(boolean force) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        LevelGrid grid = LevelGrid.get(serverLevel);
        grid.ensureDevice(worldPosition, getBlockState()); // a board just laid down hasn't initialised yet
        BoardDesign made = card.isEmpty() ? null : CircuitCardItem.asMade(card);
        String want = made == null ? new BoardDesign().encode() : made.encode();
        boolean burnt = burnt();
        if (force || !(grid.device(worldPosition) instanceof BoardDevice d)
            || !d.design().encode().equals(want) || d.burnt() != burnt) {
            grid.replaceDevice(new BoardDevice(worldPosition.asLong(), made == null ? new BoardDesign() : made, burnt));
        }
        for (int i = 0; i < controls.length; i++) {
            pushControl(i);
        }
    }

    /** Sends control {@code index} to the device, matched by place (the card as made may differ in parts). */
    private void pushControl(int index) {
        BoardDesign d = design();
        if (d == null || index >= d.parts().size() || !(GridBlockEntityHelper.device(this) instanceof BoardDevice device)) {
            return;
        }
        BoardDesign.Part p = d.parts().get(index);
        if (!p.kind().isControl()) {
            return;
        }
        int made = device.board().partIndexAt(p.kind(), p.x(), p.y());
        if (made >= 0) {
            device.setControl(made, controls[index]);
        }
    }

    // ---- hands ---------------------------------------------------------------------------

    /** The hand control under {@code hit} (world coordinates), or -1. */
    public int controlAt(Vec3 hit) {
        BoardDesign d = design();
        if (d == null) {
            return -1;
        }
        Vec3 local = hit.subtract(Vec3.atLowerCornerOf(worldPosition));
        BlockState state = getBlockState();
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < d.parts().size(); i++) {
            BoardDesign.Part p = d.parts().get(i);
            if (!p.kind().isControl()) {
                continue;
            }
            double[] c = controlCentre(p);
            double r = p.kind() == BoardDesign.Kind.POT ? 1.3 : 1.0;
            AABB box = Placement.SURFACE_FLAT.box(state, c[0] - r, 0, c[1] - r, c[0] + r, 4, c[1] + r).bounds();
            if (box.inflate(0.01).contains(local)) {
                double dist = box.getCenter().distanceToSqr(local);
                if (dist < bestD) {
                    bestD = dist;
                    best = i;
                }
            }
        }
        return best;
    }

    /** Model pixel x, z of a hand control's knob or lever. */
    public static double[] controlCentre(BoardDesign.Part p) {
        int[][] t = p.terminals();
        double gx = p.kind() == BoardDesign.Kind.POT ? t[1][0] : (t[0][0] + t[1][0]) / 2.0;
        double gy = p.kind() == BoardDesign.Kind.POT ? t[1][1] : (t[0][1] + t[1][1]) / 2.0;
        return new double[] {BoardLayout.x(gx), BoardLayout.z(gy)};
    }

    InteractionResult use(Player player, Vec3 hit) {
        int index = controlAt(hit);
        if (index < 0) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BoardDesign.Kind kind = design().parts().get(index).kind();
        switch (kind) {
            case SWITCH -> {
                controls[index] = controls[index] >= 0.5 ? 0 : 1;
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f,
                    controls[index] > 0 ? 1.9f : 1.6f);
            }
            case BUTTON -> {
                controls[index] = 1;
                buttonTimers[index] = BUTTON_TICKS;
                level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4f, 1.8f);
            }
            case POT -> {
                double step = player.isShiftKeyDown() ? -POT_STEP : POT_STEP;
                controls[index] = Math.round(Math.max(0, Math.min(1, controls[index] + step)) * 100) / 100.0;
                level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.15f,
                    1.2f + (float) controls[index] * 0.6f);
                player.displayClientMessage(Component.translatable("voltaic.board.pot_position",
                    Math.round(controls[index] * 100)), true);
            }
            default -> {
                return InteractionResult.PASS;
            }
        }
        pushControl(index);
        setChanged();
        sendData();
        return InteractionResult.SUCCESS;
    }

    // ---- ticking -------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (int i = 0; i < buttonTimers.length; i++) {
            if (buttonTimers[i] > 0 && --buttonTimers[i] == 0) {
                controls[i] = 0;
                pushControl(i);
                level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.3f, 1.6f);
                setChanged();
                sendData();
            }
        }
        if (!(GridBlockEntityHelper.device(this) instanceof BoardDevice device)) {
            return;
        }
        if (device.burnt() && !card.isEmpty() && !CircuitCardItem.isBurnt(card)) {
            card.set(VoltaicDataComponents.BURNT.get(), true);
            Vec3 c = Placement.SURFACE_FLAT.pixel(getBlockState(), 8, 2, 9).add(Vec3.atLowerCornerOf(worldPosition));
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 12, 0.2, 0.05, 0.2, 0.02);
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 16, 0.2, 0.05, 0.2, 0.4);
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1.2f);
            setChanged();
            sendData();
        }
        supplyVoltage = (float) device.supplyVoltage();
        supplyPower = (float) device.supplyPower();
        int pins = device.design().pins().size();
        if (pinVoltage.length != pins) {
            pinVoltage = new float[pins];
        }
        for (int i = 0; i < pins; i++) {
            pinVoltage[i] = (float) device.pinVoltage(i);
        }
        problem = device.board().problems().isEmpty() ? ""
            : device.board().problems().get(0).name().toLowerCase(Locale.ROOT);
        if (level.getGameTime() % 10 == 0) {
            LockstepSimulator.Board entry = LevelGrid.get(serverLevel).boardEntry(device);
            realtime = entry == null ? 1 : (float) entry.realtimeFactor();
            sendData();
        }
        double rated = device.design().supplyVoltage();
        int out = firstPin(device.design(), BoardDesign.PinKind.OUT);
        int newComparator = device.running() && rated > 0 && out >= 0
            ? (int) Math.round(Math.max(0, Math.min(1, pinVoltage[out] / rated)) * 15) : 0;
        if (newComparator != comparator) {
            comparator = newComparator;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    private static int firstPin(BoardDesign d, BoardDesign.PinKind kind) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == kind) {
                return i;
            }
        }
        return -1;
    }

    int comparatorLevel() {
        return comparator;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    // ---- saving --------------------------------------------------------------------------

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (!card.isEmpty()) {
            tag.put("Card", card.save(registries));
        }
        int[] c = new int[controls.length];
        for (int i = 0; i < c.length; i++) {
            c[i] = (int) Math.round(controls[i] * 1000);
        }
        tag.putIntArray("Controls", c);
        if (clientPacket) {
            tag.putFloat("SupplyV", supplyVoltage);
            tag.putFloat("SupplyW", supplyPower);
            ListTag pins = new ListTag();
            for (float v : pinVoltage) {
                pins.add(FloatTag.valueOf(v));
            }
            tag.put("PinVolts", pins);
            tag.putFloat("Realtime", realtime);
            tag.putString("Problem", problem);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        ItemStack before = card;
        card = tag.contains("Card") ? ItemStack.parseOptional(registries, tag.getCompound("Card")) : ItemStack.EMPTY;
        if (!ItemStack.isSameItemSameComponents(before, card)) {
            designRead = false;
        }
        resetControls();
        int[] c = tag.getIntArray("Controls");
        BoardDesign d = design();
        for (int i = 0; i < Math.min(c.length, controls.length); i++) {
            // a button is only down while its timer runs, and timers aren't saved
            boolean button = d.parts().get(i).kind() == BoardDesign.Kind.BUTTON && !clientPacket;
            controls[i] = button ? 0 : c[i] / 1000.0;
        }
        if (clientPacket) {
            supplyVoltage = tag.getFloat("SupplyV");
            supplyPower = tag.getFloat("SupplyW");
            ListTag pins = tag.getList("PinVolts", Tag.TAG_FLOAT);
            pinVoltage = new float[pins.size()];
            for (int i = 0; i < pinVoltage.length; i++) {
                pinVoltage[i] = pins.getFloat(i);
            }
            realtime = tag.getFloat("Realtime");
            problem = tag.getString("Problem");
        }
    }

    // ---- goggles -------------------------------------------------------------------------

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        if (card.isEmpty()) {
            return true;
        }
        tooltip.add(line(card.getHoverName().copy().withStyle(ChatFormatting.WHITE)));
        BoardDesign d = design();
        if (burnt()) {
            tooltip.add(line(Component.translatable("voltaic.card.tooltip.burnt").withStyle(ChatFormatting.RED)));
            return true;
        }
        if (!problem.isEmpty()) {
            tooltip.add(line(Component.translatable("voltaic.board.problem." + problem).withStyle(ChatFormatting.RED)));
            return true;
        }
        double rated = d == null ? 0 : d.supplyVoltage();
        tooltip.add(line(Component.translatable("voltaic.goggles.card_supply", Units.si(supplyVoltage, "V"),
            Units.si(rated, "V"), Units.si(supplyPower, "W"))
            .withStyle(supplyVoltage < rated * 0.8 ? ChatFormatting.RED : ChatFormatting.AQUA)));
        if (d != null) {
            for (int i = 0; i < Math.min(d.pins().size(), pinVoltage.length); i++) {
                BoardDesign.Pin pin = d.pins().get(i);
                if (pin.kind() == BoardDesign.PinKind.IN || pin.kind() == BoardDesign.PinKind.OUT) {
                    tooltip.add(line(Component.translatable("voltaic.goggles.board_pin", pin.label(),
                        Units.si(pinVoltage[i], "V"))
                        .withStyle(pin.kind() == BoardDesign.PinKind.IN ? ChatFormatting.GRAY : ChatFormatting.GOLD)));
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
