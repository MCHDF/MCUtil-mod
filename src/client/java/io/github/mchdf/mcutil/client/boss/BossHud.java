package io.github.mchdf.mcutil.client.boss;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.entrance.Entrances;
import io.github.mchdf.mcutil.client.gui.Canvas;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.info.InfoHud;
import io.github.mchdf.mcutil.net.Wire;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

/** The boss bar at the top of the screen, in place of the vanilla one. */
public final class BossHud {
	private static final int TOP = 3;
	/** How far the ends of the bars reach towards the minimap. */
	private static final int REACH = Words.WIDTH + 4;
	/** The bar is painted anew this often, in milliseconds; news from the server is painted at once. */
	private static final double FRAME = 1000 / 30.0;

	private static final Canvas PICTURE = new Canvas("boss", BossBar.WIDTH, BossBar.HEIGHT);
	private static final Canvas LETTERS = new Canvas("boss_words", Words.WIDTH, Words.HEIGHT);

	private static @Nullable BossBar bar;
	private static double painted;
	private static @Nullable Words written;

	private BossHud() {
	}

	public static void init() {
		Session.on(Wire.Boss.class, BossHud::hear);
		Session.onLeave(() -> bar = null);
		Hud.add(BossHud::draw);
		Hud.hide(VanillaHudElements.BOSS_BAR, () -> bar != null && Session.playing());
	}

	/** Whether a bar is on the screen, one that is crumbling included. */
	public static boolean shown() {
		return bar != null;
	}

	/** How far down the bar and its words reach, in GUI pixels; 0 without a bar. */
	public static int bottom(int width) {
		int gui = Minecraft.getInstance().getWindow().getGuiScale();
		return bar == null ? 0 : TOP + Math.ceilDiv(Words.HEIGHT * zoom(width, gui), gui);
	}

	/** Whether the boss darkens the world. */
	public static boolean darkens() {
		Wire.Boss boss = Session.get(Wire.Boss.class);
		return boss != null && boss.dark();
	}

	private static double now() {
		return Hud.now() * 1000;
	}

	private static void hear(Wire.Boss boss) {
		if (boss.id() == null) {
			if (bar != null) {
				bar.leave(now());
			}
			return;
		}
		if (bar != null && bar.isFor(boss)) {
			bar.show(boss, now());
		} else if (!BossBar.dead(boss)) {
			// It comes up when the boss has made its appearance.
			bar = new BossBar(boss, Math.max(now(), Entrances.barAt() * 1000));
		}
		painted = 0;
	}

	private static void draw(GuiGraphicsExtractor graphics, View view) {
		double now = view.now() * 1000;
		if (bar != null && bar.over(now)) {
			bar = null;
		}
		if (bar == null || !bar.begun(now)) {
			return;
		}
		if (Math.abs(now - painted) >= FRAME) {
			painted = now;
			PICTURE.paint(on -> bar.paint(on, now, view.calm()));
		}
		int gui = Minecraft.getInstance().getWindow().getGuiScale();
		int zoom = zoom(view.width(), gui);
		write(bar.words(), zoom);
		// In pixels of the screen, so that the finer letters stay sharp.
		int left = Math.max(-bar.faceLeft() * zoom, Math.min((view.width() * gui - Words.WIDTH * zoom) / 2, (view.width() - InfoHud.MAP) * gui - REACH * zoom));
		float pixel = 1f / gui;
		graphics.pose().pushMatrix();
		graphics.pose().scale(pixel, pixel);
		graphics.pose().translate(left, TOP * gui);
		graphics.pose().pushMatrix();
		graphics.pose().scale(zoom, zoom);
		PICTURE.draw(graphics, -BossBar.MARGIN, 0, bar.alpha(now));
		graphics.pose().popMatrix();
		LETTERS.draw(graphics, 0, 0, bar.wordsAlpha(now));
		graphics.pose().popMatrix();
	}

	/** Screen pixels to one of the bar: those of the GUI, or fewer where the bar would run into the minimap. */
	private static int zoom(int width, int gui) {
		int zoom = gui;
		while (zoom > 1 && (REACH - Math.min(0, bar.faceLeft())) * zoom > (width - InfoHud.MAP) * gui) {
			zoom--;
		}
		return zoom;
	}

	private static void write(Words words, int zoom) {
		if (LETTERS.width() != Words.WIDTH * zoom) {
			LETTERS.resize(Words.WIDTH * zoom, Words.HEIGHT * zoom);
			written = null;
		}
		if (!words.equals(written)) {
			written = words;
			LETTERS.paint(on -> words.paint(on, zoom));
		}
	}
}
