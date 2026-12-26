package dev.nevervisuals.api.feature.module;

import java.util.function.Consumer;
import lombok.Generated;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.feature.module.setting.Setting;
import dev.nevervisuals.api.feature.module.setting.SettingRepository;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.notification.NotificationService;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.DecelerateAnimation;
import dev.nevervisuals.api.system.localization.LocalizationManager;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.QuickImports;

public class Module extends SettingRepository implements QuickImports {
   private final String name;
   private final String visibleName;
   private final Category category;
   private final boolean showEnable;
   private final boolean canBind;
   private final Animation animation = new DecelerateAnimation().setMs(150).setValue(1.0);
   private int key = -1;
   private int type = 1;
   public boolean state;
   private boolean hidden = false;
   public boolean expanded = false;
   private static Consumer<Module> globalStateChangeListener;

   public Module(String name, Category category) {
      this.name = name;
      this.category = category;
      this.visibleName = name;
      this.showEnable = true;
      this.canBind = true;
      this.initializeModule();
   }

   public Module(String name, Category category, boolean showEnable, boolean canBind) {
      this.name = name;
      this.category = category;
      this.visibleName = name;
      this.showEnable = showEnable;
      this.canBind = canBind;
      this.initializeModule();
   }

   @Deprecated(forRemoval = true)
   public Module(String name, Category category, boolean showEnable) {
      this(name, category, showEnable, true);
   }

   @Deprecated(forRemoval = true)
   public Module(String name, String visibleName, Category category) {
      this.name = name;
      this.visibleName = visibleName;
      this.category = category;
      this.showEnable = true;
      this.canBind = true;
      this.initializeModule();
   }

   @Deprecated(forRemoval = true)
   public Module(String name, String visibleName, Category category, boolean showEnable) {
      this.name = name;
      this.visibleName = visibleName;
      this.category = category;
      this.showEnable = showEnable;
      this.canBind = true;
      this.initializeModule();
   }

   @Deprecated(forRemoval = true)
   public Module(String name, String visibleName, Category category, boolean showEnable, boolean canBind) {
      this.name = name;
      this.visibleName = visibleName;
      this.category = category;
      this.showEnable = showEnable;
      this.canBind = canBind;
      this.initializeModule();
   }

   public void switchState() {
      this.setState(!this.state);
   }

   public void setState(boolean state) {
      this.animation.setDirection(state ? Direction.FORWARDS : Direction.BACKWARDS);
      if (state != this.state) {
         this.state = state;
         this.handleStateChange();
         this.notifyStateChange();
      }
   }

   private void notifyStateChange() {
      if (globalStateChangeListener != null) {
         globalStateChangeListener.accept(this);
      }
   }

   public void setKey(int key) {
      if (this.key != key) {
         this.key = key;
         this.notifyStateChange();
      }
   }

   public void setStateSilent(boolean state) {
      this.animation.setDirection(state ? Direction.FORWARDS : Direction.BACKWARDS);
      if (state != this.state) {
         this.state = state;
         this.toggleSilent(this.isEnabled());
      }
   }

   private void handleStateChange() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         String localizedName = this.getLocalizedName();
         NotificationService notifications = NotificationService.getInstance();
         if (this.state) {
            String message = LocalizationManager.getInstance()
               .getFormatted("notification.module.enabled", ChatFormatting.GREEN + localizedName + ChatFormatting.RESET);
            if (notifications != null) {
               notifications.show(message, 2000L, SoundManager.ENABLE_MODULE);
            }

            this.activate();
         } else {
            String message = LocalizationManager.getInstance()
               .getFormatted("notification.module.disabled", ChatFormatting.RED + localizedName + ChatFormatting.RESET);
            if (notifications != null) {
               notifications.show(message, 2000L, SoundManager.DISABLE_MODULE);
            }

            this.deactivate();
         }
      }

      this.toggleSilent(this.isEnabled());
   }

   private void toggleSilent(boolean activate) {
      EventManager eventManager = EventManager.getInstance();
      if (eventManager != null) {
         if (activate) {
            eventManager.register(this);
         } else {
            eventManager.unregister(this);
         }
      }
   }

   private void initializeModule() {
      if (!this.showEnable) {
         this.toggleSilent(true);
      } else {
         this.animation.setDirection(Direction.BACKWARDS);
      }
   }

   public boolean isEnabled() {
      return !this.showEnable || this.state;
   }

   public boolean isVisible() {
      return !this.hidden;
   }

   public void setHidden(boolean hidden) {
      this.hidden = hidden;
   }

   public void activate() {
   }

   public void deactivate() {
   }

   @Override
   public final void setup(Setting... settings) {
      String moduleContext = this.extractModuleContext(this.name);

      for (Setting setting : settings) {
         this.setModuleContextRecursive(setting, moduleContext);
      }

      super.setup(settings);
   }

   private String extractModuleContext(String moduleName) {
      if (moduleName != null && moduleName.startsWith("module.") && moduleName.endsWith(".name")) {
         String withoutPrefix = moduleName.substring(7);
         return withoutPrefix.substring(0, withoutPrefix.length() - 5);
      } else {
         return moduleName;
      }
   }

   private void setModuleContextRecursive(Setting setting, String moduleName) {
      setting.setModuleContext(moduleName);
      if (setting instanceof GroupSetting group) {
         for (Setting subSetting : group.getSubSettings()) {
            this.setModuleContextRecursive(subSetting, moduleName);
         }
      }
   }

   private Identifier icon;

   public Module icon(Identifier icon) {
      this.icon = icon;
      return this;
   }

   /** Optional full-colour icon shown in the ClickGUI next to the module name (e.g. server logos). */
   public java.util.List<Identifier> getMenuIcons() {
      Identifier icon = getIcon();
      return icon == null ? java.util.List.of() : java.util.List.of(icon);
   }

   public Identifier getIcon() {
      return this.icon;
   }

   public String getVisibleName() {
      String translated = LocalizationManager.getInstance().get(this.visibleName);
      return translated.equals(this.visibleName) ? this.visibleName : translated;
   }

   @Deprecated
   public String getLocalizedName() {
      return this.getVisibleName();
   }

   public String getDescription() {
      return ModuleDescription.getDescription(this);
   }

   public String getVisibleNameKey() {
      return this.visibleName;
   }

   public String getIdentifier() {
      return this.extractModuleContext(this.name);
   }

   @Generated
   public String getName() {
      return this.name;
   }

   @Generated
   public Category getCategory() {
      return this.category;
   }

   @Generated
   public boolean isShowEnable() {
      return this.showEnable;
   }

   @Generated
   public boolean isCanBind() {
      return this.canBind;
   }

   @Generated
   public Animation getAnimation() {
      return this.animation;
   }

   @Generated
   public int getKey() {
      return this.key;
   }

   @Generated
   public int getType() {
      return this.type;
   }

   @Generated
   public boolean isState() {
      return this.state;
   }

   @Generated
   public boolean isHidden() {
      return this.hidden;
   }

   @Generated
   public boolean isExpanded() {
      return this.expanded;
   }

   @Generated
   public void setType(int type) {
      this.type = type;
   }

   @Generated
   public void setExpanded(boolean expanded) {
      this.expanded = expanded;
   }

   @Generated
   public static void setGlobalStateChangeListener(Consumer<Module> globalStateChangeListener) {
      Module.globalStateChangeListener = globalStateChangeListener;
   }
}
