package io.github.mchdf.mcutil.client.gear;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A place in the window that can be clicked or reached with the keyboard. {@link GearPaint} draws what is there. */
final class GearSpot extends AbstractButton {
	final Area area;
	private final Runnable press;

	GearSpot(Area area, Runnable press) {
		super(0, 0, 0, 0, Component.empty());
		this.area = area;
		this.press = press;
	}

	/** Puts it where its place in the window is on this screen. */
	void place(Fit fit, double guiScale) {
		int left = (int) Math.round(fit.x(area) / guiScale);
		int top = (int) Math.round(fit.y(area) / guiScale);
		int right = (int) Math.round((fit.left() + (area.x() + area.w()) * fit.unit()) / guiScale);
		int bottom = (int) Math.round((fit.top() + (area.y() + area.h()) * fit.unit()) / guiScale);
		setRectangle(right - left, bottom - top, left, top);
	}

	/** Says whether there is something to press here at the moment, and what the narrator calls it. */
	void set(boolean active, String name) {
		this.active = active;
		setMessage(Component.literal(name));
	}

	@Override
	public void onPress(InputWithModifiers input) {
		press.run();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
