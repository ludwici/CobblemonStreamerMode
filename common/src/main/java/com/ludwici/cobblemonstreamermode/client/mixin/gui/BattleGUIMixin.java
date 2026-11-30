package com.ludwici.cobblemonstreamermode.client.mixin.gui;

import com.cobblemon.mod.common.client.gui.battle.BattleGUI;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleActionSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleMoveSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleSwitchPokemonSelection;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection;
import com.ludwici.cobblemonstreamermode.CobblemonStreamerMode;
import com.ludwici.cobblemonstreamermode.client.BattleManager;
import com.ludwici.cobblemonstreamermode.client.PollData;
import com.ludwici.cobblemonstreamermode.client.StreamerModeConfig;
import com.ludwici.cobblemonstreamermode.client.twitch.TwitchClientManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(BattleGUI.class)
public class BattleGUIMixin {
    private static final int PANEL_WIDTH = 196;
    private static final int PANEL_PADDING = 8;
    @Unique private static final int csm$CONTENT_PADDING = 16;
    @Unique private static final int csm$TITLE_Y = 16;
    @Unique private static final int csm$OPTIONS_Y = 32;
    @Unique private static final int csm$PROGRESS_BOTTOM = 18;
    @Unique private static final int csm$TIMER_GAP = 5;
    private static final int OPTION_HEIGHT = 14;
    @Unique private static final int csm$OPTION_WIDTH = 180;
    @Unique private static final int csm$OPTION_LEFT = 4;
    @Unique private static final int csm$WINNER_OPTION_LEFT = 0;
    @Unique private static final int csm$OPTION_GAP = 3;
    @Unique private static final int csm$OPTION_TEXT_PADDING = 12;
    private static final int PROGRESS_HEIGHT = 6;

    @Unique private static final ResourceLocation csm$PANEL_BACKGROUND = CobblemonStreamerMode.id("textures/gui/vote/bg.png");
    @Unique private static final ResourceLocation csm$OPTION_BACKGROUND = CobblemonStreamerMode.id("textures/gui/vote/option.png");
    @Unique private static final int csm$BACKGROUND_HEIGHT = 146;
    @Unique private static final int csm$BACKGROUND_BORDER_HEIGHT = 18;

    @Unique private boolean csm$positionInitialized;
    @Unique private boolean csm$customPosition;
    @Unique private boolean csm$dragging;
    @Unique private boolean csm$dragMoved;
    @Unique private int csm$panelX;
    @Unique private int csm$panelY;
    @Unique private double csm$dragOffsetX;
    @Unique private double csm$dragOffsetY;

