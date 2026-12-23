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

package com.railwayteam.railways.content.qol;

import com.railwayteam.railways.content.buffer.TrackBufferBlockEntity;
import com.railwayteam.railways.content.coupling.coupler.SecondaryTrackTargetingBehaviour;
import com.railwayteam.railways.mixin.AccessorTrackTargetingBehavior;
import com.railwayteam.railways.util.EntityUtils;
import com.zurrtum.create.content.equipment.wrench.WrenchItem;
import com.zurrtum.create.content.trains.graph.TrackEdge;
import com.zurrtum.create.content.trains.graph.TrackGraph;
import com.zurrtum.create.content.trains.graph.TrackGraphHelper;
import com.zurrtum.create.content.trains.graph.TrackGraphLocation;
import com.zurrtum.create.content.trains.graph.TrackNode;
import com.zurrtum.create.content.trains.signal.SignalBlockEntity;
import com.zurrtum.create.content.trains.signal.SingleBlockEntityEdgePoint;
import com.zurrtum.create.content.trains.track.ITrackBlock;
import com.zurrtum.create.client.content.trains.track.TrackBlockOutline;
import com.zurrtum.create.client.content.trains.track.TrackBlockOutline.BezierPointSelection;
import com.zurrtum.create.content.trains.track.TrackTargetingBehaviour;
import com.zurrtum.create.client.catnip.outliner.Outliner;
import com.zurrtum.create.catnip.theme.Color;
import com.zurrtum.create.infrastructure.config.AllConfigs;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Environment(EnvType.CLIENT)
public class TrackEdgePointHighlighter {
    private static class HolderSet {
        final Object BLOCK_BOX = new Object();
        final Object CONNECTOR = new Object();
        final Object TRACK_BOX = new Object();
        final Object CONNECTOR2 = new Object();
        final Object TRACK_BOX2 = new Object();
        final Object ARROW_A = new Object();
        final Object ARROW_B = new Object();
    }

    private static final ArrayList<HolderSet> HOLDERS = new ArrayList<>();

