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

import com.railwayteam.railways.mixin_interfaces.ILimited;
import com.railwayteam.railways.registry.CRPackets;
import com.railwayteam.railways.util.packet.StationLimitPacket;
import com.zurrtum.create.client.content.trains.station.AbstractStationScreen;
import com.zurrtum.create.client.content.trains.station.StationScreen;
import com.zurrtum.create.client.foundation.gui.widget.ScrollInput;
import com.zurrtum.create.client.foundation.utility.CreateLang;
import com.zurrtum.create.content.trains.entity.Train;
import com.zurrtum.create.content.trains.entity.TrainIconType;
import com.zurrtum.create.content.trains.station.GlobalStation;
import com.zurrtum.create.content.trains.station.StationBlockEntity;
import com.zurrtum.create.infrastructure.packet.c2s.TrainEditPacket;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = StationScreen.class, remap = false)
public abstract class MixinStationScreenLimit extends AbstractStationScreen {
    @Shadow
    private int leavingAnimation;

    @Unique
    private List<Identifier> railways$iconTypes;

    @Unique
    private ScrollInput railways$iconTypeScroll;

    private MixinStationScreenLimit(StationBlockEntity te, GlobalStation station) {
        super(te, station);
    }

    @Inject(
        method = "init",
        at = @At(value = "INVOKE", target = "Lcom/zurrtum/create/client/content/trains/station/StationScreen;tickTrainDisplay()V")
    )
    private void railways$addLimitCheckbox(CallbackInfo ci) {
        Checkbox limitCheckbox = Checkbox.builder(Component.translatable("railways.station.train_limit"), font)
            .pos(guiLeft + background.getWidth() - 98, guiTop + background.getHeight() - 26)
            .selected(station != null && ((ILimited) station).isLimitEnabled())
            .tooltip(Tooltip.create(
                Component.translatable("railways.station.train_limit.tooltip.1"),
                Component.translatable("railways.station.train_limit.tooltip.2")
            ))
            .onValueChange((checkbox, selected) -> CRPackets.PACKETS.send(new StationLimitPacket(blockEntity.getBlockPos(), selected)))
            .build();
        addRenderableWidget(limitCheckbox);

        railways$iconTypes = List.copyOf(TrainIconType.ALL.keySet());
        railways$iconTypeScroll = new ScrollInput(guiLeft + 4, guiTop + 17, 162, 14)
            .titled(CreateLang.translateDirect("station.icon_type"))
            .withRange(0, railways$iconTypes.size());
        railways$iconTypeScroll.withStepFunction(ctx -> -railways$iconTypeScroll.standardStep().apply(ctx));
        railways$iconTypeScroll.calling(index -> {
            Train train = displayedTrain.get();
            if (train == null)
                return;
            train.icon = TrainIconType.byId(railways$iconTypes.get(index));
            minecraft.player.connection.send(new TrainEditPacket(train.id, "", train.icon.id(), train.mapColorIndex));
        });
        railways$iconTypeScroll.active = railways$iconTypeScroll.visible = false;
        addRenderableWidget(railways$iconTypeScroll);
    }

    @Inject(method = "tickTrainDisplay", at = @At("RETURN"))
    private void railways$updateIconScroll(CallbackInfo ci) {
        Train train = displayedTrain.get();
        boolean editable = train != null && leavingAnimation <= 0;
        if (editable)
            railways$iconTypeScroll.setState(railways$iconTypes.indexOf(train.icon.id()));
        railways$iconTypeScroll.active = railways$iconTypeScroll.visible = editable;
    }
}
