package io.github.mchdf.mcutil.client.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The room next door as the game would draw it if the wall between were not there, to be seen in the lens with
 * {@link Post#room}: its blocks, whoever is in it, and {@link #guests} only this player sees. The blocks are read once,
 * when it is first seen.
 */
public final class Room {
	/** Somebody the level knows nothing of. {@code pose} changes how they stand at {@code feet}. */
	public record Guest(Entity who, Vec3 feet, Consumer<LivingEntityRenderState> pose) {
	}

	public final List<Guest> guests = new ArrayList<>();
	private final Direction open;
	private final RoomBlocks blocks;
	private @Nullable RoomMesh mesh;
	/** Something in it cannot be drawn, so it is not tried again. */
	boolean broken;

	/**
	 * @param box the room with its walls, floor and ceiling
	 * @param open the side the player is on; the wall there and the one that touches it from outside are left out
	 */
	public Room(BoundingBox box, Direction open) {
		this.open = open;
		blocks = new RoomBlocks(box, open);
	}

	/** The wall on the player's side as a plane: the way it faces, and how far that way from {@code eye}. */
	float[] wall(Vec3 eye) {
		Vec3 out = open.getUnitVec3();
		BoundingBox all = blocks.all;
		Vec3 on = new Vec3(out.x > 0 ? all.maxX() + 1 : all.minX(), out.y > 0 ? all.maxY() + 1 : all.minY(), out.z > 0 ? all.maxZ() + 1 : all.minZ());
		return new float[] {(float) out.x, (float) out.y, (float) out.z, (float) on.subtract(eye).dot(out)};
	}

	BoundingBox box() {
		return blocks.box;
	}

	RoomMesh mesh() {
		if (mesh == null) {
			mesh = new RoomMesh(blocks);
		}
		return mesh;
	}
}
