package io.github.mchdf.mcutil.client.pixel;

/** A picture in memory: rows of ARGB pixels, not premultiplied. Nobody changes {@code argb} after it was read. */
public record Image(int width, int height, int[] argb) {
	/** The pixel, or 0 outside the picture. */
	public int at(int x, int y) {
		return x < 0 || y < 0 || x >= width || y >= height ? 0 : argb[y * width + x];
	}

	/** A part of the picture as one of its own. */
	public Image cut(int x, int y, int w, int h) {
		int[] out = new int[w * h];
		for (int j = 0; j < h; j++) {
			for (int i = 0; i < w; i++) {
				out[j * w + i] = at(x + i, y + j);
			}
		}
		return new Image(w, h, out);
	}
}
