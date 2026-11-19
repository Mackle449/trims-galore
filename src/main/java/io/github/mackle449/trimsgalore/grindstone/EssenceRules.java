package io.github.mackle449.trimsgalore.grindstone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.io.Reader;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

/**
 * Trimming essence a grindstone gives for one ground trim, from {@code data/trimsgalore/trimsgalore/essence.json}
 * (the highest-priority pack's file wins whole; reloaded with datapacks).
 *
 * @param base   any trim (vanilla or ours)
 * @param style  extra if the trim has a style
 * @param glow   extra if the trim glows
 * @param design extra if the pattern is a custom station design
 */
public record EssenceRules(int base, int style, int glow, int design) {
	private static final Codec<Integer> COUNT = Codec.intRange(0, 64);

	public static final Codec<EssenceRules> CODEC = RecordCodecBuilder.create(i -> i.group(
		COUNT.optionalFieldOf("base", 1).forGetter(EssenceRules::base),
		COUNT.optionalFieldOf("style", 1).forGetter(EssenceRules::style),
		COUNT.optionalFieldOf("glow", 1).forGetter(EssenceRules::glow),
		COUNT.optionalFieldOf("design", 1).forGetter(EssenceRules::design)
	).apply(i, EssenceRules::new));

	private static final Identifier FILE = TrimsGalore.id("trimsgalore/essence.json");
	private static volatile EssenceRules current = new EssenceRules(1, 1, 1, 1);

	public static EssenceRules current() {
		return current;
	}

	/** Essence for grinding the trim off {@code stack}; 0 if it has no trim. Our trim's extras count; a vanilla trim is just {@code base}. */
	public int amount(ItemStack stack) {
		TrimsGaloreTrim ours = stack.get(TrimsGaloreComponents.TRIM);
		if (ours == null) {
			return stack.has(DataComponents.TRIM) ? base : 0;
		}
		return base + (ours.style().isPresent() ? style : 0) + (ours.glow() ? glow : 0)
			+ (ours.pattern() instanceof PatternSource.Design ? design : 0);
	}

	/** Registers the datapack reload listener that fills {@link #current()}. */
	public static void register() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(TrimsGalore.id("essence"), new Loader());
	}

	private static final class Loader extends SimplePreparableReloadListener<EssenceRules> {
		@Override
		protected EssenceRules prepare(ResourceManager manager, ProfilerFiller profiler) {
			EssenceRules rules = new EssenceRules(1, 1, 1, 1);
			Resource top = manager.getResource(FILE).orElse(null);
			if (top != null) {
				try (Reader reader = top.openAsReader()) {
					rules = CODEC.parse(JsonOps.INSTANCE, GsonHelper.parse(reader)).getOrThrow();
				} catch (Exception e) {
					TrimsGalore.LOGGER.error("Bad {} in pack {}: {}", FILE, top.sourcePackId(), e.toString());
				}
			}
			return rules;
		}

		@Override
		protected void apply(EssenceRules rules, ResourceManager manager, ProfilerFiller profiler) {
			current = rules;
		}
	}
}
