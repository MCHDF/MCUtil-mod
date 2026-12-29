package io.github.mchdf.mcutil.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * A {@link Pixels} drawing on screen: {@link #paint} redraws it and {@link #draw} places it, one of its pixels on
 * one GUI pixel. Paint only when the picture changes, or every frame while it moves.
 */
public final class Canvas {
	private final Identifier id;
	private Pixels pixels;
	private DynamicTexture texture;

	/** {@code name} is unique among all canvases. */
	public Canvas(String name, int width, int height) {
		id = MCUtil.id("canvas/" + name);
		pixels = new Pixels(width, height);
	}

	public int width() {
		return pixels.width;
	}

	public int height() {
		return pixels.height;
	}

	/** Gives the canvas another size, for one that follows the window. It is empty afterwards. */
	public void resize(int width, int height) {
		if (width != pixels.width || height != pixels.height) {
			close();
			pixels = new Pixels(width, height);
		}
	}

	/** Empties the canvas, lets {@code painter} draw on it and hands the result to the graphics card. */
	public void paint(Consumer<Pixels> painter) {
		pixels.clear();
		painter.accept(pixels);
		if (texture == null) {
			texture = new DynamicTexture(id::toString, new NativeImage(pixels.width, pixels.height, false));
			Minecraft.getInstance().getTextureManager().register(id, texture);
		}
		NativeImage image = texture.getPixels();
		for (int y = 0; y < pixels.height; y++) {
			for (int x = 0; x < pixels.width; x++) {
				image.setPixel(x, y, pixels.argb[y * pixels.width + x]);
			}
		}
		texture.upload();
	}

	public void draw(GuiGraphicsExtractor graphics, int x, int y) {
		draw(graphics, x, y, 1);
	}

	/** Places the picture, faded to {@code alpha}. Does nothing before the first {@link #paint}. */
	public void draw(GuiGraphicsExtractor graphics, int x, int y, double alpha) {
		if (texture != null && alpha > 0) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, pixels.width, pixels.height, pixels.width, pixels.height,
					ARGB.white((float) Math.min(1, alpha)));
		}
	}

	/**
	 * Places a canvas that has {@code scale} pixels to a GUI pixel, for drawings as fine as the screen itself: letters
	 * and pictures between the lines of the GUI's grid stay sharp when {@code scale} is the GUI scale.
	 */
	public void drawFine(GuiGraphicsExtractor graphics, double x, double y, int scale, double alpha) {
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) x, (float) y);
		graphics.pose().scale(1f / scale);
		draw(graphics, 0, 0, alpha);
		graphics.pose().popMatrix();
	}

	/** Frees the texture. The canvas can be painted again afterwards. */
	public void close() {
		if (texture != null) {
			Minecraft.getInstance().getTextureManager().release(id);
			texture = null;
		}
	}
}
