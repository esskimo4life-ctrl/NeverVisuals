package dev.nevervisuals.base.util.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.Stack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.other.Pool;
import dev.nevervisuals.base.util.render.compat.GLCompat;

public class ScissorManager implements QuickImports {
   private final Pool<ScissorManager.Scissor> scissorPool = new Pool<>(ScissorManager.Scissor::new);
   private final Stack<ScissorManager.Scissor> scissorStack = new Stack<>();

   public void push(Matrix4f matrix4f, float x, float y, float width, float height) {
      Vector3f pos = matrix4f.transformPosition(x, y, 0.0F, new Vector3f());
      Vector3f size = matrix4f.getScale(new Vector3f()).mul(width, height, 0.0F);
      ScissorManager.Scissor newScissor = this.scissorPool.get();
      if (!this.scissorStack.isEmpty()) {
         ScissorManager.Scissor prevScissor = this.scissorStack.peek();
         double intersectX = Math.max(prevScissor.x, pos.x);
         double intersectY = Math.max(prevScissor.y, pos.y);
         double intersectWidth = Math.min(prevScissor.x + prevScissor.width, pos.x + size.x) - intersectX;
         double intersectHeight = Math.min(prevScissor.y + prevScissor.height, pos.y + size.y) - intersectY;
         newScissor.set(intersectX, intersectY, intersectWidth, intersectHeight);
      } else {
         newScissor.set(pos.x, pos.y, size.x, size.y);
      }

      this.scissorStack.push(newScissor);
      this.setScissor(newScissor);
   }

   public void pop() {
      if (!this.scissorStack.isEmpty()) {
         this.scissorPool.free(this.scissorStack.pop());
         if (this.scissorStack.isEmpty()) {
            GLCompat.disableScissor();
         } else {
            this.setScissor(this.scissorStack.peek());
         }
      }
   }

   private void setScissor(ScissorManager.Scissor scissor) {
      RenderTarget rt = mc != null && mc.gameRenderer != null ? mc.getMainRenderTarget() : null;
      int fbW = rt != null && rt.width > 0 ? rt.width : window.getWidth();
      int fbH = rt != null && rt.height > 0 ? rt.height : window.getHeight();
      float scaleX = (float)fbW / Math.max(1.0F, (float)window.getGuiScaledWidth());
      float scaleY = (float)fbH / Math.max(1.0F, (float)window.getGuiScaledHeight());
      int x = Math.round(scissor.x * scaleX);
      int width = Math.round(scissor.width * scaleX);
      int height = Math.round(scissor.height * scaleY);
      int y = fbH - (Math.round(scissor.y * scaleY) + height);
      GLCompat.enableScissor(x, y, width, height);
   }

   private static class Scissor {
      public int x;
      public int y;
      public int width;
      public int height;

      public void set(double x, double y, double width, double height) {
         this.x = Math.max(0, (int)Math.round(x));
         this.y = Math.max(0, (int)Math.round(y));
         this.width = Math.max(0, (int)Math.round(width));
         this.height = Math.max(0, (int)Math.round(height));
      }

      ScissorManager.Scissor copy() {
         ScissorManager.Scissor newScissor = new ScissorManager.Scissor();
         newScissor.set(this.x, this.y, this.width, this.height);
         return newScissor;
      }
   }
}
