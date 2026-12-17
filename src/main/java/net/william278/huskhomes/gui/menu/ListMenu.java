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

import de.themoep.inventorygui.*;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import net.william278.huskhomes.gui.HuskHomesGui;
import net.william278.huskhomes.gui.rating.Rating;
import net.william278.huskhomes.position.Home;
import net.william278.huskhomes.position.SavedPosition;
import net.william278.huskhomes.position.Warp;
import net.william278.huskhomes.teleport.TeleportationException;
import net.william278.huskhomes.user.OnlineUser;
import net.william278.huskhomes.user.User;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A menu for displaying a list of saved positions
 */
public class ListMenu<T extends SavedPosition> extends Menu {

    private static final String EDIT_HOME_PERMISSION = "huskhomes.command.edithome";
    private static final String EDIT_HOME_OTHER_PERMISSION = "huskhomes.command.edithome.other";
    private static final String EDIT_WARP_PERMISSION = "huskhomes.command.editwarp";
    private static final int DONE_WIDTH = 154;
    private final List<T> positions;
    private final Type type;
    private final int pageNumber = 1;
    private String server;
    private final Set<Category> categories = EnumSet.noneOf(Category.class);
    private Map<UUID, Rating.Stats> stats = Map.of();
    private SortOrder sort = SortOrder.NAME;

    @NotNull
    public static ListMenu<Home> homes(@NotNull HuskHomesGui plugin, @NotNull List<Home> homes, @NotNull User owner) {
        return new ListMenu<>(plugin, homes, Type.HOME,
                plugin.getLocales().getLocale("homes_menu_title", owner.getName()));
    }

    @NotNull
    public static ListMenu<Home> publicHomes(@NotNull HuskHomesGui plugin, @NotNull List<Home> homes) {
        return new ListMenu<>(plugin, homes, Type.PUBLIC_HOME,
                plugin.getLocales().getLocale("public_homes_menu_title"));
    }

    @NotNull
    public static ListMenu<Warp> warps(@NotNull HuskHomesGui plugin, @NotNull List<Warp> warps) {
        return new ListMenu<>(plugin, warps, Type.WARP,
                plugin.getLocales().getLocale("warps_menu_title"));
    }

    private ListMenu(@NotNull HuskHomesGui plugin, @NotNull List<T> positions, @NotNull ListMenu.Type type, @NotNull String title) {
        super(plugin, title, getMenuLayout(plugin));
        this.positions = positions;
        this.type = type;
    }

    @NotNull
    private static String[] getMenuLayout(@NotNull HuskHomesGui plugin) {
        return Arrays.copyOfRange(new String[]{
                        "ppppppppp",
                        "ppppppppp",
                        "ppppppppp",
                        "ppppppppp",
                        "ppppppppp",
                        "cl  i  nf"},
                6 - plugin.getSettings().getMenuSize(), 6);
    }

    @Override
    protected Consumer<InventoryGui> buildMenu() {
        return (menu) -> {
            menu.setFiller(filler());

            // Add button at row 6, slot 1: STICK with CMD 20004, executes /gmp gui open 傳送功能.yml
            menu.addElement(new StaticGuiElement('c',
                    icon(20004),
                    (click) -> {
                        if (click.getWhoClicked() instanceof Player player) {
                            player.performCommand("gmp gui open 傳送功能.yml");
                        }
                        return true;
                    },
                    plugin.getLocales().getLocale("teleport_function_button")));

            menu.addElement(new DynamicGuiElement('f', (viewer) -> new StaticGuiElement('f',
                    icon(20005),
                    (click) -> {
                        if (click.getWhoClicked() instanceof Player player) {
                            final int page = getPageNumber(api.adaptUser(player));
                            this.close(api.adaptUser(player));
                            openFilter(player, page);
                        }
                        return true;
                    },
                    plugin.getLocales().getLocale("filter_button",
                            server == null ? plugin.getLocales().getRawLocale("filter_server_any").orElse("") : server,
                            categoryNames(categories, "filter_category_any"),
                            matchCount(),
                            Integer.toString(positions.size())),
                    plugin.getLocales().getLocale("filter_button_sort", sortName(sort)))));

            // Add pagination handling
            menu.addElement(getPositionGroup(plugin, positions));
            menu.addElement(new GuiPageElement('l',
                    icon(20037),
                    GuiPageElement.PageAction.PREVIOUS,
                    plugin.getLocales().getLocale("pagination_previous_page")));
            menu.addElement(new GuiPageElement('n',
                    icon(20048),
                    GuiPageElement.PageAction.NEXT,
                    plugin.getLocales().getLocale("pagination_next_page")));
            menu.setPageNumber(pageNumber);

            // Add controls information
            if (plugin.getSettings().doShowMenuControls()) {
                menu.addElement(new StaticGuiElement('i',
                        icon(20007),
                        plugin.getLocales().getLocale("menu_controls_title"),
                        plugin.getLocales().getLocale("menu_controls_details"),
                        plugin.getRatings().isEnabled() ? plugin.getLocales().getLocale("menu_controls_ratings") : ""));
            }
        };
    }

