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

package com.railwayteam.railways.fabric_mixin;

import com.railwayteam.railways.content.conductor.whistle.ConductorWhistleItem;
import com.zurrtum.create.AllItems;
import com.zurrtum.create.Create;
import com.zurrtum.create.content.kinetics.deployer.DeployerPlayer;
import com.zurrtum.create.content.trains.bogey.AbstractBogeyBlock;
import com.zurrtum.create.content.trains.entity.Train;
import com.zurrtum.create.content.trains.station.GlobalStation;
import com.zurrtum.create.content.trains.station.StationBlock;
import com.zurrtum.create.content.trains.station.StationBlockEntity;
import com.zurrtum.create.infrastructure.packet.s2c.TrainEditReturnPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.NameTagItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = StationBlock.class, remap = false)
public abstract class MixinStationBlock {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void railways$useWhistleOnStation(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hitResult,
                                              CallbackInfoReturnable<InteractionResult> cir) {
        if (stack.getItem() instanceof ConductorWhistleItem)
            cir.setReturnValue(InteractionResult.PASS);
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void railways$useDeployerOnStation(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                               InteractionHand hand, BlockHitResult hitResult,
                                               CallbackInfoReturnable<InteractionResult> cir) {
        if (!(player instanceof DeployerPlayer deployer)
            || !(level.getBlockEntity(pos) instanceof StationBlockEntity station))
            return;

        if (stack.getItem() instanceof NameTagItem) {
            railways$nameTrain(station, stack, level);
            cir.setReturnValue(InteractionResult.CONSUME);
        } else if (stack.is(AllItems.WRENCH) && !player.isShiftKeyDown()) {
            cir.setReturnValue(railways$toggleTrain(station, deployer.cast(), level, pos)
                ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
    }

    @Unique
    private static boolean railways$toggleTrain(StationBlockEntity station, ServerPlayer deployer, Level level,
                                                BlockPos pos) {
        GlobalStation point = station.getStation();
        if (point == null)
            return false;

        if (point.getPresentTrain() == null) {
            boolean closed = station.isAssembling() || point.assembling && station.enterAssemblyMode(deployer);
            if (!closed && !station.tryEnterAssemblyMode())
                return false;
            Train reserved = point.getNearestTrain();
            if (reserved != null && reserved.navigation.destination != point)
                point.cancelReservation(reserved);
            station.assemble(deployer.getUUID());
            deployer.level().getChunkSource().broadcastChangedChunks(Profiler.get());
            if (!closed) {
                station.assemblyLength = 0;
                StationBlockEntity.assemblyAreas.get(level).remove(pos);
            } else if (point.getPresentTrain() != null || !railways$bogeyStands(station, level)) {
                station.exitAssemblyMode();
            }
            return true;
        }

        if (!station.tryDisassembleTrain(deployer) || !station.tryEnterAssemblyMode())
            return false;
        if (level.getBlockState(pos).getBlock() instanceof StationBlock) {
            for (Train train : Create.RAILWAYS.trains.values())
                if (train.navigation.destination == point
                    && (train.runtime.paused || train.runtime.getSchedule() == null))
                    train.navigation.cancelNavigation();
            station.exitAssemblyMode();
            station.enterAssemblyMode(deployer);
        }
        return true;
    }

    @Unique
    private static boolean railways$bogeyStands(StationBlockEntity station, Level level) {
        if (station.bogeyCount > 0)
            return true;
        Direction direction = station.getAssemblyDirection();
        if (direction == null)
            return false;
        BlockPos track = station.edgePoint.getGlobalPosition().relative(direction);
        BlockState above = level.getBlockState(track.above());
        BlockState below = level.getBlockState(track.below());
        return above.getBlock() instanceof AbstractBogeyBlock<?> standing && !standing.isUpsideDown(above)
            || below.getBlock() instanceof AbstractBogeyBlock<?> hanging && hanging.isUpsideDown(below);
    }

    @Unique
    private static void railways$nameTrain(StationBlockEntity station, ItemStack nameTag, Level level) {
        GlobalStation point = station.getStation();
        Train train = point == null ? null : point.getPresentTrain();
        if (train == null)
            return;

        String trainName = train.name.getString();
        if (!nameTag.has(DataComponents.CUSTOM_NAME)) {
            nameTag.set(DataComponents.CUSTOM_NAME, Component.literal(trainName));
            return;
        }

        String newName = StringUtil.truncateStringIfNecessary(nameTag.getHoverName().getString(), 256, false);
        if (newName.isBlank() || newName.equals(trainName))
            return;
        train.name = Component.literal(newName);
        level.getServer().getPlayerList().broadcastAll(
            new TrainEditReturnPacket(train.id, newName, train.icon.id(), train.mapColorIndex));
    }
}
