package com.jeff.killermod.client;

import com.jeff.killermod.JeffKillerMod;
import com.jeff.killermod.entity.JeffEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class JeffModel<T extends JeffEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation(JeffKillerMod.MODID, "jeff"), "main");

    public final ModelPart body;
    public final ModelPart head;
    public final ModelPart right_arm;
    public final ModelPart left_arm;
    public final ModelPart right_leg;
    public final ModelPart left_leg;

    public JeffModel(ModelPart root) {
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.right_arm = this.body.getChild("right_arm");
        this.left_arm = this.body.getChild("left_arm");
        this.right_leg = this.body.getChild("right_leg");
        this.left_leg = this.body.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-4.0F, -15.0F, -1.0F, 8.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 12.0F, 0.0F));

        body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0F, -8.0F, -3.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, -15.0F, 0.0F));

        body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(32, 34).addBox(-1.0F, -4.0F, -1.0F, 4.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(5.0F, -11.0F, 0.0F));

        body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(16, 34).addBox(-3.0F, -4.0F, -1.0F, 4.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-5.0F, -11.0F, 0.0F));

        body.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(24, 16).addBox(-3.0F, -2.0F, -1.0F, 4.0F, 14.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(3.0F, 0.0F, 0.0F));

        body.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 33).addBox(-3.0F, -2.0F, -1.0F, 4.0F, 14.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-1.0F, 0.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.head.yRot = netHeadYaw * ((float) Math.PI / 180F);
        this.head.xRot = headPitch * ((float) Math.PI / 180F);

        this.right_leg.xRot = Mth.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;
        this.left_leg.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;
        this.right_arm.xRot = Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount;
        this.left_arm.xRot = Mth.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;

        // Анимация нарастающей тряски (зависит от дней без убийства)
        float shake = entity.getAgitationLevel() * 0.04F;
        if (shake > 0.0F) {
            this.head.zRot = Mth.sin(ageInTicks * 2.5F) * shake;
            this.head.xRot += Mth.cos(ageInTicks * 3.1F) * shake * 0.5F;
            this.body.zRot = Mth.cos(ageInTicks * 2.2F) * (shake * 0.4F);
        } else {
            this.head.zRot = 0.0F;
            this.body.zRot = 0.0F;
        }

        // Поднимает руку, если в ней железный меч при атаке
        if (entity.isAttackingMode()) {
            this.right_arm.xRot = -1.6F + Mth.sin(ageInTicks * 0.5F) * 0.1F;
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        body.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
