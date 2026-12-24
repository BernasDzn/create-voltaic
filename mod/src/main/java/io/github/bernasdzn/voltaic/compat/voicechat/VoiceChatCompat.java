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
package io.github.bernasdzn.voltaic.compat.voicechat;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.ServerPlayer;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.board.BoardSounds;
import io.github.bernasdzn.voltaic.sound.Voices;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;

/**
 * With the mod Simple Voice Chat installed, players' own voices reach the microphones on boards. That mod
 * finds and loads this class; without it nothing does. Every word a player says goes to the server, also in
 * single player and with nobody else to hear it.
 */
@ForgeVoicechatPlugin
public class VoiceChatCompat implements VoicechatPlugin {
    private VoicechatApi api;
    private final Map<UUID, OpusDecoder> decoders = new HashMap<>();

    @Override
    public String getPluginId() {
        return Voltaic.MOD_ID;
    }

    @Override
    public void initialize(VoicechatApi api) {
        this.api = api;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, this::spoke);
        registration.registerEvent(PlayerDisconnectedEvent.class, event -> forget(event.getPlayerUuid()));
    }

    private synchronized void spoke(MicrophonePacketEvent event) {
        if (event.getSenderConnection() == null) {
            return;
        }
        ServerPlayer speaker = event.getSenderConnection().getPlayer();
        UUID who = speaker.getUuid();
        byte[] sound = event.getPacket().getOpusEncodedData();
        if (sound.length == 0 || !BoardSounds.anyMicrophones()) { // an empty packet ends every sentence
            forget(who);
            return;
        }
        short[] samples = decoders.computeIfAbsent(who, id -> api.createDecoder()).decode(sound);
        if (samples != null && speaker.getPlayer() instanceof Player player) {
            Voices.spoke(who, () -> mouth(player), samples, event.getPacket().isWhispering());
        }
    }

    private static Voices.Mouth mouth(Player player) {
        return player.isRemoved() || player.isSpectator() || !(player.level() instanceof net.minecraft.server.level.ServerLevel level)
            ? null : new Voices.Mouth(level, player.getEyePosition());
    }

    private synchronized void forget(UUID who) {
        OpusDecoder decoder = decoders.remove(who);
        if (decoder != null) {
            decoder.close();
        }
        Voices.fellSilent(who);
    }
}
