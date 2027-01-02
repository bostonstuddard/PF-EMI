package dev.emi.emi.jemi.impl.extras;

import java.util.List;

import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.widget.RecipeScrollWidget;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IScrollBoxWidget;
import mezz.jei.api.gui.widgets.ScrollbarVisibility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

public class JemiScrollBoxWidget extends RecipeScrollWidget implements IScrollBoxWidget {
	private final int x, y, width, height;
	private IDrawable image;
	private List<FormattedCharSequence> lines = List.of();
	private int contentHeight;
	private ScrollbarVisibility visibility = ScrollbarVisibility.DEFAULT;

	public JemiScrollBoxWidget(int x, int y, int width, int height) {
		this.x = x;
		this.y = y;
		this.width = Math.max(1, width);
		this.height = Math.max(1, height);
	}

	@Override
	public ScreenPosition getPosition() {
		return new ScreenPosition(x, y);
	}

	@Override
	public ScreenRectangle getArea() {
		return new ScreenRectangle(getPosition(), getBounds().width(), height);
	}

	@Override
	public Bounds getBounds() {
		boolean show = visibility == ScrollbarVisibility.DEFAULT || visibility == ScrollbarVisibility.AUTO_HIDE && maxOffset() > 0;
		return new Bounds(x, y, show ? width + BAR_WIDTH : width, height);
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
	public IScrollBoxWidget setScrollbarVisibility(ScrollbarVisibility visibility) {
		this.visibility = visibility;
		return this;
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
	public IScrollBoxWidget setContents(List<FormattedText> text) {
		Font font = Minecraft.getInstance().font;
		image = null;
		lines = text.stream().flatMap(line -> font.split(line, width).stream()).toList();
		contentHeight = lines.size() * font.lineHeight;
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
	protected void drawContents(GuiGraphicsExtractor draw, float delta) {
		draw.enableScissor(x, y, x + width, y + height);
		try {
			if (image != null) {
				image.draw(draw, x, y - offset);
			} else {
				Font font = Minecraft.getInstance().font;
				int end = Math.min(lines.size(), Math.ceilDiv(offset + height, font.lineHeight));
				for (int i = offset / font.lineHeight; i < end; i++) {
					draw.text(font, lines.get(i), x, y + i * font.lineHeight - offset, 0xff404040, false);
				}
			}
		} finally {
			draw.disableScissor();
		}
	}
}
