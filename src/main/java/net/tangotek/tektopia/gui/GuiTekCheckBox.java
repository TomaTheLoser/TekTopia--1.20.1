package net.tangotek.tektopia.gui;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Texture-based check box; the checked/unchecked sprites live in the GUI texture. */
public class GuiTekCheckBox extends AbstractWidget {
    private boolean checked;
    private final ResourceLocation texture;
    private final int checkedU;
    private final int checkedV;
    private final int uncheckedU;
    private final int uncheckedV;
    private final Consumer<GuiTekCheckBox> onToggle;

    public GuiTekCheckBox(int x, int y, int w, int h, boolean checked, int checkedU, int checkedV,
                          int uncheckedU, int uncheckedV, ResourceLocation texture, Consumer<GuiTekCheckBox> onToggle) {
        super(x, y, w, h, Component.empty());
        this.checked = checked;
        this.checkedU = checkedU;
        this.checkedV = checkedV;
        this.uncheckedU = uncheckedU;
        this.uncheckedV = uncheckedV;
        this.texture = texture;
        this.onToggle = onToggle;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (this.checked) {
            g.blit(this.texture, this.getX(), this.getY(), this.checkedU, this.checkedV, this.width, this.height);
        } else {
            g.blit(this.texture, this.getX(), this.getY(), this.uncheckedU, this.uncheckedV, this.width, this.height);
        }
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        this.checked = !this.checked;
        this.onToggle.accept(this);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE, Component.translatable("gui.narrate.checkbox"));
    }

    public boolean isChecked() {
        return this.checked;
    }

    public void setChecked(boolean checked) {
        this.checked = checked;
    }
}