    @Override
    public void show(@NotNull OnlineUser user) {
        super.show(user);
        if (!plugin.getRatings().isEnabled()) {
            return;
        }
        final Player player = api.getPlayer(user);
        plugin.getRatings().stats().thenAccept(loaded -> player.getScheduler().runDelayed(plugin, task -> {
            this.stats = loaded;
            update(user, menu -> {
                menu.removeElement('p');
                menu.addElement(getPositionGroup(plugin, positions));
            });
        }, null, 2L));
    }

    private void openFilter(@NotNull Player player, int page) {
        final Set<String> servers = new LinkedHashSet<>(plugin.getSettings().getServerOrder());
        positions.stream().map(SavedPosition::getServer).sorted().forEach(servers::add);

        final Runnable refresh = () -> openFilter(player, 0);
        final List<ActionButton> categoryColumns = categoryButtons(categories, refresh);
        final List<ActionButton> serverColumn = new ArrayList<>();
        serverColumn.add(serverButton(null, refresh));
        servers.forEach(name -> serverColumn.add(serverButton(name, refresh)));
        final List<ActionButton> sortColumn = new ArrayList<>();
        for (SortOrder order : SortOrder.values()) {
            sortColumn.add(option(sortName(order), order.localeId() + "_tooltip", sort == order, () -> {
                sort = order;
                refresh.run();
            }));
        }
        final ActionButton clear = option(plugin.getLocales().getRawLocale("filter_clear").orElse(""),
                "filter_clear_tooltip", false, () -> {
                    server = null;
                    categories.clear();
                    refresh.run();
                });

        final ActionButton spacer = ActionButton.create(Component.empty(), null, 1, null);
        final int rows = Math.max((categoryColumns.size() + 1) / 2, Math.max(serverColumn.size(), sortColumn.size() + 1));
        final List<ActionButton> buttons = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            buttons.add(cell(categoryColumns, row * 2, spacer));
            buttons.add(cell(categoryColumns, row * 2 + 1, spacer));
            buttons.add(spacer);
            buttons.add(cell(serverColumn, row, spacer));
            buttons.add(spacer);
            buttons.add(row == rows - 1 ? clear : cell(sortColumn, row, spacer));
        }
        buttons.add(ActionButton.create(text("filter_done"), null, DONE_WIDTH, callback(view -> {
            player.closeDialog();
            showPage(api.adaptUser(player), page);
        })));

