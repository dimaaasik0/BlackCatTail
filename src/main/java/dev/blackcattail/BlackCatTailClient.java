package dev.blackcattail;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.model.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public final class BlackCatTailClient implements ClientModInitializer {

    private static final Identifier TAIL_TEXTURE =
            Identifier.of("black_cat_tail", "textures/entity/black_tail.png");

    @Override
    public void onInitializeClient() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
            (entityType, renderer, helper, context) -> {
                if (renderer instanceof PlayerEntityRenderer playerRenderer) {
                    helper.register(new CatTailFeature(playerRenderer));
                }
            }
        );
    }

    private static final class CatTailFeature
            extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

        private final ModelPart tailRoot;
        private final ModelPart[] segments = new ModelPart[5];

        CatTailFeature(
                FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
            super(context);

            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();

            ModelPartData base = root.addChild(
                    "tail_root",
                    ModelPartBuilder.create(),
                    ModelTransform.origin(0.0F, 0.0F, 2.2F)
            );

            ModelPartData parent = base;

            for (int i = 0; i < segments.length; i++) {
                float width = i < 3
                        ? 1.45F - i * 0.12F
                        : 1.05F - (i - 3) * 0.12F;

                float depth = width;

                ModelPartBuilder cube = ModelPartBuilder.create()
                        .uv(0, 0)
                        .cuboid(
                                -width / 2.0F,
                                0.0F,
                                -depth / 2.0F,
                                width,
                                3.0F,
                                depth
                        );

                ModelPartData child = parent.addChild(
                        "tail_" + i,
                        cube,
                        ModelTransform.origin(
                                0.0F,
                                i == 0 ? 0.0F : 2.65F,
                                i == 0 ? 0.0F : 0.95F
                        )
                );

                parent = child;
            }

            TexturedModelData modelData =
                    TexturedModelData.of(data, 16, 16);

            this.tailRoot =
                    modelData.createModel().getChild("tail_root");

            ModelPart current = tailRoot;

            for (int i = 0; i < segments.length; i++) {
                current = current.getChild("tail_" + i);
                this.segments[i] = current;
            }
        }

        @Override
        public void render(
                MatrixStack matrices,
                OrderedRenderCommandQueue queue,
                int light,
                PlayerEntityRenderState state,
                float limbAngle,
                float limbDistance) {

            if (state.invisible) return;

            float walk = state.limbSwingAnimationProgress;
            float amount = Math.min(1.0F, state.limbSwingAmplitude);
            float time = state.age;// Tail attachment and movement.
            tailRoot.pitch =
                    -0.22F + (state.sneaking ? 0.20F : 0.0F);

            tailRoot.yaw =
                    (float) Math.sin(time * 0.10F) * 0.08F
                    + (float) Math.sin(walk * 0.65F) * 0.13F * amount;

            // Animate all five tail segments.
            for (int i = 0; i < segments.length; i++) {
                float phase = time * 0.11F - i * 0.55F;

                segments[i].pitch =
                        0.10F + i * 0.075F
                        + (float) Math.sin(phase)
                        * (0.035F + amount * 0.055F);

                segments[i].yaw =
                        (float) Math.sin(phase * 0.8F)
                        * (0.045F + amount * 0.07F);

                segments[i].roll =
                        (i == segments.length - 1) ? -0.28F : 0.0F;
            }

            matrices.push();

            // Follow the player's torso rotation and crouching pose.
            getContextModel().body.applyTransform(matrices);

            queue.submitModelPart(
                    tailRoot,
                    matrices,
                    RenderLayers.entityCutoutNoCull(TAIL_TEXTURE),
                    light,
                    OverlayTexture.DEFAULT_UV,
                    null
            );

            matrices.pop();
        }
    }
}
