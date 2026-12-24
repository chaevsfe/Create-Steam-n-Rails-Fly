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
import com.railwayteam.railways.content.animated_flywheel.FlywheelMovementBehaviour;
import com.zurrtum.create.api.behaviour.movement.MovementBehaviour;
import com.zurrtum.create.client.content.contraptions.render.ClientContraption;
import com.zurrtum.create.content.contraptions.Contraption;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ClientContraption.class, remap = false)
public class MixinClientContraptionFlywheel {
    @Shadow
    @Final
    protected Contraption contraption;

    @WrapOperation(
        method = "setupRenderLevelAndRenderedBlockEntities",
        at = @At(
            value = "INVOKE",
            target = "Lcom/zurrtum/create/api/behaviour/movement/MovementBehaviour;disableBlockEntityRendering()Z"
        )
    )
    private boolean railways$keepFlywheelWithoutActor(
        MovementBehaviour behaviour,
        Operation<Boolean> original,
        @Local StructureBlockInfo info
    ) {
        if (behaviour instanceof FlywheelMovementBehaviour && contraption.getActorAt(info.pos()) == null)
            return false;
        return original.call(behaviour);
    }
}
