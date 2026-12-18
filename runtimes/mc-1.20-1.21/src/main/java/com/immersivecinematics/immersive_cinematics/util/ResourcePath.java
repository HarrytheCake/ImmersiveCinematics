package com.immersivecinematics.immersive_cinematics.util;

import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * 资源路径工具 — 客户端按需读取播放所需资源（音频/图片）。
 * 资源统一放在游戏根目录 {@code <游戏目录>/immersive_cinematics/resource/}，
 * 单机/联机/编辑器共用同一份，不走服务器流量、不做文件同步；
 * 资源缺失时由各加载点记录日志，不阻塞脚本播放。
 *
 * <p>路径安全：脚本字段（{@code sound} / {@code path} / {@code lut} 等）可能来自
 * 服务端下发或外部导入，只允许资源根下的相对路径——绝对路径 / 盘符 / UNC /
 * {@code ..} 逃逸一律拒绝（与编辑器侧 {@code ResourceFileService.resolveSafe}
 * 同一口径），避免脚本让客户端打开资源目录之外的任意文件。</p>
 */
public final class ResourcePath {

    private static final Logger LOGGER = LoggerFactory.getLogger("ImmersiveCinematics/ResourcePath");
    private static final String RESOURCE_DIR = "resource";

    private ResourcePath() {}

    /** 资源根目录：{@code <gameDir>/immersive_cinematics/resource/} */
    public static Path getBasePath() {
        return Minecraft.getInstance().gameDirectory.toPath()
                .resolve("immersive_cinematics")
                .resolve(RESOURCE_DIR);
    }

    /**
     * 解析到资源根目录下的完整路径（不校验存在性）。
     *
     * <p>只接受资源根内的相对路径：分隔符统一为 {@code /}（Windows 风格的
     * {@code \} 同样按分隔符处理，防止在 Windows 上用反斜杠穿越），
     * 归一化后必须仍落在资源根内且不是资源根本身。</p>
     *
     * @throws IllegalArgumentException 路径为空、为绝对路径 / 盘符 / UNC，
     *                                  或归一化后逃出资源根
     */
    public static Path resolve(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("resource path is empty");
        }
        String rel = fileName.replace('\\', '/');
        if (rel.startsWith("/") || hasDrivePrefix(rel)) {
            throw new IllegalArgumentException("invalid resource path: " + fileName);
        }
        Path base = getBasePath().toAbsolutePath().normalize();
        Path target;
        try {
            target = base.resolve(rel).normalize();
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("invalid resource path: " + fileName, e);
        }
        if (target.equals(base) || !target.startsWith(base)) {
            throw new IllegalArgumentException("invalid resource path: " + fileName);
        }
        return target;
    }

    /** 盘符前缀（{@code C:} / {@code C:/} / {@code C:相对}）在 Windows 上都会脱离资源根。 */
    private static boolean hasDrivePrefix(String rel) {
        return rel.length() >= 2 && rel.charAt(1) == ':'
                && ((rel.charAt(0) >= 'A' && rel.charAt(0) <= 'Z')
                    || (rel.charAt(0) >= 'a' && rel.charAt(0) <= 'z'));
    }

    /** 资源是否存在；非法路径（越界 / 绝对）按不存在处理，不抛错。 */
    public static boolean exists(String fileName) {
        try {
            return Files.exists(resolve(fileName));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** 确保资源目录存在，缺失则创建；失败只记日志。 */
    public static void ensureDir() {
        try {
            Files.createDirectories(getBasePath());
        } catch (Exception e) {
            LOGGER.error("Failed to create resource directory: {}", getBasePath(), e);
        }
    }
}
