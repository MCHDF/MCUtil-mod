package io.github.mchdf.mcutil.client.entrance;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.effects.EvokerFangsModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.state.EvokerFangsRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;

/**
 * Draws the game's own blocks wherever they are wanted in this picture, turned, moved and sized as one likes, in the light of
 * the room. Nobody can touch them: what is to stay stands along the walls.
 */
final class Things {
	private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();

	private static final Identifier FANGS = Identifier.withDefaultNamespace("textures/entity/illager/evoker_fangs.png");

	private final Map<BlockState, BlockModelRenderState> models = new HashMap<>();
	private final Matrix4d moved = new Matrix4d();
	private final Vector3d middle = new Vector3d();
	private final Place place;
	private LevelRenderContext context;
	private ClientLevel level;
	private @Nullable EvokerFangsModel fangs;

	Things(Place place) {
		this.place = place;
	}

	void begin(LevelRenderContext context) {
		this.context = context;
		level = Minecraft.getInstance().level;
	}

	/** A block whose lowest corner is the zero of {@code m}, one block large there. */
	void block(BlockState block, Matrix4d m) {
		m.transformPosition(.5, .5, .5, middle);
		draw(block, m, light(middle.x, middle.y, middle.z));
	}

	/** A block standing on the zero of {@code m} with the middle of its lower side, this large. */
	void block(BlockState block, Matrix4d m, double wide, double high, double deep) {
		block(block, new Matrix4d(m).scale(wide, high, deep).translate(-.5, 0, -.5));
	}

	/** The same for a block that shines by itself. */
	void bright(BlockState block, Matrix4d m, double wide, double high, double deep) {
		draw(block, new Matrix4d(m).scale(wide, high, deep).translate(-.5, 0, -.5), LightCoordsUtil.FULL_BRIGHT);
	}

	/** The game's own fangs of an evoker, {@code bite} from 0 to 1: out of the ground, shut, and in again. */
	void fangs(Matrix4d m, double bite) {
		if (bite <= 0 || bite >= 1) {
			return;
		}
		if (fangs == null) {
			fangs = new EvokerFangsModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.EVOKER_FANGS));
		}
		EvokerFangsRenderState state = new EvokerFangsRenderState();
		state.biteProgress = (float) bite;
		m.transformPosition(0, .5, 0, middle);
		int light = light(middle.x, middle.y, middle.z);
		Vec3 eye = context.levelState().cameraRenderState.pos;
		PoseStack stack = context.poseStack();
		stack.pushPose();
		// The game's models stand on their heads.
		stack.mulPose(new Matrix4f(moved.translation(-eye.x, -eye.y, -eye.z).mul(m).scale(-1, -1, 1).translate(0, -1.501, 0)));
		context.submitNodeCollector().submitModel(fangs, state, stack, FANGS, light, OverlayTexture.NO_OVERLAY, 0);
		stack.popPose();
	}

	/** The light on something at this place, even if it is still inside a wall or the ground. */
	int light(double x, double y, double z) {
		BlockPos at = place.inside(x, y, z);
		for (int i = 0; i < 3 && level.getBlockState(at).isSolidRender(); i++) {
			at = at.above();
		}
		return LightCoordsUtil.getLightCoords(level, at);
	}

	private void draw(BlockState block, Matrix4d m, int light) {
		Vec3 eye = context.levelState().cameraRenderState.pos;
		PoseStack stack = context.poseStack();
		stack.pushPose();
		stack.mulPose(new Matrix4f(moved.translation(-eye.x, -eye.y, -eye.z).mul(m)));
		models.computeIfAbsent(block, Things::model).submit(stack, context.submitNodeCollector(), light, OverlayTexture.NO_OVERLAY, 0);
		stack.popPose();
	}

	private static BlockModelRenderState model(BlockState block) {
		BlockModelRenderState model = new BlockModelRenderState();
		new BlockModelResolver(Minecraft.getInstance().getModelManager()).update(model, block, CONTEXT);
		return model;
	}
}
