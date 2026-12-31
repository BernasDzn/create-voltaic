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
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.network.BoardIndicatorsPayload;
import io.github.bernasdzn.voltaic.network.BoardReadingsPayload;
import io.github.bernasdzn.voltaic.sound.Microphone;
import io.github.bernasdzn.voltaic.sound.Microphones;
import io.github.bernasdzn.voltaic.sound.SoundStreams;
import io.github.bernasdzn.voltaic.grid.Buses;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardBus;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.BitSet;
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
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Holds the card a placed circuit board was laid from, keeps the grid device running the
 * card as it was made, and remembers where its hand controls stand.
 */
public class CircuitBoardBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Microphone {
    /** How long a push button stays down after a press, in ticks. */
    static final int BUTTON_TICKS = 10;
    /** The same for a key cap on a covered board: short enough to type on, long enough to hold down (use repeats every 4 ticks). */
    static final int KEY_CAP_TICKS = 5;
    /** Positions of a potentiometer's knob: a hundredth of its track apart. */
    private static final int POT_STEPS = 100;
    /** Positions of a tuning knob: 0.1 % (a few hundred hertz at broadcast frequencies, fine enough to set a beat note). */
    private static final int TUNING_STEPS = 1000;
    /** Ticks between two looks of the other players at a knob that is being turned. */
    private static final int KNOB_NEWS_TICKS = 4;
    /** Whether a knob has turned since the players were last sent the board. */
    private boolean knobTurned;

    /** Ticks a telegraph key stays down after the last press: just longer than use repeats while held. */
    static final int KEY_TICKS = 5;

    private ItemStack card = ItemStack.EMPTY;
    /** Control positions by part index of the card's design (see Board#setControl). */
    private double[] controls = new double[0];
    private int[] buttonTimers = new int[0];
    /** How often the board had met the grid when its keys were last looked at. */
    private long ranTo = -1;
    // readouts, synced to clients for goggles
    private float supplyVoltage;
    private float supplyPower;
    /** Temperature of the board's hottest copper, °C, synced for the goggles. */
    private float hottestCopper = (float) io.github.bernasdzn.voltaic.solver.board.Copper.AMBIENT;
    /** Each pin's voltage from the reference pin, by pin index of the design. */
    private float[] pinVoltage = new float[0];
    private float realtime = 1;
    private String problem = "";
    private int comparator;
    /** Parts of the design that have failed (burnt, blown, melted), by part index; saved and synced. */
    private boolean[] failed = new boolean[0];
    /** What parts remember besides failing (a display's digit), by part index; saved. */
    private double[] memory = new double[0];
    /** What the parts show, two values a part in thousandths (see Board#takeIndicators); synced by packet. */
    private short[] indicators = new short[0];
    /** Those the players last heard of, and which of them had failed; and the readings. */
    private short[] indicatorsSent = new short[0];
    private boolean[] failedSent = new boolean[0];
    @Nullable
    private BoardReadingsPayload readingsSent;
    private int readingsLooks;
    /** Where each part of the design is on the board as made, -1 for a bad joint; for this board. */
    private int[] madeAt = new int[0];
    @Nullable
    private BoardDesign madeOf;
    @Nullable
    private Board madeFor;
    private boolean redstone;
    /** The device's exchange count when saved state was last pushed into it: before that, its own state is stale. */
    private long restoredAt = Long.MAX_VALUE;
    /** How the board stands to the bus at its back, how many boards there are on that, and the pins that are plugged into it: these have no post. Synced. */
    private Buses.Place onBus = Buses.Place.ALONE;
    private int boardsOnBus;
    private BitSet plugged = new BitSet();
    // client cache
    @Nullable
    private BoardDesign design;
    private boolean designRead;
    /** The most pins the goggles list with a line each. */
    private static final int MOST_PIN_LINES = 14;

    /** What the world's mesh shows on the board, a client's BoardLook, or null. */
    @Nullable
    private Object look;

    public CircuitBoardBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public ItemStack card() {
        return card;
    }

    /** The grid device that runs this board, or null. */
    @Nullable
    public BoardDevice device() {
        return GridBlockEntityHelper.device(this) instanceof BoardDevice d ? d : null;
    }

    @Override
    public void hearSound(float[] pascals) {
        if (device() != null) {
            device().hearSound(pascals);
        }
    }

    @Override
    public void hearSound(double pascals, double hertz) {
        if (device() != null) {
            device().hearSound(pascals, hertz);
        }
    }

    /** What the sensors on the board last read of the world, for the goggles. */
    private io.github.bernasdzn.voltaic.solver.board.Surroundings around =
        io.github.bernasdzn.voltaic.solver.board.Surroundings.DEFAULT;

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

    /** Keys of the card's copper that has melted open (see {@link CircuitCardItem#copperKey}). */
    public java.util.List<String> meltedCopper() {
        return card.isEmpty() ? java.util.List.of() : CircuitCardItem.meltedCopper(card);
    }

    /** Where control {@code index} (a part of the design) stands. */
    public double control(int index) {
        return index >= 0 && index < controls.length ? controls[index] : 0;
    }

    /** Whether part {@code index} of the design has failed. */
    public boolean partFailed(int index) {
        return index >= 0 && index < failed.length && failed[index];
    }

    /** Indicator {@code channel} (0 or 1) of part {@code index}: see Board#takeIndicators. */
    public float indicator(int index, int channel) {
        int k = 2 * index + channel;
        return k >= 0 && k < indicators.length ? indicators[k] / 1000f : 0;
    }

    /** What an RGB LED or a display shows: its LEDs' brightness, packed (see {@link BoardDesign.Kind#showsPacked}). */
    public int packedIndicator(int index) {
        return 2 * index + 1 < indicators.length ? indicators[2 * index] & 0x7FFF | indicators[2 * index + 1] << 15 : 0;
    }

    /** Client: what the world's mesh shows on the board. */
    @Nullable
    public Object look() {
        return look;
    }

    /** Client: has the mesh show it as {@code look} (a BoardLook) when it is next made, or bare when null. */
    public void look(@Nullable Object look) {
        this.look = look;
        requestModelDataUpdate();
    }

    @Override
    public net.neoforged.neoforge.client.model.data.ModelData getModelData() {
        return look instanceof io.github.bernasdzn.voltaic.client.render.board.BoardLook l
            ? net.neoforged.neoforge.client.model.data.ModelData.of(io.github.bernasdzn.voltaic.client.render.board.BoardModel.LOOK, l)
            : net.neoforged.neoforge.client.model.data.ModelData.EMPTY;
    }

