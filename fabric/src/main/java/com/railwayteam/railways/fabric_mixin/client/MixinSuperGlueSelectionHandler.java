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

import com.zurrtum.create.client.AllSpecialTextures;
import com.zurrtum.create.client.catnip.outliner.Outliner;
import com.zurrtum.create.client.content.contraptions.glue.SuperGlueSelectionHandler;
import com.zurrtum.create.content.contraptions.glue.SuperGlueSelectionHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Mixin(value = SuperGlueSelectionHandler.class, remap = false)
public class MixinSuperGlueSelectionHandler {
    @Unique
    private static final int railways$CONTROL_HIGHLIGHT = 0x41bdc6;

    @Shadow
    @Final
    private Object clusterOutlineSlot;

    @Shadow
    private int clusterCooldown;

    @Shadow
    private @Nullable BlockPos hoveredPos;

    @Inject(method = "tick", at = {@At(value = "RETURN", ordinal = 4), @At("TAIL")})
    private void railways$highlightGlueGroup(Minecraft mc, CallbackInfo ci) {
        if (!mc.options.keySprint.isDown())
            return;

        Set<BlockPos> cluster = SuperGlueSelectionHelper.searchGlueGroup(mc.level, hoveredPos, hoveredPos, true);
        if (cluster == null)
            return;

        Outliner.getInstance().showCluster(clusterOutlineSlot, cluster)
            .colored(railways$CONTROL_HIGHLIGHT)
            .withFaceTextures(AllSpecialTextures.GLUE, AllSpecialTextures.HIGHLIGHT_CHECKERED)
            .disableLineNormals()
            .lineWidth(1 / 24f);
        clusterCooldown = 10;
    }
}
