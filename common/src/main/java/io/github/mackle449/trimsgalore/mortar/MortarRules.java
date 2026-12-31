package io.github.mackle449.trimsgalore.mortar;

import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimStyles;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.tuner.DustTuner;
import io.github.mackle449.trimsgalore.tuner.TunerSettings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import org.jspecify.annotations.Nullable;

/**
 * Every mortar recipe in one place: what the bowl's contents grind into, or why they don't. {@link #grind} is pure
 * (parts in, product or refusal out; JUnit-tested); {@link #part} reads an item into a part.
 * A raw trim material counts exactly as unstyled, not glowing colored dust of it (user 2026-12-12), so "colored"
 * below means materials and colored dusts alike. Gem dust is tuned dust like the Dust Tuner's: final here.
 * <ul>
 * <li>Blend: 1-8 colored = that many dusts in equal parts; a style stays only if every part has it, glow only if
 * every part glows.</li>
 * <li>Style and glow, in one grind: N colored + A additives of one style + S glow ink sacs = min(N, A * B) get the style
 * (replaces any; ceil(styled / B) additives used) and min(N, S) glow, overlapped (styled dusts glow first) so there are as few products as possible:
 * both, style only, glow only, plain. The colored blend first; unpaired additives and sacs come back.</li>
 * <li>B = what one additive or gem covers: 1, or {@link #CAPACITY} under the {@code easier_recipes} game rule;
 * k dusts take need(k) = ceil(k / B) of them.</li>
 * <li>Gem dust: A additives of one style with {@code gem_dust} + A stylish gems = A * B tuned dusts of that style's
 * colors and settings; no dust needed, colored parts come back unchanged, sacs light the first min(A, S). Also: D
 * colored dusts already of one such style + need(D) gems = D gem dusts of it, each keeping its glow (B = 1: exactly
 * 1 dust + 1 gem).</li>
 * </ul>
 * Bowl to refusal key, checked in this order:
 * <pre>
 * glow ink sac while glow is turned off                           NO_GLOW
 * nothing                                                        EMPTY
 * anything the mortar can't use                                  CANNOT_GRIND
 * tuned dust with an additive, sac or gem                        TUNED
 * gems + additives: two styles                                  STYLE_MIXED
 *                   style without gem_dust                       NO_GEM_DUST
 *                   gems != additives                            GEM_COUNT
 *                   sacs and a glowing dust                      ALREADY_GLOWS
 * gems, no additive: not only D >= 1 dusts and need(D) gems      GEM_EXACT (B = 1: not exactly 1 + 1)
 *                    not all colored in one style with gem_dust  GEM_STYLE
 * additives, nothing colored                                     STYLE_EXACT
 * sacs, nothing colored                                          GLOW_EXACT
 * colored with additives/sacs: two styles                        STYLE_MIXED
 *                              sacs and a glowing dust           ALREADY_GLOWS
 *                              a dust already has the style      SAME_STYLE
 *                              mixed old styles                  STYLED_RECOLOR
 * blend: tuned dust                                              TUNED
 *        styled with unstyled or another style                   STYLED_RECOLOR
 * </pre>
 * A result needs the knowledge of its style and glow.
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
	public static final String NO_GLOW = KEY + "no_glow";
	public static final String GEM_EXACT = KEY + "gem_exact";
	public static final String GEM_STYLE = KEY + "gem_style";
	public static final String GEM_COUNT = KEY + "gem_count";
	public static final String NO_GEM_DUST = KEY + "no_gem_dust";
	public static final String SAME_STYLE = KEY + "same_style";
	public static final String ALREADY_GLOWS = KEY + "already_glows";
	public static final String TUNED = KEY + "tuned";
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

		/** Trimming dust: colored ({@code composition}) or tuned (no composition). */
		record Dust(@Nullable DustComposition composition, Optional<Holder<TrimStyle>> style, boolean glow, boolean tuned) implements Part {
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

	/** {@code count} dusts with this composition (null = the style's gem dust), style and glow. */
	public record Product(int count, @Nullable DustComposition composition, Optional<Holder<TrimStyle>> style, boolean glow) {
		/** True if the gem recipe made this. */
		public boolean gem() {
			return composition == null;
		}

		public ItemStack toStack() {
			if (gem()) {
				TrimStyle.GemDust gem = style.orElseThrow().value().gemDust().orElseThrow(); // the gem routes check this
				return DustTuner.tunedDust(gem.palette(), new TunerSettings(style, glow, gem.params()).sanitized(), count);
			}
			ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get(), count);
			TrimsGaloreComponents.DUST.set(dust, composition);
			if (style.isPresent() || glow) {
				TrimsGaloreComponents.STYLE.set(dust, new TrimStyleComponent(style, glow));
			}
			return dust;
		}

		/** The knowledge level this dust needs: its style's and glow's. */
		public int level(KnowledgeLevels levels) {
			int needed = style.isPresent() ? levels.styleLevel() : 0;
			return glow ? Math.max(needed, levels.glowLevel()) : needed;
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
				return products.get(0);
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
	public static Part part(ItemStack stack, @Nullable RegistryAccess registries) {
		if (stack.is(TrimsGaloreItems.TRIMMING_DUST.get())) {
			DustComposition composition = TrimsGaloreComponents.DUST.get(stack);
			TrimStyleComponent style = TrimsGaloreComponents.STYLE.get(stack);
			Optional<Holder<TrimStyle>> styleHolder = style == null ? Optional.empty() : style.style();
			boolean tuned = TrimsGaloreComponents.TUNED.has(stack);
			if (composition == null && !tuned) {
				return new Part.Other(stack.getHoverName()); // dust without colors is not dust
			}
			return new Part.Dust(composition, styleHolder, style != null && style.glow(), tuned);
		}
		if (stack.is(TrimsGaloreItems.STYLISH_GEM.get())) {
			return new Part.Gem();
		}
		if (stack.is(Items.GLOW_INK_SAC)) {
			return new Part.GlowInk();
		}
		// Additives first: another mod may make every item a trim material.
		if (registries != null) {
			Optional<Holder<TrimStyle>> style = TrimStyles.byAdditive(registries, stack);
			if (style.isPresent()) {
				return new Part.Additive(style.get());
			}
		}
		Holder<TrimMaterial> material = registries == null ? null : TrimMaterials.getFromIngredient(registries, stack).orElse(null);
		if (material != null) {
			Optional<ResourceKey<TrimMaterial>> key = material.unwrapKey();
			return key.<Part>map(Part.Material::new).orElseGet(() -> new Part.Other(stack.getHoverName()));
		}
		return new Part.Other(stack.getHoverName());
	}

	/** Whether {@code stack} goes into the bowl at all (the block refuses anything the mortar can never use). */
	public static boolean accepts(ItemStack stack, @Nullable RegistryAccess registries) {
		return !stack.isEmpty() && !(part(stack, registries) instanceof Part.Other);
	}

	/** Grind clicks the contents take. */
	public static int steps(int items) {
		return items * STEPS_PER_ITEM;
	}

	/** What {@code parts} grind into for a player of {@code knowledge} under {@code levels}, B = 1. */
	public static Result grind(List<Part> parts, KnowledgeLevels levels, int knowledge) {
		return grind(parts, levels, knowledge, 1);
	}

	/** As above, with one additive or gem covering {@code perBowl} dusts (B). */
	public static Result grind(List<Part> parts, KnowledgeLevels levels, int knowledge, int perBowl) {
		return grind(parts, levels, knowledge, perBowl, true);
	}

	/** As above; {@code allowGlow} false (the server option) refuses glow ink sacs. */
	public static Result grind(List<Part> parts, KnowledgeLevels levels, int knowledge, int perBowl, boolean allowGlow) {
		if (!allowGlow && parts.stream().anyMatch(part -> part instanceof Part.GlowInk)) {
			return Result.refused(NO_GLOW);
		}
		Result result = grind(parts, perBowl);
		if (result instanceof Result.Ok ok) {
			int needed = ok.products().stream().mapToInt(product -> product.level(levels)).max().orElse(0);
			if (knowledge < needed) {
				return Result.refused(KNOWLEDGE, needed);
			}
		}
		return result;
	}

	/** What {@code parts} grind into, ignoring knowledge, B = 1. */
	public static Result grind(List<Part> parts) {
		return grind(parts, 1);
	}

	/** As above, with one additive or gem covering {@code perBowl} dusts (B). */
	public static Result grind(List<Part> bowl, int perBowl) {
		if (bowl.isEmpty()) {
			return Result.refused(EMPTY);
		}
		// Same order, so leftover indices stay bowl indices.
		List<Part> parts = bowl.stream().map(part -> part instanceof Part.Material material
			? new Part.Dust(DustComposition.of(material.material()), Optional.empty(), false, false) : part).toList();
		List<Part.Dust> dusts = new ArrayList<>();
		List<Part.Additive> additives = new ArrayList<>();
		int sacs = 0;
		int gems = 0;
		for (Part part : parts) {
			if (part instanceof Part.Other other) {
				return Result.refused(CANNOT_GRIND, other.name());
			} else if (part instanceof Part.Dust dust) {
				dusts.add(dust);
			} else if (part instanceof Part.Additive additive) {
				additives.add(additive);
			} else if (part instanceof Part.GlowInk) {
				sacs++;
			} else if (part instanceof Part.Gem) {
				gems++;
			} else {
				throw new IllegalStateException("materials are normalized above");
			}
		}
		if ((!additives.isEmpty() || sacs > 0 || gems > 0) && dusts.stream().anyMatch(Part.Dust::tuned)) {
			return Result.refused(TUNED);
		}
		if (!additives.isEmpty()) {
			Holder<TrimStyle> style = additives.get(0).style();
			if (!additives.stream().allMatch(additive -> TrimStyles.same(style, additive.style()))) {
				return Result.refused(STYLE_MIXED);
			}
			if (gems > 0) {
				return gemStyle(parts, dusts, style, additives.size(), gems, sacs, perBowl);
			}
			return dusts.isEmpty() ? Result.refused(STYLE_EXACT) : mix(parts, dusts, style, additives.size(), sacs, perBowl);
		}
		if (gems > 0) {
			return gemColored(parts.size(), gems, dusts, perBowl);
		}
		if (sacs > 0) {
			return dusts.isEmpty() ? Result.refused(GLOW_EXACT) : mix(parts, dusts, null, 0, sacs, perBowl);
		}
		return blend(parts);
	}

	/** Colored dusts with additives (of {@code style}) and/or sacs: blend all, then style and glow min of each. */
	private static Result mix(List<Part> parts, List<Part.Dust> dusts, @Nullable Holder<TrimStyle> style, int additives, int sacs,
			int perBowl) {
		if (sacs > 0 && dusts.stream().anyMatch(Part.Dust::glow)) {
			return Result.refused(ALREADY_GLOWS);
		}
		if (style != null && anyHasStyle(dusts, style)) {
			return Result.refused(SAME_STYLE);
		}
		Optional<Holder<TrimStyle>> old = dusts.get(0).style();
		if (!dusts.stream().allMatch(dust -> sameStyle(old, dust.style()))) {
			return Result.refused(STYLED_RECOLOR);
		}
		DustComposition blend = DustComposition.blend(dusts.stream().map(Part.Dust::composition).toList());
		boolean glow = dusts.stream().allMatch(Part.Dust::glow); // false whenever there are sacs
		int styled = Math.min(dusts.size(), additives * perBowl);
		int glowing = Math.min(dusts.size(), sacs);
		int both = Math.min(styled, glowing);
		Optional<Holder<TrimStyle>> added = Optional.ofNullable(style);
		List<Product> products = new ArrayList<>();
		add(products, both, blend, added, true);
		add(products, styled - both, blend, added, glow);
		add(products, glowing - both, blend, old, true);
		add(products, dusts.size() - Math.max(styled, glowing), blend, old, glow);
		return new Result.Ok(products, leftovers(parts, dusts.size(), Mth.positiveCeilDiv(styled, perBowl), 0, glowing));
	}

	/** Gems and additives: {@code perBowl} gem dusts and one gem per additive; colored parts come back. */
	private static Result gemStyle(List<Part> parts, List<Part.Dust> dusts, Holder<TrimStyle> style, int additives, int gems, int sacs, int perBowl) {
		if (style.value().gemDust().isEmpty()) {
			return Result.refused(NO_GEM_DUST);
		}
		if (gems != additives) {
			return Result.refused(GEM_COUNT);
		}
		if (sacs > 0 && dusts.stream().anyMatch(Part.Dust::glow)) {
			return Result.refused(ALREADY_GLOWS);
		}
		int made = additives * perBowl;
		int glowing = Math.min(made, sacs);
		List<Product> products = new ArrayList<>();
		add(products, glowing, null, Optional.of(style), true);
		add(products, made - glowing, null, Optional.of(style), false);
		return new Result.Ok(products, leftovers(parts, 0, additives, gems, glowing));
	}

	private static void add(List<Product> products, int count, @Nullable DustComposition composition,
			Optional<Holder<TrimStyle>> style, boolean glow) {
		if (count > 0) {
			products.add(new Product(count, composition, style, glow));
		}
	}

	/** The bowl indices beyond the first {@code dusts}, {@code additives}, {@code gems} and {@code sacs} of each kind. */
	private static List<Integer> leftovers(List<Part> parts, int dusts, int additives, int gems, int sacs) {
		List<Integer> leftovers = new ArrayList<>();
		for (int i = 0; i < parts.size(); i++) {
			Part part = parts.get(i);
			boolean used;
			if (part instanceof Part.Dust) {
				used = dusts-- > 0;
			} else if (part instanceof Part.Additive) {
				used = additives-- > 0;
			} else if (part instanceof Part.Gem) {
				used = gems-- > 0;
			} else if (part instanceof Part.GlowInk) {
				used = sacs-- > 0;
			} else {
				throw new IllegalStateException("grind() normalizes materials and refuses the rest");
			}
			if (!used) {
				leftovers.add(i);
			}
		}
		return leftovers;
	}

	private static boolean anyHasStyle(List<Part.Dust> dusts, Holder<TrimStyle> style) {
		return dusts.stream().anyMatch(dust -> dust.style().isPresent() && TrimStyles.same(dust.style().get(), style));
	}

	private static boolean sameStyle(Optional<Holder<TrimStyle>> a, Optional<Holder<TrimStyle>> b) {
		return a.isPresent() ? b.isPresent() && TrimStyles.same(a.get(), b.get()) : b.isEmpty();
	}

	/** Gems, no additive: colored dusts of one style with {@code gem_dust} become its gem dust. */
	private static Result gemColored(int size, int gems, List<Part.Dust> dusts, int perBowl) {
		// At B = 1 this stays one dust a grind.
		if (dusts.isEmpty() || size != dusts.size() + gems || gems != Mth.positiveCeilDiv(dusts.size(), perBowl)
				|| perBowl == 1 && dusts.size() != 1) {
			return Result.refused(GEM_EXACT);
		}
		if (!dusts.stream().allMatch(dust -> dust.style().isPresent() && dust.style().get().value().gemDust().isPresent()
				&& sameStyle(dusts.get(0).style(), dust.style()))) {
			return Result.refused(GEM_STYLE);
		}
		Map<Boolean, Integer> byGlow = new LinkedHashMap<>();
		dusts.forEach(dust -> byGlow.merge(dust.glow(), 1, Integer::sum));
		List<Product> products = new ArrayList<>();
		byGlow.forEach((glow, count) -> products.add(new Product(count, null, dusts.get(0).style(), glow)));
		return new Result.Ok(products, List.of());
	}

	private static Result blend(List<Part> parts) {
		List<DustComposition> compositions = new ArrayList<>();
		Holder<TrimStyle> shared = null;
		boolean anyStyled = false;
		boolean allSameStyle = true;
		boolean allGlow = true;
		for (Part part : parts) {
			Part.Dust dust = (Part.Dust) part; // grind() routed every other kind elsewhere
			if (dust.tuned()) {
				return Result.refused(TUNED);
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
