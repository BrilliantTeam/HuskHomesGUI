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

import de.themoep.inventorygui.DynamicGuiElement;
import de.themoep.inventorygui.GuiElementGroup;
import de.themoep.inventorygui.GuiPageElement;
import de.themoep.inventorygui.InventoryGui;
import de.themoep.inventorygui.StaticGuiElement;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.william278.huskhomes.gui.HuskHomesGui;
import net.william278.huskhomes.gui.rating.Rating;
import net.william278.huskhomes.gui.rating.RatingStorage;
import net.william278.huskhomes.position.Home;
import net.william278.huskhomes.position.SavedPosition;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

import static net.william278.huskhomes.gui.config.Locales.textWrap;

public class RatingMenu extends Menu {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
            .withZone(ZoneId.systemDefault());
    private static final String LIKE = "like";
    private static final String DISLIKE = "dislike";

    private final Player viewer;
    private final SavedPosition position;
    private final List<Rating> ratings;
    private final Runnable back;

    public static void open(@NotNull HuskHomesGui plugin, @NotNull Player player,
                            @NotNull SavedPosition position, @NotNull Runnable back) {
        plugin.getRatings().list(position.getUuid()).whenComplete((ratings, error) ->
                player.getScheduler().run(plugin, task -> {
                    if (error != null) {
                        player.sendMessage(text(plugin, "rating_failed"));
                        back.run();
                        return;
                    }
                    final RatingMenu menu = new RatingMenu(plugin, player, position, ratings, back);
                    menu.show(menu.api.adaptUser(player));
                }, null));
    }

    private RatingMenu(@NotNull HuskHomesGui plugin, @NotNull Player viewer, @NotNull SavedPosition position,
                       @NotNull List<Rating> ratings, @NotNull Runnable back) {
        super(plugin, plugin.getLocales().getLocale("rating_menu_title", position.getName()), new String[]{
                "ccccccccc",
                "ccccccccc",
                "ccccccccc",
                "bl  r  n "
        });
        this.viewer = viewer;
        this.position = position;
        this.ratings = ratings;
        this.back = back;
    }

    @Override
    protected Consumer<InventoryGui> buildMenu() {
        return (menu) -> {
            menu.setCloseAction(i -> false);
            menu.setFiller(filler());

            final GuiElementGroup group = new GuiElementGroup('c');
            ratings.forEach(rating -> group.addElement(new DynamicGuiElement('e', (player) -> ratingItem(rating))));
            menu.addElement(group);

            menu.addElement(new StaticGuiElement('b',
                    icon(20004),
                    (click) -> {
                        this.close(api.adaptUser(viewer));
                        back.run();
                        this.destroy();
                        return true;
                    },
                    plugin.getLocales().getLocale("back_button")));
            menu.addElement(new GuiPageElement('l',
                    icon(20037),
                    GuiPageElement.PageAction.PREVIOUS,
                    plugin.getLocales().getLocale("pagination_previous_page")));
            menu.addElement(new GuiPageElement('n',
                    icon(20048),
                    GuiPageElement.PageAction.NEXT,
                    plugin.getLocales().getLocale("pagination_next_page")));

            final int likes = (int) ratings.stream().filter(Rating::recommend).count();
            final boolean owner = position instanceof Home home
                    && home.getOwner().getUuid().equals(viewer.getUniqueId());
            menu.addElement(new StaticGuiElement('r',
                    icon(21118),
                    (click) -> {
                        if (!owner) {
                            this.close(api.adaptUser(viewer));
                            this.destroy();
                            rate();
                        }
                        return true;
                    },
                    plugin.getLocales().getLocale("rating_button",
                            Integer.toString(likes), Integer.toString(ratings.size() - likes)),
                    plugin.getLocales().getLocale(owner ? "rating_button_owner"
                            : ownRating() == null ? "rating_button_new" : "rating_button_update")));
        };
    }

    @NotNull
    private StaticGuiElement ratingItem(@NotNull Rating rating) {
        final ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile().uuid(rating.author()).build());
        return new StaticGuiElement('e', head,
                plugin.getLocales().getLocale("rating_item_name", rating.authorName()),
                plugin.getLocales().getLocale(rating.recommend() ? "rating_item_like" : "rating_item_dislike",
                        DATE.format(Instant.ofEpochMilli(rating.time()))),
                rating.comment().isEmpty() ? "" : plugin.getLocales().getLocale("rating_item_comment")
                        + textWrap(plugin, rating.comment(), "rating_item_comment_line").replaceFirst("\n$", ""),
                plugin.getLocales().getLocale("rating_item_end"));
    }

    private Rating ownRating() {
        return ratings.stream().filter(rating -> rating.author().equals(viewer.getUniqueId())).findFirst().orElse(null);
    }

    private void rate() {
        final Rating own = ownRating();
        final boolean liked = own == null || own.recommend();
        showDialog(viewer, DialogBase.builder(text("rating_dialog_title", position.getName()))
                        .inputs(List.of(
                                DialogInput.singleOption("recommend", text("rating_dialog_recommend"), List.of(
                                        SingleOptionDialogInput.OptionEntry.create(LIKE, text("rating_like"), liked),
                                        SingleOptionDialogInput.OptionEntry.create(DISLIKE, text("rating_dislike"), !liked)
                                )).width(DIALOG_WIDTH).build(),
                                DialogInput.text("comment", text("rating_dialog_comment"))
                                        .initial(own == null ? "" : own.comment())
                                        .maxLength(RatingStorage.MAX_COMMENT_LENGTH)
                                        .width(DIALOG_WIDTH)
                                        .multiline(TextDialogInput.MultilineOptions.create(4, null))
                                        .build())),
                DialogType.confirmation(
                        button(text("rating_dialog_submit"), view -> {
                            final String input = view.getText("comment");
                            final String comment = input == null ? ""
                                    : input.replaceAll("[\\p{Cntrl}§]+", " ").replace('&', '＆').trim();
                            final Rating rating = new Rating(viewer.getUniqueId(), viewer.getName(),
                                    !DISLIKE.equals(view.getText("recommend")),
                                    comment.substring(0, Math.min(comment.length(), RatingStorage.MAX_COMMENT_LENGTH)),
                                    System.currentTimeMillis());
                            plugin.getRatings().save(position.getUuid(), rating).whenComplete((saved, error) ->
                                    viewer.getScheduler().run(plugin, task -> {
                                        if (error != null) {
                                            viewer.sendMessage(text("rating_failed"));
                                            back.run();
                                            return;
                                        }
                                        open(plugin, viewer, position, back);
                                    }, null));
                        }),
                        button(text("dialog_back"), view -> open(plugin, viewer, position, back))));
    }

}
