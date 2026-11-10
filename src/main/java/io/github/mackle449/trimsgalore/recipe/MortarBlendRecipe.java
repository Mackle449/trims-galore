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
import net.minecraft.server.level.ServerLevel;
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
 * {@link StyleDustRecipe}. Styles of input dust combine: a shared style survives, styled + unstyled keeps it,
 * conflicting styles do not match.
 * <p>An <b>uncolored dust</b> (a style with {@code uncolored}, no composition) in the grid is a style carrier, not a
 * part: consumed, it sets the style of the dusts made. It needs at least one part, there can be only one carrier, and
 * its style must not conflict with an input's.
 * <p>The mortar stays in the grid with 1 damage per craft (Unbreaking applies on the server) and breaks at max damage.
 */
public class MortarBlendRecipe extends CustomRecipe implements MortarRecipe {
	public static final int MAX_INPUTS = 8;

	public static final MapCodec<MortarBlendRecipe> MAP_CODEC = MapCodec.unit(MortarBlendRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, MortarBlendRecipe> STREAM_CODEC =
		StreamCodec.unit(new MortarBlendRecipe());
	public static final RecipeSerializer<MortarBlendRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	/** The grid slot of the mortar, the parts' compositions and the style of the dusts. */
	private record Resolved(int mortarSlot, List<DustComposition> inputs, Optional<Holder<TrimStyle>> style) {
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
				r.style().ifPresent(style -> dust.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(style)));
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
	public NonNullList<ItemStack> remainders(CraftingInput input, @Nullable ServerLevel level) {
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
		List<Holder<TrimStyle>> inputStyles = new ArrayList<>();
		Holder<TrimStyle> carrier = null;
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
			// Only uncolored dust (no composition, an uncolored-capable style) may be here, as the one style carrier.
			TrimStyleComponent dustStyle = stack.is(TrimsGaloreItems.TRIMMING_DUST) ? stack.get(TrimsGaloreComponents.STYLE) : null;
			if (dustStyle == null || !dustStyle.style().value().uncolored() || carrier != null) {
				return Optional.empty();
			}
			carrier = dustStyle.style();
		}
		if (mortarSlot < 0 || parts.isEmpty()) {
			return Optional.empty();
		}
		Holder<TrimStyle> result = carrier;
		for (Holder<TrimStyle> style : inputStyles) {
			if (result == null) {
				result = style;
			} else if (!TrimStyles.same(result, style)) {
				return Optional.empty(); // two styles among the inputs, or the carrier's differs from an input's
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
