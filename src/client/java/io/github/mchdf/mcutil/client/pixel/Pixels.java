package io.github.mchdf.mcutil.client.pixel;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Map;

/**
 * A small canvas drawn pixel by pixel in memory, one pixel for one GUI pixel. The dungeon's screens are pixel art
 * that moves, so they are drawn here the way they were designed and then put on screen as one texture each (see
 * {@code gui.Canvas}). Nothing in this package touches the game, which lets the drawings be looked at without it.
 *
 * <p>Colours are ARGB and not premultiplied. Everything drawn goes through the origin, the clip and {@link #alpha},
 * in that order; {@link #save} and {@link #restore} keep and bring back all three.
 */
public final class Pixels {
	/** How finely the colours across an arc's line are worked out, in steps to a pixel. */
	private static final int RING_STEPS = 16;

	public final int width;
	public final int height;
	/** The pixels, row by row. */
	public final int[] argb;

	/** Multiplies the alpha of everything drawn. */
	public double alpha = 1;
	/** Adds light instead of covering: the design's {@code lighter}. */
	public boolean additive;

	private int originX;
	private int originY;
	private int clipLeft;
	private int clipTop;
	private int clipRight;
	private int clipBottom;
	private final Deque<Object[]> saved = new ArrayDeque<>();

	public Pixels(int width, int height) {
		this.width = width;
		this.height = height;
		this.argb = new int[width * height];
		clipRight = width;
		clipBottom = height;
	}

	/** Empties the canvas and puts origin, clip and alpha back to the start. */
	public void clear() {
		Arrays.fill(argb, 0);
		originX = originY = clipLeft = clipTop = 0;
		clipRight = width;
		clipBottom = height;
		alpha = 1;
		additive = false;
		saved.clear();
	}

	public void save() {
		saved.push(new Object[] {originX, originY, clipLeft, clipTop, clipRight, clipBottom, alpha, additive});
	}

	public void restore() {
		Object[] state = saved.pop();
		originX = (int) state[0];
		originY = (int) state[1];
		clipLeft = (int) state[2];
		clipTop = (int) state[3];
		clipRight = (int) state[4];
		clipBottom = (int) state[5];
		alpha = (double) state[6];
		additive = (boolean) state[7];
	}

	/** Moves the origin by this much. */
	public void translate(int x, int y) {
		originX += x;
		originY += y;
	}

	/** Lets only this rectangle through, inside whatever the clip was already. */
	public void clip(int x, int y, int w, int h) {
		clipLeft = Math.max(clipLeft, x + originX);
		clipTop = Math.max(clipTop, y + originY);
		clipRight = Math.min(clipRight, x + originX + w);
		clipBottom = Math.min(clipBottom, y + originY + h);
	}

	// ---- single pixels ------------------------------------------------------------------------------------

	/** The pixel on the canvas, 0 outside. */
	public int get(int x, int y) {
		x += originX;
		y += originY;
		return x < 0 || y < 0 || x >= width || y >= height ? 0 : argb[y * width + x];
	}

	/** Lays the colour over the pixel. */
	public void dot(int x, int y, int color) {
		x += originX;
		y += originY;
		if (x >= clipLeft && y >= clipTop && x < clipRight && y < clipBottom) {
			blend(y * width + x, color, alpha);
		}
	}

	/** Puts the colour in place of the pixel, alpha and all; clip and origin count, {@link #alpha} does not. */
	public void set(int x, int y, int color) {
		x += originX;
		y += originY;
		if (x >= clipLeft && y >= clipTop && x < clipRight && y < clipBottom) {
			argb[y * width + x] = color;
		}
	}

	private void blend(int at, int color, double fade) {
		int a = color >>> 24;
		if (fade < 1) {
			a = (int) (a * Math.max(0, fade) + 0.5);
		}
		if (a <= 0) {
			return;
		}
		int below = argb[at];
		int under = below >>> 24;
		if (additive) {
			int r = Math.min(255, (below >> 16 & 0xFF) * under / 255 + (color >> 16 & 0xFF) * a / 255);
			int g = Math.min(255, (below >> 8 & 0xFF) * under / 255 + (color >> 8 & 0xFF) * a / 255);
			int b = Math.min(255, (below & 0xFF) * under / 255 + (color & 0xFF) * a / 255);
			int out = Math.max(under, Math.max(r, Math.max(g, b)));
			if (out > 0) {
				argb[at] = out << 24 | Math.min(255, r * 255 / out) << 16 | Math.min(255, g * 255 / out) << 8 | Math.min(255, b * 255 / out);
			}
			return;
		}
		if (a >= 255 || under == 0) {
			argb[at] = a << 24 | color & 0xFFFFFF;
			return;
		}
		int keep = under * (255 - a) / 255;
		int out = a + keep;
		int r = ((color >> 16 & 0xFF) * a + (below >> 16 & 0xFF) * keep) / out;
		int g = ((color >> 8 & 0xFF) * a + (below >> 8 & 0xFF) * keep) / out;
		int b = ((color & 0xFF) * a + (below & 0xFF) * keep) / out;
		argb[at] = out << 24 | r << 16 | g << 8 | b;
	}

