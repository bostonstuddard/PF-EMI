package dev.emi.emi.jemi.impl.extras;

import java.util.List;
import java.util.Collection;

import mezz.jei.api.gui.placement.HorizontalAlignment;
import mezz.jei.api.gui.placement.VerticalAlignment;
import mezz.jei.api.gui.widgets.ITextWidget;
import mezz.jei.api.gui.widgets.IRecipeWidgetTooltipCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;

public class JemiTextWidget extends JemiPlaceable<ITextWidget> implements ITextWidget {
	private Font font = net.minecraft.client.Minecraft.getInstance().font;
	private final List<IRecipeWidgetTooltipCallback> tooltips = new java.util.ArrayList<>();
	public int color = 0xffffffff;
	public boolean shadow = true;
	public int spacing = 0;
	public HorizontalAlignment horizontal = HorizontalAlignment.LEFT;
	public VerticalAlignment vertical = VerticalAlignment.TOP;
	public List<FormattedText> text;

	void addTo(dev.emi.emi.api.widget.WidgetHolder holder) {
		if (width <= 0 || height < font.lineHeight) {
			return;
		}
		int step = Math.max(1, font.lineHeight + spacing);
		int limit = 1 + (height - font.lineHeight) / step;
		var lines = text.stream().flatMap(line -> font.split(line, width).stream()).limit(limit).toList();
		int start = vertical.getYPos(height, lines.size() * step - spacing);
		holder.addDrawable(x, y, width, height, (graphics, mx, my, delta) -> {
			for (int i = 0; i < lines.size(); i++) {
				var line = lines.get(i);
				graphics.text(font, line, horizontal.getXPos(width, font.width(line)), start + i * step, color, shadow);
			}
		}).tooltip((mx, my) -> {
			var builder = new dev.emi.emi.jemi.impl.JemiTooltipBuilder();
			for (var callback : tooltips) {
				callback.onTooltip(builder);
			}
			return builder.toClientComponents();
		});
	}

	public JemiTextWidget(List<FormattedText> text, int width, int height) {
		super(width, height);
		this.text = text;
	}

	@Override
	public ITextWidget setFont(Font font) {
		this.font = font;
		return this;
	}

	@Override
	public ITextWidget setColor(int color) {
		this.color = color;
		return this;
	}

	@Override
	public ITextWidget setLineSpacing(int spacing) {
		this.spacing = spacing;
		return this;
	}

	@Override
	public ITextWidget setShadow(boolean shadow) {
		this.shadow = shadow;
		return this;
	}

	@Override
	public ITextWidget setTextAlignment(HorizontalAlignment horizontalAlignment) {
		this.horizontal = horizontalAlignment;
		return this;
	}

	@Override
	public ITextWidget setTextAlignment(VerticalAlignment verticalAlignment) {
		this.vertical = verticalAlignment;
		return this;
	}
	
	@Override
	public ITextWidget setTooltip(FormattedText tooltip) {
		tooltips.add(builder -> builder.add(tooltip));
		return this;
	}

	@Override
	public ITextWidget setTooltip(Collection<? extends FormattedText> tooltip) {
		tooltips.add(builder -> builder.addAll(tooltip));
		return this;
	}

	@Override
	public ITextWidget setTooltip(TooltipComponent tooltip) {
		tooltips.add(builder -> builder.add(tooltip));
		return this;
	}

	@Override
	public ITextWidget setTooltip(IRecipeWidgetTooltipCallback tooltip) {
		tooltips.add(tooltip);
		return this;
	}
}
