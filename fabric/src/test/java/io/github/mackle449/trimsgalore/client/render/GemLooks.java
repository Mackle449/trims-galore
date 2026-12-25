package io.github.mackle449.trimsgalore.client.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonElement;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;

/** The shipped styles' {@code gem_dust} data as test fixtures, and the game's own material palettes. */
public final class GemLooks {
	private GemLooks() {
	}

	public static JsonObject style(String name) {
		try (InputStream in = GemLooks.class.getResourceAsStream("/data/trimsgalore/trimsgalore/trim_style/" + name + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** 1.21.11 reads a style's {@code additive} ingredient only with the item registry at hand. */
	static DynamicOps<JsonElement> ops() {
		return RegistryOps.create(JsonOps.INSTANCE, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
	}

	public static TrimPalette palette(String name) {
		return TrimPalette.CODEC.parse(JsonOps.INSTANCE, style(name).getAsJsonObject("gem_dust").get("palette")).getOrThrow();
	}

	public static StyleParams params(String name) {
		return StyleParams.CODEC.parse(JsonOps.INSTANCE, style(name).getAsJsonObject("gem_dust").get("params")).getOrThrow();
	}

	/** {@code standard} as this style's gem dust draws it. */
	@SuppressWarnings("unchecked")
	public static <E extends StyleEffect> E apply(String name, E standard) {
		return (E) StyleSettings.apply(standard, params(name));
	}

	/** The vanilla material palettes in the workbench's order (the game's own copies). */
	public static List<TrimPalette> vanillaMaterials() throws IOException {
		List<TrimPalette> out = new ArrayList<>();
		for (String m : RainbowPulse.MATERIALS) {
			Identifier id = RainbowPulse.materialPalette(m);
			try (InputStream in = GemLooks.class.getResourceAsStream(
					"/assets/" + id.getNamespace() + "/textures/trims/color_palettes/" + id.getPath().substring("trim/".length()) + ".png")) {
				var image = ImageIO.read(in);
				int[] colors = new int[8];
				for (int i = 0; i < 8; i++) {
					colors[i] = image.getRGB(i, 0) | 0xFF000000;
				}
				out.add(TrimPalette.of(colors));
			}
		}
		return out;
	}
}
