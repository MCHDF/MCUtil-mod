package io.github.mchdf.mcutil.client.gear;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The player's own model in the middle of the window. It looks at the cursor as in the vanilla inventory and holds the weapon only. */
final class GearFigure {
	/** The part of the window the model may reach into. */
	private static final Area ROOM = new Area(147, 50, 186, 173);
	/** Where the feet are, in units. */
	private static final int FEET_X = 240;
	private static final int FEET_Y = 208;
	/** Units to a block. */
	private static final int SIZE = 72;
	/** The point the angles to the cursor are measured from, and how far away the cursor counts as being. */
	private static final int EYES_Y = 139;
	private static final float DISTANCE = 96;
	/** The dungeon keeps the weapon here. */
	private static final int WEAPON_SLOT = 0;

	private GearFigure() {
	}

	/** Draws the model; the cursor is at {@code mouseX}, {@code mouseY} in GUI pixels, {@code guiScale} screen pixels each. */
	static void draw(GuiGraphicsExtractor graphics, Fit fit, double guiScale, int mouseX, int mouseY) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !(state(player) instanceof AvatarRenderState state)) {
			return;
		}
		double unit = fit.unit() / guiScale;
		double feetX = fit.left() / guiScale + FEET_X * unit;
		double feetY = fit.top() / guiScale + FEET_Y * unit;
		float turn = (float) Math.atan((feetX - mouseX) / unit / DISTANCE) * 20;
		float tilt = (float) Math.atan((feetY - (FEET_Y - EYES_Y) * unit - mouseY) / unit / DISTANCE) * 20;
		pose(state, turn, tilt);
		hold(state, player);

		int x0 = (int) Math.floor(fit.x(ROOM) / guiScale);
		int y0 = (int) Math.floor(fit.y(ROOM) / guiScale);
		int x1 = x0 + (int) Math.ceil(ROOM.w() * unit);
		int y1 = y0 + (int) Math.ceil(ROOM.h() * unit);
		float scale = (float) (SIZE * unit);
		Vector3f feet = new Vector3f((float) (feetX - (x0 + x1) / 2.0) / scale, (float) (feetY - (y0 + y1) / 2.0) / scale, 0);
		Quaternionf camera = new Quaternionf().rotateX((float) Math.toRadians(tilt));
		graphics.entity(state, scale, feet, new Quaternionf().rotateZ((float) Math.PI).mul(camera), camera, x0, y0, x1, y1);
	}

	private static EntityRenderState state(LocalPlayer player) {
		EntityRenderer<? super LocalPlayer, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
		return renderer.createRenderState(player, 1);
	}

	/** Turns the model to the cursor and takes off what belongs to the world: shadow, name, and being unseen while down. */
	private static void pose(AvatarRenderState state, float turn, float tilt) {
		state.bodyRot = 180 + turn;
		state.yRot = turn;
		state.xRot = -tilt;
		state.scale = 1;
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.nameTag = null;
		state.isSpectator = false;
		state.isInvisible = false;
	}

	/** Puts the weapon into the main hand, whatever is held right now, and empties the other. */
	private static void hold(AvatarRenderState state, LocalPlayer player) {
		boolean right = state.mainArm == HumanoidArm.RIGHT;
		ItemStack weapon = player.getInventory().getItem(WEAPON_SLOT);
		ArmPose pose = weapon.isEmpty() ? ArmPose.EMPTY : ArmPose.ITEM;
		state.rightArmPose = right ? pose : ArmPose.EMPTY;
		state.leftArmPose = right ? ArmPose.EMPTY : pose;
		state.rightHandItemStack = right ? weapon : ItemStack.EMPTY;
		state.leftHandItemStack = right ? ItemStack.EMPTY : weapon;
		(right ? state.leftHandItemState : state.rightHandItemState).clear();
		Minecraft.getInstance().getItemModelResolver().updateForLiving(right ? state.rightHandItemState : state.leftHandItemState, weapon,
				right ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, player);
	}
}
