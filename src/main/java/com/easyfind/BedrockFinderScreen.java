package com.easyfind;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

public class BedrockFinderScreen extends Screen {
    private static final int W = 340, H = 268, MAX_HITS = 50, MAX_RADIUS = 30000;

    private static String seedText = "", xText = "0", zText = "0", radiusText = "5000";
    private static int layer = 1;
    private static boolean prefilled = false;

    private static final List<int[]> results = new CopyOnWriteArrayList<>();
    private static int resCx, resCz;
    private static volatile boolean running;
    private static volatile AtomicBoolean currentCancel = new AtomicBoolean(true);
    private static final AtomicLong done = new AtomicLong();
    private static volatile long total = 1;
    private static volatile String message = "";
    private static volatile int messageColor = Theme.MUTED;

    private final Screen parent;
    private TextFieldWidget seedField, xField, zField, rField;
    private ButtonWidget layerBtn, searchBtn;
    private int px, py;

    public BedrockFinderScreen(Screen parent) {
        super(Text.literal("EasyFind – szukanie koordynatów"));
        this.parent = parent;
    }

    private static void msg(String m, int color) {
        message = m;
        messageColor = color;
    }

    @Override
    protected void init() {
        if (!prefilled) {
            prefilled = true;
            MinecraftClient mc = MinecraftClient.getInstance();
            try {
                if (mc.getServer() != null && seedText.isEmpty()) {
                    seedText = String.valueOf(mc.getServer().getOverworld().getSeed());
                }
                if (mc.player != null) {
                    xText = String.valueOf(mc.player.getBlockPos().getX());
                    zText = String.valueOf(mc.player.getBlockPos().getZ());
                }
            } catch (Exception ignored) {
            }
        }

        px = (width - W) / 2;
        py = Math.max(4, (height - H) / 2);
        int fx = px + 10, fw = W - 20;

        seedField = new TextFieldWidget(textRenderer, fx, py + 40, fw, 18, Text.literal("Seed"));
        seedField.setMaxLength(40);
        seedField.setText(seedText);
        seedField.setPlaceholder(Text.literal("seed świata (liczba lub tekst)"));
        seedField.setChangedListener(s -> seedText = s);
        addDrawableChild(seedField);

        layerBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Warstwa: " + BedrockGen.layerName(layer)), b -> {
            layer = (layer + 1) % BedrockGen.LAYERS;
            b.setMessage(Text.literal("Warstwa: " + BedrockGen.layerName(layer)));
        }).dimensions(fx, py + 64, fw, 20).build());

        int w3 = (fw - 8) / 3;
        xField = numField(fx, py + 106, w3, "X", xText, s -> xText = s);
        zField = numField(fx + w3 + 4, py + 106, w3, "Z", zText, s -> zText = s);
        rField = numField(fx + 2 * (w3 + 4), py + 106, w3, "Promień", radiusText, s -> radiusText = s);

        searchBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Szukaj"), b -> toggleSearch())
            .dimensions(fx, py + 132, w3, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Sprawdź seed"), b -> verify())
            .dimensions(fx + w3 + 4, py + 132, w3, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Wróć"), b -> close())
            .dimensions(fx + 2 * (w3 + 4), py + 132, w3, 20).build());
    }

    private TextFieldWidget numField(int x, int y, int w, String name, String value, java.util.function.Consumer<String> onChange) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 18, Text.literal(name));
        f.setMaxLength(9);
        f.setTextPredicate(s -> s.matches("-?\\d*"));
        f.setText(value);
        f.setChangedListener(onChange::accept);
        addDrawableChild(f);
        return f;
    }

    @Override
    public void tick() {
        if (searchBtn != null) searchBtn.setMessage(Text.literal(running ? "Stop" : "Szukaj"));
    }

    @Override
    public void removed() {
        currentCancel.set(true);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    // ---------- logika ----------

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private void toggleSearch() {
        if (running) {
            currentCancel.set(true);
            return;
        }
        if (seedText.isBlank()) {
            msg("Wpisz seed świata.", Theme.ERR);
            return;
        }
        boolean[][] pat = new boolean[EasyFindScreen.gh][EasyFindScreen.gw];
        int bedrock = 0;
        for (int y = 0; y < pat.length; y++)
            for (int x = 0; x < pat[y].length; x++) {
                pat[y][x] = EasyFindScreen.cells[y][x];
                if (pat[y][x]) bedrock++;
            }
        if (bedrock == 0) {
            msg("Plansza jest pusta – namaluj wzór bedrocka w edytorze.", Theme.ERR);
            return;
        }

        final int cx = parseInt(xText, 0), cz = parseInt(zText, 0);
        final int radius = Math.max(1, Math.min(MAX_RADIUS, parseInt(radiusText, 5000)));
        final int w = pat[0].length, h = pat.length;
        final BedrockGen gen = new BedrockGen(BedrockGen.parseSeed(seedText), layer);

        results.clear();
        resCx = cx;
        resCz = cz;
        done.set(0);
        total = 2L * radius + 1;
        AtomicBoolean cancel = new AtomicBoolean(false);
        currentCancel = cancel;
        running = true;
        msg("Szukam...", Theme.MUTED);

        Thread t = new Thread(() -> {
            try {
                IntStream.rangeClosed(cz - radius, cz + radius).parallel().forEach(oz -> {
                    if (!cancel.get() && results.size() < MAX_HITS) {
                        for (int ox = cx - radius; ox <= cx + radius; ox++) {
                            if (gen.matches(pat, ox, oz)) {
                                results.add(new int[]{ox + w / 2, oz + h / 2});
                                if (results.size() >= MAX_HITS) break;
                            }
                        }
                    }
                    done.incrementAndGet();
                });
                if (cancel.get()) msg("Przerwano.", Theme.MUTED);
                else if (results.isEmpty()) msg("Nic nie znaleziono w tym promieniu. Sprawdź seed (przycisk obok) i warstwę.", Theme.ERR);
                else msg("Gotowe: " + results.size() + (results.size() >= MAX_HITS ? "+" : "") + " trafień.", Theme.OK);
            } catch (Throwable e) {
                msg("Błąd: " + e.getMessage(), Theme.ERR);
            } finally {
                running = false;
            }
        }, "EasyFind-search");
        t.setDaemon(true);
        t.start();
    }

    /** Porównuje obliczony bedrock z prawdziwym blokami wokół gracza (działa też na serwerze). */
    private void verify() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            msg("Wejdź na świat, żeby sprawdzić seed.", Theme.ERR);
            return;
        }
        if (seedText.isBlank()) {
            msg("Wpisz seed świata.", Theme.ERR);
            return;
        }
        BedrockGen gen = new BedrockGen(BedrockGen.parseSeed(seedText), layer);
        int y = BedrockGen.layerY(layer);
        BlockPos p = mc.player.getBlockPos();
        int ok = 0, all = 0;
        for (int dx = -8; dx < 8; dx++) {
            for (int dz = -8; dz < 8; dz++) {
                int x = p.getX() + dx, z = p.getZ() + dz;
                boolean actual = mc.world.getBlockState(new BlockPos(x, y, z)).isOf(Blocks.BEDROCK);
                if (actual == gen.isBedrock(x, z)) ok++;
                all++;
            }
        }
        if (ok >= all - 2) msg("Seed OK: zgodność " + ok + "/" + all + " przy Twojej pozycji.", Theme.OK);
        else msg("Zgodność tylko " + ok + "/" + all + ": zły seed, wymiar albo warstwa.", Theme.ERR);
    }

    // ---------- rysowanie ----------

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        Theme.panel(ctx, px, py, px + W, py + H);
        ctx.fill(px + 1, py + 1, px + W - 1, py + 4, Theme.ACCENT);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int fx = px + 10;
        ctx.drawText(textRenderer, Text.literal("Szukaj koordynatów po bedrocku").formatted(Formatting.BOLD), fx, py + 12, Theme.ACCENT, true);
        ctx.drawText(textRenderer, "Seed świata", fx, py + 29, Theme.TEXT, false);
        ctx.drawText(textRenderer, "Środek szukania (X / Z) i promień", fx, py + 94, Theme.TEXT, false);

        int y = py + 160;
        if (running) {
            long d = Math.min(done.get(), total);
            ctx.drawText(textRenderer, "Postęp: " + (100 * d / Math.max(1, total)) + "%", fx, y, Theme.MUTED, false);
        } else {
            ctx.drawText(textRenderer, textRenderer.trimToWidth(message, W - 20), fx, y, messageColor, false);
        }

        List<int[]> sorted = new ArrayList<>(results);
        sorted.sort(Comparator.comparingDouble(r -> Math.hypot(r[0] - resCx, r[1] - resCz)));
        int line = y + 14;
        for (int i = 0; i < Math.min(sorted.size(), 7); i++) {
            int[] r = sorted.get(i);
            int dist = (int) Math.hypot(r[0] - resCx, r[1] - resCz);
            ctx.drawText(textRenderer, (i + 1) + ")  X: " + r[0] + "   Z: " + r[1] + "   (" + dist + " bl. od środka)", fx, line, Theme.TEXT, false);
            line += 11;
        }
        if (sorted.isEmpty() && !running) {
            ctx.drawText(textRenderer, "Podaje środek wzoru. Wzór patrzysz z góry (północ u góry).", fx, line, Theme.MUTED, false);
        }
    }
}
