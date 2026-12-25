package dev.emi.emi.jemi.runtime;

import dev.emi.emi.config.SidebarType;
import dev.emi.emi.screen.EmiScreenBase;
import dev.emi.emi.screen.EmiScreenManager;
import dev.emi.emi.screen.EmiScreenManager.SidebarPanel;
import mezz.jei.api.gui.buttons.ButtonSnapshot;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jetbrains.annotations.Nullable;

abstract class JemiOverlay {
	private static final ScreenRectangle EMPTY = new ScreenRectangle(0, 0, 0, 0);
	private final SidebarType type;

	JemiOverlay(SidebarType type) {
		this.type = type;
	}

	private @Nullable SidebarPanel layout() {
		if (EmiScreenBase.getCurrent().isEmpty()) {
			return null;
		}
		var panel = EmiScreenManager.getConfiguredPanel(type);
		return panel != null && panel.space != null && panel.space.pageSize > 0 ? panel : null;
	}

	public boolean isListDisplayed() {
		var panel = layout();
		return panel != null && panel.getType() == type && panel.isVisible();
	}

	public boolean hasRoom() {
		return layout() != null;
	}

	public ScreenRectangle getBounds() {
		var panel = layout();
		if (panel == null) {
			return EMPTY;
		}
		var b = panel.getBounds();
		return new ScreenRectangle(b.x(), b.y(), b.width(), b.height());
	}

	public ScreenRectangle getGridBounds() {
		var panel = layout();
		if (panel == null) {
			return EMPTY;
		}
		var grid = panel.space;
		return new ScreenRectangle(grid.tx, grid.ty, grid.tw * EmiScreenManager.ENTRY_SIZE,
			grid.th * EmiScreenManager.ENTRY_SIZE);
	}

	public int getPageCount() {
		var panel = layout();
		if (panel == null || panel.getType() != type) {
			return 0;
		}
		return 1 + Math.max(0, panel.space.getStacks().size() - 1) / panel.space.pageSize;
	}

	public int getPageIndex() {
		var panel = layout();
		int count = getPageCount();
		return panel == null || count == 0 ? 0 : Math.floorMod(panel.page, count);
	}

	private ButtonSnapshot button(boolean next) {
		var panel = layout();
		if (panel == null || !panel.header || panel.getType() != type) {
			return new ButtonSnapshot(EMPTY, false, false);
		}
		var widget = next ? panel.pageRight : panel.pageLeft;
		var bounds = new ScreenRectangle(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
		return new ButtonSnapshot(bounds, panel.isVisible() && widget.isVisible(), panel.hasMultiplePages());
	}

	public ButtonSnapshot getNextButton() {
		return button(true);
	}

	public ButtonSnapshot getBackButton() {
		return button(false);
	}
}
