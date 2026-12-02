package com.easyfind;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

public class EasyFindScreen extends Screen {
    private static final int M = 8;
    private static final int HEADER = 28;
    private static final int SIDEBAR_W = 170;
    private static final int[] BEDROCK_PALETTE = {
        0xFF2E2E2E, 0xFF3B3B3B, 0xFF484848, 0xFF565656, 0xFF6A6A6A, 0xFF1F1F1F
    };

    // Stan trzymany statycznie, żeby plansza nie znikała po zamknięciu GUI.
    static boolean[][] cells;
    static int gw, gh;
    private static String lastName = "moj_uklad";
    private static int page = 0;

    static {
        int n = EasyFindConfig.get().gridSize;
        gw = gh = n;
        cells = new boolean[n][n];
    }

    private TextFieldWidget nameField;
    private List<String> files = List.of();
    private int sx, panelTop, panelBottom, listTop;
    private int gx, gy, cell;
    private boolean painting, paintValue;
    private int lastX, lastY;
    private String status = "";
    private int statusColor = Theme.MUTED;
    private long statusUntil;

    public EasyFindScreen() {
        super(Text.literal("EasyFind"));
    }

    // ---------- stan siatki ----------

    private static void resizeGrid(int nw, int nh) {
        nw = Math.max(1, Math.min(LayoutIO.MAX, nw));
        nh = Math.max(1, Math.min(LayoutIO.MAX, nh));
        boolean[][] n = new boolean[nh][nw];
        for (int y = 0; y < Math.min(nh, gh); y++)
            for (int x = 0; x < Math.min(nw, gw); x++)
                n[y][x] = cells[y][x];
        cells = n;
        gw = nw;
        gh = nh;
    }

    private static int count() {
        int c = 0;
        for (boolean[] row : cells) for (boolean b : row) if (b) c++;
        return c;
    }

    private void setStatus(String msg, boolean ok) {
        status = msg;
        statusColor = ok ? Theme.OK : Theme.ERR;
        statusUntil = System.currentTimeMillis() + 4000;
    }

    // ---------- init / widgety ----------

