package io.github.mackle449.trimsgalore.mortar;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimStyles;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import org.jspecify.annotations.Nullable;

/**
 * Every mortar recipe in one place: what the bowl's contents grind into, or why they don't. {@link #grind} is pure
 * (parts in, product or refusal out; JUnit-tested); {@link #part} reads an item into a part.
 * <ul>
 * <li>Blend: 1-8 trim materials and/or dusts = that many dusts in equal parts; a style stays only if every part is
 * dust of it, glow only if every part glows. Special dust does not blend.</li>
 * <li>Style: N dusts (all of one style, or all unstyled) + M additives of one style = min(N, M) dusts with that style
 * (replaces any). Colored dusts blend first (as above, glow included), so the unpaired ones come out as that blend in
 * their old style; unpaired additives come back. Special dust takes only a {@code special} style and costs 1 stylish
 * gem per dust in the bowl (user 2026-11-22); it never blends, so each keeps its glow, and unpaired ones (and their
 * gems) come back. Styling costs no shard.</li>
 * <li>Glow: N dusts + M glow ink sacs (nothing else) = min(N, M) glowing dusts, mixed like styling: colored dusts
 * blend first (all one style or all unstyled; the paired ones come out glowing in that style, the unpaired ones as
 * the same non-glowing blend); special dusts never blend, the first min(N, M) glow in their own styles and the rest
 * come back; unpaired sacs come back. Tuned or already glowing dust is refused (user 2026-12-02).</li>
 * <li>Special: exactly 1 colored dust of a special-capable style + 1 stylish gem = special dust of that style.</li>
 * </ul>
 * Tuned dust is final everywhere. A result needs the knowledge of its style, glow and (special) the special level.
 */
public final class MortarRules {
	public static final int CAPACITY = 8;
	/** Grind clicks per item in the bowl. */
	public static final int STEPS_PER_ITEM = 2;

	private static final String KEY = "message.trimsgalore.mortar.";
	public static final String EMPTY = KEY + "empty";
	public static final String FULL = KEY + "full";
	public static final String CANNOT_GRIND = KEY + "cannot_grind";
	public static final String STYLE_EXACT = KEY + "style_exact";
	public static final String STYLE_MIXED = KEY + "style_mixed";
	public static final String GLOW_EXACT = KEY + "glow_exact";
	public static final String GEM_EXACT = KEY + "gem_exact";
	public static final String GEM_STYLE = KEY + "gem_style";
	public static final String SPECIAL_GEM = KEY + "special_gem";
	public static final String SPECIAL_STYLE = KEY + "special_style";
	public static final String SAME_STYLE = KEY + "same_style";
	public static final String ALREADY_GLOWS = KEY + "already_glows";
	public static final String TUNED = KEY + "tuned";
	public static final String SPECIAL_BLEND = KEY + "special_blend";
	public static final String STYLED_RECOLOR = KEY + "styled_recolor";
	/** Shared with the knowledge gate: "Needs knowledge %s". */
	public static final String KNOWLEDGE = "trimsgalore.knowledge.needed";

	private MortarRules() {
	}

	/** One item in the bowl, as the rules see it. */
	public sealed interface Part {
		/** An item that provides a trim material. */
		record Material(ResourceKey<TrimMaterial> material) implements Part {
		}

		/** Trimming dust: colored ({@code composition}), special (no composition, a style) and/or tuned. */
		record Dust(@Nullable DustComposition composition, Optional<Holder<TrimStyle>> style, boolean glow, boolean tuned) implements Part {
			boolean special() {
				return composition == null && !tuned;
			}
		}

		/** Some trim style's additive. */
		record Additive(Holder<TrimStyle> style) implements Part {
		}

		record GlowInk() implements Part {
		}

		record Gem() implements Part {
		}

		/** Anything the mortar can't use (named in the refusal). */
		record Other(Component name) implements Part {
		}
	}

