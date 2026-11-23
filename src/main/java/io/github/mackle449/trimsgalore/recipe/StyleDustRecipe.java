package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Styling: the mortar, exactly 1 Trimming Dust, exactly 1 additive (some {@link TrimStyle}'s, never a trim
 * material) and {@code shard_count} (default 0: styling is not paid in shards, user 2026-11-22; a pack can add a cost back) of
 * {@code shard_item} (default {@code trimsgalore:trim_shards}) and nothing else give 1 dust with the dust's composition (or none, if it is special) and the additive's
 * style, replacing any style it had. Special dust only takes a style with {@code special}. The additive and any
 * shards are consumed; the mortar takes 1 damage like in {@link MortarBlendRecipe}.
 * Dust that already has the additive's style does not match.
 * <p>Restyling special dust (no composition, special style) costs {@code special_count} (default 1) of
 * {@code special_item} (default {@code trimsgalore:stylish_gem}; user 2026-11-22) instead of any shards, so one gem
 * does not unlock every special look: special dust with a gem missing does not match, and colored dust with a gem
 * does not match.
 * <p>The additive lookup needs the style registry, which {@code assemble(CraftingInput)} is not given: {@code matches}
 * and the level-aware remainders use the level's registries, the registry-less calls the last known ones
 * ({@link TrimStyles#registries()}), so nothing depends on {@code matches} having run first.
 */
public class StyleDustRecipe extends CustomRecipe implements MortarRecipe {
	public static final MapCodec<StyleDustRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Identifier.CODEC.optionalFieldOf("shard_item", TrimsGalore.id("trim_shards")).forGetter(r -> r.shardItem),
		Codec.intRange(0, 8).optionalFieldOf("shard_count", 0).forGetter(r -> r.shardCount),
		Identifier.CODEC.optionalFieldOf("special_item", TrimsGalore.id("stylish_gem")).forGetter(r -> r.specialItem),
		Codec.intRange(0, 8).optionalFieldOf("special_count", 1).forGetter(r -> r.specialCount)
	).apply(i, StyleDustRecipe::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, StyleDustRecipe> STREAM_CODEC = StreamCodec.composite(
		Identifier.STREAM_CODEC, r -> r.shardItem,
		ByteBufCodecs.VAR_INT, r -> r.shardCount,
		Identifier.STREAM_CODEC, r -> r.specialItem,
		ByteBufCodecs.VAR_INT, r -> r.specialCount,
		StyleDustRecipe::new);
	public static final RecipeSerializer<StyleDustRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	private final Identifier shardItem;
	private final int shardCount;
	private final Identifier specialItem;
	private final int specialCount;

	public StyleDustRecipe() {
		this(TrimsGalore.id("trim_shards"), 0, TrimsGalore.id("stylish_gem"), 1);
	}

	public StyleDustRecipe(Identifier shardItem, int shardCount, Identifier specialItem, int specialCount) {
		this.shardItem = shardItem;
		this.shardCount = shardCount;
		this.specialItem = specialItem;
		this.specialCount = specialCount;
	}

	private record Resolved(int mortarSlot, ItemStack dust, Holder<TrimStyle> style) {
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return resolve(input, level.registryAccess()).isPresent();
	}

	/** Stateless: resolves from the input and the last known registries ({@link TrimStyles#registries()}). */
	private Optional<Resolved> resolve(CraftingInput input) {
		HolderLookup.Provider registries = TrimStyles.registries();
		return registries == null ? Optional.empty() : resolve(input, registries);
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		return resolve(input).map(r -> {
			ItemStack out = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
			out.set(TrimsGaloreComponents.DUST, r.dust().get(TrimsGaloreComponents.DUST));
			TrimStyleComponent current = r.dust().get(TrimsGaloreComponents.STYLE);
			out.set(TrimsGaloreComponents.STYLE, new TrimStyleComponent(Optional.of(r.style()), current != null && current.glow())); // glow stays
			return out;
		}).orElse(ItemStack.EMPTY);
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
		return remainders(input, null);
	}

	@Override
	public NonNullList<ItemStack> remainders(CraftingInput input, @Nullable Level level) {
		Optional<Resolved> resolved = level == null ? resolve(input) : resolve(input, level.registryAccess());
		return resolved.map(r -> MortarRecipe.withDamagedMortar(input, r.mortarSlot(), level))
			.orElseGet(() -> CraftingRecipe.defaultCraftingReminder(input));
	}

	@Override
	public int mortarSlot(CraftingInput input, Level level) {
		return resolve(input, level.registryAccess()).map(Resolved::mortarSlot).orElse(-1);
	}

	private Optional<Resolved> resolve(CraftingInput input, HolderLookup.Provider registries) {
		int mortarSlot = -1;
		ItemStack dust = null;
		Holder<TrimStyle> style = null;
		int shards = 0;
		int gems = 0;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.is(TrimsGaloreItems.MORTAR_AND_PESTLE) && mortarSlot < 0) {
				mortarSlot = i;
			} else if (stack.is(TrimsGaloreItems.TRIMMING_DUST) && dust == null) {
				dust = stack;
			} else if (BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(shardItem)) {
				shards++;
			} else if (BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(specialItem)) {
				gems++;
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
		TrimStyleComponent current = dust.get(TrimsGaloreComponents.STYLE);
		if (dust.has(TrimsGaloreComponents.TUNED)) {
			return Optional.empty(); // tuned dust is final (the Dust Tuner changes it)
		}
		boolean special = dust.get(TrimsGaloreComponents.DUST) == null && current != null && current.style().isPresent();
		// Special dust pays the special item, anything else the shards; the other kind must be absent.
		if (special ? (gems != specialCount || shards != 0) : (shards != shardCount || gems != 0)) {
			return Optional.empty();
		}
		if (dust.get(TrimsGaloreComponents.DUST) == null && (current == null || current.style().isEmpty() || !style.value().special())) {
			return Optional.empty(); // empty dust is not dust; special dust only takes a special-capable style
		}
		if (current != null && current.style().isPresent() && TrimStyles.same(current.style().get(), style)) {
			return Optional.empty(); // already has this style: do not burn an additive and durability for nothing
		}
		return Optional.of(new Resolved(mortarSlot, dust, style));
	}

	@Override
	public RecipeSerializer<StyleDustRecipe> getSerializer() {
		return SERIALIZER;
	}
}
