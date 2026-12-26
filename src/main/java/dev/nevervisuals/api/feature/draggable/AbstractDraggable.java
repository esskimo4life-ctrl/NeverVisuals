package dev.nevervisuals.api.feature.draggable;
import dev.nevervisuals.base.util.render.CompactHud;

import lombok.Generated;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import dev.nevervisuals.api.event.events.container.SetScreenEvent;
import dev.nevervisuals.api.event.events.packet.PacketEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleProvider;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.DecelerateAnimation;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.QuickLogger;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.PlayerIntersectionUtil;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.render.Render2DUtil;

public abstract class AbstractDraggable implements Draggable, QuickImports, QuickLogger {
   public static final float DEFAULT_HUD_SCALE = 0.85F;
   public static final float MIN_HUD_SCALE = 0.5F;
   public static final float MAX_HUD_SCALE = 1.8F;

   private String name;
   private int x;
   private int y;
   private final int defaultX;
   private final int defaultY;
   private int width;
   private int height;
   private boolean dragging;
   private boolean resizing;
   private boolean canDrag;
   private float dragX;
   private float dragY;
   private float resizeStartX;
   private float resizeStartY;
   private float resizeStartScale = DEFAULT_HUD_SCALE;
   private float customScale = DEFAULT_HUD_SCALE;
   private static Runnable saveCallback;
   public Animation scaleAnimation = new DecelerateAnimation().setValue(1.0).setMs(200);

   public static void setSaveCallback(Runnable callback) {
      saveCallback = callback;
   }

   public AbstractDraggable(String name, int x, int y, int width, int height, boolean canDrag) {
      this.name = name;
      this.x = x;
      this.y = y;
      this.defaultX = x;
      this.defaultY = y;
      this.width = width;
      this.height = height;
      this.canDrag = canDrag;
   }

   public void resetPosition() {
      anchorX=anchorY=-1; zoom.reset();
      this.neverAnchor = false;
      this.x = this.defaultX;
      this.y = this.defaultY;
      this.setCustomScale(DEFAULT_HUD_SCALE);
   }

   public static void triggerSave() {
      if (saveCallback != null) {
         saveCallback.run();
      }
   }

   @Override
   public boolean visible() {
      return true;
   }

   @Override
   public void tick() {
   }

   @Override
   public void packet(PacketEvent e) {
   }

   @Override
   public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
      int windowWidth = window.getGuiScaledWidth();
      int windowHeight = window.getGuiScaledHeight();
      float renderWidth = this.getRenderWidth();
      float renderHeight = this.getRenderHeight();
      if (this.dragging) {
         drawSnapGridOverlay(windowWidth, windowHeight);

         float mouseCenterX = mouseX + this.dragX;
         float mouseCenterY = mouseY + this.dragY;
         float mouseDragX = mouseCenterX - renderWidth / 2.0F;
         float mouseDragY = mouseCenterY - renderHeight / 2.0F;
         float clampedX = Math.max(0.0F, Math.min(mouseDragX, windowWidth - renderWidth));
         float clampedY = Math.max(0.0F, Math.min(mouseDragY, windowHeight - renderHeight));

         boolean freeMove = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
            || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);

         float bestXDist = Float.MAX_VALUE;
         float bestXVal = clampedX;
         float bestXLine = -1.0F;
         boolean bestXCenter = false;
         float bestXSpanMin = 0.0F;
         float bestXSpanMax = 0.0F;
         boolean bestXHasWidget = false;

         float bestYDist = Float.MAX_VALUE;
         float bestYVal = clampedY;
         float bestYLine = -1.0F;
         boolean bestYCenter = false;
         float bestYSpanMin = 0.0F;
         float bestYSpanMax = 0.0F;
         boolean bestYHasWidget = false;

