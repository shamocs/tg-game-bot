package stats;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

/**
 * Рисует PNG-график статистики. Не знает про Telegram и БД.
 */
public final class StatsChartRenderer {

    public static final int WIDTH = 800;
    public static final int HEIGHT = 480;

    private static final Color BACKGROUND = new Color(0xF7F7FA);
    private static final Color TEXT = new Color(0x263238);
    private static final Color MUTED = new Color(0x78909C);
    private static final Color GRID = new Color(0xE0E0E0);
    private static final Color WINS = new Color(0x2E7D32);
    private static final Color LOSSES = new Color(0xC62828);
    private static final Color DRAWS = new Color(0x607D8B);

    private static final int PAD_LEFT = 80;
    private static final int PAD_RIGHT = 40;
    private static final int PAD_TOP = 96;
    private static final int PAD_BOTTOM = 96;

    /** stats: игра -> (победы, поражения, ничьи). */
    public byte[] render(Map<String, StatLine> stats) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            setup(g);
            g.setColor(BACKGROUND);
            g.fillRect(0, 0, WIDTH, HEIGHT);

            if (stats == null || stats.isEmpty()) {
                drawEmpty(g);
            } else {
                drawChart(g, stats);
            }
        } finally {
            g.dispose();
        }
        return toPng(image);
    }

    private static void setup(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    private void drawChart(Graphics2D g, Map<String, StatLine> stats) {
        g.setColor(TEXT);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
        g.drawString("Статистика игр", 40, 52);

        drawLegend(g);

        int plotWidth = WIDTH - PAD_LEFT - PAD_RIGHT;
        int plotHeight = HEIGHT - PAD_TOP - PAD_BOTTOM;
        int baseline = PAD_TOP + plotHeight;

        int max = 1;
        for (StatLine line : stats.values()) {
            if (line == null) {
                continue;
            }
            max = Math.max(max, Math.max(line.wins(), Math.max(line.losses(), line.draws())));
        }
        max = niceMax(max);

        drawGrid(g, max, baseline, plotHeight);

        int groups = stats.size();
        int groupWidth = plotWidth / groups;

        int i = 0;
        for (Map.Entry<String, StatLine> entry : stats.entrySet()) {
            StatLine line = entry.getValue() == null ? new StatLine(0, 0, 0) : entry.getValue();
            int groupLeft = PAD_LEFT + i * groupWidth;

            int barWidth = Math.max(12, Math.min(40, groupWidth / 5));
            int gap = Math.max(4, barWidth / 4);
            int totalWidth = barWidth * 3 + gap * 2;
            int startX = groupLeft + (groupWidth - totalWidth) / 2;

            int areaTop = baseline - plotHeight;
            drawBar(g, startX, baseline, plotHeight, barWidth, line.wins(), max, WINS, areaTop);
            drawBar(g, startX + barWidth + gap, baseline, plotHeight, barWidth, line.losses(), max, LOSSES, areaTop);
            drawBar(g, startX + (barWidth + gap) * 2, baseline, plotHeight, barWidth, line.draws(), max, DRAWS, areaTop);

            g.setColor(TEXT);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
            String label = fit(g, entry.getKey(), groupWidth - 10);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(label, groupLeft + (groupWidth - fm.stringWidth(label)) / 2, baseline + 28);

            i++;
        }
    }

    private void drawGrid(Graphics2D g, int max, int baseline, int plotHeight) {
        int steps = 4;
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        FontMetrics fm = g.getFontMetrics();

        for (int step = 0; step <= steps; step++) {
            int value = max * step / steps;
            int y = baseline - plotHeight * step / steps;

            g.setColor(GRID);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(PAD_LEFT, y, WIDTH - PAD_RIGHT, y);

            String text = String.valueOf(value);
            g.setColor(MUTED);
            g.drawString(text, PAD_LEFT - fm.stringWidth(text) - 12,
                    y + fm.getAscent() / 3);
        }
    }

    private void drawBar(Graphics2D g, int x, int baseline, int plotHeight,
                         int barWidth, int value, int max, Color color, int areaTop) {
        if (value <= 0) {
            return;
        }
        int height = Math.max(3, (int) Math.round((double) value / max * plotHeight));
        int y = baseline - height;

        g.setColor(color);
        g.fillRoundRect(x, y, barWidth, height, 8, 8);

        g.setColor(TEXT);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        String text = String.valueOf(value);
        FontMetrics fm = g.getFontMetrics();
        int textY = Math.max(areaTop + fm.getAscent(), y - 6);
        g.drawString(text, x + (barWidth - fm.stringWidth(text)) / 2, textY);
    }

    private void drawLegend(Graphics2D g) {
        String[] labels = {"Победы", "Поражения", "Ничьи"};
        Color[] colors = {WINS, LOSSES, DRAWS};

        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        FontMetrics fm = g.getFontMetrics();

        int x = WIDTH - PAD_RIGHT;
        for (int i = labels.length - 1; i >= 0; i--) {
            x -= fm.stringWidth(labels[i]);
            g.setColor(TEXT);
            g.drawString(labels[i], x, 50);

            x -= 26;
            g.setColor(colors[i]);
            g.fillRoundRect(x, 34, 16, 16, 4, 4);

            x -= 20;
        }
    }

    private static void drawEmpty(Graphics2D g) {
        g.setColor(TEXT);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 32));
        String title = "Нет данных";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(title, (WIDTH - fm.stringWidth(title)) / 2, HEIGHT / 2 - 10);

        g.setColor(MUTED);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        String hint = "Сыграй первую партию через /play";
        fm = g.getFontMetrics();
        g.drawString(hint, (WIDTH - fm.stringWidth(hint)) / 2, HEIGHT / 2 + 28);
    }

    /** Округляет верхнюю границу оси вверх до удобного числа. */
    private static int niceMax(int max) {
        int[] steps = {1, 2, 5, 10};
        int magnitude = 1;
        while (magnitude * 10 <= max) {
            magnitude *= 10;
        }
        for (int step : steps) {
            int candidate = step * magnitude;
            if (candidate >= max) {
                return candidate;
            }
        }
        return magnitude * 10;
    }

    private static String fit(Graphics2D g, String text, int maxWidth) {
        FontMetrics fm = g.getFontMetrics();
        if (text == null) {
            return "";
        }
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        String cut = text;
        while (cut.length() > 1 && fm.stringWidth(cut + "…") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "…";
    }

    private static byte[] toPng(BufferedImage image) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, "png", out)) {
                throw new IllegalStateException("PNG writer недоступен");
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось записать PNG", e);
        }
    }
}
