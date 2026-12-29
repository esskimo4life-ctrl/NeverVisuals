package dev.nevervisuals.implement.menu;

import lombok.Generated;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import dev.nevervisuals.api.feature.module.Category;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.LinearAnimation;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.render.compat.GuiRenderFlusher;
import dev.nevervisuals.implement.menu.styled.BentoDockClickGui;

public class MenuScreen extends Screen implements QuickImports {
   public static MenuScreen INSTANCE = new MenuScreen();
   private final BentoDockClickGui clickGui = new BentoDockClickGui();
   public final Animation animation = new LinearAnimation().setMs(200).setValue(1.0);
   public Category category = ModuleCategory.VISUALS;
   public int x;
   public int y;
   public int width;
   public int height;
   private boolean menuDragging = false;
   private int dragOffsetX = 0;
   private int dragOffsetY = 0;
   private int customX = -1;
   private int customY = -1;

   public MenuScreen() {
      super(Component.nullToEmpty("MenuScreen"));
      this.initialize();
   }

   public void setCategory(Category category) {
      this.category = category;
   }

   public void refreshModules() {
   }

   public void initialize() {
      this.animation.setDirection(Direction.FORWARDS);
   }

   public void tick() {
      this.onClose();
      super.tick();
   }

   @Override
   public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
      ((GuiRenderFlusher)mc.gameRenderer).never$flushExtractedGui();
      this.clickGui.render(context, mouseX, mouseY, delta, this);
      super.render(context, mouseX, mouseY, delta);
   }

   public void resetClickGuiPosition() {
      this.clickGui.resetPosition();
   }

   public void resetGarland() {
      this.clickGui.resetGarland();
   }

   public void openHolyWorldTab() {
      this.clickGui.openHolyWorldTab();
      this.openGui();
   }

   public void openGui() {
      this.clickGui.onOpen();
      this.animation.setDirection(Direction.FORWARDS);
      mc.setScreen(this);
      SoundManager.playSound(SoundManager.OPEN_GUI);
   }

   public float getScaleAnimation() {
      return this.animation.getOutput().floatValue();
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      return this.clickGui.mouseClicked(mouseX, mouseY, button, this);
   }

   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      return this.mouseClicked(click.x(), click.y(), click.button()) ? true : super.mouseClicked(click, doubleClick);
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      return this.clickGui.mouseReleased(button);
   }

   public boolean mouseReleased(MouseButtonEvent click) {
      return this.mouseReleased(click.x(), click.y(), click.button()) ? true : super.mouseReleased(click);
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      return this.clickGui.mouseDragged(mouseX, mouseY, button, this);
   }

   public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
      return this.mouseDragged(click.x(), click.y(), click.button(), deltaX, deltaY) ? true : super.mouseDragged(click, deltaX, deltaY);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
      if (this.clickGui.mouseScrolled(mouseX, mouseY, vertical, this)) {
         return true;
      }

      return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.clickGui.keyPressed(keyCode, modifiers)) {
         return true;
      }
      if (keyCode == 256 && this.shouldCloseOnEsc()) {
         if (this.animation.isDirection(Direction.FORWARDS)) {
            SoundManager.playSound(SoundManager.CLOSE_GUI);
            this.animation.setDirection(Direction.BACKWARDS);
         }

         return true;
      }
      return false;
   }

   public boolean keyPressed(KeyEvent keyInput) {
      return this.keyPressed(keyInput.input(), keyInput.scancode(), keyInput.modifiers()) ? true : super.keyPressed(keyInput);
   }

   public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
      return false;
   }

   public boolean keyReleased(KeyEvent keyInput) {
      return this.keyReleased(keyInput.input(), keyInput.scancode(), keyInput.modifiers()) ? true : super.keyReleased(keyInput);
   }

   public boolean charTyped(char chr, int modifiers) {
      return this.clickGui.charTyped(chr);
   }

   public boolean charTyped(CharacterEvent charInput) {
      if (!charInput.isAllowedChatCharacter()) {
         return super.charTyped(charInput);
      }

      String value = charInput.codepointAsString();
      return !value.isEmpty() && this.charTyped(value.charAt(0), 0) ? true : super.charTyped(charInput);
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void onClose() {
      if (this.animation.isFinished(Direction.BACKWARDS)) {
         this.clickGui.onClose();
         super.onClose();
      }
   }

   @Generated
   public void setX(int x) {
      this.x = x;
   }

   @Generated
   public void setY(int y) {
      this.y = y;
   }

   @Generated
   public void setWidth(int width) {
      this.width = width;
   }

   @Generated
   public void setHeight(int height) {
      this.height = height;
   }

   @Generated
   public void setMenuDragging(boolean menuDragging) {
      this.menuDragging = menuDragging;
   }

   @Generated
   public void setDragOffsetX(int dragOffsetX) {
      this.dragOffsetX = dragOffsetX;
   }

   @Generated
   public void setDragOffsetY(int dragOffsetY) {
      this.dragOffsetY = dragOffsetY;
   }

   @Generated
   public void setCustomX(int customX) {
      this.customX = customX;
   }

   @Generated
   public void setCustomY(int customY) {
      this.customY = customY;
   }

   @Generated
   public Animation getAnimation() {
      return this.animation;
   }

   @Generated
   public Category getCategory() {
      return this.category;
   }

   @Generated
   public int getX() {
      return this.x;
   }

   @Generated
   public int getY() {
      return this.y;
   }

   @Generated
   public int getWidth() {
      return this.width;
   }

   @Generated
   public int getHeight() {
      return this.height;
   }

   @Generated
   public boolean isMenuDragging() {
      return this.menuDragging;
   }

   @Generated
   public int getDragOffsetX() {
      return this.dragOffsetX;
   }

   @Generated
   public int getDragOffsetY() {
      return this.dragOffsetY;
   }

   @Generated
   public int getCustomX() {
      return this.customX;
   }

   @Generated
   public int getCustomY() {
      return this.customY;
   }
}
