package io.github.mackle449.trimsgalore.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Minimal common config, {@code config/trimsgalore.json}: written with defaults when missing, read once at mod init
 * (a change needs a restart). Bad JSON or a wrongly typed key logs a warning and keeps the default.
 */
public final class TrimsGaloreConfig {
	public static final String FLAG_KEY = "useObsidianInsteadOfCryingObsidian";
	public static final String KNOWLEDGE_KEY = "requireKnowledge";
	public static final String GLOW_KEY = "allowGlow";
	public static final String GRINDSTONE_KEY = "grindstoneStripsTrims";
	public static final String MODDED_PATTERNS_KEY = "moddedPatternsTakeDust";
	public static final String MODDED_MATERIALS_KEY = "moddedMaterialsInDust";
	public static final String DRAWN_KEY = "allowDrawnTrims";
	private static final String COMMENT = "Changes need a game restart (and, on a server, the server's value is what players see).";

	/** Use regular obsidian wherever the mod's recipes use crying obsidian. */
	private static volatile boolean useObsidian;
	/** False = every knowledge gate passes and the journal shows every chapter; knowledge is still counted. */
	private static volatile boolean requireKnowledge = true;
	/** False = no new glow (mortar, smithing, tuner) and existing glowing trims render without it. */
	private static volatile boolean allowGlow = true;
	/** False = the grindstone is vanilla for trimmed pieces and templates. */
	private static volatile boolean grindstoneStripsTrims = true;
	/** False = the generic dust recipe only takes {@code minecraft} patterns. */
	private static volatile boolean moddedPatternsTakeDust = true;
	/** False = no pigments are extracted for modded materials (datapack pigments still count). */
	private static volatile boolean moddedMaterialsInDust = true;

	/** False = no drawings are written, applied or copied, and existing drawn trims render as plain armor. */
	private static volatile boolean allowDrawnTrims = true;

	/** The file's flags. */
	public record Values(boolean useObsidian, boolean requireKnowledge, boolean allowGlow, boolean grindstoneStripsTrims,
			boolean moddedPatternsTakeDust, boolean moddedMaterialsInDust, boolean allowDrawnTrims) {
		public static final Values DEFAULTS = new Values(false, true, true, true, true, true, true);
	}

	private TrimsGaloreConfig() {
	}

	public static boolean useObsidian() {
		return useObsidian;
	}

	public static boolean requireKnowledge() {
		return requireKnowledge;
	}

	public static boolean allowGlow() {
		return allowGlow;
	}

	public static boolean grindstoneStripsTrims() {
		return grindstoneStripsTrims;
	}

	public static boolean moddedPatternsTakeDust() {
		return moddedPatternsTakeDust;
	}

	public static boolean moddedMaterialsInDust() {
		return moddedMaterialsInDust;
	}

	public static boolean allowDrawnTrims() {
		return allowDrawnTrims;
	}

	/** The server's flags as last synced to this client (the defaults until received); never read by the server. */
	private static volatile boolean synced;
	private static volatile boolean syncedRequireKnowledge = true;

	private static volatile boolean syncedAllowGlow = true;
	private static volatile boolean syncedGrindstoneStripsTrims = true;

	private static volatile boolean syncedAllowDrawnTrims = true;

	public static void setSynced(boolean obsidian, boolean knowledge, boolean glow, boolean grindstone, boolean drawnTrims) {
		synced = obsidian;
		syncedRequireKnowledge = knowledge;
		syncedAllowGlow = glow;
		syncedGrindstoneStripsTrims = grindstone;
		syncedAllowDrawnTrims = drawnTrims;
	}

	public static boolean syncedAllowDrawnTrims() {
		return syncedAllowDrawnTrims;
	}

	public static boolean syncedAllowGlow() {
		return syncedAllowGlow;
	}

	public static boolean syncedGrindstoneStripsTrims() {
		return syncedGrindstoneStripsTrims;
	}

	public static boolean syncedRequireKnowledge() {
		return syncedRequireKnowledge;
	}

	/** The item the journal's recipe pages show: the server's flag, crying obsidian until received. */
	public static Item displayedItem() {
		return synced ? Items.OBSIDIAN : Items.CRYING_OBSIDIAN;
	}

	/** Sets the flag at runtime (tests). */
	public static void setUseObsidian(boolean value) {
		useObsidian = value;
	}

	/** Sets the flag at runtime (tests). */
	public static void setRequireKnowledge(boolean value) {
		requireKnowledge = value;
	}

	/** Sets the flag at runtime (tests). */
	public static void setAllowGlow(boolean value) {
		allowGlow = value;
	}

	/** Sets the flag at runtime (tests). */
	public static void setGrindstoneStripsTrims(boolean value) {
		grindstoneStripsTrims = value;
	}

	/** Sets the flag at runtime (tests). */
	public static void setModdedPatternsTakeDust(boolean value) {
		moddedPatternsTakeDust = value;
	}

