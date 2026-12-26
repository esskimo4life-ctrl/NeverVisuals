package dev.nevervisuals.implement.features.modules.visuals;

import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.repository.friend.FriendUtils;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.entity.VisibleUtils;
import dev.nevervisuals.base.util.math.MathUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.client.ScoreboardHP;

public class NameTags extends Module {
   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
   };

   private final ValueSetting scale = new ValueSetting("setting.nametags.scale.name", "setting.nametags.scale.desc")
      .setValue(1.0F)
      .range(0.5F, 2.0F);
   private final BooleanSetting showArmor = new BooleanSetting("setting.nametags.armor.name", "setting.nametags.armor.desc").setValue(true);
   private final BooleanSetting showHeldItems = new BooleanSetting("setting.nametags.held.name", "setting.nametags.held.desc").setValue(true);
   private final BooleanSetting showEnchants = new BooleanSetting("setting.nametags.enchants.name", "setting.nametags.enchants.desc").setValue(true);
   private final BooleanSetting showHealth = new BooleanSetting("setting.nametags.health.name", "setting.nametags.health.desc").setValue(true);
   private final BooleanSetting showDistance = new BooleanSetting("setting.nametags.distance.name", "setting.nametags.distance.desc").setValue(true);
   private final BooleanSetting showItems = new BooleanSetting("setting.nametags.items.name", "setting.nametags.items.desc").setValue(false);
   private final BooleanSetting showSelf = new BooleanSetting("setting.nametags.self.name", "setting.nametags.self.desc").setValue(false);

   public static NameTags getInstance() {
      return Instance.get(NameTags.class);
   }

   public NameTags() {
      super("module.nametags.name", ModuleCategory.VISUALS);
      this.setup(this.scale, this.showArmor, this.showHeldItems, this.showEnchants, this.showHealth, this.showDistance, this.showItems, this.showSelf);
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         return;
      }

      GuiGraphics context = event.getDrawContext();
      Vec3 camPos = mc.gameRenderer.getMainCamera().position();

      for (Entity entity : mc.level.entitiesForRendering()) {
         if (entity instanceof Player player) {
            if (player == mc.player && (!this.showSelf.isValue() || mc.options.getCameraType().isFirstPerson())) {
               continue;
            }
            if ((player.isInvisible() || player.isInvisibleTo(mc.player) || player.hasEffect(MobEffects.INVISIBILITY)) && !this.hasArmor(player)) {
               continue;
            }
            if (!this.isLineOfSightVisible(camPos, player)) {
               continue;
            }
            if (!ProjectionUtil.canSee(player.getBoundingBox())) {
               continue;
            }
            Vec3 interp = MathUtil.interpolate(player);
            Vec3 tagWorld = new Vec3(interp.x, interp.y + player.getBbHeight() + 0.35, interp.z);
            Vec3 screen = ProjectionUtil.worldSpaceToScreenSpace(tagWorld);
            if (screen.z <= 0.0 || screen.z >= 1.0) {
               continue;
            }
            this.renderPlayerTag(context, player, (float)screen.x, (float)screen.y);
         } else if (this.showItems.isValue() && entity instanceof ItemEntity itemEntity) {
            if (!this.isLineOfSightVisible(camPos, itemEntity)) {
               continue;
            }
            if (!ProjectionUtil.canSee(itemEntity.getBoundingBox())) {
               continue;
            }
            Vec3 interp = MathUtil.interpolate(itemEntity);
            Vec3 screen = ProjectionUtil.worldSpaceToScreenSpace(new Vec3(interp.x, interp.y + itemEntity.getBbHeight() + 0.25, interp.z));
            if (screen.z <= 0.0 || screen.z >= 1.0) {
               continue;
            }
            this.renderItemEntityTag(context, itemEntity, (float)screen.x, (float)screen.y);
         }
      }
   }

   /**
    * Anti-wallhack check: never render tags through solid blocks.
    */
   private boolean hasArmor(Player player) {
      for (EquipmentSlot slot : ARMOR_SLOTS) {
         if (!player.getItemBySlot(slot).isEmpty()) {
            return true;
         }
      }
      return false;
   }

   private boolean isLineOfSightVisible(Vec3 camPos, Entity target) {
      if (mc.level == null || mc.player == null) {
         return false;
      }
      Vec3 eye = target.getEyePosition();
      Vec3 chest = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
      return this.canSeePoint(camPos, eye) || this.canSeePoint(camPos, chest);
   }

   private boolean canSeePoint(Vec3 camPos, Vec3 targetPt) {
      HitResult hit = mc.level.clip(new ClipContext(camPos, targetPt, Block.COLLIDER, Fluid.NONE, mc.player));
      if (hit.getType() == Type.MISS) {
         return true;
      }
      double targetDistSq = camPos.distanceToSqr(targetPt);
      double hitDistSq = camPos.distanceToSqr(hit.getLocation());
      return hitDistSq >= targetDistSq - 0.25;
   }

   private void renderPlayerTag(GuiGraphics context, Player player, float screenX, float screenY) {
      boolean isFriend = FriendUtils.isFriend(player);
      String name = VisibleUtils.getDisplayName(player);
      float hp = ScoreboardHP.getHealth(player);
      String hpStr = String.format(Locale.US, "%.1f", hp).replace(".0", "");
      int dist = Math.round(mc.player.distanceTo(player));

      StringBuilder label = new StringBuilder();
      if (isFriend) {
         label.append("[F] ");
      }
      label.append(name);
      if (this.showHealth.isValue()) {
         label.append(" ").append(hpStr).append("❤");
      }
      if (this.showDistance.isValue()) {
         label.append(" ").append(dist).append("m");
      }

      String text = label.toString();
      FontRenderer font = Fonts.getSize(13);
      float textW = font.getStringWidth(text);
      float textH = font.getActualTextHeight(text);
      float padX = 5.0F;
      float padY = 2.5F;
      float boxW = textW + padX * 2.0F;
      float boxH = Math.max(13.0F, textH + padY * 2.0F);
      float s = this.scale.getValue();

      Matrix3x2fStack matrix = context.pose();
      matrix.pushMatrix();
      matrix.translate(screenX, screenY);
      matrix.scale(s, s);

      float x = -boxW / 2.0F;
      float y = -boxH;

      int textColor = isFriend ? 0xFF86EFAC : 0xFFFFFFFF;
      int bgColor = ColorUtil.getBlurRect(0.75F);
      float round = 3.5F;

      blur.render(
         ShapeProperties.create(matrix, x, y, boxW, boxH)
            .round(round)
            .thickness(0.0F)
            .softness(1.0F)
            .color(bgColor)
            .build()
      );

      font.drawCenteredInRow(matrix, text, x, y, boxW, boxH, textColor);

      this.renderEquipment(context, matrix, player, y);
      matrix.popMatrix();
   }

   private void renderEquipment(GuiGraphics context, Matrix3x2fStack matrix, Player player, float tagTopY) {
      List<ItemStack> items = new ArrayList<>();
      if (this.showHeldItems.isValue()) {
         ItemStack main = player.getMainHandItem();
         if (!main.isEmpty()) {
            items.add(main);
         }
      }
      if (this.showArmor.isValue()) {
         for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack armor = player.getItemBySlot(slot);
            if (!armor.isEmpty()) {
               items.add(armor);
            }
         }
      }
      if (this.showHeldItems.isValue()) {
         ItemStack off = player.getOffhandItem();
         if (!off.isEmpty()) {
            items.add(off);
         }
      }

      if (items.isEmpty()) {
         return;
      }

      float slotSize = 14.0F;
      float totalW = items.size() * slotSize;
      float startX = -totalW / 2.0F;
      float itemY = tagTopY - 17.0F;
      FontRenderer enchFont = Fonts.getSize(9);

      for (int i = 0; i < items.size(); i++) {
         ItemStack stack = items.get(i);
         float ix = startX + i * slotSize;
         matrix.pushMatrix();
         matrix.translate(ix, itemY);
         matrix.scale(0.8F, 0.8F);
         context.renderItem(stack, 0, 0);
         context.renderItemDecorations(mc.font, stack, 0, 0);
         matrix.popMatrix();

         if (this.showEnchants.isValue()) {
            String ench = this.shortEnchants(stack);
            if (!ench.isEmpty()) {
               enchFont.drawString(matrix, ench, ix + 1.0F, itemY - 7.0F, 0xFFE2E8F0);
            }
         }
      }
   }

   private String shortEnchants(ItemStack stack) {
      ItemEnchantments enchants = EnchantmentHelper.getEnchantmentsForCrafting(stack);
      if (enchants.isEmpty()) {
         return "";
      }
      StringBuilder sb = new StringBuilder();
      int count = 0;
      for (Entry<Holder<Enchantment>> entry : enchants.entrySet()) {
         String key = entry.getKey().getRegisteredName();
         String shortCode = this.abbreviateEnchant(key);
         if (shortCode != null) {
            if (count > 0) {
               sb.append(' ');
            }
            sb.append(shortCode).append(entry.getIntValue());
            count++;
            if (count >= 2) {
               break;
            }
         }
      }
      return sb.toString();
   }

   private String abbreviateEnchant(String id) {
      if (id.contains("protection")) return "P";
      if (id.contains("sharpness")) return "S";
      if (id.contains("unbreaking")) return "U";
      if (id.contains("power")) return "Pw";
      if (id.contains("efficiency")) return "E";
      if (id.contains("feather_falling")) return "FF";
      if (id.contains("fire_aspect")) return "FA";
      if (id.contains("mending")) return "M";
      return null;
   }

   private void renderItemEntityTag(GuiGraphics context, ItemEntity itemEntity, float screenX, float screenY) {
      ItemStack stack = itemEntity.getItem();
      if (stack.isEmpty()) {
         return;
      }
      String name = stack.getHoverName().getString();
      if (stack.getCount() > 1) {
         name = name + " x" + stack.getCount();
      }
      FontRenderer font = Fonts.getSize(12);
      float w = font.getStringWidth(name) + 8.0F;
      float h = 13.0F;
      float s = this.scale.getValue();
      Matrix3x2fStack matrix = context.pose();
      matrix.pushMatrix();
      matrix.translate(screenX, screenY);
      matrix.scale(s, s);
      rectangle.render(ShapeProperties.create(matrix, -w / 2.0F, -h, w, h).round(2.5F).color(0xA0101218).build());
      font.drawCenteredInRow(matrix, name, -w / 2.0F, -h, w, h, 0xFFFFFFFF);
      matrix.popMatrix();
   }
}
