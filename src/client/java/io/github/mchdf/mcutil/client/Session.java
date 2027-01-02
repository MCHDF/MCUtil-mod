package io.github.mchdf.mcutil.client;

import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/**
 * What the server has said about the dungeon so far: the last message of each type, and who wants to hear about
 * new ones. Everything here happens on the client thread.
 */
public final class Session {
	private static final Map<Class<?>, Wire.Message> LAST = new HashMap<>();
	private static final Map<Class<?>, List<Consumer<Wire.Message>>> LISTENERS = new HashMap<>();
	private static final List<Runnable> LEAVE = new ArrayList<>();
	private static double came;

	private Session() {
	}

	/** Whether the player is inside the dungeon, so its screens replace the ordinary ones. */
	public static boolean in() {
		Wire.Dungeon dungeon = get(Wire.Dungeon.class);
		return dungeon != null && dungeon.in();
	}

	/** In the dungeon and playing, not building room templates in the workshop. */
	public static boolean playing() {
		Wire.Dungeon dungeon = get(Wire.Dungeon.class);
		return dungeon != null && dungeon.in() && !dungeon.building();
	}

	/**
	 * Playing with the dungeon's own HUD and keys. In creative mode the practice room leaves the hotbar to the game:
	 * whoever is testing there needs it, and the plugin lets them put into it what they like.
	 */
	public static boolean dungeonHotbar() {
		LocalPlayer player = Minecraft.getInstance().player;
		return playing() && !(get(Wire.Dungeon.class).practice() && player != null && player.hasInfiniteMaterials());
	}

	/** The last message of this type since the player entered, or null. */
	public static <T extends Wire.Message> @Nullable T get(Class<T> type) {
		return type.cast(LAST.get(type));
	}

	/** Everything known right now, for looking at while developing. */
	public static List<Wire.Message> all() {
		return List.copyOf(LAST.values());
	}

	/** Calls the listener for every message of this type, after {@link #get} already gives the new one. */
	public static <T extends Wire.Message> void on(Class<T> type, Consumer<T> listener) {
		LISTENERS.computeIfAbsent(type, key -> new ArrayList<>()).add(message -> listener.accept(type.cast(message)));
	}

	/** When the message came that the listeners are hearing of just now, on the clock of {@link Hud#now}. What it says of time counts from there. */
	public static double came() {
		return came;
	}

	/** Calls this when the player leaves the dungeon or the server, to put away whatever is still showing. */
	public static void onLeave(Runnable listener) {
		LEAVE.add(listener);
	}

	/** Takes in a message as if it came from the server at this moment. */
	public static void accept(Wire.Message message) {
		accept(message, Hud.now());
	}

	static void accept(Wire.Message message, double came) {
		MCUtil.LOGGER.debug("Dungeon: {}", message);
		if (message instanceof Wire.Dungeon dungeon && !dungeon.in()) {
			clear();
			return;
		}
		Session.came = came;
		LAST.put(message.getClass(), message);
		for (Consumer<Wire.Message> listener : LISTENERS.getOrDefault(message.getClass(), List.of())) {
			try {
				listener.accept(message);
			} catch (RuntimeException e) {
				MCUtil.LOGGER.error("Could not handle {}", message, e);
			}
		}
	}

	static void clear() {
		boolean was = in();
		LAST.clear();
		if (was) {
			LEAVE.forEach(Runnable::run);
		}
	}
}
