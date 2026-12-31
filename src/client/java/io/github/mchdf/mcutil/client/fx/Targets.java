package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.jspecify.annotations.Nullable;

/** The textures the engine draws into, as large as the game's picture. They exist only while effects are played and a little longer. */
final class Targets {
	/** A texture that can be drawn into, copied to and read. */
	record Target(GpuTexture texture, GpuTextureView view) {
		static Target of(String name, GpuFormat format, int width, int height) {
			GpuTexture texture = RenderSystem.getDevice().createTexture("Effects " + name,
					GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, format, width, height, 1, 1);
			return new Target(texture, RenderSystem.getDevice().createTextureView(texture));
		}

		void close() {
			view.close();
			texture.close();
		}
	}

	private static final int BLOOMS = 5;
	final int width;
	final int height;
	final Target worldDepth;
	final Target light;
	final Target picture;
	final Target[] bloom = new Target[BLOOMS];
	private @Nullable Target kept;
	private @Nullable Target packDepth;

	Targets(int width, int height) {
		this.width = width;
		this.height = height;
		worldDepth = Target.of("world depth", GpuFormat.D32_FLOAT, width, height);
		light = Target.of("light", Pipelines.HDR, width, height);
		picture = Target.of("picture", Pipelines.HDR, width, height);
		for (int i = 0; i < BLOOMS; i++) {
			bloom[i] = Target.of("bloom " + i, Pipelines.HDR, Math.max(2, width >> i + 1), Math.max(2, height >> i + 1));
		}
	}

	/** The picture from before a tear; only one effect needs it. */
	Target kept() {
		if (kept == null) {
			kept = Target.of("kept picture", GpuFormat.RGBA8_UNORM, width, height);
		}
		return kept;
	}

	/** The world's depth as a shader pack has left it. */
	Target packDepth() {
		if (packDepth == null) {
			packDepth = Target.of("shader pack's depth", GpuFormat.D32_FLOAT, width, height);
		}
		return packDepth;
	}

	void close() {
		worldDepth.close();
		light.close();
		picture.close();
		for (Target target : bloom) {
			target.close();
		}
		if (kept != null) {
			kept.close();
		}
		if (packDepth != null) {
			packDepth.close();
		}
	}
}
