package io.github.mchdf.mcutil.client.fx;

import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.Pixels;

/** An effect that also writes something on the HUD of whoever it belongs to. */
public interface Marked extends Effect {
	/** Draws over the whole screen in GUI pixels; the crosshair is in its middle. {@link Effects#spot} finds places in the world. */
	void marks(Scene scene, View view, Pixels px);

	/** Whether the crosshair stays meanwhile. */
	default boolean crosshair() {
		return true;
	}
}