        showGrid(player, text("filter_title"),
                List.of(DialogBody.plainMessage(text("filter_description", matchCount(), Integer.toString(positions.size())))),
                buttons, null, 6);
    }

    @NotNull
    private static ActionButton cell(@NotNull List<ActionButton> column, int index, @NotNull ActionButton spacer) {
        return index < column.size() ? column.get(index) : spacer;
    }

    @NotNull
    private ActionButton serverButton(@Nullable String name, @NotNull Runnable refresh) {
        return option(name == null ? plugin.getLocales().getRawLocale("filter_server_any").orElse("") : name,
                api.getServer().equals(name) ? "filter_server_here" : "option_select",
                Objects.equals(server, name), () -> {
                    server = name;
                    refresh.run();
                });
    }

    @NotNull
    private String matchCount() {
        return Long.toString(positions.stream().filter(this::matches).count());
    }

    private void showPage(@NotNull OnlineUser user, int page) {
        this.show(user);
        this.setPageNumber(user, page);
    }

    private boolean matches(@NotNull SavedPosition position) {
        return (server == null || server.equals(position.getServer()))
                && (categories.isEmpty() || !Collections.disjoint(categories, Category.of(position)));
    }

    @NotNull
    private GuiElementGroup getPositionGroup(@NotNull HuskHomesGui plugin, @NotNull List<T> positions) {
        final GuiElementGroup group = new GuiElementGroup('p');
        positions.stream().filter(this::matches)
                .sorted(Comparator.comparingInt(position -> -sort.score(stats(position))))
                .forEach(position -> group.addElement(getPositionButton(plugin, position)));
        return group;
    }

    private void openRatings(@NotNull Player player, @NotNull SavedPosition position) {
        if (!canRate(position)) {
            return;
        }
        final OnlineUser user = api.adaptUser(player);
        final int page = getPageNumber(user);
        RatingMenu.open(plugin, player, position, () -> showPage(user, page));
    }

    @NotNull
    private String ratingLine(@NotNull SavedPosition position) {
        if (!canRate(position)) {
            return "";
        }
        final Rating.Stats stats = stats(position);
        return plugin.getLocales().getLocale("item_rating",
                Integer.toString(stats.likes()), Integer.toString(stats.dislikes()))
                + "\n" + plugin.getLocales().getLocale("item_visits", Integer.toString(stats.visits()));
    }

    @NotNull
    private Rating.Stats stats(@NotNull SavedPosition position) {
        return stats.getOrDefault(position.getUuid(), Rating.Stats.NONE);
    }

    @NotNull
    private String sortName(@NotNull SortOrder order) {
        return plugin.getLocales().getRawLocale(order.localeId()).orElse(order.name());
    }

    // Get a position select button for a SavedPosition
    @SuppressWarnings("unchecked")
    @NotNull
    private DynamicGuiElement getPositionButton(@NotNull HuskHomesGui plugin, @NotNull SavedPosition position) {
        return new DynamicGuiElement('e', (viewer) -> new StaticGuiElement('e',
                new ItemStack(getPositionItemStack(position, plugin.getSettings().getDefaultIcon())),
                (click) -> {
                    if (click.getWhoClicked() instanceof Player player) {
                        final OnlineUser user = api.adaptUser(player);
                        switch (click.getType()) {
                            case LEFT -> {
                                final ItemStack newItem = player.getItemOnCursor();
                                if (newItem.getType() == Material.AIR) {
                                    // teleport
                                    this.close(user);
                                    this.destroy();

                                    try {
                                        api.teleportBuilder(user)
                                                .target(position)
                                                .toTimedTeleport()
                                                .execute();
                                    } catch (TeleportationException ignored) {
                                    }
                                    return true;
                                }

                                // Update the icon with the item on the cursor
                                switch (type) {
                                    case HOME, PUBLIC_HOME -> {
                                        if (player.getUniqueId().equals(((Home) position).getOwner().getUuid())) {
                                            if (!player.hasPermission(EDIT_HOME_PERMISSION)) {
                                                return true;
                                            }
                                        } else {
                                            if (!player.hasPermission(EDIT_HOME_OTHER_PERMISSION)) {
                                                return true;
                                            }
                                        }
                                    }
                                    case WARP -> {
                                        if (!player.hasPermission(EDIT_WARP_PERMISSION)) {
                                            return true;
                                        }
                                    }
                                }
                                setPositionMaterial(position, newItem);
                                click.getGui().draw();
                            }

                            case RIGHT, DROP -> { // DROP: geyser player throw item
                                switch (type) {
                                    case WARP -> {
                                        if (!player.hasPermission(EDIT_WARP_PERMISSION)) {
                                            openRatings(player, position);
                                            return true;
                                        }
                                    }
                                    case PUBLIC_HOME, HOME -> {
                                        if (position instanceof Home home) {
                                            if (!player.hasPermission(EDIT_HOME_PERMISSION)) {
                                                openRatings(player, position);
                                                return true;
                                            }
                                            if (!player.getUniqueId().equals(home.getOwner().getUuid())
                                                    && !player.hasPermission(EDIT_HOME_OTHER_PERMISSION)) {
                                                openRatings(player, position);
                                                return true;
                                            }
                                        }
                                    }
                                }
                                if (position instanceof Home home) {
                                    EditMenu.home(plugin, home, (ListMenu<Home>) this, getPageNumber(user)).show(user);
                                } else if (position instanceof Warp warp) {
                                    EditMenu.warp(plugin, warp, (ListMenu<Warp>) this, getPageNumber(user)).show(user);
                                }
                            }
                        }
                    }
                    return true;
                },

                // home name
                // Only use "item_name_public" for public home in home list
                ((type == Type.HOME && ((Home) position).isPublic()) ?
                        plugin.getLocales().getLocale("item_name_public", position.getName())
                        : plugin.getLocales().getLocale("item_name", position.getName())),

                // description
                (!position.getMeta().getDescription().isBlank() ?
                        plugin.getLocales().getLocale("item_description", position.getMeta().getDescription())
                        : plugin.getLocales().getLocale("item_description_blank")),

                // player name
                (position instanceof Home home ?
                        type == Type.PUBLIC_HOME ?
                                plugin.getLocales().getLocale("home_owner_name", home.getOwner().getName())
                                : ""
                        : ""),

                plugin.getLocales().getLocale("item_server", position.getServer()),
                (Category.of(position).isEmpty() ? ""
                        : plugin.getLocales().getLocale("item_category", categoryNames(Category.of(position), "category_none"))),
                ratingLine(position),

                // item_controls
                (plugin.getSettings().camelCase() ?
                        plugin.getLocales().getLocale("item_controls")
                        : "")
        ));
    }

    private enum SortOrder {
        NAME,
        RATING,
        VISITS;

        @NotNull
        private String localeId() {
            return "sort_" + name().toLowerCase(Locale.ROOT);
        }

        private int score(@NotNull Rating.Stats stats) {
            return switch (this) {
                case NAME -> 0;
                case RATING -> stats.likes() - stats.dislikes();
                case VISITS -> stats.visits();
            };
        }
    }

}
