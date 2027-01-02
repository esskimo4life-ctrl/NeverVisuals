package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmoteEditorScreen;
import dev.nevervisuals.implement.features.modules.cosmetics.emotion.EmotionManager;
import dev.nevervisuals.implement.features.modules.cosmetics.emotion.RadialMenuScreen;

/**
 * Emote Editor (147 bundled animations + custom pose editor + radial menu).
 */
public class EmoteEditor extends Module {
   public final ButtonSetting openEditor = new ButtonSetting("setting.emoteeditor.open.name", "setting.emoteeditor.open.desc")
      .onClick(() -> {
         if (mc != null) mc.setScreen(new EmoteEditorScreen(mc.screen));
      });
   public final ButtonSetting openWheel = new ButtonSetting("setting.emoteeditor.wheel.name", "setting.emoteeditor.wheel.desc")
      .onClick(() -> {
         if (mc != null) mc.setScreen(new RadialMenuScreen(mc.screen));
      });
   public final BindSetting wheelBind = new BindSetting("setting.emoteeditor.wheelbind.name", "setting.emoteeditor.wheelbind.desc");
   public final BooleanSetting stopOnMove = new BooleanSetting("setting.emoteeditor.stoponmove.name", "setting.emoteeditor.stoponmove.desc").setValue(true);
   public final BooleanSetting thirdPersonOnEmote = new BooleanSetting("setting.emoteeditor.thirdperson.name", "setting.emoteeditor.thirdperson.desc").setValue(true);

   public static EmoteEditor getInstance() {
      return Instance.get(EmoteEditor.class);
   }

   public EmoteEditor() {
      super("module.emoteeditor.name", ModuleCategory.COSMETICS);
      this.setup(this.openEditor, this.openWheel, this.wheelBind, this.stopOnMove, this.thirdPersonOnEmote);
   }

   @Override
   public void deactivate() {
      EmotionManager.stop();
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.screen != null) return;
      int k = this.wheelBind.getKey();
      if (k != -1 && event.isKeyDown(k)) {
         mc.setScreen(new RadialMenuScreen(null));
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!EmotionManager.isPlaying() || mc.player == null) return;
      // Ensure non-looping emotes expire even in 1st person when PlayerModel.setupAnim isn't called
      EmotionManager.getCurrentSeconds();
      if (!EmotionManager.isPlaying()) return;
      if (this.stopOnMove.isValue() && EmotionManager.getElapsedMs() > 350L) {
         double dx = mc.player.getX() - mc.player.xo;
         double dz = mc.player.getZ() - mc.player.zo;
         if (dx * dx + dz * dz > 0.0025 || mc.player.swinging || mc.player.isUsingItem()) {
            EmotionManager.stop();
         }
      }
   }
}
