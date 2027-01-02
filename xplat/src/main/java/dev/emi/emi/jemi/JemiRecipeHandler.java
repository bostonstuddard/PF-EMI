package dev.emi.emi.jemi;

import java.util.ArrayList;
import java.util.List;

import dev.emi.emi.EmiPort;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.RecipeFillButtonWidget;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.Widget;
import dev.emi.emi.jemi.impl.JemiRecipeLayoutBuilder;
import dev.emi.emi.jemi.impl.JemiRecipeSlot;
import dev.emi.emi.jemi.impl.JemiRecipeSlotBuilder;
import dev.emi.emi.jemi.impl.JemiRecipeSlotsView;
import dev.emi.emi.jemi.widget.JemiSlotWidget;
import dev.emi.emi.jemi.widget.JemiTankWidget;
import dev.emi.emi.runtime.EmiDrawContext;
import dev.emi.emi.runtime.EmiLog;
import dev.emi.emi.screen.EmiScreenManager;
import mezz.jei.api.constants.ModIds;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.RecipeHolder;

public class JemiRecipeHandler<T extends AbstractContainerMenu, R> implements EmiRecipeHandler<T> {
	private static final Identifier UNIVERSAL_RECIPE_TRANSFER_ID = Identifier.fromNamespaceAndPath(ModIds.JEI_ID, "universal_recipe_transfer_handler");

	private final IRecipeType<R> type;
	private final boolean isUniversal;
	public IRecipeTransferHandler<T, R> handler;

	public JemiRecipeHandler(IRecipeTransferHandler<T, R> handler) {
		this.handler = handler;
		this.type = handler.getRecipeType();
		this.isUniversal = isUniversalType(type);
	}

	private static boolean isUniversalType(IRecipeType<?> type) {
		return type != null && UNIVERSAL_RECIPE_TRANSFER_ID.equals(type.getUid());
	}

	@Override
	public boolean alwaysDisplaySupport(EmiRecipe recipe) {
		return type != null;
	}

	@Override
	public EmiPlayerInventory getInventory(AbstractContainerScreen<T> screen) {
		List<EmiStack> stacks = new ArrayList<>();
		for (Slot slot : screen.getMenu().slots) {
			if (slot.container instanceof Inventory && slot.hasItem()) {
				stacks.add(EmiStack.of(slot.getItem()));
			}
		}
		return new EmiPlayerInventory(stacks);
	}

	@Override
	public boolean supportsRecipe(EmiRecipe recipe) {
		return recipe.supportsRecipeTree() && (isUniversal || type == null || getRawRecipe(recipe) != null);
	}

	@Override
	public boolean canCraft(EmiRecipe recipe, EmiCraftContext<T> context) {
		IRecipeTransferError err = jeiCraft(recipe, context, false, null);
		return err == null || err.getType().allowsTransfer;
	}

	@Override
	public boolean craft(EmiRecipe recipe, EmiCraftContext<T> context) {
		IRecipeTransferError err = jeiCraft(recipe, context, true, null);
		if (err != null && !err.getType().allowsTransfer) {
			return false;
		}
		Minecraft.getInstance().gui.setScreen(context.getScreen());
		return true;
	}

	@Override
	public void render(EmiRecipe recipe, EmiCraftContext<T> context, List<Widget> widgets, GuiGraphicsExtractor raw) {
		R rawRecipe = getRawRecipe(recipe);
		JemiRecipeSlotsView view = createSlotsView(recipe, rawRecipe, type, widgets);
		if (view == null) {
			return;
		}
		IRecipeTransferError error = jeiCraft(recipe, context, false, view);
		if (error == null) {
			return;
		}
		EmiDrawContext draw = EmiDrawContext.wrap(raw);
		if (error.getType() == IRecipeTransferError.Type.COSMETIC) {
			for (Widget widget : widgets) {
				if (widget instanceof RecipeFillButtonWidget) {
					Bounds bounds = widget.getBounds();
					draw.fill(bounds.x(), bounds.y(), bounds.width(), bounds.height(), error.getButtonHighlightColor());
				}
			}
		}

		// Let JEI mark the missing slots without drawing its own overlay.
		for (IRecipeSlotView slot : view.getSlotViews()) {
			if (slot instanceof JemiRecipeSlot target) {
				target.highlight = 0;
			}
		}
		raw.enableScissor(0, 0, 0, 0);
		try {
			error.showError(raw, EmiScreenManager.lastMouseX, EmiScreenManager.lastMouseY, view, 0, 0);
		} catch (RuntimeException | LinkageError e) {
			EmiLog.error("Could not display JEI transfer error", e);
		} finally {
			raw.disableScissor();
		}
		for (IRecipeSlotView slot : view.getSlotViews()) {
			if (slot instanceof JemiRecipeSlot target && target.visible && target.highlight != 0 && !target.isEmpty()) {
				Bounds bounds = target.widget == null ? new Bounds(target.x, target.y, 18, 18) : target.widget.getBounds();
				draw.fill(bounds.x(), bounds.y(), bounds.width(), bounds.height(), target.highlight);
			}
		}
	}

