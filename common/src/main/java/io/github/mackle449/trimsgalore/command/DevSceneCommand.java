package io.github.mackle449.trimsgalore.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.mortar.MortarBlockEntity;
import io.github.mackle449.trimsgalore.mortar.MortarRules;
import io.github.mackle449.trimsgalore.mortar.Mortars;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Dev only: {@code /trimsgalore dev_scene} builds the loader match scene at the executor's block (the origin), the same on
 * every loader: 9 armor stands in full diamond armor facing south (untrimmed, vanilla Silence/iron, then the gallery's 7
 * looks as dust trims), 8 item frames on the floor (a plain dust, then one dust per look), and the mortar, trimming
 * station and dust tuner. With the literal {@code shaders} it adds 3 more stands continuing the first row (x 18.5, 20.5,
 * 22.5): Glow, Voided gem and Voided armor-anchored, for shader pack shots. Noon, clear.
 *
 * <p>{@code dev_scene worn <page> [bare]} replaces the stands with one page of worn-trim cases ({@link #WORN_PAGES}); bare
 * leaves our trims off, so a pair of shots shows which pixels the trim covers. {@code dev_scene items} fills the inventory
 * with {@link #icons} and lays out frames, dropped items and three mortars. {@code dev_scene lit_items} puts the looks of
 * the {@code lit} page on the hotbar and in frames. Offsets below are from the origin;
 * {@code DevSceneCapture} poses its camera on them.
 */
public final class DevSceneCommand {
	/** Cleared area: x -2..23, y 0..5, z 0..7, on a stone floor at y -1. */
	private static final int MIN_X = -2, MAX_X = 23, HEIGHT = 6, MAX_Z = 7;
	/** Stand {@code i} at x 2i, this z. */
	public static final int STANDS_Z = 2;
	/** Frame {@code i} at x FRAMES_X + i, this z, on the floor. */
	public static final int FRAMES_X = 4, FRAMES_Z = 5;
	public static final BlockPos MORTAR = new BlockPos(13, 0, 5);
	public static final BlockPos STATION = new BlockPos(15, 0, 5);
	public static final BlockPos TUNER = new BlockPos(17, 0, 5);
	/** {@code items}' mortars: empty, full (the one to grind), and part ground with a dust and armor in it. */
	public static final BlockPos EMPTY_MORTAR = new BlockPos(17, 0, 3), FULL_MORTAR = new BlockPos(18, 0, 3),
		SUNK_MORTAR = new BlockPos(19, 0, 3);
	/** {@code items}' dropped items: one every block from this x, at {@link #STANDS_Z}. */
	public static final int DROPPED_X = 8;

	/** The {@code lit} page's Echoing wearer's entity id: its passive echoes follow the id, so shots need a fixed one. */
	public static final int ECHO_WEARER_ID = 1_000_001;

	private record Look(String style, ResourceKey<TrimMaterial> material) {
	}

	/** {@code GalleryClientGameTest}'s looks. */
	private static final List<Look> LOOKS = List.of(
		new Look("slime", TrimMaterials.EMERALD),
		new Look("pulsing", TrimMaterials.GOLD),
		new Look("twinkling", TrimMaterials.LAPIS),
		new Look("magmatic", TrimMaterials.REDSTONE),
		new Look("echoing", TrimMaterials.AMETHYST),
		new Look("gateway", TrimMaterials.DIAMOND),
		new Look("voided", TrimMaterials.DIAMOND));

	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final Item[] DIAMOND = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};

	/** The pages of {@code dev_scene worn}, each with its number of wearers, 2 blocks apart along x from 0. */
	public static final List<String> WORN_PAGES = List.of("styles", "gold", "redstone", "lapis", "amethyst", "extras", "drawn",
		"lit");

	public static int wornCount(String page) {
		return switch (page) {
			case "styles" -> 4;
			case "extras" -> 5;
			case "drawn" -> 2;
			case "lit" -> 10;
			default -> 6;
		};
	}

	private DevSceneCommand() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> node() {
		return Commands.literal("dev_scene").requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> build(c.getSource(), false))
			.then(Commands.literal("shaders").executes(c -> build(c.getSource(), true)))
			.then(Commands.literal("items").executes(c -> items(c.getSource())))
			.then(Commands.literal("lit_items").executes(c -> litItems(c.getSource())))
			.then(Commands.literal("worn").then(Commands.argument("page", StringArgumentType.word())
				.executes(c -> worn(c.getSource(), StringArgumentType.getString(c, "page"), false))
				.then(Commands.literal("bare").executes(c -> worn(c.getSource(), StringArgumentType.getString(c, "page"), true)))));
	}

	private static int build(CommandSourceStack source, boolean shaders) {
		ServerLevel level = source.getLevel();
		BlockPos origin = BlockPos.containing(source.getPosition());
		AABB area = new AABB(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X + 1, HEIGHT + 1, MAX_Z + 1));
		level.getEntitiesOfClass(Entity.class, area, e -> e instanceof ArmorStand || e instanceof ItemFrame).forEach(Entity::discard);
		for (BlockPos pos : BlockPos.betweenClosed(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X, HEIGHT - 1, MAX_Z))) {
			level.setBlock(pos, (pos.getY() < origin.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		Holder<TrimPattern> silence = level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SILENCE);
		for (int i = 0; i < 2 + LOOKS.size(); i++) {
			ArmorStand stand = new ArmorStand(level, origin.getX() + 2 * i + 0.5, origin.getY(), origin.getZ() + STANDS_Z + 0.5);
			stand.setNoGravity(true);
			for (int s = 0; s < SLOTS.length; s++) {
				ItemStack armor = new ItemStack(DIAMOND[s]);
				if (i == 1) {
					ArmorTrim.setTrim(level.registryAccess(), armor, new ArmorTrim(
						level.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.IRON), silence));
				} else if (i > 1) {
					Look look = LOOKS.get(i - 2);
					TrimsGaloreComponents.TRIM.set(armor, new TrimsGaloreTrim(silence,
						new PaletteSource.Blend(DustComposition.of(look.material())), Optional.of(style(level, look))));
					DustTrimRecipe.syncVanillaTrim(armor);
				}
				stand.setItemSlot(SLOTS[s], armor);
			}
			level.addFreshEntity(stand);
		}
		if (shaders) {
			addShaderStands(level, origin, silence);
		}
		for (int i = 0; i < 1 + LOOKS.size(); i++) {
			ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
			if (i > 0) {
				Look look = LOOKS.get(i - 1);
				TrimsGaloreComponents.DUST.set(dust, DustComposition.of(look.material()));
				TrimsGaloreComponents.STYLE.set(dust, new TrimStyleComponent(Optional.of(style(level, look)), false));
			}
			ItemFrame frame = new ItemFrame(level, origin.offset(FRAMES_X + i, 0, FRAMES_Z), Direction.UP);
			frame.setItem(dust, false);
			level.addFreshEntity(frame);
		}
		level.setBlock(origin.offset(MORTAR), Mortars.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(origin.offset(STATION), TrimmingStations.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(origin.offset(TUNER), DustTuners.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
		CommandSourceStack quiet = source.withSuppressedOutput();
		source.getServer().getCommands().performPrefixedCommand(quiet, "time set 6000");
		source.getServer().getCommands().performPrefixedCommand(quiet, "weather clear");
		// The station and tuner are knowledge-gated; the scene opens both.
		if (source.getPlayer() != null) {
			Knowledge.setLevel(source.getPlayer(), 100);
		}
		source.sendSuccess(() -> Component.literal("Built the dev scene"), false);
		return 1;
	}

	private static int items(CommandSourceStack source) {
		ServerLevel level = source.getLevel();
		ServerPlayer player = source.getPlayer();
		BlockPos origin = BlockPos.containing(source.getPosition());
		AABB area = new AABB(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X + 1, HEIGHT + 1, MAX_Z + 1));
		level.getEntitiesOfClass(Entity.class, area,
			e -> e instanceof ArmorStand || e instanceof Zombie || e instanceof ItemFrame || e instanceof ItemEntity).forEach(Entity::discard);
		for (BlockPos pos : BlockPos.betweenClosed(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X, HEIGHT - 1, MAX_Z))) {
			level.setBlock(pos, (pos.getY() < origin.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		Knowledge.setLevel(player, 100);
		List<ItemStack> icons = icons(level);
		player.getInventory().clearContent();
		for (int i = 0; i < icons.size(); i++) {
			// The first nine are the hotbar: they go last in the screen.
			player.getInventory().setItem(i, icons.get(i).copy());
		}
		player.setItemSlot(EquipmentSlot.OFFHAND, icons.get(29).copy());
		// Frames and dropped items: trimmed, drawn, enchanted, dusts, the mortar.
		int[] shown = {0, 9, 18, 31, 1, 29, 30, 34, 6};
		for (int i = 0; i < shown.length; i++) {
			ItemFrame frame = new ItemFrame(level, origin.offset(FRAMES_X + i, 0, FRAMES_Z), Direction.UP);
			frame.setItem(icons.get(shown[i]).copy(), false);
			level.addFreshEntity(frame);
			ItemEntity dropped = new ItemEntity(level, origin.getX() + DROPPED_X + i + 0.5, origin.getY() + 0.2,
				origin.getZ() + STANDS_Z + 0.5, icons.get(shown[i]).copy(), 0, 0, 0);
			dropped.setNoGravity(true);
			dropped.setNeverPickUp();
			dropped.setUnlimitedLifetime();
			// Every third one has the glowing outline.
			dropped.setGlowingTag(i % 3 == 0);
			level.addFreshEntity(dropped);
		}
		ArmorStand holder = new ArmorStand(level, origin.getX() + 6.5, origin.getY(), origin.getZ() + STANDS_Z + 0.5);
		holder.setNoGravity(true);
		holder.setGlowingTag(true);
		holder.setItemSlot(EquipmentSlot.HEAD, icons.get(9).copy());
		holder.setItemSlot(EquipmentSlot.MAINHAND, icons.get(10).copy());
		holder.moveTo(holder.getX(), holder.getY(), holder.getZ(), 0, 0);
		level.addFreshEntity(holder);
		mortar(level, origin.offset(EMPTY_MORTAR), player, List.of(), 0);
		mortar(level, origin.offset(FULL_MORTAR), player, java.util.stream.Stream.of(Items.REDSTONE, Items.GOLD_INGOT, Items.EMERALD,
			Items.LAPIS_LAZULI, Items.AMETHYST_SHARD, Items.DIAMOND, Items.GLOW_INK_SAC, Items.IRON_INGOT).map(ItemStack::new).toList(), 0);
		mortar(level, origin.offset(SUNK_MORTAR), player, List.of(icons.get(0), icons.get(29), icons.get(9), new ItemStack(Items.REDSTONE)), 5);
		source.sendSuccess(() -> Component.literal("Built the items scene"), false);
		return 1;
	}

	private static void mortar(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> contents, int progress) {
		level.setBlock(pos, Mortars.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
		MortarBlockEntity mortar = (MortarBlockEntity) level.getBlockEntity(pos);
		contents.forEach(stack -> mortar.insert(stack.copy(), player));
		if (progress > 0) {
			CompoundTag tag = mortar.saveWithoutMetadata();
			tag.putInt("progress", progress);
			mortar.load(tag);
			level.sendBlockUpdated(pos, mortar.getBlockState(), mortar.getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	/**
	 * The item icon cases, in inventory slot order: nine for the hotbar (drawn, the styles not ported to every version,
	 * untrimmed, the mortar, a vanilla trim, an item model with its own overrides), then plain, enchanted and dust rows.
	 */
	private static List<ItemStack> icons(ServerLevel level) {
		Holder<TrimPattern> silence = level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SILENCE);
		TrimsGaloreTrim drawn = new TrimsGaloreTrim(new PatternSource.Design(drawnDesign()),
			new PaletteSource.Colors(TrimPalette.of(0xFFFFE0FF, 0xFFFF80E0, 0xFFE040C0, 0xFFB020A0, 0xFF801880,
				0xFF601060, 0xFF400840, 0xFF200420)), Optional.empty(), false);
		List<ItemStack> icons = new ArrayList<>();
		// Hotbar, 0 to 8.
		icons.add(trimmed(Items.DIAMOND_CHESTPLATE, drawn));
		icons.add(trimmed(Items.IRON_BOOTS, drawn));
		for (String id : List.of("twinkling", "echoing", "voided")) {
			icons.add(trimmed(Items.DIAMOND_CHESTPLATE, new TrimsGaloreTrim(silence,
				new PaletteSource.Blend(DustComposition.of(TrimMaterials.DIAMOND)), Optional.of(style(level, id)))));
		}
		icons.add(new ItemStack(Items.DIAMOND_CHESTPLATE));
		icons.add(new ItemStack(Mortars.BLOCK.get()));
		ItemStack vanilla = new ItemStack(Items.IRON_CHESTPLATE);
		ArmorTrim.setTrim(level.registryAccess(), vanilla, new ArmorTrim(
			level.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.GOLD), silence));
		icons.add(vanilla);
		// Needs the shots' resource pack, which gives custom model data 1 its own model; else a plain iron helmet.
		ItemStack override = trimmed(Items.IRON_HELMET, plain(silence, TrimMaterials.GOLD));
		override.getOrCreateTag().putInt("CustomModelData", 1);
		icons.add(override);
		// Plain trims, 9 to 17.
		for (Item item : DIAMOND) {
			icons.add(trimmed(item, plain(silence, TrimMaterials.GOLD)));
		}
		icons.add(trimmed(Items.IRON_CHESTPLATE, plain(silence, TrimMaterials.LAPIS)));
		ItemStack leather = trimmed(Items.LEATHER_CHESTPLATE, plain(silence, TrimMaterials.REDSTONE));
		((DyeableLeatherItem) leather.getItem()).setColor(leather, 0x3C44AA);
		icons.add(leather);
		icons.add(trimmed(Items.NETHERITE_CHESTPLATE, plain(silence, TrimMaterials.AMETHYST)));
		icons.add(trimmed(Items.GOLDEN_CHESTPLATE, plain(silence, TrimMaterials.GOLD)));
		icons.add(trimmed(Items.TURTLE_HELMET, plain(silence, TrimMaterials.AMETHYST)));
		// Enchanted, then the animated styles, 18 to 26.
		for (Item item : DIAMOND) {
			ItemStack enchanted = trimmed(item, plain(silence, TrimMaterials.GOLD));
			enchanted.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 1);
			icons.add(enchanted);
		}
		ItemStack enchantedDrawn = trimmed(Items.IRON_CHESTPLATE, drawn);
		enchantedDrawn.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 1);
		icons.add(enchantedDrawn);
		for (Look look : LOOKS.stream().filter(l -> List.of("pulsing", "magmatic", "slime", "gateway").contains(l.style())).toList()) {
			icons.add(trimmed(Items.DIAMOND_CHESTPLATE, new TrimsGaloreTrim(silence,
				new PaletteSource.Blend(DustComposition.of(look.material())), Optional.of(style(level, look)))));
		}
		// Dusts, 27 to 35: the seven gem recipes, a mixed one, a plain one.
		for (Look look : LOOKS) {
			icons.add(new MortarRules.Product(1, null, Optional.of(style(level, look)), false).toStack());
		}
		icons.add(new MortarRules.Product(1, DustComposition.blend(List.of(DustComposition.of(TrimMaterials.GOLD),
			DustComposition.of(TrimMaterials.DIAMOND))), Optional.empty(), false).toStack());
		icons.add(new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get()));
		return icons;
	}

	private static ItemStack trimmed(Item item, TrimsGaloreTrim trim) {
		ItemStack stack = new ItemStack(item);
		TrimsGaloreComponents.TRIM.set(stack, trim);
		return stack;
	}

	private static int worn(CommandSourceStack source, String page, boolean bare) {
		ServerLevel level = source.getLevel();
		BlockPos origin = BlockPos.containing(source.getPosition());
		AABB area = new AABB(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X + 1, HEIGHT + 1, MAX_Z + 1));
		level.getEntitiesOfClass(Entity.class, area, e -> e instanceof ArmorStand || e instanceof Zombie).forEach(Entity::discard);
		for (BlockPos pos : BlockPos.betweenClosed(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X, HEIGHT - 1, MAX_Z))) {
			level.setBlock(pos, (pos.getY() < origin.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		List<Map<EquipmentSlot, ItemStack>> outfits = outfits(level, page, bare);
		for (int i = 0; i < outfits.size(); i++) {
			double x = origin.getX() + 2 * i + 0.5, z = origin.getZ() + STANDS_Z + 0.5;
			boolean zombie = page.equals("extras") && i == outfits.size() - 1;
			LivingEntity wearer = zombie ? new Zombie(level) : new ArmorStand(level, x, origin.getY(), z);
			if (wearer instanceof Zombie still) {
				still.setNoAi(true);
				still.setSilent(true);
			} else {
				wearer.setNoGravity(true);
			}
			if (page.equals("lit") && i == 1) {
				wearer.setId(ECHO_WEARER_ID);
			}
			// A new living entity faces a random few degrees off south: every run must show the same pose.
			wearer.moveTo(x, origin.getY(), z, 0, 0);
			wearer.setYBodyRot(0);
			wearer.setYHeadRot(0);
			outfits.get(i).forEach(wearer::setItemSlot);
			level.addFreshEntity(wearer);
		}
		source.sendSuccess(() -> Component.literal("Built the worn page " + page), false);
		return 1;
	}

	private static List<Map<EquipmentSlot, ItemStack>> outfits(ServerLevel level, String page, boolean bare) {
		Holder<TrimPattern> silence = level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SILENCE);
		List<Map<EquipmentSlot, ItemStack>> outfits = new ArrayList<>();
		Item[] leather = {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
		Item[] iron = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
		switch (page) {
			case "styles" -> {
				for (Look look : List.of(new Look("pulsing", TrimMaterials.GOLD), new Look("magmatic", TrimMaterials.REDSTONE),
					new Look("slime", TrimMaterials.EMERALD), new Look("gateway", TrimMaterials.DIAMOND))) {
					outfits.add(outfit(DIAMOND, bare ? null : new TrimsGaloreTrim(silence,
						new PaletteSource.Blend(DustComposition.of(look.material())), Optional.of(style(level, look)))));
				}
			}
			case "extras" -> {
				Map<EquipmentSlot, ItemStack> leggings = outfit(DIAMOND, bare ? null : plain(silence, TrimMaterials.GOLD));
				leggings.keySet().retainAll(List.of(EquipmentSlot.LEGS));
				outfits.add(leggings);
				Map<EquipmentSlot, ItemStack> dyed = outfit(leather, bare ? null : plain(silence, TrimMaterials.REDSTONE));
				dyed.values().forEach(armor -> ((DyeableLeatherItem) armor.getItem()).setColor(armor, 0x3C44AA));
				outfits.add(dyed);
				Map<EquipmentSlot, ItemStack> enchanted = outfit(DIAMOND, bare ? null : plain(silence, TrimMaterials.GOLD));
				enchanted.values().forEach(armor -> armor.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 1));
				outfits.add(enchanted);
				ItemStack turtle = new ItemStack(Items.TURTLE_HELMET);
				if (!bare) {
					TrimsGaloreComponents.TRIM.set(turtle, plain(silence, TrimMaterials.AMETHYST));
				}
				outfits.add(new EnumMap<>(Map.of(EquipmentSlot.HEAD, turtle)));
				outfits.add(outfit(iron, bare ? null : plain(silence, TrimMaterials.LAPIS)));
			}
			case "drawn" -> {
				TrimsGaloreTrim drawn = new TrimsGaloreTrim(new PatternSource.Design(drawnDesign()),
					new PaletteSource.Colors(TrimPalette.of(0xFFFFE0FF, 0xFFFF80E0, 0xFFE040C0, 0xFFB020A0, 0xFF801880,
						0xFF601060, 0xFF400840, 0xFF200420)), Optional.empty(), false);
				outfits.add(outfit(DIAMOND, bare ? null : drawn));
				outfits.add(outfit(iron, bare ? null : drawn));
			}
			case "lit" -> {
				for (TrimsGaloreTrim trim : lit(level, silence)) {
					outfits.add(outfit(DIAMOND, bare ? null : trim));
				}
			}
			default -> {
				ResourceKey<TrimMaterial> material = Map.of("gold", TrimMaterials.GOLD, "redstone", TrimMaterials.REDSTONE,
					"lapis", TrimMaterials.LAPIS, "amethyst", TrimMaterials.AMETHYST).get(page);
				Item[] chainmail = {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS};
				Item[] golden = {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS};
				Item[] netherite = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
				for (Item[] armor : List.of(leather, chainmail, iron, golden, DIAMOND, netherite)) {
					outfits.add(outfit(armor, bare ? null : plain(silence, material)));
				}
			}
		}
		return outfits;
	}

	/**
	 * Twinkling, Echoing, two glowing plain trims, then Magmatic and Gateway: with the first four, every look that takes
	 * the shader-pack glow pass. Then Voided: as the style is, and with another background, star blend and star scale.
	 */
	private static List<TrimsGaloreTrim> lit(ServerLevel level, Holder<TrimPattern> pattern) {
		List<TrimsGaloreTrim> trims = new ArrayList<>();
		trims.add(styled(level, pattern, new Look("twinkling", TrimMaterials.LAPIS)));
		trims.add(styled(level, pattern, new Look("echoing", TrimMaterials.AMETHYST)));
		for (ResourceKey<TrimMaterial> material : List.of(TrimMaterials.GOLD, TrimMaterials.REDSTONE)) {
			trims.add(new TrimsGaloreTrim(new PatternSource.Vanilla(pattern),
				new PaletteSource.Blend(DustComposition.of(material)), Optional.empty(), true));
		}
		trims.add(styled(level, pattern, new Look("magmatic", TrimMaterials.REDSTONE)));
		trims.add(styled(level, pattern, new Look("gateway", TrimMaterials.DIAMOND)));
		trims.add(styled(level, pattern, new Look("voided", TrimMaterials.DIAMOND)));
		trims.add(voided(level, pattern, "background", new StyleParams.Value.Text("end_sky")));
		trims.add(voided(level, pattern, "star_blend", new StyleParams.Value.Text("mix")));
		trims.add(voided(level, pattern, "star_scale", new StyleParams.Value.Num(3)));
		return trims;
	}

	private static TrimsGaloreTrim voided(ServerLevel level, Holder<TrimPattern> pattern, String param, StyleParams.Value value) {
		return new TrimsGaloreTrim(new PatternSource.Vanilla(pattern), new PaletteSource.Blend(DustComposition.of(TrimMaterials.DIAMOND)),
			Optional.of(style(level, "voided")), false, Optional.of(new StyleParams(new TreeMap<>(Map.of(param, value)))));
	}

	private static TrimsGaloreTrim styled(ServerLevel level, Holder<TrimPattern> pattern, Look look) {
		return new TrimsGaloreTrim(pattern, new PaletteSource.Blend(DustComposition.of(look.material())), Optional.of(style(level, look)));
	}

	/**
	 * The {@code lit} page's first four looks on armor, three dusts, then Voided armor and dust: on the hotbar and in frames.
	 * The Voided variants go in the inventory; the Voided pieces are also worn (the inventory preview), dropped, and the
	 * dust held in the off hand.
	 */
	private static int litItems(CommandSourceStack source) {
		ServerLevel level = source.getLevel();
		ServerPlayer player = source.getPlayer();
		BlockPos origin = BlockPos.containing(source.getPosition());
		AABB area = new AABB(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X + 1, HEIGHT + 1, MAX_Z + 1));
		level.getEntitiesOfClass(Entity.class, area,
			e -> e instanceof ArmorStand || e instanceof ItemFrame || e instanceof ItemEntity).forEach(Entity::discard);
		Holder<TrimPattern> silence = level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SILENCE);
		List<ItemStack> items = new ArrayList<>();
		List<TrimsGaloreTrim> lit = lit(level, silence);
		lit.subList(0, 4).forEach(trim -> items.add(trimmed(Items.DIAMOND_CHESTPLATE, trim)));
		for (String id : List.of("twinkling", "echoing", "")) {
			ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
			TrimsGaloreComponents.DUST.set(dust, DustComposition.of(TrimMaterials.GOLD));
			TrimsGaloreComponents.STYLE.set(dust, id.isEmpty() ? new TrimStyleComponent(Optional.empty(), true)
				: new TrimStyleComponent(Optional.of(style(level, id)), false));
			items.add(dust);
		}
		ItemStack voidedArmor = trimmed(Items.DIAMOND_CHESTPLATE, lit.get(6));
		ItemStack voidedDust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		TrimsGaloreComponents.DUST.set(voidedDust, DustComposition.of(TrimMaterials.DIAMOND));
		TrimsGaloreComponents.STYLE.set(voidedDust, new TrimStyleComponent(Optional.of(style(level, "voided")), false));
		items.add(voidedArmor);
		items.add(voidedDust);
		player.getInventory().clearContent();
		for (int i = 0; i < items.size(); i++) {
			player.getInventory().setItem(i, items.get(i).copy());
			ItemFrame frame = new ItemFrame(level, origin.offset(FRAMES_X + i, 0, FRAMES_Z), Direction.UP);
			frame.setItem(items.get(i).copy(), false);
			level.addFreshEntity(frame);
		}
		for (int i = 7; i < lit.size(); i++) {
			player.getInventory().setItem(2 + i, trimmed(Items.DIAMOND_CHESTPLATE, lit.get(i)));
		}
		player.setItemSlot(EquipmentSlot.OFFHAND, voidedDust.copy());
		player.setItemSlot(EquipmentSlot.CHEST, voidedArmor.copy());
		player.setItemSlot(EquipmentSlot.HEAD, trimmed(Items.DIAMOND_HELMET, lit.get(6)));
		List<ItemStack> dropped = List.of(voidedArmor, voidedDust);
		for (int i = 0; i < dropped.size(); i++) {
			ItemEntity item = new ItemEntity(level, origin.getX() + DROPPED_X + i + 0.5, origin.getY() + 0.2,
				origin.getZ() + STANDS_Z + 0.5, dropped.get(i).copy(), 0, 0, 0);
			item.setNoGravity(true);
			item.setNeverPickUp();
			item.setUnlimitedLifetime();
			level.addFreshEntity(item);
		}
		source.sendSuccess(() -> Component.literal("Built the lit items scene"), false);
		return 1;
	}

	/** The four pieces of {@code armor}, each with {@code trim} (null = none). */
	private static Map<EquipmentSlot, ItemStack> outfit(Item[] armor, TrimsGaloreTrim trim) {
		Map<EquipmentSlot, ItemStack> outfit = new EnumMap<>(EquipmentSlot.class);
		for (int s = 0; s < SLOTS.length; s++) {
			ItemStack stack = new ItemStack(armor[s]);
			if (trim != null) {
				TrimsGaloreComponents.TRIM.set(stack, trim);
			}
			outfit.put(SLOTS[s], stack);
		}
		return outfit;
	}

	private static TrimsGaloreTrim plain(Holder<TrimPattern> pattern, ResourceKey<TrimMaterial> material) {
		return new TrimsGaloreTrim(pattern, new PaletteSource.Blend(DustComposition.of(material)), Optional.empty());
	}

	/** A cross on the chest, a band on the helmet and stripes on boots and leggings (armor texture cells). */
	private static TrimDesign drawnDesign() {
		Cells body = Cells.empty();
		Cells legs = Cells.empty();
		for (int i = 0; i < 8; i++) {
			body = body.with(20 + i, 21 + i, Cells.DRAWN).with(27 - i, 21 + i, Cells.DRAWN).with(8 + i, 11, Cells.DRAWN);
		}
		for (int y = 20; y < 32; y++) {
			body = body.with(5, y, Cells.DRAWN);
			legs = legs.with(6, y, Cells.DRAWN);
		}
		return new TrimDesign(Optional.of("scene"), body, legs);
	}

	private static Holder<TrimStyle> style(ServerLevel level, Look look) {
		return style(level, look.style());
	}

	private static Holder<TrimStyle> style(ServerLevel level, String id) {
		return level.registryAccess().lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id(id)));
	}

	/** {@code ShaderGlowClientGameTest}'s glow, voided_gem and voided_armor_anchor looks, on diamond armor. */
	private static void addShaderStands(ServerLevel level, BlockPos origin, Holder<TrimPattern> silence) {
		PaletteSource gold = new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD));
		StyleParams anchor = new StyleParams(new TreeMap<>(Map.of("anchor", new StyleParams.Value.Text("armor"))));
		Holder<TrimStyle> voided = style(level, "voided");
		TrimStyle.GemDust gem = voided.value().gemDust().orElseThrow();
		TrimsGaloreTrim[] trims = {
			new TrimsGaloreTrim(new PatternSource.Vanilla(silence), gold, Optional.empty(), true, Optional.empty()),
			new TrimsGaloreTrim(new PatternSource.Vanilla(silence), new PaletteSource.Colors(gem.palette()), Optional.of(voided), false, gem.params()),
			new TrimsGaloreTrim(new PatternSource.Vanilla(silence), gold, Optional.of(voided), false, Optional.of(anchor))};
		for (int i = 0; i < trims.length; i++) {
			ArmorStand stand = new ArmorStand(level, origin.getX() + 18.5 + 2 * i, origin.getY(), origin.getZ() + STANDS_Z + 0.5);
			stand.setNoGravity(true);
			for (int s = 0; s < SLOTS.length; s++) {
				ItemStack armor = new ItemStack(DIAMOND[s]);
				TrimsGaloreComponents.TRIM.set(armor, trims[i]);
				DustTrimRecipe.syncVanillaTrim(armor);
				stand.setItemSlot(SLOTS[s], armor);
			}
			level.addFreshEntity(stand);
		}
	}
}
