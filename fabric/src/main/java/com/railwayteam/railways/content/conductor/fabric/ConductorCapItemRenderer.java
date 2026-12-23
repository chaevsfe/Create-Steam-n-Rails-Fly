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

package com.railwayteam.railways.content.conductor.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.railwayteam.railways.content.conductor.ConductorCapLayer;
import com.railwayteam.railways.content.conductor.ConductorCapItem;
import com.railwayteam.railways.content.conductor.ConductorCapModel;
import com.railwayteam.railways.registry.CRItems;
import com.railwayteam.railways.shim.registrate.util.entry.ItemEntry;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public class ConductorCapItemRenderer implements ArmorRenderer {
	public static void register() {
		ArmorRenderer renderer = new ConductorCapItemRenderer();
		for (ItemEntry<ConductorCapItem> entry : CRItems.ITEM_CONDUCTOR_CAP.values()) {
			ConductorCapItem item = entry.get();
			ArmorRenderer.register(renderer, item);
		}
	}

	@Override
	@SuppressWarnings({"rawtypes", "unchecked"})
	public void render(PoseStack matrices, SubmitNodeCollector submitter, ItemStack stack, HumanoidRenderState state,
					   EquipmentSlot slot, int light, HumanoidModel<HumanoidRenderState> contextModel) {
		if (!(stack.getItem() instanceof ConductorCapItem cap))
			return;

		matrices.pushPose();
		contextModel.getHead().translateAndRotate(matrices);
		if (ConductorCapLayer.submitCustomCap(matrices, submitter, stack, state, light, false)) {
			matrices.popPose();
			return;
		}
		ConductorCapModel<?> model = new ConductorCapModel<>(
			Minecraft.getInstance().getEntityModels().bakeLayer(ConductorCapModel.LAYER_LOCATION));
		// Match the conductor entity cap: render in head-local space so pitch, yaw, and roll all follow the head.
		matrices.translate(0.0F, 0.0F, -0.25F / 16.0F);
		submitter.submitModel((Model) model, state, matrices, ConductorCapLayer.entityCutoutNoCull(cap.textureId),
			light, LivingEntityRenderer.getOverlayCoords(state, 0), -1, null);
		matrices.popPose();
	}

	@Override
	public boolean shouldRenderDefaultHeadItem(LivingEntity entity, ItemStack stack) {
		return false;
	}
}
