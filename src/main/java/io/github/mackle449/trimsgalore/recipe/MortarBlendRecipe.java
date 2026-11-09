package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimStyles;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * One mortar and pestle plus 1-8 trim-material items and/or dusts (the "parts") make that many dusts, blended in
 * equal parts. One more item may be an additive (any item that is some {@link TrimStyle}'s {@code additive} and not a
 * trim material): it is consumed, is not a part, and gives every dust of the craft its style. With an additive the
 * grid holds the mortar, the additive and 1-7 parts.
 * <p>An <b>uncolored dust</b> (a style with {@code uncolored}, no composition) in the grid is a style carrier like an
 * additive: consumed, sets the style, not a part. The mortar plus exactly one additive whose style is uncolored and
 * no parts makes 1 uncolored dust (style, no composition). Two carriers, or an uncolored dust alone, do not match.
 * <p>Style: the additive's, else the one style all styled inputs share, else none. No match with 2+ additives, an
 * additive and no parts, inputs of 2+ different styles, or an additive whose style differs from an input's.
 * <p>The mortar stays in the grid with 1 damage per craft (Unbreaking applies on the server) and breaks at max damage.
 * <p><b>Additives need the level's registries, which {@code assemble(CraftingInput)} is not given.</b> {@code matches}
 * is, and vanilla always calls it right before {@code assemble}/{@code getRemainingItems} with the same input object
 * on the same thread (crafting menu, crafter block, result slot), so {@code matches} remembers its result per thread,
 * keyed by input identity, and the later calls reuse it. A call with an input that {@code matches} has not seen
 * re-resolves without registries, so it only succeeds for grids that need no additive lookup (never a wrong stack).
 */
public class MortarBlendRecipe extends CustomRecipe {
	public static final int MAX_INPUTS = 8;

