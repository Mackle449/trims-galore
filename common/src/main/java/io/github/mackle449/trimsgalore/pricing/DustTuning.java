package io.github.mackle449.trimsgalore.pricing;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.Codecs;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import java.io.Reader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Every tunable number of the Dust Tuner's price, from {@code data/trimsgalore/trimsgalore/dust_tuning.json}
 * (id {@code trimsgalore:dust_tuning}; the top pack's file wins). All fields are optional; unknown (old) fields are ignored.
 *
 * @param itemsPerMaterial items of each distinct pigment material the design needs, per dust (per craft when {@code perCraft})
 * @param mixTolerance     how far (OKLab chroma) a shade's mix may be from its closest one to reuse materials
 * @param maxPigments      pigment colors the price mixes per shade, 1-3 (1 = no mixing; it mixes at most 2)
 * @param maxCount         most dusts one craft makes
 * @param additiveCount    style additive items per dust (per craft when {@code perCraft})
 * @param glowItem         the glow add-on's item
 * @param glowCount        of that item per dust, when glowing
 * @param baseItem         the base cost item (stylish gem)
 * @param baseCount        of that item per craft (not per dust)
 * @param mixLightness     weight of OKLab lightness in the price's mixes (scheme C), 0-4
 * @param perCraft         materials and additive are charged once a craft ({@code trimsgalore:easier_recipes}); not in the JSON
 */
public record DustTuning(int itemsPerMaterial, double mixTolerance, int maxPigments, int maxCount, int additiveCount,
		ResourceLocation glowItem, int glowCount, ResourceLocation baseItem, int baseCount, double mixLightness, boolean perCraft) {
	/** The JSON's numbers: charged per dust. */
	public DustTuning(int itemsPerMaterial, double mixTolerance, int maxPigments, int maxCount, int additiveCount,
			ResourceLocation glowItem, int glowCount, ResourceLocation baseItem, int baseCount, double mixLightness) {
		this(itemsPerMaterial, mixTolerance, maxPigments, maxCount, additiveCount, glowItem, glowCount, baseItem, baseCount, mixLightness, false);
	}

	/** These numbers, charged per craft if {@code perCraft}. */
	public DustTuning withPerCraft(boolean perCraft) {
		return new DustTuning(itemsPerMaterial, mixTolerance, maxPigments, maxCount, additiveCount, glowItem, glowCount, baseItem, baseCount,
			mixLightness, perCraft);
	}

	/** Items of each material a craft of {@code dusts} dusts takes. */
	public int materialItems(int dusts) {
		return itemsPerMaterial * (perCraft ? 1 : dusts);
	}

	/** Style additive items a craft of {@code dusts} dusts takes. */
	public int additiveItems(int dusts) {
		return additiveCount * (perCraft ? 1 : dusts);
	}

	public static final ResourceLocation ID = TrimsGalore.id("dust_tuning");
	private static final ResourceLocation FILE = TrimsGalore.id("trimsgalore/dust_tuning.json");

	public static final Codec<DustTuning> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codecs.strictOptionalField("items_per_material", Codec.intRange(1, 64), 1).forGetter(DustTuning::itemsPerMaterial),
		Codecs.strictOptionalField("mix_tolerance", Codec.doubleRange(0, 0.1), 0.01).forGetter(DustTuning::mixTolerance),
		Codecs.strictOptionalField("max_pigments", Codec.intRange(1, 3), 3).forGetter(DustTuning::maxPigments),
		Codecs.strictOptionalField("max_count", Codec.intRange(1, 64), 8).forGetter(DustTuning::maxCount),
		Codecs.strictOptionalField("additive_count", Codec.intRange(0, 64), 1).forGetter(DustTuning::additiveCount),
		Codecs.strictOptionalField("glow_item", ResourceLocation.CODEC, new ResourceLocation("glow_ink_sac")).forGetter(DustTuning::glowItem),
		Codecs.strictOptionalField("glow_count", Codec.intRange(0, 64), 1).forGetter(DustTuning::glowCount),
		Codecs.strictOptionalField("base_item", ResourceLocation.CODEC, TrimsGalore.id("stylish_gem")).forGetter(DustTuning::baseItem),
		Codecs.strictOptionalField("base_count", Codec.intRange(0, 64), 1).forGetter(DustTuning::baseCount),
		Codecs.strictOptionalField("mix_lightness", Codec.doubleRange(0, 4), 1.0).forGetter(DustTuning::mixLightness)
	).apply(i, DustTuning::new));

	/** What the JSON says when every field is left out (and what a server uses before the first load). */
	public static final DustTuning DEFAULT = CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow(false, error -> {
	});

	private static volatile DustTuning current = DEFAULT;

	private static volatile DustTuning synced = DEFAULT;

	/** Client: the tuning the server sent ({@link PricingDataPayload}); the defaults before it arrives. */
	public static DustTuning synced() {
		return synced;
	}

	/** Client: stores the server's tuning. */
	public static void setSynced(DustTuning tuning) {
		synced = tuning;
	}

	/** The tuning of the running server. */
	public static DustTuning current() {
		return current;
	}

	/** Registers the datapack reload listener that fills {@link #current()}. */
	public static void register() {
		Services.DATA.registerServerReloadListener(ID, new Loader());
	}

	private static final class Loader extends SimplePreparableReloadListener<DustTuning> {
		@Override
		protected DustTuning prepare(ResourceManager manager, ProfilerFiller profiler) {
			return manager.getResource(FILE).map(resource -> {
				try (Reader reader = resource.openAsReader()) {
					return CODEC.parse(JsonOps.INSTANCE, GsonHelper.parse(reader)).getOrThrow(false, error -> {
					});
				} catch (Exception e) {
					TrimsGalore.LOGGER.error("Bad {} in pack {}: {}", FILE, resource.sourcePackId(), e.toString());
					return DEFAULT;
				}
			}).orElse(DEFAULT);
		}

		@Override
		protected void apply(DustTuning tuning, ResourceManager manager, ProfilerFiller profiler) {
			current = tuning;
		}
	}
}
