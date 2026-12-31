package io.github.mchdf.mcutil.client.fx;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import org.jspecify.annotations.Nullable;

/**
 * The parts of a mob's model, by the names the game gives them, right after the game has posed them. Angles are in
 * radians, places in sixteenths of a block. What is done to a part the model does not have is left out, so that one pose
 * does for the mob and for whatever it wears.
 */
public final class Limbs {
	private static final Map<Model<?>, Function<String, @Nullable ModelPart>> PARTS = new WeakHashMap<>();

	private final Function<String, @Nullable ModelPart> parts;

	Limbs(Model<?> model) {
		parts = PARTS.computeIfAbsent(model, key -> key.root().createPartLookup());
	}

	/** Turns a part to these angles, {@code k} of the way from where the game has it. */
	public Limbs to(String name, double x, double y, double z, double k) {
		ModelPart part = parts.apply(name);
		if (part != null) {
			part.xRot += (float) ((x - part.xRot) * k);
			part.yRot += (float) ((y - part.yRot) * k);
			part.zRot += (float) ((z - part.zRot) * k);
		}
		return this;
	}

	/** Turns a part further. */
	public Limbs turn(String name, double x, double y, double z) {
		ModelPart part = parts.apply(name);
		if (part != null) {
			part.xRot += (float) x;
			part.yRot += (float) y;
			part.zRot += (float) z;
		}
		return this;
	}

	/** Moves a part; in a model y counts downwards, and −z is ahead. */
	public Limbs move(String name, double x, double y, double z) {
		ModelPart part = parts.apply(name);
		if (part != null) {
			part.x += (float) x;
			part.y += (float) y;
			part.z += (float) z;
		}
		return this;
	}

	/** Makes a part so many times as large. */
	public Limbs size(String name, double x, double y, double z) {
		ModelPart part = parts.apply(name);
		if (part != null) {
			part.xScale *= (float) x;
			part.yScale *= (float) y;
			part.zScale *= (float) z;
		}
		return this;
	}
}