    /** Client: what the parts show now, from the server. */
    public void receive(BoardIndicatorsPayload news) {
        for (int i = 0; i < news.parts().length; i++) {
            int part = news.parts()[i];
            if (part < failed.length && 2 * part + 1 < indicators.length) {
                indicators[2 * part] = news.values()[2 * i];
                indicators[2 * part + 1] = news.values()[2 * i + 1];
                failed[part] = news.failed()[i];
            }
        }
    }

    /** Client: what goggles read off the board now, from the server. */
    public void receive(BoardReadingsPayload news) {
        supplyVoltage = news.supplyVolts();
        supplyPower = news.supplyWatts();
        hottestCopper = news.copper();
        around = new io.github.bernasdzn.voltaic.solver.board.Surroundings(news.air(), news.lux(), news.iron());
        realtime = news.realtime();
        problem = news.problem();
        pinVoltage = news.pinVolts();
    }

    /** Lays {@code stack} (one card) in this board: right after the block is placed. */
    public void setCard(ItemStack stack) {
        card = stack;
        designRead = false;
        failed = new boolean[0];
        memory = new double[0];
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
        if (failed.length != n) {
            failed = new boolean[n];
            memory = new double[n];
        }
        if (indicators.length != 2 * n) {
            indicators = new short[2 * n];
        }
        for (int i = 0; i < n; i++) {
            controls[i] = d.parts().get(i).kind().isContinuousControl() ? 0.5 : 0;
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
            // a card with a different number of pins changes the board's terminals; wires on
            // posts it no longer has come off as items
            GridBlockEntityHelper.dropCables(this,
                grid.replaceDevice(new BoardDevice(worldPosition.asLong(), made == null ? new BoardDesign() : made, burnt)));
        }
        for (int i = 0; i < controls.length; i++) {
            pushControl(i);
        }
        pushPartStates();
        if (GridBlockEntityHelper.device(this) instanceof BoardDevice device) {
            redstone = level.hasNeighborSignal(worldPosition);
            device.setRedstone(redstone);
            senseWorld(serverLevel, device);
        }
    }

    /** Reads the world for the sensors on the board (only what its parts use) and hands it to the device. */
    private void senseWorld(ServerLevel serverLevel, BoardDevice device) {
        BoardDesign d = device.design();
        boolean sensors = d.hasSensors();
        Microphones.register(this, d.hasMicrophone() && !device.burnt());
        if (!sensors) {
            return;
        }
        around = BoardSurroundings.of(serverLevel, worldPosition, d.has(BoardDesign.Kind::sensesTemperature),
            d.has(BoardDesign.Kind::sensesLight),
            d.partCount(BoardDesign.Kind.SEARCH_COIL) > 0);
        device.setSurroundings(around);
    }

    /** The board has another device than before: it went on a bus, or off it. */
    public void deviceReplaced() {
        syncDevice(false);
        lookAtBus();
    }

    /** Whether pin {@code index} is plugged into a bus: it has no post then. */
    public boolean pinPlugged(int index) {
        return plugged.get(index);
    }

    private void lookAtBus() {
        if (!(level instanceof ServerLevel serverLevel) || !(GridBlockEntityHelper.device(this) instanceof BoardDevice device)) {
            return;
        }
        Buses buses = LevelGrid.get(serverLevel).buses();
        Buses.Place place = buses.place(worldPosition);
        Buses.Bus bus = buses.at(worldPosition);
        int boards = bus == null ? 0 : bus.boards();
        BitSet pins = new BitSet();
        for (int i = 0; i < device.design().pins().size(); i++) {
            pins.set(i, device.board().pinPlugged(i));
        }
        if (place != onBus || boards != boardsOnBus || !pins.equals(plugged)) {
            onBus = place;
            boardsOnBus = boards;
            plugged = pins;
            sendData();
        }
    }

    /** Hands the device what the parts remember: failures and digits, matched by place. */
    private void pushPartStates() {
        BoardDesign d = design();
        if (d == null || !(GridBlockEntityHelper.device(this) instanceof BoardDevice device)) {
            return;
        }
        for (int i = 0; i < Math.min(d.parts().size(), failed.length); i++) {
            int made = madeIndex(device, i);
            if (made >= 0 && device.board().partHasState(made)) {
                device.restorePart(made, failed[i], memory[i]);
            }
        }
        restoredAt = device.exchangeCount();
    }

    /** Index in the board as made of part {@code index} of the design, or -1 if it isn't there (a bad joint). */
    private int madeIndex(BoardDevice device, int index) {
        BoardDesign d = design();
        Board board = device.board();
        if (madeFor != board || madeOf != d) {
            madeAt = new int[d.parts().size()];
            for (int i = 0; i < madeAt.length; i++) {
                BoardDesign.Part p = d.parts().get(i);
                madeAt[i] = board.partIndexAt(p.kind(), p.x(), p.y());
            }
            madeFor = board;
            madeOf = d;
        }
        return madeAt[index];
    }

    /**
     * Sets hand control {@code index} (a knob's 0..1, a switch's 0 or 1) as a hand would,
     * and keeps it with the board's data, so a schematic copies the setting.
     */
    public void setControl(int index, double value) {
        if (index < 0 || index >= controls.length) {
            return;
        }
        controls[index] = Math.max(0, Math.min(1, value));
        pushControl(index);
        setChanged();
    }

    /** Sends control {@code index} to the device, matched by place (the card as made may differ in parts). */
    private void pushControl(int index) {
        BoardDesign d = design();
        if (d == null || index >= d.parts().size() || !(GridBlockEntityHelper.device(this) instanceof BoardDevice device)) {
            return;
        }
        if (!d.parts().get(index).kind().isControl()) {
            return;
        }
        int made = madeIndex(device, index);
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
        if (CircuitBoardBlock.isCovered(state)) {
            Vec3 on = Placement.SURFACE_FLAT.toModel(state, local);
            return PanelLayout.of(d).controlAt(on.x * 16, on.z * 16);
        }
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < d.parts().size(); i++) {
            BoardDesign.Part p = d.parts().get(i);
            if (!p.kind().isControl()) {
                continue;
            }
            double[] c = controlCentre(p);
            double r = p.kind().isContinuousControl() ? 1.3 : 1.0;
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
        if (p.kind() == BoardDesign.Kind.COUPLER) {
            return new double[] {BoardLayout.x((t[0][0] + t[3][0]) / 2.0), BoardLayout.z((t[0][1] + t[3][1]) / 2.0)};
        }
        // three leads in a line: the middle one; two: between them
        double gx = t.length == 3 ? t[1][0] : (t[0][0] + t[1][0]) / 2.0;
        double gy = t.length == 3 ? t[1][1] : (t[0][1] + t[1][1]) / 2.0;
        return new double[] {BoardLayout.x(gx), BoardLayout.z(gy)};
    }

