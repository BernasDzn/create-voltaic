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
package io.github.bernasdzn.voltaic;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class VoltaicSounds {
    private static final DeferredRegister<SoundEvent> REGISTER = DeferredRegister.create(Registries.SOUND_EVENT, Voltaic.MOD_ID);

    /** A board buzzer's tone, a loop at {@link #BUZZER_BASE_HZ}; played pitched to the buzzer's own note. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BUZZER =
        REGISTER.register("board.buzzer", () -> SoundEvent.createVariableRangeEvent(Voltaic.asResource("board.buzzer")));
    public static final double BUZZER_BASE_HZ = 441;
    /**
     * Streams of samples computed by the simulation (see client/sound/ClientSoundStreams):
     * headphones, a board's speaker, a horn loudspeaker, a telephone's receiver and its bell, each carrying its own distance.
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> PHONES_STREAM = event("stream.headphones");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEAKER_STREAM = event("stream.speaker");
    public static final DeferredHolder<SoundEvent, SoundEvent> HORN_STREAM = event("stream.horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> HANDSET_STREAM = event("stream.handset");
    public static final DeferredHolder<SoundEvent, SoundEvent> BELL_STREAM = event("stream.bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> COIL_STREAM = event("stream.tesla_coil");
    public static final DeferredHolder<SoundEvent, SoundEvent> TELEVISION_STREAM = event("stream.television");

    /** A telephone's handset lifted and put back, its dial running back, and the relays and shafts of an exchange. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HANDSET_UP = event("telephone.lift");
    public static final DeferredHolder<SoundEvent, SoundEvent> HANDSET_DOWN = event("telephone.hang_up");
    public static final DeferredHolder<SoundEvent, SoundEvent> DIAL_TICK = event("telephone.dial");
    public static final DeferredHolder<SoundEvent, SoundEvent> RELAY_CLICK = event("exchange.relay");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHAFT_STEP = event("exchange.step");

    /** A maglev train under way; Create plays it round and round, higher the faster it goes. */
    public static final DeferredHolder<SoundEvent, SoundEvent> MAGLEV = event("train.maglev");

    /** What a Geiger counter's tube gives its earphone for one ray. */
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CLICK = event("geiger.click");

    private static DeferredHolder<SoundEvent, SoundEvent> event(String name) {
        return REGISTER.register(name, () -> SoundEvent.createVariableRangeEvent(Voltaic.asResource(name)));
    }

    private VoltaicSounds() {}

    static void register(IEventBus modEventBus) {
        REGISTER.register(modEventBus);
    }
}
