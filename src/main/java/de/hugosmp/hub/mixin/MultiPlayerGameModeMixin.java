package de.hugosmp.hub.mixin;

import de.hugosmp.hub.feature.DropGuard;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drop-Schutz in Inventaren: blockiert Q/Strg+Q über einem Slot und das Wegwerfen per Klick außerhalb des Fensters. */
@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {
    @Inject(method = "handleInventoryMouseClick", at = @At("HEAD"), cancellable = true, require = 0)
    private void thelionking$dropGuard(int containerId, int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        if (!DropGuard.C.enabled || player == null || player.containerMenu == null) return;
        ItemStack st = ItemStack.EMPTY;
        if (type == ClickType.THROW && slotId >= 0 && slotId < player.containerMenu.slots.size()) {
            st = player.containerMenu.slots.get(slotId).getItem();
        } else if (slotId == -999 && (type == ClickType.PICKUP || type == ClickType.THROW)) {
            st = player.containerMenu.getCarried();
        }
        if (DropGuard.isProtected(st) && !DropGuard.allowDrop()) ci.cancel();
    }
}
