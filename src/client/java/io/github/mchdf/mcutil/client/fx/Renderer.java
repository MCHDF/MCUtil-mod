package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.mchdf.mcutil.MCUtil;
import java.util.Optional;
import java.util.OptionalDouble;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;

/**
 * Brings a {@link Frame} onto the screen in two parts. {@link #world}, once the world is drawn: solid things go into the
 * game's picture, and the world's depth is put aside, because the game clears it for the hand. {@link #finish}, once
 * the hand is drawn: the light goes into a picture of its own, blooms, is laid over the game's, and all of it is bent
 * and coloured on its way back. The HUD comes later and is never touched.
 */
final class Renderer {
	/** Seconds without an effect after which the memory is given back; the next blow should not have to wait for it. */
	private static final double REST = 20;
	private static final Optional<Vector4fc> CLEAR = Optional.of(new Vector4f(0, 0, 0, 0));
	private final Frame frame;
	private final Vertices vertices = new Vertices();
	private @Nullable Uniforms uniforms;
	private @Nullable Targets targets;
	private @Nullable RoomView roomView;
	/** The world's fog; the hand and the HUD have none. */
	private @Nullable GpuBufferSlice fog;
	private GpuBufferSlice[] slices;
	private boolean broken;
	private boolean ready;
	private boolean keeping;
	private double idle;

	Renderer(Frame frame) {
		this.frame = frame;
	}

	/** Tries again after a failure, because the resources were loaded anew. */
	void reload() {
		broken = false;
	}

	/** Says that nothing has been played for {@code dt} more seconds. */
	void idle(double dt) {
		keeping = false;
		idle += dt;
		if (idle > REST) {
			rest();
		}
	}

	/** Gives back the memory. */
	void rest() {
		if (targets != null) {
			targets.close();
			targets = null;
		}
		keeping = false;
	}

	void world(RenderTarget main, double time, double tunnel) {
		ready = false;
		idle = 0;
		if (broken || !compiled()) {
			return;
		}
		if (targets == null || targets.width != main.width || targets.height != main.height) {
			rest();
			targets = new Targets(main.width, main.height);
		}
		if (uniforms == null) {
			uniforms = new Uniforms();
		}
		fog = RenderSystem.getShaderFog();
		uniforms.write(frame, main.width, main.height, time, tunnel);
		slices = vertices.upload(frame.world, frame.over, frame.far, frame.solids);
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		if (frame.solids.vertices() > 0) {
			GpuTextureView pictures = Pictures.upload();
			try (RenderPass pass = encoder.createRenderPass(() -> "Effect things", main.getColorTextureView(), Optional.empty(),
					main.getDepthTextureView(), OptionalDouble.empty())) {
				start(pass, Pipelines.SOLID);
				texture(pass, "Pictures", pictures, FilterMode.NEAREST);
				quads(pass, frame.solids, slices[3]);
			}
		}
		encoder.copyTextureToTexture(main.getDepthTexture(), targets.worldDepth.texture(), 0, 0, 0, 0, 0, main.width, main.height);
		ready = true;
	}

