package g_mungus.zps.compat;

import g_mungus.zps.ZPSMod;
import g_mungus.zps.block.datagen.BlockDataGenerator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.ModList;

import java.nio.file.Path;

/**
 * The recipes, loot tables and advancements of block families that exist only while another mod is loaded, such as
 * the Dye Depot space plating colours. Forge 1.20.1 cannot put load conditions on loot tables, so they sit in a
 * built-in data pack per mod ({@code resourcepacks/<mod id>}), always on, added only when that mod is loaded.
 */
public final class OptionalDataPacks {

    private OptionalDataPacks() {
    }

    public static void addPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        if (Compat.isDyeDepotLoaded()) {
            add(event, BlockDataGenerator.DYE_DEPOT_MOD_ID, "Zero Point Systems: Dye Depot");
        }
    }

    private static void add(AddPackFindersEvent event, String modId, String title) {
        Path root = ModList.get().getModFileById(ZPSMod.MOD_ID).getFile()
                .findResource(BlockDataGenerator.OPTIONAL_PACKS + modId);
        Pack pack = Pack.readMetaAndCreate(ZPSMod.MOD_ID + ":" + modId, Component.literal(title), true,
                id -> new PathPackResources(id, root, true), PackType.SERVER_DATA, Pack.Position.TOP,
                PackSource.BUILT_IN);
        if (pack == null) {
            ZPSMod.LOGGER.error("Could not read the built-in data pack for {} at {}", modId, root);
            return;
        }
        event.addRepositorySource(consumer -> consumer.accept(pack));
    }
}
