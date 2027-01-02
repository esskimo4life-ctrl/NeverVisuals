package dev.nevervisuals.implement.features.modules.visuals;

import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import java.util.IdentityHashMap;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * SmoothChat — silky 60–240Hz entrance animations, smooth scroll, duplicate stacking,
 * and NeverVisuals obsidian chat backdrop with left theme accent stripe.
 */
public class SmoothChat extends Module {
   public final BooleanSetting slideAnimation = new BooleanSetting("setting.smoothchat.slide.name", "setting.smoothchat.slide.desc")
      .setValue(true);

   public final SelectSetting slideStyle = new SelectSetting("setting.smoothchat.style.name", "setting.smoothchat.style.desc")
      .value("Слева", "Снизу", "Появление")
      .selected("Слева")
      .visible(() -> this.slideAnimation.isValue());

   public final ValueSetting animSpeed = new ValueSetting("setting.smoothchat.speed.name", "setting.smoothchat.speed.desc")
      .setValue(1.0F)
      .range(0.5F, 2.5F);

   public final BooleanSetting styledBackdrop = new BooleanSetting("setting.smoothchat.backdrop.name", "setting.smoothchat.backdrop.desc")
      .setValue(true);

   public final BooleanSetting stackDuplicates = new BooleanSetting("setting.smoothchat.stack.name", "setting.smoothchat.stack.desc")
      .setValue(true);

   public final BooleanSetting smoothScroll = new BooleanSetting("setting.smoothchat.scroll.name", "setting.smoothchat.scroll.desc")
      .setValue(true);

   private static final IdentityHashMap<FormattedCharSequence, Long> LINE_BIRTH_NS = new IdentityHashMap<>();
   private static float pushOffsetY = 0.0F;
   private static float scrollOffsetY = 0.0F;
   private static long lastFrameNs = 0L;

   private static String lastRawPlain = null;
   private static long lastRawTimeMs = 0L;
   private static int lastRepeatCount = 1;

   public static SmoothChat getInstance() {
      return Instance.get(SmoothChat.class);
   }

   public SmoothChat() {
      super("module.smoothchat.name", ModuleCategory.VISUALS);
      this.setup(this.slideAnimation, this.slideStyle, this.animSpeed, this.styledBackdrop, this.stackDuplicates, this.smoothScroll);
   }

   @Override
   public void deactivate() {
      LINE_BIRTH_NS.clear();
      pushOffsetY = 0.0F;
      scrollOffsetY = 0.0F;
      lastFrameNs = 0L;
      resetDuplicates();
   }

   public static void resetDuplicates() {
      lastRawPlain = null;
      lastRawTimeMs = 0L;
      lastRepeatCount = 1;
   }

   public static int checkDuplicate(String rawPlain) {
      SmoothChat mod = getInstance();
      if (mod == null || !mod.isEnabled() || !mod.stackDuplicates.isValue() || rawPlain == null || rawPlain.isBlank()) {
         return 0;
      }
      long now = System.currentTimeMillis();
      if (rawPlain.equals(lastRawPlain) && (now - lastRawTimeMs) < 30_000L) {
         lastRepeatCount++;
         lastRawTimeMs = now;
         return lastRepeatCount;
      }
      lastRawPlain = rawPlain;
      lastRawTimeMs = now;
      lastRepeatCount = 1;
      return 0;
   }

   public static void markLineAdded(FormattedCharSequence seq, int lineHeight) {
      if (seq == null) return;
      if (LINE_BIRTH_NS.size() > 260) {
         LINE_BIRTH_NS.clear();
      }
      LINE_BIRTH_NS.put(seq, System.nanoTime());
      SmoothChat mod = getInstance();
      if (mod != null && mod.isEnabled() && mod.slideAnimation.isValue() && "Снизу".equals(mod.slideStyle.getSelected())) {
         pushOffsetY = Math.min(36.0F, pushOffsetY + Math.max(8, lineHeight));
      }
   }

   public static void onScroll(int lines, int lineHeight) {
      SmoothChat mod = getInstance();
      if (mod != null && mod.isEnabled() && mod.smoothScroll.isValue()) {
         scrollOffsetY = Mth.clamp(scrollOffsetY - lines * Math.max(8, lineHeight), -48.0F, 48.0F);
      }
   }

   public static void tickFrame() {
      long now = System.nanoTime();
      float dt = lastFrameNs == 0L ? 0.016F : Mth.clamp((now - lastFrameNs) * 1.0E-9F, 0.001F, 0.05F);
      lastFrameNs = now;
      SmoothChat mod = getInstance();
      float speed = mod != null ? mod.animSpeed.getValue() : 1.0F;
      float k = 1.0F - (float)Math.exp(-dt * 14.0F * speed);
      pushOffsetY *= (1.0F - k);
      if (Math.abs(pushOffsetY) < 0.08F) pushOffsetY = 0.0F;
      scrollOffsetY *= (1.0F - k);
      if (Math.abs(scrollOffsetY) < 0.08F) scrollOffsetY = 0.0F;
   }

   public static float getVerticalOffset() {
      return pushOffsetY + scrollOffsetY;
   }

   public static float getLineEase(FormattedCharSequence seq) {
      SmoothChat mod = getInstance();
      if (mod == null || !mod.isEnabled() || !mod.slideAnimation.isValue() || seq == null) {
         return 1.0F;
      }
      Long birth = LINE_BIRTH_NS.get(seq);
      if (birth == null) {
         return 1.0F;
      }
      float dur = 0.28F / Math.max(0.35F, mod.animSpeed.getValue());
      float t = (System.nanoTime() - birth) * 1.0E-9F / dur;
      if (t >= 1.0F) {
         return 1.0F;
      }
      if (t <= 0.0F) {
         return 0.0F;
      }
      float inv = 1.0F - t;
      return 1.0F - inv * inv * inv;
   }
}
