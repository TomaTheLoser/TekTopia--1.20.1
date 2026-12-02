package net.tangotek.tektopia.items;

import net.minecraft.world.item.Item;
import net.tangotek.tektopia.ProfessionType;

public class ItemProfessionToken extends Item {
    private final ProfessionType professionType;
    private final int cost;

    public ItemProfessionToken(Item.Properties props, ProfessionType pt, int emeraldCost) {
        super(props.stacksTo(1));
        this.professionType = pt;
        this.cost = emeraldCost;
    }

    public ProfessionType getProfessionType() {
        return this.professionType;
    }

    public int getBaseCost() {
        return this.cost;
    }

    // TODO: getCost(Village) price scaling, createVillager (needs the profession entities)
}
