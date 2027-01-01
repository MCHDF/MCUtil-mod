package io.github.mchdf.mcutil.client.fx;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.jspecify.annotations.Nullable;

/** The corners of a picture on their way to the graphics card; it grows as needed. */
public final class Vertices {
	private static final int SMALLEST = 1 << 18;
	private @Nullable MappableRingBuffer ring;

	/** Brings the batches over and says where each of them lies; one without corners lies nowhere. */
	public @Nullable GpuBufferSlice[] upload(Batch... batches) {
		int bytes = 0;
		for (Batch batch : batches) {
			bytes += batch.bytes();
		}
		GpuBufferSlice[] slices = new GpuBufferSlice[batches.length];
		if (bytes == 0) {
			return slices;
		}
		if (ring == null || ring.size() < bytes) {
			if (ring != null) {
				ring.close();
			}
			ring = new MappableRingBuffer(() -> "Effect vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE,
					Math.max(SMALLEST, Integer.highestOneBit(bytes) * 2));
		}
		GpuBuffer buffer = ring.currentBuffer();
		int at = 0;
		try (GpuBufferSlice.MappedView view = buffer.map(0, bytes, false, true)) {
			for (int i = 0; i < batches.length; i++) {
				batches[i].copyTo(view.data(), at);
				slices[i] = buffer.slice(at, batches[i].bytes());
				at += batches[i].bytes();
			}
		}
		return slices;
	}

	/** To be called once the picture is finished; the next one gets another piece of memory. */
	public void rotate() {
		if (ring != null) {
			ring.rotate();
		}
	}

	/** Gives back the memory. */
	public void close() {
		if (ring != null) {
			ring.close();
			ring = null;
		}
	}
}
