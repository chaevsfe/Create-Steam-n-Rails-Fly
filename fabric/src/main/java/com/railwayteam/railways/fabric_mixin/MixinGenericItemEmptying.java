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

package com.railwayteam.railways.fabric_mixin;

import com.railwayteam.railways.content.palettes.painting.PaintPitcherItem;
import com.zurrtum.create.catnip.data.Pair;
import com.zurrtum.create.content.fluids.transfer.GenericItemEmptying;
import com.zurrtum.create.foundation.fluid.FluidHelper;
import com.zurrtum.create.infrastructure.fluids.BucketFluidInventory;
import com.zurrtum.create.infrastructure.fluids.FluidItemInventory;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndLightGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GenericItemEmptying.class, remap = false)
public abstract class MixinGenericItemEmptying {
    @Inject(
        method = "emptyItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;copyWithCount(I)Lnet/minecraft/world/item/ItemStack;"
        ),
        cancellable = true
    )
    private static void railways$emptyPitcherByTheBucket(BlockAndLightGetter level, ItemStack stack, boolean simulate,
                                                         CallbackInfoReturnable<Pair<FluidStack, ItemStack>> cir) {
        if (!(stack.getItem() instanceof PaintPitcherItem))
            return;

        try (FluidItemInventory pitcher = FluidHelper.getFluidInventory(stack.copyWithCount(1))) {
            if (pitcher == null)
                return;

            FluidStack drained = pitcher.extractAny(BucketFluidInventory.CAPACITY);
            if (drained.isEmpty())
                return;

            if (!simulate)
                stack.shrink(1);
            cir.setReturnValue(Pair.of(drained, pitcher.getContainer()));
        }
    }
}