	// ---- shapes -------------------------------------------------------------------------------------------

	public void fill(int x, int y, int w, int h, int color) {
		int left = Math.max(clipLeft, x + originX);
		int top = Math.max(clipTop, y + originY);
		int right = Math.min(clipRight, x + originX + w);
		int bottom = Math.min(clipBottom, y + originY + h);
		for (int j = top; j < bottom; j++) {
			for (int i = left; i < right; i++) {
				blend(j * width + i, color, alpha);
			}
		}
	}

	/** A filled rectangle without its four corner pixels. */
	public void cut(int x, int y, int w, int h, int color) {
		fill(x + 1, y, w - 2, 1, color);
		fill(x, y + 1, w, h - 2, color);
		fill(x + 1, y + h - 1, w - 2, 1, color);
	}

	/** Only the edge of a rectangle, one pixel thick, inside it. */
	public void frame(int x, int y, int w, int h, int color) {
		fill(x, y, w, 1, color);
		fill(x, y + h - 1, w, 1, color);
		fill(x, y + 1, 1, h - 2, color);
		fill(x + w - 1, y + 1, 1, h - 2, color);
	}

	/** Takes everything away inside the rectangle. */
	public void erase(int x, int y, int w, int h) {
		for (int j = 0; j < h; j++) {
			for (int i = 0; i < w; i++) {
				set(x + i, y + j, 0);
			}
		}
	}

	/** A filled circle around a corner between pixels, {@code r} pixels in each direction. */
	public void disc(int cx, int cy, int r, int color) {
		for (int y = -r; y < r; y++) {
			int half = (int) Math.round(Math.sqrt(r * r - (y + .5) * (y + .5)));
			fill(cx - half, cy + y, half * 2, 1, color);
		}
	}

	/**
	 * Part of a ring around a corner between pixels, {@code thick} pixels wide with soft edges, clockwise from the angle
	 * {@code from} to {@code to} in radians; 0 is to the right.
	 */
	public void arc(double cx, double cy, double r, double from, double to, double thick, int color) {
		arc(cx, cy, r, from, to, thick, 0, color);
	}

	/** The same with a shine around it, as wide as a canvas's {@code shadowBlur} of {@code shine} pixels. */
	public void arc(double cx, double cy, double r, double from, double to, double thick, double shine, int color) {
		double reach = Math.max(thick / 2 + 1, shine * 1.25);
		double turn = Math.PI * 2;
		boolean whole = to - from >= turn;
		int[] colors = ring(reach, thick, shine, color);
		double hole = Math.max(0, r - reach);
		for (int y = (int) Math.floor(cy - r - reach); y <= cy + r + reach; y++) {
			double dy = y + .5 - cy;
			double empty = hole > Math.abs(dy) ? Math.sqrt(hole * hole - dy * dy) : 0;
			for (int x = (int) Math.floor(cx - r - reach); x <= cx + r + reach; x++) {
				double dx = x + .5 - cx;
				if (dx > -empty && dx < empty - 1) {
					x = (int) Math.floor(cx + empty - 1);
					continue;
				}
				int at = (int) (Math.abs(Math.sqrt(dx * dx + dy * dy) - r) * RING_STEPS);
				if (at >= colors.length || colors[at] == 0) {
					continue;
				}
				double angle = whole ? 0 : Math.atan2(dy, dx) - from;
				if (whole || angle - turn * Math.floor(angle / turn) <= to - from) {
					dot(x, y, colors[at]);
				}
			}
		}
	}

	/** The colours of an arc from the middle of its line outwards, {@link #RING_STEPS} to a pixel; 0 where nothing is seen. */
	private static int[] ring(double reach, double thick, double shine, int color) {
		double sigma = shine / 2;
		double strength = shine > 0 ? Math.min(1, thick / (sigma * Math.sqrt(Math.PI * 2))) : 0;
		int[] colors = new int[(int) (reach * RING_STEPS)];
		for (int i = 0; i < colors.length; i++) {
			double off = (i + .5) / RING_STEPS;
			double there = Math.clamp(thick / 2 + .5 - off, 0, 1);
			if (strength > 0) {
				there = 1 - (1 - there) * (1 - strength * Math.exp(-off * off / (2 * sigma * sigma)));
			}
			int c = Colors.alpha(color, there);
			colors[i] = c >>> 24 < 2 ? 0 : c;
		}
		return colors;
	}

	/** A line one pixel thick, ends included. */
	public void line(int x0, int y0, int x1, int y1, int color) {
		int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
		for (int i = 0; i <= steps; i++) {
			double t = steps == 0 ? 0 : (double) i / steps;
			dot((int) Math.round(x0 + (x1 - x0) * t), (int) Math.round(y0 + (y1 - y0) * t), color);
		}
	}

	/** Colour over the rectangle from {@code top} to {@code bottom}. */
	public void gradientDown(int x, int y, int w, int h, int top, int bottom) {
		for (int j = 0; j < h; j++) {
			fill(x, y + j, w, 1, Colors.mix(top, bottom, (j + .5) / h));
		}
	}

