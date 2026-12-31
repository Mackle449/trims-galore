package io.github.mackle449.trimsgalore.journal;

import io.github.mackle449.trimsgalore.trim.PaletteIds;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.platform.PlayerData;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;

/**
 * The player's saved dusts (user, 2026-11-18: at most {@link JournalData#MAX_ENTRIES}). Same persistence as
 * {@link io.github.mackle449.trimsgalore.knowledge.Knowledge}: a player attachment, kept on death, synced to the owner.
 * The journal item only opens a view of it, so a lost journal costs nothing.
 *
 * <p>The client packets act on the sender only. Saving reads the offhand and consumes nothing: a written trim
 * template saves its design (own list, {@link JournalData#MAX_DESIGNS}), a dust or trimmed armor its dust look; it
 * refuses anything else, a full list and an exact duplicate. Designs have their own rename and delete packets.
 */
public final class Journal {
	public static final PlayerData<JournalData> DATA = Services.PLAYER_DATA.create(TrimsGalore.id("journal"),
		JournalData.CODEC, JournalData.STREAM_CODEC, JournalData.EMPTY);

	public enum Result {
		SAVED("saved"),
		/** A pasted dust that doesn't fit this game (a tampered client). */
		INVALID("invalid"),
		/** The offhand holds neither a dust nor a trimmed armor piece. */
		NOTHING_HELD("nothing"),
		FULL("full"),
		DUPLICATE("duplicate");

		private final String key;

		Result(String key) {
			this.key = key;
		}
	}

	/** Ticks between two accepted packets of one kind from one player (spam guard, as the tuner's). */
	public static final int COOLDOWN_TICKS = 10;

	/** The guarded packets, each with its own cooldown: a save right after a paste still counts. */
	private enum Kind {
		PASTE, SAVE, RENAME
	}

	private static final Map<Kind, Map<UUID, Long>> LAST = Map.of(Kind.PASTE, new ConcurrentHashMap<>(),
		Kind.SAVE, new ConcurrentHashMap<>(), Kind.RENAME, new ConcurrentHashMap<>());

	private Journal() {
	}

	/** Forces the attachment's registration and registers the packets. */
	public static void register() {
		Services.NETWORK.registerServerbound(SaveHeldDustPayload.TYPE, SaveHeldDustPayload.STREAM_CODEC,
			(payload, player) -> saveHeldPacket(player));
		Services.NETWORK.registerServerbound(SaveSharedDustPayload.TYPE, SaveSharedDustPayload.STREAM_CODEC,
			(payload, player) -> paste(player, payload.entry()));
		Services.NETWORK.registerServerbound(SaveSharedDesignPayload.TYPE, SaveSharedDesignPayload.STREAM_CODEC,
			(payload, player) -> pasteDesign(player, payload.design()));
		Services.SERVER_EVENTS.onPlayerLeave(player -> LAST.values().forEach(last -> last.remove(player.getUUID())));
		Services.NETWORK.registerServerbound(RenameJournalEntryPayload.TYPE, RenameJournalEntryPayload.STREAM_CODEC,
			(payload, player) -> renamePacket(player, payload.index(), payload.name()));
		Services.NETWORK.registerServerbound(DeleteJournalEntryPayload.TYPE, DeleteJournalEntryPayload.STREAM_CODEC,
			(payload, player) -> delete(player, payload.index()));
		Services.NETWORK.registerServerbound(RenameJournalDesignPayload.TYPE, RenameJournalDesignPayload.STREAM_CODEC,
			(payload, player) -> renameDesignPacket(player, payload.index(), payload.name()));
		Services.NETWORK.registerServerbound(DeleteJournalDesignPayload.TYPE, DeleteJournalDesignPayload.STREAM_CODEC,
			(payload, player) -> deleteDesign(player, payload.index()));
	}

	public static JournalData data(Player player) {
		return DATA.get(player);
	}

	/** Saves the look of the dust or trimmed armor in the player's offhand; tells the player (action bar) what happened. */
	public static Result saveHeld(ServerPlayer player) {
		Optional<TrimDesign> design = readDesign(player.getItemInHand(InteractionHand.OFF_HAND));
		if (design.isPresent()) {
			return saveDesign(player, design.get());
		}
		JournalData data = data(player);
		Optional<JournalEntry> read = read(player.registryAccess(), player.getItemInHand(InteractionHand.OFF_HAND), "Dust " + (data.size() + 1));
		Result result;
		if (read.isEmpty()) {
			result = Result.NOTHING_HELD;
		} else if (data.isFull()) {
			result = Result.FULL;
		} else if (data.hasLook(read.get())) {
			result = Result.DUPLICATE;
		} else {
			DATA.set(player, data.with(read.get()));
			io.github.mackle449.trimsgalore.advancement.TrimsGaloreTriggers.JOURNAL_SAVE.get().trigger(player, "dust");
			result = Result.SAVED;
		}
		player.displayClientMessage(message(result, read.orElse(null), data), true);
		return result;
	}

