package io.github.mackle449.trimsgalore.recipe;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.RegistryView;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Our smithing recipes on 1.20.1: their network form, and what a trim does to the armor's NBT. */
class RecipeTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		RegistryAccess registries = new RegistryAccess.ImmutableRegistryAccess(List.of());
		RegistryView.client(() -> registries);
	}

	@AfterAll
	static void reset() {
		RegistryView.client(() -> null);
	}

	private static final String SHAPE = "{\"template\":{\"item\":\"minecraft:stick\"},\"base\":{\"tag\":\"minecraft:trimmable_armor\"},"
		+ "\"addition\":{\"item\":\"trimsgalore:x\"},\"pattern\":\"minecraft:coast\"}";

	private static <T extends Recipe<?>> byte[] bytes(RecipeSerializer<T> serializer, T recipe) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		serializer.toNetwork(buf, recipe);
		byte[] out = new byte[buf.readableBytes()];
		buf.readBytes(out);
		return out;
	}

	private static <T extends Recipe<?>> void sync(RecipeSerializer<T> serializer) {
		var id = TrimsGalore.id("r");
		T loaded = serializer.fromJson(id, JsonParser.parseString(SHAPE.replace("trimsgalore:x", "minecraft:gold_ingot")).getAsJsonObject());
		byte[] sent = bytes(serializer, loaded);
		T read = serializer.fromNetwork(id, new FriendlyByteBuf(Unpooled.wrappedBuffer(sent)));
		assertArrayEquals(sent, bytes(serializer, read));
		assertEquals(id, read.getId());
	}

	@Test
	void smithingRecipesSync() {
		sync(DustTrimRecipe.SERIALIZER);
		sync(DustTrimAnyRecipe.SERIALIZER);
		sync(DesignTrimRecipe.SERIALIZER);
	}

	private static TrimsGaloreTrim trim() {
		TrimDesign design = new TrimDesign(Optional.empty(), Cells.empty().with(10, 10, Cells.DRAWN), Cells.empty());
		return new TrimsGaloreTrim(new PatternSource.Design(design), new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)),
			Optional.empty());
	}

	@Test
	void trimmingKeepsForeignNbtAndDropsVanillasTrim() {
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.setDamageValue(7);
		armor.enchant(Enchantments.UNBREAKING, 2);
		armor.setHoverName(Component.literal("Mine"));
		armor.getOrCreateTag().putString("othermod:key", "kept");
		armor.getOrCreateTag().put("Trim", new CompoundTag());
		CompoundTag expected = armor.getTag().copy();
		expected.remove("Trim");

		ItemStack trimmed = DustTrimRecipe.applyTrim(armor, trim());
		assertEquals(trim(), TrimsGaloreComponents.TRIM.get(trimmed));
		CompoundTag rest = trimmed.getTag().copy();
		rest.remove(TrimsGaloreComponents.TRIM.key());
		assertEquals(expected, rest);
		assertTrue(DustTrimRecipe.applyTrim(trimmed, trim()).isEmpty(), "the same trim again gives nothing");
		assertTrue(armor.getTag().contains("Trim"), "the input is not changed");
	}

	@Test
	void aStrippedPieceStacksWithAPlainOne() {
		ItemStack plain = new ItemStack(Items.IRON_CHESTPLATE);
		ItemStack trimmed = DustTrimRecipe.applyTrim(new ItemStack(Items.IRON_CHESTPLATE), trim());
		assertFalse(ItemStack.isSameItemSameTags(plain, trimmed));
		TrimsGaloreComponents.TRIM.remove(trimmed);
		plain.setDamageValue(0); // a crafted damageable item carries "Damage", as the trimmed copy of one does
		trimmed.setDamageValue(0);
		assertTrue(ItemStack.isSameItemSameTags(plain, trimmed));
	}
}
