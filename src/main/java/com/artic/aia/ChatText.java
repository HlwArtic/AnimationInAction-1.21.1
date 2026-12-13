package com.artic.aia;

import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Turns a 1.21 {@link Text} into the legacy "section-sign" string the 1.8.9 mod used to read
 * (getFormattedText): for each run of identically styled text the colour/bold/etc. codes, the text, then a reset.
 * Runs without any styling are emitted as plain text.
 */
public final class ChatText {
    private ChatText() {}

    private static final char SECTION = (char) 167;

    public static String toFormatted(Text text) {
        final List<String> codes = new ArrayList<String>();
        final List<StringBuilder> texts = new ArrayList<StringBuilder>();
        text.<Object>visit((style, str) -> {
            if (str == null || str.isEmpty()) return Optional.empty();
            String c = codeFor(style);
            int n = codes.size();
            if (n > 0 && codes.get(n - 1).equals(c)) {
                texts.get(n - 1).append(str);
            } else {
                codes.add(c);
                texts.add(new StringBuilder(str));
            }
            return Optional.empty();
        }, Style.EMPTY);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < codes.size(); i++) {
            String c = codes.get(i);
            out.append(c).append(texts.get(i));
            if (!c.isEmpty()) out.append(SECTION).append('r'); // unstyled text carries no codes (keeps the anti-spoof check meaningful)
        }
        return out.toString();
    }

    private static String codeFor(Style style) {
        StringBuilder sb = new StringBuilder();
        TextColor col = style.getColor();
        if (col != null) {
            Formatting f = nearestColour(col.getRgb());
            if (f != null) sb.append(SECTION).append(f.getCode());
        }
        if (style.isBold()) sb.append(SECTION).append('l');
        if (style.isItalic()) sb.append(SECTION).append('o');
        if (style.isUnderlined()) sb.append(SECTION).append('n');
        if (style.isObfuscated()) sb.append(SECTION).append('k');
        if (style.isStrikethrough()) sb.append(SECTION).append('m');
        return sb.toString();
    }

    private static Formatting nearestColour(int rgb) {
        rgb &= 0xFFFFFF;
        Formatting best = null;
        long bestDist = Long.MAX_VALUE;
        for (Formatting f : Formatting.values()) {
            if (!f.isColor()) continue;
            Integer v = f.getColorValue();
            if (v == null) continue;
            int c = v.intValue();
            if (c == rgb) return f;
            long dr = ((c >> 16) & 255) - ((rgb >> 16) & 255);
            long dg = ((c >> 8) & 255) - ((rgb >> 8) & 255);
            long db = (c & 255) - (rgb & 255);
            long d = dr * dr + dg * dg + db * db;
            if (d < bestDist) { bestDist = d; best = f; }
        }
        return best;
    }
}
