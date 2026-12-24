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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.railwayteam.railways.config.CRConfigs;
import com.zurrtum.create.client.content.contraptions.ContraptionHandlerClient;
import com.zurrtum.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ContraptionHandlerClient.class, remap = false)
public class MixinContraptionHandlerClient {
    @WrapOperation(
        method = "handleSpecialInteractions",
        at = @At(
            value = "INVOKE",
            target = "Lcom/zurrtum/create/client/content/trains/entity/TrainRelocatorClient;carriageWrenched(Lnet/minecraft/world/phys/Vec3;Lcom/zurrtum/create/content/trains/entity/CarriageContraptionEntity;)Z"
        )
    )
    private static boolean railways$shadowRealmShortcut(
        Vec3 origin,
        CarriageContraptionEntity entity,
        Operation<Boolean> original,
        @Local(argsOnly = true) Player player,
        @Local(argsOnly = true) InteractionHand hand
    ) {
        if (!player.isShiftKeyDown())
            return original.call(origin, entity);

        CustomData data = player.getItemInHand(hand).getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        boolean shadowHammer = data.copyTag().getBooleanOr("ShadowHammer", false);
        if (!shadowHammer && !(player.isCreative() && CRConfigs.client().universalShadowWrench.get()))
            return original.call(origin, entity);

        Minecraft mc = Minecraft.getInstance();
        mc.gui.setScreen(new ChatScreen("/snr shadow_realm banish " + entity.trainId + " ", false));
        return true;
    }
}
