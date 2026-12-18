/*
 * This file is part of HuskHomesGUI, licensed under the Apache License 2.0.
 *
 *  Copyright (c) William278 <will27528@gmail.com>
 *  Copyright (c) contributors
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package net.william278.huskhomes.gui.menu;

import de.themoep.inventorygui.InventoryGui;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.william278.huskhomes.api.HuskHomesAPI;
import net.william278.huskhomes.gui.HuskHomesGui;
import net.william278.huskhomes.position.Home;
import net.william278.huskhomes.position.SavedPosition;
import net.william278.huskhomes.position.Warp;
import net.william278.huskhomes.user.OnlineUser;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public abstract class Menu {
    private static final String TAG_KEY = "huskhomesgui:icon";
    private static final String CUSTOM_MODEL_DATA_KEY = "huskhomesgui:custom_model_data";
    protected static final int DIALOG_WIDTH = 200;
    private static final int OPTION_WIDTH = 60;

    protected final HuskHomesGui plugin;
    protected final HuskHomesAPI api;
    private final InventoryGui gui;

    protected Menu(@NotNull HuskHomesGui plugin, @NotNull String title, @NotNull String[] layout) {
        this.plugin = plugin;
        this.api = HuskHomesAPI.getInstance();
        this.gui = new InventoryGui(plugin, title, layout);
    }

    protected abstract Consumer<InventoryGui> buildMenu();

    public void show(@NotNull OnlineUser user) {
        buildMenu().accept(gui);
        gui.show(api.getPlayer(user));
    }

    public final void setPageNumber(@NotNull OnlineUser user, int pageNumber) {
        gui.setPageNumber(api.getPlayer(user), pageNumber);
    }

    protected final void update(@NotNull OnlineUser user, @NotNull Consumer<InventoryGui> change) {
        final Player player = api.getPlayer(user);
        if (gui.equals(InventoryGui.getOpen(player))) {
            change.accept(gui);
            gui.draw(player);
        }
    }

    public final int getPageNumber(@NotNull OnlineUser user) {
        return gui.getPageNumber(api.getPlayer(user));
    }

    public final void close(@NotNull OnlineUser user) {
        gui.close(api.getPlayer(user));
    }

    public final void destroy() {
        gui.destroy();
    }

    @NotNull
    protected static Component text(@NotNull HuskHomesGui plugin, @NotNull String localeId, @NotNull String... replacements) {
        return LegacyComponentSerializer.legacySection()
                .deserialize(plugin.getLocales().getLocale(localeId, replacements));
    }

    @NotNull
    protected final Component text(@NotNull String localeId, @NotNull String... replacements) {
        return text(plugin, localeId, replacements);
    }

    protected static void showDialog(@NotNull Player player, @NotNull DialogBase.Builder base, @NotNull DialogType type) {
        player.showDialog(Dialog.create(builder -> builder.empty()
                .base(base.canCloseWithEscape(false).build())
                .type(type)));
    }

    protected static void showGrid(@NotNull Player player, @NotNull Component title, @NotNull List<DialogBody> body,
                                   @NotNull List<ActionButton> buttons, @Nullable ActionButton exit, int columns) {
        showDialog(player, DialogBase.builder(title)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.NONE)
                        .body(body),
                DialogType.multiAction(buttons, exit, columns));
    }

    @NotNull
    protected static ActionButton button(@NotNull Component label, @NotNull Consumer<DialogResponseView> action) {
        return ActionButton.builder(label).action(callback(action)).build();
    }

    @NotNull
    protected static DialogAction callback(@NotNull Consumer<DialogResponseView> action) {
        return DialogAction.customClick((view, audience) -> action.accept(view),
                ClickCallback.Options.builder().uses(1).lifetime(ClickCallback.DEFAULT_LIFETIME).build());
    }

    @NotNull
    protected final ActionButton option(@NotNull String name, @NotNull String tooltipLocaleId, boolean selected,
                                        @NotNull Runnable action) {
        return ActionButton.create(text(selected ? "option_selected" : "option_unselected", name),
                text(tooltipLocaleId), OPTION_WIDTH, callback(view -> action.run()));
    }

    @NotNull
    protected final List<ActionButton> categoryButtons(@NotNull Set<Category> selected, @NotNull Runnable refresh) {
        final List<ActionButton> buttons = new ArrayList<>();
        for (Category category : Category.values()) {
            final boolean active = selected.contains(category);
            buttons.add(option(categoryName(category), active ? "option_deselect" : "option_select", active, () -> {
                if (!selected.remove(category)) {
                    selected.add(category);
                }
                refresh.run();
            }));
        }
        return buttons;
    }

    @NotNull
    private String categoryName(@NotNull Category category) {
        return plugin.getLocales().getRawLocale("category_" + category.id()).orElse(category.id());
    }

    @NotNull
    protected final String categoryNames(@NotNull Set<Category> categories, @NotNull String emptyLocaleId) {
        return categories.isEmpty() ? plugin.getLocales().getRawLocale(emptyLocaleId).orElse("")
                : categories.stream()
                .map(this::categoryName)
                .collect(Collectors.joining("、"));
    }

    protected final boolean canRate(@NotNull SavedPosition position) {
        return plugin.getRatings().isEnabled() && (!(position instanceof Home home) || home.isPublic());
    }

    @NotNull
    protected static ItemStack icon(int model) {
        final ItemStack item = new ItemStack(Material.STICK);
        item.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFloat(model).build());
        return item;
    }

    @NotNull
    protected static ItemStack filler() {
        final ItemStack item = icon(20036);
        item.editMeta(meta -> meta.setHideTooltip(true));
        return item;
    }

    /**
     * Get the itemstack to use for a saved position by icon tag
     *
     * @param position The saved position
     * @return The itemstack to use
     */
    protected ItemStack getPositionItemStack(@NotNull SavedPosition position, @NotNull Material fallbackMaterial) {
        final Map<String, String> tags = position.getMeta().getTags();
        final Material material = tags.containsKey(TAG_KEY) ? Material.matchMaterial(tags.get(TAG_KEY)) : null;
        final ItemStack itemStack = new ItemStack(material != null && material.isItem() ? material : fallbackMaterial);
        itemStack.addItemFlags(ItemFlag.values());
        if (tags.containsKey(CUSTOM_MODEL_DATA_KEY)) {
            try {
                itemStack.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                        .addFloat(Float.parseFloat(tags.get(CUSTOM_MODEL_DATA_KEY))).build());
            } catch (NumberFormatException ignored) {
            }
        }
        return itemStack;
    }

    /**
     * Set the material to use for a {@link SavedPosition} and update it in the database
     *
     * @param position The saved position
     * @param material The {@link Material} to use
     */
    protected void setPositionMaterial(@NotNull SavedPosition position, @NotNull ItemStack itemStack) {
        final Map<String, String> tags = position.getMeta().getTags();
        tags.put(TAG_KEY, itemStack.getType().getKey().toString());
        final CustomModelData model = itemStack.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
        if (model != null && !model.floats().isEmpty()) {
            tags.put(CUSTOM_MODEL_DATA_KEY, String.valueOf(model.floats().getFirst()));
        } else {
            tags.remove(CUSTOM_MODEL_DATA_KEY);
        }
        saveTags(position, tags);
    }

    protected final void setPositionCategories(@NotNull SavedPosition position, @NotNull Set<Category> categories) {
        final Map<String, String> tags = position.getMeta().getTags();
        if (categories.isEmpty()) {
            tags.remove(Category.TAG_KEY);
        } else {
            tags.put(Category.TAG_KEY, Category.format(categories));
        }
        saveTags(position, tags);
    }

    private void saveTags(@NotNull SavedPosition position, @NotNull Map<String, String> tags) {
        if (position instanceof Warp warp) {
            api.setWarpMetaTags(warp, tags);
        } else if (position instanceof Home home) {
            api.setHomeMetaTags(home, tags);
        } else {
            throw new IllegalArgumentException("Position must be a warp or home");
        }
    }

    /**
     * Represents different types of {@link SavedPosition} that a {@link ListMenu} can display
     */
    protected enum Type {
        HOME,
        PUBLIC_HOME,
        WARP
    }

}
