package io.github.mackle449.trimsgalore.trim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The rules of values in item NBT ({@link StackData}, {@link RegistryView}). */
class StackDataTest {
	private static final ResourceLocation SLIME = new ResourceLocation("trimsgalore:slime");
	private static RegistryAccess first;
	private static RegistryAccess second;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		first = registries();
		second = registries();
	}

	private static RegistryAccess registries() {
		MappedRegistry<TrimStyle> styles = new MappedRegistry<>(TrimStyle.KEY, Lifecycle.stable());
		Registry.register(styles, SLIME, new TrimStyle(Ingredient.of(Items.SLIME_BALL), new StyleEffect.Slime(),
			Component.literal("Slime"), Optional.empty(), Map.of()));
		styles.freeze();
		return new RegistryAccess.ImmutableRegistryAccess(List.of(styles));
	}

	private static Holder<TrimStyle> slime(RegistryAccess registries) {
		return registries.registryOrThrow(TrimStyle.KEY).getHolder(ResourceKey.create(TrimStyle.KEY, SLIME)).orElseThrow();
	}

	@BeforeEach
	void view() {
		RegistryView.serverStopped();
		RegistryView.client(() -> first);
	}

	@AfterEach
	void reset() {
		RegistryView.serverStopped();
		RegistryView.client(() -> null);
	}

	private static TrimDesign design(Optional<String> name) {
		return new TrimDesign(name, Cells.empty().with(10, 10, Cells.DRAWN), Cells.empty());
	}

	private static ResourceKey<TrimMaterial> material(String path) {
		return ResourceKey.create(Registries.TRIM_MATERIAL, new ResourceLocation("trimsgalore", path));
	}

	@Test
	void stacksWithoutOurKeyAreNeverDecodedOrLookedUp() {
		AtomicInteger asked = new AtomicInteger();
		RegistryView.client(() -> {
			asked.incrementAndGet();
			return first;
		});
		ItemStack untagged = new ItemStack(Items.IRON_INGOT);
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE); // has a tag (Damage), not our key
		assertNull(TrimsGaloreComponents.TRIM.get(untagged));
		assertNull(TrimsGaloreComponents.TRIM.get(armor));
		assertNull(TrimsGaloreComponents.DUST.get(ItemStack.EMPTY));
		assertFalse(untagged.hasTag(), "reading adds no tag");
		assertEquals(0, asked.get());
		assertEquals(0, StackData.Cache.size());
	}

	@Test
	void aChangedStackGivesTheNewValueAndTheOldOneStays() {
		ItemStack stack = new ItemStack(Items.PAPER);
		TrimsGaloreComponents.DESIGN.set(stack, design(Optional.of("one")));
		TrimDesign one = TrimsGaloreComponents.DESIGN.get(stack);
		assertSame(one, TrimsGaloreComponents.DESIGN.get(stack), "cached");
		stack.getTag().getCompound(TrimsGaloreComponents.DESIGN.key()).putString("name", "two"); // in place
		assertEquals(Optional.of("two"), TrimsGaloreComponents.DESIGN.get(stack).name());
		assertEquals(Optional.of("one"), one.name());
		stack.getTag().getCompound(TrimsGaloreComponents.DESIGN.key()).putString("name", "one");
		assertSame(one, TrimsGaloreComponents.DESIGN.get(stack), "the cache kept its own copy of the first tag");
	}

	@Test
	void eachRegistrySetAndThreadSeesItsOwnHolders() throws InterruptedException {
		Thread[] server = new Thread[1];
		Throwable[] failure = new Throwable[1];
		RegistryView.client(() -> second);
		ItemStack stack = new ItemStack(Items.SLIME_BALL);
		TrimsGaloreComponents.STYLE.set(stack, new TrimStyleComponent(Optional.of(slime(second)), false));
		server[0] = new Thread(() -> {
			for (int i = 0; i < 2000; i++) {
				assertSame(slime(first), TrimsGaloreComponents.STYLE.get(stack).style().orElseThrow());
			}
		});
		server[0].setUncaughtExceptionHandler((thread, e) -> failure[0] = e);
		RegistryView.server(() -> Thread.currentThread() == server[0] ? first : null);
		server[0].start();
		for (int i = 0; i < 2000; i++) {
			assertSame(slime(second), TrimsGaloreComponents.STYLE.get(stack).style().orElseThrow());
		}
		server[0].join();
		assertNull(failure[0]);
		assertEquals(2, StackData.Cache.size());
		RegistryView.serverStopped();
		assertEquals(0, StackData.Cache.size());
		assertSame(second, RegistryView.current(), "the server's view is gone");
	}

	/** One game session, two worlds: the second server's view must answer, with nothing left over from the first. */
	@Test
	void aViewSetAgainAfterAClearAnswersFromTheNewRegistries() {
		RegistryView.client(() -> null);
		ItemStack dust = new ItemStack(Items.IRON_INGOT);
		RegistryView.server(() -> first);
		TrimsGaloreComponents.STYLE.set(dust, new TrimStyleComponent(Optional.of(slime(first)), false));
		assertSame(slime(first), TrimsGaloreComponents.STYLE.get(dust).style().orElseThrow());
		RegistryView.serverStopped();
		assertNull(TrimsGaloreComponents.STYLE.get(dust), "no view, no value");
		RegistryView.server(() -> second);
		assertSame(slime(second), TrimsGaloreComponents.STYLE.get(dust).style().orElseThrow());
	}

	/** Singleplayer: the client leaves while its own server is still saving, so that server keeps its view. */
	@Test
	void leavingThenStoppingKeepsTheServersViewUntilItStops() {
		RegistryView.server(() -> first);
		ItemStack dust = styled();
		RegistryView.client(() -> null); // no connection once left
		RegistryView.clientLeft();
		assertEquals(0, StackData.Cache.size());
		assertSame(slime(first), TrimsGaloreComponents.STYLE.get(dust).style().orElseThrow(), "the server still reads");
		RegistryView.serverStopped();
		assertNull(TrimsGaloreComponents.STYLE.get(dust));
		assertEquals(0, StackData.Cache.size());
	}

	@Test
	void stoppingThenLeavingDropsBoth() {
		RegistryView.server(() -> first);
		ItemStack dust = styled();
		assertSame(slime(first), TrimsGaloreComponents.STYLE.get(dust).style().orElseThrow());
		RegistryView.serverStopped();
		RegistryView.client(() -> null);
		RegistryView.clientLeft();
		assertNull(RegistryView.current());
		assertEquals(0, StackData.Cache.size());
	}

	@Test
	void leavingWithoutAServerDropsOnlyTheCache() {
		ItemStack dust = styled();
		assertSame(slime(first), TrimsGaloreComponents.STYLE.get(dust).style().orElseThrow());
		RegistryView.clientLeft();
		assertEquals(0, StackData.Cache.size());
		assertSame(first, RegistryView.current(), "the client view is the connection's own");
	}

	private ItemStack styled() {
		ItemStack dust = new ItemStack(Items.IRON_INGOT);
		TrimsGaloreComponents.STYLE.set(dust, new TrimStyleComponent(Optional.of(slime(first)), false));
		return dust;
	}

	@Test
	void setThenRemoveStacksWithAPlainOne() {
		for (ItemStack plain : List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.IRON_CHESTPLATE))) {
			ItemStack stack = plain.copy();
			TrimsGaloreComponents.DUST.set(stack, DustComposition.of(material("gold")));
			assertFalse(ItemStack.isSameItemSameTags(plain, stack));
			TrimsGaloreComponents.DUST.remove(stack);
			assertTrue(ItemStack.isSameItemSameTags(plain, stack));
		}
	}

	@Test
	void equalValuesWriteEqualTagsWhateverTheBuildOrder() {
		Map<ResourceKey<TrimMaterial>, Integer> forward = new LinkedHashMap<>();
		Map<ResourceKey<TrimMaterial>, Integer> backward = new LinkedHashMap<>();
		forward.put(material("a"), 420);
		forward.put(material("b"), 420);
		backward.put(material("b"), 420);
		backward.put(material("a"), 420);
		DustComposition ab = DustComposition.create(forward).result().orElseThrow();
		DustComposition ba = DustComposition.create(backward).result().orElseThrow();
		assertSameTags(TrimsGaloreComponents.DUST, ab, ba);

		Map<String, StyleParams.Value> x = new LinkedHashMap<>();
		Map<String, StyleParams.Value> y = new LinkedHashMap<>();
		x.put("mix", new StyleParams.Value.Num(0.5));
		x.put("shape", new StyleParams.Value.Text("tri"));
		y.put("shape", new StyleParams.Value.Text("tri"));
		y.put("mix", new StyleParams.Value.Num(0.5));
		assertSameTags(TrimsGaloreComponents.TUNED, new TunedDust(Optional.empty(), Optional.of(new StyleParams(x))),
			new TunedDust(Optional.empty(), Optional.of(new StyleParams(y))));
		assertSameTags(TrimsGaloreComponents.TRIM,
			new TrimsGaloreTrim(new PatternSource.Design(design(Optional.empty())), new PaletteSource.Blend(ab),
				Optional.of(slime(first)), false, Optional.of(new StyleParams(x))),
			new TrimsGaloreTrim(new PatternSource.Design(design(Optional.empty())), new PaletteSource.Blend(ba),
				Optional.of(slime(first)), false, Optional.of(new StyleParams(y))));
	}

	private static <T> void assertSameTags(StackData<T> data, T a, T b) {
		ItemStack left = new ItemStack(Items.PAPER);
		ItemStack right = new ItemStack(Items.PAPER);
		data.set(left, a);
		data.set(right, b);
		assertTrue(ItemStack.isSameItemSameTags(left, right), data.key());
	}

	@Test
	void aBadValueIsCachedOnceAndLeftAlone() {
		ItemStack stack = new ItemStack(Items.PAPER);
		stack.getOrCreateTag().putString(TrimsGaloreComponents.DUST.key(), "junk");
		CompoundTag before = stack.getTag().copy();
		assertNull(TrimsGaloreComponents.DUST.get(stack));
		assertNull(TrimsGaloreComponents.DUST.get(stack));
		assertEquals(1, StackData.Cache.size(), "one entry, so one warning");
		assertEquals(before, stack.getTag());
	}

	@Test
	void withoutRegistriesNothingIsCached() {
		ItemStack stack = new ItemStack(Items.PAPER);
		TrimsGaloreComponents.DUST.set(stack, DustComposition.of(material("gold")));
		RegistryView.client(() -> null);
		assertNull(TrimsGaloreComponents.DUST.get(stack));
		assertEquals(0, StackData.Cache.size());
		RegistryView.client(() -> first);
		assertEquals(DustComposition.of(material("gold")), TrimsGaloreComponents.DUST.get(stack));
	}
}
