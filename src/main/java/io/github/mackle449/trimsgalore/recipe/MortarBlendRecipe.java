package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.DustComposition;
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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * One mortar and pestle plus 1-8 trim-material items and/or dusts make that many dusts, blended in equal parts.
 * The mortar stays in the grid with 1 damage per craft (Unbreaking applies on the server) and breaks at max damage.
 */
public class MortarBlendRecipe extends CustomRecipe {
	public static final int MAX_INPUTS = 8;

	public static final MapCodec<MortarBlendRecipe> MAP_CODEC = MapCodec.unit(MortarBlendRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, MortarBlendRecipe> STREAM_CODEC =
		StreamCodec.unit(new MortarBlendRecipe());
	public static final RecipeSerializer<MortarBlendRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	/** The grid slot of the mortar and the compositions of the other items, or empty if the grid is not a blend. */
	private record Resolved(int mortarSlot, List<DustComposition> inputs) {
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
				return dust;
			})
			.orElse(ItemStack.EMPTY);
	}

	/** Without a level there is no Unbreaking roll, so this is exactly 1 damage (used by crafters and the client). */
	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		return remainders(input, null);
	}

	public NonNullList<ItemStack> getRemainingItems(CraftingInput input, ServerLevel level) {
		return remainders(input, level);
	}

	private static NonNullList<ItemStack> remainders(CraftingInput input, @Nullable ServerLevel level) {
		NonNullList<ItemStack> result = CraftingRecipe.defaultCraftingReminder(input);
		resolve(input).ifPresent(r -> {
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
		return resolve(input).isPresent() ? remainders(input, null) : original;
	}

	private static Optional<Resolved> resolve(CraftingInput input) {
		int mortarSlot = -1;
		List<DustComposition> inputs = new ArrayList<>();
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
			if (composition == null || inputs.size() == MAX_INPUTS) {
				return Optional.empty();
			}
			inputs.add(composition);
		}
		return mortarSlot < 0 || inputs.isEmpty() ? Optional.empty() : Optional.of(new Resolved(mortarSlot, inputs));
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
