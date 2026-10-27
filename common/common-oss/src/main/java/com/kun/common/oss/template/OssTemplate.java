package com.kun.common.oss.template;


import com.aliyun.oss.OSS;
import com.aliyun.oss.model.OSSObject;
import com.kun.common.oss.config.OssProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.nio.charset.StandardCharsets;


@Slf4j
@RequiredArgsConstructor
public class OssTemplate {

    private final OSS ossClient;
    private final OssProperties properties;
    public static final String UPLOAD_CHAPTER_DRAFT = "books/%d/chapters/draft/%04d.txt";
    public static final String UPLOAD_CHAPTER_PUBLISH = "books/%d/chapters/publish/%04d.txt";
    public static final String UPLOAD_CHAPTER_UPDATE = "books/%d/chapters/update/%04d.txt";


    /**
     * 通用流上传 (适用于封面、头像)
     */
    public String uploadFile(String objectName, InputStream inputStream) {
        try {
            ossClient.putObject(properties.getBucketName(), objectName, inputStream);
            // 返回访问路径 (如果配了 domain 则优先使用 domain，否则走默认拼接)
            return properties.getDomain() != null
                    ? properties.getDomain() + "/" + objectName
                    : "https://" + properties.getBucketName() + "." + properties.getEndpoint() + "/" + objectName;
        } catch (Exception e) {
            log.error("上传文件失败: {}", objectName, e);
            throw new RuntimeException("OSS上传文件失败", e);
        }

    }

    /**
     * 【小说专用】将小说正文上传为文本文件保存
     */
    public String uploadChapterContent(String objectName, String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        try (InputStream inputStream = new ByteArrayInputStream(bytes)) {
            ossClient.putObject(properties.getBucketName(), objectName, inputStream);
            // 返回访问路径 (如果配了 domain 则优先使用 domain，否则走默认拼接)
            return objectName;
        } catch (IOException e) {
            log.error("上传小说章节到 OSS 失败: {}", objectName, e);
            throw new RuntimeException("OSS上传小说正文失败", e);
        }
    }

    /**
     * 【小说专用】读取 OSS 中的小说章节正文
     */
    public String readChapterContent(String objectName) {
        try (OSSObject ossObject = ossClient.getObject(properties.getBucketName(), objectName);
             BufferedReader reader = new BufferedReader(new InputStreamReader(ossObject.getObjectContent(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("从 OSS 获取小说正文失败: {}", objectName, e);
            throw new RuntimeException("获取小说正文失败", e);
        }
    }
    /**
     * 【内部文件复制/覆盖】
     * 利用 OSS 内部网络快速完成文件复制，可用于：
     * 1. 首次发布审核通过：draft -> publish
     * 2. 修改审核通过：update -> publish (直接覆盖原 publish)
     */
    public void copyFile(String sourceObjectName, String destinationObjectName) {
        try {
            ossClient.copyObject(
                    properties.getBucketName(),
                    sourceObjectName,
                    properties.getBucketName(),
                    destinationObjectName
            );
            log.info("OSS 文件复制成功: {} -> {}", sourceObjectName, destinationObjectName);
        } catch (Exception e) {
            log.error("OSS 文件复制失败: {} -> {}", sourceObjectName, destinationObjectName, e);
            throw new RuntimeException("OSS 文件流转失败", e);
        }
    }
    /**
     * 【内部文件移动】
     * 复制到新目录后，删除原目录的文件
     */
    public void moveFile(String sourceObjectName, String destinationObjectName) {
        copyFile(sourceObjectName, destinationObjectName);
        deleteFile(sourceObjectName);
        log.info("OSS 文件移动成功并清理源文件: {} -> {}", sourceObjectName, destinationObjectName);
    }
    /**
     * 判断文件是否存在 (用于兜底防呆校验)
     */
    public boolean doesObjectExist(String objectName) {
        return ossClient.doesObjectExist(properties.getBucketName(), objectName);
    }
    /**
     * 删除文件
     */
    public void deleteFile(String objectName) {
        try {
            ossClient.deleteObject(properties.getBucketName(), objectName);

            log.info("OSS 文件删除成功: {}}", objectName);
        } catch (Exception e) {
            log.error("OSS 文件删除失败: {}}", objectName);
            throw new RuntimeException("OSS 文件删除失败", e);
        }
    }
}
