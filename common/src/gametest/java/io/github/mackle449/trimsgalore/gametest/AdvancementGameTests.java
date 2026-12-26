package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.tuner.DustTuner;
import io.github.mackle449.trimsgalore.tuner.DustTunerMenu;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import io.github.mackle449.trimsgalore.tuner.TunerSettings;
import net.minecraft.core.Holder;
import net.minecraft.world.inventory.ContainerLevelAccess;
import io.github.mackle449.trimsgalore.advancement.TrimsGaloreTriggers;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.mortar.MortarBlockEntity;
import io.github.mackle449.trimsgalore.mortar.Mortars;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.io.IOException;
import java.util.Optional;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.level.GameType;

/** The Trims Galore advancement tab: custom triggers fire from the real code paths and grant the advancements. */
public class AdvancementGameTests {
	private static final BlockPos POS = new BlockPos(1, 2, 1);
	private static final String[] STYLES = {"slime", "pulsing", "twinkling", "magmatic", "echoing", "gateway", "voided"};

	/** A knowledgeable survival player whose advancements are listening (a mock player is not in the player list). */
	private static ServerPlayer player(GameTestHelper helper, int knowledge) {
		ServerPlayer player = Knows.player(helper, knowledge);
		player.setGameMode(GameType.SURVIVAL);
		var server = helper.getLevel().getServer();
		player.getAdvancements().reload(server.getAdvancements());
		return player;
	}

	private static boolean done(GameTestHelper helper, ServerPlayer player, String id) {
		AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(TrimsGalore.id(id));
		helper.assertTrue(holder != null, "advancement " + id + " is not loaded");
		return player.getAdvancements().getOrStartProgress(holder).isDone();
	}

	private static void grind(GameTestHelper helper, ServerPlayer player, ItemStack... items) {
		io.github.mackle449.trimsgalore.mortar.MortarBlock.forget(player); // a previous grind's grace window must not turn inserts into grinds
		helper.setBlock(POS, Mortars.BLOCK.get());
		MortarBlockEntity mortar = (MortarBlockEntity) helper.getBlockEntity(POS);
		for (ItemStack item : items) {
			player.setItemInHand(InteractionHand.MAIN_HAND, item.copy());
			helper.useBlock(POS, player);
		}
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		for (int i = 0; i < mortar.steps(); i++) {
			helper.useBlock(POS, player);
		}
	}

	private static ItemStack colored() {
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		dust.set(TrimsGaloreComponents.DUST.get(), DustComposition.of(TrimMaterials.GOLD));
		return dust;
	}

	@SharedTest
	public void grindingDustGrantsDustButNotTheStyleBranch(GameTestHelper helper) {
		ServerPlayer player = player(helper, 100);
		grind(helper, player, new ItemStack(Items.GOLD_INGOT));
		helper.assertTrue(done(helper, player, "dust"), "Dust to Dust after the first grind");
		helper.assertTrue(!done(helper, player, "glow") && !done(helper, player, "slime") && !done(helper, player, "nether"), "plain dust is no style or glow");
		helper.succeed();
	}

	@SharedTest
	public void styleGroupGoalNeedsOneOfItsStyles(GameTestHelper helper) {
		ServerPlayer player = player(helper, 100);
		grind(helper, player, colored(), new ItemStack(Items.BLAZE_POWDER)); // Pulsing
		helper.assertTrue(done(helper, player, "nether"), "Nether Fashion for Pulsing dust");
		helper.assertTrue(!done(helper, player, "slime") && !done(helper, player, "portal") && !done(helper, player, "every"), "no other style branch");
		grind(helper, player, colored(), new ItemStack(Items.GLOW_INK_SAC));
		helper.assertTrue(done(helper, player, "glow"), "Glow Up");
		helper.succeed();
	}

	@SharedTest
	public void journalSavesGrantTheirOwnAdvancementByKind(GameTestHelper helper) {
		ServerPlayer player = player(helper, 100);
		ItemStack template = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get());
		template.set(TrimsGaloreComponents.DESIGN.get(), new io.github.mackle449.trimsgalore.trim.TrimDesign(Optional.of("Wing"),
			io.github.mackle449.trimsgalore.trim.Cells.empty().with(10, 10, io.github.mackle449.trimsgalore.trim.Cells.DRAWN),
			io.github.mackle449.trimsgalore.trim.Cells.empty()));
		player.setItemInHand(InteractionHand.OFF_HAND, template);
		helper.assertTrue(io.github.mackle449.trimsgalore.journal.Journal.saveHeld(player) == io.github.mackle449.trimsgalore.journal.Journal.Result.SAVED, "design not saved");
		helper.assertTrue(done(helper, player, "save_design") && !done(helper, player, "keep"), "a design grants For the Archives, not Keepsake");

