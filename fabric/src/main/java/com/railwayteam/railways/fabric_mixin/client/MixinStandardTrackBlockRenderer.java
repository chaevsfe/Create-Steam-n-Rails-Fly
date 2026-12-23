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
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.railwayteam.railways.content.custom_tracks.TrackAssemblyOverlay;
import com.railwayteam.railways.content.custom_tracks.phantom.PhantomTrackOverlays;
import com.railwayteam.railways.registry.CRBlockPartials;
import com.railwayteam.railways.util.CustomTrackOverlayRendering;
import com.zurrtum.create.client.content.trains.track.StandardTrackBlockRenderer;
import com.zurrtum.create.client.content.trains.track.StandardTrackBlockRenderer.StandardTrackAssemblyRenderState;
import com.zurrtum.create.client.content.trains.track.TrackBlockRenderState;
import com.zurrtum.create.client.flywheel.lib.model.baked.PartialModel;
import com.zurrtum.create.client.flywheel.lib.transform.Affine;
import com.zurrtum.create.content.trains.station.StationBlockEntity;
import com.zurrtum.create.content.trains.track.TrackTargetingBehaviour.RenderedTrackOverlayType;
import com.zurrtum.create.infrastructure.component.BezierTrackPointLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = StandardTrackBlockRenderer.class, remap = false)
public abstract class MixinStandardTrackBlockRenderer {
    @Inject(method = "prepareTrackOverlay", at = @At("HEAD"), cancellable = true)
    private void railways$hideOverlayOnInvisiblePhantom(Affine<?> affine, BlockGetter world, BlockPos pos, BlockState state,
                                                        BezierTrackPointLocation bezierPoint, AxisDirection direction,
                                                        RenderedTrackOverlayType type, CallbackInfo ci) {
        if (PhantomTrackOverlays.isHidden(world, pos, state, bezierPoint)) {
            affine.scale(0);
            ci.cancel();
            return;
        }
        affine.translate(CustomTrackOverlayRendering.getOverlayShift(world, pos, state, bezierPoint));
    }

    @Inject(method = "getRenderState", at = @At("HEAD"), cancellable = true)
    private void railways$skipOverlayOnInvisiblePhantom(Level level, Vec3 offset, BlockState state, BlockPos pos,
                                                        AxisDirection direction, BezierTrackPointLocation bezierPoint,
                                                        RenderedTrackOverlayType type, float scale,
                                                        CallbackInfoReturnable<TrackBlockRenderState> cir) {
        if (PhantomTrackOverlays.isHidden(level, pos, state, bezierPoint))
            cir.setReturnValue(PhantomTrackOverlays.EMPTY);
    }

    @ModifyVariable(method = "getRenderState", at = @At("HEAD"), argsOnly = true)
    private Vec3 railways$liftOverlay(Vec3 offset, Level level, Vec3 ignored, BlockState state, BlockPos pos,
                                      AxisDirection direction, BezierTrackPointLocation bezierPoint) {
        return offset.add(CustomTrackOverlayRendering.getOverlayShift(level, pos, state, bezierPoint));
    }

    @ModifyExpressionValue(
        method = "getAssemblyRenderState",
        at = @At(
            value = "FIELD",
            target = "Lcom/zurrtum/create/client/AllPartialModels;TRACK_ASSEMBLING_OVERLAY:Lcom/zurrtum/create/client/flywheel/lib/model/baked/PartialModel;"
        )
    )
    private PartialModel railways$useMonorailAssemblyOverlay(PartialModel original, @Local(argsOnly = true) BlockState state) {
        return CustomTrackOverlayRendering.isMonorail(state) ? CRBlockPartials.MONORAIL_TRACK_ASSEMBLING_OVERLAY : original;
    }

    @ModifyReturnValue(method = "getAssemblyRenderState", at = @At("RETURN"))
    private TrackBlockRenderState railways$liftAssemblyOverlay(TrackBlockRenderState original, StationBlockEntity station,
                                                               Vec3 offset, Level level, BlockPos pos) {
        return original instanceof StandardTrackAssemblyRenderState state
            ? TrackAssemblyOverlay.of(state, level, pos, station.assemblyDirection)
            : original;
    }
}
