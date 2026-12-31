package io.github.mchdf.mcutil.client.boss;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;

/**
 * The words around a bar: the boss's name and form, the phase, the stagger gauge's label and the traits. The small
 * ones are two thirds of a GUI pixel to a pixel of the font, so the words have a canvas of their own that is as
 * fine as the screen: {@code zoom} pixels to one of the bar.
 */
public record Words(String lead, String name, String side, boolean gauge, boolean chance, String traits, Hues hues) {
	/** The colours of the name, of the form and the traits, of the phase, of the two words at the gauge, and of the rim around them all. */
	public record Hues(int name, int text, int side, int gauge, int chance, int rim) {
	}

	public static final int WIDTH = Sheet.REACH;
	public static final int HEIGHT = 64;

	private static final int LEFT = Sheet.LEFT - 1;
	/** The lines the words stand on: the name, the small words beside it and those under the bar. */
	private static final float NAME = 12;
	private static final float BESIDE = 35 / 3f;
	private static final float BELOW = 164 / 3f;
	private static final int RAGE = 0xFFFF6B66;
	private static final int AWAKENED = 0xFFFFB3BE;

	static Words of(Wire.Boss boss, int color) {
		String lead = (boss.awakened() ? "각성한 " : "") + (boss.strong() ? "강한 기운" : "");
		String phase = BossBar.awake(boss) ? "각성 페이즈" : boss.phase() > 1 ? boss.phase() + " 페이즈" : "";
		boolean chance = boss.stunned() > 0;
		return new Words(lead.strip(), boss.name(), boss.enraged() ? "광폭화" : phase, boss.stagger() >= 0, chance,
				boss.traits() == null || chance ? "" : String.join(" · ", boss.traits()),
				new Hues(0xFF000000 | color, Colors.TEXT, boss.enraged() ? RAGE : boss.awakened() ? AWAKENED : Colors.TEXT,
						chance ? Colors.GOLD : Colors.SOFT, Colors.GOLD, Colors.INK));
	}

	/** Draws the words on a canvas {@code zoom} times as large as {@link #WIDTH} by {@link #HEIGHT}. */
	public void paint(Pixels on, int zoom) {
		int small = Math.max(1, Math.round(zoom * 2 / 3f));
		// Where a pixel of the screen is as large as one of the bar, only a smaller font leaves the gauge its room.
		PixelFont plain = zoom > 1 ? PixelFont.NORMAL : PixelFont.SMALL;
		PixelFont strong = zoom > 1 ? PixelFont.BOLD : PixelFont.SMALL;
		int name = LEFT * zoom;
		if (!lead.isEmpty()) {
			label(on, plain, lead, name, BESIDE, zoom, small, hues.text);
			name += plain.width(lead) * small + 3 * zoom;
		}
		label(on, PixelFont.BOLD, this.name, name, NAME, zoom, zoom, hues.name);
		int right = Sheet.RIGHT * zoom;
		label(on, strong, side, right - strong.width(side) * small, BESIDE, zoom, small, hues.side);
		if (gauge) {
			label(on, plain, "그로기", LEFT * zoom, BELOW, zoom, small, hues.gauge);
		}
		if (chance) {
			label(on, strong, "지금이 기회예요!", (Sheet.LEFT + 115) * zoom, BELOW, zoom, small, hues.chance);
		}
		label(on, plain, traits, right - plain.width(traits) * small, BELOW, zoom, small, hues.text);
	}

	/** One text with a dark rim as wide as a pixel of the bar. */
	private void label(Pixels on, PixelFont font, String text, int x, float line, int zoom, int scale, int color) {
		int y = Math.round(line * zoom);
		for (int dy = -zoom; dy <= zoom; dy++) {
			for (int dx = -zoom; dx <= zoom; dx++) {
				on.text(font, text, x + dx, y + dy, scale, hues.rim);
			}
		}
		on.text(font, text, x, y, scale, color);
	}
}
