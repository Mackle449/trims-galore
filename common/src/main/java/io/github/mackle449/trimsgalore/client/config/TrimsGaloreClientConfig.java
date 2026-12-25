package io.github.mackle449.trimsgalore.client.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.util.Mth;

/**
 * Client-only options, {@code config/trimsgalore-client.json} (same small style as the common {@code trimsgalore.json}):
 * written with defaults when missing, read at client init. Changes from the config screen or
 * {@code /trimsgalore_client effects on|off} take effect at once. Bad JSON or a wrongly typed key logs a warning and
 * keeps the default. The old {@code reduceTrimEffects} key is still read and replaced by the four effect keys.
 */
public final class TrimsGaloreClientConfig {
	public static final String FILE_NAME = "trimsgalore-client.json";
	public static final String REDUCE_KEY = "reduceTrimEffects";
	public static final float DEFAULT_GLOW_STRENGTH = 0.7f;
	private static final String COMMENT = "animateStyles: trim animations. twinklingSparkles, echoingBlooms: those overlays."
		+ " voidedEffect: false draws Voided as a plain colored trim. shaderGlowStrength (0-1): glow under shader packs."
		+ " trimItemIcons: trims on armor item icons. showDrawnTrims: false hides drawn trims on your screen. /trimsgalore_client effects on|off sets the first four.";

	/** The file's options. */
	public record Options(boolean animateStyles, boolean twinklingSparkles, boolean echoingBlooms, boolean voidedEffect,
		float shaderGlowStrength, boolean trimItemIcons, boolean showDrawnTrims) {
		public static final Options DEFAULTS = new Options(true, true, true, true, DEFAULT_GLOW_STRENGTH, true, true);

		public Options {
			shaderGlowStrength = Float.isNaN(shaderGlowStrength) ? DEFAULT_GLOW_STRENGTH : Mth.clamp(shaderGlowStrength, 0f, 1f);
		}

		/** These options with all four effects on or off. */
		public Options withEffects(boolean on) {
			return new Options(on, on, on, on, shaderGlowStrength, trimItemIcons, showDrawnTrims);
		}
	}

	private static volatile Options options = Options.DEFAULTS;

	private TrimsGaloreClientConfig() {
	}

	public static Options options() {
		return options;
	}

	/** Applies the options now without saving (the config screen saves on Done; tests). */
	public static void set(Options value) {
		options = value;
		TrimResolver.setShowDrawnTrims(value.showDrawnTrims()); // trim/ is server-safe, so it is pushed
	}

	/** Turns all four effects off (true) or on, for this session only (tests). */
	public static void setReduceEffects(boolean reduce) {
		set(options.withEffects(!reduce));
	}

	/** Writes the current options; false if the file could not be written (they still apply now). */
	public static boolean save() {
		Path file = file();
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, text(options), StandardCharsets.UTF_8);
			return true;
		} catch (IOException e) {
			TrimsGalore.LOGGER.warn("Could not write {}: {}", file, e.getMessage());
			return false;
		}
	}

	/** Parses config text; never throws: anything unusable gives that key's default. */
	public static Options parse(String json) {
		try {
			JsonElement root = JsonParser.parseString(json);
			if (root == null || !root.isJsonObject()) {
				TrimsGalore.LOGGER.warn("{} is not a JSON object; using defaults", FILE_NAME);
				return Options.DEFAULTS;
			}
			JsonObject o = root.getAsJsonObject();
			// The old key turns all four effects off; a new key, when present, wins over it.
			boolean effects = !flag(o, REDUCE_KEY, false);
			return new Options(flag(o, "animateStyles", effects), flag(o, "twinklingSparkles", effects),
				flag(o, "echoingBlooms", effects), flag(o, "voidedEffect", effects), strength(o), flag(o, "trimItemIcons", true),
				flag(o, "showDrawnTrims", true));
		} catch (RuntimeException e) {
			TrimsGalore.LOGGER.warn("{} is not valid JSON ({}); using defaults", FILE_NAME, e.getMessage());
		}
		return Options.DEFAULTS;
	}

	private static boolean flag(JsonObject o, String key, boolean fallback) {
		JsonElement flag = o.get(key);
		if (flag == null) {
			return fallback;
		}
		if (flag.isJsonPrimitive() && flag.getAsJsonPrimitive().isBoolean()) {
			return flag.getAsBoolean();
		}
		TrimsGalore.LOGGER.warn("{}: '{}' must be true or false; using {}", FILE_NAME, key, fallback);
		return fallback;
	}

	private static float strength(JsonObject o) {
		JsonElement value = o.get("shaderGlowStrength");
		if (value == null) {
			return DEFAULT_GLOW_STRENGTH;
		}
		if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
			return value.getAsFloat();
		}
		TrimsGalore.LOGGER.warn("{}: 'shaderGlowStrength' must be a number; using {}", FILE_NAME, DEFAULT_GLOW_STRENGTH);
		return DEFAULT_GLOW_STRENGTH;
	}

	/** The file text for these options. */
	public static String text(Options v) {
		JsonObject o = new JsonObject();
		o.addProperty("_comment", COMMENT);
		o.addProperty("animateStyles", v.animateStyles());
		o.addProperty("twinklingSparkles", v.twinklingSparkles());
		o.addProperty("echoingBlooms", v.echoingBlooms());
		o.addProperty("voidedEffect", v.voidedEffect());
		o.addProperty("shaderGlowStrength", v.shaderGlowStrength());
		o.addProperty("trimItemIcons", v.trimItemIcons());
		o.addProperty("showDrawnTrims", v.showDrawnTrims());
		return new GsonBuilder().setPrettyPrinting().create().toJson(o) + "\n";
	}

	/** Loads (creating the file if missing, rewriting one with the old key) at client init. */
	public static void load() {
		set(Options.DEFAULTS);
		Path file = file();
		try {
			if (!Files.exists(file)) {
				save();
				return;
			}
			String json = Files.readString(file, StandardCharsets.UTF_8);
			set(parse(json));
			// An unreadable file (parse returns the DEFAULTS instance) is left for the player to fix, not overwritten.
			if (options != Options.DEFAULTS && json.contains("\"" + REDUCE_KEY + "\"")) {
				save();
			}
		} catch (IOException e) {
			TrimsGalore.LOGGER.warn("Could not read {}: {}; using defaults", file, e.getMessage());
		}
	}

	private static Path file() {
		return Services.PLATFORM.configDir().resolve(FILE_NAME);
	}
}
