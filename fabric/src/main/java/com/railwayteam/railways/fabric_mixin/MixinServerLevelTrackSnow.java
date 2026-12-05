/*
 * Steam 'n' Rails
 * Copyright (c) 2026 The Railways Team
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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.railwayteam.railways.content.custom_tracks.casing.TrackSnowWeather;
import com.railwayteam.railways.mixin_interfaces.IHasTrackCasing;
import com.zurrtum.create.content.trains.track.BezierConnection;
import com.zurrtum.create.content.trains.track.TrackBlock;
import com.zurrtum.create.content.trains.track.TrackBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(ServerLevel.class)
public abstract class MixinServerLevelTrackSnow {
    @WrapOperation(
        method = "tickPrecipitation(Lnet/minecraft/core/BlockPos;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getHeightmapPos(Lnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"
        )
    )
    private BlockPos railways$lowerHeightForTracks(ServerLevel level, Heightmap.Types types, BlockPos pos,
                                                   Operation<BlockPos> original) {
        BlockPos top = original.call(level, types, pos);
        if (level.getBlockState(top).isAir()) {
            BlockPos below = top.below();
            if (level.getBlockState(below).getBlock() instanceof TrackBlock)
                return below;
        }
        return top;
    }

    @WrapOperation(
        method = "tickPrecipitation(Lnet/minecraft/core/BlockPos;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"
        )
    )
    private boolean railways$snowOnTracksDuringWeather(Biome biome, LevelReader level, BlockPos pos,
                                                       Operation<Boolean> original) {
        return TrackSnowWeather.during(() -> original.call(biome, level, pos));
    }

    @WrapOperation(
        method = "tickPrecipitation(Lnet/minecraft/core/BlockPos;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"
        ),
        slice = @Slice(
            from = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"),
            to = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/level/biome/Biome$Precipitation;")
        )
    )
    private boolean railways$snowInTracks(ServerLevel level, BlockPos pos, BlockState state, Operation<Boolean> original) {
        if (!(level.getBlockState(pos).getBlock() instanceof TrackBlock))
            return original.call(level, pos, state);

        if (level.getBlockEntity(pos) instanceof TrackBlockEntity be && level.getRandom().nextInt(2) == 0) {
            for (BezierConnection bc : be.getConnections().values()) {
                IHasTrackCasing hasCasing = (IHasTrackCasing) bc;
                if (hasCasing.railways$getTrackCasing() == null) {
                    hasCasing.railways$setTrackCasing(Blocks.SNOW);
                    hasCasing.railways$setAlternate(false);
                    break;
                }
            }
        }

        Block existingCasing = IHasTrackCasing.getTrackCasing(level, pos);
        if (existingCasing == null) {
            IHasTrackCasing.setTrackCasing(level, pos, Blocks.SNOW);
            IHasTrackCasing.setAlternateModel(level, pos, true);
            if (level.getBlockEntity(pos) instanceof TrackBlockEntity be)
                be.notifyUpdate();
            return true;
        } else if (existingCasing == Blocks.SNOW && level.getGameRules().get(GameRules.MAX_SNOW_ACCUMULATION_HEIGHT) >= 3) {
            if (IHasTrackCasing.isAlternate(level, pos) && level.getRandom().nextInt(4) == 0) {
                IHasTrackCasing.setAlternateModel(level, pos, false);
                if (level.getBlockEntity(pos) instanceof TrackBlockEntity be)
                    be.notifyUpdate();
                return true;
            }
        }

        return false;
    }
}
