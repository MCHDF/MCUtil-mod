package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;

/** A texture that can be drawn into, copied to and read. */
public record Target(GpuTexture texture, GpuTextureView view) {
	/** Light, which may be brighter than any screen. */
	public static final GpuFormat HDR = GpuFormat.RGBA16_FLOAT;

	public static Target of(String name, GpuFormat format, int width, int height) {
		return of(name, format, width, height, 1);
	}

	/** One that has {@code levels} sizes, each half as large as the one before; {@link #level} is what one of them is drawn into. */
	public static Target of(String name, GpuFormat format, int width, int height, int levels) {
		GpuTexture texture = RenderSystem.getDevice().createTexture("Effects " + name,
				GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, format, width, height, 1, levels);
		return new Target(texture, RenderSystem.getDevice().createTextureView(texture));
	}

	/** One of its sizes alone, to be closed before the texture is. */
	public GpuTextureView level(int level) {
		return RenderSystem.getDevice().createTextureView(texture, level, 1);
	}

	public void close() {
		view.close();
		texture.close();
	}
}
