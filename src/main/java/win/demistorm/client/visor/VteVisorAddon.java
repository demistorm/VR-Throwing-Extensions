package win.demistorm.client.visor;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.vmstudio.visor.api.VisorAPI;
import org.vmstudio.visor.api.common.addon.VisorAddon;
import win.demistorm.Platform;
import win.demistorm.client.config.ConfigScreen;

// Visor VTE addon declaration
public class VteVisorAddon implements VisorAddon {

    private static final String ADDON_ID = "vte";

    @Override
    public String getAddonId() {
        return ADDON_ID;
    }

    @Override
    public Component getAddonName() {
        return Component.literal("VR Throwing Extensions");
    }

    @Override
    public String getModId() {
        return Platform.getOwnModId();
    }

    // VTE settings entry
    @Override
    public Screen createAddonSettingsScreen(Screen backScreen) {
        return ConfigScreen.SimpleToggleScreen.create(backScreen);
    }

    @Override
    public void onAddonLoad() {
        VisorAPI.addonManager().getRegistries().tasks()
                .registerComponent(new VisorThrowTask(this));
    }
}
