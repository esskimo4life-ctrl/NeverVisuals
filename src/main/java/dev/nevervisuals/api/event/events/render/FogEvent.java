package dev.nevervisuals.api.event.events.render;

import lombok.Generated;
import dev.nevervisuals.api.event.events.callables.EventCancellable;

public class FogEvent extends EventCancellable {
   public static final FogEvent INSTANCE = new FogEvent();
   private float start;
   private float distance;
   private float skyEnd;
   private float cloudEnd;
   private int color;
   private boolean hasColor;
   private boolean hasDistance;
   private boolean disableFog;
   private boolean affectFluids;
   private boolean affectStatus;
   private boolean syncSky;

   public FogEvent reset() {
      this.start = 16.0F;
      this.distance = 0.0F;
      this.skyEnd = 0.0F;
      this.cloudEnd = 0.0F;
      this.color = 0;
      this.hasColor = false;
      this.hasDistance = false;
      this.disableFog = false;
      this.affectFluids = false;
      this.affectStatus = false;
      this.syncSky = false;
      this.setCancelled(false);
      return this;
   }

   @Generated
   public float getStart() {
      return this.start;
   }

   @Generated
   public void setStart(float start) {
      this.start = start;
   }

   @Generated
   public float getDistance() {
      return this.distance;
   }

   @Generated
   public void setDistance(float distance) {
      this.distance = distance;
      this.hasDistance = true;
   }

   @Generated
   public float getSkyEnd() {
      return this.skyEnd;
   }

   @Generated
   public void setSkyEnd(float skyEnd) {
      this.skyEnd = skyEnd;
   }

   @Generated
   public float getCloudEnd() {
      return this.cloudEnd;
   }

   @Generated
   public void setCloudEnd(float cloudEnd) {
      this.cloudEnd = cloudEnd;
   }

   @Generated
   public int getColor() {
      return this.color;
   }

   @Generated
   public void setColor(int color) {
      this.color = color;
      this.hasColor = true;
   }

   @Generated
   public boolean isHasColor() {
      return this.hasColor;
   }

   @Generated
   public void setHasColor(boolean hasColor) {
      this.hasColor = hasColor;
   }

   @Generated
   public boolean isHasDistance() {
      return this.hasDistance;
   }

   @Generated
   public void setHasDistance(boolean hasDistance) {
      this.hasDistance = hasDistance;
   }

   @Generated
   public boolean isDisableFog() {
      return this.disableFog;
   }

   @Generated
   public void setDisableFog(boolean disableFog) {
      this.disableFog = disableFog;
   }

   @Generated
   public boolean isAffectFluids() {
      return this.affectFluids;
   }

   @Generated
   public void setAffectFluids(boolean affectFluids) {
      this.affectFluids = affectFluids;
   }

   @Generated
   public boolean isAffectStatus() {
      return this.affectStatus;
   }

   @Generated
   public void setAffectStatus(boolean affectStatus) {
      this.affectStatus = affectStatus;
   }

   @Generated
   public boolean isSyncSky() {
      return this.syncSky;
   }

   @Generated
   public void setSyncSky(boolean syncSky) {
      this.syncSky = syncSky;
   }
}