	/** Colour over the rectangle from {@code left} to {@code right}. */
	public void gradientRight(int x, int y, int w, int h, int left, int right) {
		for (int i = 0; i < w; i++) {
			fill(x + i, y, 1, h, Colors.mix(left, right, (i + .5) / w));
		}
	}

	/** Light around a point: {@code color} in the middle, gone at {@code r}. {@code bend} 1 falls evenly, 2 faster. */
	public void glow(double cx, double cy, double rx, double ry, int color, double bend) {
		for (int y = (int) Math.floor(cy - ry); y <= cy + ry; y++) {
			for (int x = (int) Math.floor(cx - rx); x <= cx + rx; x++) {
				double dx = (x + .5 - cx) / rx;
				double dy = (y + .5 - cy) / ry;
				double far = Math.sqrt(dx * dx + dy * dy);
				if (far < 1) {
					dot(x, y, Colors.alpha(color, Math.pow(1 - far, bend)));
				}
			}
		}
	}

	// ---- pictures -----------------------------------------------------------------------------------------

	public void image(Image image, int x, int y) {
		image(image, 0, 0, image.width(), image.height(), x, y, image.width(), image.height());
	}

	/** The part {@code sx sy sw sh} of the picture, stretched to {@code w} by {@code h} without smoothing. */
	public void image(Image image, int sx, int sy, int sw, int sh, int x, int y, int w, int h) {
		image(image, sx, sy, sw, sh, x, y, w, h, 0xFFFFFFFF);
	}

	/** The same, each channel multiplied by {@code tint}. A negative {@code w} or {@code h} mirrors it in place. */
	public void image(Image image, int sx, int sy, int sw, int sh, int x, int y, int w, int h, int tint) {
		int wide = Math.abs(w);
		int high = Math.abs(h);
		for (int j = Math.max(0, clipTop - originY - y); j < high && y + originY + j < clipBottom; j++) {
			int v = sy + (h < 0 ? high - 1 - j : j) * sh / high;
			for (int i = Math.max(0, clipLeft - originX - x); i < wide && x + originX + i < clipRight; i++) {
				int color = image.at(sx + (w < 0 ? wide - 1 - i : i) * sw / wide, v);
				if (color >>> 24 != 0) {
					blend((y + originY + j) * width + x + originX + i, tint == 0xFFFFFFFF ? color : tint(color, tint), alpha);
				}
			}
		}
	}

	/** Another canvas laid over this one. */
	public void draw(Pixels other, int x, int y) {
		image(new Image(other.width, other.height, other.argb), x, y);
	}

	/** Each channel of one colour times the other. */
	public static int tint(int color, int tint) {
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			out |= (color >>> shift & 0xFF) * (tint >>> shift & 0xFF) / 255 << shift;
		}
		return out;
	}

	/** Pixel art as text: rows parted by blanks, one letter per pixel, looked up in the palette; others stay empty. */
	public void art(String rows, Map<Character, Integer> palette, int x, int y) {
		int row = 0;
		for (String line : rows.split(" ")) {
			for (int i = 0; i < line.length(); i++) {
				Integer color = palette.get(line.charAt(i));
				if (color != null) {
					dot(x + i, y + row, color);
				}
			}
			row++;
		}
	}

	/** Pixel art in one colour: every {@code X} is a pixel. */
	public void stamp(String rows, int color, int x, int y) {
		art(rows, Map.of('X', color), x, y);
	}

	// ---- text ---------------------------------------------------------------------------------------------

	/** Text with its left end at {@code x} and standing on the line {@code y}. Returns where it ends. */
	public int text(PixelFont font, String text, int x, int y, int color) {
		return font.draw(this, text, x, y, 1, color);
	}

	/** Text enlarged {@code scale} times. */
	public int text(PixelFont font, String text, int x, int y, int scale, int color) {
		return font.draw(this, text, x, y, scale, color);
	}

	/** Text around the middle {@code x}. */
	public void centered(PixelFont font, String text, int x, int y, int color) {
		font.draw(this, text, x - font.width(text) / 2, y, 1, color);
	}

	/** Text ending at {@code x}. */
	public void right(PixelFont font, String text, int x, int y, int color) {
		font.draw(this, text, x - font.width(text), y, 1, color);
	}

	// ---- whole canvas -------------------------------------------------------------------------------------

	/**
	 * Draws a line of this colour around everything on the canvas so far, {@code thick} pixels wide and outside of
	 * it, one step at a time as the designs do it. Pixels fainter than half do not count as drawn.
	 */
	public void outline(int thick, int color) {
		for (int n = 0; n < thick; n++) {
			int[] before = argb.clone();
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					if (before[y * width + x] >>> 24 < 128 && (solid(before, x + 1, y) || solid(before, x - 1, y)
							|| solid(before, x, y + 1) || solid(before, x, y - 1))) {
						argb[y * width + x] = color;
					}
				}
			}
		}
	}

	private boolean solid(int[] from, int x, int y) {
		return x >= 0 && y >= 0 && x < width && y < height && from[y * width + x] >>> 24 >= 128;
	}
}
