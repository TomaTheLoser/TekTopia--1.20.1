package net.tangotek.tektopia.caps;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** Town data, stored in the Town Hall token's NBT (replaces the 1.12 capability). Economy etc. come later. */
public class VillageData {
    private static final String KEY = "tektopia_village";

    private UUID uuid = UUID.randomUUID();
    private boolean startingGifts = false;
    private boolean checkedNomads = false;

    public UUID getUUID() {
        return this.uuid;
    }

    public boolean completedStartingGifts() {
        return this.startingGifts;
    }

    public void skipStartingGifts() {
        this.startingGifts = true;
    }

    public boolean getNomadsCheckedToday() {
        return this.checkedNomads;
    }

    public void setNomadsCheckedToday(boolean checked) {
        this.checkedNomads = checked;
    }

    public static boolean existsOn(ItemStack stack) {
        return stack.getTagElement(KEY) != null;
    }

    public static VillageData read(ItemStack stack) {
        VillageData data = new VillageData();
        CompoundTag tag = stack.getTagElement(KEY);
        if (tag != null) {
            if (tag.hasUUID("uuid")) {
                data.uuid = tag.getUUID("uuid");
            }
            data.startingGifts = tag.getBoolean("startingGifts");
            data.checkedNomads = tag.getBoolean("checkedNomads");
        }
        return data;
    }

    public void write(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTagElement(KEY);
        tag.putUUID("uuid", this.uuid);
        tag.putBoolean("startingGifts", this.startingGifts);
        tag.putBoolean("checkedNomads", this.checkedNomads);
    }
}
