package dev.emi.emi.recipe.special;

import java.util.ArrayList;
import java.util.List;

import dev.emi.emi.EmiPort;
import dev.emi.emi.api.recipe.EmiPatternCraftingRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.GeneratedSlotWidget;
import dev.emi.emi.api.widget.SlotWidget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;

public class EmiTippedArrowRecipe extends EmiPatternCraftingRecipe {
	private static final int CENTER = 4;
	private final List<EmiStack> potions;
	private final List<EmiStack> arrows;

	public EmiTippedArrowRecipe(Identifier id) {
		this(id, BuiltInRegistries.POTION.stream().toList());
	}

	private EmiTippedArrowRecipe(Identifier id, List<Potion> effects) {
		this(id, variants(effects, Items.LINGERING_POTION, 1), variants(effects, Items.TIPPED_ARROW, 8));
	}

	private EmiTippedArrowRecipe(Identifier id, List<EmiStack> potions, List<EmiStack> arrows) {
		super(grid(potions), arrows.getFirst(), id, false);
		this.potions = potions;
		this.arrows = arrows;
	}

	private static List<EmiStack> variants(List<Potion> effects, Item item, int count) {
		List<EmiStack> stacks = new ArrayList<>(effects.size());
		for (Potion potion : effects) {
			ItemStack stack = new ItemStack(item, count);
			EmiPort.setPotion(stack, potion);
			stacks.add(EmiStack.of(stack));
		}
		return List.copyOf(stacks);
	}

	private static List<EmiIngredient> grid(List<EmiStack> potions) {
		List<EmiIngredient> inputs = new ArrayList<>(9);
		for (int i = 0; i < 9; i++) {
			inputs.add(i == CENTER ? EmiIngredient.of(potions) : EmiStack.of(Items.ARROW));
		}
		return inputs;
	}

	@Override
	public List<EmiStack> getOutputs() {
		return arrows;
	}

	@Override
	public SlotWidget getInputWidget(int slot, int x, int y) {
		return slot == CENTER ? cyclingSlot(potions, x, y) : new SlotWidget(input.get(slot), x, y);
	}

	@Override
	public SlotWidget getOutputWidget(int x, int y) {
		return cyclingSlot(arrows, x, y);
	}

	private SlotWidget cyclingSlot(List<EmiStack> variants, int x, int y) {
		// Both slots use the same seed and the same registry order.
		return new GeneratedSlotWidget(random -> variants.get(random.nextInt(variants.size())).copy(), unique, x, y);
	}
}