         if (!freeMove) {
            final float snapRadius = 5.0F;
            final float quarterRadius = 3.5F;
            final float margin = 6.0F;

            // Screen margin & center guides (X)
            float centerXTarget = (windowWidth - renderWidth) * 0.5F;
            float d;
            d = Math.abs(mouseDragX - centerXTarget);
            if (d <= snapRadius && d < bestXDist) {
               bestXDist = d; bestXVal = centerXTarget; bestXLine = windowWidth * 0.5F - 0.5F; bestXCenter = true; bestXHasWidget = false;
            }
            d = Math.abs(mouseDragX - margin);
            if (d <= snapRadius && d < bestXDist) {
               bestXDist = d; bestXVal = margin; bestXLine = margin; bestXCenter = false; bestXHasWidget = false;
            }
            float rightMarginTarget = windowWidth - renderWidth - margin;
            d = Math.abs(mouseDragX - rightMarginTarget);
            if (d <= snapRadius && d < bestXDist) {
               bestXDist = d; bestXVal = rightMarginTarget; bestXLine = windowWidth - margin; bestXCenter = false; bestXHasWidget = false;
            }
            // Quarter guides (X, aligned to widget center)
            float q25X = windowWidth * 0.25F - renderWidth * 0.5F;
            d = Math.abs(mouseDragX - q25X);
            if (d <= quarterRadius && d < bestXDist) {
               bestXDist = d; bestXVal = q25X; bestXLine = windowWidth * 0.25F - 0.5F; bestXCenter = false; bestXHasWidget = false;
            }
            float q75X = windowWidth * 0.75F - renderWidth * 0.5F;
            d = Math.abs(mouseDragX - q75X);
            if (d <= quarterRadius && d < bestXDist) {
               bestXDist = d; bestXVal = q75X; bestXLine = windowWidth * 0.75F - 0.5F; bestXCenter = false; bestXHasWidget = false;
            }

            // Screen margin & center guides (Y)
            float centerYTarget = (windowHeight - renderHeight) * 0.5F;
            d = Math.abs(mouseDragY - centerYTarget);
            if (d <= snapRadius && d < bestYDist) {
               bestYDist = d; bestYVal = centerYTarget; bestYLine = windowHeight * 0.5F - 0.5F; bestYCenter = true; bestYHasWidget = false;
            }
            d = Math.abs(mouseDragY - margin);
            if (d <= snapRadius && d < bestYDist) {
               bestYDist = d; bestYVal = margin; bestYLine = margin; bestYCenter = false; bestYHasWidget = false;
            }
            float bottomMarginTarget = windowHeight - renderHeight - margin;
            d = Math.abs(mouseDragY - bottomMarginTarget);
            if (d <= snapRadius && d < bestYDist) {
               bestYDist = d; bestYVal = bottomMarginTarget; bestYLine = windowHeight - margin; bestYCenter = false; bestYHasWidget = false;
            }
            // Quarter guides (Y, aligned to widget center)
            float q25Y = windowHeight * 0.25F - renderHeight * 0.5F;
            d = Math.abs(mouseDragY - q25Y);
            if (d <= quarterRadius && d < bestYDist) {
               bestYDist = d; bestYVal = q25Y; bestYLine = windowHeight * 0.25F - 0.5F; bestYCenter = false; bestYHasWidget = false;
            }
            float q75Y = windowHeight * 0.75F - renderHeight * 0.5F;
            d = Math.abs(mouseDragY - q75Y);
            if (d <= quarterRadius && d < bestYDist) {
               bestYDist = d; bestYVal = q75Y; bestYLine = windowHeight * 0.75F - 0.5F; bestYCenter = false; bestYHasWidget = false;
            }

            // Other visible draggable widgets (best magnetic match per axis)
            DraggableRepository repo = DraggableRepository.getInstance();
            if (repo != null) {
               for (AbstractDraggable drag : repo.draggable()) {
                  if (drag == this || !drag.isCanDrag() || !drag.canDraw(drag)) {
                     continue;
                  }
                  float ox = drag.getRenderX();
                  float oy = drag.getRenderY();
                  float ow = drag.getRenderWidth();
                  float oh = drag.getRenderHeight();

                  float[][] xCandidates = {
                     {ox + ow + 4.0F, ox + ow + 2.0F},
                     {ox - renderWidth - 4.0F, ox - 2.0F},
                     {ox, ox},
                     {ox + ow - renderWidth, ox + ow},
                     {ox + ow * 0.5F - renderWidth * 0.5F, ox + ow * 0.5F - 0.5F}
                  };
                  for (float[] c : xCandidates) {
                     float dist = Math.abs(mouseDragX - c[0]);
                     if (dist <= snapRadius && dist < bestXDist) {
                        bestXDist = dist;
                        bestXVal = c[0];
                        bestXLine = c[1];
                        bestXCenter = false;
                        bestXHasWidget = true;
                        bestXSpanMin = oy;
                        bestXSpanMax = oy + oh;
                     }
                  }

                  float[][] yCandidates = {
                     {oy + oh + 4.0F, oy + oh + 2.0F},
                     {oy - renderHeight - 4.0F, oy - 2.0F},
                     {oy, oy},
                     {oy + oh - renderHeight, oy + oh},
                     {oy + oh * 0.5F - renderHeight * 0.5F, oy + oh * 0.5F - 0.5F}
                  };
                  for (float[] c : yCandidates) {
                     float dist = Math.abs(mouseDragY - c[0]);
                     if (dist <= snapRadius && dist < bestYDist) {
                        bestYDist = dist;
                        bestYVal = c[0];
                        bestYLine = c[1];
                        bestYCenter = false;
                        bestYHasWidget = true;
                        bestYSpanMin = ox;
                        bestYSpanMax = ox + ow;
                     }
                  }
               }
            }

            if (bestXLine >= 0.0F) {
               clampedX = Math.max(0.0F, Math.min(bestXVal, windowWidth - renderWidth));
            } else {
               float gx = Math.round(mouseDragX / 8.0F) * 8.0F;
               if (Math.abs(gx - mouseDragX) <= 1.8F) {
                  clampedX = Math.max(0.0F, Math.min(gx, windowWidth - renderWidth));
               }
            }

            if (bestYLine >= 0.0F) {
               clampedY = Math.max(0.0F, Math.min(bestYVal, windowHeight - renderHeight));
            } else {
               float gy = Math.round(mouseDragY / 8.0F) * 8.0F;
               if (Math.abs(gy - mouseDragY) <= 1.8F) {
                  clampedY = Math.max(0.0F, Math.min(gy, windowHeight - renderHeight));
               }
            }
         }

