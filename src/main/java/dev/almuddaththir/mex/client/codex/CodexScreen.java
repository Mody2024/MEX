package dev.almuddaththir.mex.client.codex;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.almuddaththir.mex.client.render.WeaponPreviewRenderer;
import dev.almuddaththir.mex.codex.CodexCategory;
import dev.almuddaththir.mex.codex.CodexEntry;
import dev.almuddaththir.mex.codex.CodexProgress;
import dev.almuddaththir.mex.codex.CodexRegistry;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.math.MathHelper;

/**
 * The MEX Codex: a discovery browser with category tabs, an entry list, entry text,
 * a completion summary, and a rotating 3D preview of the focused artwork.
 *
 * <p>Client-side only. Progress data is read from the player's persistent data,
 * which the server keeps authoritative.</p>
 */
public class CodexScreen extends Screen {
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 190;
    private CodexCategory category = CodexCategory.WEAPONS;
    private int selected = 0;
    private float rotation = 0.0F;
    private long lastFrame = 0L;

    public CodexScreen() {
        super(new TranslationTextComponent("gui.mex.codex.title"));
    }

    @Override
    protected void init() {
        this.buttons.clear();
        this.children.clear();
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        int tabWidth = PANEL_WIDTH / CodexCategory.values().length;
        CodexCategory[] categories = CodexCategory.values();
        for (int i = 0; i < categories.length; i++) {
            CodexCategory cat = categories[i];
            this.addButton(new Button(left + i * tabWidth, top - 20, tabWidth - 2, 18,
                new TranslationTextComponent(cat.getTranslationKey()).mergeStyle(TextFormatting.WHITE),
                b -> {
                    this.category = cat;
                    this.selected = 0;
                }));
        }
        this.addButton(new Button(left + PANEL_WIDTH - 62, top + PANEL_HEIGHT + 4, 60, 18,
            new TranslationTextComponent("gui.done"), b -> this.closeScreen()));
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(matrices);
        long now = System.currentTimeMillis();
        if (lastFrame != 0L) {
            rotation += MathHelper.clamp((now - lastFrame) / 1000.0F, 0.0F, 0.1F) * 42.0F;
        }
        lastFrame = now;
        if (rotation > 360.0F) {
            rotation -= 360.0F;
        }

        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        fill(matrices, left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xE0101318);
        fill(matrices, left, top, left + PANEL_WIDTH, top + 16, 0xFF243040);

        PlayerEntity player = MineClient.player();
        CodexProgress progress = player == null ? new CodexProgress() : CodexProgress.get(player);
        List<CodexEntry> entries = CodexRegistry.byCategory(category);

        this.font.drawString(matrices, this.title.getString(), left + 6, top + 4, 0xFFFFFF);
        String progressText = progress.getUnlocked().size() + "/" + CodexRegistry.size()
            + " (" + progress.percentComplete() + "%)";
        this.font.drawString(matrices, progressText,
            left + PANEL_WIDTH - 8 - this.font.getStringWidth(progressText), top + 4, 0x7FE0C0);

        if (entries.isEmpty()) {
            this.font.drawString(matrices, "No entries", left + 10, top + 30, 0x888888);
            super.render(matrices, mouseX, mouseY, partialTicks);
            return;
        }
        selected = MathHelper.clamp(selected, 0, entries.size() - 1);

        int listLeft = left + 6;
        int listTop = top + 22;
        for (int i = 0; i < entries.size() && i < 8; i++) {
            CodexEntry entry = entries.get(i);
            boolean unlocked = progress.isUnlocked(entry.getId());
            int color = i == selected ? 0xFF3E5A78 : 0x00000000;
            if (color != 0) {
                fill(matrices, listLeft - 2, listTop + i * 18 - 2, listLeft + 120,
                    listTop + i * 18 + 14, color);
            }
            String name = unlocked ? entry.getTitle().getString()
                : TextFormatting.OBFUSCATED + "????????";
            this.font.drawString(matrices, name, listLeft + 2, listTop + i * 18,
                unlocked ? 0xFFE0E0 : 0xFF606060);
        }

        CodexEntry current = entries.get(selected);
        boolean unlocked = progress.isUnlocked(current.getId());
        int previewX = left + 210;
        int previewY = top + 78;
        if (unlocked) {
            WeaponPreviewRenderer.drawRotatingItem(this, current.getIcon(),
                previewX, previewY, 46.0F, rotation, 22.0F, partialTicks);
            int textX = left + 132;
            int textY = top + 30;
            this.font.drawString(matrices, current.getTitle().getString(), textX, textY, 0xFFD080);
            this.font.func_238422_b_(matrices, current.getBody().func_241878_f(), textX, textY + 14, 0xDDDDDD);
        } else {
            this.font.drawString(matrices, "Locked", previewX - 24, previewY, 0x888888);
            this.font.func_238422_b_(matrices, current.getHint().func_241878_f(), left + 132, top + 34, 0xAAAAAA);
        }

        super.render(matrices, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = (this.width - PANEL_WIDTH) / 2;
        int top = (this.height - PANEL_HEIGHT) / 2;
        List<CodexEntry> entries = CodexRegistry.byCategory(category);
        for (int i = 0; i < entries.size() && i < 8; i++) {
            int y = top + 22 + i * 18;
            if (mouseX >= left + 4 && mouseX <= left + 126 && mouseY >= y - 2 && mouseY <= y + 14) {
                this.selected = i;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Tiny wrapper so the screen compiles without a static import clash. */
    private static final class MineClient {
        static PlayerEntity player() {
            return Minecraft.getInstance().player;
        }
    }
}
