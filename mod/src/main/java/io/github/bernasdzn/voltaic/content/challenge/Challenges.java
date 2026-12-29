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
package io.github.bernasdzn.voltaic.content.challenge;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.network.ChallengeNewsPayload;
import io.github.bernasdzn.voltaic.network.ChallengeStandingPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Who is at which challenge. A player's circuits are looked at only for the challenge they keep on screen and the one
 * whose page they have open. What they have done is in their advancements.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID)
public final class Challenges {
    /** Ticks between two looks at the circuits. */
    static final int LOOK = 2;
    /** Ticks after which a page counts as closed if its reader's game doesn't ask again. */
    private static final int READING = 60;
    /** Ticks between two times that only the numbers have changed. */
    private static final int NUMBERS = 6;
    private static final String FOLLOWED = "voltaic_challenge";
    private static final ResourceLocation ROOT = Voltaic.asResource("challenges/root");

    private static final class Seat {
        @Nullable
        Attempt followed, read;
        long readUntil;
        final Map<String, ChallengeNewsPayload> sent = new HashMap<>();
        final Map<String, Long> sentAt = new HashMap<>();
    }

    private static final Map<UUID, Seat> SEATS = new HashMap<>();
    /** Called at the moment in a tick when the circuits can be read, for tests. */
    private static final List<Consumer<LevelGrid>> ONLOOKERS = new ArrayList<>();

    private Challenges() {}

    /** The grid stands still for a moment: looks at what the players here have built. */
    public static void look(ServerLevel level, LevelGrid grid) {
        if (level.getGameTime() % LOOK != 0) {
            return;
        }
        List.copyOf(ONLOOKERS).forEach(o -> o.accept(grid));
        if (SEATS.isEmpty()) {
            return;
        }
        for (ServerPlayer player : List.copyOf(level.players())) {
            Seat seat = SEATS.get(player.getUUID());
            if (seat == null) {
                continue;
            }
            if (seat.read != null && level.getGameTime() > seat.readUntil) {
                seat.read = null;
            }
            if (seat.followed != null) {
                look(player, seat, seat.followed, grid);
            }
            if (seat.read != null && seat.read != seat.followed) {
                look(player, seat, seat.read, grid);
            }
        }
    }

    private static void look(ServerPlayer player, Seat seat, Attempt at, LevelGrid grid) {
        String id = at.challenge.id();
        Marks marks = at.look(player.serverLevel(), grid, player.position(), player);
        if (at.done()) {
            finish(player, at.challenge);
            return;
        }
        ChallengeNewsPayload news = new ChallengeNewsPayload(id, marks.bits(), marks.readings()), last = seat.sent.get(id);
        long now = player.level().getGameTime(), ago = now - seat.sentAt.getOrDefault(id, -100L);
        if (last == null || last.held() != news.held() || !last.equals(news) && ago >= NUMBERS) {
            seat.sent.put(id, news);
            seat.sentAt.put(id, now);
            PacketDistributor.sendToPlayer(player, news);
        }
    }

    /** Calls {@code o} every {@link #LOOK} ticks of each dimension, when its circuits can be read. */
    public static void watch(Consumer<LevelGrid> o) {
        ONLOOKERS.add(o);
    }

    public static void unwatch(Consumer<LevelGrid> o) {
        ONLOOKERS.remove(o);
    }

    // ---- what is done ------------------------------------------------------------------------------

    /** Ticks it off for good. */
    public static void finish(ServerPlayer player, Challenge challenge) {
        award(player, ROOT);
        award(player, challenge.advancement());
        Seat seat = SEATS.get(player.getUUID());
        if (seat != null) {
            seat.read = seat.read != null && seat.read.challenge == challenge ? null : seat.read;
            if (seat.followed != null && seat.followed.challenge == challenge) {
                follow(player, null);
                return;
            }
        }
        standing(player);
    }

    private static void award(ServerPlayer player, ResourceLocation id) {
        AdvancementHolder a = player.server.getAdvancements().get(id);
        if (a == null) {
            Voltaic.LOGGER.warn("There is no advancement {}: this challenge can't be ticked off", id);
            return;
        }
        AdvancementProgress p = player.getAdvancements().getOrStartProgress(a);
        for (String criterion : p.getRemainingCriteria()) {
            player.getAdvancements().award(a, criterion);
        }
    }

    public static boolean isDone(ServerPlayer player, Challenge challenge) {
        AdvancementHolder a = player.server.getAdvancements().get(challenge.advancement());
        return a != null && player.getAdvancements().getOrStartProgress(a).isDone();
    }

    /** Tells a player's game what they have done and what they keep on screen. */
    private static void standing(ServerPlayer player) {
        Set<String> done = new HashSet<>();
        for (Challenge c : Challenge.ALL) {
            if (isDone(player, c)) {
                done.add(c.id());
            }
        }
        Seat seat = SEATS.get(player.getUUID());
        String followed = seat == null || seat.followed == null ? "" : seat.followed.challenge.id();
        PacketDistributor.sendToPlayer(player, new ChallengeStandingPayload(List.copyOf(done), followed));
    }

    // ---- what is looked at -------------------------------------------------------------------------

    /** The player has a challenge's page open; their game says so again every second or two. */
    public static void read(ServerPlayer player, Challenge challenge) {
        if (isDone(player, challenge)) {
            return;
        }
        Seat seat = SEATS.computeIfAbsent(player.getUUID(), u -> new Seat());
        if (seat.read == null || seat.read.challenge != challenge) {
            boolean same = seat.followed != null && seat.followed.challenge == challenge;
            seat.read = same ? seat.followed : new Attempt(challenge);
            seat.sent.remove(challenge.id());
        }
        seat.readUntil = player.level().getGameTime() + READING;
    }

    /** Keeps a challenge on the player's screen, or nothing. */
    public static void follow(ServerPlayer player, @Nullable Challenge challenge) {
        if (challenge != null && isDone(player, challenge)) {
            challenge = null;
        }
        Seat seat = SEATS.computeIfAbsent(player.getUUID(), u -> new Seat());
        // (what its open page has seen so far counts)
        seat.followed = challenge == null ? null : seat.read != null && seat.read.challenge == challenge ? seat.read : new Attempt(challenge);
        seat.sent.clear();
        CompoundTag data = player.getPersistentData();
        CompoundTag kept = data.getCompound(Player.PERSISTED_NBT_TAG);
        kept.putString(FOLLOWED, challenge == null ? "" : challenge.id());
        data.put(Player.PERSISTED_NBT_TAG, kept);
        standing(player);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            follow(player, Challenge.get(player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getString(FOLLOWED)));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SEATS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SEATS.clear();
        ONLOOKERS.clear();
    }
}
