package dev.nevervisuals.implement.events.render;

@Deprecated
public class CameraRollEvent extends dev.nevervisuals.api.event.events.render.CameraRollEvent {
   public CameraRollEvent(float yaw, float pitch, float roll) {
      this.set(yaw, pitch, roll);
   }
}