         this.setPositionFromRender(clampedX, clampedY);

         float rx = this.getRenderX();
         float ry = this.getRenderY();

         // Draw only winning active guide lines
         if (bestXLine >= 0.0F) {
            int col = bestXCenter
               ? 0xD000F0FF
               : ColorUtil.replAlpha(dev.nevervisuals.base.util.render.HudStyleRenderer.getAccentColor(), 0.90F);
            Render2DUtil.drawQuad(bestXLine, 0.0F, 1.0F, windowHeight, col);
            if (bestXHasWidget) {
               float segTop = Math.min(ry, bestXSpanMin);
               float segBot = Math.max(ry + renderHeight, bestXSpanMax);
               Render2DUtil.drawQuad(bestXLine - 0.5F, segTop, 2.0F, segBot - segTop, col);
            }
         }
         if (bestYLine >= 0.0F) {
            int col = bestYCenter
               ? 0xD000F0FF
               : ColorUtil.replAlpha(dev.nevervisuals.base.util.render.HudStyleRenderer.getAccentColor(), 0.90F);
            Render2DUtil.drawQuad(0.0F, bestYLine, windowWidth, 1.0F, col);
            if (bestYHasWidget) {
               float segLeft = Math.min(rx, bestYSpanMin);
               float segRight = Math.max(rx + renderWidth, bestYSpanMax);
               Render2DUtil.drawQuad(segLeft, bestYLine - 0.5F, segRight - segLeft, 2.0F, col);
            }
         }

         // Draw active bounds highlight while dragging
         int hl = ColorUtil.replAlpha(ColorUtil.getClientColor(), 0.78F);
         Render2DUtil.drawQuad(rx - 0.5F, ry - 0.5F, renderWidth + 1.0F, 1.0F, hl);
         Render2DUtil.drawQuad(rx - 0.5F, ry + renderHeight - 0.5F, renderWidth + 1.0F, 1.0F, hl);
         Render2DUtil.drawQuad(rx - 0.5F, ry, 1.0F, renderHeight, hl);
         Render2DUtil.drawQuad(rx + renderWidth - 0.5F, ry, 1.0F, renderHeight, hl);

