package net.oceancanvas.mod.integration;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.oceancanvas.mod.gui.OceanCanvasSettingsScreen;

/** Mod Menu entry point for the canonical Ocean Canvas settings screen. */
public final class OceanCanvasModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        if(net.oceancanvas.mod.OceanCanvas.productionEnabled())return OceanCanvasSettingsScreen::new;
        return net.oceancanvas.mod.gui.NativeManagerScreen::new;
    }
}
