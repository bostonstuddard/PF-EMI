package dev.emi.emi.jemi.impl;

import java.util.Collection;
import java.util.List;

import com.google.common.collect.Lists;
import com.mojang.datafixers.util.Either;

import dev.emi.emi.EmiPort;
import dev.emi.emi.runtime.EmiLog;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IJeiKeyMapping;
import net.minecraft.client.gui.tooltip.TooltipComponent;
import net.minecraft.item.tooltip.TooltipData;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;

public class JemiTooltipBuilder implements ITooltipBuilder {
	private final List<Either<StringVisitable, TooltipData>> lines = Lists.newArrayList();
	private Either<StringVisitable, TooltipData> titleLine;
	private TooltipComponent renderedTitle;

	// Slot callbacks expect an existing item name. Preserve EMI's rendered title
	// (including its custom wrapper) unless a callback actually replaces it.
	public void addSlotTitle(Text name, TooltipComponent title) {
		titleLine = Either.left(name);
		renderedTitle = title;
		lines.add(titleLine);
	}

	@Override
	public void add(StringVisitable component) {
		lines.add(Either.left(component));
	}

	@Override
	public void addAll(Collection<? extends StringVisitable> components) {
		for (StringVisitable v : components) {
			add(v);
		}
	}

	@Override
	public void add(TooltipData data) {
		lines.add(Either.right(data));
	}

	@Override
	public void setIngredient(ITypedIngredient<?> typedIngredient) {
	}

	@Override
	public void clear() {
		lines.clear();
		titleLine = null;
		renderedTitle = null;
	}

	@Override
	public void clearIngredient() {
	}

	@Override
	public void addKeyUsageComponent(String translationKey, IJeiKeyMapping keyMapping) {
	}

	private static Text asComponent(StringVisitable text) {
		return text instanceof Text component ? component : EmiPort.copyText(text);
	}

	public List<TooltipComponent> toClientComponents() {
		List<TooltipComponent> tooltip = Lists.newArrayList();
		for (Either<StringVisitable, TooltipData> line : lines) {
			if (line == titleLine && renderedTitle != null) {
				tooltip.add(renderedTitle);
				continue;
			}
			line.left().ifPresent(text -> tooltip.add(TooltipComponent.of(asComponent(text).asOrderedText())));
			line.right().ifPresent(data -> {
				try {
					tooltip.add(TooltipComponent.of(data));
				} catch (RuntimeException | LinkageError e) {
					EmiLog.error("Error converting TooltipComponent", e);
				}
			});
		}
		return tooltip;
	}

	public List<Text> getTextLines() {
		return lines.stream().flatMap(line -> line.left().stream()).map(JemiTooltipBuilder::asComponent).toList();
	}

	public void removeAll(List<Text> components) {
		lines.removeIf(line -> line.left().filter(components::contains).isPresent());
	}

	@Override
	public List<Either<StringVisitable, TooltipData>> getLines() {
		// JEI callbacks may insert, replace, or remove entries directly.
		return lines;
	}
}
