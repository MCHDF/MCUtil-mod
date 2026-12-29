package io.github.mchdf.mcutil.client.hud;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Icons;
import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;

/**
 * The HUD's still parts, the design's look "피 그릇": the consumable slots 1-4, the relic's slot and the silver coin,
 * with the {@link Vessel} between them. The parts are painted at one pixel per GUI pixel, everything finer (letters,
 * the relic's picture) goes on a second canvas on top.
 */
public final class HudArt {
	public static final int WIDTH = 252;
	public static final int HEIGHT = 64;

	/** The slots' tops, the first one's left side and the way to the next. */
	private static final int Y = 24;
	private static final int LEFT = 4;
	private static final int PITCH = 21;
	private static final int RELIC = 163;
	/** The middle of the coin. */
	private static final int COIN_X = 210;
	private static final int COIN_Y = 33;

	private static final int[][] SLOT_DRIPS = {{4, 1, 2}, {13, 2, 1}, {30, 1, 1}, {38, 2, 3}, {55, 1, 2}, {66, 1, 1}, {78, 2, 2}};
	private static final int[][] RELIC_DRIPS = {{4, 1, 2}, {11, 2, 1}, {18, 1, 3}};
	/** The mark in an empty relic slot, half the width of each row. */
	private static final int[] GEM = {1, 2, 3, 4, 4, 3, 2, 1};

	private static final int PLATE = 0xFF3B242C;
	private static final int HOLLOW = 0xFF1C0F14;
	private static final int SILVER = 0xFFEEF3F8;
	private static final int STEEL = 0xFF7D8794;
	private static final int MAXIMUM = 0xFFF6DCD2;
	private static final int ABSORPTION = 0xFFFFE14D;

	private HudArt() {
	}

	// ---- one pixel for one GUI pixel ------------------------------------------------------------------------

	public static void paintPlates(Pixels on, Look look) {
		int wide = PITCH * HudModel.SLOTS + 1;
		on.cut(LEFT - 2, Y - 2, wide + 4, 26, Colors.INK);
		drips(on, LEFT, SLOT_DRIPS);
		on.cut(RELIC - 2, Y - 2, 26, 26, Colors.INK);
		drips(on, RELIC, RELIC_DRIPS);
		for (int i = 0; i <= HudModel.SLOTS; i++) {
			int width = keyWidth(look.keys().get(i));
			on.cut(slotX(i) + 11 - width / 2, Y - 9, width, 10, Colors.INK);
		}
		int tag = Math.max(20, Integer.toString(look.silver()).length() * 6 + 6);
		on.disc(COIN_X, COIN_Y, 12, Colors.INK);
		on.cut(COIN_X - tag / 2, COIN_Y + 11, tag, 11, Colors.INK);
		on.outline(2, Colors.BONE);

		for (int i = 0; i < HudModel.SLOTS; i++) {
			paintSlot(on, look, i);
		}
		paintRelic(on, look);
		paintCoin(on);
	}

	/** The left side of a consumable's slot, or of the relic's as the fifth. */
	private static int slotX(int slot) {
		return slot < HudModel.SLOTS ? LEFT + slot * PITCH : RELIC;
	}

	private static void drips(Pixels on, int x, int[][] drips) {
		for (int[] drip : drips) {
			on.fill(x + drip[0], Y + 24, drip[1], drip[2], Colors.INK);
		}
	}

	/** A key's plate has room for one letter and grows a little for longer names. */
	private static int keyWidth(String key) {
		int width = (int) Math.ceil(PixelFont.NORMAL.width(key) * 2 / 3.0) + 7;
		return Math.clamp(width / 2 * 2, 12, 20);
	}

	private static void paintSlot(Pixels on, Look look, int slot) {
		int x = slotX(slot);
		boolean pressed = look.pressed() == slot;
		if (pressed) {
			on.cut(x, Y, 22, 22, Colors.TEXT);
		}
		Wire.Slot item = look.slots().get(slot);
		if (item == null) {
			hollow(on, x, 0xFF4A363C);
			return;
		}
		on.cut(x + 1, Y + 1, 20, 20, PLATE);
		on.fill(x + 2, Y + 19, 18, 1, 0x4D000000);
		boolean dark = look.waiting() && !pressed;
		on.alpha = dark ? .45 : 1;
		on.image(Icons.consumable(item.id()), x + 3, Y + 3);
		on.alpha = 1;
		if (dark) {
			on.fill(x + 1, Y + 1, 20, 20, 0x59150B0F);
		}
	}

	/** An empty place: a hollow with a shaded top and a mark in each corner. */
	private static void hollow(Pixels on, int x, int mark) {
		on.cut(x + 1, Y + 1, 20, 20, HOLLOW);
		on.fill(x + 2, Y + 1, 18, 2, 0xFF0E0609);
		on.fill(x + 1, Y + 2, 1, 18, 0xFF0E0609);
		on.fill(x + 2, Y + 20, 18, 1, 0xFF33202A);
		for (int side = 0; side < 2; side++) {
			int corner = x + (side == 0 ? 4 : 17);
			int inward = side == 0 ? 1 : -1;
			on.dot(corner, Y + 5, mark);
			on.dot(corner + inward, Y + 5, mark);
			on.dot(corner, Y + 6, mark);
			on.dot(corner, Y + 17, mark);
			on.dot(corner + inward, Y + 17, mark);
			on.dot(corner, Y + 16, mark);
		}
	}

