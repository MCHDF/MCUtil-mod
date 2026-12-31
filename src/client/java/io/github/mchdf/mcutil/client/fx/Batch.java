package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;

/** Corners gathered for one draw call, as plain numbers. It keeps its memory from picture to picture. */
public final class Batch {
	private static final int MAX_VERTICES = 4 * 60_000;
	private final int stride;
	private ByteBuffer data;

	public Batch(int floats) {
		stride = floats * Float.BYTES;
		data = MemoryUtil.memAlloc(stride * 4 * 128);
	}

	public void clear() {
		data.clear();
	}

	/** Makes room for one more quad, or says that there are already far too many. */
	public boolean room() {
		if (data.position() + stride * 4 <= data.capacity()) {
			return true;
		}
		if (vertices() >= MAX_VERTICES) {
			return false;
		}
		data = MemoryUtil.memRealloc(data, data.capacity() * 2);
		return true;
	}

	public Batch put(double value) {
		data.putFloat((float) value);
		return this;
	}

	public int vertices() {
		return data.position() / stride;
	}

	int bytes() {
		return data.position();
	}

	/** Puts it on the graphics card for good, for something that never changes, and gives back the memory here; it cannot be used again. */
	public GpuBuffer toBuffer(String name) {
		data.flip();
		GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> name, GpuBuffer.USAGE_VERTEX, data);
		close();
		return buffer;
	}

	/** Gives back the memory; it cannot be used again. */
	public void close() {
		MemoryUtil.memFree(data);
	}

	void copyTo(ByteBuffer to, int at) {
		MemoryUtil.memCopy(MemoryUtil.memAddress0(data), MemoryUtil.memAddress0(to) + at, bytes());
	}
}
