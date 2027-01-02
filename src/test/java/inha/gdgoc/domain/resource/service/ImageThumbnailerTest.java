package inha.gdgoc.domain.resource.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Optional;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ImageThumbnailerTest {

    @ParameterizedTest
    @CsvSource({
        "png, 2000, 1000, 160, 80",
        "jpg, 900, 3000, 48, 160",
        "gif, 100, 50, 100, 50",
        "png, 5000, 1, 160, 1",
    })
    void 비율을_지켜_줄이고_작은_그림은_키우지_않는다(
        String format, int width, int height, int expectedWidth, int expectedHeight) throws IOException {
        BufferedImage thumbnail = decode(ImageThumbnailer.create(stream(image(format, width, height))));

        assertThat(thumbnail.getWidth()).isEqualTo(expectedWidth);
        assertThat(thumbnail.getHeight()).isEqualTo(expectedHeight);
    }

    @Test
    void 투명한_곳은_흰색으로_칠한다() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB), "png", output);

        BufferedImage thumbnail = decode(ImageThumbnailer.create(stream(output.toByteArray())));

        assertThat(new Color(thumbnail.getRGB(5, 5))).isEqualTo(Color.WHITE);
    }

    @Test
    void 이미지가_아니거나_깨진_파일은_만들지_않는다() throws IOException {
        byte[] png = image("png", 500, 500);

        assertThat(ImageThumbnailer.create(stream(new byte[0]))).isEmpty();
        assertThat(ImageThumbnailer.create(stream("%PDF-1.7".getBytes()))).isEmpty();
        assertThat(ImageThumbnailer.create(stream(Arrays.copyOf(png, 20)))).isEmpty();
        assertThat(ImageThumbnailer.create(stream(Arrays.copyOf(png, png.length / 2)))).isEmpty();
    }

    /** 몇 바이트짜리 파일이 수십억 화소라고 주장할 수 있다. */
    @Test
    void 화소가_너무_많은_그림은_풀지_않는다() throws IOException {
        byte[] png = image("png", 10, 10);
        ByteBuffer.wrap(png).putInt(16, 50_000).putInt(20, 50_000);
        CRC32 crc = new CRC32();
        crc.update(png, 12, 17);
        ByteBuffer.wrap(png).putInt(29, (int) crc.getValue());

        assertThat(ImageThumbnailer.create(stream(png))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"a.PNG, true", "a.jpeg, true", "a.webp, false", "a.pdf, false", "png, false"})
    void 이름으로_만들_수_있는지_가린다(String name, boolean supported) {
        assertThat(ImageThumbnailer.supports(name)).isEqualTo(supported);
    }

    private static byte[] image(String format, int width, int height) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, output);
        return output.toByteArray();
    }

    private static ByteArrayInputStream stream(byte[] bytes) {
        return new ByteArrayInputStream(bytes);
    }

    private static BufferedImage decode(Optional<byte[]> jpeg) throws IOException {
        return ImageIO.read(stream(jpeg.orElseThrow()));
    }
}
