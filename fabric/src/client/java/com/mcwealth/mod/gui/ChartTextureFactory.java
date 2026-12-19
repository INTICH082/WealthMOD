package com.mcwealth.mod.gui;

import com.mcwealth.mod.network.ChartData;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

public final class ChartTextureFactory {

    static {
        System.setProperty("java.awt.headless", "true");
    }

    private static final Color CARD_BG = new Color(0x12, 0x17, 0x22);
    private static final Color GRID_LINE = new Color(0x23, 0x2D, 0x3F);
    private static final Color AXIS_TEXT = new Color(0x8B, 0x97, 0xAB);
    private static final Color TEXT_PRIMARY = new Color(0xF1, 0xF5, 0xF9);
    private static final Color TEXT_MUTED = new Color(0x64, 0x74, 0x8B);
    private static final Color EMERALD = new Color(0x34, 0xD3, 0x99);
    private static final Color EMERALD_FILL_TOP = new Color(0x34, 0xD3, 0x99, 85);
    private static final Color EMERALD_FILL_BOTTOM = new Color(0x34, 0xD3, 0x99, 0);
    private static final Color AMBER = new Color(0xF5, 0x9E, 0x0B);
    private static final Color ROSE = new Color(0xFB, 0x71, 0x85);
    private static final Color TRACK_BG = new Color(0x1C, 0x24, 0x33);

    private static final Map<String, Color> CATEGORY_COLORS = Map.of(
            "INVENTORY", new Color(0x34, 0xD3, 0x99),
            "ENDER_CHEST", new Color(0xA7, 0x8B, 0xFA),
            "EQUIPMENT", new Color(0x38, 0xBD, 0xF8),
            "HAND", new Color(0xFB, 0xBF, 0x24),
            "BANK", new Color(0xFB, 0x71, 0x85)
    );
    private static final Color[] FALLBACK_PALETTE = {
            new Color(0x34, 0xD3, 0x99),
            new Color(0x38, 0xBD, 0xF8),
            new Color(0xA7, 0x8B, 0xFA),
            new Color(0xFB, 0xBF, 0x24),
            new Color(0xFB, 0x71, 0x85),
            new Color(0x2D, 0xD4, 0xBF)
    };

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd.MM");
    private static final AtomicInteger COUNTER = new AtomicInteger();

    private ChartTextureFactory() {
    }

