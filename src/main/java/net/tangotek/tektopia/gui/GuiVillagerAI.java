package net.tangotek.tektopia.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import net.tangotek.tektopia.ModNetwork;
import net.tangotek.tektopia.Tektopia;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.network.PacketAIFilter;

/** Per-villager AI settings: a scrollable list of check boxes, one per AI filter. */
public class GuiVillagerAI extends Screen {
    private static final ResourceLocation TEX = new ResourceLocation(Tektopia.MODID, "textures/gui/container/villager_ai.png");
    private static final int W = 178;
    private static final int H = 157;
    private static final int ROWS = 10;
    private static final int TEXT_COLOR = 0x404040;

    private final ContainerVillager menu;
    private final EntityVillagerTek villager;
    private final List<String> aiFilters;
    private final List<GuiTekCheckBox> boxes = new ArrayList<>();
    private int guiLeft;
    private int guiTop;
    private float currentScroll = 0.0F;
    private int scrollIndex = 0;
    private boolean isScrolling = false;
    /** Toggles sent but not yet echoed back by the server: filter -> {value, sentAtMillis}. */
    private final Map<String, long[]> pending = new HashMap<>();

    public GuiVillagerAI(ContainerVillager menu, EntityVillagerTek villager) {
        super(Component.empty());
        this.menu = menu;
        this.villager = villager;
        this.aiFilters = new ArrayList<>(villager.getAIFilters());
        Collections.sort(this.aiFilters);
    }

    @Override
    protected void init() {
        this.guiLeft = (this.width - W) / 2;
        this.guiTop = (this.height - H) / 2;
        this.boxes.clear();
        for (int row = 0; row < ROWS; row++) {
            final int r = row;
            GuiTekCheckBox box = new GuiTekCheckBox(this.guiLeft + 8, this.guiTop + 11 * row + 39, 10, 10, true,
                    190, 57, 180, 57, TEX, b -> this.onToggle(r, b));
            this.boxes.add(box);
            this.addRenderableWidget(box);
        }
        this.updateChecks();
    }

    private void onToggle(int row, GuiTekCheckBox box) {
        int index = row + this.scrollIndex;
        if (index < this.aiFilters.size()) {
            String filter = this.aiFilters.get(index);
            this.pending.put(filter, new long[] {box.isChecked() ? 1L : 0L, System.currentTimeMillis()});
            ModNetwork.CHANNEL.sendToServer(new PacketAIFilter(this.villager, filter, box.isChecked()));
        }
    }

    private boolean needsScrollBar() {
        return this.aiFilters.size() > ROWS;
    }

    private void scrollTo(float scroll) {
        this.scrollIndex = Math.max(0, (int) ((this.aiFilters.size() - ROWS) * scroll));
    }

    private void updateChecks() {
        for (int row = 0; row < this.boxes.size(); row++) {
            GuiTekCheckBox box = this.boxes.get(row);
            int index = row + this.scrollIndex;
            if (index < this.aiFilters.size()) {
                box.visible = true;
                String filter = this.aiFilters.get(index);
                boolean actual = this.villager.isAIFilterEnabled(filter);
                long[] sent = this.pending.get(filter);
                if (sent != null && (actual == (sent[0] == 1L) || System.currentTimeMillis() - sent[1] > 1000L)) {
                    this.pending.remove(filter);
                    sent = null;
                }
                box.setChecked(sent != null ? sent[0] == 1L : actual);
            } else {
                box.visible = false;
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.villager.isAlive()) {
            this.onClose();
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (this.needsScrollBar()) {
            int steps = this.aiFilters.size() - ROWS;
            int dir = delta > 0 ? 1 : (delta < 0 ? -1 : 0);
            this.currentScroll = Mth.clamp(this.currentScroll - (float) dir / (float) steps, 0.0F, 1.0F);
            this.scrollTo(this.currentScroll);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    private boolean overScrollBar(double mx, double my) {
        int k = this.guiLeft + 160;
        int l = this.guiTop + 39;
        return mx >= k && my >= l && mx < k + 14 && my < l + 112;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && mx >= this.guiLeft + 14 && mx < this.guiLeft + 14 + 28
                && my >= this.guiTop && my < this.guiTop + 29) {
            this.minecraft.setScreen(new GuiVillager(this.menu, this.minecraft.player.getInventory(), this.villager.getDisplayName()));
            return true;
        }
        if (button == 0 && this.overScrollBar(mx, my)) {
            this.isScrolling = this.needsScrollBar();
            this.dragScroll(my);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (this.isScrolling) {
            this.dragScroll(my);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        this.isScrolling = false;
        return super.mouseReleased(mx, my, button);
    }

    private void dragScroll(double my) {
        if (!this.isScrolling) {
            return;
        }
        int l = this.guiTop + 39;
        this.currentScroll = Mth.clamp(((float) (my - l) - 7.5F) / (112.0F - 15.0F), 0.0F, 1.0F);
        this.scrollTo(this.currentScroll);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        this.renderBackground(g);
        g.blit(TEX, this.guiLeft, this.guiTop, 0, 0, W, H);
        int scrollTop = this.guiTop + 39;
        g.blit(TEX, this.guiLeft + 160, scrollTop + (int) ((112 - 17) * this.currentScroll),
                180 + (this.needsScrollBar() ? 0 : 12), 38, 12, 15);

        this.updateChecks();
        super.render(g, mouseX, mouseY, partial);

        ItemStack tab = GuiVillager.tokenStack(this.villager.getProfessionType());
        g.renderItem(tab, this.guiLeft + 20, this.guiTop + 10);
        for (int i = 0; i < ROWS; i++) {
            int index = this.scrollIndex + i;
            if (index < this.aiFilters.size()) {
                Component label = Component.translatable("ai.filter." + this.aiFilters.get(index));
                g.drawString(this.font, label, this.guiLeft + 20, this.guiTop + 40 + i * 11, TEXT_COLOR, false);
            }
        }
    }

    @Override
    public void onClose() {
        // Closes the villager menu on both sides, then returns to the game.
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.closeContainer();
        } else {
            super.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