	public static final MapCodec<MortarBlendRecipe> MAP_CODEC = MapCodec.unit(MortarBlendRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, MortarBlendRecipe> STREAM_CODEC =
		StreamCodec.unit(new MortarBlendRecipe());
	public static final RecipeSerializer<MortarBlendRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	/**
	 * The grid slot of the mortar, the parts' compositions and the style of the dusts, or empty if the grid is not a
	 * blend.
	 */
	private record Resolved(int mortarSlot, List<DustComposition> inputs, Optional<Holder<TrimStyle>> style) {
		/** Mortar + one uncolored additive and no parts: 1 uncolored dust. */
		boolean uncoloredResult() {
			return inputs.isEmpty();
		}
	}

	/** What {@code matches} last resolved on this thread, for exactly this input object (see the class comment). */
	private record Remembered(CraftingInput input, Optional<Resolved> resolved) {
	}

	private static final ThreadLocal<Remembered> REMEMBERED = new ThreadLocal<>();

	@Override
	public boolean matches(CraftingInput input, Level level) {
		Optional<Resolved> resolved = resolve(input, level.registryAccess());
		REMEMBERED.set(new Remembered(input, resolved));
		return resolved.isPresent();
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		return resolveRemembered(input)
			.map(r -> {
				ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST, r.uncoloredResult() ? 1 : r.inputs().size());
				if (!r.uncoloredResult()) {
					dust.set(TrimsGaloreComponents.DUST, DustComposition.blend(r.inputs()));
				}
				r.style().ifPresent(style -> dust.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(style)));
				return dust;
			})
			.orElse(ItemStack.EMPTY);
	}

	private static Optional<Resolved> resolveRemembered(CraftingInput input) {
		Remembered remembered = REMEMBERED.get();
		return remembered != null && remembered.input() == input ? remembered.resolved() : resolve(input, null);
	}

	/** Without a level there is no Unbreaking roll, so this is exactly 1 damage (used by crafters and the client). */
	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		return remainders(input, resolveRemembered(input), null);
	}

	public NonNullList<ItemStack> getRemainingItems(CraftingInput input, ServerLevel level) {
		return remainders(input, resolve(input, level.registryAccess()), level);
	}

	private static NonNullList<ItemStack> remainders(CraftingInput input, Optional<Resolved> resolved, @Nullable ServerLevel level) {
		NonNullList<ItemStack> result = CraftingRecipe.defaultCraftingReminder(input);
		resolved.ifPresent(r -> {
			ItemStack mortar = input.getItem(r.mortarSlot());
			int amount = level == null ? 1 : EnchantmentHelper.processDurabilityChange(level, mortar, 1);
			result.set(r.mortarSlot(), damaged(mortar, amount));
		});
		return result;
	}

	/** A one-item copy with {@code amount} more damage; empty (broken) once it reaches max damage. */
	static ItemStack damaged(ItemStack mortar, int amount) {
		ItemStack copy = mortar.copyWithCount(1);
		int damage = copy.getDamageValue() + amount;
		if (damage >= copy.getMaxDamage()) {
			return ItemStack.EMPTY;
		}
		copy.setDamageValue(damage);
		return copy;
	}

	/**
	 * Called from the ResultSlot mixin, the only place that knows the level when remainders are placed: on the
	 * server this swaps in the Unbreaking-aware remainder when our recipe is the one crafting; on the client it
	 * predicts the plain +1 damage so the mortar does not vanish until the server's slot update (which wins).
	 */
	public static NonNullList<ItemStack> adjustRemainders(NonNullList<ItemStack> original, CraftingInput input, Level level) {
		if (level instanceof ServerLevel server) {
			Optional<RecipeHolder<CraftingRecipe>> holder = server.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, server);
			if (holder.isPresent() && holder.get().value() instanceof MortarBlendRecipe recipe) {
				return recipe.getRemainingItems(input, server);
			}
			return original;
		}
		Optional<Resolved> resolved = resolve(input, level.registryAccess());
		return resolved.isPresent() ? remainders(input, resolved, null) : original;
	}

	/** Null {@code registries} means no additive can be recognized. */
	private static Optional<Resolved> resolve(CraftingInput input, HolderLookup.@Nullable Provider registries) {
		int mortarSlot = -1;
		List<DustComposition> parts = new ArrayList<>();
		List<Holder<TrimStyle>> inputStyles = new ArrayList<>();
		Holder<TrimStyle> additive = null;
		boolean carrierIsDust = false;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.is(TrimsGaloreItems.MORTAR_AND_PESTLE)) {
				if (mortarSlot >= 0) {
					return Optional.empty();
				}
				mortarSlot = i;
				continue;
			}
			DustComposition composition = composition(stack);
			if (composition != null) {
				if (parts.size() == MAX_INPUTS) {
					return Optional.empty();
				}
				parts.add(composition);
				TrimStyleComponent style = stack.get(TrimsGaloreComponents.STYLE);
				if (style != null) {
					inputStyles.add(style.style());
				}
				continue;
			}
			// Not a part (trim materials were handled above, so they win over a style additive). Dust without a
			// composition is a style carrier only if it is uncolored dust; other dust is never an additive.
			Optional<Holder<TrimStyle>> style;
			if (stack.is(TrimsGaloreItems.TRIMMING_DUST)) {
				TrimStyleComponent dustStyle = stack.get(TrimsGaloreComponents.STYLE);
				style = dustStyle != null && dustStyle.style().value().uncolored() ? Optional.of(dustStyle.style()) : Optional.empty();
				carrierIsDust = true;
			} else {
				style = registries == null ? Optional.empty() : TrimStyles.byAdditive(registries, stack);
				carrierIsDust = false;
			}
			if (style.isEmpty() || additive != null) {
				return Optional.empty();
			}
			additive = style.get();
		}
		if (mortarSlot < 0 || additive == null && parts.isEmpty()) {
			return Optional.empty();
		}
		if (parts.isEmpty()) {
			// Only an uncolored additive item alone makes uncolored dust (not an uncolored dust, not a plain additive).
			if (carrierIsDust || !additive.value().uncolored()) {
				return Optional.empty();
			}
			return Optional.of(new Resolved(mortarSlot, parts, Optional.of(additive)));
		}
		Holder<TrimStyle> result = additive;
		for (Holder<TrimStyle> style : inputStyles) {
			if (result == null) {
				result = style;
			} else if (!TrimStyles.same(result, style)) {
				return Optional.empty(); // two styles among the inputs, or the additive's differs from an input's
			}
		}
		return Optional.of(new Resolved(mortarSlot, parts, Optional.ofNullable(result)));
	}

	private static @Nullable DustComposition composition(ItemStack stack) {
		if (stack.is(TrimsGaloreItems.TRIMMING_DUST)) {
			return stack.get(TrimsGaloreComponents.DUST);
		}
		Holder<TrimMaterial> material = stack.get(DataComponents.PROVIDES_TRIM_MATERIAL);
		if (material == null) {
			return null;
		}
		return material.unwrapKey().map(DustComposition::of).orElse(null);
	}

	@Override
	public RecipeSerializer<MortarBlendRecipe> getSerializer() {
		return SERIALIZER;
	}
}
