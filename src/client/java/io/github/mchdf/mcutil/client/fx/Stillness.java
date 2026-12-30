package io.github.mchdf.mcutil.client.fx;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Mobs that time has stopped for: they keep the pose they were first seen in, down to their breathing arms. */
public final class Stillness {
	private record Pose(float age, float walk, float pace, float body, float headYaw, float headPitch) {
	}

	private static final Map<Integer, Pose> POSES = new HashMap<>();
	private static final Set<Integer> WANTED = new HashSet<>();

	private Stillness() {
	}

	/** Forgets those that nothing has asked for since the last picture, before the effects ask again. */
	static void begin() {
		POSES.keySet().retainAll(WANTED);
		WANTED.clear();
	}

	static void hold(int entity) {
		WANTED.add(entity);
	}

	/** Puts a mob about to be drawn back into its pose, if it is held. */
	public static void apply(int entity, LivingEntityRenderState state) {
		if (!WANTED.contains(entity)) {
			return;
		}
		Pose pose = POSES.computeIfAbsent(entity, key ->
				new Pose(state.ageInTicks, state.walkAnimationPos, state.walkAnimationSpeed, state.bodyRot, state.yRot, state.xRot));
		state.ageInTicks = pose.age;
		state.walkAnimationPos = pose.walk;
		state.walkAnimationSpeed = pose.pace;
		state.bodyRot = pose.body;
		state.yRot = pose.headYaw;
		state.xRot = pose.headPitch;
	}
}
