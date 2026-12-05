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

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.zurrtum.create.content.trains.entity.CarriageBogey;
import com.zurrtum.create.content.trains.entity.Train;
import com.zurrtum.create.content.trains.entity.TrainStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TrainStatus.class)
public abstract class MixinTrainStatusPosition {
    @Shadow
    Train train;

    @WrapOperation(
        method = "displayInformation(Ljava/lang/String;Z[Ljava/lang/Object;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/MutableComponent;withStyle(Lnet/minecraft/ChatFormatting;)Lnet/minecraft/network/chat/MutableComponent;")
    )
    private MutableComponent railways$addPositionInfo(MutableComponent instance, ChatFormatting format, Operation<MutableComponent> original) {
        MutableComponent styled = original.call(instance, format);
        if (train == null || train.carriages.isEmpty())
            return styled;
        CarriageBogey bogey = train.carriages.get(0).leadingBogey();
        Vec3 pos = bogey.getAnchorPosition();
        if (pos != null) {
            pos = pos.scale(10);
            pos = new Vec3(Math.round(pos.x()), Math.round(pos.y()), Math.round(pos.z())).scale(0.1);
        }
        ResourceKey<Level> dimension = bogey.getDimension();
        Component text = Component.literal((pos == null ? "???" : pos) + " [" + (dimension == null ? "???" : dimension.identifier()) + "]");
        return styled.setStyle(styled.getStyle().withHoverEvent(new HoverEvent.ShowText(text)));
    }
}
