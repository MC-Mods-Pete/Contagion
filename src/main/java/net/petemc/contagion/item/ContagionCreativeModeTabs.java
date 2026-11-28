package net.petemc.contagion.item;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.petemc.contagion.potion.ContagionPotions;

public class ContagionCreativeModeTabs extends CreativeModeTab {

    public static final ContagionCreativeModeTabs CONTAGION_CREATIVE_MODE_TAB = new ContagionCreativeModeTabs(CreativeModeTab.TABS.length, "contagion");

    public ContagionCreativeModeTabs(int length, String label) {
        super(length, label);
    }

    @Override
    public ItemStack makeIcon() {
        return new ItemStack(ContagionItems.CONTAGIOUS_FLESH.getHolder().orElseThrow());
    }

    /** The items of this tab (the three flesh items), then the cure potions like in the other versions. */
    @Override
    public void fillItemList(NonNullList<ItemStack> items) {
        super.fillItemList(items);
        for (Potion potion : new Potion[]{ContagionPotions.CURE_POTION.get(), ContagionPotions.LONG_CURE_POTION.get()}) {
            for (Item potionItem : new Item[]{Items.POTION, Items.LINGERING_POTION, Items.SPLASH_POTION}) {
                items.add(PotionUtils.setPotion(new ItemStack(potionItem), potion));
            }
        }
    }
}
