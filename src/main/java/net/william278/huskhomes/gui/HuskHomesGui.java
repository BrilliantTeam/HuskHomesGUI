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

package net.william278.huskhomes.gui;

import net.william278.desertwell.util.Version;
import net.william278.huskhomes.gui.command.HuskHomesGuiCommand;
import net.william278.huskhomes.gui.config.Locales;
import net.william278.huskhomes.gui.config.Settings;
import net.william278.huskhomes.gui.listener.ListListener;
import net.william278.huskhomes.gui.rating.RatingStorage;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.logging.Level;

public class HuskHomesGui extends JavaPlugin implements HuskHomesGuiPlugin {
    private Settings settings;
    private Locales locales;
    private RatingStorage ratings;

    public void onEnable() {
        // Load settings and locales
        this.reloadConfigFiles();
        this.ratings = new RatingStorage(this);

        // Register event listener and command
        getServer().getPluginManager().registerEvents(new ListListener(this), this);
        Objects.requireNonNull(getCommand("huskhomesgui")).setExecutor(new HuskHomesGuiCommand(this));

        // Log to console
        getLogger().log(Level.INFO, "Successfully enabled HuskHomes v" + getPluginMeta().getVersion());
    }

    public void reloadConfigFiles() {
        this.settings = loadSettings();
        this.locales = loadLocales();
    }

    @NotNull
    public RatingStorage getRatings() {
        return ratings;
    }

    @Override
    @NotNull
    public Version getPluginVersion() {
        return Version.fromString(getPluginMeta().getVersion(), "-");
    }

    @Override
    @NotNull
    public Settings getSettings() {
        return settings;
    }

    @Override
    @NotNull
    public Locales getLocales() {
        return locales;
    }
}
