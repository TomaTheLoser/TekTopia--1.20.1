package net.tangotek.tektopia.structures;

import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.ModItems;
import net.tangotek.tektopia.Village;

public enum VillageStructureType {
    STORAGE("Storage", () -> ModItems.STRUCTURE_STORAGE.get(), 12, VillageStructureStorage::new),
    BLACKSMITH("Blacksmith", () -> ModItems.STRUCTURE_BLACKSMITH.get(), 12, VillageStructureBlacksmith::new),
    MINESHAFT("Mineshaft", () -> ModItems.STRUCTURE_MINESHAFT.get(), 0, null),
    TOWNHALL("Town Hall", () -> ModItems.STRUCTURE_TOWNHALL.get(), 12, VillageStructureTownHall::new),
    COW_PEN("Cow Pen", () -> ModItems.STRUCTURE_COWPEN.get(), 0, null),
    SHEEP_PEN("Sheep Pen", () -> ModItems.STRUCTURE_SHEEPPEN.get(), 0, null),
    PIG_PEN("Pig Pen", () -> ModItems.STRUCTURE_PIGPEN.get(), 0, null),
    CHICKEN_COOP("Chicken Coop", () -> ModItems.STRUCTURE_CHICKENCOOP.get(), 0, null),
    BUTCHER("Butcher", () -> ModItems.STRUCTURE_BUTCHER.get(), 12, VillageStructureButcher::new),
    TAVERN("Tavern", () -> ModItems.STRUCTURE_TAVERN.get(), 0, VillageStructureTavern::new),
    LIBRARY("Library", () -> ModItems.STRUCTURE_LIBRARY.get(), 12, VillageStructureLibrary::new),
    SCHOOL("School", () -> ModItems.STRUCTURE_SCHOOL.get(), 12, null),
    HOME2("Home2", () -> ModItems.STRUCTURE_HOME2.get(), 12,
            (l, v, f) -> home(l, v, f, 2)),
    HOME4("Home4", () -> ModItems.STRUCTURE_HOME4.get(), 12,
            (l, v, f) -> home(l, v, f, 4)),
    HOME6("Home6", () -> ModItems.STRUCTURE_HOME6.get(), 12,
            (l, v, f) -> home(l, v, f, 6)),
    GUARD_POST("Guard Post", () -> ModItems.STRUCTURE_GUARD_POST.get(), 0, VillageStructureGuardPost::new),
    MERCHANT_STALL("Merchant Stall", () -> ModItems.STRUCTURE_MERCHANT_STALL.get(), 0, null),
    BARRACKS("Barracks", () -> ModItems.STRUCTURE_BARRACKS.get(), 12, VillageStructureBarracks::new),
    KITCHEN("Kitchen", () -> ModItems.STRUCTURE_KITCHEN.get(), 12, VillageStructureKitchen::new);

    public static final String TOWN_HALL_NAME = "Town Hall";

    @FunctionalInterface
    public interface Creator {
        VillageStructure create(Level level, Village village, ItemFrame frame);
    }

    public final String displayName;
    public final int tilesPerVillager;
    private final Supplier<Item> item;
    private final Creator creator;

    VillageStructureType(String displayName, Supplier<Item> item, int tilesPer, Creator creator) {
        this.displayName = displayName;
        this.item = item;
        this.tilesPerVillager = tilesPer;
        this.creator = creator;
    }

    private static VillageStructure home(Level l, Village v, ItemFrame f, int beds) {
        VillageStructureType t = beds == 2 ? HOME2 : beds == 4 ? HOME4 : HOME6;
        return new VillageStructureHome(l, v, f, t, "Home", beds);
    }

    public boolean isHome() {
        return this == HOME2 || this == HOME4 || this == HOME6;
    }

    public ItemStack getItemStack() {
        ItemStack stack = new ItemStack(this.item.get());
        stack.setHoverName(Component.literal(this.displayName));
        return stack;
    }

    public boolean isItemEqual(ItemStack stack) {
        return stack.is(this.item.get());
    }

    /** Returns null for types not ported yet. */
    public VillageStructure create(Level level, Village village, ItemFrame frame) {
        return this.creator != null ? this.creator.create(level, village, frame) : null;
    }
}
