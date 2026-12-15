package com.friendhome;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** A chest menu built on the server, so friends without the mod can use it too. */
public final class HomeMenu {
    private static final int FIRST_SLOT = 2;

    public static void open(ServerPlayerEntity player) {
        Map<String, Loc> homes = HomeStore.of(player.getUuid());
        List<String> names = new ArrayList<>(homes.keySet());
        SimpleInventory inventory = new SimpleInventory(9);

        for (int i = 0; i < HomeStore.MAX; i++) {
            if (i < names.size()) {
                inventory.setStack(FIRST_SLOT + i, homeItem(names.get(i), homes.get(names.get(i))));
            } else {
                ItemStack empty = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
                empty.setCustomName(plain("Empty slot", Formatting.DARK_GRAY));
                setLore(empty, plain("Use /sethome <name>", Formatting.GRAY));
                inventory.setStack(FIRST_SLOT + i, empty);
            }
        }

        player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
                (syncId, playerInv, p) -> new Menu(syncId, playerInv, inventory, names),
                Text.literal("Your homes")));
    }

    private static ItemStack homeItem(String name, Loc loc) {
        ItemStack stack = new ItemStack(Items.RED_BED);
        stack.setCustomName(plain(name, Formatting.GOLD));
        setLore(stack, plain(loc.describe(), Formatting.GRAY), plain("Click to teleport", Formatting.GREEN));
        return stack;
    }

    private static Text plain(String text, Formatting color) {
        return Text.literal(text).styled(s -> s.withItalic(false).withColor(color));
    }

    private static void setLore(ItemStack stack, Text... lines) {
        NbtList lore = new NbtList();
        for (Text line : lines) lore.add(NbtString.of(Text.Serializer.toJson(line)));
        stack.getOrCreateSubNbt("display").put("Lore", lore);
    }

    private static class Menu extends GenericContainerScreenHandler {
        private final List<String> names;

        Menu(int syncId, PlayerInventory playerInv, Inventory inventory, List<String> names) {
            super(ScreenHandlerType.GENERIC_9X1, syncId, playerInv, inventory, 1);
            this.names = names;
        }

        @Override
        public void onSlotClick(int slot, int button, SlotActionType type, PlayerEntity player) {
            int index = slot - FIRST_SLOT;
            if (type == SlotActionType.PICKUP && index >= 0 && index < names.size()
                    && player instanceof ServerPlayerEntity sp) {
                sp.closeHandledScreen();
                Commands.teleportHome(sp, names.get(index));
                return;
            }
            syncState(); // undo anything the client tried to move
        }

        @Override
        public ItemStack quickMove(PlayerEntity player, int slot) {
            return ItemStack.EMPTY;
        }
    }
}
