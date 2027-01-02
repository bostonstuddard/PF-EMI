package dev.emi.emi.jemi.impl.extras;

import java.util.List;
import java.util.Optional;

import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.jemi.impl.JemiRecipeSlot;
import dev.emi.emi.widget.RecipeScrollWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.inputs.RecipeSlotUnderMouse;
import mezz.jei.api.gui.widgets.IScrollGridWidget;
import mezz.jei.api.gui.widgets.ScrollbarVisibility;
import mezz.jei.api.gui.placement.HorizontalAlignment;
import mezz.jei.api.gui.placement.VerticalAlignment;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;

public class JemiScrollGridWidget extends RecipeScrollWidget implements IScrollGridWidget {
	private static final int CELL = 18;
	public static final int SCROLL_BAR_WIDTH = BAR_WIDTH;
	private final int columns, rows;
	private List<IRecipeSlotDrawable> slots;
	private int x, y;
	private ScrollbarVisibility visibility = ScrollbarVisibility.DEFAULT;

	public JemiScrollGridWidget(List<IRecipeSlotDrawable> slots, int x, int y, int columns, int rows) {
		this.columns = Math.max(1, columns);
		this.rows = Math.max(1, rows);
		this.slots = slots == null ? List.of() : slots;
		setPosition(x, y);
	}

	private int cellX(int index) {
		return x + index % columns * CELL;
	}

	private int cellY(int index) {
		return y + (index / columns - offset) * CELL;
	}

	@Override
	public Bounds getBounds() {
		return new Bounds(x, y, getWidth(), getHeight());
	}

	@Override
	protected int maxOffset() {
		return Math.max(0, getOccupiedRows() - rows);
	}

	@Override
	protected int contentWidth() {
		return columns * CELL;
	}

	@Override
	protected void drawContents(GuiGraphicsExtractor draw, float delta) {
		int end = Math.min(slots.size(), (offset + rows) * columns);
		for (int i = offset * columns; i < end; i++) {
			EmiTexture.SLOT.render(draw, cellX(i), cellY(i), delta);
		}
	}

	@Override
	public Optional<RecipeSlotUnderMouse> getSlotUnderMouse(double mouseX, double mouseY) {
		if (mouseX < x || mouseX >= x + contentWidth() || mouseY < y || mouseY >= y + getHeight()) {
			return Optional.empty();
		}
		int column = (int) (mouseX - x) / CELL;
		int row = offset + (int) (mouseY - y) / CELL;
		int index = row * columns + column;
		if (index < slots.size() && slots.get(index).isMouseOver(mouseX, mouseY)) {
			return Optional.of(new RecipeSlotUnderMouse(slots.get(index), 0, 0));
		}
		return Optional.empty();
	}

	@Override
	public ScreenPosition getPosition() {
		return new ScreenPosition(x, y);
	}

	@Override
	public IScrollGridWidget setPosition(int x, int y) {
		this.x = x;
		this.y = y;
		moved();
		return this;
	}

	@Override
	protected void moved() {
		for (int i = 0; i < slots.size(); i++) {
			IRecipeSlotDrawable slot = slots.get(i);
			slot.setPosition(cellX(i) + 1, cellY(i) + 1);
			if (slot instanceof JemiRecipeSlot emi) {
				emi.visible = i / columns >= offset && i / columns < offset + rows;
			}
		}
	}

	@Override
	public IScrollGridWidget setSlots(List<IRecipeSlotDrawable> slots) {
		for (IRecipeSlotDrawable slot : this.slots) {
			if (slot instanceof JemiRecipeSlot emi) {
				emi.visible = false;
			}
		}
		this.slots = slots == null ? List.of() : slots;
		offset = 0;
		return setPosition(x, y);
	}

	@Override
	public IScrollGridWidget setScrollbarVisibility(ScrollbarVisibility visibility) {
		this.visibility = visibility;
		return this;
	}

	@Override
	public IScrollGridWidget setPosition(int x, int y, int width, int height, HorizontalAlignment h, VerticalAlignment v) {
		return setPosition(x + h.getXPos(width, getWidth()), y + v.getYPos(height, getHeight()));
	}

	@Override
	public int getWidth() {
		if (visibility == ScrollbarVisibility.DISABLED || visibility == ScrollbarVisibility.AUTO_HIDE && getOccupiedRows() <= rows) {
			return columns * CELL;
		}
		return columns * CELL + SCROLL_BAR_WIDTH;
	}

	@Override
	public int getHeight() {
		return rows * CELL;
	}

	@Override
	public ScreenRectangle getScreenRectangle() {
		return new ScreenRectangle(getPosition(), getWidth(), getHeight());
	}

	public int getOccupiedRows() {
		return Math.ceilDiv(slots.size(), columns);
	}
}
