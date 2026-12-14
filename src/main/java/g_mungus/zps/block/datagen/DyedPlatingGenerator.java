package g_mungus.zps.block.datagen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;

import static g_mungus.zps.block.datagen.BlockDataGenerator.DYE_DEPOT_COLOURS;
import static g_mungus.zps.block.datagen.BlockDataGenerator.dataFolder;

/**
 * The dye recipes for the Dye Depot space plating colours, and the recipe book advancements for every shape of them.
 * The vanilla colours' own recipes and advancements are written by hand.
 */
public class DyedPlatingGenerator {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static void generate() {
        for (String colour : DYE_DEPOT_COLOURS) {
            String name = colour + "_space_plating";
            String dyeTag = "forge:dyes/" + colour;
            generateDyeRecipe(name, dyeTag);
            generateAdvancement(name, name, "has_" + colour + "_dye", "{\"tag\": \"" + dyeTag + "\"}", true);
            for (String shape : new String[]{"_stairs", "_slab", "_wall"}) {
                generateAdvancement(name, name + shape, "has_" + name, "{\"items\": [\"zps:" + name + "\"]}", false);
            }
        }
    }

    private static void generateDyeRecipe(String name, String dyeTag) {
        String json = """
                {
                  "type": "minecraft:crafting_shaped",
                  "category": "building",
                  "key": {
                    "O": {
                      "item": "zps:space_plating"
                    },
                    "I": {
                      "tag": "%2$s"
                    }
                  },
                  "pattern": [
                    "OOO",
                    "OIO",
                    "OOO"
                  ],
                  "result": {
                    "item": "zps:%1$s",
                    "count": 8
                  },
                  "show_notification": true
                }
                """.formatted(name, dyeTag);
        FileWriter.writeFile(dataFolder(name) + "data/zps/recipes/" + name + ".json", tidy(json));
    }

    /**
     * Unlocks recipe {@code recipe} once the player holds what the item predicate {@code items} matches (and, for a
     * dye recipe, plain space plating too), as the hand-written advancements for the vanilla colours do.
     */
    private static void generateAdvancement(String family, String recipe, String criterion, String items, boolean needsPlating) {
        String platingCriterion = needsPlating ? """
                    "has_space_plating": {
                      "conditions": {
                        "items": [
                          {
                            "items": [
                              "zps:space_plating"
                            ]
                          }
                        ]
                      },
                      "trigger": "minecraft:inventory_changed"
                    },
                """ : "";
        String platingRequirement = needsPlating ? "\"has_space_plating\",\n" : "";
        String json = """
                {
                  "parent": "minecraft:recipes/root",
                  "criteria": {
                    "%2$s": {
                      "conditions": {
                        "items": [
                          %3$s
                        ]
                      },
                      "trigger": "minecraft:inventory_changed"
                    },
                    %4$s
                    "has_the_recipe": {
                      "conditions": {
                        "recipe": "zps:%1$s"
                      },
                      "trigger": "minecraft:recipe_unlocked"
                    }
                  },
                  "requirements": [
                    [
                      "%2$s",
                      %5$s
                      "has_the_recipe"
                    ]
                  ],
                  "rewards": {
                    "recipes": [
                      "zps:%1$s"
                    ]
                  },
                  "sends_telemetry_event": false
                }
                """.formatted(recipe, criterion, items, platingCriterion, platingRequirement);
        String path = dataFolder(family) + "data/zps/advancements/recipes/building/" + recipe + ".json";
        FileWriter.writeFile(path, tidy(json));
    }

    /** The JSON, laid out evenly: the text blocks above leave the optional parts misaligned. */
    private static String tidy(String json) {
        return GSON.toJson(JsonParser.parseString(json)) + "\n";
    }
}
