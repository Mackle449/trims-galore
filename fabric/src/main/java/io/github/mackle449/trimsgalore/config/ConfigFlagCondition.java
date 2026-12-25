package io.github.mackle449.trimsgalore.config;

import com.google.gson.JsonObject;
import io.github.mackle449.trimsgalore.TrimsGalore;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.util.GsonHelper;

/** {@code trimsgalore:config_flag}: loads a resource only when {@code useObsidianInsteadOfCryingObsidian} equals {@code value}. */
public record ConfigFlagCondition(boolean value) {
	public static void register() {
		ResourceConditions.register(TrimsGalore.id("config_flag"), json -> ConfigFlagCondition.read(json).test());
	}

	private static ConfigFlagCondition read(JsonObject json) {
		return new ConfigFlagCondition(GsonHelper.getAsBoolean(json, "value"));
	}

	public boolean test() {
		return TrimsGaloreConfig.useObsidian() == value;
	}
}
