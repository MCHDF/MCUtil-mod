package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.Wire;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * The key of the worn relic, vanilla's for swapping hands. In the dungeon it never swaps: the relic it belongs to
 * decides what a press, holding on and letting go mean ({@link Handling}).
 */
final class RelicKey {
	private final Map<String, Handling> handlings;
	/** The relic the key went down for, or null while it is up or no longer counts. */
	private @Nullable Handling held;
	private double since;

	RelicKey(Map<String, Handling> handlings) {
		this.handlings = handlings;
		ClientTickEvents.START_CLIENT_TICK.register(this::tick);
		Session.onLeave(() -> held = null);
	}

	private void tick(Minecraft client) {
		if (!Session.playing() || client.player == null) {
			return;
		}
		KeyMapping key = client.options.keySwapOffhand;
		boolean pressed = false;
		while (key.consumeClick()) {
			pressed = true;
		}
		Handling worn = client.player.isSpectator() ? null : worn();
		if (held != null && (held != worn || client.gui.screen() != null)) {
			held.cancel();
			held = null;
		}
		if (worn == null) {
			return;
		}
		worn.tick();
		if (pressed && held == null && client.gui.screen() == null) {
			held = worn;
			since = Hud.now();
			worn.press();
		} else if (held != null) {
			held.hold(Hud.now() - since);
		}
		if (held != null && !key.isDown()) {
			held.release(Hud.now() - since);
			held = null;
		}
	}

	private @Nullable Handling worn() {
		Wire.Hud hud = Session.get(Wire.Hud.class);
		return hud == null || hud.relic() == null ? null : handlings.get(hud.relic().id());
	}
}
