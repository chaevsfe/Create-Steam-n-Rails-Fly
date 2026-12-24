/*
 * Steam 'n' Rails
 * Copyright (c) 2022-2026 The Railways Team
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

package com.railwayteam.railways.content.custom_tracks.casing;

import com.railwayteam.railways.mixin_interfaces.IHasTrackCasing;
import com.railwayteam.railways.multiloader.C2SPacket;
import com.railwayteam.railways.registry.CRTrackMaterials;
import com.railwayteam.railways.util.EntityUtils;
import com.zurrtum.create.content.trains.track.BezierConnection;
import com.zurrtum.create.content.trains.track.TrackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

public class SlabUseOnCurvePacket implements C2SPacket {
    private static final double REACH_SLACK = 2.5;

    private final BlockPos pos;
    private final BlockPos targetPos;
    private final BlockPos soundSource;

    public SlabUseOnCurvePacket(BlockPos pos, BlockPos targetPos, BlockPos soundSource) {
        this.pos = pos;
        this.targetPos = targetPos;
        this.soundSource = soundSource;
    }

    public SlabUseOnCurvePacket(FriendlyByteBuf buffer) {
        pos = buffer.readBlockPos();
        targetPos = buffer.readBlockPos();
        soundSource = buffer.readBlockPos();
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(pos);
        buffer.writeBlockPos(targetPos);
        buffer.writeBlockPos(soundSource);
    }

    public void handle(ServerPlayer player) {
        if (player.isSpectator() || !player.mayBuild())
            return;
        if (!player.level().isLoaded(pos) || !player.level().isLoaded(targetPos))
            return;
        if (!(player.level().getBlockEntity(pos) instanceof TrackBlockEntity trackBE))
            return;
        BezierConnection connection = trackBE.getConnections().get(targetPos);
        if (connection == null)
            return;
        if (!liesOnCurve(connection, Vec3.atCenterOf(soundSource)))
            return;
        if (!player.isWithinBlockInteractionRange(soundSource, REACH_SLACK))
            return;
        if (CRTrackMaterials.getType(connection.getMaterial()) == CRTrackMaterials.CRTrackType.MONORAIL)
            return;

        IHasTrackCasing casing = (IHasTrackCasing) connection;
        ItemStack handStack = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (handStack.isEmpty() && casing.railways$getTrackCasing() == null)
            handStack = player.getItemInHand(InteractionHand.OFF_HAND);

        if (handStack.isEmpty()) {
            Block currentCasing = casing.railways$getTrackCasing();
            if (currentCasing == null)
                return;
            updateCasing(player, trackBE, connection, null, casing.railways$isAlternate());
            if (!player.isCreative())
                EntityUtils.givePlayerItem(player, new ItemStack(currentCasing));
            return;
        }

        if (!(handStack.getItem() instanceof BlockItem blockItem))
            return;

        Block newCasing = blockItem.getBlock();
        if (!CasingChecker.isValid(newCasing))
            return;

        Block currentCasing = casing.railways$getTrackCasing();
        if (currentCasing == newCasing) {
            updateCasing(player, trackBE, connection, newCasing, !casing.railways$isAlternate());
            return;
        }

        if (!player.isCreative()) {
            handStack.shrink(1);
            if (currentCasing != null)
                EntityUtils.givePlayerItem(player, new ItemStack(currentCasing));
        }
        updateCasing(player, trackBE, connection, newCasing, casing.railways$isAlternate());
    }

    private void updateCasing(ServerPlayer player, TrackBlockEntity trackBE, BezierConnection connection,
                              @Nullable Block casing, boolean alternate) {
        setConnectionCasing(connection, casing, alternate);
        trackBE.notifyUpdate();

        if (player.level().getBlockEntity(targetPos) instanceof TrackBlockEntity targetBE) {
            BezierConnection reverse = targetBE.getConnections().get(pos);
            if (reverse != null) {
                setConnectionCasing(reverse, casing, alternate);
                targetBE.notifyUpdate();
            }
        }
    }

    private static boolean liesOnCurve(BezierConnection connection, Vec3 point) {
        int segments = Math.max(1, connection.getSegmentCount());
        for (int i = 0; i <= segments; i++) {
            if (connection.getPosition((double) i / segments).distanceToSqr(point) <= 4.0)
                return true;
        }
        return false;
    }

    private static void setConnectionCasing(BezierConnection connection, @Nullable Block casing, boolean alternate) {
        IHasTrackCasing hasCasing = (IHasTrackCasing) connection;
        hasCasing.railways$setTrackCasing(casing);
        hasCasing.railways$setAlternate(alternate);
    }
}
