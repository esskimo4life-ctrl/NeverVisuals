package dev.nevervisuals.implement.features.modules.hud;

import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.ArrayDeque;
import java.util.Deque;
import lombok.Generated;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;

public class Keystrokes extends Module {
   public final BooleanSetting showCps = new BooleanSetting("setting.keystrokes.cps.name", "setting.keystrokes.cps.desc").setValue(true);
   public final BooleanSetting showSpace = new BooleanSetting("setting.keystrokes.space.name", "setting.keystrokes.space.desc").setValue(true);
   public final ValueSetting draggableScale = new ValueSetting("setting.keystrokes.draggablescale.name", "setting.keystrokes.draggablescale.desc")
      .setValue(0.85F)
      .range(0.5F, 1.8F);

   private final Deque<Long> leftClicks = new ArrayDeque<>();
   private final Deque<Long> rightClicks = new ArrayDeque<>();

   public static Keystrokes getInstance() {
      return Instance.get(Keystrokes.class);
   }

   public Keystrokes() {
      super("module.keystrokes.name", ModuleCategory.HUD);
      this.setup(this.showCps, this.showSpace, this.draggableScale);
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.screen != null) {
         return;
      }
      if (event.type() == Type.MOUSE && event.action() == 1) {
         long now = System.currentTimeMillis();
         if (event.key() == 0) {
            this.leftClicks.addLast(now);
         } else if (event.key() == 1) {
            this.rightClicks.addLast(now);
         }
      }
   }

   public int getLeftCps() {
      return this.countRecent(this.leftClicks);
   }

   public int getRightCps() {
      return this.countRecent(this.rightClicks);
   }

   private int countRecent(Deque<Long> deque) {
      long cutoff = System.currentTimeMillis() - 1000L;
      while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
         deque.removeFirst();
      }
      return deque.size();
   }

   @Generated
   public ValueSetting getDraggableScale() {
      return this.draggableScale;
   }
}
