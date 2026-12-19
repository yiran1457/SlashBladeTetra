package net.yiran.sbtetra.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mods.flammpfeil.slashblade.capability.concentrationrank.IConcentrationRank;
import mods.flammpfeil.slashblade.client.renderer.entity.SlashEffectRenderer;
import mods.flammpfeil.slashblade.client.renderer.model.BladeModelManager;
import mods.flammpfeil.slashblade.client.renderer.model.obj.Face;
import mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject;
import mods.flammpfeil.slashblade.client.renderer.util.BladeRenderState;
import mods.flammpfeil.slashblade.client.renderer.util.MSAutoCloser;
import mods.flammpfeil.slashblade.entity.EntitySlashEffect;
import mods.flammpfeil.slashblade.event.client.SlashEffectRenderConsumerInitEvent;
import mods.flammpfeil.slashblade.event.client.SlashEffectRenderConsumerRegistry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.yiran.sbtetra.Config;

public final class SBTSlashEffectRenderers {

    private SBTSlashEffectRenderers() {
    }

    public static float getBrightness(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        return (r * 0.2126f + g * 0.7152f + b * 0.0722f) / 255f;
    }

    /**
     * 暂时因为拔刀剑的发布问题，这个无法使用
     */
    public static void onRegisterConsumers(SlashEffectRenderConsumerInitEvent event) {
        event.register(new ResourceLocation("slashblade", "slash_effect"),
                SBTSlashEffectRenderers::renderSlashEffect);
    }
    //暂用fmlclientsetupevent代替
//    public static void onRegisterConsumers(FMLClientSetupEvent event) {
//        event.enqueueWork(() -> {
//            SlashEffectRenderConsumerRegistry.register(new ResourceLocation("slashblade", "slash_effect"),
//                    SBTSlashEffectRenderers::renderSlashEffect);
//        });
//    }

    private static final ResourceLocation MODEL =
            new ResourceLocation("slashblade", "model/util/slash.obj");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("slashblade", "model/util/slash.png");

