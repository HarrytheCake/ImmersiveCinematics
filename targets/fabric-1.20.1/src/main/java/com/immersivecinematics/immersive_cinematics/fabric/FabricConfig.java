package com.immersivecinematics.immersive_cinematics.fabric;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.immersivecinematics.immersive_cinematics.Config;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Fabric 平台配置实现。
 *
 * 配置以 JSON 存储于 {@code config/immersive_cinematics.json}，文件不存在时按默认值创建。
 */
public class FabricConfig implements Config.ConfigProvider {

    public static final FabricConfig INSTANCE = new FabricConfig();

    /** 日志通道名固定为 {@code ImmersiveCinematics/Config}。 */
    private static final Logger LOGGER = LoggerFactory.getLogger("ImmersiveCinematics/Config");

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("immersive_cinematics.json");

    private JsonObject root;

    private FabricConfig() {
        // 由 INSTANCE 静态初始化
    }

    @Override
    public Config.ConfigValues load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                root = GSON.fromJson(reader, JsonObject.class);
            } catch (Exception e) {
                // 配置读取/解析失败（含 JSON 语法错误）→ 回退默认配置；带路径便于定位
                LOGGER.warn("配置读取失败，将使用默认配置: {}", CONFIG_PATH, e);
                root = null;
            }
        }

        if (root == null) {
            root = new JsonObject();
            saveDefaults();
        }

        // 范围与 ForgeConfig 的 defineInRange 一一对应：两平台同一口径，
        // 手改 JSON 不能把值带到文档范围之外（尤其 ruleCommandPermissionLevel 的 0~4 上限）
        return new Config.ConfigValues(
                getInt("skipHoldThresholdMs", 3000, 500, 10000),
                getBoolean("showSkipHud", true),
                getInt("skipVoteRatio", 100, 10, 100),
                getInt("skipHudX", 95, 0, 100),
                getInt("skipHudY", 90, 0, 100),
                getInt("voteHudX", 50, 0, 100),
                getInt("voteHudY", 90, 0, 100),
                getBoolean("debugLogging", false),
                getInt("triggerPollIntervalLocation", 20, 1, 600),
                getInt("triggerPollIntervalBiome", 40, 1, 600),
                getInt("triggerPollIntervalInventory", 20, 1, 600),
                getInt("triggerPollIntervalStructure", 20, 1, 600),
                getInt("triggerPollIntervalGamestage", 20, 1, 600),
                getInt("cameraCenterReportInterval", 5, 1, 600),
                getInt("ruleCommandPermissionLevel", 2, 0, 4),
                getBoolean("editorEnabled", true)
        );
    }

    @Override
    public void setInt(String key, int value) {
        root.add(key, new JsonPrimitive(value));
        save();
    }

    @Override
    public void setBoolean(String key, boolean value) {
        root.add(key, new JsonPrimitive(value));
        save();
    }

    private int getInt(String key, int defaultValue, int min, int max) {
        JsonElement element = root.get(key);
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            int value;
            try {
                // 精确解析：小数（3000.5）或溢出（99999999999）不能被 getAsInt 静默截断/回绕
                value = element.getAsBigDecimal().intValueExact();
            } catch (ArithmeticException | NumberFormatException e) {
                LOGGER.warn("配置项不是合法整数，使用默认值 {}: key={} value={} ({})",
                        defaultValue, key, element, CONFIG_PATH);
                return defaultValue;
            }
            int clamped = Math.max(min, Math.min(max, value));
            if (clamped != value) {
                LOGGER.warn("配置项超出范围 {}~{}，已钳制为 {}: key={} value={} ({})",
                        min, max, clamped, key, value, CONFIG_PATH);
            }
            return clamped;
        }
        if (element != null) {
            LOGGER.warn("配置项类型不符，使用默认值 {}: key={} ({})", defaultValue, key, CONFIG_PATH);
        }
        return defaultValue;
    }

    private boolean getBoolean(String key, boolean defaultValue) {
        JsonElement element = root.get(key);
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()) {
            return element.getAsBoolean();
        }
        if (element != null) {
            LOGGER.warn("配置项类型不符，使用默认值 {}: key={} ({})", defaultValue, key, CONFIG_PATH);
        }
        return defaultValue;
    }

    private void saveDefaults() {
        root.addProperty("skipHoldThresholdMs", 3000);
        root.addProperty("showSkipHud", true);
        root.addProperty("skipVoteRatio", 100);
        root.addProperty("skipHudX", 95);
        root.addProperty("skipHudY", 90);
        root.addProperty("voteHudX", 50);
        root.addProperty("voteHudY", 90);
        root.addProperty("debugLogging", false);
        root.addProperty("triggerPollIntervalLocation", 20);
        root.addProperty("triggerPollIntervalBiome", 40);
        root.addProperty("triggerPollIntervalInventory", 20);
        root.addProperty("triggerPollIntervalStructure", 20);
        root.addProperty("triggerPollIntervalGamestage", 20);
        root.addProperty("cameraCenterReportInterval", 5);
        root.addProperty("ruleCommandPermissionLevel", 2);
        root.addProperty("editorEnabled", true);
        save();
    }

    private void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(root));
        } catch (IOException e) {
            // 配置写入失败 → 改动本次不生效，作者该知道（WARN 可见）
            LOGGER.warn("配置写入失败: {} ({})", e.getMessage(), CONFIG_PATH);
        }
    }
}
