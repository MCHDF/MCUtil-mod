package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Pixels;

/** One of the window's drawings, which a {@link Stage} shows. */
public final class Picture {
	public final Pixels pixels;
	/** Goes up whenever the drawing changed, so the stage knows when to take it in again. */
	private int version;

	Picture(int width, int height) {
		pixels = new Pixels(width, height);
	}

	public int version() {
		return version;
	}

	/** Empties the drawing for the next one. */
	Pixels redraw() {
		version++;
		pixels.clear();
		return pixels;
	}
}
