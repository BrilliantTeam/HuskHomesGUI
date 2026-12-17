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

package net.william278.huskhomes.gui.rating;

import net.william278.huskhomes.BukkitHuskHomes;
import net.william278.huskhomes.database.Database;
import net.william278.huskhomes.database.MySqlDatabase;
import net.william278.huskhomes.database.SqLiteDatabase;
import net.william278.huskhomes.gui.HuskHomesGui;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public class RatingStorage {
    public static final int MAX_COMMENT_LENGTH = 200;

    private final HuskHomesGui plugin;
    private final BukkitHuskHomes huskHomes;
    private final Method getConnection;
    private volatile boolean enabled;

    public RatingStorage(@NotNull HuskHomesGui plugin) {
        this.plugin = plugin;
        this.huskHomes = (BukkitHuskHomes) plugin.getServer().getPluginManager().getPlugin("HuskHomes");
        this.getConnection = findConnectionMethod();
        if (getConnection == null) {
            plugin.getLogger().warning("Ratings are disabled: HuskHomes must be using a MySQL, MariaDB or SQLite database");
            return;
        }
        final String options = isSqLite() ? ""
                : " ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci";
        run(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TABLE IF NOT EXISTS `huskhomesgui_ratings` (
                            `position_uuid` CHAR(36) NOT NULL,
                            `author_uuid` CHAR(36) NOT NULL,
                            `author_name` VARCHAR(32) NOT NULL,
                            `recommend` BOOLEAN NOT NULL,
                            `comment` VARCHAR(%d) NOT NULL,
                            `time` BIGINT NOT NULL,
                            PRIMARY KEY (`position_uuid`, `author_uuid`)
                        )%s""".formatted(MAX_COMMENT_LENGTH, options));
                statement.execute("""
                        CREATE TABLE IF NOT EXISTS `huskhomesgui_visits` (
                            `position_uuid` CHAR(36) NOT NULL,
                            `player_uuid` CHAR(36) NOT NULL,
                            PRIMARY KEY (`position_uuid`, `player_uuid`)
                        )%s""".formatted(options));
            }
            enabled = true;
            return null;
        });
    }

    public boolean isEnabled() {
        return enabled;
    }

    @NotNull
    public CompletableFuture<Map<UUID, Rating.Stats>> stats() {
        return run(connection -> {
            final Map<UUID, Rating.Stats> stats = new HashMap<>();
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT `position_uuid`, SUM(`recommend`) AS `likes`, COUNT(*) AS `total`
                    FROM `huskhomesgui_ratings` GROUP BY `position_uuid`""");
                 ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    final int likes = result.getInt("likes");
                    stats.put(UUID.fromString(result.getString("position_uuid")),
                            new Rating.Stats(likes, result.getInt("total") - likes, 0));
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT `position_uuid`, COUNT(*) AS `visits`
                    FROM `huskhomesgui_visits` GROUP BY `position_uuid`""");
                 ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    final UUID position = UUID.fromString(result.getString("position_uuid"));
                    final Rating.Stats rated = stats.getOrDefault(position, Rating.Stats.NONE);
                    stats.put(position, new Rating.Stats(rated.likes(), rated.dislikes(), result.getInt("visits")));
                }
            }
            return stats;
        });
    }

    public void visit(@NotNull UUID position, @NotNull UUID player) {
        run(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "REPLACE INTO `huskhomesgui_visits` (`position_uuid`, `player_uuid`) VALUES (?, ?)")) {
                statement.setString(1, position.toString());
                statement.setString(2, player.toString());
                statement.executeUpdate();
            }
            return null;
        });
    }

    @NotNull
    public CompletableFuture<List<Rating>> list(@NotNull UUID position) {
        return run(connection -> {
            final List<Rating> ratings = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT `author_uuid`, `author_name`, `recommend`, `comment`, `time`
                    FROM `huskhomesgui_ratings` WHERE `position_uuid` = ? ORDER BY `time` DESC""")) {
                statement.setString(1, position.toString());
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        ratings.add(new Rating(UUID.fromString(result.getString("author_uuid")),
                                result.getString("author_name"), result.getBoolean("recommend"),
                                result.getString("comment"), result.getLong("time")));
                    }
                }
            }
            return ratings;
        });
    }

    @NotNull
    public CompletableFuture<Void> save(@NotNull UUID position, @NotNull Rating rating) {
        return run(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    REPLACE INTO `huskhomesgui_ratings`
                    (`position_uuid`, `author_uuid`, `author_name`, `recommend`, `comment`, `time`)
                    VALUES (?, ?, ?, ?, ?, ?)""")) {
                statement.setString(1, position.toString());
                statement.setString(2, rating.author().toString());
                statement.setString(3, rating.authorName());
                statement.setBoolean(4, rating.recommend());
                statement.setString(5, rating.comment());
                statement.setLong(6, rating.time());
                statement.executeUpdate();
            }
            return null;
        });
    }

    private boolean isSqLite() {
        return huskHomes.getDatabase() instanceof SqLiteDatabase;
    }

    private Method findConnectionMethod() {
        final Database database = huskHomes.getDatabase();
        if (!(database instanceof MySqlDatabase) && !isSqLite()) {
            return null;
        }
        try {
            final Method method = database.getClass().getDeclaredMethod("getConnection");
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException e) {
            plugin.getLogger().log(Level.WARNING, "Unsupported HuskHomes version", e);
            return null;
        }
    }

    @NotNull
    private <T> CompletableFuture<T> run(@NotNull Query<T> query) {
        final CompletableFuture<T> future = CompletableFuture.supplyAsync(() -> {
            try {
                final Connection connection = (Connection) getConnection.invoke(huskHomes.getDatabase());
                if (isSqLite()) {
                    return query.run(connection);
                }
                try (connection) {
                    return query.run(connection);
                }
            } catch (ReflectiveOperationException | SQLException e) {
                throw new IllegalStateException(e);
            }
        }, task -> plugin.getServer().getAsyncScheduler().runNow(plugin, scheduled -> task.run()));
        future.exceptionally(e -> {
            plugin.getLogger().log(Level.SEVERE, "Failed to access the ratings database", e);
            return null;
        });
        return future;
    }

    @FunctionalInterface
    private interface Query<T> {
        T run(@NotNull Connection connection) throws SQLException;
    }

}
