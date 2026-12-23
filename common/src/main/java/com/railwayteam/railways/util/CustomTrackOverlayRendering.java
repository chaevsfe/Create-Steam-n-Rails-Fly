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

package com.railwayteam.railways.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.railwayteam.railways.content.custom_tracks.phantom.PhantomSpriteManager;
import com.railwayteam.railways.mixin_interfaces.IHasTrackCasing;
import com.railwayteam.railways.registry.CRBlockPartials;
import com.railwayteam.railways.registry.CRBlockPartials.TrackCasingSpec;
import com.railwayteam.railways.registry.CRTrackMaterials;
import com.zurrtum.create.client.catnip.render.CachedBuffers;
import com.zurrtum.create.client.catnip.render.SuperByteBufferRenderState;
import com.zurrtum.create.client.content.trains.track.TrackRenderer;
import com.zurrtum.create.client.flywheel.lib.model.baked.PartialModel;
import com.zurrtum.create.client.flywheel.lib.transform.TransformStack;
import com.zurrtum.create.content.trains.track.BezierConnection;
import com.zurrtum.create.content.trains.graph.EdgePointType;
import com.zurrtum.create.content.trains.graph.TrackEdge;
import com.zurrtum.create.content.trains.graph.TrackGraphLocation;
import com.zurrtum.create.content.trains.signal.TrackEdgePoint;
import com.zurrtum.create.content.trains.track.ITrackBlock;
import com.zurrtum.create.content.trains.track.TrackBlock;
import com.zurrtum.create.content.trains.track.TrackBlockEntity;
import com.zurrtum.create.content.trains.track.TrackMaterial;
import com.zurrtum.create.content.trains.track.TrackTargetingBehaviour;
import com.zurrtum.create.infrastructure.component.BezierTrackPointLocation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public class CustomTrackOverlayRendering {
    public static final Map<EdgePointType<?>, PartialModel> CUSTOM_OVERLAYS = new HashMap<>();
    private static final Vec3 MONORAIL_SHIFT = new Vec3(0, 14 / 16f, 0);
    private static final Vec3 LEVEL_CURVE_CASING_SHIFT = new Vec3(0, 1 / 16f, 0);
    private static final Vec3 SLOPED_CURVE_CASING_SHIFT = new Vec3(0, 4 / 16f, 0);

    public static void register(EdgePointType<?> edgePointType, PartialModel model) {
        CUSTOM_OVERLAYS.put(edgePointType, model);
    }

    public static void renderOverlay(LevelAccessor level, BlockPos pos, Direction.AxisDirection direction,
                                     BezierTrackPointLocation bezier, PoseStack ms, SubmitNodeCollector queue,
                                     EdgePointType<?> type, float scale) {
        renderOverlayIfPresent(level, pos, direction, bezier, ms, queue, type, scale);
    }

    public static boolean renderOverlayIfPresent(LevelAccessor level, BlockPos pos, Direction.AxisDirection direction,
                                                 BezierTrackPointLocation bezier, PoseStack ms, SubmitNodeCollector queue,
                                                 EdgePointType<?> type, float scale) {
        PartialModel model = CUSTOM_OVERLAYS.get(type);
        if (model == null)
            return false;
        return renderOverlay(level, pos, direction, bezier, ms, queue, model, scale, false);
    }

    public static void renderOverlay(LevelAccessor level, BlockPos pos, Direction.AxisDirection direction,
                                     BezierTrackPointLocation bezier, PoseStack ms, SubmitNodeCollector queue,
                                     PartialModel model, float scale) {
        renderOverlay(level, pos, direction, bezier, ms, queue, model, scale, false);
    }

    public static boolean renderOverlay(LevelAccessor level, BlockPos pos, Direction.AxisDirection direction,
                                        BezierTrackPointLocation bezier, PoseStack ms, SubmitNodeCollector queue,
                                        PartialModel model, float scale, boolean offsetToSide) {
        BlockState trackState = level.getBlockState(pos);
        return renderOverlay(level, pos, direction, bezier, ms, queue, model, scale, offsetToSide, trackState);
    }

    private static boolean renderOverlay(LevelAccessor level, BlockPos pos, Direction.AxisDirection direction,
                                         BezierTrackPointLocation bezier, PoseStack ms, SubmitNodeCollector queue,
                                         PartialModel model, float scale, boolean offsetToSide, BlockState trackState) {
        if (model == null)
            return false;

        ms.pushPose();
        if (!prepareTrackOverlay(level, pos, trackState, bezier, direction, ms)) {
            ms.popPose();
            return false;
        }

        SuperByteBufferRenderState geometry = CachedBuffers.partial(model, trackState)
            .translate(.5, 0, .5)
            .scale(scale)
            .translate(offsetToSide ? .5 : -.5, 0, -.5)
            .light(LevelRenderer.getLightCoords(level, pos))
            .extractRenderState();
        geometry.submit(ms, queue);
        ms.popPose();
        return true;
    }

    private static boolean prepareTrackOverlay(LevelAccessor level, BlockPos pos, BlockState state,
                                               BezierTrackPointLocation bezierPoint, Direction.AxisDirection direction,
                                               PoseStack ms) {
        Block block = state.getBlock();
        if (!(block instanceof ITrackBlock track))
            return false;

        TransformStack<?> msr = TransformStack.of(ms);

        Vec3 axis = null;
        Vec3 diff = null;
        Vec3 normal = null;

        if (bezierPoint != null && level.getBlockEntity(pos) instanceof TrackBlockEntity trackBE) {
            BezierConnection bc = trackBE.getConnections().get(bezierPoint.curveTarget());
            if (bc == null)
                return false;

            if (bc.getMaterial() == CRTrackMaterials.PHANTOM && !PhantomSpriteManager.isVisible())
                return false;

            double length = Mth.floor(bc.getLength() * 2);
            int seg = bezierPoint.segment() + 1;
            double t = seg / length;
            double tpre = (seg - 1) / length;
            double tpost = (seg + 1) / length;

            Vec3 offset = bc.getPosition(t);
            normal = bc.getNormal(t);
            diff = bc.getPosition(tpost)
                .subtract(bc.getPosition(tpre))
                .normalize();

            Vec3 translate = offset.subtract(Vec3.atBottomCenterOf(pos));
            msr.translate(translate.x, translate.y, translate.z);
            msr.translate(0, -4 / 16f, 0);
        }

        if (normal == null) {
            axis = state.getValue(TrackBlock.SHAPE)
                .getAxes()
                .getFirst();
            diff = axis.scale(direction.getStep())
                .normalize();
            normal = track.getUpNormal(level, pos, state);
        }

        if (block instanceof TrackBlock trackBlock && trackBlock.getMaterial() == CRTrackMaterials.PHANTOM && !PhantomSpriteManager.isVisible())
            return false;

        msr.translate(getOverlayShift(level, pos, state, bezierPoint));

        Vec3 angles = TrackRenderer.getModelAngles(normal, diff);
        msr.center()
            .rotateY((float) angles.y)
            .rotateX((float) angles.x)
            .uncenter();

        if (axis != null) {
            msr.translate(0, axis.y != 0 ? 7 / 16f : 0, axis.y != 0 ? direction.getStep() * 2.5f / 16f : 0);
        } else {
            msr.translate(0, 4 / 16f, 0);
            if (direction == Direction.AxisDirection.NEGATIVE)
                msr.rotateCentered(Mth.PI, Direction.UP);
        }

        if (bezierPoint == null && level.getBlockEntity(pos) instanceof TrackBlockEntity trackBE && trackBE.isTilted()) {
            double yOffset = 0;
            for (BezierConnection bc : trackBE.getConnections().values())
                yOffset += bc.starts.getFirst().y - pos.getY();
            msr.center()
                .rotateXDegrees((float) (-direction.getStep() * trackBE.tilt.smoothingAngle.get()))
                .uncenter()
                .translate(0, yOffset / 2, 0);
        }

        return true;
    }

    public static boolean isMonorail(BlockState state) {
        return state.getBlock() instanceof TrackBlock trackBlock && isMonorail(trackBlock.getMaterial());
    }

    public static boolean isMonorail(TrackMaterial material) {
        return CRTrackMaterials.CRTrackType.MONORAIL.equals(CRTrackMaterials.getType(material));
    }

    public static Vec3 getOverlayShift(BlockGetter level, BlockPos pos, BlockState state,
                                       @Nullable BezierTrackPointLocation bezierPoint) {
        if (bezierPoint != null) {
            if (!(level.getBlockEntity(pos) instanceof TrackBlockEntity trackBE)
                || !(trackBE.getConnections().get(bezierPoint.curveTarget()) instanceof BezierConnection bc))
                return Vec3.ZERO;
            if (isMonorail(bc.getMaterial()))
                return MONORAIL_SHIFT;

            IHasTrackCasing casing = (IHasTrackCasing) bc;
            if (casing.railways$getTrackCasing() == null)
                return Vec3.ZERO;
            if (bc.bePositions.getFirst().getY() == bc.bePositions.getSecond().getY())
                return LEVEL_CURVE_CASING_SHIFT;
            return casing.railways$isAlternate() ? Vec3.ZERO : SLOPED_CURVE_CASING_SHIFT;
        }

        if (!(state.getBlock() instanceof TrackBlock trackBlock))
            return Vec3.ZERO;
        if (isMonorail(trackBlock.getMaterial()))
            return MONORAIL_SHIFT;
        if (!(level.getBlockEntity(pos) instanceof TrackBlockEntity trackBE))
            return Vec3.ZERO;

        IHasTrackCasing casing = (IHasTrackCasing) trackBE;
        TrackCasingSpec spec = CRBlockPartials.TRACK_CASINGS.get(state.getValue(TrackBlock.SHAPE));
        if (casing.railways$getTrackCasing() == null || spec == null)
            return Vec3.ZERO;
        Identifier trackType = CRTrackMaterials.getType(trackBlock.getMaterial());
        return new Vec3(
            spec.getXShift(trackType),
            (spec.getTopSurfacePixelHeight(trackType, casing.railways$isAlternate()) - 2) / 16f,
            spec.getZShift(trackType)
        );
    }

    public static Vec3 getOverlayShift(Level level, TrackTargetingBehaviour<?> target) {
        BlockPos pos = target.getGlobalPosition();
        BlockGetter blocks = level instanceof ClientLevel ? level.getChunkAt(pos) : level;
        return getOverlayShift(blocks, pos, blocks.getBlockState(pos), target.getTargetBezier());
    }

    public static boolean overlayWillOverlap(TrackTargetingBehaviour<? extends TrackEdgePoint> target) {
        try {
            TrackGraphLocation graphLocation = target.determineGraphLocation();
            if (graphLocation == null)
                return false;

            TrackEdge edge = graphLocation.graph
                .getConnectionsFrom(graphLocation.graph.locateNode(graphLocation.edge.getFirst()))
                .get(graphLocation.graph.locateNode(graphLocation.edge.getSecond()));
            if (edge == null)
                return false;

            TrackEdgePoint targetPoint = target.getEdgePoint();
            for (TrackEdgePoint edgePoint : edge.getEdgeData().getPoints()) {
                try {
                    double targetLocation = targetPoint != null ? targetPoint.getLocationOn(edge) : graphLocation.position;
                    boolean samePoint = targetPoint != null && edgePoint.getId().equals(targetPoint.getId());
                    if (Math.abs(edgePoint.getLocationOn(edge) - targetLocation) < .75 && edgePoint != targetPoint && !samePoint)
                        return true;
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}

        return false;
    }
}