         // Compact floating coordinates + snap status pill
         String modeTag = "";
         if (freeMove) {
            modeTag = " · FREE";
         } else if (bestXCenter || bestYCenter) {
            modeTag = " · CENTER";
         } else if (bestXLine >= 0.0F || bestYLine >= 0.0F) {
            modeTag = " · SNAP";
         }
         String badge = Math.round(rx) + ", " + Math.round(ry) + modeTag;
         FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
         float bw = font.getStringWidth(badge) + 8.0F;
         float bh = 13.0F;
         float bx = Mth.clamp(rx + (renderWidth - bw) * 0.5F, 2.0F, Math.max(2.0F, windowWidth - bw - 2.0F));
         float by = ry >= 18.0F ? ry - bh - 4.0F : ry + renderHeight + 4.0F;
         rectangle.render(
            ShapeProperties.create(context.pose(), bx, by, bw, bh)
               .round(4.0F)
               .color(0xDD0D0F16)
               .build()
         );
         font.drawCenteredInRow(context.pose(), badge, bx, by, bw, bh, freeMove ? 0xFFFDE047 : (bestXCenter || bestYCenter ? 0xFF00F0FF : 0xFFFFFFFF));
      }

      if (this.resizing) {
         float deltaPx = ((float)mouseX - this.resizeStartX + ((float)mouseY - this.resizeStartY)) * 0.5F;
         float nextScale = Mth.clamp(this.resizeStartScale + deltaPx / 100.0F, MIN_HUD_SCALE, secondLayout()?2.5F:MAX_HUD_SCALE);
         if (secondLayout()) { zoom.setValue(nextScale); validPosition(); }
         else this.setCustomScale(nextScale);

         float rx = this.getRenderX();
         float ry = this.getRenderY();
         float rw = this.getRenderWidth();
         float rh = this.getRenderHeight();
         int borderCol = ColorUtil.replAlpha(ColorUtil.getClientColor(), 0.9F);
         Render2DUtil.drawQuad(rx - 1.0F, ry - 1.0F, rw + 2.0F, 1.0F, borderCol);
         Render2DUtil.drawQuad(rx - 1.0F, ry + rh, rw + 2.0F, 1.0F, borderCol);
         Render2DUtil.drawQuad(rx - 1.0F, ry, 1.0F, rh, borderCol);
         Render2DUtil.drawQuad(rx + rw, ry, 1.0F, rh, borderCol);

         String badge = Math.round(nextScale * 100.0F) + "%";
         FontRenderer font = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
         float bw = font.getStringWidth(badge) + 8.0F;
         float bh = 13.0F;
         float bx = Mth.clamp(rx + (rw - bw) * 0.5F, 2.0F, Math.max(2.0F, windowWidth - bw - 2.0F));
         float by = ry >= 18.0F ? ry - bh - 4.0F : ry + rh + 4.0F;
         rectangle.render(
            ShapeProperties.create(context.pose(), bx, by, bw, bh)
               .round(4.0F)
               .color(0xDD0D0F16)
               .build()
         );
         font.drawCenteredInRow(context.pose(), badge, bx, by, bw, bh, 0xFFFFFFFF);
      }
   }

   @Override
   public void setScreen(SetScreenEvent e) {
      if (PlayerIntersectionUtil.isChat(e.getScreen())) {
         this.dragging = false;
         this.resizing = false;
      }
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!isCanDrag() || !MathUtil.isHovered(mouseX, mouseY, this.getRenderX(), this.getRenderY(), this.getRenderWidth(), this.getRenderHeight())) {
         return false;
      }
      if (button == 0) {
         if (!secondLayout()) this.neverAnchor = false;
         this.dragging = true;
         this.dragX = this.getRenderX() + this.getRenderWidth() / 2.0F - (float)mouseX;
         this.dragY = this.getRenderY() + this.getRenderHeight() / 2.0F - (float)mouseY;
         return true;
      }
      if (button == 1) {
         this.resizing = true;
         this.resizeStartX = (float)mouseX;
         this.resizeStartY = (float)mouseY;
         this.resizeStartScale = secondLayout() ? zoom.getValue() : this.getCustomScale();
         return true;
      }
      return false;
   }

   @Override
   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      if (this.dragging || this.resizing) {
         this.dragging = false;
         this.resizing = false;
         if (saveCallback != null) {
            saveCallback.run();
         }

         return true;
      } else {
         return false;
      }
   }

   public abstract void drawDraggable(GuiGraphics var1);

   public void drawRect(float x, float y, float width, float height) {
      Render2DUtil.drawQuad(x, y, width, height, ColorUtil.getText(0.5F));
   }

   private void drawSnapLine(float x, float y, float width, float height) {
      int col = ColorUtil.replAlpha(dev.nevervisuals.base.util.render.HudStyleRenderer.getAccentColor(), 0.85F);
      Render2DUtil.drawQuad(x, y, width, height, col);
   }

   public static void drawSnapGridOverlay(int windowWidth, int windowHeight) {
      int margin = 0x18FFFFFF;
      int center = 0x2200F0FF;
      int quarter = 0x12FFFFFF;
      // Subtle center crosshairs
      Render2DUtil.drawQuad(windowWidth * 0.5F - 0.4F, 0.0F, 0.8F, windowHeight, center);
      Render2DUtil.drawQuad(0.0F, windowHeight * 0.5F - 0.4F, windowWidth, 0.8F, center);
      // Faint quarter markers
      Render2DUtil.drawQuad(windowWidth * 0.25F, 0.0F, 0.5F, windowHeight, quarter);
      Render2DUtil.drawQuad(windowWidth * 0.75F, 0.0F, 0.5F, windowHeight, quarter);
      Render2DUtil.drawQuad(0.0F, windowHeight * 0.25F, windowWidth, 0.5F, quarter);
      Render2DUtil.drawQuad(0.0F, windowHeight * 0.75F, windowWidth, 0.5F, quarter);
      // Subtle 6px safe-margin frame
      Render2DUtil.drawQuad(6.0F, 6.0F, windowWidth - 12.0F, 0.6F, margin);
      Render2DUtil.drawQuad(6.0F, windowHeight - 6.0F, windowWidth - 12.0F, 0.6F, margin);
      Render2DUtil.drawQuad(6.0F, 6.0F, 0.6F, windowHeight - 12.0F, margin);
      Render2DUtil.drawQuad(windowWidth - 6.0F, 6.0F, 0.6F, windowHeight - 12.0F, margin);
   }

   public void stopAnimation() {
      this.scaleAnimation.setDirection(Direction.BACKWARDS);
   }

   public void startAnimation() {
      this.scaleAnimation.setDirection(Direction.FORWARDS);
   }

   private boolean neverAnchor;

   public boolean isNeverAnchor() { return neverAnchor; }
   public void setNeverAnchor(boolean value) { neverAnchor = value; }

   // Each layout keeps its own coordinates. Store manual positions relative to the usable viewport.
   private int compactX, compactY;
   private float anchorX=-1, anchorY=-1;
   private final ValueSetting zoom = new ValueSetting("HUD 2", "Масштаб виджета").setValue(1F).range(.5F,2.5F);

   public static ValueSetting scaleControl(ValueSetting original) {
      String key=original.getNameKey();
      if (!CompactHud.active() || !key.startsWith("setting.") ||
          !(key.endsWith(".draggablescale.name") || key.equals("setting.targethud.scale.name"))) return original;
      var repo=DraggableRepository.getInstance();
      if (repo==null) return original;
      AbstractDraggable widget=repo.get(key.substring(8,key.indexOf('.',8)));
      return widget!=null && widget.secondLayout() ? widget.zoom : original;
   }
   private boolean secondLayout() {
      return CompactHud.active() && switch (name) {
         case "Watermark","Potions","Keybinds","CoolDowns","BetterNear","Inventory","NowPlaying",
              "TargetHud","Notifications","Armor","HotBar","ActiveList","StaffList","EventList","CombatTimer" -> true;
         default -> false;
      };
   }
   public int classicX() { return x; }
   public int classicY() { return y; }
   public void writeLayout(com.google.gson.JsonObject json) {
      json.addProperty("hud2Scale",zoom.getValue());
      json.addProperty("hud2X",anchorX);
      json.addProperty("hud2Y",anchorY);
   }
   public void readLayout(com.google.gson.JsonObject json) {
      zoom.setValue(json.has("hud2Scale") ? Mth.clamp(json.get("hud2Scale").getAsFloat(),.5F,2.5F) : 1);
      anchorX=json.has("hud2X") ? json.get("hud2X").getAsFloat() : -1;
      anchorY=json.has("hud2Y") ? json.get("hud2Y").getAsFloat() : -1;
   }

   private float stackHeight(String id) {
      AbstractDraggable other=DraggableRepository.getInstance().get(id);
      return other!=null && other.canDraw(other) ? other.getRenderHeight()+5*CompactHud.unit() : 0;
   }
   public void validPosition() {
      if (secondLayout() && !dragging) {
         var win=net.minecraft.client.Minecraft.getInstance().getWindow();
         float w=win.getGuiScaledWidth(),h=win.getGuiScaledHeight(),u=CompactHud.unit();
         float rw=getRenderWidth(),rh=getRenderHeight(),left=11*u,top=10*u;
         switch(name) {
            case "Watermark" -> {}
            case "HotBar" -> { left=(w-rw)/2; top=h-rh-5; }
            case "ActiveList" -> left=w-rw-10*u;
            case "StaffList" -> { left=w-rw-10*u; top+=stackHeight("ActiveList"); }
            case "EventList" -> { left=w-rw-10*u; top+=stackHeight("ActiveList")+stackHeight("StaffList"); }
            case "Potions" -> top+=stackHeight("Watermark");
            case "Keybinds" -> top+=stackHeight("Watermark")+stackHeight("Potions");
            case "CoolDowns" -> top+=stackHeight("Watermark")+stackHeight("Potions")+stackHeight("Keybinds");
            case "BetterNear" -> top+=stackHeight("Watermark")+stackHeight("Potions")+stackHeight("Keybinds")+stackHeight("CoolDowns");
            case "Inventory" -> { left=w-rw-10*u; top=h-rh-10*u; }
            case "NowPlaying" -> top=h-rh-10*u;
            case "TargetHud" -> { left=(w-rw)/2; top=h*.555F; }
            case "Notifications" -> { left=(w-rw)/2; top=16*u; }
            case "CombatTimer" -> { left=(w-rw)/2; top=40*u; }
            case "Armor" -> { left=(w-rw)/2; top=h-5-40*DraggableRepository.getInstance().get("HotBar").getDraggableScale()-rh; }
            default -> { return; }
         }
         if (anchorX>=0 && anchorY>=0) {
            left=anchorX*(w-rw);
            top=anchorY*(h-rh);
         }
         setPositionFromRender(Math.clamp(left,0F,Math.max(0,w-rw)),Math.clamp(top,0F,Math.max(0,h-rh)));
         return;
      }
      if (!neverAnchor || dragging) return;
      var window = net.minecraft.client.Minecraft.getInstance().getWindow();
      if (window == null) return;
      float w = window.getGuiScaledWidth(), h = window.getGuiScaledHeight();
      float rw = getRenderWidth(), rh = getRenderHeight();
      float left, top;
      switch (name) {
         case "Watermark" -> { left = (w - rw) / 2; top = h * 0.11F; }
         case "Potions" -> { left = w * 0.257F - rw / 2; top = h * 0.275F; }
         case "BetterNear" -> { left = w * 0.01F; top = h * 0.38F; }
         case "Keybinds" -> { left = w * 0.753F - rw / 2; top = h * 0.244F; }
         case "CoolDowns" -> { left = w * 0.01F; top = h * 0.05F; }
         case "Armor" -> { left = w * 0.647F; top = h - rh - 4; }
         default -> { return; }
      }
      setPositionFromRender(Math.max(0, Math.min(left, w - rw)), Math.max(0, Math.min(top, h - rh)));
   }

   public boolean canDraw(AbstractDraggable draggable) {
      ModuleProvider provider = ModuleProvider.getInstance();
      Module module = provider != null ? provider.get(draggable.getName()) : null;
      return module != null && module.isEnabled() && this.visible();
   }

   public float getDraggableScale() {
      return this.getInteractionScale();
   }

   protected float getInteractionScale() {
      if (secondLayout()) return compactScale();
      return this.getCustomScale();
   }

   protected float compactScale() {
      float factor=switch(name) {
         case "HotBar" -> 1.24F;
         case "Notifications" -> 1.12F;
         case "TargetHud" -> 1.06F;
         default -> 1.06F;
      };
      return CompactHud.unit()*factor*zoom.getValue();
   }

   public float getCustomScale() {
      ModuleProvider provider = ModuleProvider.getInstance();
      Module module = provider != null ? provider.get(this.getName()) : null;
      if (module != null) {
         String settingKey = "setting." + module.getIdentifier() + ".draggablescale.name";
         if (module.get(settingKey) instanceof ValueSetting valueSetting) {
            return Mth.clamp(valueSetting.getValue(), MIN_HUD_SCALE, MAX_HUD_SCALE);
         }
      }
      return Mth.clamp(this.customScale, MIN_HUD_SCALE, MAX_HUD_SCALE);
   }

   public void setCustomScale(float scale) {
      float clamped = Mth.clamp(scale, MIN_HUD_SCALE, MAX_HUD_SCALE);
      this.customScale = clamped;
      ModuleProvider provider = ModuleProvider.getInstance();
      Module module = provider != null ? provider.get(this.getName()) : null;
      if (module != null) {
         String settingKey = "setting." + module.getIdentifier() + ".draggablescale.name";
         if (module.get(settingKey) instanceof ValueSetting valueSetting) {
            valueSetting.setValue(clamped);
         }
      }
   }

   public boolean isResizing() {
      return this.resizing;
   }

   public float getRenderX() {
      return getX() + (this.width - this.getRenderWidth()) / 2.0F;
   }

   public float getRenderY() {
      return getY() + (this.height - this.getRenderHeight()) / 2.0F;
   }

   public float getRenderWidth() {
      return this.width * this.getInteractionScale();
   }

   public float getRenderHeight() {
      return this.height * this.getInteractionScale();
   }

   private void setPositionFromRender(float renderX, float renderY) {
      float renderWidth = this.getRenderWidth();
      float renderHeight = this.getRenderHeight();
      int cx=Math.round(renderX-(width-renderWidth)/2);
      int cy=Math.round(renderY-(height-renderHeight)/2);
      if (secondLayout()) {
         compactX=cx;
         compactY=cy;
         if (dragging) {
            anchorX=Math.clamp(renderX/Math.max(1,window.getGuiScaledWidth()-renderWidth),0F,1F);
            anchorY=Math.clamp(renderY/Math.max(1,window.getGuiScaledHeight()-renderHeight),0F,1F);
         }
      } else { x=cx; y=cy; }
   }

   @Generated
   public void setName(String name) {
      this.name = name;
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
   public void setDragging(boolean dragging) {
      this.dragging = dragging;
   }

   @Generated
   public void setCanDrag(boolean canDrag) {
      this.canDrag = canDrag;
   }

   @Generated
   public void setDragX(float dragX) {
      this.dragX = dragX;
   }

   @Generated
   public void setDragY(float dragY) {
      this.dragY = dragY;
   }

   @Generated
   public void setScaleAnimation(Animation scaleAnimation) {
      this.scaleAnimation = scaleAnimation;
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public int getX() {
      return secondLayout() ? compactX : this.x;
   }

   @Generated
   public int getY() {
      return secondLayout() ? compactY : this.y;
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
   public boolean isDragging() {
      return this.dragging;
   }

   @Generated
   public boolean isCanDrag() {
      return this.canDrag || (secondLayout() && name.equals("HotBar"));
   }

   @Generated
   public float getDragX() {
      return this.dragX;
   }

   @Generated
   public float getDragY() {
      return this.dragY;
   }

   @Generated
   public Animation getScaleAnimation() {
      return this.scaleAnimation;
   }
}
