package com.example.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class LocalFileStorageService {

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    public String storeDispatchMedia(Long orderId, MultipartFile file) throws IOException {
        return storeImage(file, Paths.get("dispatch", String.valueOf(orderId)), "dispatch/" + orderId + "/");
    }

    public String storeDetainMedia(Long detainId, MultipartFile file) throws IOException {
        return storeImage(file, Paths.get("detain", String.valueOf(detainId)), "detain/" + detainId + "/");
    }

    private String storeImage(MultipartFile file, Path relativeDir, String relativePrefix) throws IOException {
        if (file.getSize() > 100L * 1024 * 1024) {
            throw new RuntimeException("文件不能超过100MB");
        }
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0) {
            ext = original.substring(dot).toLowerCase();
        }
        byte[] bytes = file.getBytes();
        if (HeicJpegConverter.looksLikeHeic(original, file.getContentType(), bytes)) {
            try {
                bytes = HeicJpegConverter.toJpeg(bytes);
            } catch (Exception e) {
                throw new RuntimeException("HEIC 照片转换失败");
            }
            ext = ".jpg";
        } else {
            ext = safeExtension(ext);
            if (ext.isEmpty()) {
                ext = sniffImageExtension(bytes);
            }
        }
        Path dir = Paths.get(uploadDir).resolve(relativeDir).toAbsolutePath().normalize();
        Files.createDirectories(dir);
        String name = System.currentTimeMillis() + ext;
        Path target = dir.resolve(name).normalize();
        if (!target.startsWith(dir)) {
            throw new RuntimeException("非法路径");
        }
        Files.write(target, bytes);
        return relativePrefix + name;
    }

    public String copyToDetainMedia(Long detainId, String sourceRelativePath) {
        if (detainId == null || sourceRelativePath == null || sourceRelativePath.isBlank()) {
            return null;
        }
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path source = root.resolve(sourceRelativePath).normalize();
        if (!source.startsWith(root) || !Files.isRegularFile(source)) {
            return null;
        }
        String name = source.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String ext = safeExtension(dot >= 0 ? name.substring(dot).toLowerCase() : "");
        try {
            Path dir = root.resolve(Paths.get("detain", String.valueOf(detainId))).normalize();
            if (!dir.startsWith(root)) {
                return null;
            }
            Files.createDirectories(dir);
            Path target;
            String destName;
            do {
                destName = System.currentTimeMillis() + "-"
                        + UUID.randomUUID().toString().replace("-", "").substring(0, 8) + ext;
                target = dir.resolve(destName).normalize();
                if (!target.startsWith(dir)) {
                    return null;
                }
            } while (Files.exists(target));
            Files.copy(source, target);
            return "detain/" + detainId + "/" + destName;
        } catch (IOException e) {
            throw new RuntimeException("文件复制失败", e);
        }
    }

    private static String safeExtension(String ext) {
        if (ext == null || ext.isBlank() || ".".equals(ext)) {
            return "";
        }
        String body = ext.startsWith(".") ? ext.substring(1) : ext;
        if (!body.matches("[a-z0-9]{1,10}")) {
            return "";
        }
        return "." + body;
    }

    private static String sniffImageExtension(byte[] bytes) {
        if (bytes == null || bytes.length < 3) {
            return "";
        }
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8) {
            return ".jpg";
        }
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 'P'
                && bytes[2] == 'N'
                && bytes[3] == 'G') {
            return ".png";
        }
        if (bytes.length >= 6 && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F') {
            return ".gif";
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return ".webp";
        }
        if (bytes[0] == 'B' && bytes[1] == 'M') {
            return ".bmp";
        }
        return "";
    }

    public void deleteDispatchMedia(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path target = root.resolve(relativePath).normalize();
        if (!target.startsWith(root)) {
            throw new RuntimeException("非法路径");
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            throw new RuntimeException("文件删除失败");
        }
    }
}