	private static void paintRelic(Pixels on, Look look) {
		if (look.relic() == null) {
			hollow(on, RELIC, 0xFF54407A);
			for (int row = 0; row < GEM.length; row++) {
				on.fill(RELIC + 11 - GEM[row], Y + 7 + row, GEM[row] * 2, 1, 0xFF3A2A52);
			}
			on.fill(RELIC + 10, Y + 9, 2, 4, HOLLOW);
			return;
		}
		on.cut(RELIC, Y, 22, 22, look.flash() ? Colors.TEXT : look.ready() ? Colors.VIOLET : 0xFF5A4A48);
		on.cut(RELIC + 1, Y + 1, 20, 20, look.ready() ? 0xFF40275A : 0xFF241419);
	}

	private static void paintCoin(Pixels on) {
		on.disc(COIN_X, COIN_Y, 10, STEEL);
		on.disc(COIN_X, COIN_Y, 9, 0xFFC9D2DC);
		on.disc(COIN_X, COIN_Y, 7, 0xFF98A3B1);
		on.disc(COIN_X, COIN_Y, 6, 0xFFB4BECA);
		on.fill(COIN_X - 5, COIN_Y - 8, 6, 1, 0xFFFFFFFF);
		on.fill(COIN_X - 7, COIN_Y - 6, 1, 4, 0xFFFFFFFF);
		on.fill(COIN_X - 3, COIN_Y - 3, 6, 6, STEEL);
		on.fill(COIN_X - 2, COIN_Y - 2, 4, 4, Colors.INK);
	}

	/** How wide the dark strip behind the maximum in the vessel has to be. */
	public static int strip(Look look) {
		return Math.min(Vessel.INSIDE, (maximum(look) + absorption(look)).length() * 4 + 8);
	}

	private static String maximum(Look look) {
		return "/" + look.maxHealth();
	}

	private static String absorption(Look look) {
		return look.absorption() > 0 ? "(+" + look.absorption() + ")" : "";
	}

	// ---- as fine as the screen ------------------------------------------------------------------------------

	/** The letters and the relic's picture, on a canvas {@code scale} times as large as the HUD. */
	public static void paintFine(Pixels on, Look look, int scale) {
		Print print = new Print(on, scale);
		if (look.relic() != null) {
			Image icon = Icons.relic(look.relic());
			on.alpha = look.ready() ? 1 : .7;
			on.image(icon, 0, 0, icon.width(), icon.height(), (RELIC + 3) * scale, (Y + 3) * scale, 16 * scale, 16 * scale);
			on.alpha = 1;
			on.fill((RELIC + 1) * scale, (Y + 1) * scale, 20 * scale, look.relicShade() * scale, 0x73150B0F);
			if (look.relicSeconds() > 0) {
				print.centered(PixelFont.BOLD, Integer.toString(look.relicSeconds()), RELIC + 11, Y + 11, print.dot(), 0xFFFFFFFF);
			}
		}
		for (int i = 0; i < HudModel.SLOTS; i++) {
			Wire.Slot item = look.slots().get(i);
			key(print, look.keys().get(i), slotX(i), item == null ? Colors.DIM : Colors.TEXT);
			if (item != null && item.count() > 1) {
				print.right(PixelFont.NORMAL, Integer.toString(item.count()), slotX(i) + 21, Y + 17, 0xFFFFFFFF);
			}
		}
		key(print, look.keys().get(HudModel.SLOTS), RELIC, look.ready() ? Colors.VIOLET : Colors.DIM);

		int middle = Vessel.X + Vessel.SIZE / 2;
		print.centered(PixelFont.BOLD, Integer.toString(look.health()), middle, Vessel.Y + 18.667, print.bigDot(), 0xFFFFFFFF);
		String maximum = maximum(look);
		String absorption = absorption(look);
		int width = PixelFont.NORMAL.width(maximum + absorption) * print.dot();
		int x = print.write(PixelFont.NORMAL, maximum, middle * scale - width / 2, Vessel.Y + 32, print.dot(), MAXIMUM);
		print.write(PixelFont.NORMAL, absorption, x, Vessel.Y + 32, print.dot(), ABSORPTION);

		print.centered(PixelFont.NORMAL, Integer.toString(look.silver()), COIN_X, COIN_Y + 16, print.dot(), SILVER);
		if (look.gain() > 0) {
			print.centered(PixelFont.BOLD, "+" + look.gain(), COIN_X, COIN_Y - 19, print.dot(), SILVER);
		}
	}

	/** A key's name, drawn twice next to itself for strokes a touch heavier than plain text. */
	private static void key(Print print, String key, int slotX, int color) {
		int shift = Math.max(1, print.scale() / 2);
		int x = (int) Math.floor((slotX + 10.75) * print.scale() - PixelFont.NORMAL.width(key) * print.dot() / 2.0);
		print.write(PixelFont.NORMAL, key, x + shift, Y - 5, print.dot(), color);
		print.on().text(PixelFont.NORMAL, key, x, print.base(Y - 5, print.dot(), 11), print.dot(), color);
	}
}
