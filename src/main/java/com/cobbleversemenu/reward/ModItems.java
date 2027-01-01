package com.cobbleversemenu.reward;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public final class ModItems {
    public static final Item[] BAGS = new Item[5];

    private ModItems() {}

    public static void register() {
        Rarity[] rar = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC, Rarity.EPIC};
        for (int i = 0; i < 5; i++) {
            BAGS[i] = Registry.register(Registries.ITEM, Identifier.of("cobbleverse_menu", "reward_bag_" + (i + 1)),
                    new RewardBagItem(i + 1, new Item.Settings().maxCount(16).rarity(rar[i])));
        }
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> {
            for (Item b : BAGS) e.add(b);
        });
    }
}
