package com.jeff.killermod.client;

import com.jeff.killermod.JeffKillerMod;
import com.jeff.killermod.entity.JeffEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class JeffRenderer extends MobRenderer<JeffEntity, JeffModel<JeffEntity>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("jeffkillermod", "textures/entity/jeff.png");

    public JeffRenderer(EntityRendererProvider.Context context) {
        super(context, new JeffModel<>(context.bakeLayer(JeffModel.LAYER_LOCATION)), 0.5F);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, JeffEntity entity, float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
                ItemStack stack = entity.getMainHandItem();
                if (!stack.isEmpty()) {
                    poseStack.pushPose();
                    JeffRenderer.this.getModel().body.translateAndRotate(poseStack);
                    JeffRenderer.this.getModel().right_arm.translateAndRotate(poseStack);
                    poseStack.translate(0.05D, 0.55D, -0.15D);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                    poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
                    Minecraft.getInstance().getItemRenderer().renderStatic(entity, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, poseStack, buffer, entity.level(), packedLight, OverlayTexture.NO_OVERLAY, entity.getId());
                    poseStack.popPose();
                }
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(JeffEntity entity) {
        return TEXTURE;
    }

    @Mod.EventBusSubscriber(modid = JeffKillerMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(JeffModel.LAYER_LOCATION, JeffModel::createBodyLayer);
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(JeffKillerMod.JEFF.get(), JeffRenderer::new);
        }
    }
}