    public static void clientTick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || !EntityUtils.isHoldingItem(player, (item) -> item instanceof WrenchItem)) return;

        ClientLevel level = mc.level;
        if (level != null && mc.hitResult instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            BlockEntity be = level.getBlockEntity(pos);
            if (!showOutlinesFrom(be, pos, 0, false)) {
                BlockState state = level.getBlockState(pos);
                Vec3 lookAngle = player.getLookAngle();
                TrackGraphLocation loc = null;
                BlockPos trackPos = pos;

                if (state.getBlock() instanceof ITrackBlock track) {
                    loc = TrackGraphHelper.getGraphLocationAt(level, pos, track.getNearestTrackAxis(level, pos, state, lookAngle)
                        .getSecond(), track.getTrackAxes(level, pos, state).get(0));
                }

                if (loc == null) {
                    BezierPointSelection bezier = TrackBlockOutline.result;
                    if (bezier != null) {
                        trackPos = bezier.blockEntity().getBlockPos();
                        loc = TrackGraphHelper.getBezierGraphLocationAt(
                            level,
                            trackPos,
                            lookAngle.dot(bezier.direction()) < 0
                                ? Direction.AxisDirection.POSITIVE
                                : Direction.AxisDirection.NEGATIVE,
                            bezier.loc()
                        );
                    }
                }

                if (loc != null) {
                    TrackGraph graph = loc.graph;
                    TrackNode node1 = graph.locateNode(loc.edge.getFirst());
                    TrackNode node2 = graph.locateNode(loc.edge.getSecond());
                    TrackEdge edge = graph.getConnectionsFrom(node1).get(node2);
                    if (edge == null)
                        return;

                    TrackGraphLocation finalLoc = loc;
                    BlockPos targetPos = trackPos;
                    edge.getEdgeData().getPoints().stream().sorted((a, b) -> {
                            double distA = Math.abs(a.getLocationOn(edge) - finalLoc.position);
                            double distB = Math.abs(b.getLocationOn(edge) - finalLoc.position);
                            return Double.compare(distA, distB);
                        }).filter(point -> Math.abs(point.getLocationOn(edge) - finalLoc.position) <= 0.5f)
                        .limit(1).forEach(point -> {
                            if (point instanceof SingleBlockEntityEdgePoint single && single.getBlockEntityPos() != null) {
                                showOutlinesFrom(mc.level.getBlockEntity(single.getBlockEntityPos()), single.getBlockEntityPos(), 0, true);
                            } else {
                                showOutlinesFromBoundBlocks(level, targetPos, point.getId());
                            }
                        });
                }
            }
        }
    }

    private static void showOutlinesFromBoundBlocks(ClientLevel level, BlockPos trackPos, UUID pointId) {
        int reach = AllConfigs.server().trains.maxTrackPlacementLength.get() + 16;
        List<BlockEntity> bound = new ArrayList<>();
        for (int x = trackPos.getX() - reach >> 4; x <= trackPos.getX() + reach >> 4; x++) {
            for (int z = trackPos.getZ() - reach >> 4; z <= trackPos.getZ() + reach >> 4; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null)
                    continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    TrackTargetingBehaviour<?> target = TrackTargetingBehaviour.get(be, TrackTargetingBehaviour.TYPE);
                    if (target != null && pointId.equals(((AccessorTrackTargetingBehavior) target).getId()))
                        bound.add(be);
                }
            }
        }
        for (int i = 0; i < bound.size(); i++)
            showOutlinesFrom(bound.get(i), bound.get(i).getBlockPos(), i, true);
    }

    private static boolean showOutlinesFrom(BlockEntity be, BlockPos pos, int index, boolean padHovered) {
        if (be instanceof TrackBufferBlockEntity)
            return false;
        HolderSet holder;
        if (HOLDERS.size() <= index) {
            holder = new HolderSet();
            HOLDERS.add(holder);
        } else {
            holder = HOLDERS.get(index);
        }
        TrackTargetingBehaviour<?> trackTarget1 = TrackTargetingBehaviour.get(be, TrackTargetingBehaviour.TYPE);
        if (trackTarget1 != null) {
            AABB aa = new AABB(pos).inflate(1 / 32f);
            Outliner.getInstance().chaseAABB(holder.BLOCK_BOX, aa)
                .colored(Color.SPRING_GREEN)
                .lineWidth(1 / 16f);

            AABB bb = new AABB(trackTarget1.getPositionForMapMarker()).contract(0, 10 / 16f, 0);
            Vec3 bbCenter = bb.getCenter();
            Outliner.getInstance().chaseAABB(holder.TRACK_BOX, bb)
                .colored(Color.SPRING_GREEN)
                .lineWidth(1 / 16f);

            Outliner.getInstance().showLine(holder.CONNECTOR, aa.getCenter(), bbCenter)
                .colored(Color.SPRING_GREEN)
                .lineWidth(1 / 16f);

            Arrow: if (be instanceof SignalBlockEntity) {
                if (!trackTarget1.hasValidTrack()) break Arrow;
                TrackGraphLocation location = trackTarget1.determineGraphLocation();
                if (location == null) break Arrow;

                TrackEdge edge = location.graph.getConnection(location.edge.map(location.graph::locateNode));
                if (edge == null) break Arrow;

                Vec3 forward = edge.getDirectionAt(location.position);
                Vec3 normal = edge.getNormal(location.graph, location.position);
                Vec3 side = forward.cross(normal).normalize();

                Vec3 point, sideA, sideB;

                if (padHovered) {
                    Vec3 arrowCenter = Vec3.atCenterOf(be.getBlockPos()).add(0, 0.625f, 0);
                    Vec3 back = forward.scale(0.3f);
                    Vec3 realSide = side.scale(0.45f + 0.3f + 0.5f);

                    point = arrowCenter.add(forward.scale(0.5f + 0.45f));
                    sideA = arrowCenter.add(realSide).subtract(back);
                    sideB = arrowCenter.subtract(realSide).subtract(back);
                } else {
                    Vec3 arrowCenter = bbCenter.add(0, 1/8f, 0);
                    Vec3 realSide = side.scale(0.45f);

                    point = arrowCenter.add(forward.scale(0.45f));
                    sideA = arrowCenter.add(realSide);
                    sideB = arrowCenter.subtract(realSide);
                }

                Outliner.getInstance().showLine(holder.ARROW_A, point, sideA)
                    .colored(Color.SPRING_GREEN)
                    .lineWidth(1 / 16f);

                Outliner.getInstance().showLine(holder.ARROW_B, point, sideB)
                    .colored(Color.SPRING_GREEN)
                    .lineWidth(1 / 16f);
            }

            SecondaryTrackTargetingBehaviour<?> trackTarget2 = SecondaryTrackTargetingBehaviour.get(be, SecondaryTrackTargetingBehaviour.TYPE);
            if (trackTarget2 != null) {
                AABB cc = new AABB(trackTarget2.getGlobalPosition()).contract(0, 10 / 16f, 0);
                Outliner.getInstance().chaseAABB(holder.TRACK_BOX2, cc)
                    .colored(Color.GREEN)
                    .lineWidth(1 / 16f);

                Outliner.getInstance().showLine(holder.CONNECTOR2, bbCenter, cc.getCenter())
                    .colored(Color.GREEN)
                    .lineWidth(1 / 16f);
            }
            return true;
        }
        return false;
    }
}
