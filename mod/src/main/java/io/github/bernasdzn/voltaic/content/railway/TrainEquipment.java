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
package io.github.bernasdzn.voltaic.content.railway;

import com.simibubi.create.content.trains.entity.CarriageContraption;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * What a carriage has aboard that makes a train electric, looked up when it is assembled and saved with it, as
 * its blocks can't be read while it is in unloaded land.
 *
 * @param pantographs where they stand, in the carriage's own coordinates (its leading bogey is at 0, 0, 0)
 * @param motors      how many traction motors
 * @param blocks      how many blocks it is made of
 * @param yaw         how the carriage's blocks stood when it was assembled (see Create's initial orientation)
 */
public record TrainEquipment(List<BlockPos> pantographs, int motors, int blocks, float yaw) {
    public static final TrainEquipment NONE = new TrainEquipment(List.of(), 0, 0, 0);

    public static TrainEquipment of(CarriageContraption carriage) {
        List<BlockPos> pantographs = new ArrayList<>();
        int motors = 0, blocks = 0;
        for (StructureBlockInfo b : carriage.getBlocks().values()) {
            if (b.state().isAir()) {
                continue;
            }
            blocks++;
            if (VoltaicBlocks.PANTOGRAPH.has(b.state())) {
                pantographs.add(b.pos());
            } else if (VoltaicBlocks.TRACTION_MOTOR.has(b.state())) {
                motors++;
            }
        }
        Direction d = carriage.getAssemblyDirection();
        return new TrainEquipment(List.copyOf(pantographs), motors, blocks, d == null ? 0 : d.getClockWise().toYRot());
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putLongArray("Pantographs", pantographs.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putInt("Motors", motors);
        tag.putInt("Blocks", blocks);
        tag.putFloat("Yaw", yaw);
        return tag;
    }

    public static TrainEquipment read(CompoundTag tag) {
        List<BlockPos> pantographs = new ArrayList<>();
        for (long l : tag.getLongArray("Pantographs")) {
            pantographs.add(BlockPos.of(l));
        }
        return new TrainEquipment(List.copyOf(pantographs), tag.getInt("Motors"), tag.getInt("Blocks"), tag.getFloat("Yaw"));
    }

    /** What a {@link com.simibubi.create.content.trains.entity.Carriage} is given to keep it by. */
    public interface Holder {
        TrainEquipment voltaic$equipment();

        void voltaic$setEquipment(TrainEquipment equipment);
    }
}
