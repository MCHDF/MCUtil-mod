package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Images;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/** The pictures of solid things, side by side in one texture, put there when they are first used. */
final class Pictures {
	private static final int CELL = 64;
	private static final int ACROSS = 8;
	private static final int SIZE = CELL * ACROSS;
	private static final Map<String, Integer> CELLS = new LinkedHashMap<>();
	private static @Nullable GpuTexture texture;
	private static @Nullable GpuTextureView view;
	private static int uploaded;

	private Pictures() {
	}

	static int cell(String picture) {
		Integer cell = CELLS.get(picture);
		if (cell == null) {
			if (CELLS.size() == ACROSS * ACROSS) {
				throw new IllegalStateException("Too many pictures on solid things, no room for " + picture);
			}
			cell = CELLS.size();
			CELLS.put(picture, cell);
		}
		return cell;
	}

	static double u(int cell, double x) {
		return (cell % ACROSS * CELL + x) / SIZE;
	}

	static double v(int cell, double y) {
		return (cell / ACROSS * CELL + y) / SIZE;
	}

	/** Brings new pictures to the graphics card. Not while a render pass is open. */
	static GpuTextureView upload() {
		if (texture == null) {
			texture = RenderSystem.getDevice().createTexture("Effect pictures", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
					GpuFormat.RGBA8_UNORM, SIZE, SIZE, 1, 1);
			view = RenderSystem.getDevice().createTextureView(texture);
		}
		CELLS.entrySet().stream().skip(uploaded).forEach(entry -> write(Images.get(entry.getKey()), entry.getValue()));
		uploaded = CELLS.size();
		return view;
	}

	private static void write(Image image, int cell) {
		ByteBuffer data = MemoryUtil.memAlloc(CELL * CELL * 4);
		try {
			for (int y = 0; y < CELL; y++) {
				for (int x = 0; x < CELL; x++) {
					int argb = image.at(x, y);
					data.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
				}
			}
			RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, data.flip(), 0, 0, cell % ACROSS * CELL, cell / ACROSS * CELL, CELL, CELL);
		} finally {
			MemoryUtil.memFree(data);
		}
	}

	/** Forgets them, because the resources changed. */
	static void forget() {
		CELLS.clear();
		uploaded = 0;
	}
}
