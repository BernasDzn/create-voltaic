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
package io.github.bernasdzn.voltaic.bench;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.Deflater;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkChannel;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;

/**
 * A player who only looks on: the server sends them everything it would send a player who stands
 * there, and each packet is encoded and compressed as it would be, off the server thread as
 * Netty does it, and weighed.
 */
final class Onlooker extends ChannelOutboundHandlerAdapter {
    /** Packets smaller than this go out uncompressed (server.properties' default). */
    private static final int COMPRESSED_FROM = 256;

    /** What went out of one kind of packet. */
    static final class Sent {
        long packets;
        long bytes;
        /** After compression. */
        long wire;
    }

    private final ServerPlayer player;
    private final ExecutorService scales = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Bench onlooker");
        t.setDaemon(true);
        return t;
    });
    private final StreamCodec<ByteBuf, Packet<? super ClientGamePacketListener>> codec;
    private final Deflater deflater = new Deflater();
    private Map<String, Sent> sent = new HashMap<>();

    private Onlooker(ServerLevel level) {
        codec = GameProtocols.CLIENTBOUND_TEMPLATE.bind(RegistryFriendlyByteBuf.decorator(level.registryAccess(),
            ConnectionType.NEOFORGE)).codec();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "Onlooker"), false);
        player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(this, connection);
        ChannelAttributes.setConnectionType(connection, ConnectionType.NEOFORGE);
        ChannelAttributes.setPayloadSetup(connection, everything());
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SPECTATOR);
    }

    static Onlooker at(ServerLevel level, double x, double y, double z) {
        Onlooker o = new Onlooker(level);
        o.player.teleportTo(level, x, y, z, 0, 40);
        return o;
    }

    /** Hovers a little above a place: whatever stands within the view distance of it is sent. */
    void lookAt(Vec3 place) {
        player.teleportTo(player.serverLevel(), place.x, Site.FLOOR + 12, place.z, 0, 40);
    }

    boolean is(ServerPlayer p) {
        return p == player;
    }

    /** A client that knows every payload there is. */
    private static NetworkPayloadSetup everything() {
        return new NetworkPayloadSetup(Map.of(ConnectionProtocol.PLAY, new HashMap<>() {
            @Override
            public boolean containsKey(Object id) {
                return true;
            }

            @Override
            public NetworkChannel get(Object id) {
                return new NetworkChannel((ResourceLocation) id, "1");
            }
        }));
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        promise.setSuccess();
        if (msg instanceof Packet<?> p) {
            answer(p);
            scales.execute(() -> weigh(p));
        }
    }

    /** What a client says back, without which the server hangs up or stops sending chunks. */
    private void answer(Packet<?> p) {
        if (p instanceof ClientboundKeepAlivePacket k) {
            player.server.execute(() -> player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId())));
        } else if (p instanceof ClientboundChunkBatchFinishedPacket) {
            player.server.execute(() -> player.connection.handleChunkBatchReceived(new ServerboundChunkBatchReceivedPacket(64)));
        }
    }

    @SuppressWarnings("unchecked")
    private void weigh(Packet<?> p) {
        if (p instanceof BundlePacket<?> b) {
            b.subPackets().forEach(this::weigh);
            return;
        }
        String name = p instanceof ClientboundCustomPayloadPacket c ? c.payload().type().id().toString()
            : p.type().id().getPath();
        ByteBuf buf = Unpooled.buffer();
        try {
            codec.encode(buf, (Packet<? super ClientGamePacketListener>) p);
            int bytes = buf.readableBytes();
            int wire = bytes;
            if (bytes >= COMPRESSED_FROM) {
                deflater.reset();
                deflater.setInput(buf.array(), buf.arrayOffset(), bytes);
                deflater.finish();
                byte[] out = new byte[8192];
                wire = 0;
                while (!deflater.finished()) {
                    wire += deflater.deflate(out);
                }
            }
            Sent s = sent.computeIfAbsent(name, k -> new Sent());
            s.packets++;
            s.bytes += bytes;
            s.wire += wire;
        } catch (RuntimeException e) {
            sent.computeIfAbsent("unweighed " + name, k -> new Sent()).packets++;
        } finally {
            buf.release();
        }
    }

    /** What has gone out since this was last asked, by kind of packet. */
    Map<String, Sent> take() {
        try {
            return scales.submit(() -> {
                Map<String, Sent> was = sent;
                sent = new HashMap<>();
                return was;
            }).get();
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException(e);
        }
    }
}
