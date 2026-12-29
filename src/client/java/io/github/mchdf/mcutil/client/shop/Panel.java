package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** The window below the counter: what the picked thing is, how it compares, what it costs, and the button. */
final class Panel {
	private static final int FIELD = 0xFF3B242C;
	/** The drops at its lower edge: where, how wide, how long. */
	private static final int[][] DRIPS = {{14, 1, 2}, {33, 2, 3}, {71, 1, 1}, {118, 2, 2}, {163, 1, 3}, {214, 1, 1}, {262, 2, 3},
			{305, 1, 2}, {349, 2, 1}, {398, 1, 3}, {431, 2, 2}};
	private static final int LEFT = 12;
	private static final int TOP = 186;
	private static final int BOTTOM = 262;
	private static final int FIRST_LINE = 191;
	private static final int LINE = 10;
	private static final int COMPARE_RIGHT = 326;
	/** Between two words of a line that are written on their own. */
	private static final int GAP = 4;
	private static final int BUTTON_X = 342;
	private static final int BUTTON_Y = 236;
	private static final int BUTTON_WIDTH = 118;
	private static final int BUTTON_HEIGHT = 19;
	private static final String CHECK = ".....X .....X .X..X. .XXXX. ..XX..";

	private final Sheet sheet;

	Panel(Frame frame) {
		sheet = new Sheet(frame, LEFT - 2, 174, 460, 94);
	}

	/** {@code token} is whether the discount token is ticked, {@code hovered} whether the mouse is on the button. */
	void paint(Offer offer, int silver, boolean token, boolean hovered) {
		boolean ready = offer.left() > 0 && offer.affordable(silver);
		sheet.paint(on -> shapes(on, offer, token, ready, hovered));
		sheet.center(PixelFont.BOLD, offer.kind(), 45, 177, 9, Colors.TEXT);
		describe(offer);
		compare(offer);
		bill(offer);
		if (offer.saving() > 0) {
			sheet.print(PixelFont.NORMAL, "할인 증표 쓰기", 355, 220, LINE, Colors.SOFT);
			sheet.right(PixelFont.BOLD, "−" + offer.saving(), 460, 220, LINE, Colors.GREEN);
		}
		sheet.center(PixelFont.BOLD, hint(offer, silver), BUTTON_X + BUTTON_WIDTH / 2., BUTTON_Y + 4.5, LINE,
				ready ? 0xFFFFF3D9 : offer.left() > 0 ? Colors.RED : Colors.DIM);
	}

	private static void shapes(Pixels on, Offer offer, boolean token, boolean ready, boolean hovered) {
		on.cut(LEFT, TOP, 456, BOTTOM - TOP, Colors.INK);
		on.cut(20, 176, 50, 11, Colors.INK);
		for (int[] drip : DRIPS) {
			on.fill(LEFT + drip[0], BOTTOM, drip[1], drip[2], Colors.INK);
		}
		on.outline(2, Colors.BONE);
		on.fill(172, 194, 1, 60, FIELD);
		on.fill(334, 194, 1, 60, FIELD);
		for (int i = 0; i < 6 && offer.tier() > 0; i++) {
			on.fill(136 + i * 5, 196, 4, 3, i < offer.tier() ? offer.color() : FIELD);
		}
		int rim = ready ? Colors.GOLD : 0xFF5A4A48;
		on.fill(BUTTON_X - 1, BUTTON_Y + 1, BUTTON_WIDTH + 2, BUTTON_HEIGHT - 2, rim);
		on.fill(BUTTON_X + 1, BUTTON_Y - 1, BUTTON_WIDTH - 2, BUTTON_HEIGHT + 2, rim);
		on.fill(BUTTON_X, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT, rim);
		on.cut(BUTTON_X, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT, !ready ? 0xFF241419 : hovered ? 0xFF8E3526 : 0xFF7A2B1F);
		if (ready) {
			on.fill(BUTTON_X + 1, BUTTON_Y + 1, BUTTON_WIDTH - 2, 1, 0xFFB8533A);
		}
		if (offer.saving() > 0) {
			on.cut(343, 222, 9, 9, token ? Colors.GOLD : Colors.DIM);
			on.fill(344, 223, 7, 7, token ? 0xFF4A2B2A : 0xFF1C0F14);
			if (token) {
				on.stamp(CHECK, Colors.GOLD, 344, 224);
			}
		}
	}

