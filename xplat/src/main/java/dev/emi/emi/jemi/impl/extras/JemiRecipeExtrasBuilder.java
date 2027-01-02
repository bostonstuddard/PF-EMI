package dev.emi.emi.jemi.impl.extras;

import java.util.List;
import java.util.function.Consumer;

import com.google.common.collect.Lists;

import dev.emi.emi.api.render.EmiTexture;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawablesView;
import mezz.jei.api.gui.inputs.IJeiGuiEventListener;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.placement.IPlaceable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.IDrawableWidget;
import mezz.jei.api.gui.widgets.IButtonWidget;
import mezz.jei.api.gui.widgets.ICycleButtonWidget;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import mezz.jei.api.gui.widgets.IScrollBoxWidget;
import mezz.jei.api.gui.widgets.IScrollGridWidget;
import mezz.jei.api.gui.widgets.ISlottedRecipeWidget;
import mezz.jei.api.gui.widgets.ITextWidget;
import mezz.jei.common.gui.JeiGuiColors;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

public class JemiRecipeExtrasBuilder implements IRecipeExtrasBuilder {
	public IRecipeSlotDrawablesView slots;
	public List<IJeiInputHandler> inputHandlers = Lists.newArrayList();
	public List<IJeiGuiEventListener> eventListeners = Lists.newArrayList();
	public List<JemiWidgetBuilder> widgets = Lists.newArrayList();

	public JemiRecipeExtrasBuilder(IRecipeSlotDrawablesView slots) {
		this.slots = slots;
	}

	@Override
	public IRecipeSlotDrawablesView getRecipeSlots() {
		return slots;
	}

	@SuppressWarnings("removal")
	@Override
	public void addDrawable(IDrawable drawable, int xPos, int yPos) {
		addDrawable(drawable).setPosition(xPos, yPos);
	}

	@SuppressWarnings("removal")
	@Override
	public IPlaceable<?> addDrawable(IDrawable drawable) {
		return addDrawableWidget(drawable);
	}

	private <T extends JemiWidgetAdapters.Widget<?>> T register(T widget) {
		addEmi(new JemiWidgetBuilder(widget.width, widget.height, (self, holder) -> widget.addTo(holder)));
		return widget;
	}

	@Override
	public IDrawableWidget addDrawableWidget(IDrawable drawable) {
		JemiWidgetBuilder content = new JemiWidgetBuilder(drawable.getWidth(), drawable.getHeight(), (self, holder) ->
			holder.addDrawable(self.x, self.y, self.width, self.height, (raw, mx, my, delta) -> drawable.draw(raw)));
		return register(new JemiWidgetAdapters.Drawable(content));
	}

	@Override
	public IDrawableWidget addTooltipArea(int x, int y, int width, int height) {
		return register(new JemiWidgetAdapters.Drawable(width, height)).setPosition(x, y);
	}

	@Override
	public IButtonWidget<?> addButton(int width, int height, Runnable onPress) {
		return register(new JemiWidgetAdapters.Button(width, height, onPress));
	}

	@Override
	public <T> ICycleButtonWidget<T> addCycleButton(List<T> values, T initialValue, int width, int height, Consumer<T> onValueChanged) {
		return register(new JemiWidgetAdapters.Cycle<>(width, height, values, initialValue, onValueChanged));
	}

	@Override
	public IDrawableWidget addRecipeArrowWidget() {
		return addTexture(EmiTexture.EMPTY_ARROW);
	}

	@Override
	public IDrawableWidget addRecipePlusSignWidget() {
		return addTexture(EmiTexture.PLUS);
	}

	@Override
	public IDrawableWidget addAnimatedRecipeArrowWidget(int ticksPerCycle) {
		return addAnimation(EmiTexture.EMPTY_ARROW, EmiTexture.FULL_ARROW, ticksPerCycle, true);
	}

	@Override
	public IDrawableWidget addAnimatedRecipeFlameWidget(int cookTime) {
		return addAnimation(EmiTexture.EMPTY_FLAME, EmiTexture.FULL_FLAME, cookTime, false);
	}

