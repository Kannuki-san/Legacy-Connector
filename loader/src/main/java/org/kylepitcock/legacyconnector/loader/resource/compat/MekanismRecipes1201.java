package org.kylepitcock.legacyconnector.loader.resource.compat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.kylepitcock.legacyconnector.loader.resource.DataConverter1201;

/**
 * Recipes of Mekanism ({@code mekanism:purifying}, {@code mekanism:dissolution}, ...) written for Mekanism 10.4
 * (Minecraft 1.20.1) in the format of Mekanism 10.7 (1.21.1), which every add-on's ore-processing data relies on.
 * The 10.7 chemical unification (gas / infusion / pigment / slurry became one chemical registry, the same change
 * the class bridge in the library tables handles) reached the recipe JSON too:
 * <ul>
 *   <li>field names went snake case ({@code itemInput} is {@code item_input}, {@code secondaryChance} is
 *       {@code secondary_chance}); the per-chemical-type fields folded into one ({@code gasInput} /
 *       {@code slurryInput} are {@code chemical_input}, {@code leftGasOutput} is {@code left_chemical_output});</li>
 *   <li>a chemical ingredient {@code {amount, gas|slurry|pigment|infuse_type}} is {@code {amount, chemical}}
 *       (a {@code tag} ingredient keeps its shape), and {@code chemicalType} is gone;</li>
 *   <li>an item ingredient {@code {ingredient, amount}} is the ingredient itself with a {@code count}
 *       (an array of alternatives is a {@code neoforge:compound} ingredient);</li>
 *   <li>outputs are stacks by {@code id}: {@code {item, count}} and {@code {gas|slurry|pigment|fluid, amount}}
 *       both became {@code {id, count|amount}};</li>
 *   <li>{@code mekanism:gas_conversion} and {@code mekanism:infusion_conversion} merged into
 *       {@code mekanism:chemical_conversion};</li>
 *   <li>the item-and-chemical recipes say {@code per_tick_usage}: true for the ones that drew the chemical
 *       continuously in 10.4 (compressing, dissolution, injecting, purifying), false for the ones that took it
 *       up front (metallurgic infusing, nucleosynthesizing, painting).</li>
 * </ul>
 * {@code mekanism:mek_data} is a shaped recipe and is converted by the generic shaped path, not here.
 * Shapes were taken from the recipe data of the real 10.4.16 and 10.7.19 jars.
 */
final class MekanismRecipes1201 {
    private MekanismRecipes1201() {}

    static boolean handles(String type) {
        return type.startsWith("mekanism:") && !type.equals("mekanism:mek_data");
    }

    static void convert(JsonObject o, String type, DataConverter1201.Ctx c) {
        c.hit("mekanism_recipe");
        String t = type.substring("mekanism:".length());
        if (t.equals("gas_conversion") || t.equals("infusion_conversion")) {
            o.addProperty("type", "mekanism:chemical_conversion");
            t = "chemical_conversion";
        }
        o.remove("chemicalType");
        rename(o, "chemicalInput", "chemical_input");
        rename(o, "gasInput", "chemical_input");
        rename(o, "slurryInput", "chemical_input");
        rename(o, "itemInput", "item_input");
        rename(o, "fluidInput", "fluid_input");
        rename(o, "leftInput", "left_input");
        rename(o, "rightInput", "right_input");
        rename(o, "mainInput", "main_input");
        rename(o, "extraInput", "extra_input");
        rename(o, "gasOutput", "chemical_output");
        rename(o, "fluidOutput", "fluid_output");
        rename(o, "itemOutput", "item_output");
        rename(o, "leftGasOutput", "left_chemical_output");
        rename(o, "rightGasOutput", "right_chemical_output");
        rename(o, "mainOutput", "main_output");
        rename(o, "secondaryOutput", "secondary_output");
        rename(o, "secondaryChance", "secondary_chance");
        rename(o, "energyRequired", "energy_required");

        // item ingredients: the sized wrapper flattens into the ingredient with a count
        for (String k : new String[] {"item_input", "main_input", "extra_input"}) itemIngredient(o, k, c);
        if (isItemInputType(t)) itemIngredient(o, "input", c);
        // chemical ingredients: the chemical-type key becomes "chemical"
        for (String k : new String[] {"chemical_input", "left_input", "right_input"}) chemicalIngredient(o, k);
        if (t.equals("activating") || t.equals("centrifuging") || t.equals("crystallizing")) chemicalIngredient(o, "input");
        // outputs: stacks by id
        for (String k : new String[] {"output", "main_output", "secondary_output", "item_output",
                "chemical_output", "fluid_output", "left_chemical_output", "right_chemical_output"}) output(o, k, c);

        switch (t) {
            case "compressing", "dissolution", "injecting", "purifying" -> perTick(o, true);
            case "metallurgic_infusing", "nucleosynthesizing", "painting" -> perTick(o, false);
            case "bin_extract", "bin_insert" -> {
                if (!o.has("category")) o.addProperty("category", "misc");
            }
            default -> { }
        }
    }

