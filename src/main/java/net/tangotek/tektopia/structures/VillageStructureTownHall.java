package net.tangotek.tektopia.structures;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.tangotek.tektopia.ModProfessions;
import net.tangotek.tektopia.entities.EntityVendor;
import net.tangotek.tektopia.tickjob.TickJob;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.ModItems;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.caps.VillageData;
import net.tangotek.tektopia.entities.EntityVillagerTek;

public class VillageStructureTownHall extends VillageStructure {
    protected VillageStructureTownHall(Level world, Village v, ItemFrame itemFrame) {
        super(world, v, itemFrame, VillageStructureType.TOWNHALL, "Town Hall");
    }

    @Override
    protected void onFloorScanEnd() {
        super.onFloorScanEnd();
        // Only the structure that was actually accepted by the village gives gifts.
        if (this.village.isValid() && this.village.getStructureFromFrame(this.framePos) == this && this.village.getResidentCount() < 1) {
            VillageData data = this.village.getTownData();
            if (!data.completedStartingGifts()) {
                data.skipStartingGifts();
                this.village.saveTownData(data);
                this.giveStartingGifts();
            }
        }
    }

    private void giveStartingGifts() {
        BlockPos pos = this.safeSpot;
        this.world.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        if (this.world.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            this.addGift(chest, ModItems.STRUCTURE_STORAGE.get(), 12);
            this.addGift(chest, ModItems.STRUCTURE_HOME2.get(), 13);
            this.addGift(chest, ModItems.PROFESSION_TOKENS.get(ProfessionType.FARMER).get(), 14);
            this.addGift(chest, ModItems.PROFESSION_TOKENS.get(ProfessionType.LUMBERJACK).get(), 15);
        }
    }

    private void addGift(ChestBlockEntity chest, Item item, int slot) {
        ItemStack stack = VillageItemTags.createTaggedItem(item, ItemTagType.VILLAGER);
        VillageItemTags.bindItemToVillage(stack, this.village);
        chest.setItem(slot, stack);
    }

    @Override
    protected void setupServerJobs() {
        this.addJob(new TickJob(200, 0, true, () -> {
            this.trySpawnVendor(ProfessionType.ARCHITECT);
            this.trySpawnVendor(ProfessionType.TRADESMAN);
        }));
        super.setupServerJobs();
    }

    /** Keeps exactly one Architect and one Tradesman inside the Town Hall (original trySpawnVendor). */
    private void trySpawnVendor(ProfessionType pt) {
        if (!(this.world instanceof ServerLevel sl) || this.aabb == null) {
            return;
        }
        List<EntityVendor> list = new ArrayList<>(sl.getEntitiesOfClass(EntityVendor.class, this.getAABB().inflate(2.0, 3.0, 2.0),
                v -> v.getProfessionType() == pt));
        while (list.size() > 1) {
            list.remove(0).discard();
        }
        if (list.isEmpty()) {
            BlockPos pos = this.getRandomFloorTile();
            EntityType<? extends EntityVillagerTek> type = ModProfessions.typeFor(pt);
            if (pos != null && type != null) {
                EntityVillagerTek vendor = type.create(sl);
                if (vendor != null) {
                    vendor.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
                    vendor.finalizeSpawn(sl, sl.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
                    sl.addFreshEntity(vendor);
                }
            }
        }
    }

    @Override
    protected boolean shouldVillagerSit(EntityVillagerTek villager) {
        return this.world.random.nextInt(3) == 0;
    }

    @Override
    public int getSitTime(EntityVillagerTek villager) {
        return 100 + villager.getRandom().nextInt(300);
    }

    @Override
    public int getMaxAllowed() {
        return 1;
    }
}
