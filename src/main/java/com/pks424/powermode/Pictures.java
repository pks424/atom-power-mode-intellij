package com.pks424.powermode;

import com.intellij.util.SVGLoader;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** 「내 그림」 모양에 쓸 그림 파일 또는 폴더를 읽는다. 디스크를 읽으므로 화면 스레드에서 부르지 않는다 */
final class Pictures {
    private static final int MAX_FILES = 20, MAX_SIDE = 160;                     // 튀는 그림은 작아서 이보다 크면 줄여 둔다
    private static final long MAX_FILE = 1 << 20, MAX_TOTAL = 4L << 20;         // 한 장 1MB, 모두 4MB
    private static final List<String> TYPES = List.of(".png", ".jpg", ".jpeg", ".gif", ".webp", ".svg");

    /** skipped 는 너무 크거나 읽지 못해 건너뛴 그림 수 */
    record Loaded(List<BufferedImage> images, int skipped) {}

    static Loaded load(String location) {
        List<Path> files = new ArrayList<>();
        try {
            Path path = Path.of(location.strip());
            if (location.isBlank()) return new Loaded(List.of(), 0);
            if (Files.isDirectory(path)) {
                try (Stream<Path> list = Files.list(path)) {
                    list.filter(Pictures::isPicture).sorted().forEach(files::add);
                }
            } else {
                files.add(path);
            }
        } catch (IOException | InvalidPathException e) {
            return new Loaded(List.of(), 1);
        }
        List<BufferedImage> images = new ArrayList<>();
        long total = 0;
        for (Path file : files) {
            try {
                long size = Files.size(file);
                if (images.size() >= MAX_FILES || size > MAX_FILE || total + size > MAX_TOTAL || !isPicture(file)) continue;
                BufferedImage image = read(file);
                if (image == null) continue;
                images.add(image);
                total += size;
            } catch (IOException | RuntimeException e) {
                // 깨진 그림은 건너뛴다. 몇 장을 건너뛰었는지는 설정 화면에 나온다
            }
        }
        return new Loaded(images, files.size() - images.size());
    }

    private static boolean isPicture(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return TYPES.stream().anyMatch(name::endsWith);
    }

    private static BufferedImage read(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            boolean svg = file.toString().toLowerCase(Locale.ROOT).endsWith(".svg");
            Image image = svg ? SVGLoader.load(in, 2f) : ImageIO.read(in);
            if (image == null) return null;   // ImageIO 가 모르는 형식
            int w = image.getWidth(null), h = image.getHeight(null);
            double k = Math.min(1, (double) MAX_SIDE / Math.max(w, h));
            BufferedImage small = new BufferedImage((int) Math.max(1, w * k), (int) Math.max(1, h * k), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = small.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(image, 0, 0, small.getWidth(), small.getHeight(), null);
            g.dispose();
            return small;
        }
    }

    private Pictures() {}
}
