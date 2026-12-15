package stats;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Map;

public final class StatsChartRenderer {

    public static final int WIDTH = 800;
    public static final int HEIGHT = 480;

    private static final Color BACKGROUND = new Color(0xF7F7FA);
    private static final Color TEXT = new Color(0x263238);
    private static final Color GRID = new Color(0xE0E0E0);
    private static final Color WINS = new Color(0x2E7D32);
    private static final Color LOSSES = new Color(0xC62828);
    private static final Color DRAWS = new Color(0x607D8B);

    public byte[] render(Map<String, StatLine> stats) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(BACKGROUND);
        g.fillRect(0, 0, WIDTH, HEIGHT);

        if (stats == null || stats.isEmpty()) {
            drawEmpty(g);
        } else {
            drawChart(g, stats);
        }

        g.dispose();
        return toPng(image);
    }

    private void drawEmpty(Graphics2D g) {
        g.setColor(TEXT);
        g.setFont(new Font("SansSerif", Font.BOLD, 32));
        String title = "Нет данных";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(title, (WIDTH - fm.stringWidth(title)) / 2, 230);

        g.setFont(new Font("SansSerif", Font.PLAIN, 16));
        String hint = "Сыграй первую партию через /play";
        fm = g.getFontMetrics();
        g.drawString(hint, (WIDTH - fm.stringWidth(hint)) / 2, 270);
    }

    private void drawChart(Graphics2D g, Map<String, StatLine> stats) {
        g.setColor(TEXT);
        g.setFont(new Font("SansSerif", Font.BOLD, 28));
        g.drawString("Статистика игр", 40, 52);

        drawLegend(g);

        int left = 80;
        int right = WIDTH - 40;
        int top = 96;
        int bottom = HEIGHT - 96;
        int plotHeight = bottom - top;
        int plotWidth = right - left;

        int max = 1;
        for (StatLine line : stats.values()) {
            if (line == null) {
                continue;
            }
            if (line.wins() > max) {
                max = line.wins();
            }
            if (line.losses() > max) {
                max = line.losses();
            }
            if (line.draws() > max) {
                max = line.draws();
            }
        }

        g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        for (int i = 0; i <= 4; i++) {
            int y = bottom - plotHeight * i / 4;
            g.setColor(GRID);
            g.drawLine(left, y, right, y);
            g.setColor(TEXT);
            g.drawString(String.valueOf(max * i / 4), left - 25, y + 4);
        }

        int groupWidth = plotWidth / stats.size();
        int index = 0;
        for (Map.Entry<String, StatLine> entry : stats.entrySet()) {
            StatLine line = entry.getValue();
            if (line == null) {
                line = new StatLine(0, 0, 0);
            }

            int barWidth = 30;
            int gap = 10;
            int groupLeft = left + index * groupWidth;
            int startX = groupLeft + (groupWidth - barWidth * 3 - gap * 2) / 2;

            drawBar(g, startX, bottom, plotHeight, barWidth, line.wins(), max, WINS);
            drawBar(g, startX + barWidth + gap, bottom, plotHeight, barWidth, line.losses(), max, LOSSES);
            drawBar(g, startX + (barWidth + gap) * 2, bottom, plotHeight, barWidth, line.draws(), max, DRAWS);

            g.setColor(TEXT);
            g.setFont(new Font("SansSerif", Font.PLAIN, 14));
            String label = entry.getKey();
            if (label.length() > 14) {
                label = label.substring(0, 14) + "...";
            }
            FontMetrics fm = g.getFontMetrics();
            g.drawString(label, groupLeft + (groupWidth - fm.stringWidth(label)) / 2, bottom + 25);
            index = index + 1;
        }
    }

    private void drawLegend(Graphics2D g) {
        g.setFont(new Font("SansSerif", Font.PLAIN, 15));

        g.setColor(WINS);
        g.fillRect(470, 34, 16, 16);
        g.setColor(TEXT);
        g.drawString("Победы", 492, 48);

        g.setColor(LOSSES);
        g.fillRect(570, 34, 16, 16);
        g.setColor(TEXT);
        g.drawString("Поражения", 592, 48);

        g.setColor(DRAWS);
        g.fillRect(690, 34, 16, 16);
        g.setColor(TEXT);
        g.drawString("Ничьи", 712, 48);
    }

    private void drawBar(Graphics2D g, int x, int bottom, int plotHeight,
                         int barWidth, int value, int max, Color color) {
        if (value <= 0) {
            return;
        }

        int height = value * plotHeight / max;
        if (height < 3) {
            height = 3;
        }
        int y = bottom - height;

        g.setColor(color);
        g.fillRect(x, y, barWidth, height);

        g.setColor(TEXT);
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        g.drawString(String.valueOf(value), x + 8, y - 5);
    }

    private byte[] toPng(BufferedImage image) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось сделать PNG", e);
        }
    }
}
