package de.themoep.inventorygui;

/*
 * Copyright 2017 Max Lee (https://github.com/Phoenix616)
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

@ApiStatus.Internal
public class GuiView {

    private static final MethodHandle GET_TOP_INVENTORY = unreflect("getTopInventory");
    private static final MethodHandle GET_BOTTOM_INVENTORY = unreflect("getBottomInventory");
    private static final MethodHandle GET_PLAYER = unreflect("getPlayer");
    private static final MethodHandle GET_TYPE = unreflect("getType");
    private static final MethodHandle SET_ITEM = unreflect("setItem");
    private static final MethodHandle GET_ITEM = unreflect("getItem");
    private static final MethodHandle SET_CURSOR = unreflect("setCursor");
    private static final MethodHandle GET_CURSOR = unreflect("getCursor");
    private static final MethodHandle GET_INVENTORY = unreflect("getInventory");
    private static final MethodHandle CONVERT_SLOT = unreflect("convertSlot");
    private static final MethodHandle GET_SLOT_TYPE = unreflect("getSlotType");
    private static final MethodHandle CLOSE = unreflect("close");
    private static final MethodHandle COUNT_SLOTS = unreflect("countSlots");
    private static final MethodHandle SET_PROPERTY = unreflect("setProperty");
    private static final MethodHandle GET_TITLE = unreflect("getTitle");

    /*
     * PATCHED for Parkour: upstream InventoryGui 1.6.6 cached instances in a
     * static WeakHashMap<InventoryView, GuiView>. Each value strongly referenced
     * its own key (the "view" field), so entries were never cleared and every
     * opened GUI kept the player's InventoryView, and through it the whole
     * ServerPlayer, in memory forever. GuiView is a stateless wrapper, so a new
     * instance is returned instead of caching one.
     */
    public static GuiView of(InventoryView view) {
        return new GuiView(view);
    }

    private final InventoryView view;

    public GuiView(InventoryView view) {
        this.view = view;
    }

    public Inventory getTopInventory() {
        return invoke(GET_TOP_INVENTORY);
    }

    public Inventory getBottomInventory() {
        return invoke(GET_BOTTOM_INVENTORY);
    }

    public HumanEntity getPlayer() {
        return invoke(GET_PLAYER);
    }

    public InventoryType getType() {
        return invoke(GET_TYPE);
    }

    public void setItem(int slot, ItemStack item) {
        try {
            SET_ITEM.invoke(view, slot, item);
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new AssertionError(t);
        }
    }

    public ItemStack getItem(int slot) {
        return invoke(GET_ITEM, slot);
    }

    public void setCursor(ItemStack item) {
        try {
            SET_CURSOR.invoke(view, item);
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new AssertionError(t);
        }
    }

    public ItemStack getCursor() {
        return invoke(GET_CURSOR);
    }

    public Inventory getInventory(int rawSlot) {
        return invoke(GET_INVENTORY, rawSlot);
    }

    public int convertSlot(int slot) {
        return invoke(CONVERT_SLOT, slot);
    }

    public InventoryType.SlotType getSlotType(int slot) {
        return invoke(GET_SLOT_TYPE, slot);
    }

    public void close() {
        try {
            CLOSE.invoke(view);
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new AssertionError(t);
        }
    }

    public int countSlots() {
        return invoke(COUNT_SLOTS);
    }

    public boolean setProperty(InventoryView.Property prop, int value) {
        try {
            return (boolean) SET_PROPERTY.invoke(prop, value);
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new AssertionError(t);
        }
    }

    public String getTitle() {
        return invoke(GET_TITLE);
    }

    @SuppressWarnings("unchecked")
    private <T> T invoke(MethodHandle method) {
        try {
            return (T) method.invoke(view);
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new AssertionError(t);
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T invoke(MethodHandle method, int slot) {
        try {
            return (T) method.invoke(view, slot);
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable t) {
            throw new AssertionError(t);
        }
    }

    private static MethodHandle unreflect(String name) {
        for (Method method : InventoryView.class.getDeclaredMethods()) {
            if (method.getName().equals(name)) {
                try {
                    return MethodHandles.lookup().unreflect(method);
                } catch (Throwable ignored) { }
            }
        }
        return null;
    }
}
