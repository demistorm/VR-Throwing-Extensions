package win.demistorm.client.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import win.demistorm.ConfigHelper;
import win.demistorm.ThrownItemDamage;
import win.demistorm.WeaponEffectType;
import win.demistorm.effects.ProjectileEffect;
import win.demistorm.client.VRThrowingExtensionsClient;

// Settings menu
public final class ConfigScreen {

    private ConfigScreen() {}

    public static class SimpleToggleScreen extends Screen {
        private final Screen parent;
        private final Minecraft client = Minecraft.getInstance();
        private boolean throwingEnabledValue = ClientOnlyConfig.ACTIVE.throwingEnabled;
        private WeaponEffectType weaponEffectValue = ConfigHelper.CLIENT.weaponEffect;
        private ThrownItemDamage thrownItemDamageValue = ConfigHelper.CLIENT.thrownItemDamage;
        private boolean aimAssistValue = ConfigHelper.CLIENT.aimAssist;
        private Button throwingButton;
        private Button weaponEffectButton;
        private Button thrownItemDamageButton;
        private Button aimAssistButton;

        protected SimpleToggleScreen(Screen parent) {
            super(Component.literal("VR Throwing Extensions Configuration"));
            this.parent = parent;
        }

        // Create screen for ModMenu
        public static SimpleToggleScreen create(Screen parent) {
            return new SimpleToggleScreen(parent);
        }

