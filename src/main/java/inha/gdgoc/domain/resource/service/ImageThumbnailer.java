package inha.gdgoc.domain.resource.service;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import javax.imageio.IIOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/** 목록에 보일 작은 JPEG 를 만든다. 원본은 최대 10MB 라 목록에서 그대로 내려받게 할 수 없다. */
public final class ImageThumbnailer {

    /** 화면에서는 44px 이다. 고해상도 화면까지 보고 잡은 크기다. */
    static final int MAX_SIDE = 160;

    /** 작은 파일이 거대한 그림으로 풀려 서버 메모리를 다 쓰지 못하게 막는다. */
    static final long MAX_PIXELS = 25_000_000;

    /** 자바가 기본으로 읽는 형식만 만든다. */
    private static final Set<String> EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif");

    private ImageThumbnailer() {
    }

    public static boolean supports(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 && EXTENSIONS.contains(fileName.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    /** @return 이미지가 아니거나 깨졌거나 너무 크면 비어 있다 */
    public static Optional<byte[]> create(InputStream content) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(content)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return Optional.empty();
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                return read(reader).map(ImageThumbnailer::shrink).map(ImageThumbnailer::toJpeg);
            } finally {
                reader.dispose();
            }
        } catch (IIOException | IllegalArgumentException | IndexOutOfBoundsException e) {
            // 올린 파일이 깨졌을 때 형식마다 다른 예외가 난다.
            return Optional.empty();
        }
    }

    /** 필요한 만큼만 건너뛰며 읽어, 큰 사진도 메모리에 통째로 펼치지 않는다. */
    private static Optional<BufferedImage> read(ImageReader reader) throws IOException {
        int width = reader.getWidth(0);
        int height = reader.getHeight(0);
        if ((long) width * height > MAX_PIXELS) {
            return Optional.empty();
        }
        // 두 배 크기로 읽은 뒤 부드럽게 줄인다. 바로 건너뛰면 글자와 선이 깨진다.
        int step = Math.max(1, Math.max(width, height) / (MAX_SIDE * 2));
        ImageReadParam param = reader.getDefaultReadParam();
        param.setSourceSubsampling(step, step, 0, 0);
        return Optional.of(reader.read(0, param));
    }

    private static BufferedImage shrink(BufferedImage source) {
        double scale = Math.min(1, (double) MAX_SIDE / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        try {
            graphics.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            // JPEG 에는 투명이 없다. 칠하지 않으면 투명한 곳이 검게 나온다.
            graphics.drawImage(source, 0, 0, width, height, Color.WHITE, null);
        } finally {
            graphics.dispose();
        }
        return target;
    }

    private static byte[] toJpeg(BufferedImage image) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "jpg", output);
            return output.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("메모리에 쓰는 중에는 실패하지 않는다", e);
        }
    }
}
