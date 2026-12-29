package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.client.shop.Picture;
import io.github.mchdf.mcutil.client.shop.Stage;

/** Puts the shop window together in memory, the way the graphics card does it in the game. */
record PixelStage(Pixels on) implements Stage {
	private interface Blend {
		void lay(int x, int y, int color);
	}

	@Override
	public void picture(Picture picture, int x, int y, int width, int height, double alpha, double light) {
		int level = (int) Math.round(255 * light);
		int tint = (int) Math.round(255 * Math.clamp(alpha, 0, 1)) << 24 | level << 16 | level << 8 | level;
		each(picture, x, y, width, height, (i, j, color) -> on.dot(i, j, Pixels.tint(color, tint)));
	}

	@Override
	public void glow(Picture picture, int x, int y, int width, int height, double strength) {
		each(picture, x, y, width, height, (i, j, color) -> {
			int below = on.get(i, j);
			int out = below & 0xFF000000;
			for (int shift = 0; shift < 24; shift += 8) {
				int under = below >> shift & 0xFF;
				double more = (color >> shift & 0xFF) * (color >>> 24) / 255. * strength;
				out |= (int) Math.min(255, Math.round(under + more * (255 - under) / 255)) << shift;
			}
			on.set(i, j, out);
		});
	}

	@Override
	public void fill(int x, int y, int width, int height, int argb) {
		on.fill(x, y, width, height, argb);
	}

	private void each(Picture picture, int x, int y, int width, int height, Blend blend) {
		Pixels from = picture.pixels;
		for (int j = Math.max(0, -y); j < height && y + j < on.height; j++) {
			int row = (int) ((j + .5) * from.height / height) * from.width;
			for (int i = Math.max(0, -x); i < width && x + i < on.width; i++) {
				blend.lay(x + i, y + j, from.argb[row + (int) ((i + .5) * from.width / width)]);
			}
		}
	}
}
