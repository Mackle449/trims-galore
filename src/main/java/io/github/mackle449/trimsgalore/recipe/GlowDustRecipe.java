package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Glow: the mortar, exactly 1 Trimming Dust (colored, special or tuned, with or without a style) and exactly 1 glow
 * ink sac give 1 dust with the same composition and style and {@code glow} on, like {@link StyleDustRecipe} (one dust
 * in, one out). The mortar takes 1 damage like in {@link MortarBlendRecipe}; without it nothing matches. Dust that already glows does not match. The stylish gem ({@link SpecialDustRecipe}) keeps the glow.
 */
public class GlowDustRecipe extends CustomRecipe implements MortarRecipe {
	public static final MapCodec<GlowDustRecipe> MAP_CODEC = MapCodec.unit(GlowDustRecipe::new);
	public static final StreamCodec<RegistryFriendlyByteBuf, GlowDustRecipe> STREAM_CODEC = StreamCodec.unit(new GlowDustRecipe());
	public static final RecipeSerializer<GlowDustRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	/** The dust if the grid is exactly the mortar, one dust that can start glowing and one glow ink sac, else null. */
	private static @Nullable ItemStack glowable(CraftingInput input) {
		if (input.ingredientCount() != 3 || mortarSlot(input) < 0) {
			return null;
		}
		boolean sac = false;
		ItemStack dust = null;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.is(TrimsGaloreItems.MORTAR_AND_PESTLE)) {
				continue; // counted by mortarSlot
			} else if (stack.is(Items.GLOW_INK_SAC) && !sac) {
				sac = true;
			} else if (stack.is(TrimsGaloreItems.TRIMMING_DUST) && dust == null) {
				dust = stack;
			} else {
				return null;
			}
		}
		if (!sac || dust == null) {
			return null;
		}
		TrimStyleComponent style = dust.get(TrimsGaloreComponents.STYLE);
		if (style != null && style.glow()) {
			return null; // already glows: do not burn a sac for nothing
		}
		boolean valid = !dust.has(TrimsGaloreComponents.TUNED) // tuned dust is final (the Dust Tuner changes it)
			&& (dust.get(TrimsGaloreComponents.DUST) != null || style != null && style.style().isPresent());
		return valid ? dust : null; // empty dust is not dust
	}

	private static int mortarSlot(CraftingInput input) {
		int slot = -1;
		for (int i = 0; i < input.size(); i++) {
			if (input.getItem(i).is(TrimsGaloreItems.MORTAR_AND_PESTLE)) {
				if (slot >= 0) {
					return -1; // exactly one
				}
				slot = i;
			}
		}
		return slot;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return glowable(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		ItemStack dust = glowable(input);
		if (dust == null) {
			return ItemStack.EMPTY;
		}
		ItemStack out = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		out.set(TrimsGaloreComponents.DUST, dust.get(TrimsGaloreComponents.DUST));
		TrimStyleComponent style = Optional.ofNullable(dust.get(TrimsGaloreComponents.STYLE))
			.orElseGet(() -> new TrimStyleComponent(Optional.empty(), false));
		out.set(TrimsGaloreComponents.STYLE, style.withGlow(true));
		return out;
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		return remainders(input, null);
	}

	@Override
	public NonNullList<ItemStack> remainders(CraftingInput input, @Nullable Level level) {
		return glowable(input) == null ? CraftingRecipe.defaultCraftingReminder(input)
			: MortarRecipe.withDamagedMortar(input, mortarSlot(input), level);
	}

	@Override
	public int mortarSlot(CraftingInput input, Level level) {
		return glowable(input) == null ? -1 : mortarSlot(input);
	}

	@Override
	public RecipeSerializer<GlowDustRecipe> getSerializer() {
		return SERIALIZER;
	}
}
