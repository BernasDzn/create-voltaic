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
package io.github.bernasdzn.voltaic.content.repair;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.repair.RepairOrderBlock.Stage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Looks after one {@link RepairJob}. The world makes the machine whole; once it is all there and wired, this breaks it in
 * one of the ways the job has, by chance, so that no two are alike. From then on it only reads the machine. Whatever makes
 * it do its work again is a repair, and nobody has to have found the very part that was broken.
 */
public class RepairOrderBlockEntity extends SmartBlockEntity {
    /** Ticks a machine that has just come into the world gets to string its wires, and how long it is waited for at most. */
    private static final int SETTLE = 20, PATIENCE = 400;
    /** Ticks after it was broken in which nothing counts: filaments cool, motors run down. */
    private static final int RUN_DOWN = 100;
    /** Ticks after somebody changed a wire or a part in which nothing counts. */
    private static final int STIRRED = 40;
    /** Ticks between looks, and how many good ones in a row it takes. */
    private static final int LOOK = 5, GOOD_LOOKS = 12;
    /** How far word gets round among villagers of who did the repair. */
    private static final double WORD = 48;

    @Nullable
    private ResourceLocation job;
    /** What is the matter: empty until that is decided, {@link #NOTHING} for a machine that is left whole. */
    private String fault = "";
    public static final String NOTHING = "none";
    private int age;
    private int good;
    private String repairer = "";
    private int grade = 1;
    private List<String> checks = List.of();
    /** What the client shows ticked. */
    private boolean[] held = new boolean[0];
    /** When each check last held, by {@link #age}. */
    private int[] seen = new int[0];
    /** The machine's wires and parts at the last look, and until when nothing counts, by {@link #age}. Not saved. */
    private int layout;
    private int calmFrom = -1;

    public RepairOrderBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Nullable
    public ResourceLocation job() {
        return job;
    }

    public Stage stage() {
        return getBlockState().getValue(RepairOrderBlock.STAGE);
    }

    /** Whether check {@code i} of the job holds. */
    public boolean held(int i) {
        return i < held.length && held[i];
    }

    /** What was the matter. The client learns it once the job is paid. */
    public String fault() {
        return fault;
    }

    /** How hard it is, and the names of what is looked at: as the client knows them. */
    public int grade() {
        return grade;
    }

    public List<String> checks() {
        return checks;
    }

    /** Who did it. */
    public String repairer() {
        return repairer;
    }

    /** For commands and tests: the job and what is to go wrong, empty for chance. */
    public void set(ResourceLocation job, String fault) {
        this.job = job;
        planned = fault;
        this.fault = "";
        age = 0;
        calmFrom = -1;
        notifyUpdate();
    }

    private String planned = "";

    /** The machine as it stands here, or null if there is no such job (any more). */
    @Nullable
    public RepairSite site() {
        RepairJob j = job == null ? null : RepairJob.get(job);
        return j != null && level instanceof ServerLevel s
            ? RepairSite.of(s, j, worldPosition, getBlockState().getValue(RepairOrderBlock.FACING)) : null;
    }