	/** Sets the flag at runtime (tests). */
	public static void setModdedMaterialsInDust(boolean value) {
		moddedMaterialsInDust = value;
	}

	/** Sets the flag at runtime (tests). */
	public static void setAllowDrawnTrims(boolean value) {
		allowDrawnTrims = value;
	}

	/** The block item the mod's recipes ask for. */
	public static Item obsidianItem() {
		return useObsidian ? Items.OBSIDIAN : Items.CRYING_OBSIDIAN;
	}

	/** Parses config text; never throws: anything unusable gives that key's default. */
	public static Values parse(String json) {
		try {
			JsonElement root = JsonParser.parseString(json);
			if (!root.isJsonObject()) {
				TrimsGalore.LOGGER.warn("trimsgalore.json is not a JSON object; using defaults");
				return Values.DEFAULTS;
			}
			JsonObject o = root.getAsJsonObject();
			return new Values(flag(o, FLAG_KEY, Values.DEFAULTS.useObsidian()),
				flag(o, KNOWLEDGE_KEY, Values.DEFAULTS.requireKnowledge()),
				flag(o, GLOW_KEY, Values.DEFAULTS.allowGlow()),
				flag(o, GRINDSTONE_KEY, Values.DEFAULTS.grindstoneStripsTrims()),
				flag(o, MODDED_PATTERNS_KEY, Values.DEFAULTS.moddedPatternsTakeDust()),
				flag(o, MODDED_MATERIALS_KEY, Values.DEFAULTS.moddedMaterialsInDust()),
				flag(o, DRAWN_KEY, Values.DEFAULTS.allowDrawnTrims()));
		} catch (RuntimeException e) {
			TrimsGalore.LOGGER.warn("trimsgalore.json is not valid JSON ({}); using defaults", e.getMessage());
		}
		return Values.DEFAULTS;
	}

	private static boolean flag(JsonObject o, String key, boolean fallback) {
		JsonElement flag = o.get(key);
		if (flag == null) {
			return fallback;
		}
		if (flag.isJsonPrimitive() && flag.getAsJsonPrimitive().isBoolean()) {
			return flag.getAsBoolean();
		}
		TrimsGalore.LOGGER.warn("trimsgalore.json: '{}' must be true or false; using {}", key, fallback);
		return fallback;
	}

	/** Default file text. */
	public static String defaultText() {
		return text(Values.DEFAULTS);
	}

	/** The file text for these values. */
	public static String text(Values v) {
		JsonObject o = new JsonObject();
		o.addProperty("_comment", COMMENT);
		o.addProperty(FLAG_KEY, v.useObsidian());
		o.addProperty(KNOWLEDGE_KEY, v.requireKnowledge());
		o.addProperty(GLOW_KEY, v.allowGlow());
		o.addProperty(GRINDSTONE_KEY, v.grindstoneStripsTrims());
		o.addProperty(MODDED_PATTERNS_KEY, v.moddedPatternsTakeDust());
		o.addProperty(MODDED_MATERIALS_KEY, v.moddedMaterialsInDust());
		o.addProperty(DRAWN_KEY, v.allowDrawnTrims());
		return new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(o) + "\n";
	}

	/** The file's current values (the defaults if missing or unreadable); what the config screen shows. */
	public static Values readFile() {
		try {
			return parse(Files.readString(file(), StandardCharsets.UTF_8));
		} catch (IOException e) {
			return Values.DEFAULTS;
		}
	}

	/** Writes the file (applies after a restart); false if it could not be written. */
	public static boolean save(Values v) {
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), text(v), StandardCharsets.UTF_8);
			return true;
		} catch (IOException e) {
			TrimsGalore.LOGGER.warn("Could not write {}: {}", file(), e.getMessage());
			return false;
		}
	}

	private static Path file() {
		return Services.PLATFORM.configDir().resolve("trimsgalore.json");
	}

	/** Loads (creating the file if missing) at mod init. */
	public static void load() {
		Path file = file();
		Values values = Values.DEFAULTS;
		try {
			if (Files.exists(file)) {
				values = parse(Files.readString(file, StandardCharsets.UTF_8));
			} else {
				Files.createDirectories(file.getParent());
				Files.writeString(file, defaultText(), StandardCharsets.UTF_8);
			}
		} catch (IOException e) {
			TrimsGalore.LOGGER.warn("Could not read or write {}: {}; using defaults", file, e.getMessage());
		}
		useObsidian = values.useObsidian();
		requireKnowledge = values.requireKnowledge();
		allowGlow = values.allowGlow();
		grindstoneStripsTrims = values.grindstoneStripsTrims();
		moddedPatternsTakeDust = values.moddedPatternsTakeDust();
		moddedMaterialsInDust = values.moddedMaterialsInDust();
		allowDrawnTrims = values.allowDrawnTrims();
	}
}
