/*
 * Steam 'n' Rails
 * Copyright (c) 2022-2026 The Railways Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.railwayteam.railways.content.switches;

import com.mojang.blaze3d.vertex.PoseStack;
import com.railwayteam.railways.registry.CRIcons;
import com.zurrtum.create.api.behaviour.BlockEntityBehaviour;
import com.zurrtum.create.catnip.math.AngleHelper;
import com.zurrtum.create.catnip.math.VecHelper;
import com.zurrtum.create.client.flywheel.lib.transform.TransformStack;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.zurrtum.create.client.foundation.gui.AllIcons;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

@Environment(EnvType.CLIENT)
final class TrackSwitchModeScrollOptionBehaviour extends ScrollOptionBehaviour<TrackSwitchBlockEntity.AutoMode> {
    private static final AutoModeOption[] OPTIONS = AutoModeOption.values();

    private TrackSwitchModeScrollOptionBehaviour(TrackSwitchBlockEntity blockEntity) {
        super(
            AutoModeOption.class,
            mode -> OPTIONS[mode.ordinal()],
            Component.translatable("railways.switch.auto_mode"),
            blockEntity,
            new SwitchValueBoxTransform()
        );
        needsWrench = true;
        behaviour = blockEntity.autoMode;
    }

    static BlockEntityBehaviour<?> create(TrackSwitchBlockEntity blockEntity) {
        return new TrackSwitchModeScrollOptionBehaviour(blockEntity);
    }

    private enum AutoModeOption implements INamedIconOptions {
        MANUAL_ONLY(CRIcons.I_SWITCH_MANUAL),
        AUTO(CRIcons.I_SWITCH_AUTO);

        private final AllIcons icon;

        AutoModeOption(AllIcons icon) {
            this.icon = icon;
        }

        @Override
        public AllIcons getIcon() {
            return icon;
        }

        @Override
        public String getTranslationKey() {
            return "create.railways.switch.auto_mode." + name().toLowerCase(Locale.ROOT);
        }
    }

    private static class SwitchValueBoxTransform extends ValueBoxTransform {
        @Override
        public Vec3 getLocalOffset(BlockState state) {
            Vec3 base = new Vec3(12 / 16.0, 4.5 / 16.0, 4 / 16.0);
            return VecHelper.rotateCentered(base, AngleHelper.horizontalAngle(state.getValue(FACING)), Direction.Axis.Y);
        }

        @Override
        public void rotate(BlockState state, PoseStack ms) {
            TransformStack.of(ms)
                .rotateYDegrees(AngleHelper.horizontalAngle(state.getValue(FACING)) - 90)
                .rotateXDegrees(90);
        }

        @Override
        public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 localHit) {
            return localHit.distanceTo(getLocalOffset(state)) < scale / 3;
        }
    }
}
