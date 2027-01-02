package dev.emi.emi.jemi.impl.extras;

import java.util.List;

import dev.emi.emi.api.widget.WidgetHolder;
import mezz.jei.api.gui.placement.HorizontalAlignment;
import mezz.jei.api.gui.placement.VerticalAlignment;
import mezz.jei.api.gui.widgets.ITextWidget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.OrderedText;

public class JemiTextWidget extends JemiPlaceable<ITextWidget> implements ITextWidget {
	private TextRenderer font;
	public int color = 0xffffffff;
	public boolean shadow = true;
	public int spacing;
	public HorizontalAlignment horizontal = HorizontalAlignment.LEFT;
	public VerticalAlignment vertical = VerticalAlignment.TOP;
	public List<StringVisitable> text;

	public JemiTextWidget(List<StringVisitable> text, int width, int height) {
		super(width, height);
		this.text = text;
	}

	void addTo(WidgetHolder holder) {
		TextRenderer renderer = font == null ? MinecraftClient.getInstance().textRenderer : font;
		if (width <= 0 || height < renderer.fontHeight) {
			return;
		}
		int step = Math.max(1, renderer.fontHeight + spacing);
		int limit = 1 + (height - renderer.fontHeight) / step;
		List<OrderedText> lines = text.stream().flatMap(line -> renderer.wrapLines(line, width).stream()).limit(limit).toList();
		int top = vertical.getYPos(height, lines.size() * step - spacing);
		holder.addDrawable(x, y, width, height, (graphics, mx, my, delta) -> {
			for (int i = 0; i < lines.size(); i++) {
				OrderedText line = lines.get(i);
				int left = horizontal.getXPos(width, renderer.getWidth(line));
				graphics.drawText(renderer, line, left, top + i * step, color, shadow);
			}
		});
	}

	@Override
	public ITextWidget setFont(TextRenderer font) {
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
