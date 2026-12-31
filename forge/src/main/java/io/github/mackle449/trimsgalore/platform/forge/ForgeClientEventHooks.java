package io.github.mackle449.trimsgalore.platform.forge;

import io.github.mackle449.trimsgalore.platform.ClientEventHooks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ForgeClientEventHooks implements ClientEventHooks {
	/** Per screen instance, as Fabric's {@code ScreenEvents.afterExtract(screen)}; weak so closed screens drop out. */
	private final Map<Screen, List<ScreenExtract>> screenExtracts = new WeakHashMap<>();

	public ForgeClientEventHooks() {
		// Fabric resets a screen's events on each init (resize), so callers re-register in onScreenAfterInit.
		MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Init.Pre event) -> screenExtracts.remove(event.getScreen()));
		MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Render.Post event) -> {
			List<ScreenExtract> callbacks = screenExtracts.get(event.getScreen());
			if (callbacks != null) {
				for (ScreenExtract callback : callbacks) {
					callback.extract(event.getScreen(), event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
				}
			}
		});
	}

	@Override
	public void onClientStarted(Consumer<Minecraft> listener) {
		// Forge has no "started" event; client setup work runs on the client thread before the first screen.
		ForgeBus.mod().addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> listener.accept(Minecraft.getInstance())));
	}

	@Override
	public void onClientTickEnd(Consumer<Minecraft> listener) {
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) {
				listener.accept(Minecraft.getInstance());
			}
		});
	}

	@Override
	public void onJoin(Consumer<Minecraft> listener) {
		MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> listener.accept(Minecraft.getInstance()));
	}

	@Override
	public void onDisconnect(Consumer<Minecraft> listener) {
		MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> listener.accept(Minecraft.getInstance()));
	}

	@Override
	public void onAttackEntity(BiConsumer<Player, Entity> listener) {
		MinecraftForge.EVENT_BUS.addListener((AttackEntityEvent event) -> listener.accept(event.getEntity(), event.getTarget()));
	}

	@Override
	public void onScreenAfterInit(Consumer<Screen> listener) {
		MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) -> listener.accept(event.getScreen()));
	}

	@Override
	public void afterScreenExtract(Screen screen, ScreenExtract callback) {
		screenExtracts.computeIfAbsent(screen, s -> new ArrayList<>()).add(callback);
	}

	@Override
	public void onScreenKeyPressed(BiPredicate<Screen, Integer> listener) {
		MinecraftForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre event) -> {
			if (listener.test(event.getScreen(), event.getKeyCode())) {
				event.setCanceled(true);
			}
		});
	}

	@Override
	public void onLevelExtractionEnd(Runnable listener) {
		MinecraftForge.EVENT_BUS.addListener((TickEvent.RenderTickEvent event) -> {
			if (event.phase == TickEvent.Phase.START) {
				listener.run();
			}
		});
	}
}
