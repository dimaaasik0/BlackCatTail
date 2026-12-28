package dev.blackcattail;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.sound.SoundEvents;

import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.model.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

import org.lwjgl.glfw.GLFW;

import java.io.*;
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
            0x000000, 0xFFFFFF, 0xFF3030, 0x3060FF,
            0x30CC50, 0xA040FF, 0x30DDDD, 0xFF9820,
            0xFF69B4, 0xFFFF00, 0x795548, 0x808080,
            0x00FF99, 0xFF00AA, 0x6633CC, 0x8B0000
    };

    private static final String[] COLOR_NAMES = {
            "Чёрный", "Белый", "Красный", "Синий",
            "Зелёный", "Фиолетовый", "Голубой", "Оранжевый",
            "Розовый", "Жёлтый", "Коричневый", "Серый",
            "Неоновый", "Малиновый", "Пурпурный", "Тёмно-красный"
    };

    private static int style = 0;
    private static int colorIndex = 0;
    private static float thickness = 1.0F;

    private static boolean meowEnabled = true;
    private static int previousHurtTime = 0;

    private static int wetTicks = 0;
    private static boolean wasTouchingWater = false;

    private static int hitTicks = 0;
    private static int dangerTicks = 0;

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
                hitTicks = 0;
                dangerTicks = 0;
                previousHurtTime = 0;
                return;
            }var player = client.player;

            // Мяуканье только при получении урона игроком.
            // Атаки самого игрока на мобов звук не вызывают.
            int currentHurtTime = player.hurtTime;

            if (currentHurtTime > previousHurtTime
                    && currentHurtTime > 0
                    && style == 3
                    && meowEnabled) {

                player.playSound(
                        SoundEvents.ENTITY_CAT_HURT,
                        0.9F,
                        1.0F
                );
            }

            previousHurtTime = currentHurtTime;

            // Реакция хвоста на удар.
            if (currentHurtTime > 0) {
                hitTicks = 18;
                dangerTicks = Math.min(100, dangerTicks + 3);
            } else if (hitTicks > 0) {
                hitTicks--;
            }

            // Поиск враждебных мобов.
            boolean hostileNearby =
                    !client.world.getEntitiesByClass(
                            HostileEntity.class,
                            player.getBoundingBox().expand(7.0),
                            mob -> mob.isAlive()
                    ).isEmpty();

            if (hostileNearby) {
                dangerTicks = Math.min(100, dangerTicks + 1);
            } else {
                dangerTicks = Math.max(0, dangerTicks - 1);
            }

            // Реакция на воду.
            boolean inWater = player.isTouchingWater();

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

    private static void loadSettings() {

        if (!Files.exists(CONFIG_FILE)) {
            saveSettings();
            return;
        }

        Properties p = new Properties();

        try (InputStream input = Files.newInputStream(CONFIG_FILE)) {
            p.load(input);

            colorIndex = Integer.parseInt(p.getProperty("color", "0"));
            thickness = Float.parseFloat(p.getProperty("thickness", "1.0"));
            style = Integer.parseInt(p.getProperty("style", "0"));

            meowEnabled = Boolean.parseBoolean(
                    p.getProperty("meow", "true")
            );

            colorIndex = Math.max(0, Math.min(COLORS.length - 1, colorIndex));
            thickness = Math.max(0.5F, Math.min(3.0F, thickness));
            style = Math.max(0, Math.min(3, style));

        } catch (Exception e) {
            colorIndex = 0;
            thickness = 1.0F;
            style = 0;
            meowEnabled = true;
        }
    }

    private static void saveSettings() {

        Properties p = new Properties();

        p.setProperty("color", Integer.toString(colorIndex));
        p.setProperty("thickness", Float.toString(thickness));
        p.setProperty("style", Integer.toString(style));
        p.setProperty("meow", Boolean.toString(meowEnabled));

        try {
            Files.createDirectories(CONFIG_FILE.getParent());

            try (OutputStream output = Files.newOutputStream(CONFIG_FILE)) {
                p.store(output, "BlackCatTail Settings");
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static int getSegmentColor(int index) {

        // Белая основа и розовый кончик.
        if (style == 3) {
            if (index < 3) {
                return 0xFFFFFF;
            }

            if (index == 3) {
                return 0xF5A6C8;
            }

            return 0xFF70B5;
        }

        if (style == 2) {
            if (index < 2) {
                return index == 0 ? 0x315BBA : 0x24458F;
            }

            return index % 2 == 0 ? 0x55A832 : 0x347D28;
        }

        if (style == 1) {
            int base = COLORS[colorIndex];

            if (index % 2 == 0) {
                return base;
            }return (base ^ 0x00FFFFFF) & 0x00FFFFFF;
        }

        return COLORS[colorIndex];
    }

    private static final class TailSettingsScreen extends Screen {

        private ButtonWidget colorButton;
        private ButtonWidget styleButton;
        private ButtonWidget thicknessButton;
        private ButtonWidget meowButton;

        TailSettingsScreen() {
            super(Text.literal("BlackCatTail Settings"));
        }

        @Override
        protected void init() {

            int center = width / 2;
            int y = height / 2 - 85;

            colorButton = addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Цвет: " + COLOR_NAMES[colorIndex]),
                            button -> {
                                colorIndex = (colorIndex + 1) % COLORS.length;
                                saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center - 105, y, 210, 22).build()
            );

            styleButton = addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Стиль: " + getStyleName()),
                            button -> {
                                style = (style + 1) % 4;
                                saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center - 105, y + 27, 210, 22).build()
            );

            addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("−"),
                            button -> {
                                thickness = Math.max(0.5F, thickness - 0.1F);
                                saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center - 105, y + 54, 45, 22).build()
            );

            thicknessButton = addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Толщина: " + thickness),
                            button -> {}
                    ).dimensions(center - 55, y + 54, 110, 22).build()
            );

            addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("+"),
                            button -> {
                                thickness = Math.min(3.0F, thickness + 0.1F);
                                saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center + 60, y + 54, 45, 22).build()
            );

            meowButton = addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Мяуканье: " + getMeowName()),
                            button -> {
                                meowEnabled = !meowEnabled;
                                saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center - 105, y + 84, 210, 22).build()
            );

            addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Сбросить настройки"),
                            button -> {
                                colorIndex = 0;
                                thickness = 1.0F;
                                style = 0;
                                meowEnabled = true;
                                saveSettings();
                                updateButtons();
                            }
                    ).dimensions(center - 105, y + 114, 210, 22).build()
            );

            addDrawableChild(
                    ButtonWidget.builder(
                            Text.literal("Готово"),
                            button -> close()
                    ).dimensions(center - 105, y + 144, 210, 22).build()
            );
        }private String getMeowName() {
            return meowEnabled ? "Включено" : "Выключено";
        }

        private String getStyleName() {
            if (style == 1) return "Пятнистый";
            if (style == 2) return "Zombie Tail";
            if (style == 3) return "Пушистый фурри";
            return "Однотонный";
        }

        private void updateButtons() {

            if (colorButton != null) {
                colorButton.setMessage(
                        Text.literal("Цвет: " + COLOR_NAMES[colorIndex]));
            }

            if (styleButton != null) {
                styleButton.setMessage(
                        Text.literal("Стиль: " + getStyleName()));
            }

            if (thicknessButton != null) {
                thicknessButton.setMessage(
                        Text.literal("Толщина: " +
                                String.format("%.1f", thickness) + "x"));
            }

            if (meowButton != null) {
                meowButton.setMessage(
                        Text.literal("Мяуканье: " + getMeowName()));
            }
        }

        @Override
        public void render(
                DrawContext context,
                int mouseX,
                int mouseY,
                float delta) {

            context.fill(0, 0, width, height, 0xC0101018);
            super.render(context, mouseX, mouseY, delta);

            context.drawCenteredTextWithShadow(
                    textRenderer,
                    Text.literal("BLACK CAT TAIL"),
                    width / 2,
                    height / 2 - 112,
                    0xFFFFFF
            );

            context.drawCenteredTextWithShadow(
                    textRenderer,
                    Text.literal("Настройки хвоста"),
                    width / 2,
                    height / 2 - 98,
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
        private final ModelPart[] fluffyCores = new ModelPart[5];
        private final ModelPart[] furTufts = new ModelPart[5];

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

            for (int i = 0; i < segments.length; i++) {

                float width =
                        (i < 3
                                ? 1.45F - i * 0.12F
                                : 1.05F - (i - 3) * 0.12F)
                                * 1.953125F;

                // Обычный сегмент.
                base.addChild(
                        "tail_" + i,
                        ModelPartBuilder.create()
                                .uv(0, 0)
                                .cuboid(
                                        -width / 2.0F,
                                        -width / 2.0F,
                                        0.0F,
                                        width,
                                        width,
                                        3.0F
                                ),
                        ModelTransform.origin(0.0F, 0.0F, 0.0F)
                );// Объёмная основа пушистого хвоста.
                base.addChild(
                        "fluffy_core_" + i,
                        ModelPartBuilder.create()
                                .uv(0, 0)
                                .cuboid(
                                        -1.85F,
                                        -1.85F,
                                        -0.08F,
                                        3.7F,
                                        3.7F,
                                        3.2F
                                ),
                        ModelTransform.origin(0.0F, 0.0F, 0.0F)
                );

                // Прядки шерсти.
                ModelPartBuilder fur = ModelPartBuilder.create();

                fur.uv(0, 0).cuboid(
                        -2.15F, -1.15F, 0.35F,
                        0.65F, 0.85F, 2.2F
                );

                fur.uv(0, 0).cuboid(
                        1.50F, -1.15F, 0.35F,
                        0.65F, 0.85F, 2.2F
                );

                fur.uv(0, 0).cuboid(
                        -1.35F, -2.15F, 0.55F,
                        0.85F, 0.65F, 2.0F
                );

                fur.uv(0, 0).cuboid(
                        -1.35F, 1.50F, 0.55F,
                        0.85F, 0.65F, 2.0F
                );

                fur.uv(0, 0).cuboid(
                        -1.85F, -1.55F, 1.0F,
                        0.65F, 0.55F, 1.7F
                );

                fur.uv(0, 0).cuboid(
                        1.20F, 0.85F, 0.7F,
                        0.65F, 0.55F, 1.9F
                );

                fur.uv(0, 0).cuboid(
                        -0.35F, -2.0F, 1.4F,
                        0.7F, 0.55F, 1.4F
                );

                fur.uv(0, 0).cuboid(
                        -0.35F, 1.45F, 1.2F,
                        0.7F, 0.55F, 1.5F
                );

                base.addChild(
                        "fur_tufts_" + i,
                        fur,
                        ModelTransform.origin(0.0F, 0.0F, 0.0F)
                );
            }

            TexturedModelData modelData =
                    TexturedModelData.of(data, 16, 16);

            ModelPart model = modelData.createModel();

            this.tailRoot = model.getChild("tail_root");

            for (int i = 0; i < segments.length; i++) {
                segments[i] = tailRoot.getChild("tail_" + i);
                fluffyCores[i] = tailRoot.getChild("fluffy_core_" + i);
                furTufts[i] = tailRoot.getChild("fur_tufts_" + i);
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

            float shakeStrength = Math.max(
                    0.0F,
                    Math.min(1.0F, wetTicks / 90.0F)
            );

            float danger = Math.max(
                    0.0F,
                    Math.min(1.0F, dangerTicks / 100.0F)
            );

            float hitShake = Math.max(
                    0.0F,
                    Math.min(1.0F, hitTicks / 18.0F)
            );

            boolean fluffy = style == 3;

            tailRoot.pitch =
                    -0.28F
                    + (state.sneaking ? 0.20F : 0.0F)
                    - danger * 0.10F
                    - danger * 0.18F
                    + (float) Math.sin(time * 0.075F) * 0.09F;

            tailRoot.yaw =
                    (float) Math.sin(time * 0.10F) * 0.12F
                    + (float) Math.sin(walk * 0.65F) * 0.16F * amount
                    + (float) Math.sin(time * 0.85F)
                    * 0.30F * shakeStrength;tailRoot.roll =
                    (float) Math.sin(time * 0.08F) * 0.07F
                    + (float) Math.sin(time * 1.8F) * 0.025F * danger;

            float[] wrapYaw = {
                    0.15F, 0.40F, 0.75F, 1.05F, 1.30F
            };

            float[] wrapPitch = {
                    -0.05F, -0.15F, -0.30F, -0.45F, -0.55F
            };

            matrices.push();

            getContextModel().body.applyTransform(matrices);
            tailRoot.applyTransform(matrices);

            for (int i = 0; i < segments.length; i++) {

                float phase = time * 0.13F - i * 0.72F;
                float tipStrength = 1.0F + i * 0.22F;

                float pitch =
                        0.10F
                        + (float) Math.sin(phase)
                        * (0.10F + amount * 0.13F)
                        * tipStrength;

                float yaw =
                        (float) Math.sin(phase * 0.85F)
                        * (0.10F + amount * 0.14F)
                        * tipStrength;

                float roll =
                        (float) Math.sin(phase * 0.7F)
                        * (0.045F + amount * 0.055F);

                // Дрожь рядом с мобом.
                pitch += (float) Math.sin(time * 1.7F + i * 1.2F)
                        * 0.025F * danger;

                yaw += (float) Math.sin(time * 2.0F + i * 0.9F)
                        * 0.035F * danger;

                // Дрожь после получения удара.
                pitch += (float) Math.sin(time * 5.2F + i * 1.5F)
                        * 0.065F * hitShake;

                yaw += (float) Math.sin(time * 6.0F + i * 1.1F)
                        * 0.055F * hitShake;

                // Встряхивание после выхода из воды.
                pitch += (float) Math.sin(time * 0.85F - i * 0.65F)
                        * 0.13F * shakeStrength;

                yaw += (float) Math.sin(time * 0.85F - i * 0.65F)
                        * 0.10F * shakeStrength;

                // Обхватывание ноги при опасности.
                yaw += wrapYaw[i] * danger;
                pitch += wrapPitch[i] * danger;

                if (i == 3) {
                    roll += 0.35F * danger;
                }

                if (i == 4) {
                    yaw += 0.55F * danger;
                    pitch -= 0.30F * danger;
                    roll += 0.75F * danger;
                }

                matrices.push();
                matrices.scale(thickness, thickness, 1.0F);

                int color = 0xFF000000 | getSegmentColor(i);

                // Пушистая геометрия включается при выборе стиля 3.
                if (fluffy) {

                    queue.submitModelPart(
                            fluffyCores[i],
                            matrices,
                            RenderLayers.entityCutoutNoCull(TAIL_TEXTURE),
                            light,
                            OverlayTexture.DEFAULT_UV,
                            null,
                            false,
                            false,
                            color,
                            null,
                            0
                    );

                    queue.submitModelPart(
                            furTufts[i],
                            matrices,
                            RenderLayers.entityCutoutNoCull(TAIL_TEXTURE),
                            light,
                            OverlayTexture.DEFAULT_UV,
                            null,
                            false,
                            false,
                            color,
                            null,
                            0
                    );
                }

                // Основной сегмент хвоста.
                queue.submitModelPart(segments[i],
                        matrices,
                        RenderLayers.entityCutoutNoCull(TAIL_TEXTURE),
                        light,
                        OverlayTexture.DEFAULT_UV,
                        null,
                        false,
                        false,
                        color,
                        null,
                        0
                );

                matrices.pop();

                matrices.multiply(
                        RotationAxis.POSITIVE_Z.rotation(roll));

                matrices.multiply(
                        RotationAxis.POSITIVE_Y.rotation(yaw));

                matrices.multiply(
                        RotationAxis.POSITIVE_X.rotation(pitch));

                matrices.translate(0.0, 0.0, 2.65 / 16.0);
            }

            matrices.pop();
        }
    }
}
