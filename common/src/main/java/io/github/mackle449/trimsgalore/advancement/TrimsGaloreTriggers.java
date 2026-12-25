package io.github.mackle449.trimsgalore.advancement;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;

/**
 * The mod's own advancement criterion triggers (data-driven: advancement JSON names them by id, no mixins). Each fires
 * from the server code path of the action it names; {@code trigger} only evaluates the advancements a player still
 * lacks, so firing is cheap.
 * <ul>
 * <li>{@code trimsgalore:grind_dust}: a mortar grind gave dust; conditions {@code styles} (any of; empty = any),
 * {@code glow}, {@code gem} (the gem recipe made it; the dust itself doesn't say).</li>
 * <li>{@code trimsgalore:journal_save}: a dust or design was saved in the journal; condition
 * {@code kind} ({@code dust} | {@code design}).</li>
 * <li>{@code trimsgalore:write_design}: a design was written at the Trimming Station.</li>
 * <li>{@code trimsgalore:grind_trim}: a trimmed piece was ground at a grindstone for shards.</li>
 * <li>{@code trimsgalore:tune_dust}: the Dust Tuner made ({@code craft}) or retuned ({@code modify}) dust.</li>
 * <li>{@code trimsgalore:knowledge_count}: the knowledge count changed or was scanned; condition {@code min}.</li>
 * </ul>
 */
public final class TrimsGaloreTriggers {
	public static final Supplier<GrindDust> GRIND_DUST = register(new GrindDust(TrimsGalore.id("grind_dust")));
	public static final Supplier<JournalSave> JOURNAL_SAVE = register(new JournalSave(TrimsGalore.id("journal_save")));
	public static final Supplier<Action> WRITE_DESIGN = register(new Action(TrimsGalore.id("write_design")));
	public static final Supplier<Action> GRIND_TRIM = register(new Action(TrimsGalore.id("grind_trim")));
	public static final Supplier<TuneDust> TUNE_DUST = register(new TuneDust(TrimsGalore.id("tune_dust")));
	public static final Supplier<KnowledgeCount> KNOWLEDGE_COUNT = register(new KnowledgeCount(TrimsGalore.id("knowledge_count")));

	private TrimsGaloreTriggers() {
	}

	private static <T extends CriterionTrigger<?>> Supplier<T> register(T trigger) {
		T registered = CriteriaTriggers.register(trigger); // opened by the access transformer / widener
		return () -> registered;
	}

	/** Forces registration. */
	public static void register() {
	}

	public static Optional<ResourceLocation> styleId(Holder<TrimStyle> style) {
		return style.unwrapKey().map(ResourceKey::location);
	}

	/** A missing condition = empty; one of the wrong type fails the advancement. */
	private static Optional<String> string(JsonObject json, String name) {
		return json.has(name) ? Optional.of(GsonHelper.getAsString(json, name)) : Optional.empty();
	}

	private static Optional<Boolean> bool(JsonObject json, String name) {
		return json.has(name) ? Optional.of(GsonHelper.getAsBoolean(json, name)) : Optional.empty();
	}

	/** A trigger of ours: its id, and how its conditions read. */
	public abstract static class Trigger<T extends AbstractCriterionTriggerInstance> extends SimpleCriterionTrigger<T> {
		private final ResourceLocation id;

		Trigger(ResourceLocation id) {
			this.id = id;
		}

		@Override
		public ResourceLocation getId() {
			return id;
		}
	}

	/** A trigger with no conditions beyond the player. */
	public static final class Action extends Trigger<Action.Instance> {
		public static final class Instance extends AbstractCriterionTriggerInstance {
			Instance(ResourceLocation id, ContextAwarePredicate player) {
				super(id, player);
			}
		}

		Action(ResourceLocation id) {
			super(id);
		}

		@Override
		protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
			return new Instance(getId(), player);
		}