		ServerPlayer other = player(helper, 100);
		other.setItemInHand(InteractionHand.OFF_HAND, colored());
		helper.assertTrue(io.github.mackle449.trimsgalore.journal.Journal.saveHeld(other) == io.github.mackle449.trimsgalore.journal.Journal.Result.SAVED, "dust not saved");
		helper.assertTrue(done(helper, other, "keep") && !done(helper, other, "save_design"), "a dust grants Keepsake, not For the Archives");
		helper.succeed();
	}

	@SharedTest
	public void knowledgeCountGrantsTheLadder(GameTestHelper helper) {
		ServerPlayer player = player(helper, 0);
		io.github.mackle449.trimsgalore.knowledge.Knowledge.setLevel(player, 6);
		helper.assertTrue(done(helper, player, "k6") && !done(helper, player, "k10"), "6 patterns: Apprentice only");
		io.github.mackle449.trimsgalore.knowledge.Knowledge.setLevel(player, 18);
		helper.assertTrue(done(helper, player, "k10") && done(helper, player, "k15") && done(helper, player, "k18"), "18 patterns: the whole ladder");
		helper.succeed();
	}

	private static final Item[] ADDITIVES = {Items.SLIME_BALL, Items.BLAZE_POWDER, Items.GLOWSTONE_DUST, Items.MAGMA_CREAM,
		Items.ECHO_SHARD, Items.NETHER_STAR, Items.DRAGON_BREATH};

	private static ItemStack gem() {
		return new ItemStack(TrimsGaloreItems.STYLISH_GEM.get());
	}

	/** Each gem check's blue button hands out what the mortar needs, and takes the advancement back for a second try. */
	@SharedTest
	public void checkWorldGemButtonsSupplyTheirAdvancement(GameTestHelper helper) throws IOException {
		ServerPlayer player = player(helper, 18);
		BlockPos at = helper.absolutePos(POS);
		player.teleportTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
		for (String style : STYLES) {
			player.getInventory().clearContent();
			PlaytestPacksGameTests.runCheck(helper, "setup/gem_" + style, player);
			ItemStack[] given = player.getInventory().items.stream().filter(s -> !s.isEmpty()).toArray(ItemStack[]::new);
			helper.assertTrue(given.length == 2, style + ": the button gave " + given.length + " stacks");
			grind(helper, player, given);
			helper.assertTrue(done(helper, player, "gem_" + style), "no advancement gem_" + style);
			PlaytestPacksGameTests.runCheck(helper, "setup/gem_" + style, player);
			helper.assertTrue(!done(helper, player, "gem_" + style), "gem_" + style + " not revoked");
		}
		// The shader lab's armor-anchor button: the setting must survive onto the worn piece.
		PlaytestPacksGameTests.runCheck(helper, "setup/shader_anchor", player);
		var trim = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).get(TrimsGaloreComponents.TRIM.get());
		helper.assertTrue(trim != null && trim.styleParams().map(p -> p.values().toString().contains("armor")).orElse(false), "anchor: " + trim);
		helper.succeed();
	}

	@SharedTest
	public void eachGemDustGroundInTheMortarGrantsOnlyItsOwnAdvancement(GameTestHelper helper) {
		ServerPlayer player = player(helper, 100);
		for (int i = 0; i < STYLES.length; i++) {
			grind(helper, player, new ItemStack(ADDITIVES[i]), gem());
			helper.assertTrue(done(helper, player, "gem_" + STYLES[i]), "gem_" + STYLES[i]);
			for (int j = i + 1; j < STYLES.length; j++) {
				helper.assertTrue(!done(helper, player, "gem_" + STYLES[j]), "gem_" + STYLES[j] + " after " + STYLES[i]);
			}
		}
		// The other gem route: a stylish gem on colored dust already of the style.
		ServerPlayer other = player(helper, 100);
		grind(helper, other, colored(), new ItemStack(Items.MAGMA_CREAM));
		helper.assertTrue(!done(helper, other, "gem_magmatic"), "styling colored dust is no gem dust");
		ItemStack styled = colored();
		styled.set(TrimsGaloreComponents.STYLE.get(), new TrimStyleComponent(style(helper, "magmatic")));
		grind(helper, other, styled, gem());
		helper.assertTrue(done(helper, other, "gem_magmatic"), "gem + magmatic dust");
		helper.succeed();
	}

	private static Holder<TrimStyle> style(GameTestHelper helper, String name) {
		return helper.getLevel().registryAccess().lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id(name)));
	}

	@SharedTest
	public void theSameDustOutOfTheTunerGrantsNoGemAdvancement(GameTestHelper helper) {
		ServerPlayer player = player(helper, 100);
		player.setGameMode(GameType.CREATIVE); // free: no ingredients to lay out
		BlockPos pos = new BlockPos(2, 2, 2);
		helper.setBlock(pos, DustTuners.BLOCK.get());
		DustTunerMenu menu = new DustTunerMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(pos)));
		player.containerMenu = menu;
		for (String name : STYLES) {
			var data = style(helper, name).value().gemDust().orElseThrow();
			DustTuner.Result result = DustTuner.craft(player, menu, data.palette().colors(),
				new TunerSettings(Optional.of(style(helper, name)), false, data.params()), 1);
			helper.assertTrue(result.ok(), name + " craft refused: " + result.key());
			menu.setSlotItem(DustTunerMenu.OUTPUT_SLOT, ItemStack.EMPTY);
			helper.assertTrue(!done(helper, player, "gem_" + name), "the tuner granted gem_" + name);
		}
		helper.succeed();
	}
}
