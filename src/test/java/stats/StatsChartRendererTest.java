package stats;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatsChartRendererTest {

    private final StatsChartRenderer renderer = new StatsChartRenderer();

    @Test
    void rendersPngForStats() throws IOException {
        Map<String, StatLine> stats = new LinkedHashMap<>();
        stats.put("blackjack", new StatLine(7, 4, 1));
        stats.put("ride the bus", new StatLine(2, 5, 0));

        byte[] png = renderer.render(stats);

        assertPng(png);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        assertEquals(StatsChartRenderer.WIDTH, image.getWidth());
        assertEquals(StatsChartRenderer.HEIGHT, image.getHeight());
    }

    @Test
    void rendersPlaceholderForEmptyStats() throws IOException {
        assertPng(renderer.render(Map.of()));
        assertPng(renderer.render(null));

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(renderer.render(Map.of())));
        assertNotNull(image);
    }

    @Test
    void handlesZeroLines() throws IOException {
        Map<String, StatLine> stats = new LinkedHashMap<>();
        stats.put("blackjack", new StatLine(0, 0, 0));

        assertPng(renderer.render(stats));
    }

    @Test
    void handlesManyGames() {
        Map<String, StatLine> stats = new LinkedHashMap<>();
        for (int i = 0; i < 12; i++) {
            stats.put("игра с длинным названием " + i, new StatLine(i, i * 2, i * 3));
        }
        assertPng(renderer.render(stats));
    }

    private static void assertPng(byte[] bytes) {
        assertNotNull(bytes);
        assertTrue(bytes.length > 100, "PNG слишком короткий: " + bytes.length);
        assertEquals((byte) 0x89, bytes[0]);
        assertEquals('P', bytes[1]);
        assertEquals('N', bytes[2]);
        assertEquals('G', bytes[3]);
    }

    @Test
    void negativeValuesDoNotCrash() {
        Map<String, StatLine> stats = new LinkedHashMap<>();
        stats.put("blackjack", new StatLine(-1, 0, 2));
        // Контракт не обещает обработку отрицательных значений, но падать нельзя.
        assertPng(renderer.render(stats));
    }
}
