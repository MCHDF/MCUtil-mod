package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** What hangs around the stall: its sign, the player's silver with the way out, and what the merchant says. */
final class Fittings {
	/** The close button, as left, top, width and height. */
	static final int CLOSE_TOP = 6;
	static final int CLOSE_HEIGHT = 13;
	private static final int RIGHT = 470;
	private static final int COIN_X = 446;
	private static final int COIN_Y = 46;
	private static final int ROPE = 0xFF6B5956;
	private static final int SIGN_LEFT = 185;
	private static final int SIGN_WIDTH = 110;
	private static final int BUBBLE_LEFT = 282;
	private static final int BUBBLE_TOP = 72;
	private static final int BUBBLE_TEXT = 110;

	private final Frame frame;
	private final Sheet sign;
	private final Sheet purse;
	private final Sheet bubble;
	private double closeWidth;

	Fittings(Frame frame) {
		this.frame = frame;
		int ropes = Math.min(0, frame.firstY()) - 26;
		sign = new Sheet(frame, SIGN_LEFT - 2, ropes, SIGN_WIDTH + 4, 28 - ropes);
		purse = new Sheet(frame, 400, 0, 80, 90);
		bubble = new Sheet(frame, BUBBLE_LEFT - 7, BUBBLE_TOP - 3, BUBBLE_TEXT + 20, 60);
		sign.paint(on -> {
			box(on, SIGN_LEFT, 6, SIGN_WIDTH, 19);
			on.fill(190, ropes, 2, 4 - ropes, ROPE);
			on.fill(288, ropes, 2, 4 - ropes, ROPE);
		});
		sign.title(PixelFont.BOLD, "던전 상점", SIGN_LEFT + SIGN_WIDTH / 2., 8, 14, Colors.TEXT);
	}

	/** A dark box with a light rim two pixels wide around it, its corners left out. */
	private static void box(Pixels on, int x, int y, int w, int h) {
		on.fill(x - 2, y, w + 4, h, Colors.BONE);
		on.fill(x, y - 2, w, h + 4, Colors.BONE);
		on.fill(x, y, w, h, Colors.INK);
	}

	void paintPurse(int silver, int tokens, String closeKey) {
		double key = purse.width(PixelFont.BOLD, closeKey);
		double gap = purse.width(PixelFont.NORMAL, "  ");
		closeWidth = key + gap + purse.width(PixelFont.NORMAL, "닫기") + 8;
		String amount = "" + silver;
		int tag = Math.max(24, amount.length() * 6 + 8);
		String coupons = "할인 증표 " + tokens + "장";
		int couponsLeft = (int) Math.floor(RIGHT - 6 - purse.width(PixelFont.NORMAL, coupons));
		purse.paint(on -> {
			on.disc(COIN_X, COIN_Y, 12, Colors.INK);
			on.cut(COIN_X - tag / 2, COIN_Y + 11, tag, 11, Colors.INK);
			on.outline(2, Colors.BONE);
			on.disc(COIN_X, COIN_Y, 10, 0xFF7D8794);
			on.disc(COIN_X, COIN_Y, 9, 0xFFC9D2DC);
			on.disc(COIN_X, COIN_Y, 7, 0xFF98A3B1);
			on.disc(COIN_X, COIN_Y, 6, 0xFFB4BECA);
			on.fill(COIN_X - 5, COIN_Y - 8, 6, 1, 0xFFFFFFFF);
			on.fill(COIN_X - 7, COIN_Y - 6, 1, 4, 0xFFFFFFFF);
			on.fill(COIN_X - 3, COIN_Y - 3, 6, 6, 0xFF7D8794);
			on.fill(COIN_X - 2, COIN_Y - 2, 4, 4, Colors.INK);
			on.fill((int) Math.round(RIGHT - closeWidth), CLOSE_TOP, (int) Math.round(closeWidth), CLOSE_HEIGHT, Colors.INK);
			if (tokens > 0) {
				on.fill(couponsLeft, 73, RIGHT - couponsLeft, 13, Colors.INK);
			}
		});
		double x = RIGHT - closeWidth + 4;
		purse.print(PixelFont.BOLD, closeKey, x, 7, 10, Colors.TEXT);
		purse.print(PixelFont.NORMAL, "닫기", x + key + gap, 7, 10, Colors.TEXT);
		purse.center(PixelFont.NORMAL, amount, COIN_X, 173 / 3., 10, Colors.TEXT);
		if (tokens > 0) {
			purse.right(PixelFont.NORMAL, coupons, RIGHT - 3, 74, 10, Colors.GOLD);
		}
	}

	boolean onClose(double x, double y) {
		return x >= RIGHT - closeWidth && x < RIGHT && y >= CLOSE_TOP && y < CLOSE_TOP + CLOSE_HEIGHT;
	}

	void say(String text) {
		double widest = 0;
		double pen = 0;
		int lines = 1;
		double space = bubble.width(PixelFont.NORMAL, " ");
		for (String word : text.split(" ")) {
			double wide = bubble.width(PixelFont.NORMAL, word);
			if (pen > 0 && pen + wide > BUBBLE_TEXT) {
				pen = 0;
				lines++;
			}
			widest = Math.max(widest, pen + wide);
			pen += wide + space;
		}
		int width = (int) Math.round(widest) + 10;
		int height = lines * 10 + 5;
		bubble.paint(on -> {
			box(on, BUBBLE_LEFT, BUBBLE_TOP, width, height);
			on.fill(280, 77, 2, 8, Colors.BONE);
			on.fill(278, 79, 2, 4, Colors.BONE);
			on.fill(276, 80, 2, 2, Colors.BONE);
			on.fill(280, 79, 2, 4, Colors.INK);
			on.fill(278, 80, 2, 2, Colors.INK);
		});
		bubble.paragraph(PixelFont.NORMAL, "", 0, text, BUBBLE_LEFT + 5, BUBBLE_TOP + 2, BUBBLE_TEXT + .5, 10, 200, Colors.TEXT);
	}

	void drawSign(Stage stage, double opened) {
		slide(stage, sign, Opening.part(opened, Opening.SIGN, .28), 0, -46, 1.6);
	}

	void drawPurse(Stage stage, double opened) {
		slide(stage, purse, Opening.part(opened, Opening.PURSE, .24), 74, 0, 1.2);
	}

	void drawBubble(Stage stage, double opened) {
		double u = Opening.part(opened, Opening.BUBBLE, .18);
		if (u > 0) {
			bubble.drawSized(stage, Opening.rise(u, 1.8), 272, BUBBLE_TOP + 9);
		}
	}

	/** Shows a sheet that comes in from {@code x y} away. */
	static void slide(Stage stage, Sheet sheet, double part, double x, double y, double over) {
		if (part > 0) {
			double left = 1 - Opening.rise(part, over);
			sheet.draw(stage, x * left, y * left, 1);
		}
	}
}
