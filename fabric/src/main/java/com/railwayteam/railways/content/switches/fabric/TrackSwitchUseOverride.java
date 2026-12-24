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

package com.railwayteam.railways.content.switches.fabric;

import com.railwayteam.railways.Railways;
import com.railwayteam.railways.content.switches.TrackSwitchBlock;
import com.railwayteam.railways.shim.create.AllTags;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class TrackSwitchUseOverride {
    private static final Identifier AFTER_CLAIMS = Railways.asResource("track_switch_use");

    public static void register() {
        UseBlockCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER_CLAIMS);
        UseBlockCallback.EVENT.register(AFTER_CLAIMS, TrackSwitchUseOverride::onUseBlock);
    }

    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (player.isSpectator() || !player.isSecondaryUseActive())
            return InteractionResult.PASS;
        if (player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())
            return InteractionResult.PASS;

        BlockState state = level.getBlockState(hit.getBlockPos());
        if (!(state.getBlock() instanceof TrackSwitchBlock))
            return InteractionResult.PASS;

        ItemStack stack = player.getItemInHand(hand);
        if (AllTags.AllItemTags.WRENCH.matches(stack))
            return InteractionResult.PASS;

        InteractionResult result = state.useItemOn(stack, level, player, hand, hit);
        return result.consumesAction() ? result : InteractionResult.PASS;
    }
}
