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
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * What a player's multimeter reads. Any of the numbers can be NaN: there is nothing to read there.
 *
 * @param title what it reads, empty when it reads between its leads
 * @param hertz the frequency, 0 for direct current
 */
public record MeterReadingPayload(Component title, double volts, double amps, double watts, double hertz, List<Row> rows)
    implements CustomPacketPayload {
    /** How a line is meant: plain, good to know, or mind this. */
    public static final byte PLAIN = 0, WARN = 1, BAD = 2;

    /** Something else worth knowing about the block: "Charge", "82 %". */
    public record Row(Component label, String value, byte tone) {
        static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.composite(
            ComponentSerialization.STREAM_CODEC, Row::label,
            ByteBufCodecs.STRING_UTF8, Row::value,
            ByteBufCodecs.BYTE, Row::tone,
            Row::new);
    }

    public static final Type<MeterReadingPayload> TYPE = new Type<>(Voltaic.asResource("meter_reading"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MeterReadingPayload> CODEC = StreamCodec.composite(
        ComponentSerialization.STREAM_CODEC, MeterReadingPayload::title,
        ByteBufCodecs.DOUBLE, MeterReadingPayload::volts,
        ByteBufCodecs.DOUBLE, MeterReadingPayload::amps,
        ByteBufCodecs.DOUBLE, MeterReadingPayload::watts,
        ByteBufCodecs.DOUBLE, MeterReadingPayload::hertz,
        Row.CODEC.apply(ByteBufCodecs.list()), MeterReadingPayload::rows,
        MeterReadingPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(MeterReadingPayload payload, IPayloadContext context) {
        io.github.bernasdzn.voltaic.client.MultimeterHandler.receive(payload);
    }
}
