package dev.nevervisuals.implement.features.modules.visuals.swinganim;

public record SwingPreset(
   String name,
   String displayName,
   float bStartX, float bStartY,
   float bEndX, float bEndY,
   boolean swingBack,
   float speed,
   SwingTransformations from,
   SwingTransformations to
) {
}
