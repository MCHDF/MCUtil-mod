package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import io.github.mchdf.mcutil.MCUtil;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/**
 * What is built beyond the walls of a room and does not move. It is put together away from the game's own thread, once, with all
 * the light on it, and stays on the graphics card for as long as the room is open.
 */
public final class Scenery {
	private record Built(Mesh mesh, Matrix4d where) {
	}

	/** A light that is built in, which costs nothing later. */
	private record Lamp(Vec3 at, Vector3f colour, double reach) {
	}

	private final Look look;
	private final List<Built> built = new ArrayList<>();
	private final List<Lamp> lamps = new ArrayList<>();
	private final CompletableFuture<@Nullable ByteBuffer> work;
	private final Vec3 low;
	private final Vec3 high;
	private @Nullable GpuBuffer buffer;
	private int vertices;
	private boolean closed;

	/**
	 * Has it built by {@code work}, which must not touch the world. It is only ever looked at from between {@code low} and
	 * {@code high}: whatever shows its back to all of that is left out, which is about half.
	 */
	public Scenery(Look look, Vec3 low, Vec3 high, Consumer<Scenery> work) {
		this.look = look;
		this.low = low;
		this.high = high;
		this.work = CompletableFuture.supplyAsync(() -> {
			work.accept(this);
			return bake();
		}, Util.backgroundExecutor()).exceptionally(e -> {
			MCUtil.LOGGER.error("Nothing lies beyond this room", e);
			return null;
		});
	}

	/** Puts something there; {@code where} counts as in {@link Stage}, one block of {@code what} being 1. */
	public void add(Voxels what, Matrix4d where) {
		if (!what.isEmpty()) {
			add(what.mesh(), where);
		}
	}

	/** The same as {@link #add(Voxels, Matrix4d)}, for something that stands there more than once. */
	public void add(Mesh what, Matrix4d where) {
		built.add(new Built(what.seen(where, low, high), where));
	}

	/** Lights up what is built around a place. The colour says how much it adds, as in {@link Look}. */
	public void lamp(Vec3 at, int rgb, double k, double reach) {
		lamps.add(new Lamp(at, Look.rgb(rgb, k), reach));
	}

	private ByteBuffer bake() {
		long quads = built.stream().mapToLong(one -> one.mesh.quads()).sum();
		ByteBuffer data = MemoryUtil.memAlloc((int) (quads * 4 * Pipelines.FAR_FLOATS * Float.BYTES));
		Vector3d n = new Vector3d();
		Vector3d p = new Vector3d();
		Vector3f lit = new Vector3f();
		for (Built one : built) {
			Mesh mesh = one.mesh;
			for (int q = 0; q < mesh.quads(); q++) {
				mesh.normal(q, n);
				one.where.transformDirection(n).normalize();
				float glow = mesh.glow[q];
				for (int i = q * 4; i < q * 4 + 4; i++) {
					one.where.transformPosition(mesh.at[i * 3], mesh.at[i * 3 + 1], mesh.at[i * 3 + 2], p);
					look.on(n, lit);
					for (Lamp lamp : lamps) {
						shine(lamp, p, n, lit);
					}
					float ao = mesh.shade[i];
					data.putFloat((float) p.x).putFloat((float) p.y).putFloat((float) p.z).putFloat(mesh.uv[i * 2]).putFloat(mesh.uv[i * 2 + 1])
							.putFloat(Math.max(lit.x * ao, glow) * mesh.tint(q, 0)).putFloat(Math.max(lit.y * ao, glow) * mesh.tint(q, 1))
							.putFloat(Math.max(lit.z * ao, glow) * mesh.tint(q, 2)).putFloat(glow)
							.putFloat(0).putFloat(0).putFloat(0).putFloat(0);
				}
			}
		}
		built.clear();
		return data.flip();
	}

	private static void shine(Lamp lamp, Vector3d p, Vector3d n, Vector3f lit) {
		double dx = lamp.at.x - p.x;
		double dy = lamp.at.y - p.y;
		double dz = lamp.at.z - p.z;
		double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (far < lamp.reach) {
			double k = 1 - far / lamp.reach;
			double facing = far < 1e-3 ? 1 : (dx * n.x + dy * n.y + dz * n.z) / far;
			lit.fma((float) (k * k * Math.max(0, .35 + .65 * facing)), lamp.colour);
		}
	}

	/** Brings it to the graphics card once it is built, and says how many corners it has. Not while the game draws. */
	int upload() {
		if (buffer == null && !closed && work.isDone()) {
			ByteBuffer data = work.join();
			if (data != null && data.hasRemaining()) {
				vertices = data.remaining() / (Pipelines.FAR_FLOATS * Float.BYTES);
				buffer = RenderSystem.getDevice().createBuffer(() -> "Beyond the room", GpuBuffer.USAGE_VERTEX, data);
				MemoryUtil.memFree(data);
			}
			closed = true;
		}
		return vertices;
	}

	int vertices() {
		return vertices;
	}

	GpuBufferSlice slice() {
		return buffer.slice();
	}

	/** Takes it off the graphics card again. */
	public void close() {
		if (buffer != null) {
			buffer.close();
			buffer = null;
			vertices = 0;
		} else if (!closed) {
			work.thenAccept(data -> {
				if (data != null) {
					MemoryUtil.memFree(data);
				}
			});
		}
		closed = true;
	}
}
