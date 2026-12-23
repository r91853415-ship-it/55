package dev.sonicexe.client;

import dev.sonicexe.SonicExeMod;
import dev.sonicexe.entity.Anim;
import dev.sonicexe.entity.SonicExeEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Рендер Sonic.exe: собственная 3D-модель + светящиеся глаза и трещины (видны в темноте). */
public class SonicExeRenderer extends MobEntityRenderer<SonicExeEntity, SonicExeModel> {
    private static final Identifier TEXTURE = new Identifier(SonicExeMod.MOD_ID, "textures/entity/sonic_exe.png");
    private static final Identifier GLOW = new Identifier(SonicExeMod.MOD_ID, "textures/entity/sonic_exe_glow.png");

    public SonicExeRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new SonicExeModel(ctx.getPart(SonicExeModel.LAYER)), 0.45f);
        this.addFeature(new GlowFeature(this));
    }

    @Override
    public Identifier getTexture(SonicExeEntity entity) {
        return TEXTURE;
    }

    /** Размер зависит от состояния: в ярости и при рыке он крупнее, при глитче "дрожит", при появлении растёт. */
    @Override
    protected void scale(SonicExeEntity entity, MatrixStack matrices, float amount) {
        int an = entity.getAnim();
        float s = 1.0f;
        if (entity.isRaging()) s = 1.08f;
        if (an == Anim.RAGE) s = 1.14f;
        else if (an == Anim.ROAR) s = 1.06f;
        else if (an == Anim.LAUGH) s = 1.03f;
        else if (an == Anim.GLITCH) s = entity.age % 2 == 0 ? 1.04f : 0.92f;
        else if (an == Anim.EMERGE) s = 0.85f + 0.15f * Math.min(1f, (entity.age - entity.getAnimStartAge()) / 30f);
        else if (an == Anim.POWERUP) s = 1.1f + 0.04f * (float) Math.sin(entity.age * 0.6);
        else if (an == Anim.CHAOS) s = 1.04f;
        else if (an == Anim.SCREAM) s = 1.06f;
        else if (an == Anim.METEOR) s = 1.05f;
        s *= 1f + entity.getPhase() * 0.03f;
        matrices.scale(s, s, s);
    }

    private static class GlowFeature extends EyesFeatureRenderer<SonicExeEntity, SonicExeModel> {
        private static final RenderLayer LAYER = RenderLayer.getEyes(GLOW);

        GlowFeature(FeatureRendererContext<SonicExeEntity, SonicExeModel> context) {
            super(context);
        }

        @Override
        public RenderLayer getEyesTexture() {
            return LAYER;
        }

        @Override
        public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, SonicExeEntity entity,
                           float limbAngle, float limbDistance, float tickDelta, float animationProgress,
                           float headYaw, float headPitch) {
            if (entity.isInvisible()) return;   // оглушён -- не светится
            super.render(matrices, vertexConsumers, light, entity, limbAngle, limbDistance, tickDelta,
                    animationProgress, headYaw, headPitch);
        }
    }
}
