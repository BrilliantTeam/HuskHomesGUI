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

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CategoryTest {

    @Test
    void roundTrip() {
        final Set<Category> all = EnumSet.allOf(Category.class);
        assertEquals(all, Category.parse(Category.format(all)));
    }

    @Test
    void ignoresMissingUnknownAndDuplicateIds() {
        assertEquals(Set.of(), Category.parse(null));
        assertEquals(Set.of(), Category.parse(""));
        assertEquals(Set.of(Category.MUSIC), Category.parse("removed_category,music,music"));
    }

}
