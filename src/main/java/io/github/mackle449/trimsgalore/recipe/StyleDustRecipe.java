package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimStyles;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Styling: the mortar, exactly 1 Trimming Dust and exactly 1 additive (some {@link TrimStyle}'s, never a trim
 * material) and nothing else give 1 dust with the dust's composition (or none, if it is uncolored) and the additive's
 * style, replacing any style it had. Uncolored dust only takes a style with {@code uncolored}. The additive is
 * consumed; the mortar takes 1 damage like in {@link MortarBlendRecipe}.
 * <p><b>The additive lookup needs the level's registries, which {@code assemble(CraftingInput)} is not given.</b>
 * {@code matches} has them and vanilla calls it right before {@code assemble} with the same input object on the
 * same thread, so {@code matches} remembers its result per thread, keyed by input identity. An unseen input
 * re-resolves without registries and so never matches (an empty stack, never a wrong one).
 */
public class StyleDustRecipe extends CustomRecipe implements MortarRecipe {
	public static final MapCodec<StyleDustRecipe> MAP_CODEC = MapCodec.unit(StyleDustRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, StyleDustRecipe> STREAM_CODEC = StreamCodec.unit(new StyleDustRecipe());
	public static final RecipeSerializer<StyleDustRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	private record Resolved(int mortarSlot, ItemStack dust, Holder<TrimStyle> style) {
	}

	private record Remembered(CraftingInput input, Optional<Resolved> resolved) {
	}

	private static final ThreadLocal<Remembered> REMEMBERED = new ThreadLocal<>();

	@Override
	public boolean matches(CraftingInput input, Level level) {
		Optional<Resolved> resolved = resolve(input, level.registryAccess());
		REMEMBERED.set(new Remembered(input, resolved));
		return resolved.isPresent();
	}

	private static Optional<Resolved> remembered(CraftingInput input) {
		Remembered remembered = REMEMBERED.get();
		return remembered != null && remembered.input() == input ? remembered.resolved() : resolve(input, null);
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		return remembered(input).map(r -> {
			ItemStack out = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
			out.set(TrimsGaloreComponents.DUST, r.dust().get(TrimsGaloreComponents.DUST));
			out.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(r.style()));
			return out;
		}).orElse(ItemStack.EMPTY);
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		return remainders(input, null);
	}

	@Override
	public NonNullList<ItemStack> remainders(CraftingInput input, @Nullable ServerLevel level) {
		Optional<Resolved> resolved = level == null ? remembered(input) : resolve(input, level.registryAccess());
		return resolved.map(r -> MortarRecipe.withDamagedMortar(input, r.mortarSlot(), level))
			.orElseGet(() -> CraftingRecipe.defaultCraftingReminder(input));
	}

	@Override
	public int mortarSlot(CraftingInput input, Level level) {
		return resolve(input, level.registryAccess()).map(Resolved::mortarSlot).orElse(-1);
	}

	/** Null {@code registries} means no additive can be recognized. */
	private static Optional<Resolved> resolve(CraftingInput input, HolderLookup.@Nullable Provider registries) {
		if (registries == null || input.ingredientCount() != 3) {
			return Optional.empty();
		}
		int mortarSlot = -1;
		ItemStack dust = null;
		Holder<TrimStyle> style = null;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.is(TrimsGaloreItems.MORTAR_AND_PESTLE) && mortarSlot < 0) {
				mortarSlot = i;
			} else if (stack.is(TrimsGaloreItems.TRIMMING_DUST) && dust == null) {
				dust = stack;
			} else if (style == null) {
				style = TrimStyles.byAdditive(registries, stack).orElse(null);
				if (style == null) {
					return Optional.empty();
				}
			} else {
				return Optional.empty();
			}
		}
		if (mortarSlot < 0 || dust == null || style == null) {
			return Optional.empty();
		}
		if (dust.get(TrimsGaloreComponents.DUST) == null
			&& (dust.get(TrimsGaloreComponents.STYLE) == null || !style.value().uncolored())) {
			return Optional.empty(); // empty dust is not dust; uncolored dust only takes an uncolored-capable style
		}
		return Optional.of(new Resolved(mortarSlot, dust, style));
	}

	@Override
	public RecipeSerializer<StyleDustRecipe> getSerializer() {
		return SERIALIZER;
	}
}
