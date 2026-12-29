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
package io.github.bernasdzn.voltaic.content.television;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.network.LookAskPayload;
import io.github.bernasdzn.voltaic.network.LookTellPayload;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * What everything looks like to a camera. The picture has to be made where the signal is, on the server, and a server has
 * neither models nor textures; the games of the players have. So whatever comes before a camera for the first time is asked
 * of one of them, which draws it once and sends back what it came to: a few hundred blocks and a dozen creatures for most scenes, once
 * for as long as the server runs.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class Looks {
    /** Asked for in one go, and how long an answer may take before somebody else is asked, ticks. */
    private static final int AT_ONCE = 48, PATIENCE = 100, TRIES = 4;
    /** Looks of creatures kept; the ones longest unseen go first. */
    private static final int ENTITIES = 400;
    /** How often a creature is looked over for having changed, ticks. */
    private static final int LOOK_AGAIN = 20;

    private static volatile AtomicReferenceArray<BlockLook> blocks = new AtomicReferenceArray<>(0);
    private static final ConcurrentLinkedQueue<Integer> WANTED = new ConcurrentLinkedQueue<>();

    /** What was asked, when, and how often. Server thread. */
    private record Asked(long at, int tries) {}

    private static final Map<Integer, Asked> ASKED = new HashMap<>();
    private static final Map<Long, Asked> ASKED_ENTITIES = new HashMap<>();
    private static final Map<Long, byte[]> WANTED_ENTITIES = new LinkedHashMap<>();
    private static final Map<Long, EntityLook> ENTITY_LOOKS = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, EntityLook> eldest) {
            return size() > ENTITIES;
        }
    };

    private static final class Known {
        long key, lookedAt = Long.MIN_VALUE / 2;
        EntityLook last;
    }

    private static final Map<Entity, Known> KNOWN = new WeakHashMap<>();

    private static int version;

    private Looks() {}

    /** Goes up with every block that somebody has described. */
    static int version() {
        return version;
    }

    // ---- blocks, from any thread ------------------------------------------------------

    static BlockLook of(BlockState state) {
        int id = Block.BLOCK_STATE_REGISTRY.getId(state);
        AtomicReferenceArray<BlockLook> all = blocks;
        if (id < 0) {
            return BlockLook.NONE;
        }
        if (id >= all.length()) {
            synchronized (Looks.class) {
                all = blocks;
                if (id >= all.length()) {
                    all = blocks = new AtomicReferenceArray<>(Math.max(id + 1, Block.BLOCK_STATE_REGISTRY.size()));
                }
            }
        }
        BlockLook look = all.get(id);
        if (look == null) {
            look = BlockLook.guess(state);
            if (all.compareAndSet(id, null, look) && look != BlockLook.NONE) {
                WANTED.add(id);
            }
        }
        return look;
    }

    // ---- creatures, on the server's thread --------------------------------------------

    /** What {@code e} looks like now, or null while nobody has said. */
    @Nullable
    static EntityLook of(Entity e, long now) {
        Known k = KNOWN.computeIfAbsent(e, x -> new Known());
        if (now - k.lookedAt >= LOOK_AGAIN || now < k.lookedAt) {
            k.lookedAt = now;
            byte[] what = describe(e);
            k.key = Arrays.hashCode(what) * 0x1_0000_0001L ^ BuiltInRegistries.ENTITY_TYPE.getId(e.getType()) * 0x9E3779B97F4A7C15L ^ what.length;
            if (!ENTITY_LOOKS.containsKey(k.key) && !ASKED_ENTITIES.containsKey(k.key)) {
                WANTED_ENTITIES.put(k.key, what);
            }
        }
        EntityLook look = ENTITY_LOOKS.get(k.key);
        if (look != null) {
            k.last = look;
        }
        return k.last; // while it changes its hat it keeps the old one on
    }

    /** All that a game needs to draw it: its kind, whose skin, what has been told of it, and what it wears. */
    private static byte[] describe(Entity e) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), e.registryAccess());
        buf.writeVarInt(BuiltInRegistries.ENTITY_TYPE.getId(e.getType()));
        boolean player = e instanceof Player;
        buf.writeBoolean(player);
        if (player) {
            UUIDUtil.STREAM_CODEC.encode(buf, e.getUUID());
            buf.writeUtf(((Player) e).getGameProfile().getName());
        }
        List<SynchedEntityData.DataValue<?>> told = e.getEntityData().getNonDefaultValues();
        if (told != null) {
            for (SynchedEntityData.DataValue<?> v : told) {
                // health, breath and the like change all the time and show nowhere
                if (v.serializer() != EntityDataSerializers.FLOAT && !(v.id() == 1 && v.serializer() == EntityDataSerializers.INT)
                    && v.serializer() != EntityDataSerializers.PARTICLES && v.serializer() != EntityDataSerializers.OPTIONAL_COMPONENT) {
                    v.write(buf);
                }
            }
        }
        buf.writeByte(255);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, e instanceof LivingEntity l ? l.getItemBySlot(slot).copyWithCount(l.getItemBySlot(slot).isEmpty() ? 0 : 1) : ItemStack.EMPTY);
        }
        byte[] out = new byte[buf.readableBytes()];
        buf.readBytes(out);
        buf.release();
        return out;
    }

    // ---- asking -----------------------------------------------------------------------

    /** Once a tick, on the server's thread. */
    static void ask(MinecraftServer server) {
        long now = server.getTickCount();
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) {
            return;
        }
        if (now % 20 == 0) {
            ASKED.entrySet().removeIf(a -> {
                if (now - a.getValue().at > PATIENCE && a.getValue().tries < TRIES) {
                    WANTED.add(a.getKey());
                }
                return false;
            });
            ASKED_ENTITIES.values().removeIf(a -> now - a.at > PATIENCE * (long) (1 << a.tries));
        }
        if (WANTED.isEmpty() && WANTED_ENTITIES.isEmpty()) {
            return;
        }
        // whoever is nearest by has nothing on the others: they take turns
        ServerPlayer player = players.get((int) (now / PATIENCE % players.size()));
        List<Integer> states = new ArrayList<>();
        while (states.size() < AT_ONCE && !WANTED.isEmpty()) {
            Integer id = WANTED.poll();
            Asked before = ASKED.get(id);
            if (id != null && (before == null || before.tries < TRIES && now - before.at > PATIENCE)) {
                ASKED.put(id, new Asked(now, before == null ? 1 : before.tries + 1));
                states.add(id);
            }
        }
        Map<Long, byte[]> entities = new HashMap<>();
        var it = WANTED_ENTITIES.entrySet().iterator();
        while (entities.size() < 4 && it.hasNext()) {
            var e = it.next();
            it.remove();
            ASKED_ENTITIES.put(e.getKey(), new Asked(now, 1));
            entities.put(e.getKey(), e.getValue());
        }
        if (!states.isEmpty() || !entities.isEmpty()) {
            PacketDistributor.sendToPlayer(player, new LookAskPayload(states.stream().mapToInt(i -> i).toArray(), entities));
        }
    }

    /** What a player's game said. */
    public static void told(LookTellPayload answer) {
        answer.blocks().forEach((id, look) -> {
            // only what was asked is listened to, once
            Asked a = ASKED.get(id);
            AtomicReferenceArray<BlockLook> all = blocks;
            if (a != null && a.tries <= TRIES && id >= 0 && id < all.length()) {
                ASKED.put(id, new Asked(a.at, TRIES + 1));
                if (look.sound() && look.kind() != BlockLook.NOTHING) {
                    all.set(id, look);
                    version++;
                }
            }
        });
        answer.entities().forEach((key, look) -> {
            if (ASKED_ENTITIES.containsKey(key)) {
                ENTITY_LOOKS.put(key, look);
            }
        });
    }

    /** Blocks that somebody has been asked about and hasn't answered yet, for tests. */
    public static long unanswered() {
        return WANTED.size() + ASKED.values().stream().filter(a -> a.tries <= TRIES).count();
    }

    /** Forgets it all: another resource pack, or the end of the server. */
    public static void forget() {
        blocks = new AtomicReferenceArray<>(0);
        WANTED.clear();
        ASKED.clear();
        ASKED_ENTITIES.clear();
        WANTED_ENTITIES.clear();
        ENTITY_LOOKS.clear();
        KNOWN.clear();
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        forget();
    }
}
