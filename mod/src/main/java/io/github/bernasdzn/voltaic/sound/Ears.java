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
package io.github.bernasdzn.voltaic.sound;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.board.BoardSounds;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.network.EarsPayload;
import io.github.bernasdzn.voltaic.network.ListenPayload;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Who listens for each microphone. A server has no sound files: it only tells the players' games which sounds
 * to play. So the game of the player nearest to a microphone works out what it sounds like there (see
 * client/sound/WorldSounds) and sends that back, and a sound too far from that player for their game to be
 * told of, it is told of all the same.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class Ears {
    private static final int LOOK_EVERY = 10;
    /** Someone else takes over only when nearer by this much, so that two players don't pass it to and fro, blocks. */
    private static final double NEARER = 8;

    private static final Map<CircuitBoardBlockEntity, UUID> LISTENERS = new WeakHashMap<>();
    /** The microphones each player's game was told to listen for. */
    private static final Map<UUID, Set<BlockPos>> TOLD = new HashMap<>();

    private Ears() {}

    /** Whether a player's game listens for this microphone. */
    public static boolean listensFor(CircuitBoardBlockEntity microphone) {
        return LISTENERS.containsKey(microphone);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % LOOK_EVERY != 0) {
            return;
        }
        Map<UUID, Set<BlockPos>> now = new HashMap<>();
        LISTENERS.keySet().retainAll(new HashSet<>(BoardSounds.microphones()));
        for (CircuitBoardBlockEntity be : BoardSounds.microphones()) {
            ServerPlayer nearest = be.isRemoved() || !(be.getLevel() instanceof ServerLevel level) ? null : nearest(level, be);
            if (nearest == null) {
                LISTENERS.remove(be);
            } else {
                LISTENERS.put(be, nearest.getUUID());
                now.computeIfAbsent(nearest.getUUID(), id -> new HashSet<>()).add(be.getBlockPos());
            }
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            Set<BlockPos> posts = now.getOrDefault(player.getUUID(), Set.of());
            if (!posts.equals(TOLD.getOrDefault(player.getUUID(), Set.of()))) {
                TOLD.put(player.getUUID(), posts);
                PacketDistributor.sendToPlayer(player, new EarsPayload(List.copyOf(posts)));
            }
        }
    }

    private static ServerPlayer nearest(ServerLevel level, CircuitBoardBlockEntity be) {
        Vec3 at = Vec3.atCenterOf(be.getBlockPos());
        UUID before = LISTENERS.get(be);
        ServerPlayer best = null;
        double least = Double.POSITIVE_INFINITY;
        for (ServerPlayer player : level.players()) {
            if (player.connection == null || !player.connection.hasChannel(EarsPayload.TYPE)) {
                continue;
            }
            double d = Math.sqrt(player.distanceToSqr(at)) - (player.getUUID().equals(before) ? NEARER : 0);
            if (d < least) {
                least = d;
                best = player;
            }
        }
        return best;
    }

    /** What a player's game made out at a microphone, in pascals. */
    public static void overheard(ServerPlayer player, BlockPos at, float[] pascals) {
        for (Map.Entry<CircuitBoardBlockEntity, UUID> e : LISTENERS.entrySet()) {
            CircuitBoardBlockEntity be = e.getKey();
            if (e.getValue().equals(player.getUUID()) && be.getBlockPos().equals(at) && be.getLevel() == player.level()) {
                Voices.overheard(be, pascals);
                return;
            }
        }
    }

    /**
     * Something went out to the players within {@code radius} of a place. If it can be heard there, whoever
     * listens for a microphone within that radius, but is too far off to get it, gets it too, only to listen.
     */
    @SuppressWarnings("unchecked")
    public static void alsoTell(ServerPlayer except, List<ServerPlayer> players, double x, double y, double z, double radius,
        ResourceKey<Level> dimension, Packet<?> packet) {
        if (LISTENERS.isEmpty() || !(packet instanceof ClientboundSoundPacket || packet instanceof ClientboundSoundEntityPacket
            || packet instanceof ClientboundLevelEventPacket)) {
            return;
        }
        Set<UUID> tell = new HashSet<>();
        LISTENERS.forEach((be, who) -> {
            if (be.getLevel() != null && be.getLevel().dimension() == dimension
                && be.getBlockPos().distToCenterSqr(x, y, z) < radius * radius) {
                tell.add(who);
            }
        });
        if (tell.isEmpty()) {
            return;
        }
        for (ServerPlayer player : players) {
            if (player != except && tell.contains(player.getUUID()) && player.distanceToSqr(x, y, z) >= radius * radius) {
                player.connection.send(new ClientboundBundlePacket(List.of(
                    new ClientboundCustomPayloadPacket(new ListenPayload(true)), (Packet<? super ClientGamePacketListener>) packet,
                    new ClientboundCustomPayloadPacket(new ListenPayload(false)))));
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TOLD.remove(event.getEntity().getUUID());
        LISTENERS.values().remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        TOLD.clear();
        LISTENERS.clear();
    }
}
