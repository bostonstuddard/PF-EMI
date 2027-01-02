package dev.emi.emi.jemi.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import dev.emi.emi.EmiRenderHelper;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.TagEmiIngredient;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.jemi.JemiUtil;
import dev.emi.emi.runtime.EmiDrawContext;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotRichTooltipCallback;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;

@SuppressWarnings("removal")
public class JemiRecipeSlot implements IRecipeSlotDrawable {
	public final RecipeIngredientRole role;
	public final boolean large, defaultBackground, catalyst;
	public int x, y;
	public final Optional<String> name;
	public final IRecipeSlotRichTooltipCallback richTooltipCallback;
	public final OffsetDrawable background, overlay;
	public final Map<IIngredientType<?>, IngredientRenderer<?>> renderers;
	public final TankInfo tankInfo;
	public final EmiIngredient stack;
	public SlotWidget widget;
	public int highlight = 0;
	public boolean visible = true;
	private int paddingTop, paddingBottom, paddingLeft, paddingRight;
	private JemiIngredientAcceptor overrides;

	public JemiRecipeSlot(JemiRecipeSlotBuilder builder) {
		this.role = builder.acceptor.role;
		this.paddingTop = builder.paddingTop;
		this.paddingBottom = builder.paddingBottom;
		this.paddingLeft = builder.paddingLeft;
		this.paddingRight = builder.paddingRight;
		this.large = builder.large;
		this.catalyst = builder.acceptor.catalyst;
		this.defaultBackground = builder.defaultBackground;
		this.x = builder.x;
		this.y = builder.y;
		this.name = builder.name;
		this.richTooltipCallback = builder.richTooltipCallback;
		this.background = builder.background;
		this.overlay = builder.overlay;
		this.renderers = builder.renderers;
		this.tankInfo = builder.tankInfo;
		this.stack = builder.acceptor.build();
	}

	public JemiRecipeSlot(RecipeIngredientRole role, EmiStack stack) {
		this.role = role;
		this.large = false;
		this.catalyst = false;
		this.defaultBackground = false;
		this.x = 0;
		this.y = 0;
		this.name = Optional.empty();
		this.richTooltipCallback = null;
		this.background = null;
		this.overlay = null;
		this.renderers = null;
		this.tankInfo = null;
		this.stack = stack;
	}

	@Override
	public <T> Stream<T> getIngredients(IIngredientType<T> ingredientType) {
		return getAllIngredients().flatMap(ingredient -> ingredient.getIngredient(ingredientType).stream());
	}

	@Override
	public @Unmodifiable List<@Nullable ITypedIngredient<?>> getAllIngredientsList() {
		return getAllIngredients().toList();
	}

	@Override
	public Stream<ITypedIngredient<?>> getAllIngredients() {
		return stack.getEmiStacks().stream().map(JemiUtil::getTyped).flatMap(Optional::stream);
	}

	@Override
	public boolean isEmpty() {
		return stack.isEmpty();
	}

	@Override
	public <T> Optional<T> getDisplayedIngredient(IIngredientType<T> ingredientType) {
		return getDisplayedIngredient().flatMap(ingredient -> ingredient.getIngredient(ingredientType));
	}

	@Override
	public Optional<ITypedIngredient<?>> getDisplayedIngredient() {
		return getDisplayStack().getEmiStacks().stream().findFirst().flatMap(JemiUtil::getTyped);
	}

	@Override
	public Stream<ITypedIngredient<?>> getDisplayedIngredients() {
		return getDisplayedIngredient().stream();
	}

	@Override
	public Optional<TagKey<?>> getTagKey() {
		return stack instanceof TagEmiIngredient tag ? Optional.ofNullable(tag.key) : Optional.empty();
	}

	@Override
	public Optional<String> getSlotName() {
		return name;
	}

	@Override
	public RecipeIngredientRole getRole() {
		return role;
	}

	@Override
	public void drawHighlight(GuiGraphicsExtractor raw, int color) {
		this.highlight = color;
	}

	@Override
	public void setPosition(int xPos, int yPos) {
		this.x = xPos;
		this.y = yPos;
	}

	@Override
	public Rect2i getAreaIncludingBackground() {
		if (!visible) {
			return new Rect2i(0, 0, 0, 0);
		}
		if (widget != null) {
			Bounds bounds = widget.getBounds();
			return new Rect2i(bounds.x(), bounds.y(), bounds.width(), bounds.height());
		}
		int border = large && tankInfo == null ? 5 : 1;
		int width = tankInfo == null ? 16 : tankInfo.width();
		int height = tankInfo == null ? 16 : tankInfo.height();
		return new Rect2i(x - border, y - border, width + 2 * border, height + 2 * border);
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		Rect2i area = getAreaIncludingBackground();
		return visible && mouseX >= area.getX() - paddingLeft && mouseX < area.getX() + area.getWidth() + paddingRight
			&& mouseY >= area.getY() - paddingTop && mouseY < area.getY() + area.getHeight() + paddingBottom;
	}

	@Override
	public void draw(GuiGraphicsExtractor raw) {
		if (visible && widget != null) {
			widget.extractRenderState(raw, -1, -1, 0);
		}
	}

	@Override
	public void draw(GuiGraphicsExtractor raw, boolean highlight) {
		draw(raw);
		if (highlight) {
			drawHoverOverlays(raw);
		}
	}

	@Override
	public void drawHoverOverlays(GuiGraphicsExtractor raw) {
		if (visible && widget != null) {
			widget.drawSlotHighlight(raw, widget.getBounds());
		}
	}

	@Override
	public List<Component> getTooltip() {
		JemiTooltipBuilder tooltip = new JemiTooltipBuilder();
		getTooltip(tooltip);
		return tooltip.getTextLines();
	}

	@Override
	public void getTooltip(ITooltipBuilder tooltip) {
		List<EmiStack> stacks = getDisplayStack().getEmiStacks();
		if (!stacks.isEmpty()) {
			tooltip.add(stacks.getFirst().getName());
			if (richTooltipCallback != null) {
				richTooltipCallback.onRichTooltip(this, tooltip);
			}
		}
	}

	@Override
	public void drawTooltip(GuiGraphicsExtractor raw, int mouseX, int mouseY) {
		Screen screen = Minecraft.getInstance().gui.screen();
		if (visible && screen != null && widget != null) {
			EmiRenderHelper.drawTooltip(screen, EmiDrawContext.wrap(raw), widget.getTooltip(mouseX, mouseY), mouseX, mouseY);
		}
	}

	@Override
	public IIngredientAcceptor<?> createDisplayOverrides() {
		overrides = new JemiIngredientAcceptor(role);
		return overrides;
	}

	@Override
	public void clearDisplayOverrides() {
		overrides = null;
	}

	public EmiIngredient getDisplayStack() {
		return overrides == null || overrides.stacks.isEmpty() ? stack : overrides.build();
	}

	public static record OffsetDrawable(IDrawable drawable, int xOff, int yOff) {
	}

	public static record IngredientRenderer<T>(IIngredientType<T> type, IIngredientRenderer<T> renderer) {
	}

	public static record TankInfo(int width, int height, long capacity, boolean showCapacity) {
	}
}