    // ---- ticking ------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel) || stage() != Stage.OPEN || job == null) {
            return;
        }
        age++;
        if (age % LOOK != 0) {
            return;
        }
        RepairSite site = site();
        if (site == null || !site.isLoaded()) {
            return;
        }
        if (fault.isEmpty()) {
            if (age > SETTLE && site.isWhole() || age > PATIENCE) {
                goWrong(serverLevel, site);
            }
            return;
        }
        // What it did before somebody worked on it says nothing of what it does now: a lamp that never goes out, unplugged
        // for a moment, isn't one that flashes. Nor does what it does while it comes up with its chunk
        int layout = site.layout();
        if (calmFrom < 0 || layout != this.layout) {
            calmFrom = age + (calmFrom < 0 ? RUN_DOWN : STIRRED);
            this.layout = layout;
            seen = new int[0];
            good = 0;
        }
        if (age >= calmFrom) {
            look(serverLevel, site);
        }
    }

    private void goWrong(ServerLevel serverLevel, RepairSite site) {
        List<RepairJob.Fault> faults = site.job().faults();
        RepairJob.Fault chosen = planned.isEmpty() ? null : site.job().fault(planned);
        if (planned.isEmpty() && !faults.isEmpty()) {
            int n = serverLevel.random.nextInt(faults.stream().mapToInt(RepairJob.Fault::weight).sum());
            for (RepairJob.Fault f : faults) {
                n -= f.weight();
                if (n < 0) {
                    chosen = f;
                    break;
                }
            }
        }
        calmFrom = -1;
        fault = chosen == null ? NOTHING : chosen.id();
        if (chosen != null && !site.apply(chosen)) {
            Voltaic.LOGGER.warn("Fault {} of the repair job {} at {} doesn't fit the machine there", fault, job, worldPosition.toShortString());
        }
        age = 0;
        notifyUpdate();
    }

    private void look(ServerLevel serverLevel, RepairSite site) {
        List<RepairJob.Check> checks = site.job().checks();
        boolean[] now = new boolean[checks.size()];
        if (seen.length != now.length) {
            seen = new int[now.length];
            Arrays.fill(seen, Integer.MIN_VALUE / 2);
        }
        boolean all = now.length > 0;
        for (int i = 0; i < now.length; i++) {
            RepairJob.Check c = checks.get(i);
            now[i] = site.holds(c);
            if (now[i]) {
                seen[i] = age;
            } else if (c.seen() > 0) {
                now[i] = age - seen[i] <= c.seen();
            }
            all &= now[i];
        }
        good = all ? good + 1 : 0;
        if (!Arrays.equals(now, held)) {
            held = now;
            sendData();
        }
        if (good >= GOOD_LOOKS) {
            level.setBlock(worldPosition, getBlockState().setValue(RepairOrderBlock.STAGE, Stage.WORKS), Block.UPDATE_ALL);
            Vec3 at = Vec3.atCenterOf(worldPosition);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 14, 0.35, 0.35, 0.35, 0);
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1, 1.2f);
            level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.4f, 1.4f);
            notifyUpdate();
        }
    }

    // ---- the pay --------------------------------------------------------------------------------------

    /** Hands out the pay, once. */
    public boolean pay(ServerPlayer player) {
        RepairSite site = site();
        if (stage() != Stage.WORKS || site == null || !(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        repairer = player.getGameProfile().getName();
        level.setBlock(worldPosition, getBlockState().setValue(RepairOrderBlock.STAGE, Stage.PAID), Block.UPDATE_ALL);
        notifyUpdate();
        LootTable table = serverLevel.getServer().reloadableRegistries().getLootTable(site.job().pay());
        for (ItemStack stack : table.getRandomItems(new LootParams.Builder(serverLevel).withParameter(LootContextParams.THIS_ENTITY, player)
            .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition)).create(LootContextParamSets.GIFT))) {
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
        ExperienceOrb.award(serverLevel, Vec3.atCenterOf(worldPosition), site.job().xp());
        int heard = 0;
        for (Villager v : serverLevel.getEntitiesOfClass(Villager.class, new AABB(worldPosition).inflate(WORD))) {
            v.getGossips().add(player.getUUID(), GossipType.MINOR_POSITIVE, 10 + 5 * site.job().grade());
            v.getGossips().add(player.getUUID(), GossipType.MAJOR_POSITIVE, 5 * site.job().grade());
            serverLevel.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 2.1, v.getZ(), 2, 0.2, 0.1, 0.2, 0);
            heard++;
        }
        if (heard > 0) {
            player.displayClientMessage(Component.translatable("voltaic.repair.word"), true);
        }
        level.playSound(null, worldPosition, SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 0.7f, 1);
        level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 0.8f);
        return true;
    }

    // ---- data --------------------------------------------------------------------------------------------

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (job != null) {
            tag.putString("Job", job.toString());
        }
        if (clientPacket) {
            List<Byte> ticks = new ArrayList<>();
            for (boolean b : held) {
                ticks.add((byte) (b ? 1 : 0));
            }
            tag.putByteArray("Held", ticks);
            RepairJob j = job == null ? null : RepairJob.get(job);
            if (j != null) {
                tag.putInt("Grade", j.grade());
                tag.putString("Checks", String.join(",", j.checks().stream().map(RepairJob.Check::id).toList()));
            }
            // (whoever looks into what the server sends isn't told before)
            tag.putString("Fault", stage() == Stage.PAID ? fault : "");
        } else {
            tag.putString("Fault", fault);
            tag.putString("Planned", planned);
            tag.putInt("Age", age);
        }
        tag.putString("Repairer", repairer);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        job = tag.contains("Job") ? ResourceLocation.tryParse(tag.getString("Job")) : null;
        fault = tag.getString("Fault");
        repairer = tag.getString("Repairer");
        if (clientPacket) {
            grade = Math.max(1, tag.getInt("Grade"));
            checks = tag.getString("Checks").isEmpty() ? List.of() : List.of(tag.getString("Checks").split(","));
            byte[] ticks = tag.getByteArray("Held");
            held = new boolean[ticks.length];
            for (int i = 0; i < ticks.length; i++) {
                held[i] = ticks[i] != 0;
            }
        } else {
            planned = tag.getString("Planned");
            age = tag.getInt("Age");
        }
    }
}
