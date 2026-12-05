/*
 * Steam 'n' Rails
 * Copyright (c) 2022-2025 The Railways Team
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

package com.railwayteam.railways.content.custom_bogeys.blocks.base.be;

import com.railwayteam.railways.content.custom_bogeys.blocks.base.CRBogeyBlock;
import com.railwayteam.railways.registry.CRBogeyStyles;
import com.zurrtum.create.AllBogeyStyles;
import com.zurrtum.create.content.trains.bogey.AbstractBogeyBlock;
import com.zurrtum.create.content.trains.bogey.AbstractBogeyBlockEntity;
import com.zurrtum.create.content.trains.bogey.BogeyStyle;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

public class CRBogeyBlockEntity extends AbstractBogeyBlockEntity {
    public CRBogeyBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }
    public BogeyStyle getDefaultStyle() {
        if (getBlockState().getBlock() instanceof CRBogeyBlock bogeyBlock)
            return bogeyBlock.getDefaultStyle();
        return CRBogeyStyles.SINGLEAXLE;
    }

    @Override
    protected void loadAdditional(ValueInput view) {
        super.loadAdditional(view);
        resetUnusableStyle(this);
    }

    public static void resetUnusableStyle(AbstractBogeyBlockEntity bogey) {
        CompoundTag data = bogey.getBogeyData();
        Identifier id = data.getString(BOGEY_STYLE_KEY).map(Identifier::tryParse).orElse(null);
        if (id == null || !fitsBlock(bogey, AllBogeyStyles.BOGEY_STYLES.get(id)))
            data.store(BOGEY_STYLE_KEY, Identifier.CODEC, bogey.getDefaultStyle().id);
    }

    private static boolean fitsBlock(AbstractBogeyBlockEntity bogey, BogeyStyle style) {
        return style == null || !(bogey.getBlockState().getBlock() instanceof AbstractBogeyBlock<?> block)
            || style.validSizes().contains(block.getSize());
    }
}
