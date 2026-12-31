package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * Another place that is to be seen where a room of the world is, with everybody who stands in the room standing in it. There is
 * one at most, see {@link Effects#realm}.
 *
 * <p>It is painted into a picture of its own before the game draws anything. Then it is laid under the world like one large
 * picture with a depth: whatever stands in the room is drawn before it, and the room's own walls, which lie a little further away,
 * are not drawn at all. Its light is only laid over it at the end, together with that of all other effects.
 *
 * <p>The calls come once a picture in this order. Those from {@link #before} on come only if {@link #paint} says that
 * there is something to be seen.
 */
public interface Realm {
	/**
	 * What can be read once the game's picture is finished.
	 *
	 * @param frame the block {@code Frame} of {@code include/frame.glsl}
	 * @param scene the game's picture
	 * @param world how far away everything is, the place itself included
	 * @param hand the same for the hand alone
	 */
	record Seen(GpuBuffer frame, GpuTextureView scene, GpuTextureView world, GpuTextureView hand) {
	}

	/**
	 * Paints it as this camera sees it; {@code projection} is the game's with its bobbing. Textures and buffers can be made
	 * here and nowhere else.
	 */
	boolean paint(CameraRenderState camera, Matrix4f projection, RenderTarget main, boolean first);

	/** Lays it into the game's own picture, right before the world's blocks. */
	void before(RenderPass pass);

	/** Writes into {@code to} how far away everything is, from what the game has drawn and from the place itself. */
	void depth(CommandEncoder encoder, GpuTextureView game, GpuTextureView to);

	/** Puts its colours into the light, as far as they are to be seen, with nothing in there yet. */
	void light(RenderPass pass, Seen seen);

	/** What lights there are in it, over those of its own sparks and waves. */
	void lights(RenderPass pass, Seen seen);

	/**
	 * How far its light has taken the place of the world's, 0 to 1. Whoever stands in it is then drawn as bright as they are by
	 * themselves, and it is for {@link #merge} to put them into the light of the place. This may be asked at any time.
	 */
	float shines();

	/** Whether the light of all other effects must not be mixed with its own. */
	boolean apart();

	/**
	 * Puts the picture together, instead of the engine's own way.
	 *
	 * @param light all light on black, {@code bloom} what of it shines far, and {@code apart} the light of the other effects if
	 *     it was wanted {@link #apart}
	 */
	void merge(RenderPass pass, Seen seen, GpuTextureView light, GpuTextureView bloom, @Nullable GpuTextureView apart);

	/** The picture is finished. */
	void done();

	/** Gives back the memory; nothing comes after that. */
	void close();
}
