package dev.emi.emi.jemi;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.google.common.collect.Lists;

import dev.emi.emi.EmiPort;
import dev.emi.emi.EmiUtil;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.Widget;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.jemi.impl.JemiIngredientAcceptor;
import dev.emi.emi.jemi.impl.JemiRecipeLayoutBuilder;
import dev.emi.emi.jemi.impl.JemiRecipeSlot;
import dev.emi.emi.jemi.impl.JemiRecipeSlotBuilder;
import dev.emi.emi.jemi.impl.JemiRecipeSlotDrawablesView;
import dev.emi.emi.jemi.impl.JemiRecipeSlotsView;
import dev.emi.emi.jemi.impl.JemiTooltipBuilder;
import dev.emi.emi.jemi.impl.extras.JemiRecipeExtrasBuilder;
import dev.emi.emi.jemi.impl.extras.JemiWidgetBuilder;
import dev.emi.emi.jemi.widget.JemiSlotWidget;
import dev.emi.emi.jemi.widget.JemiTankWidget;
import dev.emi.emi.runtime.EmiDrawContext;
import dev.emi.emi.runtime.EmiLog;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeHolder;

public class JemiRecipe<T> implements EmiRecipe {
	public List<EmiIngredient> inputs = Lists.newArrayList();
	public List<EmiIngredient> catalysts = Lists.newArrayList();
	public List<EmiStack> outputs = Lists.newArrayList();
	public EmiRecipeCategory recipeCategory;
	public Identifier originalId, id;
	public IRecipeCategory<T> category;
	public T recipe;
	public boolean allowTree = true;
	public IRecipeSlotsView cachedSlotsView;
	public Set<String> catalystSlotNames;

	public JemiRecipe(EmiRecipeCategory recipeCategory, IRecipeCategory<T> category, T recipe) {
		this.recipeCategory = recipeCategory;
		this.category = category;
		this.recipe = recipe;
		this.originalId = category.getIdentifier(recipe);
		if (this.originalId != null) {
			this.id = EmiPort.id("jei", "/" + EmiUtil.subId(this.originalId));
		}
		catalystSlotNames = JemiCatalystDetector.detectCatalystSlotNames(recipe);
		JemiRecipeLayoutBuilder layout = createLayout();
		cachedSlotsView = new JemiRecipeSlotsView(layout.slots.stream().map(JemiRecipeSlot::new).toList());
		for (JemiIngredientAcceptor ingredient : layout.ingredients) {
			EmiIngredient stack = ingredient.build();
			if (ingredient.catalyst || ingredient.role == RecipeIngredientRole.RENDER_ONLY) {
				if (!stack.isEmpty()) {
					catalysts.add(stack);
				}
			} else if (ingredient.role == RecipeIngredientRole.INPUT) {
				inputs.add(stack);
			} else if (ingredient.role == RecipeIngredientRole.OUTPUT) {
				List<EmiStack> results = stack.getEmiStacks();
				allowTree &= results.size() <= 1;
				outputs.addAll(results);
			}
		}
	}

	private JemiRecipeLayoutBuilder createLayout() {
		JemiRecipeLayoutBuilder layout = JemiRecipeLayoutBuilder.create(category, recipe);
		if (!catalystSlotNames.isEmpty()) {
			for (JemiRecipeSlotBuilder slot : layout.slots) {
				slot.acceptor.catalyst = slot.acceptor.role == RecipeIngredientRole.INPUT
					&& slot.name.filter(catalystSlotNames::contains).isPresent();
			}
		}
		return layout;
	}

	@Override
	public EmiRecipeCategory getCategory() {
		return recipeCategory;
	}

	@Override
	public @Nullable RecipeHolder<?> getBackingRecipe() {
		return EmiPort.getRecipe(originalId);
	}

	@Override
	public @Nullable Identifier getId() {
		return id;
	}

	@Override
	public List<EmiIngredient> getInputs() {
		return inputs;
	}

	@Override
	public List<EmiIngredient> getCatalysts() {
		return catalysts;
	}

	@Override
	public List<EmiStack> getOutputs() {
		return outputs;
	}

	@Override
	public int getDisplayWidth() {
		return category.getWidth();
	}

	@Override
	public int getDisplayHeight() {
		return category.getHeight();
	}

	@Override
	public boolean supportsRecipeTree() {
		return allowTree && EmiRecipe.super.supportsRecipeTree();
	}

	@Override
	public void addWidgets(WidgetHolder widgets) {
		IFocusGroup focus = JemiPlugin.runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
		Optional<IRecipeLayoutDrawable<T>> drawable = JemiPlugin.runtime.getRecipeManager().createRecipeLayoutDrawable(category, recipe, focus);
		drawable.ifPresent(layout -> widgets.add(new JemiWidget(0, 0, getDisplayWidth(), getDisplayHeight(), layout)));

		// Extras may reposition the slots before EMI measures their bounds.
		List<JemiRecipeSlot> slots = createLayout().slots.stream().map(JemiRecipeSlot::new).toList();
		JemiRecipeExtrasBuilder extras = new JemiRecipeExtrasBuilder(new JemiRecipeSlotDrawablesView(slots));
		try {
			category.createRecipeExtras(extras, recipe, focus);
			for (JemiWidgetBuilder builder : extras.widgets) {
				builder.addWidgets(widgets);
			}
		} catch (RuntimeException | LinkageError e) {
			EmiLog.error("Could not add JEI extras for " + originalId, e);
		}

		for (JemiRecipeSlot slot : slots) {
			SlotWidget widget = slot.tankInfo != null && slot.getAllIngredients().anyMatch(i -> i.getType() == JemiUtil.getFluidType())
				? new JemiTankWidget(slot, this) : new JemiSlotWidget(slot, this);
			if (slot.catalyst && !slot.isEmpty()) {
				widget.catalyst(true);
			}
			widgets.add(widget);
		}
	}

	public class JemiWidget extends Widget {

		private final IRecipeLayoutDrawable<T> recipeLayoutDrawable;

		public IRecipeLayoutDrawable<T> getLayout() {
			return recipeLayoutDrawable;
		}
		private final Bounds bounds;
		private final int x, y;

		public JemiWidget(int x, int y, int w, int h, IRecipeLayoutDrawable<T> recipeLayoutDrawable) {
			this.recipeLayoutDrawable = recipeLayoutDrawable;
			this.bounds = new Bounds(x, y, w, h);
			this.x = x;
			this.y = y;
		}

		@Override
		public Bounds getBounds() {
			return bounds;
		}

		@Override
		public void extractRenderState(GuiGraphicsExtractor draw, int mouseX, int mouseY, float delta) {
			EmiDrawContext context = EmiDrawContext.wrap(draw);
			context.push();
			try {
				context.matrices().translate(x, y);
				category.draw(recipe, recipeLayoutDrawable.getRecipeSlotsView(), context.raw(), mouseX - x, mouseY - y);
			} finally {
				context.pop();
			}
		}

		@Override
		public List<ClientTooltipComponent> getTooltip(int mouseX, int mouseY) {
			JemiTooltipBuilder builder = new JemiTooltipBuilder();
			category.getTooltip(builder, recipe, recipeLayoutDrawable.getRecipeSlotsView(), mouseX - x, mouseY - y);
			return builder.toClientComponents();
		}
	}
}
