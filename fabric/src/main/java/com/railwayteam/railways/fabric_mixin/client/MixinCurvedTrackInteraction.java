/*
 * Steam 'n' Rails
 * Copyright (c) 2022-2024 The Railways Team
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

package com.railwayteam.railways.fabric_mixin.client;

import com.railwayteam.railways.content.buffer.TrackBufferBlockItem;
import com.railwayteam.railways.content.conductor.whistle.ConductorWhistleItem;
import com.railwayteam.railways.content.coupling.coupler.TrackCouplerBlockItem;
import com.railwayteam.railways.content.custom_tracks.casing.CasingChecker;
import com.railwayteam.railways.content.custom_tracks.casing.SlabUseOnCurvePacket;
import com.railwayteam.railways.content.handcar.HandcarItem;
import com.railwayteam.railways.content.switches.TrackSwitchBlockItem;
import com.railwayteam.railways.registry.CRPackets;
import com.railwayteam.railways.registry.CRTrackMaterials;
import com.railwayteam.railways.util.AdventureUtils;
import com.zurrtum.create.AllSoundEvents;
import com.zurrtum.create.client.content.trains.track.TrackBlockOutline;
import com.zurrtum.create.client.content.trains.track.TrackBlockOutline.BezierPointSelection;
import com.zurrtum.create.client.content.trains.track.CurvedTrackInteraction;
import com.zurrtum.create.client.foundation.utility.CreateLang;
import com.zurrtum.create.content.trains.track.BezierConnection;
import com.zurrtum.create.content.trains.track.TrackBlockEntity;
import com.zurrtum.create.infrastructure.component.BezierTrackPointLocation;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(value = CurvedTrackInteraction.class, remap = false)
public abstract class MixinCurvedTrackInteraction {
    @Inject(
        method = "onClickInput",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;",
            remap = true
        ),
        cancellable = true
    )
    private static void railways$encaseCurve(Minecraft minecraft, boolean keyPressed, CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer player = minecraft.player;
        if (AdventureUtils.isAdventure(player))
            return;

        BezierPointSelection result = TrackBlockOutline.result;
        TrackBlockEntity track = result.blockEntity();
        BezierTrackPointLocation location = result.loc();
        BlockPos curveTarget = location.curveTarget();
        Map<BlockPos, BezierConnection> connections = track.getConnections();
        BezierConnection connection = connections == null ? null : connections.get(curveTarget);

        ItemStack held = player.getMainHandItem();
        Item heldItem = held.getItem();
        if (heldItem instanceof HandcarItem handcar && handcar.useOnCurve(result, held)) {
            railways$swingMainHand(player);
            cir.setReturnValue(true);
            return;
        }

        if (heldItem instanceof TrackCouplerBlockItem || heldItem instanceof TrackSwitchBlockItem
            || heldItem instanceof TrackBufferBlockItem || heldItem instanceof ConductorWhistleItem) {
            player.sendOverlayMessage(CreateLang.translateDirect("track_target.invalid").withStyle(ChatFormatting.RED));
            AllSoundEvents.DENY.play(minecraft.level, player, player.position(), .5f, 1);
            cir.setReturnValue(true);
            return;
        }

        if (connection != null && CRTrackMaterials.getType(connection.getMaterial()) == CRTrackMaterials.CRTrackType.MONORAIL)
            return;

        if (!held.isEmpty()) {
            if (!(heldItem instanceof BlockItem block))
                return;
            if (!CasingChecker.isValid(block.getBlock()))
                return;
        }

        CRPackets.PACKETS.send(new SlabUseOnCurvePacket(track.getBlockPos(), curveTarget, BlockPos.containing(result.vec())));
        railways$swingMainHand(player);
        cir.setReturnValue(true);
    }

    @Unique
    private static void railways$swingMainHand(LocalPlayer player) {
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
        player.connection.send(ServerboundPunchPacket.INSTANCE);
    }
}
