package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.RAD;
import static io.github.mchdf.mcutil.client.fx.Maths.TAU;

import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Shape;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4d;
import org.jspecify.annotations.Nullable;

/** What {@link PuppetString} shows of the mob one sees out of: what it holds, or a zombie's bare arms. */
interface PuppetArm {
	/** {@code swing} is how far a blow has gone, 0 to 1, and 0 without one. */
	void draw(Draw d, double swing);

	static PuppetArm of(@Nullable Entity entity) {
		ItemStack held = entity instanceof LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY;
		if (!held.isEmpty()) {
			String picture = BuiltInRegistries.ITEM.getKey(held.getItem()).withPath(path -> "textures/item/" + path + ".png").toString();
			if (exists(picture)) {
				return (d, swing) -> drawItem(d, picture, swing);
			}
		}
		String skin = entity == null ? null : skin(entity.getType());
		return skin != null && exists(skin) ? (d, swing) -> drawArms(d, skin, swing) : (d, swing) -> {
		};
	}

	private static boolean exists(String picture) {
		return Minecraft.getInstance().getResourceManager().getResource(Identifier.parse(picture)).isPresent();
	}

	/** The picture of the mobs that hold their bare arms out before them. */
	private static @Nullable String skin(EntityType<?> type) {
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
		return switch (id) {
			case "zombie", "husk", "drowned" -> "minecraft:textures/entity/zombie/" + id + ".png";
			default -> null;
		};
	}

	/** Held and swung as the game does it with a sword. */
	private static void drawItem(Draw d, String picture, double swing) {
		double s = Math.sin(Math.sqrt(swing) * Math.PI);
		double q = Math.sin(swing * swing * Math.PI);
		Matrix4d m = d.viewSpace().translate(-.4 * s, .2 * Math.sin(Math.sqrt(swing) * TAU), -.2 * Math.sin(swing * Math.PI))
				.translate(.56, -.52, -.72).rotateY((45 - q * 20) * RAD).rotateZ(-s * 20 * RAD).rotateX(-s * 80 * RAD).rotateY(-45 * RAD)
				.translate(1.13 / 16, 3.2 / 16, 1.13 / 16).rotateY(-90 * RAD).rotateZ(25 * RAD).scale(.6)
				.translate(-.5, -.5, -.5).scale(1 / 16.0);
		d.over().solid(picture, Shape.slab(picture), m, Light.rgb(.9, .8, 1.1), Light.NONE, 0);
	}

	private static void drawArms(Draw d, String skin, double swing) {
		double s = Math.sin(Math.sqrt(swing) * Math.PI);
		for (int side = -1; side <= 1; side += 2) {
			Matrix4d m = d.viewSpace().translate(side * .4, -.5 - .1 * s, -.6).rotateX(-90 * RAD + s * .7).scale(1 / 16.0);
			d.over().solid(skin, Shape.box(40, 16, -2, -2, -2, 4, 12, 4), m, Light.rgb(.6, .55, .7), Light.NONE, 0);
		}
	}
}
