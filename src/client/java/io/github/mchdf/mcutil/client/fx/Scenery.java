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
	private @Nullable Vec3 low;
	private @Nullable Vec3 high;
	private @Nullable GpuBuffer buffer;
	private int vertices;
	private boolean closed;

	/** Has it built by {@code work}, which must not touch the world. */
	public Scenery(Look look, Consumer<Scenery> work) {
		this.look = look;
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
			built.add(new Built(what.mesh(), where));
		}
	}

	/** The same as {@link #add(Voxels, Matrix4d)}, for something that stands there more than once. */
	public void add(Mesh what, Matrix4d where) {
		built.add(new Built(what, where));
	}

	/** Lights up what is built around a place. The colour says how much it adds, as in {@link Look}. */
	public void lamp(Vec3 at, int rgb, double k, double reach) {
		lamps.add(new Lamp(at, Look.rgb(rgb, k), reach));
	}

	/** Leaves out every side that nobody can see from inside this box, which is about half of them. */
	public void seenFrom(Vec3 low, Vec3 high) {
		this.low = low;
		this.high = high;
	}

	/** Whether a side can be seen from somewhere in that box; it is seen only from the side its corners go round to the left. */
	private boolean seen(Mesh mesh, int quad, Matrix4d where) {
		if (low == null || high == null) {
			return true;
		}
		Vector3d[] p = new Vector3d[3];
		for (int i = 0; i < 3; i++) {
			int k = (quad * 4 + i) * 3;
			p[i] = where.transformPosition(new Vector3d(mesh.at[k], mesh.at[k + 1], mesh.at[k + 2]));
		}
		Vector3d n = p[1].sub(p[0]).cross(p[2].sub(p[0]));
		return Math.max(n.x * low.x, n.x * high.x) + Math.max(n.y * low.y, n.y * high.y) + Math.max(n.z * low.z, n.z * high.z) > n.dot(p[0]);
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
				if (!seen(mesh, q, one.where)) {
					continue;
				}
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