	private IDrawableWidget addTexture(EmiTexture texture) {
		return register(new JemiWidgetAdapters.Drawable(new JemiWidgetBuilder(texture.width, texture.height,
			(self, holder) -> holder.addTexture(texture, self.x, self.y))));
	}

	private IDrawableWidget addAnimation(EmiTexture background, EmiTexture animation, int ticks, boolean horizontal) {
		JemiWidgetBuilder content = new JemiWidgetBuilder(background.width, background.height, (self, holder) -> {
			holder.addTexture(background, self.x, self.y);
			holder.addAnimatedTexture(animation, self.x, self.y, Math.max(1, ticks) * 50, horizontal, !horizontal, !horizontal);
		});
		return register(new JemiWidgetAdapters.Drawable(content));
	}

	@Override
	public void addWidget(IRecipeWidget widget) {
		addEmi(new JemiWidgetBuilder(0, 0, (self, holder) -> {
			holder.addDrawable(self.x, self.y, 0, 0, (raw, mouseX, mouseY, delta) -> {
				widget.drawWidget(raw, mouseX, mouseY);
			});
			// Tooltip not implemented as JEI widgets have no bounds
		}));
	}

	@Override
	public void addSlottedWidget(ISlottedRecipeWidget widget, List<IRecipeSlotDrawable> slots) {
		// EMI's understanding of slots doesn't mesh with this
		addWidget(widget);
	}

	@Override
	public void addInputHandler(IJeiInputHandler inputHandler) {
		inputHandlers.add(inputHandler);
	}

	@Override
	public void addGuiEventListener(IJeiGuiEventListener guiEventListener) {
		eventListeners.add(guiEventListener);
	}

	@Override
	public IScrollBoxWidget addScrollBoxWidget(int width, int height, int xPos, int yPos) {
		JemiScrollBoxWidget box = new JemiScrollBoxWidget(xPos, yPos, width, height);
		addEmi(new JemiWidgetBuilder(width, height, (self, holder) -> holder.add(box)));
		return box;
	}

	@Override
	public IScrollGridWidget addScrollGridWidget(List<IRecipeSlotDrawable> slots, int columns, int visibleRows) {
		JemiScrollGridWidget grid = new JemiScrollGridWidget(slots, 0, 0, columns, visibleRows);
		addEmi(new JemiWidgetBuilder(grid.getWidth(), grid.getHeight(), (self, holder) -> holder.add(grid)));
		return grid;
	}

	@SuppressWarnings("removal")
	@Override
	public IPlaceable<?> addRecipeArrow() {
		return addRecipeArrowWidget();
	}

	@SuppressWarnings("removal")
	@Override
	public IPlaceable<?> addRecipePlusSign() {
		return addRecipePlusSignWidget();
	}

	@SuppressWarnings("removal")
	@Override
	public IPlaceable<?> addAnimatedRecipeArrow(int ticksPerCycle) {
		return addAnimatedRecipeArrowWidget(ticksPerCycle);
	}

	@SuppressWarnings("removal")
	@Override
	public IPlaceable<?> addAnimatedRecipeFlame(int cookTime) {
		return addAnimatedRecipeFlameWidget(cookTime);
	}

	@Override
	public ITextWidget addText(List<FormattedText> text, int maxWidth, int maxHeight) {
		JemiTextWidget label = new JemiTextWidget(text, maxWidth, maxHeight);
		addEmi(new JemiWidgetBuilder(maxWidth, maxHeight, (self, holder) -> label.addTo(holder)));
		return label;
	}

	@Override
	public ITextWidget addCookingExperienceText(float experience, int maxWidth, int maxHeight) {
		Component text = Component.translatable("gui.jei.category.smelting.experience", experience);
		return addText(text, maxWidth, maxHeight).setColor(JeiGuiColors.getColor(
			JeiGuiColors.GuiColor.RECIPE_COOKING_EXPERIENCE_TEXT));
	}

	private JemiWidgetBuilder addEmi(JemiWidgetBuilder builder) {
		widgets.add(builder);
		return builder;
	}
}
