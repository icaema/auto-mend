package org.icaema;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.rusherhack.client.api.RusherHackAPI;
import org.rusherhack.client.api.events.client.EventUpdate;
import org.rusherhack.client.api.feature.module.IModule;
import org.rusherhack.client.api.feature.module.ModuleCategory;
import org.rusherhack.client.api.feature.module.ToggleableModule;
import org.rusherhack.client.api.utils.ChatUtils;
import org.rusherhack.client.api.utils.InventoryUtils;
import org.rusherhack.core.event.subscribe.Subscribe;
import org.rusherhack.core.feature.IFeatureManager;
import org.rusherhack.core.setting.BooleanSetting;

import java.util.Objects;

public class AutoMendModule extends ToggleableModule {

    private final BooleanSetting s_disableAutoTotem = new BooleanSetting("DisableAutoTotem", "Disable the AutoTotem module while mending", true);
    private final BooleanSetting s_disableAutoArmor = new BooleanSetting("DisableAutoArmor", "Disable the AutoArmor module while mending", true);
    private final BooleanSetting s_onlyElytras = new BooleanSetting("OnlyElytras", "Only mend elytras", true);
    private final BooleanSetting s_wearElytras = new BooleanSetting("WearElytras", "Wear elytras on your back instead of mending in the off hand", true);
//    private final BooleanSetting s_saveInventory = new BooleanSetting("SaveInventory", "Save your inventory item locations so they are put back in the right slots", true);
    private final BooleanSetting s_autoDisable = new BooleanSetting("AutoDisable", "Disable module after finishing mending", true);


    private final IFeatureManager<IModule> moduleManager = RusherHackAPI.getModuleManager();
    private final ToggleableModule autoTotem = (ToggleableModule) moduleManager.getFeature("AutoTotem").orElseThrow();
    private final ToggleableModule autoArmor = (ToggleableModule) moduleManager.getFeature("AutoArmor").orElseThrow();

    private boolean lastAutoTotem = this.autoTotem.isToggled();
    private boolean lastAutoArmor = this.autoArmor.isToggled();


    public AutoMendModule() {
        super("AutoMend", "Mend Everything", ModuleCategory.PLAYER);

        //register settings
        this.registerSettings(
                this.s_disableAutoTotem,
                this.s_disableAutoArmor,
                this.s_onlyElytras,
                this.s_wearElytras,
                //this.s_saveInventory,
                this.s_autoDisable
        );
    }

    private void moveSlotToBack(int slot) {
        if (mc.player == null || mc.gameMode == null) return;
        final int CHEST_INVENTORY_SLOT = 6;
        //this is so jank because swapSlots doesn't work for armor... ugh
        if (slot < 9 || slot > 45) {
            ChatUtils.print("HEY THIS IS A BUG NERD!!!!! Slot:" + slot);
            return;
        }
        InventoryUtils.clickSlot(slot, false);
        InventoryUtils.clickSlot(CHEST_INVENTORY_SLOT, false);
        InventoryUtils.clickSlot(slot, false);
    }

    private boolean hasMending(ItemStack item) {
        if (mc.level == null) return false;
        final var mendingEnchantment = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MENDING);
        return EnchantmentHelper.getItemEnchantmentLevel(mendingEnchantment, item) != 0;
    }

    private boolean currentlyMendingOffhand() {
        if (mc.player == null || mc.level == null) return false;
        ItemStack offhandStack = mc.player.getOffhandItem();
        return offhandStack.isDamaged() && hasMending(offhandStack);
    }

    private boolean currentlyMendingElytraBack() {
        if (mc.player == null || mc.level == null) return false;
        Iterable<ItemStack> armorSlots = mc.player.getArmorSlots();
        for (ItemStack stack : armorSlots) {
            if (stack.getItem() != Items.ELYTRA) continue;
            if (stack.isDamaged() && hasMending(stack)) return true;
        }
        return false;
    }

    private boolean anyItemsToMend() {
        int nextItemToMend = InventoryUtils.findItem(itemStack -> {
            if (this.s_onlyElytras.getValue() && itemStack.getItem() == Items.ELYTRA) return false;
            return itemStack.isDamaged() && hasMending(itemStack);
        }, true, true);
        if  (nextItemToMend != -1) return true;

        return currentlyMendingElytraBack();
    }


    @Subscribe
    private void onUpdate(EventUpdate eventUpdate) {
        if (mc.player == null || mc.level == null) return;

        if (!anyItemsToMend()) {
            ChatUtils.print("Mending Complete! Disabling AutoMend and re-enabling modules if it disabled them.");
            this.setToggled(false);
            return;
        };

        elytraBackSwap: {
            if (!this.s_wearElytras.getValue()) break elytraBackSwap;
            if (currentlyMendingElytraBack()) break elytraBackSwap;

            int nextElytraToMend = InventoryUtils.findItem(itemStack -> {
                if (itemStack.getItem() != Items.ELYTRA) return false;
                return itemStack.isDamaged() && hasMending(itemStack);
            }, true, true);
            if (nextElytraToMend == -1) break elytraBackSwap;
            moveSlotToBack(nextElytraToMend);
            ChatUtils.print("Swapped Mending Item");
        }

        itemSwap: {
            if (currentlyMendingOffhand()) break itemSwap;
            int nextItemToMend = InventoryUtils.findItem(itemStack -> {
                if (this.s_wearElytras.getValue() && itemStack.getItem() == Items.ELYTRA) return false;
                return itemStack.isDamaged() && hasMending(itemStack);
            }, true, true);
            if (nextItemToMend == -1) break itemSwap;

            InventoryUtils.swapSlots(nextItemToMend, 40);
            ChatUtils.print("Swapped Mending Item");
        }


    }


    @Override
    public void onEnable() {
        if(mc.level == null) return;

        this.lastAutoTotem = this.autoTotem.isToggled();
        this.lastAutoArmor = this.autoArmor.isToggled();

        if (this.s_disableAutoTotem.getValue() && this.lastAutoTotem) {
            this.autoTotem.setToggled(false);
        }
        if (this.s_disableAutoArmor.getValue() && this.lastAutoArmor) {
            this.autoArmor.setToggled(false);
        }

    }

    @Override
    public void onDisable() {
        if(mc.level == null) return;

        if (this.s_disableAutoTotem.getValue()) {
            this.autoTotem.setToggled(this.lastAutoTotem);
        }
        if (this.s_disableAutoArmor.getValue()) {
            this.autoArmor.setToggled(this.lastAutoArmor);
        }
    }


}
