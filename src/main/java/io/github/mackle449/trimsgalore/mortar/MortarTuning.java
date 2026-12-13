package io.github.mackle449.trimsgalore.mortar;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.io.Reader;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The mortar's tunable numbers, from {@code data/trimsgalore/trimsgalore/mortar_tuning.json} (id
 * {@code trimsgalore:mortar_tuning}; the top pack's file wins). All fields are optional.
 *
 * @param dustsPerGem special dusts one stylish gem covers in the bowl
 */
public record MortarTuning(int dustsPerGem) {
	public static final Identifier ID = TrimsGalore.id("mortar_tuning");
	private static final Identifier FILE = TrimsGalore.id("trimsgalore/mortar_tuning.json");

	public static final Codec<MortarTuning> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.intRange(1, 8).optionalFieldOf("dusts_per_gem", 1).forGetter(MortarTuning::dustsPerGem)
	).apply(i, MortarTuning::new));

	/** What the JSON says when every field is left out (and what a server uses before the first load). */
	public static final MortarTuning DEFAULT = CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();

	private static volatile MortarTuning current = DEFAULT;

	/** The tuning of the running server. */
	public static MortarTuning current() {
		return current;
	}

	/** Registers the datapack reload listener that fills {@link #current()}. */
	public static void register() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(ID, new Loader());
	}

	private static final class Loader extends SimplePreparableReloadListener<MortarTuning> {
		@Override
		protected MortarTuning prepare(ResourceManager manager, ProfilerFiller profiler) {
			return manager.getResource(FILE).map(resource -> {
				try (Reader reader = resource.openAsReader()) {
					return CODEC.parse(JsonOps.INSTANCE, GsonHelper.parse(reader)).getOrThrow();
				} catch (Exception e) {
					TrimsGalore.LOGGER.error("Bad {} in pack {}: {}", FILE, resource.sourcePackId(), e.toString());
					return DEFAULT;
				}
			}).orElse(DEFAULT);
		}

		@Override
		protected void apply(MortarTuning tuning, ResourceManager manager, ProfilerFiller profiler) {
			current = tuning;
		}
	}
}
