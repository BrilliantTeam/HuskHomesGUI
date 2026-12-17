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

import net.william278.huskhomes.position.SavedPosition;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public enum Category {
    CONTAINER_SHOP,
    MOB_FARM,
    MINIGAME,
    BUILDING,
    MUSIC,
    MAP_GALLERY,
    FREE_SUPPLIES,
    TUTORIAL,
    LOTTERY,
    OTHER;

    static final String TAG_KEY = "huskhomesgui:categories";

    @NotNull
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @NotNull
    static Set<Category> of(@NotNull SavedPosition position) {
        return parse(position.getMeta().getTags().get(TAG_KEY));
    }

    @NotNull
    static Set<Category> parse(@Nullable String tag) {
        final Set<Category> categories = EnumSet.noneOf(Category.class);
        if (tag != null) {
            final Set<String> ids = Set.copyOf(Arrays.asList(tag.split(",")));
            for (Category category : values()) {
                if (ids.contains(category.id())) {
                    categories.add(category);
                }
            }
        }
        return categories;
    }

    @NotNull
    static String format(@NotNull Set<Category> categories) {
        return categories.stream().map(Category::id).collect(Collectors.joining(","));
    }
}
