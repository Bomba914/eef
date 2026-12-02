package com.easyfind;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public class EasyFindSettingsScreen extends Screen {
    private static final int W = 260, H = 150;

    private final Screen parent;
    private TextFieldWidget field;
    private String status = "";
    private int statusColor = Theme.MUTED;
    private int px, py;

    public EasyFindSettingsScreen(Screen parent) {
        super(Text.literal("EasyFind – ustawienia"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        px = (width - W) / 2;
        py = (height - H) / 2;

        field = new TextFieldWidget(textRenderer, px + 22, py + 52, W - 36, 18, Text.literal("Komenda"));
        field.setMaxLength(32);
        field.setText(EasyFindConfig.get().command);
        field.setPlaceholder(Text.literal("nazwa komendy"));
        field.setChangedListener(s -> status = "");
        addDrawableChild(field);
        setInitialFocus(field);

        int bw = (W - 16 - 8) / 3;
        addDrawableChild(ButtonWidget.builder(Text.literal("Zapisz"), b -> save())
            .dimensions(px + 8, py + H - 28, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Domyślna"), b -> field.setText("easyfind"))
            .dimensions(px + 8 + bw + 4, py + H - 28, bw, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Wróć"), b -> close())
            .dimensions(px + 8 + 2 * (bw + 4), py + H - 28, bw, 20).build());
    }

    private void save() {
        String v = field.getText().trim().toLowerCase();
        if (!EasyFindConfig.isValidCommand(v)) {
            status = "Dozwolone: a-z, 0-9, _ (1–32 znaków)";
            statusColor = Theme.ERR;
            return;
        }
        EasyFindConfig cfg = EasyFindConfig.get();
        cfg.command = v;
        cfg.save();
        status = "Zapisano! Zadziała po ponownym wejściu na świat/serwer.";
        statusColor = Theme.OK;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        Theme.panel(ctx, px, py, px + W, py + H);
        ctx.fill(px + 1, py + 1, px + W - 1, py + 4, Theme.ACCENT);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawText(textRenderer, Text.literal("Ustawienia").formatted(Formatting.BOLD), px + 10, py + 12, Theme.ACCENT, true);
        ctx.drawText(textRenderer, "Komenda otwierająca edytor:", px + 10, py + 38, Theme.TEXT, false);
        ctx.drawText(textRenderer, "/", px + 12, py + 57, Theme.MUTED, false);

        String typed = field.getText().trim().toLowerCase();
        boolean valid = EasyFindConfig.isValidCommand(typed);
        ctx.drawText(textRenderer, valid ? "Wpiszesz w czacie: /" + typed : "Niepoprawna nazwa komendy",
            px + 10, py + 78, valid ? Theme.MUTED : Theme.ERR, false);
        if (!status.isEmpty()) {
            ctx.drawText(textRenderer, textRenderer.trimToWidth(status, W - 20), px + 10, py + 92, statusColor, false);
        }
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