	/** Packet entry for a pasted dust: the cooldown, then {@link #saveShared}. */
	public static void paste(ServerPlayer player, JournalEntry entry) {
		if (accept(Kind.PASTE, player)) {
			saveShared(player, entry);
		}
	}

	/** Packet entry for a pasted design: the cooldown, then {@link #saveSharedDesign}. */
	public static void pasteDesign(ServerPlayer player, TrimDesign design) {
		if (accept(Kind.PASTE, player)) {
			saveSharedDesign(player, design);
		}
	}

	/** Adds a design from a share code (the codec has validated it). Consumes nothing: a code is a drawing, never an item. */
	public static Result saveSharedDesign(ServerPlayer player, TrimDesign design) {
		return saveDesign(player, design);
	}

	/** Packet entry for "Save held dust": the cooldown, then {@link #saveHeld}. */
	public static void saveHeldPacket(ServerPlayer player) {
		if (accept(Kind.SAVE, player)) {
			saveHeld(player);
		}
	}

	/** Packet entry for a dust's new name: the cooldown, then {@link #rename}. */
	public static void renamePacket(ServerPlayer player, int index, String name) {
		if (accept(Kind.RENAME, player)) {
			rename(player, index, name);
		}
	}

	/** Packet entry for a design's new name: the cooldown it shares with {@link #renamePacket}. */
	public static void renameDesignPacket(ServerPlayer player, int index, String name) {
		if (accept(Kind.RENAME, player)) {
			renameDesign(player, index, name);
		}
	}

	private static boolean accept(Kind kind, ServerPlayer player) {
		long now = player.level().getGameTime();
		Long last = LAST.get(kind).get(player.getUUID());
		if (last != null && now - last >= 0 && now - last < COOLDOWN_TICKS) {
			return false;
		}
		LAST.get(kind).put(player.getUUID(), now);
		return true;
	}

	/**
	 * Adds a dust from a share code. The client already adapted it to this game, so anything {@link #adapt} would still
	 * change (an unknown id, an unclamped param) is refused. Consumes nothing: a code is a recipe, never an item.
	 */
	public static Result saveShared(ServerPlayer player, JournalEntry entry) {
		JournalData data = data(player);
		Result result;
		if (!JournalEntry.check(entry).isSuccess() || !adapt(player.registryAccess(),
				new ShareCode.Read.Ok(entry, TrimPalette.of(new int[TrimPalette.SIZE]))).entry().equals(entry)) {
			result = Result.INVALID;
		} else if (data.isFull()) {
			result = Result.FULL;
		} else if (data.hasLook(entry)) {
			result = Result.DUPLICATE;
		} else {
			DATA.set(player, data.with(entry));
			io.github.mackle449.trimsgalore.advancement.TrimsGaloreTriggers.JOURNAL_SAVE.get().trigger(player, "dust");
			result = Result.SAVED;
		}
		player.displayClientMessage(message(result, entry, data), true);
		return result;
	}

	private static Component message(Result result, JournalEntry entry, JournalData before) {
		return result == Result.SAVED
			? Component.translatable("trimsgalore.journal.saved", entry.name(), before.size() + 1, JournalData.MAX_ENTRIES)
			: Component.translatable("trimsgalore.journal." + result.key, JournalData.MAX_ENTRIES);
	}

	/** {@link ShareCode#adapt} with this game's materials, styles and items (server, or the client's synced registries). */
	public static ShareCode.Adapted adapt(RegistryAccess registries, ShareCode.Read.Ok read) {
		var materials = registries.lookupOrThrow(Registries.TRIM_MATERIAL);
		var styles = registries.lookupOrThrow(TrimStyle.KEY);
		return ShareCode.adapt(read,
			id -> !id.equals(DustTrimRecipe.STAND_IN.location()) && materials.get(ResourceKey.create(Registries.TRIM_MATERIAL, id)).isPresent(),
			id -> styles.get(ResourceKey.create(TrimStyle.KEY, id)).map(h -> h.value().params()),
			BuiltInRegistries.ITEM::containsKey);
	}

	/** The design a written trim template carries (valid by construction: the component's codecs validate it), if any. */
	public static Optional<TrimDesign> readDesign(ItemStack stack) {
		return stack.is(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get()) ? Optional.ofNullable(stack.get(TrimsGaloreComponents.DESIGN.get())) : Optional.empty();
	}

	/** Saves {@code design} (named by itself, else "Design N"); refuses a full list and an exact duplicate drawing. Consumes nothing. */
	private static Result saveDesign(ServerPlayer player, TrimDesign design) {
		JournalData data = data(player);
		TrimDesign named = JournalData.named(design, data.designs().size() + 1);
		Result result;
		if (data.designsFull()) {
			result = Result.FULL;
		} else if (data.hasDesign(named)) {
			result = Result.DUPLICATE;
		} else {
			DATA.set(player, data.withDesign(named));
			io.github.mackle449.trimsgalore.advancement.TrimsGaloreTriggers.JOURNAL_SAVE.get().trigger(player, "design");
			result = Result.SAVED;
		}
		Component message = result == Result.SAVED
			? Component.translatable("trimsgalore.journal.design_saved", named.name().orElse(""), data.designs().size() + 1, JournalData.MAX_DESIGNS)
			: Component.translatable("trimsgalore.journal.design_" + result.key, JournalData.MAX_DESIGNS);
		player.displayClientMessage(message, true);
		return result;
	}

