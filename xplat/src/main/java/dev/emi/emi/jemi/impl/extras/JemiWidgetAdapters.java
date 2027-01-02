package dev.emi.emi.jemi.impl.extras;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import dev.emi.emi.EmiPort;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.ButtonWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.jemi.impl.JemiTooltipBuilder;
import dev.emi.emi.runtime.EmiDrawContext;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IButtonWidget;
import mezz.jei.api.gui.widgets.ICycleButtonWidget;
import mezz.jei.api.gui.widgets.IDrawableWidget;
import mezz.jei.api.gui.widgets.IRecipeWidgetBuilder;
import mezz.jei.api.gui.widgets.IRecipeWidgetTooltipCallback;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public final class JemiWidgetAdapters {
	private JemiWidgetAdapters() {
	}

	abstract static class Widget<T extends IRecipeWidgetBuilder<T>> extends JemiPlaceable<T> implements IRecipeWidgetBuilder<T> {
		private final List<IRecipeWidgetTooltipCallback> callbacks = new ArrayList<>();

		Widget(int width, int height) {
			super(width, height);
		}

		abstract T self();

		abstract void addTo(WidgetHolder holder);

		@Override
		public T setTooltip(FormattedText text) {
			return setTooltip(builder -> builder.add(text));
		}

		@Override
		public T setTooltip(Collection<? extends FormattedText> lines) {
			return setTooltip(builder -> builder.addAll(lines));
		}

		@Override
		public T setTooltip(TooltipComponent data) {
			return setTooltip(builder -> builder.add(data));
		}

		@Override
		public T setTooltip(IRecipeWidgetTooltipCallback callback) {
			callbacks.add(callback);
			return self();
		}

		List<ClientTooltipComponent> tooltip() {
			if (callbacks.isEmpty()) {
				return List.of();
			}
			JemiTooltipBuilder builder = new JemiTooltipBuilder();
			for (IRecipeWidgetTooltipCallback callback : callbacks) {
				callback.onTooltip(builder);
			}
			return builder.toClientComponents();
		}
	}

	static final class Drawable extends Widget<IDrawableWidget> implements IDrawableWidget {
		private final JemiWidgetBuilder content;

		Drawable(JemiWidgetBuilder content) {
			super(content.width, content.height);
			this.content = content;
		}

		Drawable(int width, int height) {
			super(width, height);
			this.content = null;
		}

		@Override
		IDrawableWidget self() {
			return this;
		}

		@Override
		void addTo(WidgetHolder holder) {
			if (content != null) {
				content.setPosition(x, y).addWidgets(holder);
			}
			holder.addTooltip((mx, my) -> tooltip(), x, y, width, height);
		}
	}

	abstract static class Control<T extends IButtonWidget<T>> extends Widget<T> implements IButtonWidget<T> {
		private static final Identifier NORMAL = EmiPort.id("widget/button");
		private static final Identifier HOVER = EmiPort.id("widget/button_highlighted");
		private static final Identifier DISABLED = EmiPort.id("widget/button_disabled");

		private boolean visible = true;
		private boolean active = true;
		Supplier<Component> label;
		Supplier<IDrawable> icon;

		Control(int width, int height) {
			super(width, height);
		}

		@Override
		public T setMessage(Component message) {
			label = () -> message;
			return self();
		}

		@Override
		public T setIcon(IDrawable drawable) {
			icon = () -> drawable;
			return self();
		}

		@Override
		public T setActive(boolean active) {
			this.active = active;
			return self();
		}

		@Override
		public T setVisible(boolean visible) {
			this.visible = visible;
			return self();
		}

		boolean enabled() {
			return visible && active;
		}

		abstract void press();

		@Override
		void addTo(WidgetHolder holder) {
			holder.add(new ButtonWidget(x, y, width, height, 0, 0, NORMAL, this::enabled, (mx, my, button) -> press()) {
				@Override
				public Bounds getBounds() {
					return visible ? super.getBounds() : Bounds.EMPTY;
				}

				@Override
				public boolean mouseClicked(int mouseX, int mouseY, int button) {
					return button == 0 && enabled() && getBounds().contains(mouseX, mouseY)
						&& super.mouseClicked(mouseX, mouseY, button);
				}

				@Override
				public List<ClientTooltipComponent> getTooltip(int mouseX, int mouseY) {
					return visible ? tooltip() : List.of();
				}

				@Override
				public void extractRenderState(GuiGraphicsExtractor draw, int mouseX, int mouseY, float delta) {
					if (!visible) {
						return;
					}
					Identifier background = !enabled() ? DISABLED : getBounds().contains(mouseX, mouseY) ? HOVER : NORMAL;
					draw.blitSprite(RenderPipelines.GUI_TEXTURED, background, x, y, width, height);
					IDrawable image = icon == null ? null : icon.get();
					if (image != null) {
						image.draw(draw, x + (width - image.getWidth()) / 2, y + (height - image.getHeight()) / 2);
					} else if (label != null) {
						EmiDrawContext.wrap(draw).drawCenteredTextWithShadow(label.get(), x + width / 2, y + (height - 9) / 2,
							enabled() ? 0xffffffff : 0xffa0a0a0);
					}
				}
			});
		}
	}

	static final class Button extends Control<Button> {
		private final Runnable onPress;

		Button(int width, int height, Runnable onPress) {
			super(width, height);
			this.onPress = onPress;
		}

		@Override
		Button self() {
			return this;
		}

		@Override
		void press() {
			onPress.run();
		}
	}

	static final class Cycle<T> extends Control<ICycleButtonWidget<T>> implements ICycleButtonWidget<T> {
		private final List<T> values;
		private final Consumer<T> onChange;
		private T value;

		Cycle(int width, int height, List<T> values, T value, Consumer<T> onChange) {
			super(width, height);
			this.values = List.copyOf(values);
			this.value = value;
			this.onChange = onChange;
		}

		@Override
		ICycleButtonWidget<T> self() {
			return this;
		}

		@Override
		boolean enabled() {
			return !values.isEmpty() && super.enabled();
		}

		@Override
		void press() {
			if (enabled()) {
				value = values.get((values.indexOf(value) + 1) % values.size());
				onChange.accept(value);
			}
		}

		@Override
		public ICycleButtonWidget<T> setMessage(Function<T, Component> message) {
			label = () -> message.apply(value);
			return this;
		}

		@Override
		public ICycleButtonWidget<T> setIcon(Function<T, IDrawable> provider) {
			icon = () -> provider.apply(value);
			return this;
		}

		@Override
		public T getValue() {
			return value;
		}

		@Override
		public ICycleButtonWidget<T> setValue(T value) {
			this.value = value;
			return this;
		}
	}
}
