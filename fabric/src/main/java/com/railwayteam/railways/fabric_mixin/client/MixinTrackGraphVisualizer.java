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

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.railwayteam.railways.config.CRConfigs;
import com.railwayteam.railways.registry.CRTrackMaterials;
import com.zurrtum.create.client.content.trains.graph.TrackGraphVisualizer;
import com.zurrtum.create.content.trains.graph.TrackEdge;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TrackGraphVisualizer.class, remap = false)
public class MixinTrackGraphVisualizer {
    @Unique
    private static Vec3 railways$addConfiguredOffset(Vec3 vec) {
        return vec.add(0, CRConfigs.client().trackOverlayOffset.get(), 0);
    }

    @ModifyExpressionValue(
        method = "visualiseSignalEdgeGroups",
        at = @At(value = "NEW", target = "(DDD)Lnet/minecraft/world/phys/Vec3;")
    )
    private static Vec3 railways$liftSignalLines(Vec3 original, @Local TrackEdge edge) {
        Vec3 lifted = railways$addConfiguredOffset(original);
        return edge.getTrackMaterial() == CRTrackMaterials.MONORAIL ? lifted.add(0, 1, 0) : lifted;
    }

    @ModifyExpressionValue(
        method = "debugViewGraph",
        at = {
            @At(value = "NEW", target = "(DDD)Lnet/minecraft/world/phys/Vec3;"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;add(DDD)Lnet/minecraft/world/phys/Vec3;")
        }
    )
    private static Vec3 railways$liftDebugLines(Vec3 original) {
        return railways$addConfiguredOffset(original);
    }
}
