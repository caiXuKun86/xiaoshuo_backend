package com.kun.common.oss.util;

import java.util.regex.Pattern;

public class ChapterPathUtils {

    public static final String STAGE_DRAFT = "draft";
    public static final String STAGE_PUBLISH = "publish";
    public static final String STAGE_UPDATE = "update";

    /**
     * 生成数据库中保存的 baseOssPath
     * 规范格式例如：books/1001/chapters/0001.txt
     */
    public static String buildBasePath(Long bookId, Integer chapterNum) {
        return String.format("books/%d/chapters/%04d.txt", bookId, chapterNum);
    }

    /**
     * 核心方法：将 baseOssPath 转换为指定阶段（draft/publish/update）的具体 OSS ObjectName
     * 示例:
     * base: books/1001/chapters/0001.txt, stage: "draft"
     * 结果: books/1001/chapters/draft/0001.txt
     */
    public static String toStagePath(String baseOssPath, String stage) {
        if (baseOssPath == null || baseOssPath.trim().isEmpty()) {
            throw new IllegalArgumentException("baseOssPath 不能为空");
        }
        // 如果 base 路径中包含 /chapters/，直接在其后插入 /{stage}/
        String targetMarker = "/chapters/";
        if (baseOssPath.contains(targetMarker)) {
            return baseOssPath.replace(targetMarker, targetMarker + stage + "/");
        }
        // 兜底方案（如果没有规范 /chapters/ 前缀）：在最后一个文件名之前拼接 stage 目录
        int lastSlash = baseOssPath.lastIndexOf('/');
        if (lastSlash != -1) {
            return baseOssPath.substring(0, lastSlash + 1) + stage + "/" + baseOssPath.substring(lastSlash + 1);
        }
        return stage + "/" + baseOssPath;
    }

    /**
     * 快捷方法：获取草稿路径 (/draft/)
     */
    public static String toDraftPath(String baseOssPath) {
        return toStagePath(baseOssPath, STAGE_DRAFT);
    }

    /**
     * 快捷方法：获取正式发布路径 (/publish/)
     */
    public static String toPublishPath(String baseOssPath) {
        return toStagePath(baseOssPath, STAGE_PUBLISH);
    }

    /**
     * 快捷方法：获取更新待审核路径 (/update/)
     */
    public static String toUpdatePath(String baseOssPath) {
        return toStagePath(baseOssPath, STAGE_UPDATE);
    }



    // 正则匹配并替换 /chapters/(draft|publish|update)/ 中的阶段目录
    private static final Pattern STAGE_PATTERN = Pattern.compile("/chapters/(draft|publish|update)/");

    public static String toBasePath(String ossPath) {
        if (ossPath == null || ossPath.trim().isEmpty()) {
            return ossPath;
        }
        // 优先使用正则精准剥离 /chapters/ 后的阶段目录
        if (STAGE_PATTERN.matcher(ossPath).find()) {
            return STAGE_PATTERN.matcher(ossPath).replaceFirst("/chapters/");
        }
        // 兜底直接简单字符串替换
        return ossPath.replace("/draft/", "/")
                .replace("/publish/", "/")
                .replace("/update/", "/");
    }
}