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
package io.github.bernasdzn.voltaic.client;

import io.github.bernasdzn.voltaic.client.guide.GuideClient;
import io.github.bernasdzn.voltaic.client.render.CableRenderer;
import io.github.bernasdzn.voltaic.client.render.board.BoardModel;
import io.github.bernasdzn.voltaic.client.render.board.BoardModels;
import io.github.bernasdzn.voltaic.client.render.board.BoardRenderTypes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

/** Client-only setup, called from the mod constructor on the physical client. */
public final class VoltaicClient {
    private VoltaicClient() {}

    public static void onCtorClient(IEventBus modEventBus) {
        VoltaicPartialModels.init();
        BoardModels.init();
        BoardModel.init(modEventBus);
        BoardRenderTypes.init(modEventBus);
        net.createmod.ponder.foundation.PonderIndex.addPlugin(new io.github.bernasdzn.voltaic.client.ponder.VoltaicPonderPlugin());
        NeoForge.EVENT_BUS.addListener(CableRenderer::onRenderLevel);
        NeoForge.EVENT_BUS.addListener(VoltaicClient::onLogout);
        io.github.bernasdzn.voltaic.client.tesla.TubeColours.init(modEventBus);
        TuningHandler.init();
        io.github.bernasdzn.voltaic.client.control.BoardTouch.init();
        ConnectingHandler.init();
        MultimeterHandler.init();
        GeigerHandler.init();
        modEventBus.addListener(VoltaicClient::onLayers);
        GuideClient.init(modEventBus);
    }

    private static void onLayers(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) {
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR,
            io.github.bernasdzn.voltaic.Voltaic.asResource("tuning"), TuningHandler::render);
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR,
            io.github.bernasdzn.voltaic.Voltaic.asResource("connecting"), HintPanel::render);
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR,
            io.github.bernasdzn.voltaic.Voltaic.asResource("multimeter"), MultimeterHandler::render);
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR,
            io.github.bernasdzn.voltaic.Voltaic.asResource("geiger_counter"), GeigerHandler::render);
        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR,
            io.github.bernasdzn.voltaic.Voltaic.asResource("challenge"), ClientChallenges::render);
    }

    private static void onLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        ClientCables.set(java.util.List.of());
        ClientChallenges.clear();
    }
}
