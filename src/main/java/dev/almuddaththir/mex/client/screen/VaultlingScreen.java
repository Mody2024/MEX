package dev.almuddaththir.mex.client.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.almuddaththir.mex.container.VaultlingContainer;
import dev.almuddaththir.mex.net.MexNetwork;
import dev.almuddaththir.mex.net.VaultlingCommandMessage;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Vaultling storage GUI: a 4-row vault panel plus the player inventory. */
public class VaultlingScreen extends ContainerScreen<VaultlingContainer> {
    private static final ResourceLocation TEXTURE =
        new ResourceLocation("mex", "textures/gui/vaultling.png");

    public VaultlingScreen(VaultlingContainer container, PlayerInventory inventory, ITextComponent title) {
        super(container, inventory, new TranslationTextComponent("container.mex.vaultling"));
        this.xSize = 278;
        this.ySize = 190;
        this.playerInventoryTitleY = this.ySize - 94;
    }

    @Override
    protected void init() {
        super.init();
        int x = this.guiLeft + 184;
        int y = this.guiTop + 30;
        this.addButton(new Button(x, y, 86, 20,
            new TranslationTextComponent("gui.mex.vaultling.follow"),
            button -> sendCommand(VaultlingCommandMessage.FOLLOW)));
        this.addButton(new Button(x, y + 26, 86, 20,
            new TranslationTextComponent("gui.mex.vaultling.stay"),
            button -> sendCommand(VaultlingCommandMessage.STAY)));
        this.addButton(new Button(x, y + 52, 86, 20,
            new TranslationTextComponent("gui.mex.vaultling.home"),
            button -> sendCommand(VaultlingCommandMessage.HOME)));
    }

    private void sendCommand(int action) {
        MexNetwork.CHANNEL.sendToServer(
            new VaultlingCommandMessage(this.container.getVaultlingEntityId(), action));
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(MatrixStack matrices, float partialTicks,
                                                   int mouseX, int mouseY) {
        int left = (this.width - this.xSize) / 2;
        int top = (this.height - this.ySize) / 2;
        fill(matrices, left, top, left + this.xSize, top + this.ySize, 0xFF1B2733);
        fill(matrices, left + 180, top + 18, left + this.xSize - 5, top + 105, 0xFF23374A);
        fill(matrices, left + 3, top + 3, left + this.xSize - 3, top + 82, 0xFF23374A);
        for (net.minecraft.inventory.container.Slot slot : this.container.inventorySlots) {
            int x = left + slot.xPos;
            int y = top + slot.yPos;
            fill(matrices, x - 1, y - 1, x + 17, y + 17, 0xFF12202B);
            fill(matrices, x, y, x + 16, y + 16, 0xFF2E4A61);
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(MatrixStack matrices, int mouseX, int mouseY) {
        this.font.drawString(matrices, this.title.getString(), 8, 6, 0xFFB8E0F0);
        this.font.drawString(matrices, new TranslationTextComponent("gui.mex.vaultling.commands").getString(), 184, 14, 0xFFB8E0F0);
        this.font.drawString(matrices, this.playerInventory.getDisplayName().getString(),
            8, this.playerInventoryTitleY, 0xFF9AB8CC);
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(matrices);
        super.render(matrices, mouseX, mouseY, partialTicks);
    }
}
