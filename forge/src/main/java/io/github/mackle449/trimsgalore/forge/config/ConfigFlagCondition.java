package io.github.mackle449.trimsgalore.forge.config;

import com.google.gson.JsonObject;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.common.crafting.conditions.IConditionSerializer;

/** {@code trimsgalore:config_flag}: loads a resource only when {@code useObsidianInsteadOfCryingObsidian} equals {@code value}. */
public record ConfigFlagCondition(boolean value) implements ICondition {
	private static final ResourceLocation ID = TrimsGalore.id("config_flag");

	public static void register() {
		CraftingHelper.register(new Serializer());
	}

	@Override
	public ResourceLocation getID() {
		return ID;
	}

	@Override
	public boolean test(IContext context) {
		return TrimsGaloreConfig.useObsidian() == value;
	}

	private static final class Serializer implements IConditionSerializer<ConfigFlagCondition> {
		@Override
		public void write(JsonObject json, ConfigFlagCondition condition) {
			json.addProperty("value", condition.value);
		}

		@Override
		public ConfigFlagCondition read(JsonObject json) {
			return new ConfigFlagCondition(GsonHelper.getAsBoolean(json, "value"));
		}

		@Override
		public ResourceLocation getID() {
			return ID;
		}
	}
}
