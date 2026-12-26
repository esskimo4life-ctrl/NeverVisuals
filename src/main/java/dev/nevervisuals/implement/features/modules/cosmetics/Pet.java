package dev.nevervisuals.implement.features.modules.cosmetics;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.cosmetics.CosmeticStyleData;
import dev.nevervisuals.base.util.render.cosmetics.PetWalker;

public class Pet extends Module {
   public final SelectSetting style = new SelectSetting("setting.pet.style.name", "setting.pet.style.desc")
      .value(PetWalker.NAMES).selected(PetWalker.NAMES[0])
      .onChange(name -> normalizeStyle(name));

   private void normalizeStyle(String name) {
      if (!style.getList().contains(name)) style.setSelected(PetWalker.NAMES[0]);
   }
   public final BooleanSetting baby = new BooleanSetting("Baby Size", "Use compact baby model when supported").setValue(true);
   public final ValueSetting scale = new ValueSetting("Scale", "Pet size multiplier").setValue(1.0F).range(0.5F, 1.8F);
   public final BooleanSetting showOnFriends = new BooleanSetting("Show On Friends", "Render walking pets for friends").setValue(true);

   public static Pet getInstance() {
      return Instance.get(Pet.class);
   }

   public Pet() {
      super("module.pet.name", ModuleCategory.COSMETICS);
      this.setup(this.style, this.baby, this.scale, this.showOnFriends);
   }

   public CosmeticStyleData toCosmeticData() {
      return new CosmeticStyleData(this.style.getSelected(), 0xFFFFFFFF, false, this.scale.getValue(), this.baby.isValue());
   }

   @Override
   public void deactivate() {
      super.deactivate();
      PetWalker.clear();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (this.isEnabled()) {
         PetWalker.tick(mc);
      }
   }

   @EventHandler
   public void onLeaveWorld(PlayerLeaveWorldEvent event) {
      PetWalker.clear();
   }
}