    public record RenderedChart(Identifier textureId, NativeImageBackedTexture texture, int width, int height) {
        public void close() {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.getTextureManager() != null) {
                client.getTextureManager().destroyTexture(textureId);
            } else {
                texture.close();
            }
        }
    }

    public static RenderedChart historyChart(List<ChartData.HistoryEntry> history, String wealthLabel, String rankLabel,
                                             int displayWidth, int displayHeight) {
        if (history == null || history.size() < 2) {
            return null;
        }
        int w = clamp(displayWidth * 2, 240, 1400);
        int h = clamp(displayHeight * 2, 140, 720);
        BufferedImage image = createCanvas(w, h);
        Graphics2D g = prepareGraphics(image);

        float scale = Math.max(0.85f, Math.min(1.4f, h / 260f));
        Font axisFont = new Font(Font.SANS_SERIF, Font.PLAIN, Math.round(13 * scale));
        Font legendFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.round(13 * scale));
        g.setFont(axisFont);
        FontMetrics fm = g.getFontMetrics();

        boolean hasRank = history.stream().anyMatch(e -> e.rank() > 0);

        double minW = Double.POSITIVE_INFINITY;
        double maxW = Double.NEGATIVE_INFINITY;
        int minR = Integer.MAX_VALUE;
        int maxR = Integer.MIN_VALUE;
        for (ChartData.HistoryEntry entry : history) {
            double v = Double.isFinite(entry.total()) ? entry.total() : 0.0;
            minW = Math.min(minW, v);
            maxW = Math.max(maxW, v);
            if (entry.rank() > 0) {
                minR = Math.min(minR, entry.rank());
                maxR = Math.max(maxR, entry.rank());
            }
        }
        if (maxW <= minW) {
            double pad = maxW <= 0 ? 100.0 : Math.max(10.0, maxW * 0.12);
            minW = Math.max(0.0, minW - pad);
            maxW = maxW + pad;
        } else {
            double range = maxW - minW;
            minW = Math.max(0.0, minW - range * 0.12);
            maxW = maxW + range * 0.12;
        }
        if (hasRank && minR == maxR) {
            minR = Math.max(1, minR - 1);
            maxR = maxR + 1;
        }

        int padLeft = fm.stringWidth(formatCompact(maxW)) + 20;
        int padRight = hasRank ? fm.stringWidth("#" + maxR) + 22 : 20;
        int padTop = Math.round(30 * scale);
        int padBottom = fm.getHeight() + 14;
        int plotX = padLeft;
        int plotY = padTop;
        int plotW = Math.max(40, w - padLeft - padRight);
        int plotH = Math.max(40, h - padTop - padBottom);

        // Legend pills (top-right)
        drawLegendDot(g, legendFont, plotX + plotW, Math.round(16 * scale),
                hasRank ? rankLabel : null, AMBER, wealthLabel, EMERALD);

        // Horizontal dashed grid + Y labels
        int gridLines = 4;
        g.setFont(axisFont);
        Stroke dashed = new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{6f, 6f}, 0);
        for (int i = 0; i <= gridLines; i++) {
            double t = (double) i / gridLines;
            int y = plotY + plotH - (int) Math.round(t * plotH);
            double val = minW + t * (maxW - minW);

            g.setColor(GRID_LINE);
            g.setStroke(dashed);
            g.drawLine(plotX, y, plotX + plotW, y);

            String label = formatCompact(val);
            g.setColor(AXIS_TEXT);
            g.drawString(label, plotX - fm.stringWidth(label) - 10, y + fm.getAscent() / 2 - 1);

            if (hasRank) {
                // Inverted rank axis: #1 at top
                int rankVal = (int) Math.round(maxR - t * (maxR - minR));
                String rLabel = "#" + Math.max(1, rankVal);
                g.setColor(new Color(0xF5, 0x9E, 0x0B, 190));
                g.drawString(rLabel, plotX + plotW + 10, y + fm.getAscent() / 2 - 1);
            }
        }

        // X-axis timestamp labels
        long tStart = history.get(0).timestampMillis();
        long tEnd = history.get(history.size() - 1).timestampMillis();
        boolean multiDay = (tEnd - tStart) > 86_400_000L;
        DateTimeFormatter fmt = (multiDay ? DATE_FMT : TIME_FMT).withZone(ZoneId.systemDefault());
        int xLabelCount = Math.min(history.size(), Math.max(2, plotW / 140));
        g.setColor(TEXT_MUTED);
        for (int i = 0; i < xLabelCount; i++) {
            int idx = (int) Math.round((double) i / (xLabelCount - 1) * (history.size() - 1));
            double px = plotX + ((double) idx / (history.size() - 1)) * plotW;
            String ts = fmt.format(Instant.ofEpochMilli(history.get(idx).timestampMillis()));
            int tw = fm.stringWidth(ts);
            int drawX = (int) Math.round(px - tw / 2.0);
            drawX = Math.max(plotX, Math.min(plotX + plotW - tw, drawX));
            g.drawString(ts, drawX, plotY + plotH + fm.getAscent() + 6);
        }

        // Build wealth path
        double[] xs = new double[history.size()];
        double[] ys = new double[history.size()];
        for (int i = 0; i < history.size(); i++) {
            xs[i] = plotX + ((double) i / (history.size() - 1)) * plotW;
            double v = Double.isFinite(history.get(i).total()) ? history.get(i).total() : 0.0;
            double norm = (v - minW) / (maxW - minW);
            ys[i] = plotY + plotH - norm * plotH;
        }

        Path2D.Double area = new Path2D.Double();
        area.moveTo(xs[0], plotY + plotH);
        for (int i = 0; i < xs.length; i++) {
            area.lineTo(xs[i], ys[i]);
        }
        area.lineTo(xs[xs.length - 1], plotY + plotH);
        area.closePath();
        g.setPaint(new GradientPaint(0, plotY, EMERALD_FILL_TOP, 0, plotY + plotH, EMERALD_FILL_BOTTOM));
        g.fill(area);

        Path2D.Double line = new Path2D.Double();
        line.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) {
            line.lineTo(xs[i], ys[i]);
        }
        g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(EMERALD);
        g.draw(line);

        // Optional rank line (inverted: #1 higher)
        if (hasRank) {
            Path2D.Double rankPath = new Path2D.Double();
            boolean started = false;
            for (int i = 0; i < history.size(); i++) {
                int r = history.get(i).rank();
                if (r <= 0) {
                    continue;
                }
                double normR = (double) (maxR - r) / (maxR - minR);
                double ry = plotY + plotH - normR * plotH;
                if (!started) {
                    rankPath.moveTo(xs[i], ry);
                    started = true;
                } else {
                    rankPath.lineTo(xs[i], ry);
                }
            }
            if (started) {
                g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(AMBER);
                g.draw(rankPath);
            }
        }

        // Data point dots (only when series isn't overcrowded)
        if (history.size() <= 24) {
            for (int i = 0; i < xs.length; i++) {
                drawDot(g, xs[i], ys[i], 4.5, CARD_BG, EMERALD, 2.2f);
            }
        }
        // Highlight latest point with soft halo
        double lastX = xs[xs.length - 1];
        double lastY = ys[ys.length - 1];
        g.setColor(new Color(0x34, 0xD3, 0x99, 55));
        g.fillOval((int) Math.round(lastX - 10), (int) Math.round(lastY - 10), 20, 20);
        drawDot(g, lastX, lastY, 5.5, TEXT_PRIMARY, EMERALD, 2.6f);

        g.dispose();
        return upload(image, "history");
    }

    public static RenderedChart compositionChart(Map<String, Double> byCategory, Function<String, String> labelFn,
                                                   String centerLabel, int displayWidth, int displayHeight) {
        if (byCategory == null) {
            return null;
        }
        List<Map.Entry<String, Double>> slices = new ArrayList<>();
        double total = 0.0;
        for (Map.Entry<String, Double> entry : byCategory.entrySet()) {
            double v = entry.getValue();
            if (Double.isFinite(v) && v > 0.0) {
                slices.add(entry);
                total += v;
            }
        }
        if (slices.isEmpty() || total <= 0.0) {
            return null;
        }
        slices.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        int w = clamp(displayWidth * 2, 220, 960);
        int h = clamp(displayHeight * 2, 160, 640);
        BufferedImage image = createCanvas(w, h);
        Graphics2D g = prepareGraphics(image);

        boolean sideBySide = w >= h * 1.35;
        int donutSize;
        int donutCx;
        int donutCy;
        if (sideBySide) {
            donutSize = Math.max(80, Math.min(h - 24, (int) (w * 0.44)));
            donutCx = donutSize / 2 + 18;
            donutCy = h / 2;
        } else {
            donutSize = Math.max(80, Math.min(w - 30, (int) (h * 0.56)));
            donutCx = w / 2;
            donutCy = donutSize / 2 + 12;
        }

        double ringThickness = Math.max(18, donutSize * 0.24);
        double outerX = donutCx - donutSize / 2.0;
        double outerY = donutCy - donutSize / 2.0;

        // Track ring behind slices
        g.setColor(TRACK_BG);
        g.fillOval((int) Math.round(outerX), (int) Math.round(outerY), donutSize, donutSize);

        double startAngle = 90.0;
        double gap = slices.size() > 1 ? 1.8 : 0.0;
        for (int i = 0; i < slices.size(); i++) {
            Map.Entry<String, Double> slice = slices.get(i);
            double sweep = (slice.getValue() / total) * 360.0;
            double drawSweep = Math.max(1.0, sweep - gap);
            Color color = CATEGORY_COLORS.getOrDefault(slice.getKey(), FALLBACK_PALETTE[i % FALLBACK_PALETTE.length]);
            g.setColor(color);
            g.fill(new Arc2D.Double(outerX, outerY, donutSize, donutSize, startAngle, -drawSweep, Arc2D.PIE));
            startAngle -= sweep;
        }

        // Punch out inner circle to form crisp donut
        int innerSize = (int) Math.round(donutSize - ringThickness * 2);
        g.setColor(CARD_BG);
        g.fillOval(donutCx - innerSize / 2, donutCy - innerSize / 2, innerSize, innerSize);

        // Center total & subtitle
        Font totalFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(13, innerSize / 5));
        Font subFont = new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(9, innerSize / 10));
        g.setFont(totalFont);
        FontMetrics tfm = g.getFontMetrics();
        String totalStr = formatCompact(total);
        g.setColor(TEXT_PRIMARY);
        g.drawString(totalStr, donutCx - tfm.stringWidth(totalStr) / 2, donutCy + tfm.getAscent() / 3);

        g.setFont(subFont);
        FontMetrics sfm = g.getFontMetrics();
        String sub = centerLabel.toUpperCase(Locale.ROOT);
        g.setColor(TEXT_MUTED);
        g.drawString(sub, donutCx - sfm.stringWidth(sub) / 2, donutCy + tfm.getAscent() / 3 + sfm.getHeight());

        // Crisp aligned legend
        int legX = sideBySide ? (donutCx + donutSize / 2 + 26) : 20;
        int legW = w - legX - 18;
        int legStartY = sideBySide ? (h / 2 - slices.size() * 19) : (donutCy + donutSize / 2 + 22);
        int rowStep = sideBySide ? Math.min(38, Math.max(24, (h - 24) / Math.max(1, slices.size())))
                : Math.min(28, Math.max(20, (h - legStartY - 8) / Math.max(1, slices.size())));
        if (sideBySide) {
            legStartY = Math.max(18, (h - slices.size() * rowStep) / 2 + 12);
        }

        int legFontSize = Math.max(11, Math.min(16, rowStep / 2));
        Font nameFont = new Font(Font.SANS_SERIF, Font.PLAIN, legFontSize);
        Font valFont = new Font(Font.SANS_SERIF, Font.BOLD, legFontSize);
        for (int i = 0; i < slices.size(); i++) {
            int ry = legStartY + i * rowStep;
            if (ry > h - 6) {
                break;
            }
            Map.Entry<String, Double> slice = slices.get(i);
            Color color = CATEGORY_COLORS.getOrDefault(slice.getKey(), FALLBACK_PALETTE[i % FALLBACK_PALETTE.length]);
            g.setColor(color);
            g.fillRoundRect(legX, ry - legFontSize + 2, 10, 10, 4, 4);

            double pct = slice.getValue() / total * 100.0;
            String rightText = String.format(Locale.ROOT, "%.0f%%  %s", pct, formatCompact(slice.getValue()));
            g.setFont(valFont);
            FontMetrics vfm = g.getFontMetrics();
            int rightW = vfm.stringWidth(rightText);

            g.setFont(nameFont);
            FontMetrics nfm = g.getFontMetrics();
            String label = truncate(labelFn.apply(slice.getKey()), nfm, Math.max(40, legW - rightW - 26));
            g.setColor(TEXT_PRIMARY);
            g.drawString(label, legX + 18, ry);

            g.setFont(valFont);
            g.setColor(AXIS_TEXT);
            g.drawString(rightText, legX + legW - rightW, ry);
        }

        g.dispose();
        return upload(image, "composition");
    }

    public static RenderedChart compareChart(String selfName, Map<String, Double> selfByCategory,
                                             String otherName, Map<String, Double> otherByCategory,
                                             Function<String, String> labelFn, int displayWidth, int displayHeight) {
        List<String> keys = new ArrayList<>();
        double maxVal = 0.0;
        for (String key : selfByCategory.keySet()) {
            double a = selfByCategory.getOrDefault(key, 0.0D);
            double b = otherByCategory.getOrDefault(key, 0.0D);
            if (a <= 0 && b <= 0) {
                continue;
            }
            keys.add(key);
            maxVal = Math.max(maxVal, Math.max(a, b));
        }
        if (keys.isEmpty() || maxVal <= 0.0) {
            return null;
        }
        maxVal *= 1.18;

        int w = clamp(displayWidth * 2, 260, 1400);
        int h = clamp(displayHeight * 2, 180, 720);
        BufferedImage image = createCanvas(w, h);
        Graphics2D g = prepareGraphics(image);

        float scale = Math.max(0.85f, Math.min(1.4f, h / 320f));
        Font axisFont = new Font(Font.SANS_SERIF, Font.PLAIN, Math.round(13 * scale));
        Font valFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.round(11 * scale));
        Font legendFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.round(13 * scale));
        g.setFont(axisFont);
        FontMetrics fm = g.getFontMetrics();

        int padLeft = fm.stringWidth(formatCompact(maxVal)) + 24;
        int padRight = 24;
        int padTop = Math.round(36 * scale);
        int padBottom = fm.getHeight() + 20;
        int plotX = padLeft;
        int plotY = padTop;
        int plotW = Math.max(40, w - padLeft - padRight);
        int plotH = Math.max(40, h - padTop - padBottom);

        drawLegendDot(g, legendFont, plotX + plotW, Math.round(18 * scale), otherName, ROSE, selfName, EMERALD);

        Stroke dashed = new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{6f, 6f}, 0);
        int gridLines = 4;
        g.setFont(axisFont);
        for (int i = 0; i <= gridLines; i++) {
            double t = (double) i / gridLines;
            int y = plotY + plotH - (int) Math.round(t * plotH);
            g.setColor(GRID_LINE);
            g.setStroke(dashed);
            g.drawLine(plotX, y, plotX + plotW, y);
            String label = formatCompact(t * maxVal);
            g.setColor(AXIS_TEXT);
            g.drawString(label, plotX - fm.stringWidth(label) - 10, y + fm.getAscent() / 2 - 1);
        }

        double groupW = (double) plotW / keys.size();
        double barW = Math.min(48.0, Math.max(10.0, groupW * 0.28));
        double gap = Math.max(4.0, barW * 0.2);

        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            double a = selfByCategory.getOrDefault(key, 0.0D);
            double b = otherByCategory.getOrDefault(key, 0.0D);
            double cx = plotX + groupW * (i + 0.5);

            int ha = (int) Math.round((a / maxVal) * plotH);
            int hb = (int) Math.round((b / maxVal) * plotH);
            double xa = cx - gap / 2.0 - barW;
            double xb = cx + gap / 2.0;

            if (ha > 0) {
                g.setColor(EMERALD);
                g.fill(new RoundRectangle2D.Double(xa, plotY + plotH - ha, barW, ha, 6, 6));
                if (ha > 10) {
                    g.fillRect((int) Math.round(xa), plotY + plotH - 6, (int) Math.round(barW), 6);
                }
            }
            if (hb > 0) {
                g.setColor(ROSE);
                g.fill(new RoundRectangle2D.Double(xb, plotY + plotH - hb, barW, hb, 6, 6));
                if (hb > 10) {
                    g.fillRect((int) Math.round(xb), plotY + plotH - 6, (int) Math.round(barW), 6);
                }
            }

            if (barW >= 22) {
                g.setFont(valFont);
                FontMetrics vfm = g.getFontMetrics();
                if (a > 0) {
                    String ta = formatCompact(a);
                    g.setColor(EMERALD);
                    g.drawString(ta, (int) Math.round(xa + barW / 2 - vfm.stringWidth(ta) / 2.0), plotY + plotH - ha - 5);
                }
                if (b > 0) {
                    String tb = formatCompact(b);
                    g.setColor(ROSE);
                    g.drawString(tb, (int) Math.round(xb + barW / 2 - vfm.stringWidth(tb) / 2.0), plotY + plotH - hb - 5);
                }
            }

            g.setFont(axisFont);
            String catLabel = truncate(labelFn.apply(key), fm, (int) Math.round(groupW - 10));
            g.setColor(TEXT_PRIMARY);
            g.drawString(catLabel, (int) Math.round(cx - fm.stringWidth(catLabel) / 2.0), plotY + plotH + fm.getAscent() + 8);
        }

        g.dispose();
        return upload(image, "compare");
    }

    private static BufferedImage createCanvas(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    private static Graphics2D prepareGraphics(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(CARD_BG);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        return g;
    }

    private static void drawLegendDot(Graphics2D g, Font font, int rightX, int baselineY,
                                      String secondLabel, Color secondColor, String firstLabel, Color firstColor) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int cursor = rightX;
        if (secondLabel != null && !secondLabel.isBlank()) {
            int lw = fm.stringWidth(secondLabel);
            cursor -= lw;
            g.setColor(AXIS_TEXT);
            g.drawString(secondLabel, cursor, baselineY);
            cursor -= 15;
            g.setColor(secondColor);
            g.fillOval(cursor, baselineY - 9, 9, 9);
            cursor -= 18;
        }
        if (firstLabel != null && !firstLabel.isBlank()) {
            int lw = fm.stringWidth(firstLabel);
            cursor -= lw;
            g.setColor(AXIS_TEXT);
            g.drawString(firstLabel, cursor, baselineY);
            cursor -= 15;
            g.setColor(firstColor);
            g.fillOval(cursor, baselineY - 9, 9, 9);
        }
    }

    private static void drawDot(Graphics2D g, double cx, double cy, double radius, Color fill, Color ring, float stroke) {
        int d = (int) Math.round(radius * 2);
        int x = (int) Math.round(cx - radius);
        int y = (int) Math.round(cy - radius);
        g.setColor(fill);
        g.fillOval(x, y, d, d);
        g.setColor(ring);
        g.setStroke(new BasicStroke(stroke));
        g.drawOval(x, y, d, d);
    }

    private static String truncate(String text, FontMetrics fm, int maxWidth) {
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int limit = text.length();
        while (limit > 1 && fm.stringWidth(text.substring(0, limit) + ellipsis) > maxWidth) {
            limit--;
        }
        return text.substring(0, limit) + ellipsis;
    }

    public static String formatCompact(double value) {
        if (!Double.isFinite(value)) {
            return "$0";
        }
        double abs = Math.abs(value);
        String sign = value < 0 ? "-" : "";
        if (abs >= 1_000_000_000_000.0) {
            return sign + String.format(Locale.ROOT, "$%.2fT", abs / 1_000_000_000_000.0);
        }
        if (abs >= 1_000_000_000.0) {
            return sign + String.format(Locale.ROOT, "$%.2fB", abs / 1_000_000_000.0);
        }
        if (abs >= 1_000_000.0) {
            return sign + String.format(Locale.ROOT, "$%.2fM", abs / 1_000_000.0);
        }
        if (abs >= 1_000.0) {
            return sign + String.format(Locale.ROOT, "$%.1fK", abs / 1_000.0);
        }
        return sign + String.format(Locale.ROOT, "$%.0f", abs);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static RenderedChart upload(BufferedImage image, String key) {
        int w = image.getWidth();
        int h = image.getHeight();
        NativeImage nativeImage = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                nativeImage.setColor(x, y, argbToAbgr(image.getRGB(x, y)));
            }
        }
        NativeImageBackedTexture texture = new NativeImageBackedTexture(nativeImage);
        String uniqueKey = "minecraftwealth_" + key + "_" + COUNTER.incrementAndGet();
        Identifier id = MinecraftClient.getInstance().getTextureManager().registerDynamicTexture(uniqueKey, texture);
        return new RenderedChart(id, texture, w, h);
    }

    private static int argbToAbgr(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        return (a << 24) | (b << 16) | (g << 8) | r;
    }
}
