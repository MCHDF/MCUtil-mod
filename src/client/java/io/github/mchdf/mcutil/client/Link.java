package io.github.mchdf.mcutil.client;

import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.net.Wire;
import io.github.mchdf.mcutil.net.WirePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ServerboundPlayChannelEvents;
import net.fabricmc.loader.api.FabricLoader;

/** The connection to the {@code util} plugin. On any other server it stays silent and the mod changes nothing. */
public final class Link {
	private static boolean ready;

	private Link() {
	}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(WirePayload.TYPE, (payload, context) -> receive(Wire.read(payload.bytes())));
		ServerboundPlayChannelEvents.REGISTER.register((listener, sender, client, channels) -> {
			if (channels.contains(WirePayload.TYPE.id())) {
				client.execute(Link::hello);
			}
		});
		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			forget();
			if (ClientPlayNetworking.canSend(WirePayload.TYPE)) {
				hello();
			}
		});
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
		Session.clear();
	}

	private static void hello() {
		String version = FabricLoader.getInstance().getModContainer(MCUtil.MOD_ID)
				.map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
		if (!ready) {
			ClientPlayNetworking.send(new WirePayload(Wire.write(new Wire.Hello(Wire.VERSION, version))));
		}
	}

	private static void receive(Wire.Message message) {
		if (message instanceof Wire.Welcome welcome) {
			ready = welcome.version() == Wire.VERSION;
			if (!ready) {
				MCUtil.LOGGER.warn("The server speaks version {} of the dungeon messages, this mod {}", welcome.version(), Wire.VERSION);
			}
		} else if (message != null && ready) {
			Session.accept(message);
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
