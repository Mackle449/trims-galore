package io.github.mackle449.trimsgalore.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.journal.JournalScreen;
import io.github.mackle449.trimsgalore.client.render.PixelImage;
import io.github.mackle449.trimsgalore.item.TrimmingJournalItem;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalData;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.TrimMaterials;

/**
 * Screenshots of the trimming journal for review by eye at knowledge 18: the home contents, the Styles category, the
 * Echoing entry, a multi-spread entry (Writing and Copying), the saved-dust list and three saved-dust detail pages.
 * Assertions are light: the item's use opens a {@link JournalScreen}, the synced levels reach the client, the saved
 * dust reaches the client, "Save held dust" really saves on the server, and the shots differ from one another.
 * Written to {@code build/run/clientGameTest/journal-screenshots}. Local only (not part of {@code ./gradlew build}).
 */
public class JournalClientGameTest implements FabricClientGameTest {
	private static final int WINDOW_W = 1920;
	private static final int WINDOW_H = 1080;
	private static final int GUI_SCALE = 4;
	private static final int KNOWLEDGE = 18;

	private final List<String> failures = new ArrayList<>();
	private final List<String> notes = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			try {
				run(context, world);
			} finally {
				context.runOnClient(mc -> mc.options.guiScale().set(0));
			}
		}
		String report = String.join("; ", notes);
		System.out.println("[Journal] " + report);
		if (!failures.isEmpty()) {
			throw new AssertionError("Journal FAILED: " + failures.size() + " problem(s). " + report + "\n  " + String.join("\n  ", failures));
		}
	}

	private static ItemStack dust(java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.item.equipment.trim.TrimMaterial>, Integer> weights) {
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		dust.set(TrimsGaloreComponents.DUST, DustComposition.create(weights).getOrThrow());
		return dust;
	}

	private static JournalEntry entry(String name, PaletteSource palette, String style, boolean glow, List<Identifier> parts, String additive) {
		return new JournalEntry(name, palette, Optional.ofNullable(style).map(TrimsGalore::id), glow, parts,
			Optional.ofNullable(additive).map(Identifier::withDefaultNamespace));
	}

	private void run(ClientGameTestContext context, TestSingleplayerContext world) {
		Path dir = FabricLoader.getInstance().getGameDir().resolve("journal-screenshots");
		world.getServer().runCommand("gamemode survival @p");
		context.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) {
				mc.gui.hud.toggle();
			}
		});

		// Saved dusts: some written straight into the attachment (with mortar parts, a tuned palette and a portal style
		// above the player's knowledge), the rest through the real save path.
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			Knowledge.setLevel(player, KNOWLEDGE);
			player.getInventory().add(new ItemStack(TrimsGaloreItems.TRIMMING_JOURNAL));
			Identifier gold = Identifier.withDefaultNamespace("gold_ingot");
			Identifier redstone = Identifier.withDefaultNamespace("redstone");
			Identifier lapis = Identifier.withDefaultNamespace("lapis_lazuli");
			DustComposition mixed = DustComposition.create(java.util.Map.of(TrimMaterials.GOLD, 280, TrimMaterials.REDSTONE, 560)).getOrThrow();
			JournalData data = JournalData.EMPTY
				.with(entry("Ember", new PaletteSource.Blend(mixed), "magmatic", false, List.of(), null))
				.with(entry("Sunset Mix", new PaletteSource.Blend(mixed), null, false, List.of(gold, redstone, redstone), null))
				.with(entry("Slime Gold", new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)), "slime", false,
					List.of(gold), "slime_ball"))
				.with(entry("Tuned Lapis", new PaletteSource.Colors(TrimPalette.of(0xFFE8F0FF, 0xFFB5C8F5, 0xFF8AA6EA, 0xFF5E80D6, 0xFF3F5FBA,
					0xFF2B4596, 0xFF1D3073, 0xFF121E4D)), "twinkling", false, List.of(), null))
				.with(entry("Portal Glow", new PaletteSource.Blend(DustComposition.of(TrimMaterials.AMETHYST)), "gateway", true, List.of(), null));
			player.setAttached(Journal.ATTACHMENT, data);
			player.setItemInHand(InteractionHand.OFF_HAND, dust(java.util.Map.of(TrimMaterials.DIAMOND, 840)));
		});
		context.waitTicks(10);

		// Opening: the item's client hook, as using the journal runs it.
		context.runOnClient(mc -> TrimmingJournalItem.clientOpener.run());
		context.waitForScreen(JournalScreen.class);
		context.getInput().resizeWindow(WINDOW_W, WINDOW_H);
		context.runOnClient(mc -> mc.options.guiScale().set(GUI_SCALE));
		context.waitTicks(10);
		context.runOnClient(mc -> mc.resizeGui());
		context.waitTicks(5);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof JournalScreen)) {
			failures.add("using the journal did not open a JournalScreen");
			return;
		}
		int slimeLevel = context.computeOnClient(mc -> KnowledgeLevels.synced().style(TrimsGalore.id("slime")));
		notes.add("synced slime level " + slimeLevel);
		if (slimeLevel != 6) {
			failures.add("the knowledge levels were not synced to the client (slime " + slimeLevel + ")");
		}
		int clientSaved = context.computeOnClient(mc -> Journal.data(mc.player).size());
		if (clientSaved != 5) {
			failures.add("saved dusts did not sync to the client: " + clientSaved);
		}

		PixelImage contents = shot(context, dir, "journal_home", s -> s.goHome());
		shot(context, dir, "journal_category_styles", s -> s.goCategory("styles"));
		shot(context, dir, "journal_entry_echoing", s -> s.goEntry("styles", "echoing"));
		shot(context, dir, "journal_entry_multi_1", s -> s.goEntry("station", "write"));
		shot(context, dir, "journal_entry_multi_2", s -> s.goSpread(1));
		shot(context, dir, "journal_entry_saved_dusts", s -> s.goEntry("journal", "saved_dusts"));
		shot(context, dir, "journal_run_1", s -> s.goEntry("journal", "knowledge"));
		shot(context, dir, "journal_run_2", s -> s.goSpread(1));
		shot(context, dir, "journal_category_extras", s -> s.goCategory("extras"));
		shot(context, dir, "journal_entry_coal", s -> s.goEntry("extras", "coal"));
		PixelImage dusts = shot(context, dir, "journal_saved_dusts", s -> s.goDusts());
		if (context.computeOnClient(mc -> ((JournalScreen) mc.gui.screen()).spreads()) < 2) {
			failures.add("the saved-dust view should have a dust spread and a design spread");
		}
		shot(context, dir, "journal_entry_tree", s -> {
			s.goDusts();
			s.openEntry(1);
		});
		shot(context, dir, "journal_entry_mortar_styled", s -> {
			s.goDusts();
			s.openEntry(2);
		});
		shot(context, dir, "journal_entry_tuned", s -> {
			s.goDusts();
			s.openEntry(3);
		});

		long differing = PixelImage.compareRegion(contents, 0, 0, dusts, 0, 0, Math.min(contents.width(), dusts.width()), Math.min(contents.height(), dusts.height())).mismatches();
		notes.add("contents vs saved dusts: " + differing + " px differ");
		if (differing <= 0) {
			failures.add("the contents and saved-dust spreads look the same");
		}

		// "Save held dust" through the screen: the diamond dust in the offhand is saved on the server, nothing consumed.
		context.runOnClient(mc -> ((JournalScreen) mc.gui.screen()).goDusts());
		context.runOnClient(mc -> ((JournalScreen) mc.gui.screen()).pressSave());
		context.waitTicks(10);
		int serverSaved = world.getServer().computeOnServer(server -> Journal.data(server.getPlayerList().getPlayers().get(0)).size());
		int offhand = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getItemInHand(InteractionHand.OFF_HAND).getCount());
		notes.add("saved after the button: " + serverSaved);
		if (serverSaved != 6 || offhand != 1) {
			failures.add("Save held dust: server journal " + serverSaved + " (want 6), offhand count " + offhand + " (want 1)");
		}
		shot(context, dir, "journal_saved_dusts_after_save", s -> s.goDusts());

		// Real mouse input: click the first contents link, then the next-page arrow of an entry run.
		context.runOnClient(mc -> ((JournalScreen) mc.gui.screen()).goHome());
		context.waitTicks(3);
		click(context, 174 + 30, 36 + 6, InputConstants.MOUSE_BUTTON_LEFT);
		String afterLink = context.computeOnClient(mc -> ((JournalScreen) mc.gui.screen()).view());
		notes.add("after clicking the first contents link: " + afterLink);
		if (!afterLink.startsWith("CATEGORY")) {
			failures.add("clicking a contents link did not open its category: " + afterLink);
		}
		context.runOnClient(mc -> ((JournalScreen) mc.gui.screen()).goEntry("station", "write"));
		context.waitTicks(3);
		click(context, 290, 194, InputConstants.MOUSE_BUTTON_LEFT);
		String afterArrow = context.computeOnClient(mc -> ((JournalScreen) mc.gui.screen()).view());
		notes.add("after clicking the next arrow: " + afterArrow);
		if (!afterArrow.endsWith("/1")) {
			failures.add("clicking the next-page arrow did not turn the page: " + afterArrow);
		}
		notes.add("screenshots in " + dir);
	}

	/** Moves the real cursor to book units (bx, by) and clicks {@code button} (an InputConstants.MOUSE_BUTTON_* id; 26.3 LEFT=1). */
	private void click(ClientGameTestContext context, int bx, int by, int button) {
		double[] p = context.computeOnClient(mc -> {
			double[] s = ((JournalScreen) mc.gui.screen()).screenPos(bx, by);
			double g = mc.getWindow().getGuiScale();
			return new double[] {s[0] * g, s[1] * g};
		});
		context.getInput().setCursorPos(p[0], p[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(button);
		context.waitTicks(3);
	}

	private PixelImage shot(ClientGameTestContext context, Path dir, String name, java.util.function.Consumer<JournalScreen> navigate) {
		context.runOnClient(mc -> navigate.accept((JournalScreen) mc.gui.screen()));
		context.waitTicks(8);
		Path file = context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir));
		try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(in)) {
			int[] argb = new int[image.getWidth() * image.getHeight()];
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					argb[y * image.getWidth() + x] = image.getPixel(x, y);
				}
			}
			return new PixelImage(image.getWidth(), image.getHeight(), argb);
		} catch (IOException e) {
			throw new IllegalStateException("Cannot read screenshot " + file, e);
		}
	}
}
