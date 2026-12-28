package dev.blackcattail;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.model.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;

public final class BlackCatTailClient implements ClientModInitializer {

    private static final Identifier TAIL_TEXTURE =
            Identifier.of("black_cat_tail", "textures/entity/black_tail.png");

    private static int wetTicks = 0;
    private static int particleTimer = 0;
    private static boolean wasTouchingWater = false;

    @Override
    public void onInitializeClient() {

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
            (entityType, renderer, helper, context) -> {
                if (renderer instanceof PlayerEntityRenderer playerRenderer) {
                    helper.register(new CatTailFeature(playerRenderer));
                }
            }
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {

            if (client.player == null || client.world == null) {
                wasTouchingWater = false;
                wetTicks = 0;
                particleTimer = 0;
                return;
            }

            boolean inWater = client.player.isTouchingWater();

            if (inWater) {
                wasTouchingWater = true;
                wetTicks = 0;
                particleTimer = 0;
            } else if (wasTouchingWater) {
                wasTouchingWater = false;
                wetTicks = 60;
                particleTimer = 0;
            }

            if (wetTicks > 0) {
                wetTicks--;
                particleTimer++;

                if (particleTimer >= 2) {
                    particleTimer = 0;

                    double yaw = Math.toRadians(client.player.getYaw());

                    double backX = client.player.getX()
                            - Math.sin(yaw) * 0.42;

                    double backY = client.player.getY() + 0.95;

                    double backZ = client.player.getZ()
                            - Math.cos(yaw) * 0.42;

                    for (int i = 0; i < 4; i++) {
                        double offsetX = (Math.random() - 0.5) * 0.4;
                        double offsetZ = (Math.random() - 0.5) * 0.4;

                        client.world.addImportantParticleClient(
                                ParticleTypes.FALLING_WATER,
                                backX + offsetX,
                                backY + Math.random() * 0.3,
                                backZ + offsetZ,
                                (Math.random() - 0.5) * 0.12,
                                -0.12 - Math.random() * 0.10,
                                (Math.random() - 0.5) * 0.12
                        );
                    }

                    client.world.addImportantParticleClient(
                            ParticleTypes.SPLASH,
                            backX,
                            backY,
                            backZ,
                            (Math.random() - 0.5) * 0.18,
                            0.12,
                            (Math.random() - 0.5) * 0.18
                    );
                }
            }
        });
    }

    private static final class CatTailFeature
            extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {private final ModelPart tailRoot;
        private final ModelPart[] segments = new ModelPart[5];

        CatTailFeature(
                FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
            super(context);

            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();

            ModelPartData base = root.addChild(
                    "tail_root",
                    ModelPartBuilder.create(),
                    ModelTransform.origin(0.0F, 9.5F, 2.0F)
            );

            ModelPartData parent = base;

            for (int i = 0; i < segments.length; i++) {

                float width = (i < 3
                        ? 1.45F - i * 0.12F
                        : 1.05F - (i - 3) * 0.12F) * 1.953125F;

                ModelPartBuilder cube = ModelPartBuilder.create()
                        .uv(0, 0)
                        .cuboid(
                                -width / 2.0F,
                                -width / 2.0F,
                                0.0F,
                                width,
                                width,
                                3.0F
                        );

                ModelPartData child = parent.addChild(
                        "tail_" + i,
                        cube,
                        ModelTransform.origin(
                                0.0F,
                                0.0F,
                                i == 0 ? 0.0F : 2.65F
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
            float time = state.age;

            boolean shaking = wetTicks > 0;

            float shake = shaking
                    ? (float) Math.sin(time * 0.75F) * 0.32F
                    : 0.0F;

            tailRoot.pitch =
                    -0.22F + (state.sneaking ? 0.20F : 0.0F);

            tailRoot.yaw =
                    (float) Math.sin(time * 0.10F) * 0.08F
                    + (float) Math.sin(walk * 0.65F) * 0.13F * amount
                    + shake;

            for (int i = 0; i < segments.length; i++) {

                float phase = time * 0.11F - i * 0.55F;

                segments[i].pitch =
                        0.10F + i * 0.075F
                        + (float) Math.sin(phase)
                        * (0.035F + amount * 0.055F)
                        + (shaking
                        ? (float) Math.sin(time * 0.75F - i * 0.55F) * 0.10F
                        : 0.0F);

                segments[i].yaw =
                        (float) Math.sin(phase * 0.8F)
                        * (0.045F + amount * 0.07F);

                segments[i].roll =
                        (i == segments.length - 1) ? -0.28F : 0.0F;
            }

            matrices.push();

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
