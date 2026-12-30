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
	private @Nullable Target far;
	private @Nullable Target room;
	private @Nullable Target roomDepth;
	private @Nullable Target kept;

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

	/** Light behind the lens; few effects need it. */
	Target far() {
		if (far == null) {
			far = Target.of("far light", Pipelines.HDR, width, height);
		}
		return far;
	}

	/** The room behind the lens as the game draws it, before it becomes light. */
	Target room() {
		if (room == null) {
			room = Target.of("room", GpuFormat.RGBA8_UNORM, width, height);
		}
		return room;
	}

	Target roomDepth() {
		if (roomDepth == null) {
			roomDepth = Target.of("room depth", GpuFormat.D32_FLOAT, width, height);
		}
		return roomDepth;
	}

	/** The picture from before a tear; only one effect needs it. */
	Target kept() {
		if (kept == null) {
			kept = Target.of("kept picture", GpuFormat.RGBA8_UNORM, width, height);
		}
		return kept;
	}

	void close() {
		worldDepth.close();
		light.close();
		picture.close();
		for (Target target : bloom) {
			target.close();
		}
		for (Target target : new Target[] {far, room, roomDepth, kept}) {
			if (target != null) {
				target.close();
			}
		}
	}
}
