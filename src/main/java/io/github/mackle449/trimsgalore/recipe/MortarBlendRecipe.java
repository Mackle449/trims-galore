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
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * One mortar and pestle plus 1-8 trim-material items and/or dusts (the "parts") make that many dusts, blended in
 * equal parts. No additives: an additive (or any other item) in the grid means no match; styling is
 * {@link StyleDustRecipe}. The output keeps a style only if every part is dust of that same style; any unstyled part
 * (a material item, plain dust) or a part of another style gives unstyled dust. Uncolored dust (no composition) is
 * not a part and does not match.
 * <p>The mortar stays in the grid with 1 damage per craft (Unbreaking applies on the server) and breaks at max damage.
 */
public class MortarBlendRecipe extends CustomRecipe implements MortarRecipe {
	public static final int MAX_INPUTS = 8;

	public static final MapCodec<MortarBlendRecipe> MAP_CODEC = MapCodec.unit(MortarBlendRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, MortarBlendRecipe> STREAM_CODEC =
		StreamCodec.unit(new MortarBlendRecipe());
	public static final RecipeSerializer<MortarBlendRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	/** The grid slot of the mortar, the parts' compositions and the style of the dusts. */
	private record Resolved(int mortarSlot, List<DustComposition> inputs, Optional<Holder<TrimStyle>> style, boolean glow) {
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return resolve(input).isPresent();
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		return resolve(input)
			.map(r -> {
				ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST, r.inputs().size());
				dust.set(TrimsGaloreComponents.DUST, DustComposition.blend(r.inputs()));
				if (r.style().isPresent() || r.glow()) {
					dust.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(r.style(), r.glow()));
				}
				return dust;
			})
			.orElse(ItemStack.EMPTY);
	}

	/** Without a level there is no Unbreaking roll, so this is exactly 1 damage (used by crafters and the client). */
	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		return remainders(input, null);
	}

	@Override
	public NonNullList<ItemStack> remainders(CraftingInput input, @Nullable Level level) {
		return resolve(input).map(r -> MortarRecipe.withDamagedMortar(input, r.mortarSlot(), level))
			.orElseGet(() -> CraftingRecipe.defaultCraftingReminder(input));
	}

	@Override
	public int mortarSlot(CraftingInput input, Level level) {
		return resolve(input).map(Resolved::mortarSlot).orElse(-1);
	}

	private static Optional<Resolved> resolve(CraftingInput input) {
		int mortarSlot = -1;
		List<DustComposition> parts = new ArrayList<>();
		Holder<TrimStyle> shared = null;
		boolean allSameStyle = true;
		boolean allGlow = true;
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
			if (composition == null || parts.size() == MAX_INPUTS) {
				return Optional.empty(); // not a part (additives, uncolored dust, other items), or a ninth part
			}
			TrimStyleComponent style = stack.get(TrimsGaloreComponents.STYLE);
			if (style == null || !style.glow()) {
				allGlow = false; // glow is kept only if every part glows, like the style
			}
			if (style == null || style.style().isEmpty() || shared != null && !TrimStyles.same(shared, style.style().get())) {
				allSameStyle = false;
			} else {
				shared = style.style().get();
			}
			parts.add(composition);
		}
		if (mortarSlot < 0 || parts.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(new Resolved(mortarSlot, parts, Optional.ofNullable(allSameStyle ? shared : null), allGlow));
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
