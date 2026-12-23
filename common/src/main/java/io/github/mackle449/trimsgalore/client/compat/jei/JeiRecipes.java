package io.github.mackle449.trimsgalore.client.compat.jei;

import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.mortar.MortarRules;
import io.github.mackle449.trimsgalore.mortar.MortarRules.Part;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.trim.TrimMaterial;

/**
 * The recipes a recipe viewer lists, from the rule classes. Viewer-neutral (no JEI here, so REI can reuse it) and free
 * of item stacks (testable). One additive or gem per dust: the default world.
 */
public final class JeiRecipes {
	public record Mortar(List<Part> inputs, MortarRules.Product output) {
	}

	public enum Ground {
		TRIMMED_ARMOR, DESIGN_ARMOR, TEMPLATE
	}

	public record Shards(Ground ground, int count) {
	}

	private JeiRecipes() {
	}

	/** The materials with a pigment, in id order. */
	public static List<ResourceKey<TrimMaterial>> materials(PigmentTable pigments) {
		return pigments.pigments().keySet().stream().map(id -> ResourceKey.create(Registries.TRIM_MATERIAL, id)).toList();
	}

	public static List<Mortar> grinding(PigmentTable pigments) {
		List<Mortar> out = new ArrayList<>();
		materials(pigments).forEach(material -> add(out, new Part.Material(material)));
		return out;
	}

	/** One example dust with each style's additive, then with a glow ink sac. Empty without pigments. */
	public static List<Mortar> styling(PigmentTable pigments, List<Holder<TrimStyle>> styles) {
		List<Mortar> out = new ArrayList<>();
		List<ResourceKey<TrimMaterial>> materials = materials(pigments);
		if (materials.isEmpty()) {
			return out;
		}
		Part dust = new Part.Dust(DustComposition.of(materials.getFirst()), Optional.empty(), false, false);
		styles.forEach(style -> add(out, dust, new Part.Additive(style)));
		add(out, dust, new Part.GlowInk());
		return out;
	}

	/** Gem + additive; the rules refuse styles without a special look. */
	public static List<Mortar> special(List<Holder<TrimStyle>> styles) {
		List<Mortar> out = new ArrayList<>();
		styles.forEach(style -> add(out, new Part.Gem(), new Part.Additive(style)));
		return out;
	}

	public static List<Shards> shards(ShardRules rules) {
		return List.of(new Shards(Ground.TRIMMED_ARMOR, rules.trimAmount(false)), new Shards(Ground.DESIGN_ARMOR, rules.trimAmount(true)),
			new Shards(Ground.TEMPLATE, rules.template())).stream().filter(shards -> shards.count() > 0).toList();
	}

	private static void add(List<Mortar> out, Part... parts) {
		if (MortarRules.grind(List.of(parts)) instanceof MortarRules.Result.Ok ok) {
			out.add(new Mortar(List.of(parts), ok.product()));
		}
	}
}
