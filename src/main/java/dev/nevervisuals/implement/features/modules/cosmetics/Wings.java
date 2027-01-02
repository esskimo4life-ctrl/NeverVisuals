package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.cosmetics.CosmeticStyleData;
import net.minecraft.resources.Identifier;

/**
 * Custom NeverVisuals realistic anatomical wings (Ангел, Ворон, Орёл, Феникс, Дракон).
 * Uses original painted 512x512 feather & leather membrane textures on curved 3D skeletal meshes.
 */
public class Wings extends Module {
   public static final String[] STYLE_NAMES = {"Ангел", "Ворон", "Орёл", "Феникс", "Дракон"};

   private static final Identifier TEX_ANGEL = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/wings/never_angel.png");
   private static final Identifier TEX_RAVEN = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/wings/never_raven.png");
   private static final Identifier TEX_EAGLE = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/wings/never_eagle.png");
   private static final Identifier TEX_PHOENIX = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/wings/never_phoenix.png");
   private static final Identifier TEX_DRAGON = Identifier.fromNamespaceAndPath("nevervisuals", "textures/cosmetics/wings/never_dragon.png");

   public final SelectSetting style = new SelectSetting("setting.wings.style.name", "setting.wings.style.desc")
      .value(STYLE_NAMES)
      .selected("Ангел");

   public final SelectSetting colorMode = new SelectSetting("setting.wings.colormode.name", "setting.wings.colormode.desc")
      .value("Натуральный", "Тема", "Свой")
      .selected("Натуральный");

   public final ColorSetting color = new ColorSetting("setting.wings.color.name", "setting.wings.color.desc")
      .value(0xFFFFFFFF)
      .visible(() -> this.colorMode.isSelected("Свой"));

   public final ValueSetting size = new ValueSetting("setting.wings.size.name", "setting.wings.size.desc")
      .setValue(1.05F)
      .range(0.5F, 1.8F);

   public final ValueSetting flapSpeed = new ValueSetting("setting.wings.speed.name", "setting.wings.speed.desc")
      .setValue(1.0F)
      .range(0.3F, 2.5F);

   public final BooleanSetting showOnFriends = new BooleanSetting("setting.wings.friends.name", "setting.wings.friends.desc")
      .setValue(true);

   public static Wings getInstance() {
      return Instance.get(Wings.class);
   }

   public Wings() {
      super("module.wings.name", ModuleCategory.COSMETICS);
      this.setup(this.style, this.colorMode, this.color, this.size, this.flapSpeed, this.showOnFriends);
   }

   public boolean isDragonStyle() {
      return "Дракон".equals(this.style.getSelected());
   }

   public Identifier resolveTexture() {
      String st = this.style.getSelected();
      if (st == null) return TEX_ANGEL;
      return switch (st) {
         case "Ворон" -> TEX_RAVEN;
         case "Орёл" -> TEX_EAGLE;
         case "Феникс" -> TEX_PHOENIX;
         case "Дракон" -> TEX_DRAGON;
         default -> TEX_ANGEL;
      };
   }

   public int resolveTint() {
      String cm = this.colorMode.getSelected();
      if ("Тема".equals(cm)) {
         return ColorUtil.getClientColor() | 0xFF000000;
      }
      if ("Свой".equals(cm)) {
         return this.color.getColor() | 0xFF000000;
      }
      return 0xFFFFFFFF;
   }

   public CosmeticStyleData toCosmeticData() {
      return new CosmeticStyleData(this.style.getSelected(), this.resolveTint(), false, this.size.getValue());
   }
}
