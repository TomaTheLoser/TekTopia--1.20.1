package net.tangotek.tektopia.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.item.Item;
import net.tangotek.tektopia.ModItems;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Tektopia;
import net.tangotek.tektopia.VillagerRole;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Villager inspect screen: health/hunger/happy/intelligence bars, skills, inventory. */
public class GuiVillager extends AbstractContainerScreen<ContainerVillager> {
    private static final ResourceLocation TEX = new ResourceLocation(Tektopia.MODID, "textures/gui/container/villager_main.png");
    private static final int TEXT_COLOR = 0x404040;

    private record Hover(int x, int y, int w, int h, Component text) {
    }

    private final EntityVillagerTek villager;
    private final List<Hover> hovers = new ArrayList<>();

    public GuiVillager(ContainerVillager menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.villager = menu.getVillager();
        this.imageWidth = 178;
        this.imageHeight = 157;
    }

    static ItemStack tokenStack(ProfessionType pt) {
        RegistryObject<Item> token = ModItems.PROFESSION_TOKENS.get(pt);
        return token != null ? new ItemStack(token.get()) : ItemStack.EMPTY;
    }

    static Component professionName(ProfessionType pt) {
        return Component.translatable("item." + Tektopia.MODID + ".prof_" + pt.name);
    }

    @Override
    protected void init() {
        super.init();
        if (this.villager == null) {
            this.onClose();
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.villager == null || !this.villager.isAlive()) {
            this.onClose();
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (this.villager != null && this.villager.isRole(VillagerRole.VILLAGER) && this.isHovering(43, 0, 28, 29, mx, my)) {
            this.minecraft.setScreen(new GuiVillagerAI(this.menu, this.villager));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        this.hovers.clear();
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partial);
        this.renderTooltip(g, mouseX, mouseY);
        for (Hover h : this.hovers) {
            int x = this.leftPos + h.x;
            int y = this.topPos + h.y;
            if (mouseX >= x && mouseX < x + h.w && mouseY >= y && mouseY < y + h.h) {
                g.renderTooltip(this.font, h.text, mouseX, mouseY);
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        g.blit(TEX, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        if (this.villager == null) {
            return;
        }
        ProfessionType prof = this.villager.getProfessionType();
        g.renderItem(tokenStack(prof), 20, 10);
        g.renderItem(tokenStack(prof), 5, 34);
        this.hovers.add(new Hover(5, 34, 16, 16, professionName(prof)));

        g.drawString(this.font, this.villager.getDisplayName(), 27, 39, TEXT_COLOR, false);
        this.drawStat(g, "ui.villager.health", 185, 29, 2, 52, this.villager.getHealth(), this.villager.getMaxHealth());
        this.drawStat(g, "ui.villager.hunger", 196, 29, 6, 63, this.villager.getHunger(), this.villager.getMaxHunger());
        this.drawStat(g, "ui.villager.happy", 207, 29, 4, 74, this.villager.getHappy(), this.villager.getMaxHappy());
        this.drawStat(g, "ui.villager.intelligence", 218, 29, 0, 85, this.villager.getIntelligence(), this.villager.getMaxIntelligence());
        this.drawProfessions(g);
    }

    private void drawProfessions(GuiGraphics g) {
        List<ProfessionType> skills = new ArrayList<>();
        for (ProfessionType pt : ProfessionType.values()) {
            if (this.villager.getSkill(pt) > 0 && pt.canCopy) {
                skills.add(pt);
            }
        }
        // highest first (stable for ties, like the original sort + reverse)
        skills.sort(Comparator.comparingInt((ProfessionType pt) -> this.villager.getSkill(pt)).reversed());
        this.drawProfession(g, skills, 0, 110, 55);
        this.drawProfession(g, skills, 1, 110, 73);
        this.drawProfession(g, skills, 2, 145, 55);
        this.drawProfession(g, skills, 3, 145, 73);
    }

    private void drawProfession(GuiGraphics g, List<ProfessionType> skills, int index, int x, int y) {
        if (index >= skills.size()) {
            return;
        }
        ProfessionType pt = skills.get(index);
        int level = this.villager.getSkill(pt);
        g.renderItem(tokenStack(pt), x, y);
        int color = 0xFFFFFF;
        if (this.villager.getBlessed() > 0 && pt == this.villager.getProfessionType()) {
            color = DyeColor.LIME.getTextColor();
        }
        String s = String.valueOf(level);
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 200.0F);
        g.drawString(this.font, s, x + 12 + 19 - 2 - this.font.width(s), y - 5 + 6 + 3, color, true);
        g.pose().popPose();
        this.hovers.add(new Hover(x, y, 16, 16, professionName(pt)));
    }

    private void drawStat(GuiGraphics g, String name, int iconU, int iconV, int colorIndex, int y, float value, float max) {
        g.blit(TEX, 8, y, iconU, iconV, 11, 9);
        this.hovers.add(new Hover(8, y, 11, 9, Component.translatable(name)));
        int barV = 53 + colorIndex * 5 * 2;
        g.blit(TEX, 24, y + 2, 182, barV, 67, 5);
        int filled = max > 0.0F ? (int) (value / max * 67.0F) : 0;
        if (filled > 0) {
            g.blit(TEX, 24, y + 2, 182, barV + 5, Math.min(filled, 67), 5);
        }
        g.drawString(this.font, String.valueOf((int) value), 93, y + 1, TEXT_COLOR, false);
    }
}
