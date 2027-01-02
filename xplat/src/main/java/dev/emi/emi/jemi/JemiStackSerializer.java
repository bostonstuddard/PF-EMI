package dev.emi.emi.jemi;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.serializer.EmiIngredientSerializer;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.util.JsonHelper;

@SuppressWarnings("rawtypes")
public class JemiStackSerializer implements EmiIngredientSerializer<JemiStack> {
	private final IIngredientManager manager;

	public JemiStackSerializer(IIngredientManager manager) {
		this.manager = manager;
	}

	@Override
	public String getType() {
		return "jemi";
	}
	
	public EmiStack create(String uid, long amount) {
		// Older favorites only stored the ingredient UID.
		for (IIngredientType<?> type : manager.getRegisteredIngredientTypes()) {
			EmiStack stack = findIngredient(type, uid, amount);
			if (!stack.isEmpty()) {
				return stack;
			}
		}
		return EmiStack.EMPTY;
	}

	private <T> EmiStack findIngredient(IIngredientType<T> type, String uid, long amount) {
		if (type == VanillaTypes.ITEM_STACK || type == JemiUtil.getFluidType()) {
			return EmiStack.EMPTY;
		}
		IIngredientHelper<T> helper = manager.getIngredientHelper(type);
		for (T ingredient : manager.getAllIngredients(type)) {
			if (uid.equals(String.valueOf(helper.getUid(ingredient, UidContext.Ingredient)))) {
				EmiStack stack = JemiUtil.getStack(type, ingredient);
				if (!stack.isEmpty()) {
					return stack.setAmount(amount);
				}
			}
		}
		return EmiStack.EMPTY;
	}

	@Override
	public EmiIngredient deserialize(JsonElement element) {
		JsonObject json = element.getAsJsonObject();
		String uid = JsonHelper.getString(json, "uid");
		long amount = JsonHelper.getLong(json, "amount", 1);
		float chance = JsonHelper.getFloat(json, "chance", 1);
		EmiStack remainder = EmiStack.EMPTY;
		if (JsonHelper.hasElement(json, "remainder")) {
			EmiIngredient ing = EmiIngredientSerializer.getDeserialized(json.get("remainder"));
			if (ing instanceof EmiStack stack) {
				remainder = stack;
			}
		}
		EmiStack stack = json.has("ingredient_type")
			? manager.getIngredientTypeForUid(json.get("ingredient_type").getAsString())
				.map(type -> findIngredient(type, uid, amount)).orElse(EmiStack.EMPTY)
			: create(uid, amount);
		if (stack.isEmpty()) {
			return EmiStack.EMPTY;
		}
		if (chance != 1) {
			stack.setChance(chance);
		}
		if (!remainder.isEmpty()) {
			stack.setRemainder(remainder);
		}
		return stack;
	}

	@Override
	public JsonElement serialize(JemiStack stack) {
		JsonObject json = new JsonObject();
		json.addProperty("type", getType());
		json.addProperty("ingredient_type", stack.getJeiType().getUid());
		json.addProperty("uid", stack.getJeiUid());
		if (stack.getAmount() != 1) {
			json.addProperty("amount", stack.getAmount());
		}
		if (stack.getChance() != 1) {
			json.addProperty("chance", stack.getChance());
		}
		if (!stack.getRemainder().isEmpty()) {
			EmiStack remainder = stack.getRemainder();
			if (!remainder.getRemainder().isEmpty()) {
				remainder = remainder.copy().setRemainder(EmiStack.EMPTY);
			}
			JsonElement remainderElement = EmiIngredientSerializer.getSerialized(remainder);
			if (remainderElement != null) {
				json.add("remainder", remainderElement);
			}
		}
		return json;
	}
}