    /** The part (any but traces and labels) whose body is nearest {@code hit} (world coordinates), or -1. */
    public int partAt(Vec3 hit) {
        BoardDesign d = design();
        if (d == null || CircuitBoardBlock.isCovered(getBlockState())) {
            return -1;
        }
        Vec3 local = hit.subtract(Vec3.atLowerCornerOf(worldPosition));
        BlockState state = getBlockState();
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < d.parts().size(); i++) {
            BoardDesign.Part p = d.parts().get(i);
            if (VoltaicItems.component(p.kind()) == null) {
                continue;
            }
            double[] c = BoardLayout.bodyCentre(p);
            AABB box = Placement.SURFACE_FLAT.box(state, c[0] - 1.2, 0, c[1] - 1.2, c[0] + 1.2, 5, c[1] + 1.2).bounds();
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

    /**
     * Swaps a failed part (a blown fuse, a burnt-out LED) for a new one from {@code stack},
     * if {@code hit} is on one and {@code stack} is that part. The board restarts with it.
     */
    public boolean replacePart(Player player, ItemStack stack, Vec3 hit) {
        int index = partAt(hit);
        if (index < 0 || !partFailed(index)
            || !new CustomChipItem.Need(design().parts().get(index), 1).isMetBy(stack)) {
            return false;
        }
        if (level.isClientSide) {
            return true;
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        failed[index] = false;
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.5f, 1.4f);
        syncDevice(true);
        setChanged();
        sendIndicators();
        return true;
    }

    /** Whether anything on it is broken: the board burnt out, copper melted, or a part failed. */
    public boolean broken() {
        if (burnt() || !CircuitCardItem.meltedCopper(card).isEmpty()) {
            return true;
        }
        for (boolean f : failed) {
            if (f) {
                return true;
            }
        }
        return false;
    }

    /** Breaks part {@code index} of the design as it breaks in life: open or shorted, for a hand to replace. Whether it can break. */
    public boolean failPart(int index) {
        BoardDesign d = design();
        if (d == null || index < 0 || index >= failed.length || !(GridBlockEntityHelper.device(this) instanceof BoardDevice device)) {
            return false;
        }
        int made = madeIndex(device, index);
        if (made < 0 || !device.board().partHasState(made)) {
            return false;
        }
        failed[index] = true;
        pushPartStates();
        setChanged();
        sendIndicators();
        return true;
    }

    /** Creative: puts a burnt board and its failed parts back as they were made. */
    private InteractionResult repair(Player player) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        card.remove(VoltaicDataComponents.BURNT.get());
        card.remove(VoltaicDataComponents.MELTED_COPPER.get());
        java.util.Arrays.fill(failed, false);
        syncDevice(true);
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 1.2f);
        if (level instanceof ServerLevel serverLevel) {
            Vec3 c = Placement.SURFACE_FLAT.pixel(getBlockState(), 8, 2, 9).add(Vec3.atLowerCornerOf(worldPosition));
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.x, c.y, c.z, 10, 0.25, 0.05, 0.25, 0);
        }
        player.displayClientMessage(Component.translatable("voltaic.board.repaired"), true);
        setChanged();
        sendData();
        sendIndicators();
        return InteractionResult.SUCCESS;
    }

    InteractionResult use(Player player, Vec3 hit) {
        // creative: a click on a burnt board, or one with failed parts, mends it
        if (player.getAbilities().instabuild && !card.isEmpty() && broken()) {
            return repair(player);
        }
        int index = controlAt(hit);
        if (index < 0) {
            // a click on a microcontroller, or anywhere else on a board that has one, opens its program
            int chip = chipToProgram(player, hit);
            if (chip >= 0) {
                if (level.isClientSide && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    io.github.bernasdzn.voltaic.client.board.ChipProgramScreen.open(worldPosition, chip);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            // creative: a click anywhere else on a board with a PROM opens its program to edit
            if (player.getAbilities().instabuild && !romParts().isEmpty() && !CircuitBoardBlock.isCovered(getBlockState())) {
                if (level.isClientSide && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    int at = partAt(hit);
                    io.github.bernasdzn.voltaic.client.board.RomEditorScreen.open(worldPosition,
                        at >= 0 && design().parts().get(at).kind() == BoardDesign.Kind.PROM ? at : -1);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BoardDesign.Kind kind = design().parts().get(index).kind();
        switch (kind) {
            case SWITCH, SLIDE_SWITCH -> {
                controls[index] = controls[index] >= 0.5 ? 0 : 1;
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f,
                    controls[index] > 0 ? 1.9f : 1.6f);
            }
            case BUTTON -> {
                boolean held = buttonTimers[index] > 0; // (use repeats every few ticks while the hand keeps pressing)
                controls[index] = 1;
                buttonTimers[index] = CircuitBoardBlock.isCovered(getBlockState()) ? KEY_CAP_TICKS : BUTTON_TICKS;
                if (held) {
                    return InteractionResult.SUCCESS;
                }
                level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4f, 1.8f);
            }
            case KEY -> {
                // closed while the hand keeps pressing (use repeats every few ticks while held)
                boolean wasUp = buttonTimers[index] == 0;
                controls[index] = 1;
                buttonTimers[index] = KEY_TICKS;
                if (!wasUp) {
                    return InteractionResult.SUCCESS;
                }
                level.playSound(null, worldPosition, SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.35f, 2.0f);
            }
            case POT, VARCAP, COIL, COUPLER -> {
                return InteractionResult.SUCCESS; // turned by holding and dragging: see dial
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

    /** Knob {@code index} (a part of the design) for a hand to turn, or null if that is no knob. */
    @Nullable
    Dial dial(int index) {
        BoardDesign d = design();
        if (d == null || index < 0 || index >= Math.min(d.parts().size(), controls.length)
            || !d.parts().get(index).kind().isContinuousControl()) {
            return null;
        }
        BoardDesign.Part p = d.parts().get(index);
        int steps = knobSteps(p.kind());
        return new Dial(index, VoltaicItems.component(p.kind()).getDescription(), steps,
            (int) Math.round(controls[index] * steps),
            i -> Component.literal(knobText(p, (double) i / steps)), true, false);
    }

    private static int knobSteps(BoardDesign.Kind kind) {
        return kind == BoardDesign.Kind.POT ? POT_STEPS : TUNING_STEPS;
    }

    /** Where a knob stands and what that makes of the part. */
    public static String knobText(BoardDesign.Part p, double at) {
        double v = p.kind().clampValue(p.value());
        return switch (p.kind()) {
            case POT -> String.format(Locale.ROOT, "%.0f%%  %s", at * 100, Numbers.of(v * at, "\u03a9"));
            case COUPLER -> String.format(Locale.ROOT, "%.1f%%  k %.3f", at * 100, Board.coupling(at));
            default -> String.format(Locale.ROOT, "%.1f%%  %s", at * 100,
                Numbers.of(v * Board.tuned(at), p.kind().unit));
        };
    }

    /** Turns knob {@code index} to one of its positions. The board feels it at once, the players see it soon. */
    void turn(int index, int step) {
        Dial dial = dial(index);
        if (dial != null) {
            setControl(index, (double) step / dial.last());
            knobTurned = true;
        }
    }

    // ---- microcontrollers ----------------------------------------------------------------

    /** The microcontroller whose program a click at {@code hit} is to open, or -1. */
    private int chipToProgram(Player player, Vec3 hit) {
        BoardDesign d = design();
        if (d == null || !player.mayBuild() || CircuitBoardBlock.isCovered(getBlockState())) {
            return -1;
        }
        int at = partAt(hit), first = -1;
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == BoardDesign.Kind.MICROCONTROLLER && (i == at || first < 0)) {
                first = i;
            }
        }
        boolean rom = at >= 0 && d.parts().get(at).kind() == BoardDesign.Kind.PROM && player.getAbilities().instabuild;
        return rom ? -1 : first;
    }

    /** What microcontroller {@code index} (a part of the design) is about, or null if it is none. */
    @Nullable
    public Board.ChipState chipState(int index) {
        BoardDesign d = design();
        if (d == null || index < 0 || index >= d.parts().size() || !(GridBlockEntityHelper.device(this) instanceof BoardDevice device)) {
            return null;
        }
        int made = madeIndex(device, index);
        return made < 0 ? null : device.board().chipState(made);
    }

    /**
     * Burns a program into microcontroller {@code index} of the board, packed as its part carries it. The card keeps it, and the
     * board starts again with it. Returns whether that changed anything.
     */
    public boolean burnChip(int index, String program) {
        BoardDesign d = design();
        if (d == null || card.isEmpty() || level == null || level.isClientSide || index < 0 || index >= d.parts().size()
            || d.parts().get(index).kind() != BoardDesign.Kind.MICROCONTROLLER || d.parts().get(index).text().equals(program)) {
            return false;
        }
        BoardDesign next = d.copy();
        next.setPart(index, d.parts().get(index).withText(program));
        remake(next);
        return true;
    }

    /** Has the card hold {@code next}, and the board built from it: its wires, hand controls and parts stay as they are. */
    private void remake(BoardDesign next) {
        DesignItem.withDesign(card, next);
        designRead = false;
        syncDevice(false);
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f, 1.6f);
        setChanged();
        sendData();
        sendIndicators();
    }

    // ---- creative ROM programming --------------------------------------------------------

    /** Part indices (in the design) of the board's PROMs, in design order. */
    public List<Integer> romParts() {
        BoardDesign d = design();
        if (d == null) {
            return List.of();
        }
        List<Integer> out = new java.util.ArrayList<>();
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == BoardDesign.Kind.PROM) {
                out.add(i);
            }
        }
        return out;
    }

    /** A PROM's 16 words as its part text holds them: every byte, in upper-case hex. */
    public static String romText(int[] words) {
        StringBuilder sb = new StringBuilder(32);
        for (int w = 0; w < 16; w++) {
            sb.append(String.format(Locale.ROOT, "%02X", w < words.length ? words[w] & 0xFF : 0));
        }
        return sb.toString();
    }

    /**
     * Creative: writes new programs into the board's PROMs ({@code programs} maps a PROM's part
     * index to its hex text). The card is rewritten and the board rebuilt from it, so every 1
     * bit is a transistor again, as if the card had been made with that program; wires, hand
     * controls and part states stay. Returns whether anything changed.
     */
    public boolean writeRoms(java.util.Map<Integer, String> programs) {
        BoardDesign d = design();
        if (d == null || card.isEmpty() || level == null || level.isClientSide) {
            return false;
        }
        BoardDesign next = d.copy();
        boolean changed = false;
        for (var e : programs.entrySet()) {
            int i = e.getKey();
            if (i < 0 || i >= d.parts().size() || d.parts().get(i).kind() != BoardDesign.Kind.PROM) {
                continue;
            }
            BoardDesign.Part p = d.parts().get(i);
            int[] words = BoardDesign.promWords(e.getValue());
            if (!java.util.Arrays.equals(words, BoardDesign.promWords(p.text()))) {
                next.setPart(i, p.withText(romText(words)));
                changed = true;
            }
        }
        if (!changed) {
            return false;
        }
        remake(next);
        return true;
    }

    // ---- ticking -------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (knobTurned && level.getGameTime() % KNOB_NEWS_TICKS == 0) {
            knobTurned = false;
            sendData();
        }
        // a key stays down for so long by the board's time: on a server too busy to keep the
        // board up to the game's, it had come up again before the board felt it
        long exchanges = GridBlockEntityHelper.device(this) instanceof BoardDevice d ? d.exchangeCount() : -1;
        boolean ran = exchanges < 0 || exchanges != ranTo;
        ranTo = exchanges;
        for (int i = 0; i < buttonTimers.length; i++) {
            if (ran && buttonTimers[i] > 0 && --buttonTimers[i] == 0) {
                controls[i] = 0;
                pushControl(i);
                boolean key = design() != null && i < design().parts().size()
                    && design().parts().get(i).kind() == BoardDesign.Kind.KEY;
                level.playSound(null, worldPosition, key ? SoundEvents.WOODEN_BUTTON_CLICK_OFF
                    : SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.3f, key ? 1.9f : 1.6f);
                setChanged();
                sendData();
            }
        }
        if (!(GridBlockEntityHelper.device(this) instanceof BoardDevice device)) {
            return;
        }
        if (device.burnt() && !card.isEmpty() && !CircuitCardItem.isBurnt(card)) {
            io.github.bernasdzn.voltaic.Voltaic.LOGGER.info("Circuit board {} at {} burnt: {}", device.design().name(),
                worldPosition.toShortString(), device.burnCause());
            card.set(VoltaicDataComponents.BURNT.get(), true);
            Vec3 c = Placement.SURFACE_FLAT.pixel(getBlockState(), 8, 2, 9).add(Vec3.atLowerCornerOf(worldPosition));
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 12, 0.2, 0.05, 0.2, 0.02);
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 16, 0.2, 0.05, 0.2, 0.4);
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1.2f);
            setChanged();
            sendData();
        }
        meltCopper(serverLevel, device);
        if (!(GridBlockEntityHelper.device(this) instanceof BoardDevice running)) {
            return;
        }
        device = running;
        hotCopper(serverLevel, device);
        BoardBus bus = device.bus(); // (one supply feeds all that is on it, by way of any)
        supplyVoltage = (float) (bus == null ? device.supplyVoltage() : bus.supplyVoltage());
        supplyPower = (float) (bus == null ? device.supplyPower() : bus.watts());
        int pins = device.design().pins().size();
        if (pinVoltage.length != pins) {
            pinVoltage = new float[pins];
        }
        for (int i = 0; i < pins; i++) {
            pinVoltage[i] = (float) device.pinVoltage(i);
        }
        problem = device.board().problems().isEmpty() ? ""
            : device.board().problems().get(0).name().toLowerCase(Locale.ROOT);
        if (ReadingNews.turn(level.getGameTime(), worldPosition.asLong(), 10)) {
            realtime = (float) LevelGrid.get(serverLevel).boardSpeed(device);
            sendReadings(serverLevel);
        }
        if (level.getGameTime() % 20 == 7) {
            scanAerials(serverLevel, device);
        }
        if ((level.getGameTime() + worldPosition.asLong()) % 10 == 0) {
            senseWorld(serverLevel, device);
            lookAtBus();
        }
        playAudio(serverLevel, device);
        if (level.getGameTime() % 10 == 3) {
            device.setListening(anyoneListening(serverLevel, device));
        }
        boolean powered = level.hasNeighborSignal(worldPosition);
        if (powered != redstone) {
            redstone = powered;
            device.setRedstone(powered);
        }
        double gauge = readParts(serverLevel, device);
        double rated = device.design().supplyVoltage();
        int out = firstPin(device.design(), BoardDesign.PinKind.OUT);
        double level01 = device.running() && rated > 0 && out >= 0 ? Math.max(0, Math.min(1, pinVoltage[out] / rated)) : 0;
        int newComparator = (int) Math.round(Math.max(level01, gauge) * 15);
        if (newComparator != comparator) {
            comparator = newComparator;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /**
     * Copper that melted open on the running board: a puff of smoke and a crack where it
     * was, the card remembers it for good, and the board is rebuilt without it.
     */
    private void meltCopper(ServerLevel serverLevel, BoardDevice device) {
        int[] melted = device.takeMeltedCopper();
        if (melted.length == 0 || card.isEmpty()) {
            return;
        }
        java.util.List<BoardDesign.Part> parts = device.design().parts();
        for (int index : melted) {
            if (index < 0 || index >= parts.size()) {
                continue;
            }
            BoardDesign.Part p = parts.get(index);
            CircuitCardItem.meltCopper(card, p);
            int[][] t = p.terminals();
            double x = (t[0][0] + t[t.length - 1][0]) / 2.0, y = (t[0][1] + t[t.length - 1][1]) / 2.0;
            Vec3 c = Placement.SURFACE_FLAT.pixel(getBlockState(), BoardLayout.x(x), 2, BoardLayout.z(y))
                .add(Vec3.atLowerCornerOf(worldPosition));
            serverLevel.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 8, 0.02, 0.02, 0.02, 0.01);
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 6, 0.02, 0.02, 0.02, 0.2);
        }
        level.playSound(null, worldPosition, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.4f, 1.8f);
        setChanged();
        sendData();
        syncDevice(false);
    }

    /** Smoke from copper hot enough to scorch the laminate under it, where it is. */
    private void hotCopper(ServerLevel serverLevel, BoardDevice device) {
        hottestCopper = (float) device.hottestCopper();
        if (hottestCopper < io.github.bernasdzn.voltaic.solver.board.Copper.SCORCHING || level.getGameTime() % 5 != 0) {
            return;
        }
        int index = device.hottestCopperPart();
        java.util.List<BoardDesign.Part> parts = device.design().parts();
        double x = 7.5, y = 7.5;
        if (index >= 0 && index < parts.size()) {
            int[][] t = parts.get(index).terminals();
            x = (t[0][0] + t[t.length - 1][0]) / 2.0;
            y = (t[0][1] + t[t.length - 1][1]) / 2.0;
        }
        Vec3 c = Placement.SURFACE_FLAT.pixel(getBlockState(), BoardLayout.x(x), 2, BoardLayout.z(y))
            .add(Vec3.atLowerCornerOf(worldPosition));
        serverLevel.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 1, 0.02, 0.01, 0.02, 0.005);
    }

    /**
     * Whether a player is within hearing of the board's headphones or speakers (with a few
     * blocks to spare, so walking up to it is heard from the first step).
     */
    private boolean anyoneListening(ServerLevel serverLevel, BoardDevice device) {
        double range = 0;
        for (var p : device.design().parts()) {
            if (p.kind() == BoardDesign.Kind.HEADPHONES) {
                range = Math.max(range, SoundStreams.Kind.HEADPHONES.reach);
            } else if (p.kind() == BoardDesign.Kind.SPEAKER) {
                range = Math.max(range, SoundStreams.Kind.BOARD_SPEAKER.reach);
            }
        }
        if (range == 0) {
            return false;
        }
        if (SoundStreams.tap != null) {
            return true; // a test does, and what a board makes that nobody hears is too coarse to judge by
        }
        double r = range + 8;
        Vec3 c = Vec3.atCenterOf(worldPosition);
        for (var player : serverLevel.players()) {
            if (player.distanceToSqr(c) <= r * r) {
                return true;
            }
        }
        return false;
    }

    private float loudness;

    /** How loud its headphones and speakers were in the last tick, RMS of their full volume. On the server. */
    public float loudness() {
        return loudness;
    }

    /** Sends what the board's headphones and speakers played this tick to the players who can hear it. */
    private void playAudio(ServerLevel serverLevel, BoardDevice device) {
        var parts = device.design().parts();
        loudness = 0;
        for (int i = 0; i < parts.size(); i++) {
            BoardDesign.Kind k = parts.get(i).kind();
            if (k != BoardDesign.Kind.HEADPHONES && k != BoardDesign.Kind.SPEAKER) {
                continue;
            }
            float[] samples = device.takeAudio(i);
            if (samples.length == 0) {
                continue;
            }
            loudness = Math.max(loudness, SoundStreams.rms(samples));
            double[] c = BoardLayout.bodyCentre(parts.get(i));
            Vec3 at = Placement.SURFACE_FLAT.pixel(getBlockState(), c[0], 2, c[1])
                .add(Vec3.atLowerCornerOf(worldPosition));
            SoundStreams.send(serverLevel, SoundStreams.key(worldPosition, i),
                k == BoardDesign.Kind.HEADPHONES ? SoundStreams.Kind.HEADPHONES : SoundStreams.Kind.BOARD_SPEAKER,
                at, samples);
        }
    }

    /** What each aerial post's aerial looked like at the last scan, by pin. */
    private final java.util.Map<Integer, String> aerialSignatures = new java.util.HashMap<>();
    private BoardDevice aerialDevice;

    /** Reads the aerials wired to the board's aerial posts and hands any that changed to the board. */
    private void scanAerials(ServerLevel serverLevel, BoardDevice device) {
        if (device != aerialDevice) {
            aerialDevice = device; // a new board starts with bare posts
            aerialSignatures.clear();
        }
        BoardDesign d = device.design();
        for (int p = 0; p < d.pins().size(); p++) {
            if (d.pins().get(p).kind() != BoardDesign.PinKind.AERIAL) {
                continue;
            }
            var r = io.github.bernasdzn.voltaic.content.radio.AerialScan.scan(serverLevel, worldPosition, d, p);
            if (!r.complete() && aerialSignatures.containsKey(p)) {
                continue; // part of it is in an unloaded chunk: it is still as it was seen last
            }
            if (!r.signature().equals(aerialSignatures.get(p))) {
                aerialSignatures.put(p, r.signature());
                device.setAerial(p, r.geometry(), r.earthOhms(), r.earthFarads());
            }
        }
    }

    /**
     * Picks up what the parts show and remember from the device, saves failures and digits,
     * sounds relays and failures, and sends the indicators to watching players when they
     * changed. Returns the highest meter reading (0 to 1), for the comparator.
     */
    private double readParts(ServerLevel serverLevel, BoardDevice device) {
        BoardDesign d = design();
        if (d == null) {
            return 0;
        }
        int n = d.parts().size();
        float[] shown = device.indicators();
        boolean fresh = device.exchangeCount() > restoredAt;
        boolean changed = false;
        boolean saved = false;
        double gauge = 0;
        for (int i = 0; i < n; i++) {
            int made = madeIndex(device, i);
            short a = 0, b = 0;
            if (made >= 0 && 2 * made + 1 < shown.length) {
                a = (short) Math.round(Math.max(-30, Math.min(30, shown[2 * made])) * 1000);
                b = (short) Math.round(Math.max(-30, Math.min(30, shown[2 * made + 1])) * 1000);
            }
            BoardDesign.Kind kind = d.parts().get(i).kind();
            if (kind.showsPacked() && made >= 0 && 2 * made < shown.length) {
                int packed = (int) shown[2 * made]; // 24 bits, over the two numbers a part has
                a = (short) (packed & 0x7FFF);
                b = (short) (packed >> 15);
            }
            if (kind == BoardDesign.Kind.VOLTMETER || kind == BoardDesign.Kind.AMMETER) {
                gauge = Math.max(gauge, Math.min(1, a / 1000.0));
            }
            if (kind == BoardDesign.Kind.COHERER && a > 0) {
                // the tapper's hammer struck the tube this tick: the tick an operator reads
                serverLevel.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 0.35f,
                    1.7f + 0.2f * serverLevel.random.nextFloat());
            }
            if (a != indicators[2 * i] || b != indicators[2 * i + 1]) {
                boolean moved = (kind == BoardDesign.Kind.RELAY || kind == BoardDesign.Kind.RELAY_DPDT)
                    && (a > 500) != (indicators[2 * i] > 500)
                    || kind == BoardDesign.Kind.DISPLAY && (b > 500) != (indicators[2 * i + 1] > 500);
                if (moved) {
                    serverLevel.playSound(null, worldPosition, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.15f,
                        a > 500 || b > 500 ? 1.9f : 1.6f);
                }
                indicators[2 * i] = a;
                indicators[2 * i + 1] = b;
                changed = true;
            }
            if (made < 0 || !fresh) {
                continue;
            }
            if (device.partFailed(made) && !failed[i]) {
                failed[i] = true;
                changed = saved = true;
                double[] at = BoardLayout.bodyCentre(d.parts().get(i));
                Vec3 c = Placement.SURFACE_FLAT.pixel(getBlockState(), at[0], 2, at[1]).add(Vec3.atLowerCornerOf(worldPosition));
                serverLevel.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 6, 0.03, 0.02, 0.03, 0.01);
                serverLevel.playSound(null, worldPosition, kind == BoardDesign.Kind.FUSE ? SoundEvents.FIRE_EXTINGUISH
                    : SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.3f, 1.6f);
            }
            double m = device.partMemory(made);
            if (m != memory[i]) {
                memory[i] = m;
                saved = true;
            }
        }
        if (saved) {
            setChanged();
        }
        if (changed || indicatorsSent.length != indicators.length
            || ReadingNews.turn(level.getGameTime(), worldPosition.asLong(), INDICATORS_EXACT_TICKS)) {
            sendIndicators();
        }
        return gauge;
    }

    /** A part that shows this much more or less than players last saw looks the same to them, in thousandths. */
    private static final int INDICATOR_STEP = 4;
    /** Every so many ticks, the least change is sent on all the same. */
    private static final int INDICATORS_EXACT_TICKS = 20;

    /**
     * Sends players what the parts show now, of the parts where they would see the difference: a
     * trembling needle or a lamp on a rippling supply mustn't send word of the whole board every tick.
     */
    private void sendIndicators() {
        BoardDesign d = design();
        if (d == null || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int n = Math.min(d.parts().size(), Math.min(failed.length, indicators.length / 2));
        if (indicatorsSent.length != indicators.length || failedSent.length != failed.length) {
            indicatorsSent = new short[indicators.length]; // as a fresh board on the client has them
            failedSent = new boolean[failed.length];
        }
        boolean exact = ReadingNews.turn(serverLevel.getGameTime(), worldPosition.asLong(), INDICATORS_EXACT_TICKS);
        int[] parts = new int[n];
        int count = 0;
        for (int i = 0; i < n; i++) {
            int step = exact || d.parts().get(i).kind().showsPacked() ? 0 : INDICATOR_STEP;
            if (failed[i] != failedSent[i] || Math.abs(indicators[2 * i] - indicatorsSent[2 * i]) > step
                || Math.abs(indicators[2 * i + 1] - indicatorsSent[2 * i + 1]) > step) {
                parts[count++] = i;
            }
        }
        if (count == 0) {
            return;
        }
        short[] values = new short[2 * count];
        boolean[] out = new boolean[count];
        for (int k = 0; k < count; k++) {
            int i = parts[k];
            values[2 * k] = indicatorsSent[2 * i] = indicators[2 * i];
            values[2 * k + 1] = indicatorsSent[2 * i + 1] = indicators[2 * i + 1];
            out[k] = failedSent[i] = failed[i];
        }
        PacketDistributor.sendToPlayersTrackingChunk(serverLevel, new ChunkPos(worldPosition),
            new BoardIndicatorsPayload(worldPosition, Arrays.copyOf(parts, count), values, out));
    }

    /** Every so many looks, readings go out at the least change (see {@link ReadingNews}). */
    private static final int READINGS_EXACT_LOOKS = 5;
    /** The change of a reading that goggles would show: part of its value. */
    private static final double READING_STEP = 0.002;

    /** Sends players what goggles read off the board, if they would read something else. */
    private void sendReadings(ServerLevel serverLevel) {
        BoardReadingsPayload now = new BoardReadingsPayload(worldPosition, supplyVoltage, supplyPower, hottestCopper,
            (float) around.ambientCelsius(), (float) around.lux(), (float) around.ferrous(), realtime, problem,
            pinVoltage.clone());
        BoardReadingsPayload was = readingsSent;
        double step = ++readingsLooks % READINGS_EXACT_LOOKS == 0 ? 1e-5 : READING_STEP;
        if (was != null && close(was, now, step)) {
            return;
        }
        readingsSent = now;
        PacketDistributor.sendToPlayersTrackingChunk(serverLevel, new ChunkPos(worldPosition), now);
    }

    private static boolean close(BoardReadingsPayload a, BoardReadingsPayload b, double step) {
        if (!a.problem().equals(b.problem()) || a.pinVolts().length != b.pinVolts().length) {
            return false;
        }
        for (int i = 0; i < a.pinVolts().length; i++) {
            if (!closeVolts(a.pinVolts()[i], b.pinVolts()[i], step)) {
                return false;
            }
        }
        return closeVolts(a.supplyVolts(), b.supplyVolts(), step)
            && ReadingNews.close(a.supplyWatts(), b.supplyWatts(), step) && ReadingNews.close(a.copper(), b.copper(), step)
            && ReadingNews.close(a.air(), b.air(), step) && ReadingNews.close(a.lux(), b.lux(), step)
            && ReadingNews.close(a.iron(), b.iron(), step) && ReadingNews.close(a.realtime(), b.realtime(), step);
    }

    /** Pins at rest read a few microvolts, now this way and now that: goggles say 0 V. */
    private static boolean closeVolts(double a, double b, double step) {
        return Math.abs(a - b) <= step || ReadingNews.close(a, b, step);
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
        Microphones.register(this, false);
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
        ListTag parts = new ListTag();
        for (int i = 0; i < failed.length; i++) {
            if (failed[i] || memory[i] != 0) {
                CompoundTag t = new CompoundTag();
                t.putInt("Part", i);
                t.putBoolean("Failed", failed[i]);
                t.putDouble("Memory", memory[i]);
                parts.add(t);
            }
        }
        tag.put("PartStates", parts);
        if (clientPacket) {
            int[] shown = new int[indicators.length];
            for (int i = 0; i < shown.length; i++) {
                shown[i] = indicators[i];
            }
            tag.putIntArray("Shown", shown);
        }
        if (clientPacket) {
            tag.putFloat("SupplyV", supplyVoltage);
            tag.putFloat("SupplyW", supplyPower);
            tag.putFloat("CopperC", hottestCopper);
            tag.putFloat("AirC", (float) around.ambientCelsius());
            tag.putFloat("Lux", (float) around.lux());
            tag.putFloat("Iron", (float) around.ferrous());
            ListTag pins = new ListTag();
            for (float v : pinVoltage) {
                pins.add(FloatTag.valueOf(v));
            }
            tag.put("PinVolts", pins);
            tag.putString("OnBus", onBus.name());
            tag.putInt("BoardsOnBus", boardsOnBus);
            tag.putLongArray("Plugged", plugged.toLongArray());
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
        failed = new boolean[0];
        memory = new double[0];
        resetControls();
        ListTag parts = tag.getList("PartStates", Tag.TAG_COMPOUND);
        for (int k = 0; k < parts.size(); k++) {
            CompoundTag t = parts.getCompound(k);
            int i = t.getInt("Part");
            if (i >= 0 && i < failed.length) {
                failed[i] = t.getBoolean("Failed");
                memory[i] = t.getDouble("Memory");
            }
        }
        if (clientPacket) {
            int[] shown = tag.getIntArray("Shown");
            for (int i = 0; i < Math.min(shown.length, indicators.length); i++) {
                indicators[i] = (short) shown[i];
            }
        }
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
            hottestCopper = tag.contains("CopperC") ? tag.getFloat("CopperC") : hottestCopper;
            if (tag.contains("AirC")) {
                around = new io.github.bernasdzn.voltaic.solver.board.Surroundings(tag.getFloat("AirC"),
                    tag.getFloat("Lux"), tag.getFloat("Iron"));
            }
            ListTag pins = tag.getList("PinVolts", Tag.TAG_FLOAT);
            pinVoltage = new float[pins.size()];
            for (int i = 0; i < pinVoltage.length; i++) {
                pinVoltage[i] = pins.getFloat(i);
            }
            onBus = tag.contains("OnBus") ? Buses.Place.valueOf(tag.getString("OnBus")) : Buses.Place.ALONE;
            boardsOnBus = tag.getInt("BoardsOnBus");
            plugged = BitSet.valueOf(tag.getLongArray("Plugged"));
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
        if (onBus == Buses.Place.PLUGGED) {
            tooltip.add(line(Component.translatable("voltaic.goggles.on_bus", boardsOnBus, Units.si(supplyVoltage, "V"),
                Units.si(supplyPower, "W")).withStyle(supplyVoltage < rated * 0.8 ? ChatFormatting.RED : ChatFormatting.AQUA)));
        } else {
            double volts = supplyVoltage;
            int own = d == null ? -1 : firstPin(d, BoardDesign.PinKind.VCC);
            if (own >= 0 && own < pinVoltage.length && d.pins().stream()
                .noneMatch(p -> p.kind() == BoardDesign.PinKind.VCC && p.volts() == 0)) {
                volts = pinVoltage[own]; // every supply pin has a voltage of its own, as on a regulator's card
                rated = d.pins().get(own).volts();
            }
            tooltip.add(line(Component.translatable("voltaic.goggles.card_supply", Units.si(volts, "V"),
                Units.si(rated, "V"), Units.si(supplyPower, "W"))
                .withStyle(volts < rated * 0.8 ? ChatFormatting.RED : ChatFormatting.AQUA)));
        }
        if (onBus != Buses.Place.PLUGGED && onBus != Buses.Place.ALONE) {
            tooltip.add(line(Component.translatable("voltaic.goggles.off_bus." + onBus.name().toLowerCase(Locale.ROOT))
                .withStyle(ChatFormatting.GOLD)));
        }
        if (d != null) {
            List<Component> signals = new ArrayList<>();
            boolean many = d.pins().size() > MOST_PIN_LINES;
            for (int i = 0; i < Math.min(d.pins().size(), pinVoltage.length); i++) {
                BoardDesign.Pin pin = d.pins().get(i);
                if (!pinPlugged(i) && (pin.kind() == BoardDesign.PinKind.IN || pin.kind() == BoardDesign.PinKind.OUT)) {
                    signals.add(Component.translatable("voltaic.goggles.board_pin",
                        many && !pin.name().isEmpty() ? pin.name() : pin.title(), Units.si(pinVoltage[i], "V"))
                        .withStyle(pin.kind() == BoardDesign.PinKind.IN ? ChatFormatting.GRAY : ChatFormatting.GOLD));
                }
            }
            for (int i = 0; i < signals.size(); i += many ? 4 : 1) { // a board of a bus has more than fit on the screen one a line
                MutableComponent row = signals.get(i).copy();
                for (int j = i + 1; many && j < Math.min(i + 4, signals.size()); j++) {
                    row.append("   ").append(signals.get(j));
                }
                tooltip.add(line(row));
            }
        }
        if (d != null) {
            // an RF ammeter's reading, for when the needle hardly leaves the stop; and what can't be
            // seen on a part: how hot a regulator runs, what a cell has left, a tripped fuse
            for (int i = 0; i < d.parts().size(); i++) {
                BoardDesign.Part p = d.parts().get(i);
                if (2 * i < indicators.length && (i >= failed.length || !failed[i])) {
                    Component name = Component.translatable(p.kind().displayName());
                    double a = indicator(i, 0);
                    if (p.kind().isRegulator() && a > 0.5) {
                        tooltip.add(line(Component.translatable("voltaic.goggles.board_part_hot", name,
                            String.format(Locale.ROOT, "%.0f", a * 100))
                            .withStyle(a > 1.2 ? ChatFormatting.RED : a > 0.8 ? ChatFormatting.GOLD : ChatFormatting.GRAY)));
                    } else if (p.kind() == BoardDesign.Kind.COIN_CELL) {
                        tooltip.add(line(Component.translatable("voltaic.goggles.board_cell", name,
                            String.format(Locale.ROOT, "%.0f", a * 100))
                            .withStyle(a < 0.1 ? ChatFormatting.RED : ChatFormatting.GRAY)));
                    } else if (p.kind() == BoardDesign.Kind.POLYFUSE && a > 0.5) {
                        tooltip.add(line(Component.translatable("voltaic.goggles.board_tripped", name)
                            .withStyle(ChatFormatting.GOLD)));
                    }
                }
                if (p.kind() == BoardDesign.Kind.RF_AMMETER && 2 * i < indicators.length && (i >= failed.length || !failed[i])) {
                    double full = p.kind().clampValue(p.value());
                    tooltip.add(line(Component.translatable("voltaic.goggles.board_meter",
                        Component.translatable(p.kind().displayName()), Units.si(indicator(i, 0) * full, "A"),
                        Units.si(full, "A")).withStyle(ChatFormatting.GRAY)));
                }
            }
            for (int i = 0; i < Math.min(failed.length, d.parts().size()); i++) {
                if (failed[i]) {
                    tooltip.add(line(Component.translatable("voltaic.goggles.board_part_failed",
                        Component.translatable(d.parts().get(i).kind().displayName())).withStyle(ChatFormatting.RED)));
                }
            }
        }
        if (hottestCopper >= 40) {
            tooltip.add(line(Component.translatable("voltaic.goggles.board_copper_hot",
                String.format(Locale.ROOT, "%.0f", hottestCopper))
                .withStyle(hottestCopper >= io.github.bernasdzn.voltaic.solver.board.Copper.SCORCHING
                    ? ChatFormatting.RED : ChatFormatting.GOLD)));
        }
        if (d != null && d.hasSensors()) {
            StringBuilder sb = new StringBuilder();
            if (d.has(BoardDesign.Kind::sensesTemperature)) {
                sb.append(Component.translatable("voltaic.goggles.board_sensors",
                    String.format(Locale.ROOT, "%.0f", around.ambientCelsius())).getString());
            }
            if (d.has(BoardDesign.Kind::sensesLight)) {
                sb.append(sb.length() > 0 ? " \u00b7 " : "").append(Component.translatable("voltaic.goggles.board_light",
                    String.format(Locale.ROOT, "%.0f", around.lux())).getString());
            }
            if (d.partCount(BoardDesign.Kind.SEARCH_COIL) > 0) {
                sb.append(sb.length() > 0 ? " \u00b7 " : "").append(Component.translatable("voltaic.goggles.board_iron",
                    String.format(Locale.ROOT, "%+.1f", around.ferrous() * 100)).getString());
            }
            if (sb.length() > 0) {
                tooltip.add(line(Component.literal(sb.toString()).withStyle(ChatFormatting.GRAY)));
            }
        }
        int melted = CircuitCardItem.meltedCopper(card).size();
        if (melted > 0) {
            tooltip.add(line(Component.translatable("voltaic.goggles.board_copper_melted", melted).withStyle(ChatFormatting.RED)));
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