	@SuppressWarnings({"unchecked", "removal"})
	private IRecipeTransferError jeiCraft(EmiRecipe recipe, EmiCraftContext<T> context, boolean craft, JemiRecipeSlotsView view) {
		try {
			Minecraft client = Minecraft.getInstance();
			R rawRecipe = getRawRecipe(recipe);

			if (view == null) {
				view = createSlotsView(recipe, rawRecipe, type, List.of());
			}

			if (view == null) {
				return () -> IRecipeTransferError.Type.INTERNAL;
			}

			R recipeArg;
			if (rawRecipe != null) {
				recipeArg = rawRecipe;
			} else if (isUniversal) {
				recipeArg = (R) recipe;
			} else {
				return () -> IRecipeTransferError.Type.INTERNAL;
			}

			return handler.transferRecipe(context.getScreenHandler(), recipeArg, view, client.player, context.getAmount() > 1, craft);
		} catch (Exception e) {
			EmiLog.error("Error executing JEI craft", e);
		}
		return () -> IRecipeTransferError.Type.INTERNAL;
	}

	public static <R> JemiRecipeSlotsView createSlotsView(EmiRecipe recipe, R rawRecipe, IRecipeType<R> type, List<Widget> widgets) {
		// Use the active layout so highlights follow scrolled and resized slots.
		if (recipe instanceof JemiRecipe<?> && !widgets.isEmpty()) {
			List<JemiRecipeSlot> displayed = new ArrayList<>();
			for (Widget widget : widgets) {
				if (widget instanceof JemiSlotWidget item) {
					displayed.add(item.slot);
				} else if (widget instanceof JemiTankWidget tank) {
					displayed.add(tank.slot);
				}
			}
			if (!displayed.isEmpty()) {
				return new JemiRecipeSlotsView(displayed);
			}
		}
		if (recipe instanceof JemiRecipe<?> wrapped && wrapped.cachedSlotsView instanceof JemiRecipeSlotsView view) {
			return view;
		}
		if (rawRecipe != null) {
			IRecipeCategory<?> category = recipe instanceof JemiRecipe<?> wrapped
				? wrapped.category : JemiPlugin.getJeiCategory(recipe.getCategory());
			if (category != null) {
				try {
					@SuppressWarnings("unchecked")
					IRecipeCategory<R> typed = (IRecipeCategory<R>) category;
					JemiRecipeLayoutBuilder layout = JemiRecipeLayoutBuilder.create(typed, rawRecipe);
					if (!layout.slots.isEmpty()) {
						return new JemiRecipeSlotsView(layout.slots.stream().map(JemiRecipeSlot::new).toList());
					}
				} catch (RuntimeException | LinkageError e) {
					EmiLog.error("Could not read JEI layout for " + recipe.getId(), e);
				}
			}
		}

		List<SlotWidget> positions = new ArrayList<>();
		for (Widget widget : widgets) {
			if (widget instanceof SlotWidget slot) {
				positions.add(slot);
			}
		}
		List<JemiRecipeSlot> slots = new ArrayList<>();
		addSlots(slots, positions, recipe.getOutputs(), RecipeIngredientRole.OUTPUT);
		addSlots(slots, positions, transferInputs(recipe), RecipeIngredientRole.INPUT);
		addSlots(slots, positions, recipe.getCatalysts(), RecipeIngredientRole.RENDER_ONLY);
		return new JemiRecipeSlotsView(slots);
	}

	private static List<EmiIngredient> transferInputs(EmiRecipe recipe) {
		List<EmiIngredient> inputs = recipe.getInputs();
		if (recipe.getCategory() != VanillaEmiRecipeCategories.CRAFTING || inputs.size() > 9) {
			return inputs;
		}
		// JEI transfer handlers expect a complete 3x3 grid, including unused cells.
		List<EmiIngredient> grid = new ArrayList<>(java.util.Collections.nCopies(9, EmiStack.EMPTY));
		int offset = 0;
		boolean compact = false;
		if (recipe instanceof EmiCraftingRecipe crafting) {
			if (crafting.shapeless) {
				compact = inputs.size() <= 4;
				offset = inputs.size() == 1 ? 4 : 0;
			} else {
				offset = (crafting.canFit(1, 3) ? 1 : 0) + (crafting.canFit(3, 1) ? 3 : 0);
			}
		}
		for (int i = 0; i < inputs.size(); i++) {
			int cell = offset + i + (compact ? i / 2 : 0);
			if (cell < grid.size()) {
				grid.set(cell, inputs.get(i));
			}
		}
		return grid;
	}

	@SuppressWarnings("unchecked")
	private R getRawRecipe(EmiRecipe recipe) {
		if (recipe instanceof JemiRecipe<?> wrapped && accepts(wrapped.recipe)) {
			return (R) wrapped.recipe;
		}
		RecipeHolder<?> entry = EmiPort.getRecipe(recipe.getId());
		return accepts(entry) ? (R) entry : null;
	}

	private boolean accepts(Object value) {
		return value != null && (type == null || type.getRecipeClass() == null || type.getRecipeClass().isInstance(value));
	}

	private static void addSlots(List<JemiRecipeSlot> slots, List<SlotWidget> widgets,
			List<? extends EmiIngredient> ingredients, RecipeIngredientRole role) {
		for (EmiIngredient ingredient : ingredients) {
			Bounds bounds = Bounds.EMPTY;
			for (int i = 0; i < widgets.size(); i++) {
				if (widgets.get(i).getStack() == ingredient) {
					bounds = widgets.remove(i).getBounds();
					break;
				}
			}
			JemiRecipeSlotBuilder slot = new JemiRecipeSlotBuilder(role, bounds.x(), bounds.y());
			slot.acceptor.stacks.addAll(ingredient.getEmiStacks());
			slots.add(new JemiRecipeSlot(slot));
		}
	}
}
