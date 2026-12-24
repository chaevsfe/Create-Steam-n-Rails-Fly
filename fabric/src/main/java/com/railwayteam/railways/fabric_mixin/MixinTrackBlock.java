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

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.railwayteam.railways.content.bogey_menu.handler.BogeyMenuHandlerServer;
import com.railwayteam.railways.content.custom_tracks.CustomTrackBlock;
import com.railwayteam.railways.content.custom_tracks.casing.CasingCollisionUtils;
import com.railwayteam.railways.content.custom_tracks.monorail.MonorailTrackBlock;
import com.railwayteam.railways.mixin_interfaces.IHasTrackCasing;
import com.railwayteam.railways.registry.CRBogeyStyles;
import com.railwayteam.railways.registry.CRShapes;
import com.railwayteam.railways.registry.CRTrackMaterials;
import com.zurrtum.create.AllBogeyStyles;
import com.zurrtum.create.content.schematics.requirement.ItemRequirement;
import com.zurrtum.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.zurrtum.create.content.trains.bogey.BogeyStyle;
import com.zurrtum.create.content.trains.track.BezierConnection;
import com.zurrtum.create.content.trains.track.TrackBlock;
import com.zurrtum.create.content.trains.track.TrackBlockEntity;
import com.zurrtum.create.content.trains.track.TrackShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = TrackBlock.class, remap = false)
public class MixinTrackBlock {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true, remap = true)
    private void railways$useCasing(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player,
                                    InteractionHand hand, BlockHitResult hit,
                                    CallbackInfoReturnable<InteractionResult> cir) {
        if ((Object) this instanceof MonorailTrackBlock)
            return;

        InteractionResult result = CustomTrackBlock.casingUse(state, world, pos, player, hand, hit);
        if (result != null)
            cir.setReturnValue(result);
    }

    @Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true, remap = true)
    private void railways$casingCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                               CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        if (level.getBlockEntity(pos) instanceof TrackBlockEntity tbe
            && CasingCollisionUtils.shouldMakeCollision(tbe, state)) {
            cir.setReturnValue(CRShapes.BOTTOM_SLAB);
        }
    }

    @Inject(method = "getBogeyAnchor", at = @At("HEAD"), cancellable = true)
    private void railways$placeCustomStyle(BlockGetter world, BlockPos pos, BlockState state,
                                           CallbackInfoReturnable<BlockState> cir) {
        if (BogeyMenuHandlerServer.getCurrentPlayer() == null)
            return;

        var styleData = BogeyMenuHandlerServer.getStyle(BogeyMenuHandlerServer.getCurrentPlayer());
        Identifier trackType = CRTrackMaterials.getType(((TrackBlock) (Object) this).getMaterial());
		var resolved = CRBogeyStyles.resolveForTrack(
			styleData.getFirst(), styleData.getSecond(), trackType, true
		);
		if (resolved.isEmpty())
			return;

		BogeyStyle style = resolved.get().style();
        if (style == AllBogeyStyles.STANDARD)
            return;

		cir.setReturnValue(resolved.get().block().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_AXIS,
                state.getValue(TrackBlock.SHAPE) == TrackShape.XO ? Direction.Axis.X : Direction.Axis.Z));
    }

    @ModifyReturnValue(method = "getRequiredItems", at = @At("RETURN"))
    private ItemRequirement railways$requireCasings(ItemRequirement original, BlockState state, BlockEntity be) {
        if (!(be instanceof TrackBlockEntity track))
            return original;

        List<ItemStack> casings = new ArrayList<>();
        railways$addCasing(casings, (IHasTrackCasing) track);
        for (BezierConnection connection : track.getConnections().values()) {
            if (connection.isPrimary())
                railways$addCasing(casings, (IHasTrackCasing) connection);
        }
        return casings.isEmpty() ? original : original.union(new ItemRequirement(ItemUseType.CONSUME, casings));
    }

    @Unique
    private static void railways$addCasing(List<ItemStack> casings, IHasTrackCasing holder) {
        Block casing = holder.railways$getTrackCasing();
        if (casing != null)
            casings.add(new ItemStack(casing));
    }
}
