package com.yab1oko.yblkships.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import com.yab1oko.yblkships.client.ShipSettings;

public final class ModMenuIntegration implements ModMenuApi {
    @Override public ConfigScreenFactory<ShipSettings> getModConfigScreenFactory() {
        return ShipSettings::new;
    }
}
