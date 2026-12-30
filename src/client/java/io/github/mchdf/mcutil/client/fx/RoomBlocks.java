package io.github.mchdf.mcutil.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

/**
 * The level as it would be with one room alone in solid rock and an opening in one of its walls. The opening goes
 * through the wall behind it too and is lit like the room beside it.
 */
final class RoomBlocks implements BlockAndTintGetter {
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState ROCK = Blocks.BEDROCK.defaultBlockState();
	final BoundingBox box;
	/** The room and the wall behind the open one. */
	final BoundingBox all;
	private final BoundingBox opening;
	private final BoundingBox inside;
	private final ClientLevel level = Minecraft.getInstance().level;

	RoomBlocks(BoundingBox box, Direction open) {
		this.box = box;
		all = BoundingBox.encapsulating(box, box.moved(open.getStepX(), open.getStepY(), open.getStepZ()));
		inside = box.inflatedBy(-1);
		opening = BoundingBox.encapsulating(inside, inside.moved(open.getStepX() * 2, open.getStepY() * 2, open.getStepZ() * 2));
	}

	@Override
	public BlockState getBlockState(BlockPos pos) {
		if (!all.isInside(pos)) {
			return ROCK;
		}
		return inOpening(pos) ? AIR : level.getBlockState(pos);
	}

	private boolean inOpening(BlockPos pos) {
		return opening.isInside(pos) && !inside.isInside(pos);
	}

	@Override
	public FluidState getFluidState(BlockPos pos) {
		return getBlockState(pos).getFluidState();
	}

	@Override
	public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
		return all.isInside(pos) && !inOpening(pos) ? level.getBlockEntity(pos) : null;
	}

	@Override
	public int getBrightness(LightLayer layer, BlockPos pos) {
		return level.getBrightness(layer, inOpening(pos) ? beside(pos) : pos);
	}

	private BlockPos beside(BlockPos pos) {
		return new BlockPos(Mth.clamp(pos.getX(), inside.minX(), inside.maxX()), Mth.clamp(pos.getY(), inside.minY(), inside.maxY()),
				Mth.clamp(pos.getZ(), inside.minZ(), inside.maxZ()));
	}

	@Override
	public LevelLightEngine getLightEngine() {
		return level.getLightEngine();
	}

	@Override
	public CardinalLighting cardinalLighting() {
		return level.cardinalLighting();
	}

	@Override
	public int getBlockTint(BlockPos pos, ColorResolver color) {
		return level.getBlockTint(pos, color);
	}

	@Override
	public int getHeight() {
		return level.getHeight();
	}

	@Override
	public int getMinY() {
		return level.getMinY();
	}
}
