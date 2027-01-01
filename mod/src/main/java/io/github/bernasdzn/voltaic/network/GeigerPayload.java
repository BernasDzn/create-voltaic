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
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What a player's Geiger counter shows.
 *
 * @param rate  how strong it is here, Sv/h
 * @param dose  what its holder has had so far, Sv
 * @param click whether it caught something just now
 */
public record GeigerPayload(double rate, double dose, boolean click) implements CustomPacketPayload {
    public static final Type<GeigerPayload> TYPE = new Type<>(Voltaic.asResource("geiger"));
    public static final StreamCodec<FriendlyByteBuf, GeigerPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.DOUBLE, GeigerPayload::rate,
        ByteBufCodecs.DOUBLE, GeigerPayload::dose,
        ByteBufCodecs.BOOL, GeigerPayload::click,
        GeigerPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(GeigerPayload payload, IPayloadContext context) {
        io.github.bernasdzn.voltaic.client.GeigerHandler.receive(payload);
    }
}