	/** {@code count} dusts with this composition (null = special), style and glow. */
	public record Product(int count, @Nullable DustComposition composition, Optional<Holder<TrimStyle>> style, boolean glow) {
		public ItemStack toStack() {
			ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST, count);
			if (composition != null) {
				dust.set(TrimsGaloreComponents.DUST, composition);
			}
			if (style.isPresent() || glow) {
				dust.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(style, glow));
			}
			return dust;
		}

		/** The knowledge level this dust needs: its style's, glow's and (no composition) special's. */
		public int level(KnowledgeLevels levels) {
			int needed = style.isPresent() ? levels.styleLevel() : 0;
			if (glow) {
				needed = Math.max(needed, levels.glowLevel());
			}
			if (composition == null) {
				needed = Math.max(needed, levels.specialLevel());
			}
			return needed;
		}
	}

	/** What grinding gives: dust, or a refusal (a translation key with its arguments) that consumes nothing. */
	public sealed interface Result {
		/**
		 * The dusts made (never empty; a styling grind's styled dust is first) and the indices, in the ground parts, of
		 * the items that come back unchanged.
		 */
		record Ok(List<Product> products, List<Integer> leftovers) implements Result {
			public Product product() {
				return products.getFirst();
			}
		}

		record Refused(String key, List<Object> args) implements Result {
			public Component message() {
				return Component.translatable(key, args.toArray());
			}
		}

		static Result refused(String key, Object... args) {
			return new Refused(key, List.of(args));
		}
	}

	/** Reads {@code stack} as a part; additives come from the style registry in {@code registries}. */
	public static Part part(ItemStack stack, HolderLookup.@Nullable Provider registries) {
		if (stack.is(TrimsGaloreItems.TRIMMING_DUST)) {
			DustComposition composition = stack.get(TrimsGaloreComponents.DUST);
			TrimStyleComponent style = stack.get(TrimsGaloreComponents.STYLE);
			Optional<Holder<TrimStyle>> styleHolder = style == null ? Optional.empty() : style.style();
			boolean tuned = stack.has(TrimsGaloreComponents.TUNED);
			if (composition == null && styleHolder.isEmpty() && !tuned) {
				return new Part.Other(stack.getHoverName()); // empty dust is not dust
			}
			return new Part.Dust(composition, styleHolder, style != null && style.glow(), tuned);
		}
		if (stack.is(TrimsGaloreItems.STYLISH_GEM)) {
			return new Part.Gem();
		}
		if (stack.is(Items.GLOW_INK_SAC)) {
			return new Part.GlowInk();
		}
		Holder<TrimMaterial> material = stack.get(DataComponents.PROVIDES_TRIM_MATERIAL);
		if (material != null) {
			Optional<ResourceKey<TrimMaterial>> key = material.unwrapKey();
			return key.<Part>map(Part.Material::new).orElseGet(() -> new Part.Other(stack.getHoverName()));
		}
		if (registries != null) {
			Optional<Holder<TrimStyle>> style = TrimStyles.byAdditive(registries, stack);
			if (style.isPresent()) {
				return new Part.Additive(style.get());
			}
		}
		return new Part.Other(stack.getHoverName());
	}

	/** Whether {@code stack} goes into the bowl at all (the block refuses anything the mortar can never use). */
	public static boolean accepts(ItemStack stack, HolderLookup.@Nullable Provider registries) {
		return !stack.isEmpty() && !(part(stack, registries) instanceof Part.Other);
	}

	/** Grind clicks the contents take. */
	public static int steps(int items) {
		return items * STEPS_PER_ITEM;
	}

	/** What {@code parts} grind into for a player of {@code knowledge} under {@code levels}. */
	public static Result grind(List<Part> parts, KnowledgeLevels levels, int knowledge) {
		Result result = grind(parts);
		if (result instanceof Result.Ok ok) {
			int needed = ok.products().stream().mapToInt(product -> product.level(levels)).max().orElse(0);
			if (knowledge < needed) {
				return Result.refused(KNOWLEDGE, needed);
			}
		}
		return result;
	}

	/** What {@code parts} grind into, ignoring knowledge. */
	public static Result grind(List<Part> parts) {
		if (parts.isEmpty()) {
			return Result.refused(EMPTY);
		}
		List<Part.Dust> dusts = new ArrayList<>();
		List<Part.Additive> additives = new ArrayList<>();
		int materials = 0;
		int sacs = 0;
		int gems = 0;
		for (Part part : parts) {
			switch (part) {
				case Part.Other other -> {
					return Result.refused(CANNOT_GRIND, other.name());
				}
				case Part.Dust dust -> dusts.add(dust);
				case Part.Additive additive -> additives.add(additive);
				case Part.Material material -> materials++;
				case Part.GlowInk sac -> sacs++;
				case Part.Gem gem -> gems++;
			}
		}
		if (sacs > 0) {
			return glow(parts, sacs, dusts);
		}
		if (!additives.isEmpty()) {
			return style(parts, additives, dusts, gems);
		}
		if (gems > 0) {
			return special(parts.size(), gems, dusts);
		}
		return blend(parts);
	}

	private static Result glow(List<Part> parts, int sacs, List<Part.Dust> dusts) {
		if (dusts.isEmpty() || dusts.size() + sacs != parts.size()) {
			return Result.refused(GLOW_EXACT);
		}
		if (dusts.stream().anyMatch(Part.Dust::tuned)) {
			return Result.refused(TUNED);
		}
		if (dusts.stream().anyMatch(Part.Dust::glow)) {
			return Result.refused(ALREADY_GLOWS);
		}
		int pairs = Math.min(dusts.size(), sacs);
		boolean special = dusts.stream().anyMatch(Part.Dust::special);
		List<Product> products = new ArrayList<>();
		List<Integer> leftovers = new ArrayList<>();
		if (special) {
			if (!dusts.stream().allMatch(Part.Dust::special)) {
				return Result.refused(SPECIAL_BLEND);
			}
			List<Part.Dust> lit = new ArrayList<>();
			int seenDusts = 0;
			int seenSacs = 0;
			for (int i = 0; i < parts.size(); i++) {
				boolean used;
				if (parts.get(i) instanceof Part.Dust dust) {
					used = seenDusts++ < pairs;
					if (used) {
						lit.add(dust);
					}
				} else {
					used = seenSacs++ < pairs;
				}
				if (!used) {
					leftovers.add(i);
				}
			}
			List<Holder<TrimStyle>> styles = new ArrayList<>();
			List<Integer> counts = new ArrayList<>();
			for (Part.Dust dust : lit) {
				Holder<TrimStyle> style = dust.style().orElseThrow(); // special dust always has a style
				int at = -1;
				for (int j = 0; j < styles.size(); j++) {
					if (TrimStyles.same(styles.get(j), style)) {
						at = j;
					}
				}
				if (at < 0) {
					styles.add(style);
					counts.add(1);
				} else {
					counts.set(at, counts.get(at) + 1);
				}
			}
			for (int j = 0; j < styles.size(); j++) {
				products.add(new Product(counts.get(j), null, Optional.of(styles.get(j)), true));
			}
		} else {
			Optional<Holder<TrimStyle>> style = dusts.getFirst().style();
			if (!dusts.stream().allMatch(dust -> sameStyle(style, dust.style()))) {
				return Result.refused(STYLED_RECOLOR);
			}
			DustComposition blend = DustComposition.blend(dusts.stream().map(Part.Dust::composition).toList());
			products.add(new Product(pairs, blend, style, true));
			if (dusts.size() > pairs) {
				products.add(new Product(dusts.size() - pairs, blend, style, false)); // no input glowed
			}
			int seenSacs = 0;
			for (int i = 0; i < parts.size(); i++) {
				if (parts.get(i) instanceof Part.GlowInk && seenSacs++ >= pairs) {
					leftovers.add(i);
				}
			}
		}
		return new Result.Ok(products, leftovers);
	}

	private static Result style(List<Part> parts, List<Part.Additive> additives, List<Part.Dust> dusts, int gems) {
		if (dusts.isEmpty() || dusts.size() + additives.size() + gems != parts.size()) {
			return Result.refused(STYLE_EXACT);
		}
		Holder<TrimStyle> style = additives.getFirst().style();
		if (!additives.stream().allMatch(additive -> TrimStyles.same(style, additive.style()))) {
			return Result.refused(STYLE_MIXED);
		}
		if (dusts.stream().anyMatch(Part.Dust::tuned)) {
			return Result.refused(TUNED);
		}
		boolean special = dusts.stream().anyMatch(Part.Dust::special);
		if (special) {
			if (!dusts.stream().allMatch(Part.Dust::special)) {
				return Result.refused(SPECIAL_BLEND);
			}
			// Every special dust costs its own gem (so one gem does not unlock every special look).
			if (gems != dusts.size()) {
				return Result.refused(SPECIAL_GEM);
			}
			if (!style.value().special()) {
				return Result.refused(SPECIAL_STYLE);
			}
		} else if (gems != 0) {
			return Result.refused(STYLE_EXACT);
		}
		if (dusts.stream().anyMatch(dust -> dust.style().isPresent() && TrimStyles.same(dust.style().get(), style))) {
			return Result.refused(SAME_STYLE);
		}
		Optional<Holder<TrimStyle>> old = dusts.getFirst().style();
		if (!dusts.stream().allMatch(dust -> sameStyle(old, dust.style()))) {
			return Result.refused(STYLED_RECOLOR);
		}
		int pairs = Math.min(dusts.size(), additives.size());
		return special ? restyleSpecial(parts, style, pairs) : restyleColored(parts, dusts, style, pairs);
	}

	/** Blends all the dusts, styles {@code pairs} of them and gives the rest as that blend, in its old style. */
	private static Result restyleColored(List<Part> parts, List<Part.Dust> dusts, Holder<TrimStyle> style, int pairs) {
		DustComposition blend = DustComposition.blend(dusts.stream().map(Part.Dust::composition).toList());
		boolean glow = dusts.stream().allMatch(Part.Dust::glow);
		List<Product> products = new ArrayList<>();
		products.add(new Product(pairs, blend, Optional.of(style), glow));
		if (dusts.size() > pairs) {
			products.add(new Product(dusts.size() - pairs, blend, dusts.getFirst().style(), glow));
		}
		List<Integer> leftovers = new ArrayList<>();
		int additives = 0;
		for (int i = 0; i < parts.size(); i++) {
			if (parts.get(i) instanceof Part.Additive && additives++ >= pairs) {
				leftovers.add(i);
			}
		}
		return new Result.Ok(products, leftovers);
	}

	/** Styles the first {@code pairs} special dusts (glowing and not stay apart); every unused item comes back. */
	private static Result restyleSpecial(List<Part> parts, Holder<TrimStyle> style, int pairs) {
		Map<Boolean, Integer> byGlow = new LinkedHashMap<>();
		List<Integer> leftovers = new ArrayList<>();
		int dusts = 0;
		int additives = 0;
		int gems = 0;
		for (int i = 0; i < parts.size(); i++) {
			boolean used = switch (parts.get(i)) {
				case Part.Dust dust -> {
					boolean paired = dusts++ < pairs;
					if (paired) {
						byGlow.merge(dust.glow(), 1, Integer::sum);
					}
					yield paired;
				}
				case Part.Additive additive -> additives++ < pairs;
				default -> gems++ < pairs; // style() lets only gems through besides those two
			};
			if (!used) {
				leftovers.add(i);
			}
		}
		List<Product> products = new ArrayList<>();
		byGlow.forEach((glow, count) -> products.add(new Product(count, null, Optional.of(style), glow)));
		return new Result.Ok(products, leftovers);
	}

	private static boolean sameStyle(Optional<Holder<TrimStyle>> a, Optional<Holder<TrimStyle>> b) {
		return a.isPresent() ? b.isPresent() && TrimStyles.same(a.get(), b.get()) : b.isEmpty();
	}

	private static Result special(int size, int gems, List<Part.Dust> dusts) {
		if (gems != 1 || dusts.size() != 1 || size != 2) {
			return Result.refused(GEM_EXACT);
		}
		Part.Dust dust = dusts.getFirst();
		if (dust.tuned()) {
			return Result.refused(TUNED);
		}
		if (dust.composition() == null || dust.style().isEmpty() || !dust.style().get().value().special()) {
			return Result.refused(GEM_STYLE);
		}
		return ok(1, null, dust.style(), dust.glow());
	}

	private static Result blend(List<Part> parts) {
		List<DustComposition> compositions = new ArrayList<>();
		Holder<TrimStyle> shared = null;
		boolean anyStyled = false;
		boolean allSameStyle = true;
		boolean allGlow = true;
		for (Part part : parts) {
			if (part instanceof Part.Material material) {
				compositions.add(DustComposition.of(material.material()));
				allSameStyle = false;
				allGlow = false;
				continue;
			}
			Part.Dust dust = (Part.Dust) part; // grind() routed every other kind elsewhere
			if (dust.tuned()) {
				return Result.refused(TUNED);
			}
			if (dust.composition() == null) {
				return Result.refused(SPECIAL_BLEND);
			}
			allGlow &= dust.glow();
			if (dust.style().isEmpty()) {
				allSameStyle = false;
			} else {
				anyStyled = true;
				if (shared != null && !TrimStyles.same(shared, dust.style().get())) {
					allSameStyle = false;
				} else {
					shared = dust.style().get();
				}
			}
			compositions.add(dust.composition());
		}
		if (anyStyled && !allSameStyle) {
			return Result.refused(STYLED_RECOLOR);
		}
		return ok(parts.size(), DustComposition.blend(compositions), Optional.ofNullable(anyStyled ? shared : null), allGlow);
	}

	private static Result ok(int count, @Nullable DustComposition composition, Optional<Holder<TrimStyle>> style, boolean glow) {
		return new Result.Ok(List.of(new Product(count, composition, style, glow)), List.of());
	}
}
