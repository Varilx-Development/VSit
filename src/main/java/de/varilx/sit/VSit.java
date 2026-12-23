package de.varilx.sit;

import de.varilx.BaseAPI;
import de.varilx.BaseSpigotAPI;
import de.varilx.configuration.VaxConfiguration;
import de.varilx.sit.command.CrawlCommand;
import de.varilx.sit.command.SitCommand;
import de.varilx.sit.listener.BlockSitListener;
import de.varilx.sit.listener.ConnectionListener;
import de.varilx.sit.listener.CrawlListener;
import de.varilx.sit.listener.PlayerSitListener;
import de.varilx.utils.language.LanguageUtils;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Getter
public final class VSit extends JavaPlugin {

    private NamespacedKey sitKey;
    private NamespacedKey playerSitKey;
    private NamespacedKey sitBlockedKey;
    private NamespacedKey crawlKey;
    private NamespacedKey crawlBlockedKey;

    private final Map<UUID, Location> crawlingBarriers = new HashMap<>();
    public final Map<UUID, ArmorStand> playerSitStands = new HashMap<>();
    private final Map<UUID, Long> sitCooldowns = new HashMap<>();

    @Override
    public void onEnable() {
        this.sitKey = new NamespacedKey(this, "sit");
        this.playerSitKey = new NamespacedKey(this, "player-sit");
        this.sitBlockedKey = new NamespacedKey(this, "vsit_blocked");
        this.crawlKey = new NamespacedKey(this, "vcrawl_active");
        this.crawlBlockedKey = new NamespacedKey(this, "vcrawl_blocked");

        cleanupSitStands();
        playerSitStands.clear();
        crawlingBarriers.clear();
        sitCooldowns.clear();

        new BaseSpigotAPI(this, 24310).enable();

        Bukkit.getPluginManager().registerEvents(new BlockSitListener(this), this);
        Bukkit.getPluginManager().registerEvents(new PlayerSitListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ConnectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new CrawlListener(this), this);

        new SitCommand(this);
        new CrawlCommand(this);

        Bukkit.getScheduler().runTaskTimer(this, this::cleanupExpiredCooldowns, 600L, 600L);

        initializeConfigWithDefaults();
        updateLanguageFiles();

        sendMessage(Bukkit.getServer().getConsoleSender(), "startup");
    }

    @Override
    public void onDisable() {
        for (Location barrierLocation : crawlingBarriers.values()) {
            Block block = barrierLocation.getBlock();
            if (block.getType() == Material.BARRIER) {
                block.setType(Material.AIR);
            }
        }
        crawlingBarriers.clear();

        for (ArmorStand stand : playerSitStands.values()) {
            if (stand != null && !stand.isDead()) {
                stand.remove();
            }
        }
        playerSitStands.clear();

        cleanupSitStands();
        sitCooldowns.clear();
    }

    private void cleanupSitStands() {
        for (World world : Bukkit.getWorlds()) {
            for (ArmorStand armorStand : world.getEntitiesByClass(ArmorStand.class)) {
                if (!armorStand.getPersistentDataContainer().has(sitKey, PersistentDataType.BOOLEAN)) continue;
                armorStand.remove();
            }
        }
    }

    public static boolean shouldSendMessage(@Nullable String rawMessage) {
        return rawMessage == null || !rawMessage.isBlank();
    }

    public void sendMessage(@Nullable CommandSender target, String path, TagResolver... resolvers) {
        sendMessage(target, path, null, resolvers);
    }

    public void sendMessage(@Nullable CommandSender target, String path, @Nullable String playerName, TagResolver... resolvers) {
        if (target == null) return;
        VaxConfiguration languageConfig = BaseAPI.get().getCurrentLanguageConfiguration();
        if (languageConfig == null) return;

        String raw = languageConfig.getString(path);
        if (!shouldSendMessage(raw)) {
            return;
        }

        Component message = LanguageUtils.getMessage(path, resolvers);
        if (playerName != null) {
            message = message.replaceText(
                    TextReplacementConfig.builder()
                            .matchLiteral("%player%")
                            .replacement(playerName)
                            .build()
            );
        }
        target.sendMessage(message);
    }

    public boolean sitDown(Player player, @Nullable Block block, boolean command) {
        if (block == null) return false;
        if (player.getVehicle() != null) return false;
        if (block.getRelative(BlockFace.UP).getType().isCollidable()) return false;
        if (isBlockOccupied(block, player)) return false;

        if (!command && block.getBlockData() instanceof Slab slab && slab.getType() == Slab.Type.DOUBLE) {
            return false;
        }

        double armorStandHeight = computeArmorStandOffset(block.getType(), block.getBlockData(), command);
        Location sitLocation = block.getLocation().add(0.5, armorStandHeight, 0.5);
        float playerYaw = player.getLocation().getYaw();
        sitLocation.setYaw(playerYaw);

        ArmorStand armorStand = block.getWorld().spawn(sitLocation, ArmorStand.class, stand -> {
            stand.setCanMove(false);
            stand.setGravity(false);
            stand.setInvisible(true);
            stand.setInvulnerable(true);
            stand.setSmall(true);
            stand.setRotation(playerYaw, 0);
            stand.getPersistentDataContainer().set(sitKey, PersistentDataType.BOOLEAN, true);
        });
        return armorStand.addPassenger(player);
    }

