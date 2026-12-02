package net.tangotek.tektopia.entities.ai;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import net.tangotek.tektopia.ModBlocks;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.blockfinder.TreeScanner;
import net.tangotek.tektopia.entities.EntityLumberjack;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Walks to a scanned tree, chops it, and replants a sapling (port of EntityAIChopTree). */
public class ChopTreeGoal extends VillagerMoveToGoal {
    private final boolean replant;
    private String wood;
    private BlockPos treePos;
    private ItemStack bestAxe = ItemStack.EMPTY;
    private boolean active = false;
    private int chopTime = 0;
    /** Ticks between the tree falling and the goal ending (drops fall, leaves decay, pick-up). */
    private static final int POST_CHOP = 40;
    private static final int MAX_LOGS = 300;
    private static final int MAX_RADIUS = 10;
    private static final int MAX_HEIGHT = 40;
    private BlockPos chopMin;
    private BlockPos chopMax;
    private long lastFinishTick = -1000;
    private static final int MAX_RETRIES = 3;
    private int retries = 0;
    private final java.util.Set<BlockPos> badWalkPos = new java.util.HashSet<>();

    public ChopTreeGoal(EntityVillagerTek villager, boolean replant) {
        super(villager);
        this.replant = replant;
    }

    private static String woodOf(BlockState s) {
        String path = ForgeRegistries.BLOCKS.getKey(s.getBlock()).getPath();
        return path.replace("_log", "").replace("_wood", "").replace("stripped_", "");
    }

    @Override
    protected BlockPos getDestinationBlock() {
        Village village = this.villager.getVillage();
        if (village != null) {
            this.releaseTreeClaim();
            BlockPos pos = village.requestTree(this.villager.blockPosition());
            if (pos != null) {
                String w = woodOf(this.villager.level().getBlockState(pos));
                // The AI screen only has oak/birch/jungle/spruce toggles; other woods are always allowed.
                if (this.villager.isAIFilterEnabled("chop_tree_" + w)) {
                    this.treePos = pos;
                    this.retries = 0;
                    this.badWalkPos.clear();
                    return pos;
                }
                village.releaseTreeClaim(pos);
            }
        }
        return null;
    }

