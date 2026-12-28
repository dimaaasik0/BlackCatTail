package dev.blackcattail;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.model.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class BlackCatTailClient implements ClientModInitializer {

    private static final Identifier TAIL_TEXTURE =
            Identifier.ofVanilla("textures/block/white_concrete.png");

    private static final Path CONFIG_FILE =
            FabricLoader.getInstance().getConfigDir()
                    .resolve("blackcattail.properties");

    private static final int[] COLORS = {
            0x000000,
            0xFFFFFF,
            0xFF3030,
            0x3060FF,
            0x30CC50,
            0xA040FF,
            0x30DDDD,
            0xFF9820
    };

    private static final String[] COLOR_NAMES = {
            "Чёрный",
            "Белый",
            "Красный",
            "Синий",
            "Зелёный",
            "Фиолетовый",
            "Голубой",
            "Оранжевый"
    };

    private static int colorIndex = 0;
    private static float thickness = 1.0F;

    private static int wetTicks = 0;
    private static boolean wasTouchingWater = false;

    private static KeyBinding openMenuKey;

    @Override
    public void onInitializeClient() {

        loadSettings();

        openMenuKey = KeyBindingHelper.registerKeyBinding(
                new KeyBinding(
                        "key.blackcattail.open_menu",
                        InputUtil.Type.KEYSYM,
                        GLFW.GLFW_KEY_Z,
                        KeyBinding.Category.MISC
                )
        );

        LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
            (entityType, renderer, helper, context) -> {
                if (renderer instanceof PlayerEntityRenderer playerRenderer) {
                    helper.register(new CatTailFeature(playerRenderer));
                }
            }
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {

            while (openMenuKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new TailSettingsScreen());
                }
            }

            if (client.player == null || client.world == null) {
                wasTouchingWater = false;
                wetTicks = 0;
                return;
            }

            boolean inWater = client.player.isTouchingWater();

            if (inWater) {
                wasTouchingWater = true;
                wetTicks = 0;
            } else if (wasTouchingWater) {
                wasTouchingWater = false;
                wetTicks = 90;
            }

            if (wetTicks > 0) {
                wetTicks--;
            }
        });
    }

    private static void loadSettings() {if (!Files.exists(CONFIG_FILE)) {
            saveSettings();
            return;
        }

        Properties properties = new Properties();

        try (InputStream input = Files.newInputStream(CONFIG_FILE)) {
            properties.load(input);

            colorIndex = Integer.parseInt(
                    properties.getProperty("color", "0")
            );

            thickness = Float.parseFloat(
                    properties.getProperty("thickness", "1.0")
            );

            colorIndex = Math.max(0,
                    Math.min(COLORS.length - 1, colorIndex));

            thickness = Math.max(0.5F,
                    Math.min(1.8F, thickness));

        } catch (Exception e) {
            colorIndex = 0;
            thickness = 1.0F;
        }
    }

    private static void saveSettings() {

        Properties properties = new Properties();

        properties.setProperty("color",
                Integer.toString(colorIndex));

        properties.setProperty("thickness",
                Float.toString(thickness));

        try {
            Files.createDirectories(CONFIG_FILE.getParent());

            try (OutputStream output =
                         Files.newOutputStream(CONFIG_FILE)) {
                properties.store(output, "BlackCatTail Settings");
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static final class TailSettingsScreen extends Screen {

        private ButtonWidget colorButton;
        private ButtonWidget thicknessButton;

        TailSettingsScreen() {
            super(Text.literal("BlackCatTail Settings"));
        }

        @Override
        protected void init() {

            int center = width / 2;
            int y = height / 2 - 35;

            colorButton = addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Цвет: " + COLOR_NAMES[colorIndex]),
                            button -> {
                                colorIndex =
                                        (colorIndex + 1) % COLORS.length;

                                saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center - 100, y, 200, 22).build()
            );

            addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("−"),
                            button -> {
                                thickness = Math.max(
                                        0.5F,
                                        thickness - 0.1F
                                );

                                saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center - 100, y + 30, 45, 22).build()
            );

            thicknessButton = addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Толщина: " + thickness),
                            button -> {}
                    ).dimensions(center - 50, y + 30, 100, 22).build()
            );

            addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("+"),
                            button -> {
                                thickness = Math.min(
                                        1.8F,
                                        thickness + 0.1F
                                );

                                saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center + 55, y + 30, 45, 22).build()
            );

            addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Сбросить настройки"),
                            button -> {
                                colorIndex = 0;
                                thickness = 1.0F;saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center - 100, y + 65, 200, 22).build()
            );

            addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Готово"),
                            button -> close()
                    ).dimensions(center - 100, y + 95, 200, 22).build()
            );
        }

        private void updateButtons() {

            if (colorButton != null) {
                colorButton.setMessage(
                        Text.literal("Цвет: " + COLOR_NAMES[colorIndex])
                );
            }

            if (thicknessButton != null) {
                thicknessButton.setMessage(
                        Text.literal(
                                "Толщина: " +
                                String.format("%.1f", thickness)
                        )
                );
            }
        }

        @Override
        public void render(
                DrawContext context,
                int mouseX,
                int mouseY,
                float delta) {

            context.fill(
                    0, 0, width, height,
                    0xC0101018
            );

            super.render(context, mouseX, mouseY, delta);

            context.drawCenteredTextWithShadow(
                    textRenderer,
                    Text.literal("BLACK CAT TAIL"),
                    width / 2,
                    height / 2 - 75,
                    0xFFFFFF
            );

            context.drawCenteredTextWithShadow(
                    textRenderer,
                    Text.literal("Настройки твоего хвоста"),
                    width / 2,
                    height / 2 - 58,
                    0xAAAAAA
            );
        }

        @Override
        public boolean shouldPause() {
            return false;
        }

        @Override
        public void close() {
            saveSettings();
            super.close();
        }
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
                    ModelTransform.origin(0.0F, 9.5F, 2.0F)
            );

            ModelPartData parent = base;

            for (int i = 0; i < segments.length; i++) {

                float width = (i < 3
                        ? 1.45F - i * 0.12F
                        : 1.05F - (i - 3) * 0.12F)
                        * 1.953125F * thickness;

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

            ModelPart current = tailRoot;for (int i = 0; i < segments.length; i++) {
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

            float shakeStrength = wetTicks / 90.0F;
            shakeStrength = Math.max(
                    0.0F,
                    Math.min(1.0F, shakeStrength)
            );

            float shake = (float) Math.sin(time * 0.85F)
                    * 0.42F * shakeStrength;

            tailRoot.pitch =
                    -0.22F + (state.sneaking ? 0.20F : 0.0F);

            tailRoot.yaw =
                    (float) Math.sin(time * 0.10F) * 0.08F
                    + (float) Math.sin(walk * 0.65F)
                    * 0.13F * amount
                    + shake;

            for (int i = 0; i < segments.length; i++) {

                float phase = time * 0.11F - i * 0.55F;

                float segmentShake =
                        (float) Math.sin(time * 0.85F - i * 0.65F)
                        * 0.16F * shakeStrength;

                segments[i].pitch =
                        0.10F + i * 0.075F
                        + (float) Math.sin(phase)
                        * (0.035F + amount * 0.055F)
                        + segmentShake;

                segments[i].yaw =
                        (float) Math.sin(phase * 0.8F)
                        * (0.045F + amount * 0.07F)
                        + (float) Math.sin(
                                time * 0.85F - i * 0.65F
                        ) * 0.12F * shakeStrength;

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
                    null,
                    false,
                    false,
                    0xFF000000 | COLORS[colorIndex],
                    null,
                    0
            );

            matrices.pop();
        }
    }
}
