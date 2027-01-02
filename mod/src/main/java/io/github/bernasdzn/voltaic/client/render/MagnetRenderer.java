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
package io.github.bernasdzn.voltaic.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.content.magnet.AbstractMagnetBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Draws what an electromagnet or lifting magnet holds, flat against its pole face in a 3 by 3 grid, turned to
 * match the way the face points (the same maths as the block's terminals).
 */
public class MagnetRenderer extends SafeBlockEntityRenderer<AbstractMagnetBlockEntity<?>> {
    /** Spacing of the grid, model pixels, and the size of one item. */
    private static final double PITCH = 4.6;
    private static final float ITEM_SCALE = 0.4f;
    /** Grid cell of each slot, filled from the middle outwards so a few items sit centred. */
    private static final int[] CELL = {4, 1, 7, 3, 5, 0, 2, 6, 8};
    /** Just outside the pole face (model y = 0), pixels. */
    private static final double OUTSIDE = -0.3;

    public MagnetRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(AbstractMagnetBlockEntity<?> be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        Direction facing = be.getBlockState().getValue(BlockStateProperties.FACING);
        int outside = be.getLevel() == null ? light
            : LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(facing));
        for (int slot = 0; slot < AbstractMagnetBlockEntity.SLOTS; slot++) {
            ItemStack stack = be.heldItems().getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            int row = CELL[slot] / 3, col = CELL[slot] % 3;
            Vec3 at = Placement.hung(new Vec3(8 + (col - 1) * PITCH, OUTSIDE, 8 + (row - 1) * PITCH).scale(1 / 16.0), facing);
            ms.pushPose();
            ms.translate(at.x, at.y, at.z);
            // an item's face looks along +Z: turn that to the way the pole face points
            ms.mulPose(facing.getRotation());
            ms.mulPose(Axis.XP.rotationDegrees(-90));
            ms.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, outside, overlay,
                ms, buffer, be.getLevel(), (int) be.getBlockPos().asLong() + slot);
            ms.popPose();
        }
    }
}