    public void sitOnPlayer(Player sittingPlayer, Player targetPlayer) {
        if (sittingPlayer.getVehicle() != null) {
            return;
        }
        if (!targetPlayer.getPassengers().isEmpty()) {
            return;
        }
        if (isCrawling(targetPlayer)) {
            return;
        }

        long currentTime = System.currentTimeMillis();
        Long lastSitTime = sitCooldowns.get(sittingPlayer.getUniqueId());
        if (lastSitTime != null && (currentTime - lastSitTime) < 3000) {
            sendMessage(sittingPlayer, "commands.sit.player.cooldown");
            return;
        }

        VaxConfiguration configuration = BaseAPI.get().getConfiguration();
        double sitHeight = configuration.getDouble("players.sit-height", 1.5);

        sitCooldowns.put(sittingPlayer.getUniqueId(), currentTime);
        removeSitStand(sittingPlayer);

        ArmorStand armorStand = targetPlayer.getWorld().spawn(
                targetPlayer.getLocation().add(0, sitHeight, 0),
                ArmorStand.class,
                stand -> {
                    stand.setCanMove(false);
                    stand.setInvisible(true);
                    stand.setInvulnerable(true);
                    stand.setSmall(true);
                    stand.setGravity(false);
                    stand.getPersistentDataContainer().set(sitKey, PersistentDataType.BOOLEAN, true);
                    stand.getPersistentDataContainer().set(playerSitKey, PersistentDataType.STRING, targetPlayer.getUniqueId().toString());
                }
        );

        targetPlayer.addPassenger(armorStand);
        armorStand.addPassenger(sittingPlayer);
        playerSitStands.put(sittingPlayer.getUniqueId(), armorStand);

        sendMessage(sittingPlayer, "commands.sit.player.success", targetPlayer.getName());
    }

    public void removeSitStand(Player player) {
        ArmorStand stand = playerSitStands.remove(player.getUniqueId());
        if (stand != null) {
            stand.remove();
        }
    }

    public void kickPassenger(Player targetPlayer) {
        for (Entity passenger : targetPlayer.getPassengers()) {
            if (passenger instanceof ArmorStand armorStand) {
                for (Entity sittingEntity : armorStand.getPassengers()) {
                    if (sittingEntity instanceof Player sittingPlayer) {
                        armorStand.removePassenger(sittingPlayer);
                        playerSitStands.remove(sittingPlayer.getUniqueId());
                    }
                }
                targetPlayer.removePassenger(armorStand);
                armorStand.remove();
            }
        }
    }

