/*
 * Steam 'n' Rails
 * Copyright (c) 2026 The Railways Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.railwayteam.railways.fabric_mixin.client;

import com.railwayteam.railways.Railways;
import com.railwayteam.railways.content.palettes.PalettesColor;
import com.railwayteam.railways.content.palettes.painting.PaintPitcherItem;
import com.zurrtum.create.client.content.equipment.potatoCannon.PotatoProjectileRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = PotatoProjectileRenderer.class, remap = false)
public class MixinPotatoProjectileRenderer {
    @ModifyArg(
        method = "extractRenderState(Lcom/zurrtum/create/content/equipment/potatoCannon/PotatoProjectileEntity;Lcom/zurrtum/create/client/content/equipment/potatoCannon/PotatoProjectileRenderer$PotatoProjectileState;F)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemModelResolver;appendItemLayers(Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/ItemOwner;I)V"
        )
    )
    private ItemStack railways$renderPaintBlob(ItemStack stack) {
        if (!(stack.getItem() instanceof PaintPitcherItem pitcher))
            return stack;
        PalettesColor color = pitcher.getColor();
        ItemStack blob = stack.copy();
        blob.set(DataComponents.ITEM_MODEL, Railways.asResource("paint_blob/" + (color == null ? "sand" : color.getSerializedName())));
        return blob;
    }
}
