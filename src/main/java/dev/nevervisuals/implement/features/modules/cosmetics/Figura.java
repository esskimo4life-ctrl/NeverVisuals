package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.cosmetics.figura.FiguraManager;
import dev.nevervisuals.implement.features.modules.cosmetics.figura.FiguraScreen;

/**
 * Figura module (17 bundled avatars auto-extracted to figura/avatars/).
 */
public class Figura extends Module {
   public final ButtonSetting openGallery = new ButtonSetting("setting.figura.open.name", "setting.figura.open.desc")
      .onClick(() -> {
         if (mc != null) mc.setScreen(new FiguraScreen(mc.screen));
      });
   public final SelectSetting quickAvatar = new SelectSetting("setting.figura.avatar.name", "setting.figura.avatar.desc")
      .value(FiguraManager.BUNDLED_AVATARS)
      .selected("None")
      .onChange(id -> {
         if (id != null && !"None".equalsIgnoreCase(id) && !this.isEnabled()) {
            this.setState(true);
         }
         FiguraManager.getInstance().equipAvatar(id);
      });
   public final ButtonSetting extractAvatars = new ButtonSetting("setting.figura.extract.name", "setting.figura.extract.desc")
      .onClick(() -> FiguraManager.getInstance().scanAvatars());

   public static Figura getInstance() {
      return Instance.get(Figura.class);
   }

   public Figura() {
      super("module.figura.name", ModuleCategory.COSMETICS);
      this.setup(this.openGallery, this.quickAvatar, this.extractAvatars);
      FiguraManager.getInstance().init();
   }

   @Override
   public void activate() {
      super.activate();
      FiguraManager mgr = FiguraManager.getInstance();
      mgr.init();
      if (mgr.getActiveBbModel() == null) {
         String sel = this.quickAvatar.getSelected();
         String target = (sel != null && !"None".equalsIgnoreCase(sel)) ? sel : mgr.getEquippedAvatarId();
         if (target != null && !target.isBlank() && !"None".equalsIgnoreCase(target)) {
            mgr.equipAvatar(target);
         }
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinWorldEvent event) {
      FiguraManager.getInstance().onJoin();
   }
}