	/** Renames saved design {@code index} to the cleaned {@code name}; false (nothing changes) for a bad index or an empty name. */
	public static boolean renameDesign(ServerPlayer player, int index, String name) {
		JournalData data = data(player);
		Optional<String> clean = TrimDesign.cleanName(name);
		if (!data.validDesignIndex(index) || clean.isEmpty()) {
			return false;
		}
		DATA.set(player, data.designRenamed(index, clean.get()));
		return true;
	}

	/** Deletes saved design {@code index}; false for a bad index. */
	public static boolean deleteDesign(ServerPlayer player, int index) {
		JournalData data = data(player);
		if (!data.validDesignIndex(index)) {
			return false;
		}
		DATA.set(player, data.withoutDesign(index));
		return true;
	}

	/** Renames entry {@code index} to the cleaned {@code name}; false (nothing changes) for a bad index or an empty name. */
	public static boolean rename(ServerPlayer player, int index, String name) {
		JournalData data = data(player);
		Optional<String> clean = TrimDesign.cleanName(name);
		if (!data.validIndex(index) || clean.isEmpty()) {
			return false;
		}
		DATA.set(player, data.renamed(index, clean.get()));
		return true;
	}

	/** Deletes entry {@code index}; false for a bad index. */
	public static boolean delete(ServerPlayer player, int index) {
		JournalData data = data(player);
		if (!data.validIndex(index)) {
			return false;
		}
		DATA.set(player, data.without(index));
		return true;
	}

	/**
	 * The dust look {@code stack} stands for, named {@code name} (also used by the client to preview a save): a dust (its composition or tuned colors), or armor with a trim (ours, or vanilla's whose material becomes a single-material blend). Empty for
	 * anything else. A dust's mortar parts are not stored on it, so they are never known here.
	 */
	public static Optional<JournalEntry> read(RegistryAccess registries, ItemStack stack, String name) {
		if (stack.is(TrimsGaloreItems.TRIMMING_DUST.get())) {
			return fromDust(stack, name);
		}
		TrimsGaloreTrim trim = stack.get(TrimsGaloreComponents.TRIM.get());
		if (trim != null) {
			Optional<PaletteSource> palette = switch (trim.palette()) {
				case PaletteSource.Ref ref -> material(registries, ref.paletteId()).map(key -> new PaletteSource.Blend(DustComposition.of(key)));
				default -> Optional.of(trim.palette());
			};
			return palette.map(p -> make(name, p, trim.style().flatMap(Journal::styleId), trim.glow()).withParams(trim.styleParams()));
		}
		ArmorTrim vanilla = stack.get(DataComponents.TRIM);
		if (vanilla != null) {
			return vanilla.material().unwrapKey().map(key -> make(name, new PaletteSource.Blend(DustComposition.of(key)), Optional.empty(), false));
		}
		return Optional.empty();
	}

	private static Optional<JournalEntry> fromDust(ItemStack stack, String name) {
		TrimStyleComponent style = stack.get(TrimsGaloreComponents.STYLE.get());
		Optional<ResourceLocation> styleId = style == null ? Optional.empty() : style.style().flatMap(Journal::styleId);
		boolean glow = style != null && style.glow();
		DustComposition composition = stack.get(TrimsGaloreComponents.DUST.get());
		if (composition != null) {
			return Optional.of(make(name, new PaletteSource.Blend(composition), styleId, glow));
		}
		io.github.mackle449.trimsgalore.trim.TunedDust tuned = stack.get(TrimsGaloreComponents.TUNED.get());
		if (tuned == null || tuned.palette().isEmpty()) {
			return Optional.empty(); // glow-only dust, or nothing to draw
		}
		JournalEntry entry = make(name, new PaletteSource.Colors(tuned.palette().get()), styleId, glow);
		return Optional.of(styleId.isPresent() ? entry.withParams(tuned.params()) : entry);
	}

	private static JournalEntry make(String name, PaletteSource palette, Optional<ResourceLocation> style, boolean glow) {
		return new JournalEntry(name, palette, style, glow, List.of(), Optional.empty());
	}

	private static Optional<ResourceLocation> styleId(Holder<TrimStyle> style) {
		return style.unwrapKey().map(ResourceKey::location);
	}

	/** The material whose palette id is {@code paletteId} (a vanilla-style trim names its palette, not its material). */
	private static Optional<ResourceKey<TrimMaterial>> material(RegistryAccess registries, ResourceLocation paletteId) {
		return registries.lookupOrThrow(Registries.TRIM_MATERIAL).listElements()
			.filter(h -> PaletteIds.of(h).equals(paletteId))
			.findFirst().flatMap(h -> h.unwrapKey());
	}
}