	private void describe(Offer offer) {
		double end = sheet.print(PixelFont.BOLD, offer.name(), 20, FIRST_LINE, LINE, offer.color());
		if (!offer.tag().isEmpty()) {
			sheet.print(PixelFont.NORMAL, offer.tag(), end + 2 * sheet.width(PixelFont.NORMAL, " "), FIRST_LINE, LINE, Colors.DIM);
		}
		double y = FIRST_LINE + LINE + 2;
		for (Offer.Text text : offer.texts()) {
			y = 2 + sheet.paragraph(PixelFont.NORMAL, text.head(), Offer.AQUA, text.text(), 20, y, 148, LINE, BOTTOM, Colors.SOFT);
		}
	}

	private void compare(Offer offer) {
		sheet.print(PixelFont.NORMAL, offer.versus(), 180, FIRST_LINE, LINE, Colors.DIM);
		double y = FIRST_LINE + LINE + 2;
		for (Offer.Row row : offer.rows()) {
			double end = sheet.print(PixelFont.NORMAL, row.name(), 180, y, LINE, Colors.SOFT);
			if (row.was().isEmpty()) {
				sheet.right(PixelFont.BOLD, row.now(), COMPARE_RIGHT, y, LINE, row.color());
			} else {
				double now = sheet.width(PixelFont.BOLD, row.now()) + GAP + sheet.width(PixelFont.NORMAL, "→");
				double was = COMPARE_RIGHT - now - GAP;
				// What does not fit on one line goes on below.
				boolean fits = was - sheet.width(PixelFont.NORMAL, row.was()) >= end + GAP;
				sheet.right(PixelFont.NORMAL, row.was(), fits ? was : COMPARE_RIGHT, y, LINE, Colors.SOFT);
				y += fits ? 0 : LINE + 1;
				sheet.print(PixelFont.NORMAL, "→", COMPARE_RIGHT - now, y, LINE, Colors.DIM);
				sheet.right(PixelFont.BOLD, row.now(), COMPARE_RIGHT, y, LINE, row.color());
			}
			y += LINE + 1;
		}
	}

	private void bill(Offer offer) {
		double y = FIRST_LINE;
		for (Offer.Bill bill : offer.bill()) {
			sheet.print(PixelFont.NORMAL, bill.name(), BUTTON_X, y, LINE, Colors.SOFT);
			double x = sheet.right(PixelFont.BOLD, bill.amount(), 460, y, LINE, bill.color());
			if (!bill.before().isEmpty()) {
				double from = sheet.right(PixelFont.NORMAL, bill.before(), x - GAP, y, LINE, Colors.DIM);
				sheet.strike(from, x - GAP, y + 5, Colors.DIM);
			}
			y += LINE + 1;
		}
	}

	/** What the button says. */
	private static String hint(Offer offer, int silver) {
		if (offer.left() <= 0) {
			return "팔림";
		}
		if (offer.blocked() != null) {
			return offer.blocked().equals("THROWN") ? "삼지창이 없어요" : "더 들 수 없어요";
		}
		return silver < offer.cost() ? "은화가 " + (offer.cost() - silver) + " 모자라요" : offer.cost() + "은화로 " + offer.verb();
	}

	static boolean onButton(double x, double y) {
		return x >= BUTTON_X - 1 && x < BUTTON_X + BUTTON_WIDTH + 1 && y >= BUTTON_Y - 1 && y < BUTTON_Y + BUTTON_HEIGHT + 1;
	}

	static boolean onToken(double x, double y) {
		return x >= BUTTON_X - 1 && x < 462 && y >= 219 && y < 233;
	}

	void draw(Stage stage, double opened) {
		Fittings.slide(stage, sheet, Opening.part(opened, Opening.PANEL, .26), 0, 100, .7);
	}
}
