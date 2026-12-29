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

/** The challenges a player has done, and the one they keep on screen, or empty. */
public record ChallengeStandingPayload(List<String> done, String followed) implements CustomPacketPayload {
    public static final Type<ChallengeStandingPayload> TYPE = new Type<>(Voltaic.asResource("challenge_standing"));
    public static final StreamCodec<FriendlyByteBuf, ChallengeStandingPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ChallengeStandingPayload::done,
        ByteBufCodecs.STRING_UTF8, ChallengeStandingPayload::followed,
        ChallengeStandingPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(ChallengeStandingPayload standing, IPayloadContext context) {
        io.github.bernasdzn.voltaic.client.ClientChallenges.receive(standing);
    }
}
