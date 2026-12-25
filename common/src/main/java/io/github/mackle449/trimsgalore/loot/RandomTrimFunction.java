package io.github.mackle449.trimsgalore.loot;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * {@code trimsgalore:random_trim}: puts a plain vanilla {@code minecraft:trim} (no style, no glow, nothing of ours)
 * with a random pattern and material on the stack; vanilla {@code set_components} can't randomize. Optional
 * {@code patterns} / {@code materials} are trim pattern / material tags to pick from; absent = every registered
 * entry in the {@code minecraft} namespace (so our coal material is not rolled; a tag may include it).
 * Picks from the registries at roll time (sorted by id, so a seeded roll is reproducible); an empty or missing tag
 * leaves the stack untrimmed.
 */
public class RandomTrimFunction extends LootItemConditionalFunction {
	public static final LootItemFunctionType TYPE = new LootItemFunctionType(new Serializer());

	private final Optional<TagKey<TrimPattern>> patterns;
	private final Optional<TagKey<TrimMaterial>> materials;

	private RandomTrimFunction(LootItemCondition[] conditions, Optional<TagKey<TrimPattern>> patterns,
		Optional<TagKey<TrimMaterial>> materials) {
		super(conditions);
		this.patterns = patterns;
		this.materials = materials;
	}

	public static void register() {
		Services.REGISTRATION.register(Registries.LOOT_FUNCTION_TYPE, TrimsGalore.id("random_trim"), () -> TYPE);
	}

	@Override
	public LootItemFunctionType getType() {
		return TYPE;
	}

	@Override
	protected ItemStack run(ItemStack stack, LootContext context) {
		HolderLookup.Provider access = context.getLevel().registryAccess();
		List<Holder<TrimPattern>> patternChoices = choices(access.lookupOrThrow(Registries.TRIM_PATTERN), patterns);
		List<Holder<TrimMaterial>> materialChoices = choices(access.lookupOrThrow(Registries.TRIM_MATERIAL), materials);
		if (patternChoices.isEmpty() || materialChoices.isEmpty()) {
			return stack;
		}
		var random = context.getRandom();
		ArmorTrim.setTrim(context.getLevel().registryAccess(), stack, // takes only trimmable armor, as vanilla's trims do
			new ArmorTrim(materialChoices.get(random.nextInt(materialChoices.size())),
				patternChoices.get(random.nextInt(patternChoices.size()))));
		return stack;
	}

	private static <T> List<Holder<T>> choices(HolderLookup.RegistryLookup<T> registry, Optional<TagKey<T>> tag) {
		Stream<Holder<T>> stream = tag.isPresent()
			? registry.get(tag.get()).map(set -> set.stream().map(h -> (Holder<T>) h)).orElseGet(Stream::empty)
			: registry.listElements().map(h -> (Holder<T>) h)
				.filter(h -> h.unwrapKey().map(k -> k.location().getNamespace().equals("minecraft")).orElse(false));
		return stream.sorted(Comparator.comparing(h -> h.unwrapKey().map(ResourceKey::location).map(Object::toString).orElse(""))).toList();
	}

	/** Reads and writes the function's JSON: the fields of 1.21.1's codec. */
	public static class Serializer extends LootItemConditionalFunction.Serializer<RandomTrimFunction> {
		@Override
		public void serialize(JsonObject json, RandomTrimFunction function, JsonSerializationContext context) {
			super.serialize(json, function, context);
			function.patterns.ifPresent(tag -> json.addProperty("patterns", "#" + tag.location()));
			function.materials.ifPresent(tag -> json.addProperty("materials", "#" + tag.location()));
		}

		@Override
		public RandomTrimFunction deserialize(JsonObject json, JsonDeserializationContext context, LootItemCondition[] conditions) {
			return new RandomTrimFunction(conditions, tag(json, "patterns", Registries.TRIM_PATTERN),
				tag(json, "materials", Registries.TRIM_MATERIAL));
		}

		private static <T> Optional<TagKey<T>> tag(JsonObject json, String name, ResourceKey<Registry<T>> registry) {
			return json.has(name) ? Optional.of(TagKey.hashedCodec(registry).parse(JsonOps.INSTANCE, json.get(name))
				.getOrThrow(false, error -> {
				})) : Optional.empty();
		}
	}
}