	void finish(RenderTarget main) {
		if (!ready) {
			return;
		}
		ready = false;
		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		if (frame.post.kept && !keeping) {
			encoder.copyTextureToTexture(main.getColorTexture(), targets.kept().texture(), 0, 0, 0, 0, 0, main.width, main.height);
		}
		keeping = frame.post.kept;
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect light", targets.light.view(), CLEAR)) {
			start(pass, Pipelines.LIGHT);
			depths(pass, main);
			quads(pass, frame.world, slices[0]);
			quads(pass, frame.over, slices[1]);
		}
		boolean far = frame.post.lens[3] > 0 && (frame.post.room != null || frame.far.vertices() > 0);
		if (far) {
			far(encoder, main, frame.post.room);
		}
		bloom(encoder);
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect merge", targets.picture.view(), Optional.empty())) {
			start(pass, Pipelines.MERGE);
			depths(pass, main);
			texture(pass, "Scene", main.getColorTextureView(), FilterMode.NEAREST);
			texture(pass, "Light", targets.light.view(), FilterMode.NEAREST);
			pass.draw(3, 1, 0, 0);
		}
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect post", main.getColorTextureView(), Optional.empty())) {
			start(pass, Pipelines.POST);
			texture(pass, "Picture", targets.picture.view(), FilterMode.LINEAR);
			texture(pass, "Bloom", targets.bloom[0].view(), FilterMode.LINEAR);
			// Without a lens or a tear these two are bound but never read.
			texture(pass, "Far", far ? targets.far().view() : targets.light.view(), FilterMode.LINEAR);
			texture(pass, "WorldDepth", targets.worldDepth.view(), FilterMode.NEAREST);
			texture(pass, "Kept", keeping ? targets.kept().view() : targets.picture.view(), FilterMode.LINEAR);
			pass.draw(3, 1, 0, 0);
		}
		uniforms.rotate();
		vertices.rotate();
	}

	/** What is behind the lens: a room, if there is one, and light in it or, without a room, in the world as it is. */
	private void far(CommandEncoder encoder, RenderTarget main, @Nullable Room room) {
		boolean inRoom = room != null && paint(encoder, main, room);
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect far light", targets.far().view(), inRoom ? Optional.empty() : CLEAR)) {
			start(pass, Pipelines.LIGHT);
			if (inRoom) {
				texture(pass, "WorldDepth", targets.roomDepth().view(), FilterMode.NEAREST);
				texture(pass, "HandDepth", targets.roomDepth().view(), FilterMode.NEAREST);
			} else {
				depths(pass, main);
			}
			quads(pass, frame.far, slices[2]);
		}
	}

	private boolean paint(CommandEncoder encoder, RenderTarget main, Room room) {
		if (roomView == null) {
			roomView = new RoomView();
		}
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect before the room", targets.room().view(), CLEAR,
				targets.roomDepth().view(), OptionalDouble.of(0))) {
			start(pass, Pipelines.BEFORE);
			depths(pass, main);
			pass.draw(3, 1, 0, 0);
		}
		try {
			roomView.paint(room, frame.sight, fog, targets.room(), targets.roomDepth());
		} catch (RuntimeException e) {
			MCUtil.LOGGER.error("The room behind a wall cannot be drawn", e);
			room.broken = true;
			roomView.close();
			roomView = null;
			return false;
		}
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect room light", targets.far().view(), Optional.empty())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(Pipelines.ROOM));
			texture(pass, "Room", targets.room().view(), FilterMode.NEAREST);
			pass.draw(3, 1, 0, 0);
		}
		return true;
	}

	private void bloom(CommandEncoder encoder) {
		Targets.Target from = targets.light;
		for (Targets.Target to : targets.bloom) {
			shrink(encoder, from, to, from == targets.light ? Pipelines.BRIGHT : Pipelines.DOWN, CLEAR);
			from = to;
		}
		for (int i = targets.bloom.length - 1; i > 0; i--) {
			shrink(encoder, targets.bloom[i], targets.bloom[i - 1], Pipelines.UP, Optional.empty());
		}
	}

	private void shrink(CommandEncoder encoder, Targets.Target from, Targets.Target to, RenderPipeline how, Optional<Vector4fc> clear) {
		try (RenderPass pass = encoder.createRenderPass(() -> "Effect bloom", to.view(), clear)) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(how));
			texture(pass, "From", from.view(), FilterMode.LINEAR);
			pass.draw(3, 1, 0, 0);
		}
	}

	private void start(RenderPass pass, RenderPipeline pipeline) {
		pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
		pass.setUniform(Pipelines.FRAME, uniforms.buffer());
	}

	private void depths(RenderPass pass, RenderTarget main) {
		texture(pass, "WorldDepth", targets.worldDepth.view(), FilterMode.NEAREST);
		texture(pass, "HandDepth", main.getDepthTextureView(), FilterMode.NEAREST);
	}

	private static void texture(RenderPass pass, String name, GpuTextureView view, FilterMode filter) {
		pass.setUniform(name, view, RenderSystem.getSamplerCache().getClampToEdge(filter));
	}

	private static void quads(RenderPass pass, Batch batch, @Nullable GpuBufferSlice slice) {
		int indices = batch.vertices() / 4 * 6;
		if (indices > 0) {
			RenderSystem.AutoStorageIndexBuffer order = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
			pass.setVertexBuffer(0, slice);
			pass.setIndexBuffer(order.getBuffer(indices), order.type());
			pass.drawIndexed(indices, 1, 0, 0, 0);
		}
	}

	/** Without all of its shaders the engine draws nothing until the resources are loaded again. */
	private boolean compiled() {
		for (RenderPipeline pipeline : Pipelines.ALL) {
			if (RenderSystem.getCompiledPipelineNullable(pipeline) == null) {
				MCUtil.LOGGER.error("No effects, because {} does not work", pipeline.getLocation());
				broken = true;
				return false;
			}
		}
		return true;
	}
}
