/*
 * Steam 'n' Rails
 * Copyright (c) 2026 The Railways Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.railwayteam.railways.content.custom_tracks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.railwayteam.railways.util.CustomTrackOverlayRendering;
import com.zurrtum.create.catnip.math.AngleHelper;
import com.zurrtum.create.client.catnip.render.SuperByteBufferRenderState;
import com.zurrtum.create.client.content.trains.track.StandardTrackBlockRenderer.StandardTrackAssemblyRenderState;
import com.zurrtum.create.client.content.trains.track.TrackBlockRenderState;
import com.zurrtum.create.client.flywheel.lib.transform.TransformStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public record TrackAssemblyOverlay(Vec3 offset, Direction direction, SuperByteBufferRenderState[] states, double[] lifts)
    implements TrackBlockRenderState {

    public static TrackBlockRenderState of(StandardTrackAssemblyRenderState state, Level level, BlockPos start, Direction direction) {
        double[] lifts = new double[state.states.length];
        boolean lifted = false;
        BlockPos.MutableBlockPos pos = start.mutable();
        for (int i = 0; i < lifts.length; i++) {
            pos.move(direction);
            lifts[i] = CustomTrackOverlayRendering.getOverlayShift(level, pos, level.getBlockState(pos), null).y;
            lifted |= lifts[i] != 0;
        }
        return lifted ? new TrackAssemblyOverlay(state.offset, direction, state.states, lifts) : state;
    }

    @Override
    public void submit(PoseStack ms, SubmitNodeCollector queue) {
        ms.pushPose();
        TransformStack.of(ms)
            .translate(offset)
            .rotateYCentered(AngleHelper.rad(AngleHelper.horizontalAngle(direction)));
        for (int i = 0; i < states.length; i++) {
            ms.translate(0, 0, 1);
            if (states[i] == null)
                continue;
            ms.pushPose();
            ms.translate(0, lifts[i], 0);
            states[i].submit(ms, queue);
            ms.popPose();
        }
        ms.popPose();
    }
}
