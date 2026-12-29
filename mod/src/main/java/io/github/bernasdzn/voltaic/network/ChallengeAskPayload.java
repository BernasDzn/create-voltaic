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
package io.github.bernasdzn.voltaic.network;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.challenge.Challenge;
import io.github.bernasdzn.voltaic.content.challenge.Challenges;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Has the server look at the player's circuits for a challenge.
 *
 * @param id   the challenge, or empty to keep none on screen any more
 * @param keep whether to keep it on screen; else its page is open, which the game says again every second or two
 */
public record ChallengeAskPayload(String id, boolean keep) implements CustomPacketPayload {
    public static final Type<ChallengeAskPayload> TYPE = new Type<>(Voltaic.asResource("challenge_ask"));
    public static final StreamCodec<FriendlyByteBuf, ChallengeAskPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(64), ChallengeAskPayload::id,
        ByteBufCodecs.BOOL, ChallengeAskPayload::keep,
        ChallengeAskPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ChallengeAskPayload ask, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        Challenge c = Challenge.get(ask.id());
        if (ask.keep()) {
            Challenges.follow(player, c);
        } else if (c != null) {
            Challenges.read(player, c);
        }
    }
}
