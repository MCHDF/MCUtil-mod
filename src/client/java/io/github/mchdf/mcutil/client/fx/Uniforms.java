package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.joml.Matrix4f;

/** Writes the block {@code Frame} of {@code include/frame.glsl}, in the same order. */
final class Uniforms {
	private static final int VEC4S = 1 + 1 + 1 + 8 + 8 + 3 + 1 + 1 + 1 + 3 + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 1 + 1;
	private static final int SIZE = size();
	private static final float[] NONE = new float[4];
	private final MappableRingBuffer ring = new MappableRingBuffer(() -> "Effect uniforms", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, SIZE);

	private static int size() {
		Std140SizeCalculator size = new Std140SizeCalculator().putMat4f().putMat4f();
		for (int i = 0; i < VEC4S; i++) {
			size.putVec4();
		}
		return size.get();
	}

	GpuBuffer buffer() {
		return ring.currentBuffer();
	}

	void rotate() {
		ring.rotate();
	}

	/** @param realm whether the picture is put together by a {@link Realm}, with the bloom in it already */
	void write(Frame frame, int width, int height, double time, double tunnel, boolean realm) {
		try (GpuBufferSlice.MappedView view = ring.currentBuffer().map(false, true)) {
			write(view.data(), frame, width, height, time, tunnel, realm);
		}
	}

	private static void write(ByteBuffer to, Frame frame, int width, int height, double time, double tunnel, boolean realm) {
		Sight sight = frame.sight;
		Post post = frame.post;
		Std140Builder out = Std140Builder.intoBuffer(to);
		out.putMat4f(sight.viewProj);
		out.putMat4f(new Matrix4f(sight.viewProj).invert());
		out.putVec4((float) (sight.at.x % 1024), (float) sight.at.y, (float) (sight.at.z % 1024), (float) (time % 512));
		out.putVec4(width, height, (float) width / height, post.kept ? 1 : 0);
		boolean zeroToOne = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
		out.putVec4(sight.camera.projectionMatrix.m22(), sight.camera.projectionMatrix.m32(), zeroToOne ? 1 : 2, zeroToOne ? 0 : -1);
		for (int i = 0; i < 8; i++) {
			Frame.Lamp lamp = i < frame.lamps.size() ? frame.lamps.get(i) : null;
			if (lamp == null) {
				put(out, NONE);
			} else {
				out.putVec4((float) (lamp.at().x - sight.at.x), (float) (lamp.at().y - sight.at.y), (float) (lamp.at().z - sight.at.z), (float) lamp.reach());
			}
		}
		for (int i = 0; i < 8; i++) {
			put(out, i < frame.lamps.size() ? frame.lamps.get(i).color() : Light.NONE);
		}
		three(out, post.scans);
		put(out, post.scanLight);
		put(out, post.hand);
		put(out, post.shine);
		three(out, post.shocks);
		put(out, post.hole);
		put(out, post.tear);
		put(out, post.tearLight);
		put(out, post.tint);
		put(out, post.vignette);
		put(out, post.flash);
		out.putVec4((float) post.grey, (float) post.speed, (float) post.rewind, (float) post.veins);
		out.putVec4((float) post.ice, (float) post.chroma, (float) post.slow, (float) tunnel);
		out.putVec4((float) post.holeAway, realm ? 0 : 1, (float) post.edges, 0);
	}

	private static void three(Std140Builder out, List<float[]> rows) {
		for (int i = 0; i < 3; i++) {
			put(out, i < rows.size() ? rows.get(i) : NONE);
		}
	}

	private static void put(Std140Builder out, float[] v) {
		out.putVec4(v[0], v[1], v[2], v[3]);
	}

	private static void put(Std140Builder out, Light c) {
		out.putVec4(c.r(), c.g(), c.b(), c.a());
	}
}
