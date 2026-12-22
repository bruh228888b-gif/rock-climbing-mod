package com.climbinggloves;

import net.minecraft.world.item.Item;

public class GloveItem extends Item {
    public final GloveType type;

    public GloveItem(GloveType type) {
        super(new Item.Properties().durability(type.durability));
        this.type = type;
    }
}
