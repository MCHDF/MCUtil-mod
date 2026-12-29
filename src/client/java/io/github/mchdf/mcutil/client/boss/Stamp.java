package io.github.mchdf.mcutil.client.boss;

/** A few pixels as text: rows parted by blanks, one letter per pixel; a letter without a colour stays empty. */
final class Stamp {
	private static final int HOLE = -1;

	private final int width;
	private final int height;
	private final int[] rgb;

	private Stamp(int width, int height, int[] rgb) {
		this.width = width;
		this.height = height;
		this.rgb = rgb;
	}

	/** {@code palette} is a letter, its colour, the next letter and so on. */
	static Stamp of(String text, int... palette) {
		String[] rows = text.split(" ");
		int width = rows[0].length();
		int[] rgb = new int[width * rows.length];
		for (int i = 0; i < rgb.length; i++) {
			rgb[i] = HOLE;
			for (int p = 0; p < palette.length; p += 2) {
				if (rows[i / width].charAt(i % width) == palette[p]) {
					rgb[i] = palette[p + 1];
				}
			}
		}
		return new Stamp(width, rows.length, rgb);
	}

	/** Whether the pixel is drawn; also false outside. */
	boolean has(int x, int y) {
		return x >= 0 && y >= 0 && x < width && y < height && rgb[y * width + x] != HOLE;
	}

	void draw(Sheet on, int x, int y) {
		draw(on, x, y, false);
	}

	void draw(Sheet on, int x, int y, boolean mirrored) {
		for (int j = 0; j < height; j++) {
			for (int i = 0; i < width; i++) {
				int color = rgb[j * width + (mirrored ? width - 1 - i : i)];
				if (color != HOLE) {
					on.dot(x + i, y + j, color);
				}
			}
		}
	}
}
