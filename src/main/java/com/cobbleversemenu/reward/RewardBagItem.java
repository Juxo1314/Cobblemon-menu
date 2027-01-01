package com.cobbleversemenu.reward;

import java.util.List;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** Bolsa de recompensas (tier 1 a 5): al hacer clic derecho entrega objetos al azar segun bag_loot.json. */
public class RewardBagItem extends Item {
    private final int tier;

    public RewardBagItem(int tier, Settings settings) {
        super(settings);
        this.tier = tier;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack st = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity sp) {
            List<ItemStack> loot = BagLoot.roll(tier, new java.util.Random());
            st.decrement(1);
            StringBuilder sb = new StringBuilder();
            for (ItemStack s : loot) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(s.getCount()).append("x ").append(s.getName().getString());
                RewardServer.give(sp, s);
            }
            sp.sendMessage(Text.literal("Bolsa abierta: ").formatted(Formatting.GOLD)
                    .append(Text.literal(loot.isEmpty() ? "estaba vacía (revisa bag_loot.json)" : sb.toString()).formatted(Formatting.YELLOW)), false);
            world.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.5f, 1.3f);
        }
        return TypedActionResult.success(st, world.isClient());
    }

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("cobbleverse_menu.bag.tooltip").formatted(Formatting.GRAY));
    }
}
