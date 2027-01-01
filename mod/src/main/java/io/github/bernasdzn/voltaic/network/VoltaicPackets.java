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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = Voltaic.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class VoltaicPackets {
    private VoltaicPackets() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("15")
            .playToClient(CableSyncPayload.TYPE, CableSyncPayload.CODEC, CableSyncPayload::handleClient)
            .playToClient(CableNewsPayload.TYPE, CableNewsPayload.CODEC, CableNewsPayload::handleClient)
            .playToClient(CableHeatPayload.TYPE, CableHeatPayload.CODEC, CableHeatPayload::handleClient)
            .playToServer(DraftingTablePayload.TYPE, DraftingTablePayload.CODEC, DraftingTablePayload::handleServer)
            .playToClient(ScopeDataPayload.TYPE, ScopeDataPayload.CODEC, ScopeDataPayload::handleClient)
            .playToClient(BoardIndicatorsPayload.TYPE, BoardIndicatorsPayload.CODEC, BoardIndicatorsPayload::handleClient)
            .playToClient(BoardReadingsPayload.TYPE, BoardReadingsPayload.CODEC, BoardReadingsPayload::handleClient)
            .playToClient(SoundStreamPayload.TYPE, SoundStreamPayload.CODEC, SoundStreamPayload::handleClient)
            .playToClient(EarsPayload.TYPE, EarsPayload.CODEC, EarsPayload::handleClient)
            .playToClient(ListenPayload.TYPE, ListenPayload.CODEC, ListenPayload::handleClient)
            .playToServer(OverheardPayload.TYPE, OverheardPayload.CODEC, OverheardPayload::handleServer)
            .playToServer(ScopeActionPayload.TYPE, ScopeActionPayload.CODEC, ScopeActionPayload::handleServer)
            .playToServer(CreativeSourcePayload.TYPE, CreativeSourcePayload.CODEC, CreativeSourcePayload::handleServer)
            .playToServer(TapePunchPayload.TYPE, TapePunchPayload.CODEC, TapePunchPayload::handleServer)
            .playToServer(RomEditPayload.TYPE, RomEditPayload.CODEC, RomEditPayload::handleServer)
            .playToServer(ChipBurnPayload.TYPE, ChipBurnPayload.CODEC, ChipBurnPayload::handleServer)
            .playToServer(ChipAskPayload.TYPE, ChipAskPayload.CODEC, ChipAskPayload::handleServer)
            .playToClient(ChipStatePayload.TYPE, ChipStatePayload.CODEC, ChipStatePayload::handleClient)
            .playToServer(TerminalUsePayload.TYPE, TerminalUsePayload.CODEC, TerminalUsePayload::handleServer)
            .playToServer(WireCutPayload.TYPE, WireCutPayload.CODEC, WireCutPayload::handleServer)
            .playToServer(MeterAskPayload.TYPE, MeterAskPayload.CODEC, MeterAskPayload::handleServer)
            .playToClient(MeterReadingPayload.TYPE, MeterReadingPayload.CODEC, MeterReadingPayload::handleClient)
            .playToClient(GeigerPayload.TYPE, GeigerPayload.CODEC, GeigerPayload::handleClient)
            .playToServer(TunePayload.TYPE, TunePayload.CODEC, TunePayload::handleServer)
            .playToClient(LedScreenPayload.TYPE, LedScreenPayload.CODEC, LedScreenPayload::handleClient)
            .playToServer(KeyboardPayload.TYPE, KeyboardPayload.CODEC, KeyboardPayload::handleServer)
            .playToServer(RepairPayPayload.TYPE, RepairPayPayload.CODEC, RepairPayPayload::handleServer)
            .playToServer(ChallengeAskPayload.TYPE, ChallengeAskPayload.CODEC, ChallengeAskPayload::handleServer)
            .playToClient(ChallengeNewsPayload.TYPE, ChallengeNewsPayload.CODEC, ChallengeNewsPayload::handleClient)
            .playToClient(ChallengeStandingPayload.TYPE, ChallengeStandingPayload.CODEC, ChallengeStandingPayload::handleClient)
            .playToClient(LookAskPayload.TYPE, LookAskPayload.CODEC, LookAskPayload::handleClient)
            .playToServer(LookTellPayload.TYPE, LookTellPayload.CODEC, LookTellPayload::handleServer)
            .playToClient(TelevisionPicturePayload.TYPE, TelevisionPicturePayload.CODEC, TelevisionPicturePayload::handleClient)
            .playToClient(ControlNewsPayload.TYPE, ControlNewsPayload.CODEC, ControlNewsPayload::handleClient)
            .playToServer(ControlOrderPayload.TYPE, ControlOrderPayload.CODEC, ControlOrderPayload::handleServer)
            .playToServer(ReactorOrderPayload.TYPE, ReactorOrderPayload.CODEC, ReactorOrderPayload::handleServer);
    }
}
