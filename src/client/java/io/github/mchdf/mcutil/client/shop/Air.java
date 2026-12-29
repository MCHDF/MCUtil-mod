package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Colors;
import java.util.ArrayList;
import java.util.List;

/** What floats and flies in front of the stall: dust in the lantern light, sparks, puffs of smoke and the coins one pays with. */
final class Air {
	private static final int DUST = 18;
	private static final int SMOKE_NEW = 0xFFF1E6D3;
	private static final int SMOKE_OLD = 0xFFA8957F;
	/** How wide a turning coin looks, one after the other. */
	private static final int[] COIN_WIDTHS = {5, 3, 1, 3};

	private enum Kind {
		SPARK, PUFF, COIN
	}

	/** {@code x y} is where it begins; {@code dx dy} its way, or for a coin where it lands. {@code size} is a coin's height of flight. */
	private record Bit(Kind kind, double at, double life, double x, double y, double dx, double dy, int color, double size) {
	}

	private final List<Bit> bits = new ArrayList<>();

	void clear() {
		bits.clear();
	}

	void spark(double at, double life, double x, double y, double dx, double dy, int color) {
		bits.add(new Bit(Kind.SPARK, at, life, x, y, dx, dy, color, 0));
	}

	void puff(double at, double life, double x, double y, double dx, double dy, double size) {
		bits.add(new Bit(Kind.PUFF, at, life, x, y, dx, dy, 0, size));
	}

	void coin(double at, double life, double x, double y, double toX, double toY, double height) {
		bits.add(new Bit(Kind.COIN, at, life, x, y, toX, toY, 0, height));
	}

	void step(double time) {
		bits.removeIf(bit -> time >= bit.at + bit.life);
	}

	/** {@code opened} is the time since the window opened: no dust before its lantern burns. */
	void draw(Stage stage, Frame frame, double time, double opened) {
		dust(stage, frame, time, opened);
		for (Bit bit : bits) {
			double u = (time - bit.at) / bit.life;
			if (u >= 0) {
				switch (bit.kind) {
					case SPARK -> spark(stage, frame, bit, u);
					case PUFF -> puff(stage, frame, bit, u);
					case COIN -> coin(stage, frame, bit, u);
				}
			}
		}
	}

	private static void dust(Stage stage, Frame frame, double time, double opened) {
		for (int i = 0; i < DUST; i++) {
			int lamp = i % 2;
			double x = Backdrop.LAMP_X[lamp] + Math.sin(time * .23 + i * 2.1) * (16 + i * 2.2);
			double y = 40 + (i * 23.7 + time * (2.2 + i % 4 * .8)) % 76;
			double near = 1 - Math.hypot(x - Backdrop.LAMP_X[lamp], y - 52) / 62;
			if (near > .05 && opened > Opening.LAMPS[lamp] + .3) {
				dot(stage, frame, x, y, 1, 1, 0xFFFFD696, near * .55 * (.6 + .4 * Math.sin(time * 1.7 + i)));
			}
		}
	}

	private static void spark(Stage stage, Frame frame, Bit bit, double u) {
		double x = bit.x + bit.dx * u * .6;
		double y = bit.y + bit.dy * u * .6;
		double alpha = 1 - u * u;
		dot(stage, frame, x, y, 1, 1, 0xFFFFFFFF, alpha);
		if (u < .6) {
			dot(stage, frame, x - 1, y, 3, 1, bit.color, alpha);
			dot(stage, frame, x, y - 1, 1, 3, bit.color, alpha);
		}
	}

	private static void puff(Stage stage, Frame frame, Bit bit, double u) {
		int size = Math.max(1, (int) Math.round(bit.size * (1 - u * .6)));
		dot(stage, frame, bit.x + bit.dx * u * .6 - size / 2., bit.y + bit.dy * u * .6 - size / 2., size, size,
				u < .35 ? SMOKE_NEW : SMOKE_OLD, (1 - u) * .8);
	}

	private static void coin(Stage stage, Frame frame, Bit bit, double u) {
		double way = u * u * (3 - 2 * u);
		double x = bit.x + (bit.dx - bit.x) * way;
		double y = bit.y + (bit.dy - bit.y) * way - Math.sin(u * Math.PI) * bit.size;
		int width = COIN_WIDTHS[(int) (u * 14) % COIN_WIDTHS.length];
		dot(stage, frame, x - width / 2, y - 2, width, 5, 0xFF98A3B1, 1);
		if (width > 1) {
			dot(stage, frame, x - width / 2, y - 1, width - 1, 3, 0xFFEEF3F8, 1);
			dot(stage, frame, x, y, 1, 1, 0xFF7D8794, 1);
		}
	}

	private static void dot(Stage stage, Frame frame, double x, double y, int w, int h, int color, double alpha) {
		int left = frame.x(Math.round(x));
		int top = frame.y(Math.round(y));
		stage.fill(left, top, frame.x(Math.round(x) + w) - left, frame.y(Math.round(y) + h) - top, Colors.alpha(color, alpha));
	}
}