    @Inject(method = "render", at = @At("TAIL"))
    private void renderPoll(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        PollData.Snapshot snapshot = BattleManager.INSTANCE.getPollSnapshot();
        if (snapshot == null) {
            csm$finishDrag();
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        int panelHeight = csm$getPanelHeight(snapshot);
        csm$ensurePosition(minecraft, panelHeight);
        if (csm$dragging) {
            csm$updateDrag(mouseX, mouseY, minecraft, panelHeight);
            if (GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS) {
                csm$finishDrag();
            }
        }
        int x = csm$panelX;
        int y = csm$panelY;

        csm$renderPanelBackground(graphics, x, y, panelHeight);

        graphics.drawCenteredString(minecraft.font, snapshot.title(), x + PANEL_WIDTH / 2, y + csm$TITLE_Y, 0xFFFFFFFF);

        int optionY = y + csm$OPTIONS_Y;
        for (PollData.OptionView option : snapshot.options()) {
            int optionX = x + (option.winner() ? csm$WINNER_OPTION_LEFT : csm$OPTION_LEFT);
            csm$renderOption(graphics, minecraft, option, optionX, optionY);
            optionY += OPTION_HEIGHT + csm$OPTION_GAP;
        }

        Component timerLine = snapshot.finished()
                ? Component.translatable("cobblemonstreamermode.poll.action_in", snapshot.secondsRemaining())
                : Component.translatable("cobblemonstreamermode.poll.voting_ends_in", snapshot.secondsRemaining());
        int progressX = x + csm$CONTENT_PADDING;
        int progressY = y + panelHeight - csm$PROGRESS_BOTTOM - PROGRESS_HEIGHT;
        int progressWidth = PANEL_WIDTH - csm$CONTENT_PADDING * 2;
        int timerY = progressY - minecraft.font.lineHeight - csm$TIMER_GAP;
        graphics.drawCenteredString(minecraft.font, timerLine, x + PANEL_WIDTH / 2, timerY, 0xFFFFFFFF);

        graphics.fill(progressX, progressY, progressX + progressWidth, progressY + PROGRESS_HEIGHT, 0xFF252734);
        graphics.fill(progressX, progressY, progressX + progressWidth, progressY + 1, 0x30FFFFFF);
        int filledWidth = Math.round(progressWidth * snapshot.progress());
        if (filledWidth > 0) {
            graphics.fill(progressX, progressY, progressX + filledWidth, progressY + PROGRESS_HEIGHT, progressColor(snapshot.progress()));
        }
    }

    @Unique
    private static void csm$renderOption(GuiGraphics graphics, Minecraft minecraft, PollData.OptionView option, int x, int y) {
        int color = option.color() == PollData.Option.DEFAULT_COLOR ? 0xFFFFFF : option.color();
        float red = ((color >> 16) & 0xFF) / 255F;
        float green = ((color >> 8) & 0xFF) / 255F;
        float blue = (color & 0xFF) / 255F;
        int textureY = option.winner() ? OPTION_HEIGHT : 0;

        graphics.setColor(red, green, blue, 1F);
        try {
            graphics.blit(csm$OPTION_BACKGROUND, x, y, 0F, textureY, csm$OPTION_WIDTH, OPTION_HEIGHT, csm$OPTION_WIDTH, OPTION_HEIGHT * 2);
        } finally {
            graphics.setColor(1F, 1F, 1F, 1F);
        }

        int textY = y + (OPTION_HEIGHT - minecraft.font.lineHeight + 1) / 2;
        String percentage = option.percentage() + "%";
        int percentageX = x + csm$OPTION_WIDTH - 6 - minecraft.font.width(percentage);
        int labelX = x + csm$OPTION_TEXT_PADDING;
        int labelWidth = percentageX - labelX - 6;
        String label = option.number() + ". " + option.label();
        if (minecraft.font.width(label) > labelWidth) {
            label = minecraft.font.plainSubstrByWidth(label, labelWidth - minecraft.font.width("...")) + "...";
        }
        graphics.drawString(minecraft.font, label, labelX, textY, 0xFFFFFFFF, true);
        graphics.drawString(minecraft.font, percentage, percentageX, textY, 0xFFFFFFFF, true);
    }

    @Unique
    private static void csm$renderPanelBackground(GuiGraphics graphics, int x, int y, int panelHeight) {
        int border = csm$BACKGROUND_BORDER_HEIGHT;
        int textureMiddleHeight = csm$BACKGROUND_HEIGHT - border * 2;
        int panelMiddleHeight = panelHeight - border * 2;

        graphics.blit(csm$PANEL_BACKGROUND, x, y, PANEL_WIDTH, border, 0F, 0F, PANEL_WIDTH, border, PANEL_WIDTH, csm$BACKGROUND_HEIGHT);
        graphics.blit(csm$PANEL_BACKGROUND, x, y + border, PANEL_WIDTH, panelMiddleHeight, 0F, border, PANEL_WIDTH, textureMiddleHeight, PANEL_WIDTH, csm$BACKGROUND_HEIGHT);
        graphics.blit(csm$PANEL_BACKGROUND, x, y + panelHeight - border, PANEL_WIDTH, border, 0F, csm$BACKGROUND_HEIGHT - border, PANEL_WIDTH, border, PANEL_WIDTH, csm$BACKGROUND_HEIGHT);
    }

    @Unique
    private static int csm$getPanelHeight(PollData.Snapshot snapshot) {
        return 62 + snapshot.options().size() * (OPTION_HEIGHT + csm$OPTION_GAP) + PANEL_PADDING * 2;
    }

    @Unique
    private void csm$ensurePosition(Minecraft minecraft, int panelHeight) {
        if (!csm$positionInitialized) {
            StreamerModeConfig.PollPanelPosition position = StreamerModeConfig.INSTANCE.getPollPanelPosition();
            if (position != null) {
                csm$panelX = position.x();
                csm$panelY = position.y();
                csm$customPosition = true;
            }
            csm$positionInitialized = true;
        }
        if (!csm$customPosition) {
            csm$panelX = minecraft.getWindow().getGuiScaledWidth() - PANEL_WIDTH - 12;
            csm$panelY = Math.max(12, (minecraft.getWindow().getGuiScaledHeight() - panelHeight) / 2);
        }
        csm$panelX = Math.clamp(csm$panelX, 0, Math.max(0, minecraft.getWindow().getGuiScaledWidth() - PANEL_WIDTH));
        csm$panelY = Math.clamp(csm$panelY, 0, Math.max(0, minecraft.getWindow().getGuiScaledHeight() - panelHeight));
    }

    @Unique
    private void csm$updateDrag(double mouseX, double mouseY, Minecraft minecraft, int panelHeight) {
        int nextX = Math.clamp((int) Math.round(mouseX - csm$dragOffsetX), 0, Math.max(0, minecraft.getWindow().getGuiScaledWidth() - PANEL_WIDTH));
        int nextY = Math.clamp((int) Math.round(mouseY - csm$dragOffsetY), 0, Math.max(0, minecraft.getWindow().getGuiScaledHeight() - panelHeight));
        if (nextX != csm$panelX || nextY != csm$panelY) {
            csm$dragMoved = true;
        }
        csm$panelX = nextX;
        csm$panelY = nextY;
    }

    @Unique
    private void csm$finishDrag() {
        if (csm$dragging) {
            csm$dragging = false;
            if (csm$dragMoved) {
                csm$customPosition = true;
                StreamerModeConfig.INSTANCE.setPollPanelPosition(csm$panelX, csm$panelY);
            }
        }
    }

    private static int progressColor(float progress) {
        float clamped = Math.clamp(progress, 0F, 1F);
        int red = Math.round(255F * (1F - clamped));
        int green = Math.round(210F * clamped + 45F * (1F - clamped));
        return 0xFF000000 | (red << 16) | (green << 8);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void blockManualBattleChoice(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        PollData.Snapshot snapshot = BattleManager.INSTANCE.getPollSnapshot();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && snapshot != null) {
            Minecraft minecraft = Minecraft.getInstance();
            int panelHeight = csm$getPanelHeight(snapshot);
            csm$ensurePosition(minecraft, panelHeight);
            if (mouseX >= csm$panelX && mouseX < csm$panelX + PANEL_WIDTH && mouseY >= csm$panelY && mouseY < csm$panelY + panelHeight) {
                csm$dragOffsetX = mouseX - csm$panelX;
                csm$dragOffsetY = mouseY - csm$panelY;
                csm$dragging = true;
                csm$dragMoved = false;
                cir.setReturnValue(true);
                return;
            }
        }
        if (BattleManager.INSTANCE.isPollBlockingInput()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void dragPoll(double mouseX, double mouseY, int button, double deltaX, double deltaY, CallbackInfoReturnable<Boolean> cir) {
        if (csm$dragging && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            PollData.Snapshot snapshot = BattleManager.INSTANCE.getPollSnapshot();
            if (snapshot != null) {
                csm$updateDrag(mouseX, mouseY, Minecraft.getInstance(), csm$getPanelHeight(snapshot));
            }
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "onClose", at = @At("HEAD"))
    private void savePollPositionOnClose(CallbackInfo ci) {
        csm$finishDrag();
    }

    @Inject(method = "changeActionSelection", at = @At("TAIL"))
    private void changeAction(BattleActionSelection newSelection, CallbackInfo ci) {
        if (newSelection == null || !StreamerModeConfig.INSTANCE.isStreamerModeEnabled()) {
            BattleManager.INSTANCE.cancelPoll();
            return;
        }
        if (!TwitchClientManager.INSTANCE.isRunning()) {
            return;
        }

        PollData.Actions action = PollData.Actions.toAction(newSelection);
        switch (action) {
            case MOVE -> startMovePoll((BattleMoveSelection) newSelection);
            case TARGET -> startTargetPoll((BattleTargetSelection) newSelection);
            case SWITCH_POKEMON -> startSwitchPoll((BattleSwitchPokemonSelection) newSelection);
            case GENERAL, FORFEIT -> BattleManager.INSTANCE.cancelPoll();
        }
    }

    private static void startMovePoll(BattleMoveSelection selection) {
        List<PollData.Option> options = new ArrayList<>();
        for (BattleMoveSelection.MoveTile tile : selection.getMoveTiles()) {
            if (!tile.getSelectable()) {
                continue;
            }

            String label = tile.getMoveTemplate().getDisplayName().getString();
            int typeColor = tile.getElementalType().getHue();
            double clickX = tile.getX() + 1D;
            double clickY = tile.getY() + 1D;
            options.add(new PollData.Option(label, typeColor, () -> selection.mousePrimaryClicked(clickX, clickY)));
        }

        BattleManager.INSTANCE.startPoll(PollData.Actions.MOVE, Component.translatable("cobblemonstreamermode.poll.move").getString(), options);
    }

    private static void startTargetPoll(BattleTargetSelection selection) {
        List<PollData.Option> options = new ArrayList<>();
        for (BattleTargetSelection.TargetTile tile : selection.getTargetTiles()) {
            if (!tile.getSelectable()) {
                continue;
            }

            String label = tile.getTarget().getBattlePokemon() == null ? tile.getTarget().getPNX() : tile.getTarget().getBattlePokemon().getDisplayName().getString();
            double clickX = tile.getX() + 1D;
            double clickY = tile.getY() + 1D;
            options.add(new PollData.Option(label, () -> selection.mousePrimaryClicked(clickX, clickY)));
        }

        BattleManager.INSTANCE.startPoll(PollData.Actions.TARGET, Component.translatable("cobblemonstreamermode.poll.target").getString(), options);
    }

    private static void startSwitchPoll(BattleSwitchPokemonSelection selection) {
        List<PollData.Option> options = new ArrayList<>();
        for (BattleSwitchPokemonSelection.SwitchTile tile : selection.getTiles()) {
            boolean selectable = selection.isReviving() ? tile.isFainted() : !tile.isFainted() && !tile.isCurrentlyInBattle();
            if (!selectable) {
                continue;
            }

            String label = tile.getPokemon().getDisplayName(false).getString();
            double clickX = tile.getX() + 1D;
            double clickY = tile.getY() + 1D;
            options.add(new PollData.Option(label, () -> selection.mousePrimaryClicked(clickX, clickY)));
        }

        BattleManager.INSTANCE.startPoll(PollData.Actions.SWITCH_POKEMON, Component.translatable("cobblemonstreamermode.poll.switch").getString(), options);
    }
}
