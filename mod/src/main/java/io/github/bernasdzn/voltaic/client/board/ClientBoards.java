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
package io.github.bernasdzn.voltaic.client.board;

import io.github.bernasdzn.voltaic.VoltaicSounds;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.network.BoardIndicatorsPayload;
import io.github.bernasdzn.voltaic.network.BoardReadingsPayload;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Client end of {@link BoardIndicatorsPayload} and {@link BoardReadingsPayload}, and the boards' buzzers. */
public final class ClientBoards {
    /** Buzzers sounding, by board position and part. */
    private static final Map<Long, BuzzerSound> SOUNDING = new HashMap<>();

    private ClientBoards() {}

    public static void receive(BoardIndicatorsPayload news) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(news.pos()) instanceof CircuitBoardBlockEntity be) {
            be.receive(news);
            sound(be);
        }
    }

    public static void receive(BoardReadingsPayload news) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(news.pos()) instanceof CircuitBoardBlockEntity be) {
            be.receive(news);
        }
    }

    /** Starts the tone of every buzzer on the board that sounds and isn't heard yet. */
    public static void sound(CircuitBoardBlockEntity be) {
        BoardDesign d = be.design();
        if (d == null) {
            return;
        }
        var sounds = Minecraft.getInstance().getSoundManager();
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() != BoardDesign.Kind.BUZZER || be.indicator(i, 0) < 0.02f || be.partFailed(i)) {
                continue;
            }
            long key = be.getBlockPos().asLong() * 64 + i;
            BuzzerSound playing = SOUNDING.get(key);
            if (playing == null || !sounds.isActive(playing)) {
                BuzzerSound s = new BuzzerSound(be.getBlockPos(), i);
                SOUNDING.put(key, s);
                sounds.play(s);
            }
        }
        SOUNDING.values().removeIf(BuzzerSound::isStopped);
    }

    /** A buzzer's tone: as loud as it buzzes, pitched to its note, until it falls quiet. */
    static final class BuzzerSound extends AbstractTickableSoundInstance {
        private final BlockPos pos;
        private final int part;
        private int quiet;

        BuzzerSound(BlockPos pos, int part) {
            super(VoltaicSounds.BUZZER.get(), SoundSource.BLOCKS, RandomSource.create());
            this.pos = pos;
            this.part = part;
            this.looping = true;
            this.delay = 0;
            this.x = pos.getX() + 0.5;
            this.y = pos.getY() + 0.5;
            this.z = pos.getZ() + 0.5;
            this.volume = 0.01f;
            update();
        }

        @Override
        public void tick() {
            update();
        }

        private void update() {
            var level = Minecraft.getInstance().level;
            if (level == null || !(level.getBlockEntity(pos) instanceof CircuitBoardBlockEntity be) || be.design() == null
                || part >= be.design().parts().size() || be.design().parts().get(part).kind() != BoardDesign.Kind.BUZZER
                || be.partFailed(part)) {
                stop();
                return;
            }
            float a = be.indicator(part, 0);
            double hz = be.indicator(part, 1) * 1000.0;
            if (a < 0.02f || hz <= 0) {
                volume = 0;
                if (++quiet > 10) {
                    stop();
                }
                return;
            }
            quiet = 0;
            volume = 0.1f + 0.5f * Math.min(1, a);
            pitch = (float) Math.max(0.5, Math.min(2.0, hz / VoltaicSounds.BUZZER_BASE_HZ));
        }
    }
}
