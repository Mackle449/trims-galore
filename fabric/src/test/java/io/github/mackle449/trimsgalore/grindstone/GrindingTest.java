package io.github.mackle449.trimsgalore.grindstone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.trim.RegistryView;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The strip rule on 1.20.1's stacks: what comes out of the grindstone, and what keeps vanilla's result. */
class GrindingTest {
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

	private static ItemStack trimmed() {
		ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
		armor.getOrCreateTag().put("Trim", new CompoundTag());
		return armor;
	}

	@Test
	void aStrippedPieceStacksWithAPlainOne() {
		ItemStack out = Grinding.result(ItemStack.EMPTY, trimmed(), ItemStack.EMPTY, true);
		assertTrue(ItemStack.isSameItemSameTags(new ItemStack(Items.IRON_CHESTPLATE), out), String.valueOf(out.getTag()));
	}

	@Test
	void vanillasResultStandsWhenNothingIsStripped() {
		ItemStack vanilla = new ItemStack(Items.STICK);
		assertSame(vanilla, Grinding.result(vanilla, trimmed(), ItemStack.EMPTY, false), "strip switch off");
		ItemStack enchanted = trimmed();
		enchanted.enchant(Enchantments.UNBREAKING, 1);
		assertSame(vanilla, Grinding.result(vanilla, enchanted, ItemStack.EMPTY, true), "first grind: enchantments only");
		assertSame(vanilla, Grinding.result(vanilla, trimmed(), trimmed(), true), "two-item repair");
		ItemStack cursed = trimmed();
		cursed.enchant(Enchantments.VANISHING_CURSE, 1);
		assertEquals(1, Grinding.strippedPiece(cursed, ItemStack.EMPTY).getCount(), "curses don't count");
	}
}
