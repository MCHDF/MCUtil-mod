package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** The price tag on a string below one place of the counter, with the sticker of a sale. */
final class PriceTag {
	private static final int WIDTH = 52;
	private static final int TOP = 138;
	private static final int HEIGHT = 50;
	private static final int STRING = 153;
	private static final int DIGIT = 6;
	private static final int PAPER = 0xFFE4D6C0;
	private static final int WORN_PAPER = 0xFF6F5F59;
	private static final int SALE_PAPER = 0xFFB3202E;
	private static final int DARK = 0xFF2A181F;
	private static final String SALE = "−30%";

	private final int place;
	private final Sheet tag;
	private final Sheet sticker;
	private final int stickerWidth;
	private boolean shown;
	private boolean onSale;
	private double stickerX;
	private double stickerY;

	PriceTag(Frame frame, int place) {
		this.place = place;
		tag = new Sheet(frame, Places.x(place) - WIDTH / 2, TOP, WIDTH, HEIGHT);
		stickerWidth = Math.max(25, 3 + (int) Math.ceil(tag.width(PixelFont.BOLD, SALE)));
		sticker = new Sheet(frame, 0, 0, stickerWidth + 2, 12);
	}

	/** {@code count} is written beside the thing where there are several, 0 to leave it out. */
	void paint(Offer offer, boolean picked, boolean poor, int count) {
		shown = offer.left() >= 0;
		onSale = offer.sale();
		if (!shown) {
			return;
		}
		int x = Places.x(place);
		boolean sold = offer.left() == 0;
		boolean die = place == Places.REROLL;
		String price = sold ? "팔림" : "" + offer.cost();
		int written = price.length() * DIGIT + 8;
		int width = die ? 42 : sold ? 26 : written + 8;
		int height = die ? 21 : 11;
		int y = picked ? 159 : 160;
		int left = Math.round(x - width / 2f);
		int line = y + (die ? 10 : 0);
		int amount = Math.round(x - written / 2f);
		tag.paint(on -> {
			on.cut(left, y, width, height, sold ? WORN_PAPER : onSale ? SALE_PAPER : PAPER);
			on.outline(1, picked ? Colors.GOLD : Colors.INK);
			on.fill(left + 1, y + height - 2, width - 2, 1, 0x38150B0F);
			string(on, x, y);
			if (!sold) {
				on.disc(amount + 2, line + 5, 3, 0xFF7D8794);
				on.disc(amount + 2, line + 5, 2, 0xFFEEF3F8);
				on.fill(amount + 1, line + 4, 1, 1, 0xFFFFFFFF);
			}
		});
		int ink = sold ? DARK : onSale ? poor ? 0xFFFFB9B4 : 0xFFFFFFFF : poor ? 0xFFA81F2A : DARK;
		if (sold) {
			tag.center(PixelFont.BOLD, price, left + width / 2., line + 1, 9, ink);
		} else {
			tag.center(PixelFont.BOLD, price, amount + 6 + (written - 4) / 2., line + 1, 9, ink);
		}
		if (die) {
			tag.center(PixelFont.NORMAL, offer.name(), x, y + 1, 9, DARK);
		}
		if (count > 0) {
			tag.right(PixelFont.NORMAL, "" + count, x + 17, Places.BASE - 8, 9, Colors.INK);
			tag.right(PixelFont.NORMAL, "" + count, x + 16, Places.BASE - 9, 9, Colors.TEXT);
		}
		if (onSale) {
			stickerX = left - 4;
			stickerY = y - 10;
			sticker.paint(on -> {
				on.cut(1, 1, stickerWidth, 10, Colors.GOLD);
				on.outline(1, Colors.INK);
			});
			sticker.center(PixelFont.BOLD, SALE, 1 + stickerWidth / 2., 2, 25 / 3., DARK);
		}
	}

	private static void string(Pixels on, int x, int y) {
		on.fill(x - 1, STRING, 1, y - 1 - STRING, Colors.SOFT);
	}

	void draw(Stage stage, double opened) {
		if (!shown) {
			return;
		}
		double u = Opening.part(opened, Opening.landing(place) + .02, .2);
		if (u > 0) {
			tag.draw(stage, 0, -9 * (1 - Opening.rise(u, 2.2)), Math.min(1, u * 2.5));
		}
		double stamp = Opening.part(opened, Opening.STAMP, .1);
		if (onSale && stamp > 0) {
			sticker.drawAt(stage, stickerX, stickerY, 2.3 - 1.3 * stamp * stamp);
		}
	}
}
