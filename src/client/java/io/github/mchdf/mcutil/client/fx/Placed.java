package io.github.mchdf.mcutil.client.fx;

import io.github.mchdf.mcutil.client.gui.View;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * An effect that puts canvases of its own on the HUD of whoever it belongs to. {@link Marked} is simpler; this is for
 * marks as fine as the screen, or such that stay for long and fill only a small part of it.
 */
public interface Placed extends Effect {
	/** Paints what has changed and places it, below the chat. */
	void place(Scene scene, View view, GuiGraphicsExtractor graphics);
}
