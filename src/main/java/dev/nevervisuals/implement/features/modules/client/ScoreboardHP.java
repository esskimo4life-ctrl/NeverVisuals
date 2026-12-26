package dev.nevervisuals.implement.features.modules.client;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.base.util.other.Instance;

public class ScoreboardHP extends Module {
   private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+(?:[.,]\\d+)?)");

   private final BooleanSetting parseBelowName = new BooleanSetting(
         "setting.scoreboardhp.belowname.name", "setting.scoreboardhp.belowname.desc"
      )
      .setValue(true);
   private final BooleanSetting includeAbsorption = new BooleanSetting(
         "setting.scoreboardhp.absorption.name", "setting.scoreboardhp.absorption.desc"
      )
      .setValue(true);

   public static ScoreboardHP getInstance() {
      return Instance.get(ScoreboardHP.class);
   }

   public ScoreboardHP() {
      super("module.scoreboardhp.name", ModuleCategory.CLIENT);
      this.setup(this.parseBelowName, this.includeAbsorption);
   }

   public static float getHealth(LivingEntity entity) {
      if (entity == null) {
         return 0.0F;
      }
      ScoreboardHP instance = getInstance();
      float fallback = entity.getHealth() + (instance == null || instance.includeAbsorption.isValue() ? entity.getAbsorptionAmount() : 0.0F);
      if (instance == null || !instance.isEnabled() || !instance.parseBelowName.isValue()) {
         return fallback;
      }
      if (!(entity instanceof Player player) || mc.level == null) {
         return fallback;
      }

      Scoreboard scoreboard = mc.level.getScoreboard();
      if (scoreboard == null) {
         return fallback;
      }

      Objective objective = scoreboard.getDisplayObjective(DisplaySlot.BELOW_NAME);
      if (objective == null) {
         return fallback;
      }

      ReadOnlyScoreInfo info = scoreboard.getPlayerScoreInfo(ScoreHolder.forNameOnly(player.getScoreboardName()), objective);
      if (info == null) {
         return fallback;
      }

      int rawValue = info.value();
      if (rawValue > 0) {
         float sbHp = rawValue;
         if (sbHp > 0.0F && sbHp <= 1000.0F) {
            return sbHp;
         }
      }

      String title = objective.getDisplayName().getString();
      if (title != null && !title.isEmpty()) {
         Matcher matcher = NUMBER_PATTERN.matcher(title);
         if (matcher.find() && rawValue > 0) {
            return rawValue;
         }
      }

      return fallback;
   }
}
