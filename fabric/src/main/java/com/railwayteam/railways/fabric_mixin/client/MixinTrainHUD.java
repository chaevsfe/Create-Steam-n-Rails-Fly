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

package com.railwayteam.railways.fabric_mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.railwayteam.railways.content.switches.TrainHUDSwitchExtension;
import com.railwayteam.railways.mixin_interfaces.ITrueMaxSpeedTrain;
import com.zurrtum.create.client.content.contraptions.actors.trainControls.ControlsHandler;
import com.zurrtum.create.client.content.trains.TrainHUD;
import com.zurrtum.create.content.trains.entity.CarriageContraptionEntity;
import com.zurrtum.create.content.trains.entity.Train;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TrainHUD.class, remap = false)
public class MixinTrainHUD {
    @Unique
    private static boolean railways$isDriving() {
        return ControlsHandler.getContraption() instanceof CarriageContraptionEntity;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private static void railways$tickHook(Minecraft mc, CallbackInfo ci) {
        if (!railways$isDriving())
            TrainHUDSwitchExtension.clearSwitchState();
        TrainHUDSwitchExtension.tickAnimation();
    }

    @WrapOperation(
        method = "tick",
        at = @At(value = "INVOKE", target = "Lcom/zurrtum/create/content/trains/entity/Train;maxSpeed()F")
    )
    private static float railways$unlimitMaxSpeed(Train train, Operation<Float> original) {
        ITrueMaxSpeedTrain trueMaxSpeed = (ITrueMaxSpeedTrain) train;
        trueMaxSpeed.railways$setLimitBypass(true);
        try {
            return original.call(train);
        } finally {
            trueMaxSpeed.railways$setLimitBypass(false);
        }
    }

    @Inject(method = "renderOverlay", at = @At("HEAD"))
    private static void railways$renderOverlayHook(Minecraft mc, GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfoReturnable<Boolean> ci) {
        if (!railways$isDriving())
            return;
        TrainHUDSwitchExtension.renderOverlay(graphics, deltaTracker.getGameTimeDeltaPartialTick(false),
                mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }
}
