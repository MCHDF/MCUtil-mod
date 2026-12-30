package io.github.mchdf.mcutil.client.info;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.boss.BossHud;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.map.MiniMap;
import io.github.mchdf.mcutil.net.Wire;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

/** Where the party is: the map with the lines under it, in place of the plugin's scoreboard, and the cards of floors. */
public final class InfoHud {
	private static final Corner CORNER = new Corner();
	private static final CardLayer CARD = new CardLayer(CORNER);
	/** GUI pixels between the corner and what makes room for it. */
	private static final int GAP = 2;
	/** What the widest map, six rooms and the line around them, takes from the right edge of the screen, in GUI pixels. */
	public static final int MAP = Corner.EDGE + 90 - MiniMap.RIM;

	private InfoHud() {
	}

	public static void init() {
		Session.on(Wire.Floor.class, CORNER::show);
		Session.on(Wire.Info.class, CORNER::show);
		Session.on(Wire.Card.class, CARD::show);
		Session.onLeave(CORNER::clear);
		Session.onLeave(CARD::clear);
		Hud.add(CORNER);
		Hud.add(CARD);
		Hud.hide(VanillaHudElements.SCOREBOARD, Session::playing);
		// The effects' icons sit in the same corner: they move to the left of the map, level with its top or below the bar of a boss.
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, original -> (graphics, delta) -> {
			graphics.pose().pushMatrix();
			if (Session.playing()) {
				boolean map = CORNER.width() > 0;
				graphics.pose().translate(map ? -CORNER.width() - GAP : 0,
						Math.max(map ? Corner.EDGE - 1 : 0, BossHud.bottom(graphics.guiWidth())));
			}
			original.extractRenderState(graphics, delta);
			graphics.pose().popMatrix();
		});
	}

	/** How far toasts have to come in lower to leave the map free, on a screen of this height. */
	public static int toastDrop(int screenHeight) {
		return Session.playing() && CORNER.height() > 0 ? Math.clamp(screenHeight - 32, 0, CORNER.height() + GAP) : 0;
	}
}
