package io.github.mchdf.mcutil.client;

import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.queen.Painter;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.Wire;
import io.github.mchdf.mcutil.net.WirePayload;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Util;

/** The connection to the {@code util} plugin. On any other server it stays silent and the mod changes nothing. */
public final class Link {
	/** How many ticks to wait for an answer before greeting again, and how often to greet. */
	private static final int PATIENCE = 20;
	private static final int GREETINGS = 15;

	private static boolean ready;
	/** Whether the server has answered, in whatever version. */
	private static boolean answered;
	private static int greetings;
	private static int waited;

	private Link() {
	}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(WirePayload.TYPE, (payload, context) ->
				receive(Wire.read(payload.bytes()), Hud.now() - (Util.getNanos() - payload.came()) / 1e9));
		ClientTickEvents.END_CLIENT_TICK.register(client -> greet());
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> forget());
		// The game throws away what waits to be executed when it leaves a server, so nothing may wait here, and a
		// connection that broke off on its own thread is made up for by JOIN.
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
			if (client.isSameThread()) {
				forget();
			} else {
				client.execute(Link::forget);
			}
		});
	}

	private static void forget() {
		ready = false;
		answered = false;
		greetings = 0;
		waited = 0;
		Session.clear();
	}

	/**
	 * Greets the server until it answers. Once is not enough: while a player is joining, each side learns only bit by
	 * bit that the other knows the channel, and drops what comes before that.
	 */
	private static void greet() {
		if (answered || greetings == GREETINGS || !ClientPlayNetworking.canSend(WirePayload.TYPE)) {
			return;
		}
		if (waited-- <= 0) {
			waited = PATIENCE;
			greetings++;
			String version = FabricLoader.getInstance().getModContainer(MCUtil.MOD_ID)
					.map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
			List<String> draws = Painter.works() ? List.of(Wire.DAGGER, QueenActs.ID) : List.of(Wire.DAGGER);
			ClientPlayNetworking.send(new WirePayload(Wire.write(new Wire.Hello(Wire.VERSION, version, draws))));
		}
	}

	private static void receive(Wire.Message message, double came) {
		if (message instanceof Wire.Welcome welcome) {
			answered = true;
			ready = welcome.version() == Wire.VERSION;
			if (!ready) {
				MCUtil.LOGGER.warn("The server speaks version {} of the dungeon messages, this mod {}", welcome.version(), Wire.VERSION);
			}
		} else if (message != null && ready) {
			Session.accept(message, came);
		}
	}

	/** Sends the message if the server understands it. */
	public static void send(Wire.Message message) {
		if (ready && ClientPlayNetworking.canSend(WirePayload.TYPE)) {
			ClientPlayNetworking.send(new WirePayload(Wire.write(message)));
		} else if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
			MCUtil.LOGGER.info("Not sent, no server: {}", message);
		}
	}
}