    /** Recipe types whose {@code input} is a sized item ingredient (the others take a chemical or a fluid). */
    private static boolean isItemInputType(String t) {
        return switch (t) {
            case "chemical_conversion", "crushing", "energy_conversion", "enriching", "oxidizing",
                 "pigment_extracting", "sawing" -> true;
            default -> false;
        };
    }

    private static void perTick(JsonObject o, boolean value) {
        if (!o.has("per_tick_usage")) o.addProperty("per_tick_usage", value);
    }

    /** {@code {ingredient: X, amount: n}} to X with {@code count: n}; an array X is a compound ingredient. */
    private static void itemIngredient(JsonObject o, String key, DataConverter1201.Ctx c) {
        if (!o.has(key) || !o.get(key).isJsonObject()) return;
        JsonObject in = o.getAsJsonObject(key);
        if (!in.has("ingredient")) return; // already the 10.7 shape
        JsonElement count = in.has("amount") ? in.get("amount") : new JsonPrimitive(1);
        JsonElement ing = DataConverter1201.ingredient(in.get("ingredient"), c);
        JsonObject out;
        if (ing.isJsonArray()) {
            out = new JsonObject();
            out.addProperty("type", "neoforge:compound");
            out.add("children", ing);
        } else if (ing.isJsonObject()) {
            out = ing.getAsJsonObject();
        } else {
            return;
        }
        if (!out.has("count")) out.add("count", count);
        o.add(key, out);
    }

    /** {@code {amount, gas|slurry|pigment|infuse_type}} to {@code {amount, chemical}}; a tag keeps its shape. */
    private static void chemicalIngredient(JsonObject o, String key) {
        if (!o.has(key) || !o.get(key).isJsonObject()) return;
        JsonObject in = o.getAsJsonObject(key);
        for (String k : new String[] {"gas", "slurry", "pigment", "infuse_type", "infuseType"}) {
            if (in.has(k) && !in.has("chemical")) in.add("chemical", in.remove(k));
            else in.remove(k);
        }
        in.remove("chemicalType");
    }

    /** An output stack: {@code {item, count, nbt}} or {@code {gas|slurry|pigment|infuse_type|fluid, amount}} to {@code {id, ...}}. */
    private static void output(JsonObject o, String key, DataConverter1201.Ctx c) {
        if (!o.has(key) || !o.get(key).isJsonObject()) return;
        JsonObject out = o.getAsJsonObject(key);
        if (out.has("id")) return; // already the 10.7 shape
        out.remove("chemicalType");
        if (out.has("item")) {
            o.add(key, DataConverter1201.stack(out, c, "recipe_result"));
            return;
        }
        for (String k : new String[] {"gas", "slurry", "pigment", "infuse_type", "infuseType", "fluid"}) {
            if (out.has(k)) {
                out.add("id", out.remove(k));
                break;
            }
        }
    }

    private static void rename(JsonObject o, String from, String to) {
        if (o.has(from) && !o.has(to)) o.add(to, o.remove(from));
    }
}
