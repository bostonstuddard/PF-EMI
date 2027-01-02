package dev.emi.emi.widget;

import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.Widget;
import dev.emi.emi.runtime.EmiDrawContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public abstract class RecipeScrollWidget extends Widget {
	protected static final int BAR_WIDTH = 18;
	protected int offset;
	private double remainder;

	protected abstract int maxOffset();

	protected abstract int contentWidth();

	protected abstract void drawContents(GuiGraphicsExtractor draw, float delta);

	protected void moved() {
	}

	protected int scrollStep() {
		return 1;
	}

	public boolean scroll(double amount) {
		if (maxOffset() == 0 || amount == 0) {
			return false;
		}
		remainder -= amount * scrollStep();
		int steps = (int) remainder;
		remainder -= steps;
		moveTo(offset + steps);
		return true;
	}

	private void moveTo(int position) {
		int next = Math.clamp(position, 0, maxOffset());
		if (next != offset) {
			offset = next;
			moved();
		}
	}

	@Override
	public boolean mouseClicked(int mouseX, int mouseY, int button) {
		Bounds area = getBounds();
		if (button != 0 || maxOffset() == 0 || !area.contains(mouseX, mouseY) || mouseX < area.x() + contentWidth()) {
			return false;
		}
		float position = (mouseY - area.y()) / (float) Math.max(1, area.height() - 1);
		moveTo(Math.round(maxOffset() * position));
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor draw, int mouseX, int mouseY, float delta) {
		drawContents(draw, delta);
		Bounds area = getBounds();
		if (area.width() <= contentWidth() || area.height() <= 0) {
			return;
		}
		int x = area.x() + contentWidth() + 4;
		int height = Math.clamp(area.height() / (maxOffset() + 1), Math.min(8, area.height()), area.height());
		int y = area.y() + (area.height() - height) * offset / Math.max(1, maxOffset());
		EmiDrawContext context = EmiDrawContext.wrap(draw);
		context.fill(x, area.y(), BAR_WIDTH - 8, area.height(), 0xff373737);
		context.fill(x + 1, y, BAR_WIDTH - 10, height, 0xffaaaaaa);
	}
}