    public static void renderSlashEffect(SlashEffectRenderer<?> renderer, EntitySlashEffect entity,
                                         float entityYaw, float partialTicks, PoseStack poseStack,
                                         MultiBufferSource buffer, int packedLight) {
        if (!Config.Client.EnableRenderWrapper.get()) {
            SlashEffectRenderer.SlashEffectRenderConsumer.DEFAULT
                    .render(renderer, entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
            return;
        }

        try (MSAutoCloser ignored = MSAutoCloser.pushMatrix(poseStack)) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-Mth.lerp(partialTicks, entity.yRotO, entity.getYRot()) - 90.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, entity.xRotO, entity.getXRot())));
            poseStack.mulPose(Axis.XP.rotationDegrees(entity.getRotationRoll()));

            WavefrontObject model = BladeModelManager.getInstance().getModel(MODEL);
            int lifetime = entity.getLifetime();
            float progress = Math.min((float) lifetime, entity.tickCount + partialTicks) / lifetime;
            double deathTime = lifetime;
            double baseAlpha = Math.min(deathTime,
                    Math.max(0.0F, lifetime - entity.tickCount - partialTicks)) / deathTime;
            baseAlpha = -Math.pow(baseAlpha - 1.0, 4.0) + 1.0;

            poseStack.mulPose(Axis.YP.rotationDegrees(entity.getRotationOffset() - 135.0F * progress));
            poseStack.scale(1.0F, 0.25F, 1.0F);
            poseStack.scale(1.2F, 1.2F, 1.2F);

            float yscale = 0.03F;
            float scale = entity.getBaseSize() * Mth.lerp(progress, 0.03F, 0.035F);

            int color = entity.getColor() & 0xFFFFFF;
            IConcentrationRank.ConcentrationRanks rank = entity.getRankCode();
            if (rank.level < IConcentrationRank.ConcentrationRanks.C.level) {
                color = 0x555555;
            }

            double alphaMul = Config.Client.SlashEffectAlphaMultiplier.get();
            int alpha = Mth.clamp((int) (255.0 * baseAlpha * alphaMul), 0, 255) << 24;
            float minLum = Config.Client.SlashEffectMinLuminance.get().floatValue();
            float brightness = getBrightness(color);
            // 在阈值附近平滑过渡：暗色保留标准混合底色，亮色渐入加法辉光
            float luminousRatio = minLum <= 0.0F ? 1.0F : Mth.clamp(brightness / minLum, 0.0F, 1.0F);

            if (IConcentrationRank.ConcentrationRanks.S.level <= rank.level) {
                try (MSAutoCloser ignoredInner = MSAutoCloser.pushMatrix(poseStack)) {
                    float windscale = entity.getBaseSize() * Mth.lerp(progress, 0.035F, 0.03F);
                    poseStack.scale(windscale, yscale, windscale);
                    Face.setAlphaOverride(Face.alphaOverrideYZZ);
                    Face.setUvOperator(1.0F, 1.0F, 0.0F, -0.8F + progress * 0.3F);
                    BladeRenderState.setCol(0x222222 | alpha);
                    BladeRenderState.renderOverridedColorWrite(
                            ItemStack.EMPTY, model, "base", TEXTURE, poseStack, buffer, packedLight);
                }
            }

            if (IConcentrationRank.ConcentrationRanks.D.level <= rank.level) {
                try (MSAutoCloser ignoredInner = MSAutoCloser.pushMatrix(poseStack)) {
                    poseStack.scale(scale, yscale, scale);
                    Face.setAlphaOverride(Face.alphaOverrideYZZ);
                    Face.setUvOperator(1.0F, 1.0F, 0.0F, -0.35F + progress * -0.15F);
                    BladeRenderState.setCol(color | alpha);
                    BladeRenderState.renderOverridedColorWrite(
                            ItemStack.EMPTY, model, "base", TEXTURE, poseStack, buffer, packedLight);
                }
            }

            if (IConcentrationRank.ConcentrationRanks.B.level <= rank.level) {
                try (MSAutoCloser ignoredInner = MSAutoCloser.pushMatrix(poseStack)) {
                    float windscale = entity.getBaseSize() * Mth.lerp(progress, 0.03F, 0.0375F);
                    poseStack.scale(windscale, yscale, windscale);
                    Face.setAlphaOverride(Face.alphaOverrideYZZ);
                    Face.setUvOperator(1.0F, 1.0F, 0.0F, -0.5F + progress * -0.2F);
                    BladeRenderState.setCol(0x404040 | alpha);
                    BladeRenderState.renderOverridedLuminous(
                            ItemStack.EMPTY, model, "base", TEXTURE, poseStack, buffer, packedLight);
                }
            }

            try (MSAutoCloser ignoredInner = MSAutoCloser.pushMatrix(poseStack)) {
                poseStack.scale(scale, yscale, scale);
                Face.setAlphaOverride(Face.alphaOverrideYZZ);
                Face.setUvOperator(1.0F, 1.0F, 0.0F, -0.35F + progress * -0.15F);
                if (luminousRatio < 1.0F) {
                    int baseLayerAlpha = Mth.clamp((int) (255.0 * baseAlpha * alphaMul * (1.0F - luminousRatio * 0.5F)), 0, 255) << 24;
                    BladeRenderState.setCol(color | baseLayerAlpha);
                    BladeRenderState.renderOverrided(
                            ItemStack.EMPTY, model, "base", TEXTURE, poseStack, buffer, packedLight);
                }
                if (luminousRatio > 0.0F) {
                    int lumAlpha = Mth.clamp((int) (255.0 * baseAlpha * alphaMul * luminousRatio), 0, 255) << 24;
                    BladeRenderState.setCol(color | lumAlpha);
                    BladeRenderState.renderOverridedLuminous(
                            ItemStack.EMPTY, model, "base", TEXTURE, poseStack, buffer, packedLight);
                }
            }
        }
    }
}