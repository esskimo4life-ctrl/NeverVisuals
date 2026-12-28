package dev.nevervisuals.implement.features.modules.visuals.swinganim;

public class SwingPhase {
   public float anchorX, anchorY, anchorZ;
   public float moveX, moveY, moveZ;
   public float rotateX, rotateY, rotateZ;

   public SwingPhase() {
   }

   public SwingPhase(float anchorX, float anchorY, float anchorZ, float moveX, float moveY, float moveZ, float rotateX, float rotateY, float rotateZ) {
      this.anchorX = anchorX;
      this.anchorY = anchorY;
      this.anchorZ = anchorZ;
      this.moveX = moveX;
      this.moveY = moveY;
      this.moveZ = moveZ;
      this.rotateX = rotateX;
      this.rotateY = rotateY;
      this.rotateZ = rotateZ;
   }

   public void setAnchor(float x, float y, float z) { this.anchorX = x; this.anchorY = y; this.anchorZ = z; }
   public void setMove(float x, float y, float z) { this.moveX = x; this.moveY = y; this.moveZ = z; }
   public void setRotate(float x, float y, float z) { this.rotateX = x; this.rotateY = y; this.rotateZ = z; }

   public void setFrom(SwingTransformations t) {
      if (t != null) {
         this.anchorX = t.anchorX(); this.anchorY = t.anchorY(); this.anchorZ = t.anchorZ();
         this.moveX = t.moveX(); this.moveY = t.moveY(); this.moveZ = t.moveZ();
         this.rotateX = t.rotateX(); this.rotateY = t.rotateY(); this.rotateZ = t.rotateZ();
      }
   }

   public SwingTransformations toTransformations() {
      return new SwingTransformations(anchorX, anchorY, anchorZ, moveX, moveY, moveZ, rotateX, rotateY, rotateZ);
   }
}
