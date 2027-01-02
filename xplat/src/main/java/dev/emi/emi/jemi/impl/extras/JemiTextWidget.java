package dev.emi.emi.jemi.impl.extras;

import java.util.List;

import dev.emi.emi.api.widget.WidgetHolder;
import mezz.jei.api.gui.placement.HorizontalAlignment;
import mezz.jei.api.gui.placement.VerticalAlignment;
import mezz.jei.api.gui.widgets.ITextWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

public class JemiTextWidget extends JemiWidgetAdapters.Widget<ITextWidget> implements ITextWidget {
	private Font font;
	public int color = 0xffffffff;
	public boolean shadow = true;
	public int spacing;
	public HorizontalAlignment horizontal = HorizontalAlignment.LEFT;
	public VerticalAlignment vertical = VerticalAlignment.TOP;
	public List<FormattedText> text;

	public JemiTextWidget(List<FormattedText> text, int width, int height) {
		super(width, height);
		this.text = text;
	}

	@Override
	ITextWidget self() {
		return this;
	}

	@Override
	void addTo(WidgetHolder holder) {
		Font renderer = font == null ? Minecraft.getInstance().font : font;
		if (width <= 0 || height < renderer.lineHeight) {
			return;
		}
		int step = Math.max(1, renderer.lineHeight + spacing);
		int limit = 1 + (height - renderer.lineHeight) / step;
		List<FormattedCharSequence> lines = text.stream().flatMap(line -> renderer.split(line, width).stream()).limit(limit).toList();
		int top = vertical.getYPos(height, lines.size() * step - spacing);
		holder.addDrawable(x, y, width, height, (graphics, mx, my, delta) -> {
			for (int i = 0; i < lines.size(); i++) {
				FormattedCharSequence line = lines.get(i);
				int left = horizontal.getXPos(width, renderer.width(line));
				graphics.text(renderer, line, left, top + i * step, color, shadow);
			}
		}).tooltip((mx, my) -> tooltip());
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
}
