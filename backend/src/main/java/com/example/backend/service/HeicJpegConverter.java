package com.example.backend.service;

import openize.heic.decoder.HeicImage;
import openize.heic.decoder.PixelFormat;
import openize.io.IOFileStream;
import openize.io.IOMode;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

final class HeicJpegConverter {

    private static final Set<String> HEIC_BRANDS = Set.of(
            "heic", "heix", "heif", "hevc", "hevx", "heim", "heis", "mif1", "msf1"
    );

    private HeicJpegConverter() {
    }

    static boolean looksLikeHeic(String filename, String contentType, byte[] bytes) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (name.endsWith(".heic") || name.endsWith(".heif")) {
            return true;
        }
        String type = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (type.contains("heic") || type.contains("heif")) {
            return true;
        }
        return hasHeicBrand(bytes);
    }

    static boolean hasHeicBrand(byte[] bytes) {
        if (bytes == null || bytes.length < 12) {
            return false;
        }
        String box = new String(bytes, 4, 4, StandardCharsets.US_ASCII);
        if (!"ftyp".equals(box)) {
            return false;
        }
        String brand = new String(bytes, 8, 4, StandardCharsets.US_ASCII).toLowerCase(Locale.ROOT);
        return HEIC_BRANDS.contains(brand);
    }

    static byte[] toJpeg(byte[] heicBytes) throws IOException {
        Path temp = Files.createTempFile("upload-", ".heic");
        try {
            Files.write(temp, heicBytes);
            IOFileStream stream = new IOFileStream(temp, IOMode.READ);
            try {
                HeicImage image = HeicImage.load(stream);
                int width = (int) image.getWidth();
                int height = (int) image.getHeight();
                if (width <= 0 || height <= 0) {
                    throw new IOException("HEIC 尺寸无效");
                }
                BufferedImage buffered = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                int[] pixels = image.getInt32Array(PixelFormat.Argb32);
                buffered.setRGB(0, 0, width, height, pixels, 0, width);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                if (!ImageIO.write(buffered, "jpg", out)) {
                    throw new IOException("JPEG 编码失败");
                }
                return out.toByteArray();
            } finally {
                stream.close();
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