        @Override
        protected void init() {
            // Reset config button (top right)
            addRenderableWidget(
                    Button.builder(
                                    Component.literal("Reset"),
                                    btn -> {
                                        // Reset all config values to defaults
                                        throwingEnabledValue = true;
                                        weaponEffectValue = WeaponEffectType.BOOMERANG;
                                        thrownItemDamageValue = ThrownItemDamage.ON;
                                        aimAssistValue = true;

                                        // Reset ConfigHelper.CLIENT to defaults
                                        ConfigHelper.CLIENT.weaponEffect = WeaponEffectType.BOOMERANG;
                                        ConfigHelper.CLIENT.thrownItemDamage = ThrownItemDamage.ON;
                                        ConfigHelper.CLIENT.aimAssist = true;
                                        ConfigHelper.CLIENT.throwableProjectiles = true;
                                        ConfigHelper.CLIENT.placeBlocksOnThrow = false;
                                        ConfigHelper.CLIENT.onlyPlaceLights = false;
                                        ConfigHelper.CLIENT.throwableTNT = true;
                                        ConfigHelper.CLIENT.immersiveMCThrowables = true;
                                        ConfigHelper.CLIENT.throwConflictingItems = true;
                                        ConfigHelper.CLIENT.crouchBehaviorProjectiles = ConfigHelper.CrouchBehavior.NORMAL;
                                        ConfigHelper.CLIENT.crouchBehaviorPlaceBlocks = ConfigHelper.CrouchBehavior.INVERTED;
                                        ConfigHelper.write(ConfigHelper.CLIENT);

                                        // Reset ClientOnlyConfig to defaults
                                        ClientOnlyConfig.ACTIVE.throwingEnabled = true;
                                        ClientOnlyConfig.ACTIVE.bloodEffect = true;
                                        ClientOnlyConfig.ACTIVE.showPancakeCharge = true;
                                        ClientOnlyConfig.write(ClientOnlyConfig.ACTIVE);

                                        // Reset projectile items to defaults
                                        ProjectileEffect.resetProjectileItems();

                                        // Update button messages immediately
                                        if (throwingButton != null) {
                                            throwingButton.setMessage(Component.literal("Throwing: " + (throwingEnabledValue ? "ON" : "OFF")));
                                        }
                                        if (weaponEffectButton != null) {
                                            weaponEffectButton.setMessage(Component.literal("Weapon Effect: " + weaponEffectValue.name()));
                                        }
                                        if (thrownItemDamageButton != null) {
                                            thrownItemDamageButton.setMessage(Component.literal("Thrown Item Damage: " + thrownItemDamageValue.name()));
                                        }
                                        if (aimAssistButton != null) {
                                            aimAssistButton.setMessage(Component.literal("Aim Assist: " + (aimAssistValue ? "ON" : "OFF")));
                                        }
                                    })
                            .bounds(width - 50, 5, 45, 20)
                            .tooltip(Tooltip.create(Component.literal("Reset all settings to default")))
                            .build());

            // Throwing toggle
            throwingButton = Button.builder(
                            Component.literal("Throwing: " + (throwingEnabledValue ? "ON" : "OFF")),
                            btn -> {
                                throwingEnabledValue = !throwingEnabledValue;
                                btn.setMessage(Component.literal(
                                        "Throwing: " + (throwingEnabledValue ? "ON" : "OFF")));
                            })
                    .bounds(width / 2 - 80, height / 6 - 10, 160, 20)
                    .tooltip(Tooltip.create(Component.literal("Enable/disable VR and flatscreen throwing/catching")))
                    .build();
            addRenderableWidget(throwingButton);

            // Weapon effect button
            weaponEffectButton = Button.builder(
                                    Component.literal("Weapon Effect: " + weaponEffectValue.name()),
                                    btn -> {
                                        // Switch between effects
                                        weaponEffectValue = switch (weaponEffectValue) {
                                            case OFF -> WeaponEffectType.BOOMERANG;
                                            case BOOMERANG -> WeaponEffectType.EMBED;
                                            case EMBED -> WeaponEffectType.OFF;
                                        };
                                        btn.setMessage(Component.literal("Weapon Effect: " + weaponEffectValue.name()));
                                    })
                            .bounds(width / 2 - 80, height / 6 + 11, 160, 20)
                            .tooltip(Tooltip.create(Component.literal(
                                    """
                                            OFF: Weapons drop normally
                                            BOOMERANG: Weapons return after hitting (catch them!)
                                            EMBED: Weapons stick in enemies and cause bleeding""")))
                            .build();
            addRenderableWidget(weaponEffectButton);

            // Thrown item damage button
            thrownItemDamageButton = Button.builder(
                                    Component.literal("Thrown Item Damage: " + thrownItemDamageValue.name()),
                                    btn -> {
                                        // Switch between damage modes
                                        thrownItemDamageValue = switch (thrownItemDamageValue) {
                                            case ON -> ThrownItemDamage.WEAPONS_ONLY;
                                            case WEAPONS_ONLY -> ThrownItemDamage.MOBS_ONLY;
                                            case MOBS_ONLY -> ThrownItemDamage.ON;
                                        };
                                        btn.setMessage(Component.literal("Thrown Item Damage: " + thrownItemDamageValue.name()));
                                    })
                            .bounds(width / 2 - 80, height / 6 + 32, 160, 20)
                            .tooltip(Tooltip.create(Component.literal(
                                    """
                                            ON: All thrown items deal damage
                                            WEAPONS_ONLY: Only weapons deal damage
                                            MOBS_ONLY: Thrown items don't damage players""")))
                            .build();
            addRenderableWidget(thrownItemDamageButton);

            // Aim assist button
            aimAssistButton = Button.builder(
                                    Component.literal("Aim Assist: " + (aimAssistValue ? "ON" : "OFF")),
                                    btn -> {
                                        aimAssistValue = !aimAssistValue;
                                        btn.setMessage(Component.literal(
                                                "Aim Assist: " + (aimAssistValue ? "ON" : "OFF")));
                                    })
                            .bounds(width / 2 - 80, height / 6 + 53, 160, 20)
                            .tooltip(Tooltip.create(Component.literal("Helps aim at nearby targets")))
                            .build();
            addRenderableWidget(aimAssistButton);

            // Throwable projectiles button
            addRenderableWidget(
                    Button.builder(
                                    Component.literal("Throwable Projectiles..."),
                                    btn -> client.setScreen(new ThrowableItemsScreen(this)))
                            .bounds(width / 2 - 80, height / 6 + 74, 160, 20)
                            .tooltip(Tooltip.create(Component.literal("Toggle and manage vanilla and modded items to be thrown immersively")))
                            .build());

            // Extras button
            addRenderableWidget(
                    Button.builder(
                                    Component.literal("Extras..."),
                                    btn -> client.setScreen(new ExtrasScreen.ExtrasToggleScreen(this)))
                            .bounds(width / 2 - 80, height / 6 + 95, 160, 20)
                            .tooltip(Tooltip.create(Component.literal("More features and settings")))
                            .build());

            // Done button
            addRenderableWidget(
                    Button.builder(Component.literal("Done"),
                                    btn -> {
                                        ClientOnlyConfig.ACTIVE.throwingEnabled = throwingEnabledValue;
                                        ClientOnlyConfig.write(ClientOnlyConfig.ACTIVE);

                                        ConfigHelper.CLIENT.weaponEffect = weaponEffectValue;
                                        ConfigHelper.CLIENT.thrownItemDamage = thrownItemDamageValue;
                                        ConfigHelper.CLIENT.aimAssist = aimAssistValue;
                                        ConfigHelper.write(ConfigHelper.CLIENT);

                                        if (client.hasSingleplayerServer()) {
                                            ConfigHelper.ACTIVE.weaponEffect = ConfigHelper.CLIENT.weaponEffect;
                                            ConfigHelper.ACTIVE.thrownItemDamage = ConfigHelper.CLIENT.thrownItemDamage;
                                            ConfigHelper.ACTIVE.aimAssist = ConfigHelper.CLIENT.aimAssist;
                                        } else {
                                            // Send config to server for non-authoritative mode
                                            VRThrowingExtensionsClient.sendPlayerConfigToServer();
                                        }
                                        client.setScreen(parent);
                                    })
                            .bounds(width / 2 - 100, height - 30, 200, 20)
                            .build());
        }

        // Esc returns without saving
        @Override
        public void onClose() {
            client.setScreen(parent);
        }

        @Override
        public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
            //? if <=1.20.1
            //renderBackground(context);
            //? else if <=1.21.1
            //renderBackground(context, mouseX, mouseY, delta);
            super.render(context, mouseX, mouseY, delta);
            // Draw title at top
            context.drawCenteredString(font, title, width / 2, 20, 0xFFFFFFFF);
        }
    }
}