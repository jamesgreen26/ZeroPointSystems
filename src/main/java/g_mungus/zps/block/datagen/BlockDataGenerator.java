package g_mungus.zps.block.datagen;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BlockDataGenerator {

    public static final String FOLDER = "src/main/resources/";
    private static final Logger log = LoggerFactory.getLogger(BlockDataGenerator.class);

    public static final String DYE_DEPOT_MOD_ID = "dye_depot";

    /** Where the data packs for other mods' block families sit, each in a folder named for that mod's id. */
    public static final String OPTIONAL_PACKS = "resourcepacks/";

    /** The dyes Dye Depot adds; each gets a space plating colour while Dye Depot is loaded. */
    public static final List<String> DYE_DEPOT_COLOURS = List.of(
            "maroon", "rose", "coral", "ginger", "tan", "beige", "amber", "olive",
            "forest", "verdant", "teal", "mint", "aqua", "slate", "navy", "indigo");

    public static final Map<String, List<BlockType>> blocksToDatagen = new LinkedHashMap<>();

    /** Block families that exist only while another mod is loaded, by the id of that mod. */
    public static final Map<String, String> requiredMods = new LinkedHashMap<>();

    static {
        blocksToDatagen.put("space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("riveted_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("aluminum_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));

        blocksToDatagen.put("red_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("orange_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("yellow_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));

        blocksToDatagen.put("green_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("lime_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("cyan_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("blue_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("light_blue_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));

        blocksToDatagen.put("purple_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("magenta_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));

        blocksToDatagen.put("pink_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));

        blocksToDatagen.put("black_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("brown_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("gray_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("light_gray_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("chrome_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
        blocksToDatagen.put("agate_space_plating", List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));

        for (String colour : DYE_DEPOT_COLOURS) {
            String name = colour + "_space_plating";
            blocksToDatagen.put(name, List.of(BlockType.simple, BlockType.stairs, BlockType.slab, BlockType.wall));
            requiredMods.put(name, DYE_DEPOT_MOD_ID);
        }
    }


    public static void main(String[] args) {
        blocksToDatagen.forEach(BlockDataGenerator::generate);

        generateWallTag();
        generateStairTag();
        generateSlabTag();
        generateSpacePlatingTag();
        DyedPlatingGenerator.generate();

        BlockItemGenerator.generateWallTag();
        BlockItemGenerator.generateStairTag();
        BlockItemGenerator.generateSlabTag();
    }



    private static void generate(String name, List<BlockType> types) {
        try {
            for (var type : types) {
                switch (type) {
                    case slab -> SlabGenerator.generateSlab(name);
                    case stairs -> StairGenerator.generateStair(name);
                    case simple -> SimpleBlockGenerator.generateSimpleBlock(name);
                    case wall -> WallGenerator.generateWall(name);
                    default -> {}
                }
            }
        } catch (Exception e) {
            log.error("Error: ", e);
        }
    }

    private static void generateWallTag() {
        List<Object> walls = new ArrayList<>();
        blocksToDatagen.forEach((name, types) -> {
            if (types.contains(BlockType.wall)) {
                walls.add(tagEntry(name, "zps:" + name + "_wall"));
            }
        });
        String path = FOLDER + "data/minecraft/tags/blocks/walls.json";
        FileWriter.writeFile(path, new TagJsonModel(walls, false).toJsonString());
    }

    private static void generateStairTag() {
        List<Object> stairs = new ArrayList<>();
        blocksToDatagen.forEach((name, types) -> {
            if (types.contains(BlockType.stairs)) {
                stairs.add(tagEntry(name, "zps:" + name + "_stairs"));
            }
        });
        String path = FOLDER + "data/minecraft/tags/blocks/stairs.json";
        FileWriter.writeFile(path, new TagJsonModel(stairs, false).toJsonString());
    }

    private static void generateSlabTag() {
        List<Object> slabs = new ArrayList<>();
        blocksToDatagen.forEach((name, types) -> {
            if (types.contains(BlockType.slab)) {
                slabs.add(tagEntry(name, "zps:" + name + "_slab"));
            }
        });
        String path = FOLDER + "data/minecraft/tags/blocks/slabs.json";
        FileWriter.writeFile(path, new TagJsonModel(slabs, false).toJsonString());
    }

    /** The registry name of the {@code type} shape of the {@code name} block family. */
    static String blockName(String name, BlockType type) {
        return switch (type) {
            case simple -> name;
            case stairs -> name + "_stairs";
            case slab -> name + "_slab";
            case wall -> name + "_wall";
            case pillar -> name + "_pillar";
            case fence -> name + "_fence";
        };
    }

    private static void generateSpacePlatingTag() {
        List<Object> entries = new ArrayList<>();
        blocksToDatagen.forEach((name, types) -> {
            for (BlockType type : types) {
                entries.add(tagEntry(name, "zps:" + blockName(name, type)));
            }
        });
        String path = FOLDER + "data/zps/tags/blocks/space_plating.json";
        FileWriter.writeFile(path, new TagJsonModel(entries, false).toJsonString());
    }

    /**
     * A tag entry for {@code id} of the {@code family} block family: a plain id, or an optional one when the family
     * exists only with another mod, so the tag still loads without it.
     */
    static Object tagEntry(String family, String id) {
        if (!requiredMods.containsKey(family)) {
            return id;
        }
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", id);
        entry.put("required", false);
        return entry;
    }

    /**
     * The resources folder the recipes, loot tables and advancements of the {@code family} block family go under. A
     * family that exists only while another mod is loaded goes in that mod's built-in data pack, added only with it
     * (see {@code ZPSMod}): Forge 1.20.1 cannot condition loot tables, so they cannot sit in the mod's own data.
     */
    static String dataFolder(String family) {
        String modId = requiredMods.get(family);
        return modId == null ? FOLDER : FOLDER + OPTIONAL_PACKS + modId + "/";
    }
}
