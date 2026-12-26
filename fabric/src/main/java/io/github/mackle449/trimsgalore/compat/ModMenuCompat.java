package io.github.mackle449.trimsgalore.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import io.github.mackle449.trimsgalore.client.config.ConfigScreen;

/** Mod Menu's "Configure" button opens the config screen; nothing loads this without Mod Menu. */
public class ModMenuCompat implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return ConfigScreen::new;
	}
}