    private ButtonWidget btn(int x, int y, int w, int h, String label, Runnable r) {
        return addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> r.run())
            .dimensions(x, y, w, h).build());
    }

    @Override
    protected void init() {
        sx = width - SIDEBAR_W - M;
        panelTop = HEADER + M;
        panelBottom = height - 22;

        // pole siatki
        int ax = M, bx = sx - M, ay = panelTop, by = panelBottom;
        cell = Math.max(2, Math.min((bx - ax - 8) / gw, (by - ay - 8) / gh));
        gx = ax + ((bx - ax) - cell * gw) / 2;
        gy = ay + ((by - ay) - cell * gh) / 2;

        // nagłówek
        btn(width - M - 90, 4, 90, 20, "Ustawienia", () -> client.setScreen(new EasyFindSettingsScreen(this)));
        btn(width - M - 90 - 4 - 130, 4, 130, 20, "Szukaj koordynatów", () -> client.setScreen(new BedrockFinderScreen(this)));

        int ix = sx + 8, iw = SIDEBAR_W - 16;
        int y0 = panelTop + 8;

        // rozmiar
        int bw = (iw - 9) / 4;
        btn(ix, y0 + 12, bw, 18, "W-", () -> { resizeGrid(gw - 1, gh); clearAndInit(); });
        btn(ix + (bw + 3), y0 + 12, bw, 18, "W+", () -> { resizeGrid(gw + 1, gh); clearAndInit(); });
        btn(ix + 2 * (bw + 3), y0 + 12, bw, 18, "H-", () -> { resizeGrid(gw, gh - 1); clearAndInit(); });
        btn(ix + 3 * (bw + 3), y0 + 12, bw, 18, "H+", () -> { resizeGrid(gw, gh + 1); clearAndInit(); });

        // narzędzia
        int half = (iw - 4) / 2;
        btn(ix, y0 + 34, half, 18, "Wyczyść", () -> { cells = new boolean[gh][gw]; setStatus("Wyczyszczono", true); });
        btn(ix + half + 4, y0 + 34, half, 18, "Odwróć", () -> {
            for (int y = 0; y < gh; y++) for (int x = 0; x < gw; x++) cells[y][x] = !cells[y][x];
        });
        btn(ix, y0 + 56, half, 18, "Wypełnij", () -> {
            for (boolean[] row : cells) java.util.Arrays.fill(row, true);
        });
        btn(ix + half + 4, y0 + 56, half, 18, "Ramka", () -> {
            for (int y = 0; y < gh; y++)
                for (int x = 0; x < gw; x++)
                    if (x == 0 || y == 0 || x == gw - 1 || y == gh - 1) cells[y][x] = true;
        });

        // zapis
        nameField = new TextFieldWidget(textRenderer, ix, y0 + 94, iw - 54, 18, Text.literal("Nazwa"));
        nameField.setMaxLength(32);
        nameField.setText(lastName);
        nameField.setPlaceholder(Text.literal("nazwa układu"));
        addDrawableChild(nameField);
        btn(ix + iw - 50, y0 + 94, 50, 18, "Zapisz", this::saveLayout);

        // lista plików
        files = LayoutIO.list();
        listTop = y0 + 132;
        int listBottom = panelBottom - 8 - 18 - 4;
        int perPage = Math.max(1, (listBottom - listTop + 2) / 20);
        int pages = Math.max(1, (files.size() + perPage - 1) / perPage);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < perPage; i++) {
            int idx = page * perPage + i;
            if (idx >= files.size()) break;
            String name = files.get(idx);
            String label = textRenderer.trimToWidth(name, iw - 10);
            btn(ix, listTop + i * 20, iw, 18, label, () -> loadFile(LayoutIO.dir().resolve(name)));
        }
        int pageY = panelBottom - 8 - 18;
        btn(ix, pageY, 24, 18, "<", () -> { page = Math.max(0, page - 1); clearAndInit(); });
        btn(ix + iw - 24, pageY, 24, 18, ">", () -> { page = Math.min(pages - 1, page + 1); clearAndInit(); });
    }

    private void saveLayout() {
        try {
            String saved = LayoutIO.save(nameField.getText(), cells);
            lastName = saved;
            setStatus("Zapisano: " + saved + ".txt", true);
            clearAndInit();
        } catch (Exception e) {
            setStatus("Błąd zapisu: " + e.getMessage(), false);
        }
    }

    private void loadFile(Path p) {
        try {
            boolean[][] g = LayoutIO.load(p);
            cells = g;
            gh = g.length;
            gw = g[0].length;
            String n = p.getFileName().toString();
            lastName = n.contains(".") ? n.substring(0, n.lastIndexOf('.')) : n;
            setStatus("Wczytano: " + n + " (" + gw + "x" + gh + ")", true);
            clearAndInit();
        } catch (Exception e) {
            setStatus("Nie udało się wczytać: " + e.getMessage(), false);
        }
    }

    // Przeciągnij plik .txt / .png na okno gry, żeby go wgrać.
    public void onFilesDropped(List<Path> paths) {
        if (paths.isEmpty()) return;
        Path p = paths.get(0);
        String name = p.getFileName().toString();
        if (!LayoutIO.supported(name)) {
            setStatus("Obsługuję tylko .txt i .png", false);
            return;
        }
        try {
            Path target = LayoutIO.dir().resolve(name);
            if (!p.toAbsolutePath().equals(target.toAbsolutePath())) {
                Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING);
            }
            loadFile(target);
        } catch (Exception e) {
            setStatus("Błąd: " + e.getMessage(), false);
        }
    }

    // ---------- rysowanie ----------

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        // nagłówek
        ctx.fill(0, 0, width, HEADER, Theme.HEADER);
        ctx.fill(0, HEADER - 1, width, HEADER, Theme.ACCENT);
        // panel boczny
        Theme.panel(ctx, sx, panelTop, width - M, panelBottom);
        // ramka planszy
        Theme.panel(ctx, gx - 5, gy - 5, gx + cell * gw + 5, gy + cell * gh + 5);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        ctx.drawText(textRenderer, Text.literal("EasyFind").formatted(Formatting.BOLD), M + 2, 6, Theme.ACCENT, true);
        ctx.drawText(textRenderer, "edytor siatki bedrocka", M + 2 + textRenderer.getWidth("EasyFind") + 8, 6, Theme.MUTED, false);
        ctx.drawText(textRenderer, "/" + EasyFindConfig.get().command, M + 2, 17, Theme.MUTED, false);

        int ix = sx + 8, y0 = panelTop + 8;
        ctx.drawText(textRenderer, "Rozmiar: " + gw + " x " + gh, ix, y0, Theme.TEXT, false);
        ctx.drawText(textRenderer, "Zapisz układ", ix, y0 + 82, Theme.TEXT, false);
        ctx.drawText(textRenderer, "Wczytaj (lub upuść plik)", ix, y0 + 120, Theme.TEXT, false);
        if (files.isEmpty()) {
            ctx.drawText(textRenderer, "Brak zapisanych układów", ix, listTop + 4, Theme.MUTED, false);
        } else {
            int iw = SIDEBAR_W - 16;
            String pg = (page + 1) + "";
            ctx.drawText(textRenderer, pg, ix + iw / 2 - textRenderer.getWidth(pg) / 2, panelBottom - 8 - 18 + 5, Theme.MUTED, false);
        }

        drawGrid(ctx, mouseX, mouseY);
        drawFooter(ctx, mouseX, mouseY);
    }

    private void drawGrid(DrawContext ctx, int mouseX, int mouseY) {
        int s = cell >= 6 ? cell - 1 : cell;
        for (int y = 0; y < gh; y++) {
            for (int x = 0; x < gw; x++) {
                int px = gx + x * cell, py = gy + y * cell;
                if (cells[y][x]) {
                    drawBedrock(ctx, px, py, s, x, y);
                } else {
                    ctx.fill(px, py, px + s, py + s, ((x + y) & 1) == 0 ? 0xFF22252E : 0xFF1D2029);
                }
            }
        }
        int hx = cellX(mouseX), hy = cellY(mouseY);
        if (inGrid(hx, hy)) {
            int px = gx + hx * cell, py = gy + hy * cell;
            Theme.outline(ctx, px, py, px + s, py + s, 0xFFFFFFFF);
        }
    }

    private void drawBedrock(DrawContext ctx, int px, int py, int s, int cx, int cy) {
        int n = s >= 12 ? 4 : (s >= 6 ? 2 : 1);
        if (n == 1) {
            ctx.fill(px, py, px + s, py + s, 0xFF4A4A4A);
            return;
        }
        for (int sy = 0; sy < n; sy++) {
            for (int sxx = 0; sxx < n; sxx++) {
                int h = cx * 31 + cy * 17;
                h = h * 1103515245 + sxx * 12345 + sy * 54321;
                h ^= (h >>> 15);
                int color = BEDROCK_PALETTE[Math.floorMod(h, BEDROCK_PALETTE.length)];
                int x0 = px + sxx * s / n, x1 = px + (sxx + 1) * s / n;
                int y0 = py + sy * s / n, y1 = py + (sy + 1) * s / n;
                ctx.fill(x0, y0, x1, y1, color);
            }
        }
    }

    private void drawFooter(DrawContext ctx, int mouseX, int mouseY) {
        int fy = height - 14;
        String right;
        int rightColor;
        if (System.currentTimeMillis() < statusUntil) {
            right = status;
            rightColor = statusColor;
        } else {
            int hx = cellX(mouseX), hy = cellY(mouseY);
            right = "Bedrock: " + count() + (inGrid(hx, hy) ? "   (" + hx + ", " + hy + ")" : "");
            rightColor = Theme.MUTED;
        }
        int rw = textRenderer.getWidth(right);
        ctx.drawText(textRenderer, right, width - M - rw, fy, rightColor, false);
        String hint = "LPM: bedrock  |  PPM: usuń  |  przeciągaj, żeby malować";
        ctx.drawText(textRenderer, textRenderer.trimToWidth(hint, width - 2 * M - rw - 12), M, fy, Theme.MUTED, false);
    }

    // ---------- myszka ----------

    private int cellX(double mx) {
        return (int) Math.floor((mx - gx) / cell);
    }

    private int cellY(double my) {
        return (int) Math.floor((my - gy) / cell);
    }

    private boolean inGrid(int x, int y) {
        return x >= 0 && y >= 0 && x < gw && y < gh;
    }

    private void paintLine(int x0, int y0, int x1, int y1, boolean value) {
        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
        int stepX = x0 < x1 ? 1 : -1, stepY = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        int x = x0, y = y0;
        while (true) {
            if (inGrid(x, y)) cells[y][x] = value;
            if (x == x1 && y == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) { err -= dy; x += stepX; }
            if (e2 < dx) { err += dx; y += stepY; }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        int b = click.button();
        if (b == 0 || b == 1) {
            int cx = cellX(click.x()), cy = cellY(click.y());
            if (inGrid(cx, cy)) {
                painting = true;
                paintValue = (b == 0);
                lastX = cx;
                lastY = cy;
                cells[cy][cx] = paintValue;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (painting) {
            int cx = cellX(click.x()), cy = cellY(click.y());
            paintLine(lastX, lastY, cx, cy, paintValue);
            lastX = cx;
            lastY = cy;
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        painting = false;
        return super.mouseReleased(click);
    }
}