    private boolean isBlockOccupied(Block block, Player currentPlayer) {
        Location blockCenter = block.getLocation().add(0.5, 0, 0.5);

        for (ArmorStand armorStand : block.getWorld().getEntitiesByClass(ArmorStand.class)) {
            if (armorStand.getPersistentDataContainer().has(sitKey, PersistentDataType.BOOLEAN)) {
                Location standLocation = armorStand.getLocation();

                if (Math.abs(standLocation.getX() - blockCenter.getX()) < 0.6 &&
                        Math.abs(standLocation.getZ() - blockCenter.getZ()) < 0.6 &&
                        Math.abs(standLocation.getY() - block.getY()) < 2.0) {

                    if (armorStand.getPassengers().contains(currentPlayer)) {
                        return false;
                    }

                    sendMessage(currentPlayer, "commands.sit.occupied");
                    currentPlayer.playSound(currentPlayer.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
                    return true;
                }
            }
        }
        return false;
    }

    public static double computeArmorStandOffset(@Nullable Material blockType, @Nullable BlockData blockData, boolean command) {
        if (command) {
            return 0.2;
        }
        return getHeight(blockType, blockData) - 0.5;
    }

    private static double getHeight(@Nullable Material blockType, @Nullable BlockData blockData) {
        if (blockType == null) return 0.3;

        if (blockType.name().contains("CARPET")) {
            // Carpet top surface is 1/16 (0.0625) above block Y; offset -0.72 places the player flush on the carpet.
            return -0.22;
        }

        if (blockData instanceof Stairs stairs) {
            if (stairs.getHalf() == Stairs.Half.TOP) {
                return 0.5;
            }
            return stairs.getShape() == Stairs.Shape.STRAIGHT ? 0.25 : 0.2;
        }

        if (blockData instanceof Slab slab) {
            if (slab.getType() == Slab.Type.BOTTOM) {
                return 0.3;
            } else if (slab.getType() == Slab.Type.TOP) {
                return 0.8;
            }
        }

        return 0.3;
    }

    public void startCrawling(Player player) {
        if (isCrawling(player)) {
            return;
        }

        player.getPersistentDataContainer().set(crawlKey, PersistentDataType.BOOLEAN, true);
        sendMessage(player, "commands.crawl.started");

        updateCrawlingBarrier(player);
    }

    public void updateCrawlingBarrier(Player player) {
        Location oldBarrierLocation = crawlingBarriers.get(player.getUniqueId());
        if (oldBarrierLocation != null) {
            Block oldBlock = oldBarrierLocation.getBlock();
            if (oldBlock.getType() == Material.BARRIER) {
                oldBlock.setType(Material.AIR);
            }
        }

        Location headLocation = player.getLocation().add(0, 1, 0);
        Block headBlock = headLocation.getBlock();

        if (headBlock.getType() == Material.AIR) {
            headBlock.setType(Material.BARRIER);
            crawlingBarriers.put(player.getUniqueId(), headLocation);
        } else {
            crawlingBarriers.remove(player.getUniqueId());
        }
    }

    public void stopCrawling(Player player) {
        if (!isCrawling(player)) {
            return;
        }
        player.getPersistentDataContainer().remove(crawlKey);
        sendMessage(player, "commands.crawl.stopped");

        Location barrierLocation = crawlingBarriers.remove(player.getUniqueId());
        if (barrierLocation != null) {
            Block barrierBlock = barrierLocation.getBlock();
            if (barrierBlock.getType() == Material.BARRIER) {
                barrierBlock.setType(Material.AIR);
            }
        }
    }

    public boolean isCrawling(Player player) {
        return crawlingBarriers.containsKey(player.getUniqueId());
    }

    private void cleanupExpiredCooldowns() {
        long currentTime = System.currentTimeMillis();
        sitCooldowns.entrySet().removeIf(entry -> (currentTime - entry.getValue()) >= 3000);
    }

    private void initializeConfigWithDefaults() {
        saveDefaultConfig();

        try (InputStream stream = getResource("config.yml")) {
            if (stream == null) return;
            YamlConfiguration defaultConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8)
            );
            YamlConfiguration currentConfig = (YamlConfiguration) getConfig();

            boolean hasNewOptions = false;
            for (String key : defaultConfig.getKeys(true)) {
                if (!currentConfig.contains(key)) {
                    currentConfig.set(key, defaultConfig.get(key));
                    hasNewOptions = true;
                    getLogger().info("Added new configuration option: " + key + " = " + defaultConfig.get(key));
                }
            }

            if (hasNewOptions) {
                currentConfig.save(new File(getDataFolder(), "config.yml"));
                getLogger().info("Configuration updated with new options!");
            }
        } catch (IOException e) {
            getLogger().warning("Could not save updated configuration: " + e.getMessage());
        }
    }

    private void updateLanguageFiles() {
        String[] languages = {"en", "de", "es", "fr", "it", "pt", "ru", "zh", "ja", "ko"};
        boolean anyUpdated = false;

        for (String lang : languages) {
            String fileName = "lang/" + lang + ".yml";
            try (InputStream defaultLangStream = getResource(fileName)) {
                if (defaultLangStream == null) continue;

                File langFile = new File(getDataFolder(), fileName);
                if (!langFile.exists()) {
                    File parent = langFile.getParentFile();
                    if (parent != null) parent.mkdirs();
                    try (FileOutputStream out = new FileOutputStream(langFile)) {
                        defaultLangStream.transferTo(out);
                        getLogger().info("Created new language file: " + fileName);
                        anyUpdated = true;
                    }
                } else {
                    YamlConfiguration defaultLang = YamlConfiguration.loadConfiguration(
                            new InputStreamReader(defaultLangStream, StandardCharsets.UTF_8)
                    );
                    YamlConfiguration currentLang = YamlConfiguration.loadConfiguration(langFile);

                    boolean hasNewKeys = false;
                    for (String key : defaultLang.getKeys(true)) {
                        if (!currentLang.contains(key)) {
                            currentLang.set(key, defaultLang.get(key));
                            hasNewKeys = true;
                            getLogger().info("Added new language key to " + fileName + ": " + key);
                        }
                    }

                    if (hasNewKeys) {
                        currentLang.save(langFile);
                        getLogger().info("Updated language file: " + fileName);
                        anyUpdated = true;
                    }
                }
            } catch (IOException e) {
                getLogger().warning("Could not update language file " + fileName + ": " + e.getMessage());
            }
        }

        if (anyUpdated) {
            try {
                BaseAPI.get().getCurrentLanguageConfiguration().reload();
                getLogger().info("Language configuration reloaded after updates");
            } catch (Exception e) {
                getLogger().warning("Could not reload language configuration: " + e.getMessage());
            }
        }
    }
}
