package io.github.mackle449.trimsgalore.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Minimal common config, {@code config/trimsgalore.json}: written with defaults when missing, read once at mod init
 * (a change needs a restart). Bad JSON or a wrongly typed key logs a warning and keeps the default.
 */
public final class TrimsGaloreConfig {
	public static final String FLAG_KEY = "useObsidianInsteadOfCryingObsidian";
	private static final String COMMENT = "Changes need a game restart (and, on a server, the server's value is what players see).";

	/** Use regular obsidian wherever the mod's recipes use crying obsidian. */
	private static volatile boolean useObsidian;

	private TrimsGaloreConfig() {
	}

	public static boolean useObsidian() {
		return useObsidian;
	}

	/** The server's flag as last synced to this client (crying obsidian until received); never read by the server. */
	private static volatile boolean synced;

	public static void setSynced(boolean value) {
		synced = value;
	}

	/** The item the journal's recipe pages show: the server's flag, crying obsidian until received. */
	public static Item displayedItem() {
		return synced ? Items.OBSIDIAN : Items.CRYING_OBSIDIAN;
	}

	/** Sets the flag at runtime (tests). */
	public static void setUseObsidian(boolean value) {
		useObsidian = value;
	}

	/** The block item the mod's recipes ask for. */
	public static Item obsidianItem() {
		return useObsidian ? Items.OBSIDIAN : Items.CRYING_OBSIDIAN;
	}

	/** Parses config text; never throws: anything unusable gives the defaults (flag false). */
	public static boolean parseUseObsidian(String json) {
		try {
			JsonElement root = JsonParser.parseString(json);
			if (!root.isJsonObject()) {
				TrimsGalore.LOGGER.warn("trimsgalore.json is not a JSON object; using defaults");
				return false;
			}
			JsonElement flag = root.getAsJsonObject().get(FLAG_KEY);
			if (flag == null) {
				return false;
			}
			if (flag.isJsonPrimitive() && flag.getAsJsonPrimitive().isBoolean()) {
				return flag.getAsBoolean();
			}
			TrimsGalore.LOGGER.warn("trimsgalore.json: '{}' must be true or false; using false", FLAG_KEY);
		} catch (RuntimeException e) {
			TrimsGalore.LOGGER.warn("trimsgalore.json is not valid JSON ({}); using defaults", e.getMessage());
		}
		return false;
	}

	/** Default file text. */
	public static String defaultText() {
		JsonObject o = new JsonObject();
		o.addProperty("_comment", COMMENT);
		o.addProperty(FLAG_KEY, false);
		return new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(o) + "\n";
	}

	/** Loads (creating the file if missing) at mod init. */
	public static void load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("trimsgalore.json");
		try {
			if (Files.exists(file)) {
				useObsidian = parseUseObsidian(Files.readString(file, StandardCharsets.UTF_8));
			} else {
				Files.createDirectories(file.getParent());
				Files.writeString(file, defaultText(), StandardCharsets.UTF_8);
				useObsidian = false;
			}
		} catch (IOException e) {
			TrimsGalore.LOGGER.warn("Could not read or write {}: {}; using defaults", file, e.getMessage());
			useObsidian = false;
		}
	}
}
