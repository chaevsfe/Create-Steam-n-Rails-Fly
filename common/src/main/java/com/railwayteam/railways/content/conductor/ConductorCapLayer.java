package com.railwayteam.railways.content.conductor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.railwayteam.railways.registry.CRBlockPartials;
import com.zurrtum.create.client.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class ConductorCapLayer extends RenderLayer<ConductorRenderState, ConductorRenderModel> {
    private final ConductorCapModel<?> capModel;

    public ConductorCapLayer(RenderLayerParent<ConductorRenderState, ConductorRenderModel> renderer,
                             EntityModelSet modelSet) {
        super(renderer);
        capModel = new ConductorCapModel<>(modelSet.bakeLayer(ConductorCapModel.LAYER_LOCATION));
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void submit(PoseStack poseStack, SubmitNodeCollector submitter, int packedLight,
                       ConductorRenderState state, float yRot, float xRot) {
        ItemStack stack = state.headStack;
        if (!(stack.getItem() instanceof ConductorCapItem cap))
            return;

        poseStack.pushPose();
        getParentModel().getHead().translateAndRotate(poseStack);
        if (submitCustomCap(poseStack, submitter, stack, state, packedLight, true)) {
            poseStack.popPose();
            return;
        }
        // Clear the conductor's 0.2-pixel outer head layer so the crown does not intersect the forehead.
        poseStack.translate(0.0F, 0.0F, -0.25F / 16.0F);
        submitter.submitModel((Model) capModel, state, poseStack, entityCutoutNoCull(cap.textureId),
            packedLight, LivingEntityRenderer.getOverlayCoords(state, 0), -1, null);
        poseStack.popPose();
    }

    public static boolean submitCustomCap(PoseStack poseStack, SubmitNodeCollector submitter, ItemStack stack,
                                          LivingEntityRenderState state, int packedLight, boolean onConductor) {
        PartialModel cap = CRBlockPartials.getCustomConductorCap(stack, onConductor);
        if (cap == null)
            return false;

        ItemStack displayed = new ItemStack(stack.getItem());
        displayed.set(DataComponents.ITEM_MODEL, cap.modelLocation());
        Minecraft mc = Minecraft.getInstance();
        ItemStackRenderState item = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(item, displayed, ItemDisplayContext.HEAD, mc.level, null, 0);
        CustomHeadLayer.translateToHead(poseStack, CustomHeadLayer.Transforms.DEFAULT);
        item.submit(poseStack, submitter, packedLight, LivingEntityRenderer.getOverlayCoords(state, 0), state.outlineColor);
        return true;
    }

    public static RenderType entityCutoutNoCull(Identifier texture) {
        return RenderType.create("railways_conductor_cap", RenderSetup.builder(RenderPipelines.ENTITY_CUTOUT)
            .withTexture("Sampler0", texture)
            .useLightmap()
            .useOverlay()
            .createRenderSetup());
    }
}
