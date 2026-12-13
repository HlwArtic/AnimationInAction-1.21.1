package com.artic.aia;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class ConfigScreen extends Screen {

    private static final int HEADER_H = 30, SIDE_W = 112, ROW_H = 26, RB_W = 80, TB_W = 34, FLAKES = 90, SL_W = 100;
    private static final int C_TEXT = 0xFFEAF7FF, C_DIM = 0xFF6F86A6, C_ICE = 0xFF8FD3FF, C_ACCENT = 0xFF4FC3F7;
    private static final Identifier CLICK = Identifier.of("minecraft", "ui.button.click");

    private abstract static class Setting {
        final String label;
        Setting(String label) { this.label = label; }
    }

    private static class Toggle extends Setting {
        final BooleanSupplier get;
        final Consumer<Boolean> set;
        Toggle(String l, BooleanSupplier g, Consumer<Boolean> s) { super(l); get = g; set = s; }
    }

    private static class Slider extends Setting {
        final float min, max, step;
        final String unit;
        final Supplier<Float> get;
        final Consumer<Float> set;
        Slider(String l, float min, float max, float step, String unit, Supplier<Float> g, Consumer<Float> s) {
            super(l); this.min = min; this.max = max; this.step = step; this.unit = unit; get = g; set = s;
        }
        String fmt(float v) {
            return (step >= 1f ? String.valueOf(Math.round(v)) : String.format("%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "")) + unit;
        }
    }

    private static class Heading extends Setting {
        Heading(String l) { super(l); }
    }

    private static class Action extends Setting {
        final String button;
        final Runnable run;
        Action(String l, String b, Runnable r) { super(l); button = b; run = r; }
    }

    private final Category[] cats = Category.values();
    private final List<Setting> settings = new ArrayList<Setting>();
    private final float[] fx = new float[FLAKES], fy = new float[FLAKES], fs = new float[FLAKES], fp = new float[FLAKES];
    private final Random rnd = new Random();
    private int tab, px, py, pw, ph, dragging = -1;
    private float scroll, scrollTarget;
    private long lastNanos = System.nanoTime();
    private DrawContext g;

    public ConfigScreen() {
        super(Text.literal("Animation in Action"));
        settings.add(new Heading("Animation"));
        settings.add(new Toggle("Animations enabled", () -> AIAConfig.master, v -> AIAConfig.master = v));
        settings.add(new Toggle("Screen flash", () -> AIAConfig.flash, v -> AIAConfig.flash = v));
        settings.add(new Toggle("Dim background", () -> AIAConfig.dim, v -> AIAConfig.dim = v));
        settings.add(new Slider("Animation length", 3f, 10f, 0.5f, "s", () -> AIAConfig.durationSec, v -> AIAConfig.durationSec = v));
        settings.add(new Slider("Item size", 3f, 12f, 0.5f, "", () -> AIAConfig.size, v -> AIAConfig.size = v));
        settings.add(new Slider("Spin speed", 30f, 360f, 10f, " deg/s", () -> AIAConfig.spinSpeed, v -> AIAConfig.spinSpeed = v));
        settings.add(new Slider("Ray intensity", 0.2f, 2f, 0.1f, "x", () -> AIAConfig.rayIntensity, v -> AIAConfig.rayIntensity = v));
        settings.add(new Slider("Queue limit", 1f, 10f, 1f, "", () -> (float) AIAConfig.queueLimit, v -> AIAConfig.queueLimit = Math.round(v)));
        settings.add(new Action("Preview a random drop", "Play", new Runnable() {
            @Override public void run() {
                List<DropEntry> pool = new ArrayList<DropEntry>();
                for (DropEntry d : DropCatalog.ALL) if (!d.generic) pool.add(d);
                DropEntry d = pool.get(rnd.nextInt(pool.size()));
                AnimationManager.INSTANCE.submit(d, d.name, d.effectiveDefault(), true);
            }
        }));
        settings.add(new Heading("Sound"));
        settings.add(new Toggle("Play sound", () -> AIAConfig.sound, v -> AIAConfig.sound = v));
        settings.add(new Slider("Sound volume", 0f, 1f, 0.05f, "", () -> AIAConfig.volume, v -> AIAConfig.volume = v));
        settings.add(new Action("Test the sound", "Play", new Runnable() {
            @Override public void run() { SoundPlayer.play(Rarity.LEGENDARY); }
        }));
        settings.add(new Heading("Detection & display"));
        settings.add(new Toggle("Show over open menus", () -> AIAConfig.aboveGui, v -> AIAConfig.aboveGui = v));
        settings.add(new Toggle("Strict anti-spoof check", () -> AIAConfig.strict, v -> AIAConfig.strict = v));
        settings.add(new Toggle("Detect drops without chat message", () -> AIAConfig.pickupDetect, v -> AIAConfig.pickupDetect = v));
        settings.add(new Toggle("Debug: log chat lines", () -> AIAConfig.debug, v -> AIAConfig.debug = v));
    }

    private int cX() { return px + SIDE_W + 8; }
    private int cW() { return pw - SIDE_W - 14; }
    private int listTop() { return py + HEADER_H + 30; }
    private int listBottom() { return py + ph - 8; }
    private int tabH() { return Math.max(14, Math.min(22, (ph - HEADER_H - 12) / cats.length)); }
    private int rowCount() { return tab == 0 ? settings.size() : DropCatalog.rows(cats[tab]).size(); }
    private float maxScroll() { return Math.max(0, rowCount() * ROW_H - (listBottom() - listTop())); }
    private int rowY(int i) { return listTop() + i * ROW_H - (int) scroll; }
    private int rowRight() { return cX() + cW() - 6; }
    private int sliderX() { return rowRight() - 8 - 40 - SL_W; }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---- small drawing helpers -------------------------------------------------------------

    private void rect(int x1, int y1, int x2, int y2, int color) { g.fill(x1, y1, x2, y2, color); }
    private void grad(int x1, int y1, int x2, int y2, int c1, int c2) { g.fillGradient(x1, y1, x2, y2, c1, c2); }
    private void str(String s, float x, float y, int color) {
        g.drawTextWithShadow(textRenderer, s, Math.round(x), Math.round(y), color);
    }
    private int sw(String s) { return textRenderer.getWidth(s); }

    @Override
    protected void init() {
        pw = Math.min(width - 12, 480);
        ph = Math.min(height - 12, 312);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        for (int i = 0; i < FLAKES; i++) {
            fx[i] = rnd.nextFloat() * width;
            fy[i] = rnd.nextFloat() * height;
            fs[i] = 10f + rnd.nextFloat() * 32f;
            fp[i] = rnd.nextFloat() * 6.28f;
        }
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void removed() {
        AIAConfig.save();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // we paint our own background; skip the vanilla blur / panorama
    }

    private void click() {
        client.getSoundManager().play(PositionedSoundInstance.master(SoundEvent.of(CLICK), 1.0F, 1.0F));
    }

    // ---- rendering --------------------------------------------------------------------------

    @Override
    public void render(DrawContext ctx, int mx, int my, float pt) {
        this.g = ctx;
        long nowN = System.nanoTime();
        float dt = Math.min(0.1f, (nowN - lastNanos) / 1e9f);
        lastNanos = nowN;
        scrollTarget = Math.max(0f, Math.min(maxScroll(), scrollTarget));
        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 14f);
        if (Math.abs(scrollTarget - scroll) < 0.05f) scroll = scrollTarget;

        grad(0, 0, width, height, 0xE0081428, 0xF0204A78);
        stepSnow(dt);
        drawSnow(false);

        rect(px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFF9ADCFF);
        grad(px, py, px + pw, py + ph, 0xF011264A, 0xF00A1730);
        rect(px + 1, py + 1, px + pw - 1, py + 2, 0x66FFFFFF);

        drawHeader(mx, my);
        drawSidebar(mx, my);
        drawContent(mx, my);
        drawSnow(true);
    }

    private void drawHeader(int mx, int my) {
        grad(px + 1, py + 2, px + pw - 1, py + HEADER_H, 0xFF1C4D86, 0xFF0F2A52);
        for (int i = 0, x = px + 6; x < px + pw - 10; i++, x += 13) {
            int len = 4 + ((i * 7) % 5);
            for (int r = 0; r < len; r++) {
                rect(x + r / 2, py + HEADER_H + r, x + 7 - r / 2, py + HEADER_H + r + 1, 0xB0EAF7FF);
            }
        }
        drawSnowflake(px + 14, py + 15, 5, 0xFFEAF7FF);

        String title = "Animation in Action";
        MatrixStack ms = g.getMatrices();
        ms.push();
        ms.translate((float) (px + 26), (float) (py + 8), 0f);
        ms.scale(1.5f, 1.5f, 1f);
        str(title, 0, 0, C_TEXT);
        ms.pop();
        int tw = (int) (sw(title) * 1.5f);
        str("\u00a7omade by Artic ^-^", px + 26 + tw + 8, py + 14, C_ICE);

        boolean hov = in(mx, my, px + pw - 24, py + 7, 16, 16);
        rect(px + pw - 24, py + 7, px + pw - 8, py + 23, hov ? 0xFFE05555 : 0x55FFFFFF);
        str("x", px + pw - 18, py + 11, 0xFFFFFFFF);

        int sx = px + pw - 24 - 8 - 26;
        drawSwitch(sx, py + 11, AIAConfig.master);
        String lab = "Enabled";
        str(lab, sx - sw(lab) - 5, py + 13, C_TEXT);
    }

    private void drawSidebar(int mx, int my) {
        rect(px + 3, py + HEADER_H + 3, px + SIDE_W + 1, py + ph - 3, 0x66050E1F);
        int th = tabH();
        for (int i = 0; i < cats.length; i++) {
            int ty = py + HEADER_H + 6 + i * th;
            boolean sel = i == tab, hov = in(mx, my, px + 4, ty, SIDE_W - 4, th - 1);
            if (sel) {
                grad(px + 4, ty, px + SIDE_W, ty + th - 1, 0xFF2F7FC0, 0xFF1D568F);
                rect(px + 4, ty, px + 6, ty + th - 1, 0xFFFFFFFF);
            } else if (hov) {
                rect(px + 4, ty, px + SIDE_W, ty + th - 1, 0x33FFFFFF);
            }
            int tx = px + 10;
            if (th >= 18) {
                g.drawItem(cats[i].icon(), tx, ty + (th - 16) / 2);
                tx += 20;
            }
            String t = textRenderer.trimToWidth(cats[i].title, SIDE_W - (tx - px) - 3);
            str(t, tx, ty + (th - 8) / 2, sel ? 0xFFFFFFFF : 0xFFB9D6F0);
        }
    }

    private void drawContent(int mx, int my) {
        int cx = cX(), cw = cW();
        MatrixStack ms = g.getMatrices();
        ms.push();
        ms.translate((float) cx, (float) (py + HEADER_H + 8), 0f);
        ms.scale(1.25f, 1.25f, 1f);
        str(cats[tab].title, 0, 0, C_TEXT);
        ms.pop();

        if (tab == 0) {
            str("How animations look and trigger", cx, py + HEADER_H + 21, C_ICE);
        } else {
            List<DropCatalog.Row> list = DropCatalog.rows(cats[tab]);
            int on = 0, total = 0;
            for (DropCatalog.Row r : list) {
                if (r.isHeader()) continue;
                total++;
                if (r.enabled()) on++;
            }
            str(on + "/" + total + " animations enabled  -  click a row to toggle, rarity to cycle",
                cx, py + HEADER_H + 21, C_ICE);
            int by = py + HEADER_H + 6;
            drawBtn(rowRight() - 62 * 2 - 4, by, 62, 13, "Enable all", C_TEXT, in(mx, my, rowRight() - 62 * 2 - 4, by, 62, 13));
            drawBtn(rowRight() - 62, by, 62, 13, "Disable all", C_TEXT, in(mx, my, rowRight() - 62, by, 62, 13));
        }

        int top = listTop(), bottom = listBottom();
        g.enableScissor(cx - 2, top, cx + cw, bottom);
        if (tab == 0) drawSettingRows(mx, my, top, bottom);
        else drawDropRows(mx, my, top, bottom);
        g.disableScissor();

        float mxs = maxScroll();
        if (mxs > 0) {
            int h = bottom - top;
            int thumb = Math.max(16, (int) (h * (float) h / (rowCount() * ROW_H)));
            int ty = top + (int) ((h - thumb) * (scroll / mxs));
            rect(cx + cw - 4, top, cx + cw - 1, bottom, 0x33FFFFFF);
            rect(cx + cw - 4, ty, cx + cw - 1, ty + thumb, 0xFF9ADCFF);
        }
    }

    private void drawDropRows(int mx, int my, int top, int bottom) {
        List<DropCatalog.Row> list = DropCatalog.rows(cats[tab]);
        int cx = cX(), cw = cW();
        for (int i = 0; i < list.size(); i++) {
            int y = rowY(i);
            if (y + ROW_H < top || y > bottom) continue;
            DropCatalog.Row row = list.get(i);
            if (row.isHeader()) {
                str(row.label.toUpperCase(), cx + 4, y + 9, C_ICE);
                rect(cx, y + ROW_H - 6, rowRight(), y + ROW_H - 5, 0x663A7BB5);
                continue;
            }
            DropEntry d = row.lead();
            boolean on = row.enabled();
            boolean hov = in(mx, my, cx, y, cw - 6, ROW_H - 2) && my >= top && my < bottom;
            rect(cx, y, rowRight(), y + ROW_H - 2, hov ? 0x40FFFFFF : ((i & 1) == 0 ? 0x26FFFFFF : 0x14FFFFFF));
            drawSwitch(cx + 8, y + 7, on);

            drawRowIcon(d, cx + 40, y + 4);

            int nameCol = on ? (0xFF000000 | d.effectiveDefault().primary) : C_DIM;
            int tbX = rowRight() - TB_W - 4, rbX = tbX - RB_W - 4;
            int textW = rbX - (cx + 62) - 6;
            String nm = textRenderer.trimToWidth(row.label, textW);
            if (row.summary != null) {
                str(nm, cx + 62, y + 3, nameCol);
                str(textRenderer.trimToWidth(row.summary, textW), cx + 62, y + 13, 0xFF8FA6C4);
            } else {
                str(nm, cx + 62, y + 9, nameCol);
            }

            String rl = d.override == null ? "AUTO" : d.override.label;
            int rc = d.override == null ? C_ICE : (0xFF000000 | d.override.primary);
            drawBtn(rbX, y + 5, RB_W, 14, rl, rc, in(mx, my, rbX, y + 5, RB_W, 14));
            drawBtn(tbX, y + 5, TB_W, 14, "Test", C_TEXT, in(mx, my, tbX, y + 5, TB_W, 14));
        }
    }

    private void drawSettingRows(int mx, int my, int top, int bottom) {
        int cx = cX(), cw = cW();
        for (int i = 0; i < settings.size(); i++) {
            int y = rowY(i);
            if (y + ROW_H < top || y > bottom) continue;
            Setting s = settings.get(i);
            if (s instanceof Heading) {
                str(s.label.toUpperCase(), cx + 4, y + 9, C_ICE);
                rect(cx, y + ROW_H - 6, rowRight(), y + ROW_H - 5, 0x663A7BB5);
                continue;
            }
            boolean hov = in(mx, my, cx, y, cw - 6, ROW_H - 2) && my >= top && my < bottom;
            rect(cx, y, rowRight(), y + ROW_H - 2, hov ? 0x40FFFFFF : ((i & 1) == 0 ? 0x26FFFFFF : 0x14FFFFFF));
            str(s.label, cx + 8, y + 9, C_TEXT);
            if (s instanceof Toggle) {
                drawSwitch(rowRight() - 8 - 26, y + 7, ((Toggle) s).get.getAsBoolean());
            } else if (s instanceof Slider) {
                Slider sl = (Slider) s;
                float v = sl.get.get();
                float p = (v - sl.min) / (sl.max - sl.min);
                int tx = sliderX();
                rect(tx, y + 11, tx + SL_W, y + 13, 0xFF33445F);
                rect(tx, y + 11, tx + (int) (SL_W * p), y + 13, C_ACCENT);
                int kx = tx + (int) (SL_W * p);
                rect(kx - 2, y + 7, kx + 2, y + 17, 0xFFFFFFFF);
                str(sl.fmt(v), tx + SL_W + 8, y + 9, C_ICE);
            } else if (s instanceof Action) {
                Action a = (Action) s;
                int bx = rowRight() - 8 - 44;
                drawBtn(bx, y + 5, 44, 14, a.button, C_TEXT, in(mx, my, bx, y + 5, 44, 14));
            }
        }
    }

    private void drawRowIcon(DropEntry d, int x, int y) {
        ItemLook look = d.look;
        if (look.mode() == ItemLook.Mode.HEAD) {
            HeadTextures.Tex t = HeadTextures.get(look.headKey());
            if (t == null) t = HeadTextures.placeholder();
            HeadRenderer.draw(g, t, x + 8f, y + 8f, 8f, 0f);
        } else {
            g.drawItem(look.iconStack(), x, y);
        }
    }

    private void drawSwitch(int x, int y, boolean on) {
        rect(x - 1, y - 1, x + 27, y + 13, on ? 0xFF9ADCFF : 0xFF4A5C7A);
        rect(x, y, x + 26, y + 12, on ? 0xFF2BA3E0 : 0xFF26344D);
        int kx = on ? x + 15 : x + 1;
        rect(kx, y + 1, kx + 10, y + 11, 0xFFFFFFFF);
    }

    private void drawBtn(int x, int y, int w, int h, String label, int color, boolean hover) {
        rect(x - 1, y - 1, x + w + 1, y + h + 1, hover ? 0xFFBFE8FF : 0xFF6FB8F0);
        grad(x, y, x + w, y + h, hover ? 0xFF2C6FAE : 0xFF1B4C80, hover ? 0xFF1F548A : 0xFF123760);
        int tw = sw(label);
        str(label, x + (w - tw) / 2f, y + (h - 8) / 2f, color);
    }

    private void drawSnowflake(int cx, int cy, int r, int color) {
        rect(cx - r, cy, cx + r + 1, cy + 1, color);
        rect(cx, cy - r, cx + 1, cy + r + 1, color);
        for (int k = -(r - 1); k <= r - 1; k++) {
            rect(cx + k, cy + k, cx + k + 1, cy + k + 1, color);
            rect(cx + k, cy - k, cx + k + 1, cy - k + 1, color);
        }
    }

    private void stepSnow(float dt) {
        double t = System.nanoTime() / 1e9;
        for (int i = 0; i < FLAKES; i++) {
            fy[i] += fs[i] * dt;
            fx[i] += (float) Math.sin(fp[i] + t * 0.8) * 10f * dt;
            if (fy[i] > height + 2) {
                fy[i] = -3;
                fx[i] = rnd.nextFloat() * width;
            }
        }
    }

    private void drawSnow(boolean front) {
        for (int i = 0; i < FLAKES; i++) {
            if (front && i % 4 != 0) continue;
            int size = fs[i] > 28f ? 2 : 1;
            int a = front ? 110 : 70 + (int) fs[i] * 3;
            int x = (int) fx[i], y = (int) fy[i];
            rect(x, y, x + size, y + size, (Math.min(a, 255) << 24) | 0xFFFFFF);
        }
    }

    // ---- input ------------------------------------------------------------------------------

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0) scrollTarget -= Math.signum(verticalAmount) * ROW_H * 1.5f;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (AnimationInAction.openKey != null && AnimationInAction.openKey.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int btn) {
        int mx = (int) mouseX, my = (int) mouseY;

        if (in(mx, my, px + pw - 24, py + 7, 16, 16)) { click(); close(); return true; }
        if (in(mx, my, px + pw - 24 - 8 - 26, py + 11, 26, 12)) { click(); AIAConfig.master = !AIAConfig.master; return true; }

        int th = tabH();
        for (int i = 0; i < cats.length; i++) {
            if (in(mx, my, px + 4, py + HEADER_H + 6 + i * th, SIDE_W - 4, th - 1)) {
                if (tab != i) { tab = i; scroll = scrollTarget = 0; dragging = -1; }
                click();
                return true;
            }
        }

        if (tab != 0) {
            List<DropCatalog.Row> list = DropCatalog.rows(cats[tab]);
            int by = py + HEADER_H + 6;
            if (in(mx, my, rowRight() - 62 * 2 - 4, by, 62, 13)) { for (DropCatalog.Row r : list) r.setEnabled(true); click(); return true; }
            if (in(mx, my, rowRight() - 62, by, 62, 13)) { for (DropCatalog.Row r : list) r.setEnabled(false); click(); return true; }
        }

        if (my < listTop() || my >= listBottom() || mx < cX() || mx >= rowRight()) return super.mouseClicked(mouseX, mouseY, btn);
        int idx = (my - listTop() + (int) scroll) / ROW_H;
        if (idx < 0 || idx >= rowCount()) return true;
        int y = rowY(idx);

        if (tab == 0) {
            Setting s = settings.get(idx);
            if (s instanceof Toggle) {
                Toggle t = (Toggle) s;
                t.set.accept(!t.get.getAsBoolean());
                click();
            } else if (s instanceof Slider) {
                if (mx >= sliderX() - 4 && mx <= sliderX() + SL_W + 4) { dragging = idx; applySlider((Slider) s, mx); }
            } else if (s instanceof Action) {
                int bx = rowRight() - 8 - 44;
                if (in(mx, my, bx, y + 5, 44, 14)) { click(); ((Action) s).run.run(); }
            }
        } else {
            DropCatalog.Row row = DropCatalog.rows(cats[tab]).get(idx);
            if (row.isHeader()) return true;
            int tbX = rowRight() - TB_W - 4, rbX = tbX - RB_W - 4;
            if (in(mx, my, tbX, y + 5, TB_W, 14)) {
                click();
                DropEntry t = row.previewTarget();
                AnimationManager.INSTANCE.submit(t, t.name, t.effectiveDefault(), true);
            } else if (in(mx, my, rbX, y + 5, RB_W, 14)) {
                click();
                row.cycleRarity(btn != 1);
            } else {
                click();
                row.setEnabled(!row.enabled());
            }
        }
        return true;
    }

    private void applySlider(Slider s, int mx) {
        float p = Math.max(0f, Math.min(1f, (mx - sliderX()) / (float) SL_W));
        float v = s.min + p * (s.max - s.min);
        v = s.min + Math.round((v - s.min) / s.step) * s.step;
        s.set.accept(Math.max(s.min, Math.min(s.max, v)));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int btn, double deltaX, double deltaY) {
        if (tab == 0 && dragging >= 0 && dragging < settings.size() && settings.get(dragging) instanceof Slider) {
            applySlider((Slider) settings.get(dragging), (int) mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, btn, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int state) {
        if (dragging >= 0) { dragging = -1; AIAConfig.save(); }
        return super.mouseReleased(mouseX, mouseY, state);
    }
}
