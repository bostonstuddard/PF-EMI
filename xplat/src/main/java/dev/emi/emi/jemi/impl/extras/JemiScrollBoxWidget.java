package dev.emi.emi.jemi.impl.extras;

import java.util.List;

import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.widget.RecipeScrollWidget;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IScrollBoxWidget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenPos;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.OrderedText;

public class JemiScrollBoxWidget extends RecipeScrollWidget implements IScrollBoxWidget {
	private final int x, y, width, height;
	private IDrawable image;
	private List<OrderedText> lines = List.of();
	private int contentHeight;

	public JemiScrollBoxWidget(int x, int y, int width, int height) {
		this.x = x;
		this.y = y;
		this.width = Math.max(1, width);
		this.height = Math.max(1, height);
	}

	@Override
	public ScreenPos getPosition() {
		return new ScreenPos(x, y);
	}

	@Override
	public ScreenRect getArea() {
		return new ScreenRect(getPosition(), getBounds().width(), height);
	}

	@Override
	public Bounds getBounds() {
		return new Bounds(x, y, width + BAR_WIDTH, height);
	}

	@Override
	public int getContentAreaWidth() {
		return width;
	}

	@Override
	public int getContentAreaHeight() {
		return height;
	}

	@Override
	public IScrollBoxWidget setContents(IDrawable contents) {
		image = contents;
		lines = List.of();
		contentHeight = contents.getHeight();
		offset = 0;
		return this;
	}

	@Override
	public IScrollBoxWidget setContents(List<StringVisitable> text) {
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		image = null;
		lines = text.stream().flatMap(line -> font.wrapLines(line, width).stream()).toList();
		contentHeight = lines.size() * font.fontHeight;
		offset = 0;
		return this;
	}

	@Override
	protected int maxOffset() {
		return Math.max(0, contentHeight - height);
	}

	@Override
	protected int contentWidth() {
		return width;
	}

	@Override
	protected int scrollStep() {
		return 10;
	}

	@Override
	protected void drawContents(DrawContext draw, float delta) {
		draw.enableScissor(x, y, x + width, y + height);
		try {
			if (image != null) {
				image.draw(draw, x, y - offset);
			} else {
				TextRenderer font = MinecraftClient.getInstance().textRenderer;
				int end = Math.min(lines.size(), Math.ceilDiv(offset + height, font.fontHeight));
				for (int i = offset / font.fontHeight; i < end; i++) {
					draw.drawText(font, lines.get(i), x, y + i * font.fontHeight - offset, 0xff404040, false);
				}
			}
		} finally {
			draw.disableScissor();
		}
	}
}
