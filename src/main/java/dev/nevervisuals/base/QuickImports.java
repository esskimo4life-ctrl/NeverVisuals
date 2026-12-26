package dev.nevervisuals.base;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.Tesselator;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import dev.nevervisuals.api.system.draw.DrawEngine;
import dev.nevervisuals.api.system.draw.DrawEngineImpl;
import dev.nevervisuals.api.system.shape.implement.Arc;
import dev.nevervisuals.api.system.shape.implement.Blur;
import dev.nevervisuals.api.system.shape.implement.Image;
import dev.nevervisuals.api.system.shape.implement.LiquidGlass;
import dev.nevervisuals.api.system.shape.implement.ModulesOutline;
import dev.nevervisuals.api.system.shape.implement.Rectangle;
import dev.nevervisuals.core.Main;

public interface QuickImports extends QuickLogger {
   Minecraft mc = Main.mc;
   DeltaTracker tickCounter = mc.getDeltaTracker();
   Window window = mc.getWindow();
   Tesselator tessellator = Tesselator.getInstance();
   DrawEngine drawEngine = new DrawEngineImpl();
   Rectangle rectangle = new Rectangle();
   Blur blur = new Blur();
   LiquidGlass liquidGlass = new LiquidGlass();
   Arc arc = new Arc();
   Image image = new Image();
   ModulesOutline modulesOutline = new ModulesOutline();

   static ThreadLocalRandom random() {
      return ThreadLocalRandom.current();
   }
}
