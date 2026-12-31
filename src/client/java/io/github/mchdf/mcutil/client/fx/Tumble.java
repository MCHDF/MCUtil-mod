package io.github.mchdf.mcutil.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Mobs swept off their feet: turned about the place they stand on, on top of their own pose, or drawn somewhere else and turned
 * about their middle.
 */
public final class Tumble {
	private static final RenderStateDataKey<Quaternionf> TURN = RenderStateDataKey.create(() -> "mcutil tumble");
	private static final Map<Integer, Quaternionf> WANTED = new HashMap<>();
	private static final RenderStateDataKey<Away> AWAY = RenderStateDataKey.create(() -> "mcutil away");
	private static final Map<Integer, Away> ELSEWHERE = new HashMap<>();

	/**
	 * So many blocks away from where it stands, turned by the axes of the world about its middle, which is {@code half} above its feet,
	 * and this much of its height.
	 */
	private record Away(Vec3 by, Quaternionf turn, double half, double tall) {
	}

	private Tumble() {
	}

	/** Forgets all of them, before the effects ask again. */
	static void begin() {
		WANTED.clear();
		ELSEWHERE.clear();
	}

	static void want(int entity, double turn, double tilt, double roll) {
		WANTED.put(entity, new Quaternionf().rotationY((float) turn).rotateX((float) tilt).rotateZ((float) roll));
	}

	static void want(int entity, Vec3 by, Quaternionf turn, double half, double tall) {
		ELSEWHERE.put(entity, new Away(by, turn, half, tall));
	}

	/** Notes how a mob about to be drawn is turned. */
	public static void note(int entity, LivingEntityRenderState state) {
		state.setData(TURN, WANTED.get(entity));
		state.setData(AWAY, ELSEWHERE.get(entity));
	}

	/** Puts it somewhere else, before it looks where it looks. */
	public static void move(LivingEntityRenderState state, PoseStack stack) {
		Away away = state.getData(AWAY);
		if (away == null) {
			return;
		}
		if (away.by.y < -.2) {
			// Whoever is still in the ground throws no shadow on it.
			state.shadowPieces.clear();
		}
		// The game has already made the mob as large as it is.
		double k = 1 / state.scale;
		stack.translate(away.by.x * k, (away.by.y + away.half) * k, away.by.z * k);
		stack.rotate(away.turn);
		stack.scale((float) (1 + (1 - away.tall) * .5), (float) away.tall, (float) (1 + (1 - away.tall) * .5));
		stack.translate(0, -away.half * k, 0);
	}

	/** Turns it, once it stands where it is and looks where it looks. */
	public static void apply(LivingEntityRenderState state, PoseStack stack) {
		Quaternionf turn = state.getData(TURN);
		if (turn != null) {
			stack.last().rotate(turn);
		}
	}
}
