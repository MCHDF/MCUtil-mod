package io.github.mchdf.mcutil.client.weapon;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import net.minecraft.client.model.object.projectile.TridentModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.util.Unit;
import org.joml.Vector3fc;

/** The game's trident in a hand, drawn with {@link Shine} on it. */
record ShiningTrident(TridentModel model, RenderType type) implements NoDataSpecialModelRenderer {
	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
		collector.submitModel(model, Unit.INSTANCE, pose, type, light, overlay, outline);
	}

	@Override
	public void getExtents(Consumer<Vector3fc> output) {
		model.root().getExtentsForGui(new PoseStack(), output);
	}
}
