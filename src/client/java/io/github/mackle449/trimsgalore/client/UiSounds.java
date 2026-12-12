package io.github.mackle449.trimsgalore.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** The vanilla button click for the mod's custom-drawn clickables (vanilla widgets click on their own). */
public final class UiSounds {
	private UiSounds() {
	}

	public static void click() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}
}
