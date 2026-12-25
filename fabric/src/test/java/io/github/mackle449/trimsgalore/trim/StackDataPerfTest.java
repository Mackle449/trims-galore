package io.github.mackle449.trimsgalore.trim;

import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.client.render.WornTrims;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.minecraft.SharedConstants;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.Test;

/** Prints what a {@link StackData#get} costs (audit section 2); asserts nothing. */
class StackDataPerfTest {
	private static final int CALLS = 50_000;
	private static int sink;

	@Test
	void time() throws IOException {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		MappedRegistry<TrimStyle> styles = new MappedRegistry<>(TrimStyle.KEY, Lifecycle.stable());
		ResourceLocation slime = new ResourceLocation("trimsgalore:slime");
		try (InputStream in = getClass().getResourceAsStream("/data/trimsgalore/trimsgalore/trim_style/slime.json")) {
			Map<String, StyleParamSpec> specs = StyleParamSpec.MAP
				.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject().get("params"))
				.result().orElseThrow();
			Registry.register(styles, slime, new TrimStyle(Ingredient.of(Items.SLIME_BALL), new StyleEffect.Slime(),
				Component.literal("Slime"), Optional.empty(), specs));
		}
		styles.freeze();
		MappedRegistry<TrimPattern> patterns = new MappedRegistry<>(Registries.TRIM_PATTERN, Lifecycle.stable());
		ResourceLocation sentry = new ResourceLocation("sentry");
		Registry.register(patterns, sentry, new TrimPattern(sentry, Items.PAPER.builtInRegistryHolder(), Component.literal("Sentry")));
		patterns.freeze();
		RegistryAccess registries = new RegistryAccess.ImmutableRegistryAccess(List.of(styles, patterns));
		RegistryView.serverStopped();
		RegistryView.client(() -> registries);
		try {
			TrimsGaloreTrim design = design("x".repeat(TrimDesign.MAX_NAME_LENGTH), 1);
			List<DustComposition> parts = new ArrayList<>();
			for (int i = 0; i < 16; i++) {
				parts.add(DustComposition.of(ResourceKey.create(Registries.TRIM_MATERIAL, new ResourceLocation("trimsgalore", "material_" + i))));
			}
			TrimsGaloreTrim dust = new TrimsGaloreTrim(
				new PatternSource.Vanilla(patterns.getHolder(ResourceKey.create(Registries.TRIM_PATTERN, sentry)).orElseThrow()),
				new PaletteSource.Blend(DustComposition.blend(parts)),
				Optional.of(styles.getHolder(ResourceKey.create(TrimStyle.KEY, slime)).orElseThrow()), true,
				Optional.of(new StyleParams(Map.of("mix", new StyleParams.Value.Num(0.6), "shape", new StyleParams.Value.Text("sine")))));
			hits("largest design trim", design);
			hits("dust trim, 16 materials", dust);
			hits("dust trim, 2 materials", new TrimsGaloreTrim(dust.pattern(), new PaletteSource.Blend(DustComposition.blend(parts.subList(0, 2))),
				dust.style(), dust.glow(), dust.styleParams()));

			List<ItemStack> misses = new ArrayList<>();
			for (int i = 0; i < 500; i++) {
				misses.add(stack(design("miss " + i, 2 + i)));
			}
			StackData.Cache.clear();
			long start = System.nanoTime();
			for (ItemStack stack : misses) {
				sink += TrimsGaloreComponents.TRIM.get(stack).hashCode();
			}
			System.out.println("StackData miss, largest design trim: " + (System.nanoTime() - start) / misses.size() + " ns (500 misses)");
		} finally {
			RegistryView.serverStopped();
			RegistryView.client(() -> null);
		}
	}

	/** Every cell of both layers drawn or pinned at random: the payload that compresses worst. */
	private static TrimsGaloreTrim design(String name, long seed) {
		Random random = new Random(seed);
		byte[] one = new byte[Cells.PACKED_BYTES];
		byte[] two = new byte[Cells.PACKED_BYTES];
		for (byte[] layer : new byte[][] {one, two}) {
			for (int i = 0; i < layer.length; i++) {
				layer[i] = (byte) (random.nextInt(10) | random.nextInt(10) << 4);
			}
		}
		return new TrimsGaloreTrim(new PatternSource.Design(new TrimDesign(Optional.of(name), Cells.ofPacked(one), Cells.ofPacked(two))),
			new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)), Optional.empty(), false);
	}

	private static ItemStack stack(TrimsGaloreTrim trim) {
		ItemStack stack = new ItemStack(Items.IRON_CHESTPLATE);
		TrimsGaloreComponents.TRIM.set(stack, trim);
		return stack;
	}

	/** Reads a second, separately encoded stack: equal tags that share no strings with the cached copy. */
	private static void hits(String what, TrimsGaloreTrim trim) {
		sink += TrimsGaloreComponents.TRIM.get(stack(trim)).hashCode();
		ItemStack worn = stack(trim);
		for (int i = 0; i < 200_000; i++) {
			sink += TrimsGaloreComponents.TRIM.get(worn) == null ? 0 : 1;
		}
		long[] batches = new long[20];
		for (int b = 0; b < batches.length; b++) {
			long start = System.nanoTime();
			for (int i = 0; i < CALLS; i++) {
				sink += TrimsGaloreComponents.TRIM.get(worn) == null ? 0 : 1;
			}
			batches[b] = System.nanoTime() - start;
		}
		Arrays.sort(batches);
		System.out.println("StackData hit, " + what + ": " + (batches[9] + batches[10]) / 2 / CALLS + " ns (tag "
			+ worn.getTag().toString().length() + " chars)");
		// The worn renderer's per-tick memo over the same stack.
		Object wearer = new Object();
		for (int b = 0; b < batches.length; b++) {
			long start = System.nanoTime();
			for (int i = 0; i < CALLS; i++) {
				sink += WornTrims.read(wearer, EquipmentSlot.CHEST, worn).hidden() ? 0 : 1;
			}
			batches[b] = System.nanoTime() - start;
		}
		Arrays.sort(batches);
		System.out.println("Memo hit, " + what + ": " + (batches[9] + batches[10]) / 2 / CALLS + " ns");
		WornTrims.forget();
	}
}
