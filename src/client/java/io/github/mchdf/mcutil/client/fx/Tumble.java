package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.joml.Quaternionf;

/** Mobs swept off their feet: turned about the place they stand on, on top of their own pose. */
public final class Tumble {
	private static final RenderStateDataKey<Quaternionf> TURN = RenderStateDataKey.create(() -> "mcutil tumble");
	private static final Map<Integer, Quaternionf> WANTED = new HashMap<>();

	private Tumble() {
	}

	/** Forgets all of them, before the effects ask again. */
	static void begin() {
		WANTED.clear();
	}

	static void want(int entity, double turn, double tilt, double roll) {
		WANTED.put(entity, new Quaternionf().rotationY((float) turn).rotateX((float) tilt).rotateZ((float) roll));
	}

	/** Notes how a mob about to be drawn is turned. */
	public static void note(int entity, LivingEntityRenderState state) {
		state.setData(TURN, WANTED.get(entity));
	}

	/** Turns it, once it stands where it is and looks where it looks. */
	public static void apply(LivingEntityRenderState state, PoseStack stack) {
		Quaternionf turn = state.getData(TURN);
		if (turn != null) {
			stack.last().rotate(turn);
		}
	}
}