		public void trigger(ServerPlayer player) {
			trigger(player, instance -> true);
		}
	}

	public static final class JournalSave extends Trigger<JournalSave.Instance> {
		public static final class Instance extends AbstractCriterionTriggerInstance {
			private final Optional<String> kind;

			Instance(ResourceLocation id, ContextAwarePredicate player, Optional<String> kind) {
				super(id, player);
				this.kind = kind;
			}

			@Override
			public JsonObject serializeToJson(SerializationContext context) {
				JsonObject json = super.serializeToJson(context);
				kind.ifPresent(k -> json.addProperty("kind", k));
				return json;
			}
		}

		JournalSave(ResourceLocation id) {
			super(id);
		}

		@Override
		protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
			return new Instance(getId(), player, string(json, "kind"));
		}

		/** {@code kind} is {@code dust} or {@code design}. */
		public void trigger(ServerPlayer player, String kind) {
			trigger(player, instance -> instance.kind.map(kind::equals).orElse(true));
		}
	}

	public static final class GrindDust extends Trigger<GrindDust.Instance> {
		public static final class Instance extends AbstractCriterionTriggerInstance {
			private final List<ResourceLocation> styles;
			private final Optional<Boolean> glow;
			private final Optional<Boolean> gem;

			Instance(ResourceLocation id, ContextAwarePredicate player, List<ResourceLocation> styles, Optional<Boolean> glow,
					Optional<Boolean> gem) {
				super(id, player);
				this.styles = styles;
				this.glow = glow;
				this.gem = gem;
			}

			boolean matches(Optional<ResourceLocation> style, boolean glow, boolean gem) {
				return (styles.isEmpty() || style.isPresent() && styles.contains(style.get()))
					&& this.glow.map(g -> g == glow).orElse(true) && this.gem.map(g -> g == gem).orElse(true);
			}

			@Override
			public JsonObject serializeToJson(SerializationContext context) {
				JsonObject json = super.serializeToJson(context);
				JsonArray ids = new JsonArray();
				styles.forEach(style -> ids.add(style.toString()));
				json.add("styles", ids);
				glow.ifPresent(g -> json.addProperty("glow", g));
				gem.ifPresent(g -> json.addProperty("gem", g));
				return json;
			}
		}

		GrindDust(ResourceLocation id) {
			super(id);
		}

		@Override
		protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
			List<ResourceLocation> styles = new ArrayList<>();
			GsonHelper.getAsJsonArray(json, "styles", new JsonArray())
				.forEach(style -> styles.add(new ResourceLocation(GsonHelper.convertToString(style, "style"))));
			return new Instance(getId(), player, styles, bool(json, "glow"), bool(json, "gem"));
		}

		/** A grind gave dust of {@code style} (if any), glowing or not, by the gem recipe or not. */
		public void trigger(ServerPlayer player, Optional<ResourceLocation> style, boolean glow, boolean gem) {
			trigger(player, instance -> instance.matches(style, glow, gem));
		}
	}

	public static final class TuneDust extends Trigger<TuneDust.Instance> {
		public static final class Instance extends AbstractCriterionTriggerInstance {
			private final Optional<String> action;

			Instance(ResourceLocation id, ContextAwarePredicate player, Optional<String> action) {
				super(id, player);
				this.action = action;
			}

			@Override
			public JsonObject serializeToJson(SerializationContext context) {
				JsonObject json = super.serializeToJson(context);
				action.ifPresent(a -> json.addProperty("action", a));
				return json;
			}
		}

		TuneDust(ResourceLocation id) {
			super(id);
		}

		@Override
		protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
			return new Instance(getId(), player, string(json, "action"));
		}

		/** {@code action} is {@code craft} or {@code modify}. */
		public void trigger(ServerPlayer player, String action) {
			trigger(player, instance -> instance.action.map(action::equals).orElse(true));
		}
	}

	public static final class KnowledgeCount extends Trigger<KnowledgeCount.Instance> {
		public static final class Instance extends AbstractCriterionTriggerInstance {
			private final int min;

			Instance(ResourceLocation id, ContextAwarePredicate player, int min) {
				super(id, player);
				this.min = min;
			}

			@Override
			public JsonObject serializeToJson(SerializationContext context) {
				JsonObject json = super.serializeToJson(context);
				json.addProperty("min", min);
				return json;
			}
		}

		KnowledgeCount(ResourceLocation id) {
			super(id);
		}

		@Override
		protected Instance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
			return new Instance(getId(), player, GsonHelper.getAsInt(json, "min", 0));
		}

		public void trigger(ServerPlayer player, int count) {
			trigger(player, instance -> count >= instance.min);
		}
	}
}
