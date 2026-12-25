package dev.emi.emi.jemi.impl;

import java.util.Collection;
import java.util.List;

import com.google.common.collect.Lists;
import com.mojang.datafixers.util.Either;

import dev.emi.emi.runtime.EmiLog;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IJeiKeyMapping;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public class JemiTooltipBuilder implements ITooltipBuilder {
	private final List<Either<FormattedText, TooltipComponent>> lines = Lists.newArrayList();
	private Either<FormattedText, TooltipComponent> titleLine;
	private ClientTooltipComponent renderedTitle;

	// Slot callbacks expect an existing item name. Preserve EMI's rendered title
	// (including its custom wrapper) unless a callback actually replaces it.
	public void addSlotTitle(Component name, ClientTooltipComponent title) {
		titleLine = Either.left(name);
		renderedTitle = title;
		lines.add(titleLine);
	}

	@Override
	public void add(FormattedText component) {
		lines.add(Either.left(component));
	}

	@Override
	public void addAll(Collection<? extends FormattedText> components) {
		for (FormattedText v : components) {
			add(v);
		}
	}

	@Override
	public void add(TooltipComponent data) {
		lines.add(Either.right(data));
	}

	@Override
	public void setIngredient(ITypedIngredient<?> typedIngredient) {
		// EMI's methods bypass the vanilla tooltip render which accepts a stack, so this will do nothing
	}

	@Override
	public void clear() {
		lines.clear();
	}

	@Override
	public void clearIngredient() {
		// EMI does not support tooltip removal
	}

	@Override
	public void addKeyUsageComponent(String translationKey, IJeiKeyMapping keyMapping) {
		// EMI does not use JEI key mappings
	}

	private static Component asComponent(FormattedText text) {
		return text instanceof Component component ? component : Component.literal(text.getString());
	}

	public List<ClientTooltipComponent> toClientComponents() {
		List<ClientTooltipComponent> tooltip = Lists.newArrayList();
		for (Either<FormattedText, TooltipComponent> line : lines) {
			if (line == titleLine && renderedTitle != null) {
				tooltip.add(renderedTitle);
				continue;
			}
			line.left().ifPresent(text -> tooltip.add(ClientTooltipComponent.create(asComponent(text).getVisualOrderText())));
			line.right().ifPresent(data -> {
				try {
					tooltip.add(ClientTooltipComponent.create(data));
				} catch (Exception e) {
					EmiLog.error("Error converting TooltipComponent", e);
				}
			});
		}
		return tooltip;
	}

	public List<Component> toLegacyToComponents() {
		return lines.stream().flatMap(line -> line.left().stream()).map(JemiTooltipBuilder::asComponent).toList();
	}

	public void removeAll(List<Component> components) {
		// EMI does not support tooltip removal
	}

	@Override
	public List<Either<FormattedText, TooltipComponent>> getLines() {
		// JEI callbacks may insert, replace, or remove entries directly.
		return lines;
	}
}