    @Override
    protected BlockPos findWalkPos() {
        BlockPos diff = this.villager.blockPosition().subtract(this.destinationPos);
        Direction facing = Direction.getNearest(diff.getX(), 0.0F, diff.getZ());
        BlockPos focus = this.destinationPos.relative(facing);
        if (this.isWalkable(focus)) {
            return focus;
        }
        BlockPos closest = null;
        double min = Double.MAX_VALUE;
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                BlockPos t = focus.offset(x, 0, z);
                if (this.isWalkable(t) && t.distSqr(focus) < min) {
                    min = t.distSqr(focus);
                    closest = t;
                }
            }
        }
        return closest;
    }

    @Override
    public boolean canUse() {
        boolean chain = this.villager.level().getGameTime() - this.lastFinishTick < 60;
        if ((chain || this.villager.isAITick()) && this.villager.hasVillage() && this.villager.isWorkTime() && this.villager.getVillage().hasTrees()) {
            List<ItemStack> axes = this.villager.getInventory().getItems(EntityLumberjack.getBestAxe(this.villager), 1);
            if (!axes.isEmpty()) {
                this.bestAxe = axes.get(0);
                return super.canUse();
            }
            this.bestAxe = ItemStack.EMPTY;
        }
        return false;
    }

    @Override
    public void start() {
        this.active = true;
        this.chopTime = 0;
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        return this.active && !this.bestAxe.isEmpty();
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.chopTime > 0) {
            this.chopTime--;
            if (this.chopTime == POST_CHOP) {
                this.stopChopping();
                this.chopTree();
            } else if (this.chopTime == 20) {
                this.villager.pickupItems(8, 12);
            } else if (this.chopTime == 10) {
                this.decayLeaves();
            } else if (this.chopTime == 0) {
                this.villager.pickupItems(8, 12);
                this.active = false;
                this.lastFinishTick = this.villager.level().getGameTime();
                if (this.replant && this.wood != null && this.consumeSapling(this.wood)) {
                    Block sapling = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("minecraft", this.wood + "_sapling"));
                    if (sapling != null && this.treePos != null && this.villager.level().isEmptyBlock(this.treePos)) {
                        this.villager.level().setBlock(this.treePos, sapling.defaultBlockState(), 2);
                    }
                }
            }
            if (this.chopTime > POST_CHOP && (this.chopTime - POST_CHOP) % 20 == 4) {
                this.villager.level().playSound(null, this.treePos, net.minecraft.sounds.SoundEvents.WOOD_HIT,
                        net.minecraft.sounds.SoundSource.BLOCKS, 2.0F, this.villager.getRandom().nextFloat() * 0.2F + 0.9F);
            }
            if (this.chopTime >= POST_CHOP && (this.chopTime - POST_CHOP) % 20 == 0
                    && this.villager.getRandom().nextInt(this.villager.getSkillLerp(ProfessionType.LUMBERJACK, 2, 6)) == 0) {
                this.villager.damageItem(this.bestAxe, 1);
            }
            this.villager.faceLocation(this.treePos.getX() + 0.5, this.treePos.getZ() + 0.5);
        }
    }

    @Override
    public boolean isInterruptable() {
        return this.chopTime > POST_CHOP || this.chopTime <= 0;
    }

    @Override
    protected void onStuck() {
        this.active = false;
        super.onStuck();
    }

    /** Spots that already failed (blocked path, a villager in the way, ...) are not tried again for this tree. */
    @Override
    protected boolean isWalkable(BlockPos pos) {
        return !this.badWalkPos.contains(pos) && super.isWalkable(pos);
    }

    /** Clear leaves first; if that is not it, give up on this standing spot and try another one (a few times). */
    @Override
    protected boolean attemptStuckFix() {
        if (this.trimLeaves() > 0) {
            return true;
        }
        BlockPos failed = this.getWalkPos();
        if (failed != null && this.retries < MAX_RETRIES) {
            this.retries++;
            this.badWalkPos.add(failed);
            return true;
        }
        return false;
    }

    @Override
    protected void onArrival() {
        if (this.isNearDestination(5.5)) {
            // Only the log itself has to be there; the chop code copes with whatever tree is attached.
            if (TreeScanner.isLog(this.villager.level().getBlockState(this.treePos))) {
                this.startChopping();
                super.onArrival();
            } else {
                this.active = false;
            }
        } else if (this.isNearWalkPos()) {
            if (this.trimLeaves() > 0) {
                this.doMove();
            } else {
                this.active = false;
            }
        }
    }

    @Override
    protected void onPathFailed(BlockPos pos) {
        // No active = false here: the stuck handling above retries from another spot before giving up.
        super.onPathFailed(pos);
    }

    private static int toolValue(ItemStack stack) {
        if (stack.getItem() instanceof TieredItem t) {
            if (t.getTier() == Tiers.STONE) {
                return 25;
            } else if (t.getTier() == Tiers.IRON) {
                return 35;
            } else if (t.getTier() == Tiers.DIAMOND || t.getTier() == Tiers.NETHERITE) {
                return 45;
            }
        }
        return 15;
    }

    public static int getChopCount(EntityVillagerTek villager, ItemStack axe) {
        int skill = villager.getSkill(ProfessionType.LUMBERJACK);
        int eff = EnchantmentHelper.getTagEnchantmentLevel(Enchantments.BLOCK_EFFICIENCY, axe);
        float damagePerChop = skill + 70.0F + toolValue(axe) + eff * 8;
        return Math.max(Math.round(1500.0F / damagePerChop), 1);
    }

    private void startChopping() {
        this.chopTime = getChopCount(this.villager, this.bestAxe) * 20 + POST_CHOP;
        this.villager.getNavigation().stop();
        this.villager.equipActionItem(this.bestAxe);
        this.villager.playServerAnimation("villager_chop");
    }

    private void stopChopping() {
        this.villager.unequipActionItem();
        this.villager.stopServerAnimation("villager_chop");
    }

    private void chopTree() {
        Level level = this.villager.level();
        BlockState state = level.getBlockState(this.treePos);
        if (!TreeScanner.isLog(state)) {
            return;
        }
        this.wood = woodOf(state);
        this.chopMin = this.treePos;
        this.chopMax = this.treePos;
        List<BlockPos> tree = this.collectTree(level, this.treePos);
        int logs = 0;
        if (tree == null) {
            logs = this.chopTrunk(this.treePos);
        } else {
            // Highest first, so nothing is left hanging while the rest is removed.
            tree.sort((x, y) -> Integer.compare(y.getY(), x.getY()));
            for (BlockPos p : tree) {
                if (this.chopLog(p)) {
                    logs++;
                }
            }
        }
        if (logs > 0) {
            this.villager.throttledSadness(-2);
            this.villager.tryAddSkill(ProfessionType.LUMBERJACK, 7);
            this.villager.modifyHunger(-logs / 2);
        }
    }

    /**
     * Every log of the same wood connected to the base (26-neighbour flood fill), so bent trunks (acacia),
     * 2x2 trunks (dark oak / jungle / mega spruce) and branches all come down. Returns null when the
     * result does not look like a lone tree (no foliage, or it is joined to a big structure).
     */
    private List<BlockPos> collectTree(Level level, BlockPos base) {
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        seen.add(base);
        queue.add(base);
        boolean leaves = false;
        Village village = this.villager.getVillage();
        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            if (this.hasAdjacentLeaf(cur)) {
                leaves = true;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos n = cur.offset(dx, dy, dz);
                        if ((dx | dy | dz) == 0 || seen.contains(n)
                                || Math.abs(n.getX() - base.getX()) > MAX_RADIUS || Math.abs(n.getZ() - base.getZ()) > MAX_RADIUS
                                || n.getY() < base.getY() || n.getY() > base.getY() + MAX_HEIGHT) {
                            continue;
                        }
                        BlockState ns = level.getBlockState(n);
                        if (TreeScanner.isLog(ns) && this.wood.equals(woodOf(ns)) && (village == null || !village.isInStructure(n))) {
                            seen.add(n);
                            queue.add(n);
                            if (seen.size() > MAX_LOGS) {
                                return null;
                            }
                        }
                    }
                }
            }
        }
        return leaves ? new java.util.ArrayList<>(seen) : null;
    }

    private int chopTrunk(BlockPos base) {
        int count = 0;
        while (this.chopLog(base)) {
            count++;
            base = base.above();
        }
        return count;
    }

    /** Removes leaves that lost their log support (distance 7), the same ones natural decay would take. */
    private void decayLeaves() {
        if (this.chopMin == null || !(this.villager.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }
        for (BlockPos b : BlockPos.betweenClosed(this.chopMin.offset(-6, -2, -6), this.chopMax.offset(6, 6, 6))) {
            BlockState s = level.getBlockState(b);
            if (s.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                    && !s.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                    && s.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE) == 7) {
                BlockPos p = b.immutable();
                Block.dropResources(s, level, p);
                level.removeBlock(p, false);
            }
        }
    }

    private boolean hasAdjacentLeaf(BlockPos p) {
        Level l = this.villager.level();
        return TreeScanner.isLeaf(l.getBlockState(p.west())) || TreeScanner.isLeaf(l.getBlockState(p.east()))
                || TreeScanner.isLeaf(l.getBlockState(p.north())) || TreeScanner.isLeaf(l.getBlockState(p.south()))
                || TreeScanner.isLeaf(l.getBlockState(p.above()));
    }

    private boolean chopLog(BlockPos pos) {
        if (TreeScanner.isLog(this.villager.level().getBlockState(pos))) {
            ModBlocks.villagerDestroyBlock(pos, this.villager, true, true);
            this.chopMin = new BlockPos(Math.min(this.chopMin.getX(), pos.getX()), Math.min(this.chopMin.getY(), pos.getY()), Math.min(this.chopMin.getZ(), pos.getZ()));
            this.chopMax = new BlockPos(Math.max(this.chopMax.getX(), pos.getX()), Math.max(this.chopMax.getY(), pos.getY()), Math.max(this.chopMax.getZ(), pos.getZ()));
            if ("jungle".equals(this.wood) && this.villager.getRandom().nextInt(8) == 0) {
                this.villager.spawnAtLocation(new ItemStack(Items.JUNGLE_SAPLING));
            }
            return true;
        }
        return false;
    }

    private boolean consumeSapling(String w) {
        return !this.villager.getInventory().removeItems(
                (java.util.function.Predicate<ItemStack>) EntityLumberjack.isSapling(w), 1).isEmpty();
    }

    /** Cuts leaves around the villager so he can reach a tree that is walled in by foliage. */
    private int trimLeaves() {
        BlockPos p = this.villager.blockPosition();
        Level level = this.villager.level();
        int trimmed = 0;
        for (BlockPos b : BlockPos.betweenClosed(p.offset(-2, 0, -2), p.offset(2, 2, 2))) {
            BlockState s = level.getBlockState(b);
            if (TreeScanner.isLeaf(s)) {
                Block.dropResources(s, level, b.immutable());
                level.removeBlock(b, false);
                trimmed++;
            }
        }
        return trimmed;
    }

    private void releaseTreeClaim() {
        if (this.treePos != null && this.villager.getVillage() != null) {
            this.villager.getVillage().releaseTreeClaim(this.treePos);
            this.treePos = null;
        }
    }

    @Override
    public void stop() {
        this.stopChopping();
        this.active = false;
        this.chopTime = 0;
        this.releaseTreeClaim();
        super.stop();
    }
}
