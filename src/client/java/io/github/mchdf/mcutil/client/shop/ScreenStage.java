package io.github.mchdf.mcutil.client.shop;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/** Shows the window's drawings on the game's screen, each as a texture that follows its {@link Picture#version}. */
final class ScreenStage implements Stage {
	/** Every colour goes the given part of its way to full light, whatever was there. The picture is premultiplied. */
	private static final RenderPipeline GLOW = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
			.withLocation(MCUtil.id("pipeline/shop_glow"))
			.withColorTargetState(new ColorTargetState(new BlendFunction(BlendFactor.ONE_MINUS_DST_COLOR, BlendFactor.ONE, BlendFactor.ZERO, BlendFactor.ONE)))
			.build();

	private static final class Shown {
		private final Identifier id;
		private final DynamicTexture texture;
		private int version = -1;

		private Shown(Identifier id, DynamicTexture texture) {
			this.id = id;
			this.texture = texture;
		}
	}

	private final Map<Picture, Shown> shown = new IdentityHashMap<>();
	private GuiGraphicsExtractor graphics;

	/** Makes the game know how to draw light; to be called before it loads its resources. */
	static void init() {
		RenderPipelines.register(GLOW);
	}

	/** Lets {@code window} draw itself, one of its pixels on one of the screen's instead of the GUI's. */
	void draw(GuiGraphicsExtractor graphics, ShopWindow window) {
		this.graphics = graphics;
		float pixel = 1f / Minecraft.getInstance().getWindow().getGuiScale();
		graphics.pose().pushMatrix();
		graphics.pose().scale(pixel, pixel);
		window.draw(this);
		graphics.pose().popMatrix();
	}

	@Override
	public void picture(Picture picture, int x, int y, int width, int height, double alpha, double light) {
		if (alpha > 0) {
			float level = (float) light;
			blit(RenderPipelines.GUI_TEXTURED, texture(picture, false), x, y, width, height, ARGB.colorFromFloat((float) Math.min(1, alpha), level, level, level));
		}
	}

	@Override
	public void glow(Picture picture, int x, int y, int width, int height, double strength) {
		float level = (float) Math.min(1, strength);
		blit(GLOW, texture(picture, true), x, y, width, height, ARGB.colorFromFloat(1, level, level, level));
	}

	@Override
	public void fill(int x, int y, int width, int height, int argb) {
		graphics.fill(x, y, x + width, y + height, argb);
	}

	private void blit(RenderPipeline pipeline, Identifier texture, int x, int y, int width, int height, int color) {
		graphics.blit(pipeline, texture, x, y, 0, 0, width, height, 1, 1, 1, 1, color);
	}

	private Identifier texture(Picture picture, boolean premultiplied) {
		Shown shown = this.shown.computeIfAbsent(picture, ScreenStage::create);
		if (shown.version != picture.version()) {
			shown.version = picture.version();
			Pixels pixels = picture.pixels;
			NativeImage image = shown.texture.getPixels();
			for (int y = 0, i = 0; y < pixels.height; y++) {
				for (int x = 0; x < pixels.width; x++, i++) {
					image.setPixel(x, y, premultiplied ? ARGB.scaleRGB(pixels.argb[i], ARGB.alphaFloat(pixels.argb[i])) : pixels.argb[i]);
				}
			}
			shown.texture.upload();
		}
		return shown.id;
	}

	private static Shown create(Picture picture) {
		Identifier id = MCUtil.id("shop/" + System.identityHashCode(picture));
		DynamicTexture texture = new DynamicTexture(id::toString, picture.pixels.width, picture.pixels.height, false);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		return new Shown(id, texture);
	}

	/** Frees the textures. They come back with the next {@link #draw}. */
	void close() {
		for (Shown texture : shown.values()) {
			Minecraft.getInstance().getTextureManager().release(texture.id);
		}
		shown.clear();
	}
}
