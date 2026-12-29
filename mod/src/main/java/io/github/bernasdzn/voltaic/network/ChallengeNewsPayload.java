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
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * How far a player's circuits have got with a challenge.
 *
 * @param held     its steps that hold now, a bit each
 * @param readings what each step reads, "118 V", or empty
 */
public record ChallengeNewsPayload(String id, int held, List<String> readings) implements CustomPacketPayload {
    public static final Type<ChallengeNewsPayload> TYPE = new Type<>(Voltaic.asResource("challenge_news"));
    public static final StreamCodec<FriendlyByteBuf, ChallengeNewsPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, ChallengeNewsPayload::id,
        ByteBufCodecs.VAR_INT, ChallengeNewsPayload::held,
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ChallengeNewsPayload::readings,
        ChallengeNewsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(ChallengeNewsPayload news, IPayloadContext context) {
        io.github.bernasdzn.voltaic.client.ClientChallenges.receive(news);
    }
}
