package dev.nevervisuals.implement.features.modules.visuals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.media.Karaoke;
import dev.nevervisuals.api.system.media.LyricsService;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.hud.NowPlaying;

public class WorldLyrics extends Module {
   private static final long LEAD_MS = 150L;
   private static final float IN_TIME = 0.42F;
   private static final float OUT_TIME = 0.45F;

   private final ValueSetting size = new ValueSetting("setting.worldlyrics.size.name", "setting.worldlyrics.size.desc")
      .setValue(1.0F)
      .range(0.4F, 2.5F);
   private final ValueSetting distance = new ValueSetting("setting.worldlyrics.distance.name", "setting.worldlyrics.distance.desc")
      .setValue(6.0F)
      .range(2.0F, 16.0F);
   private final ValueSetting height = new ValueSetting("setting.worldlyrics.height.name", "setting.worldlyrics.height.desc")
      .setValue(1.6F)
      .range(-2.0F, 5.0F);
   private final BooleanSetting follow = new BooleanSetting("setting.worldlyrics.follow.name", "setting.worldlyrics.follow.desc")
      .setValue(true);
   private final ValueSetting viewCone = new ValueSetting("setting.worldlyrics.viewcone.name", "setting.worldlyrics.viewcone.desc")
      .setValue(45.0F)
      .range(15.0F, 90.0F)
      .visible(this.follow::isValue);
   private final ColorSetting sungColor = new ColorSetting("setting.worldlyrics.sungcolor.name", "setting.worldlyrics.sungcolor.desc")
      .setColor(0xFFFFFFFF);
   private final ColorSetting sungColor2 = new ColorSetting("setting.worldlyrics.sungcolor2.name", "setting.worldlyrics.sungcolor2.desc")
      .setColor(0xFF7DD3FC);
   private final ColorSetting idleColor = new ColorSetting("setting.worldlyrics.idlecolor.name", "setting.worldlyrics.idlecolor.desc")
      .setColor(0x99CBD5E1);
   private final BooleanSetting glow = new BooleanSetting("setting.worldlyrics.glow.name", "setting.worldlyrics.glow.desc")
      .setValue(true);
   private final BooleanSetting showTitle = new BooleanSetting("setting.worldlyrics.showtitle.name", "setting.worldlyrics.showtitle.desc")
      .setValue(true);

   private double anchorX;
   private double anchorY;
   private double anchorZ;
   private boolean anchored;
   private boolean newLine;
   private long lastNanos = -1L;
   private String lastShownKey = "";
   private String prevLineText = "";
   private String nextLineText = "";
   private List<Karaoke.Word> activeWords = List.of();
   private boolean activeKaraoke = false;
   private long activeBornNanos = 0L;

   public static WorldLyrics getInstance() {
      return Instance.get(WorldLyrics.class);
   }

   public WorldLyrics() {
      super("module.worldlyrics.name", ModuleCategory.VISUALS);
      this.setup(this.size, this.distance, this.height, this.follow, this.viewCone, this.sungColor, this.sungColor2, this.idleColor, this.glow, this.showTitle);
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.anchored = false;
      this.activeWords = List.of();
      this.lastShownKey = "";
      this.prevLineText = "";
      this.nextLineText = "";
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.level == null) {
         return;
      }

      NowPlaying np = NowPlaying.getInstance();
      if (np == null) {
         return;
      }
      np.ensurePolling();

      long now = System.nanoTime();
      float dt = this.lastNanos > 0L ? Math.min(0.1F, (float)(now - this.lastNanos) / 1.0E9F) : 0.0F;
      this.lastNanos = now;

      this.updateActiveLine(np, now);
      if (this.activeWords.isEmpty()) {
         return;
      }

      this.updateAnchor(mc.player, event.getPartialTicks(), dt);
      Vec3 anchor = new Vec3(this.anchorX, this.anchorY, this.anchorZ);
      Vec3 projected = ProjectionUtil.worldSpaceToScreenSpace(anchor);
      if (projected.z <= 0.0 || projected.z >= 1.0) {
         return;
      }

      double camDist = mc.player.getEyePosition(event.getPartialTicks()).distanceTo(anchor);
      float nearFade = Math.max(0.0F, Math.min(1.0F, (float)((camDist - 0.8) / 1.2)));
      if (nearFade <= 0.02F) {
         return;
      }

      float ageSec = (float)(now - this.activeBornNanos) / 1.0E9F;
      float inProg = Math.min(1.0F, ageSec / IN_TIME);
      float easeIn = 1.0F - (1.0F - inProg) * (1.0F - inProg) * (1.0F - inProg);
      float alpha = nearFade * easeIn;

      float distScale = (float)Math.max(0.55, Math.min(2.2, this.size.getValue() * 7.0 / Math.max(2.0, camDist)));
      int fontSize = Math.max(12, Math.min(44, Math.round(20.0F * distScale)));
      FontRenderer mainFont = Fonts.getSize(fontSize, Fonts.Type.INTER_BOLD);
      FontRenderer subFont = Fonts.getSize(Math.max(10, Math.round(fontSize * 0.65F)), Fonts.Type.INTER_DEFAULT);

      long posMs = np.getInterpolatedPositionMs();
      Matrix3x2fStack matrix = event.getDrawContext().pose();
      float cx = (float)projected.x;
      float cy = (float)projected.y + (1.0F - easeIn) * 8.0F;

      if (this.showTitle.isValue() && !np.getTitle().isEmpty() && this.activeKaraoke) {
         String header = np.getArtist().isEmpty() ? np.getTitle() : np.getArtist() + " - " + np.getTitle();
         float hw = subFont.getStringWidth(header);
         subFont.drawString(matrix, header, cx - hw * 0.5F, cy - fontSize * 1.45F, ColorUtil.multAlpha(this.sungColor2.getColor(), alpha * 0.72F));
      }

      if (!this.prevLineText.isEmpty()) {
         float pw = subFont.getStringWidth(this.prevLineText);
         subFont.drawString(matrix, this.prevLineText, cx - pw * 0.5F, cy - fontSize * 0.82F, ColorUtil.multAlpha(this.idleColor.getColor(), alpha * 0.45F));
      }

      float spaceW = mainFont.getStringWidth(" ");
      float totalW = 0.0F;
      float[] wordWidths = new float[this.activeWords.size()];
      for (int i = 0; i < this.activeWords.size(); i++) {
         wordWidths[i] = mainFont.getStringWidth(this.activeWords.get(i).text());
         totalW += wordWidths[i] + (i > 0 ? spaceW : 0.0F);
      }

      if (this.glow.isValue()) {
         int glowCol = ColorUtil.multAlpha(this.sungColor2.getColor(), alpha * 0.18F);
         float padX = 10.0F * distScale;
         float padY = 4.0F * distScale;
         rectangle.render(
            ShapeProperties.create(matrix, cx - totalW * 0.5F - padX, cy - padY, totalW + padX * 2.0F, fontSize * 0.85F + padY * 2.0F)
               .round(8.0F * distScale)
               .color(glowCol)
               .build()
         );
      }

      float cursorX = cx - totalW * 0.5F;
      for (int i = 0; i < this.activeWords.size(); i++) {
         Karaoke.Word w = this.activeWords.get(i);
         float progress = this.activeKaraoke ? w.progress(posMs) : 1.0F;
         int c1 = this.sungColor.getColor();
         int c2 = this.sungColor2.getColor();
         float wave = (float)(0.5 + 0.5 * Math.sin(i * 0.65 + System.currentTimeMillis() / 320.0));
         int sungCol = ColorUtil.overCol(c1, c2, wave);
         int idleCol = this.idleColor.getColor();

         if (!this.activeKaraoke) {
            mainFont.drawString(matrix, w.text(), cursorX, cy, ColorUtil.multAlpha(sungCol, alpha));
         } else if (progress >= 0.98F) {
            mainFont.drawString(matrix, w.text(), cursorX, cy, ColorUtil.multAlpha(sungCol, alpha));
         } else if (progress <= 0.02F) {
            mainFont.drawString(matrix, w.text(), cursorX, cy, ColorUtil.multAlpha(idleCol, alpha * 0.68F));
         } else {
            String txt = w.text();
            int splitIdx = Math.max(0, Math.min(txt.length(), Math.round(txt.length() * progress)));
            String sungPart = txt.substring(0, splitIdx);
            String idlePart = txt.substring(splitIdx);
            float ox = cursorX;
            if (!sungPart.isEmpty()) {
               mainFont.drawString(matrix, sungPart, ox, cy, ColorUtil.multAlpha(sungCol, alpha));
               ox += mainFont.getStringWidth(sungPart);
            }
            if (!idlePart.isEmpty()) {
               mainFont.drawString(matrix, idlePart, ox, cy, ColorUtil.multAlpha(idleCol, alpha * 0.68F));
            }
         }
         cursorX += wordWidths[i] + spaceW;
      }

      if (!this.nextLineText.isEmpty()) {
         float nw = subFont.getStringWidth(this.nextLineText);
         subFont.drawString(matrix, this.nextLineText, cx - nw * 0.5F, cy + fontSize * 0.92F, ColorUtil.multAlpha(this.idleColor.getColor(), alpha * 0.45F));
      }
   }

   private void updateActiveLine(NowPlaying np, long nowNanos) {
      String key = "";
      List<Karaoke.Word> words = List.of();
      boolean karaoke = false;
      String prev = "";
      String next = "";

      if (!np.getTitle().isEmpty() && (np.isPlaying() || np.pausedForMs() < 4000L)) {
         LyricsService.Lyrics lyrics = np.getLyrics();
         long posMs = np.getInterpolatedPositionMs() + LEAD_MS;
         int idx = lyrics == null ? -1 : lyrics.indexAt(posMs);
         if (idx >= 0 && !lyrics.lines().get(idx).text().isBlank()) {
            key = np.getTrackKey() + "#" + idx;
            words = Karaoke.words(lyrics, idx);
            karaoke = true;
            if (idx > 0) {
               prev = lyrics.lines().get(idx - 1).text();
            }
            if (idx + 1 < lyrics.lines().size()) {
               next = lyrics.lines().get(idx + 1).text();
            }
         } else if (this.showTitle.isValue()) {
            key = np.getTrackKey() + "#title";
            List<Karaoke.Word> list = new ArrayList<>();
            for (String part : np.getTitle().split("\\s+")) {
               if (!part.isBlank()) {
                  list.add(new Karaoke.Word(part, 0L, 0L));
               }
            }
            words = list;
            prev = np.getArtist();
            next = lyrics == null ? "" : (lyrics.lines().isEmpty() ? "" : lyrics.lines().get(0).text());
         }
      }

      if (!key.equals(this.lastShownKey)) {
         this.lastShownKey = key;
         this.activeWords = List.copyOf(words);
         this.activeKaraoke = karaoke;
         this.prevLineText = prev;
         this.nextLineText = next;
         this.activeBornNanos = nowNanos;
         if (!words.isEmpty()) {
            this.newLine = true;
         }
      }
   }

   private void updateAnchor(Player player, float partial, float dt) {
      Vec3 eye = player.getEyePosition(partial);
      double dist = this.distance.getValue();
      boolean spawn = !this.anchored;
      if (!spawn) {
         double dx = this.anchorX - eye.x;
         double dz = this.anchorZ - eye.z;
         double len = Math.sqrt(dx * dx + dz * dz);
         spawn = len > dist * 3.5 + 14.0 || Math.abs(this.anchorY - eye.y) > 10.0;
         if (!spawn && this.newLine && this.follow.isValue()) {
            spawn = !this.inView(player, partial, eye);
         }
      }

      this.newLine = false;
      if (spawn) {
         Vec3 look = player.getViewVector(partial);
         double rad = Math.toRadians(player.getViewYRot(partial));
         double fx = -Math.sin(rad);
         double fz = Math.cos(rad);
         double pitchY = Math.max(-0.55, Math.min(0.55, look.y)) * dist;
         this.anchorX = eye.x + fx * dist;
         this.anchorY = eye.y + pitchY + this.height.getValue() * (1.0 - Math.abs(look.y) * 0.5);
         this.anchorZ = eye.z + fz * dist;
         this.anchored = true;
      } else if (this.follow.isValue()) {
         Vec3 look = player.getViewVector(partial);
         double rad = Math.toRadians(player.getViewYRot(partial));
         double fx = -Math.sin(rad);
         double fz = Math.cos(rad);
         double pitchY = Math.max(-0.55, Math.min(0.55, look.y)) * dist;
         double tx = eye.x + fx * dist;
         double ty = eye.y + pitchY + this.height.getValue() * (1.0 - Math.abs(look.y) * 0.5);
         double tz = eye.z + fz * dist;
         double k = 1.0 - Math.exp(-dt * 2.2);
         this.anchorX += (tx - this.anchorX) * k;
         this.anchorY += (ty - this.anchorY) * k;
         this.anchorZ += (tz - this.anchorZ) * k;
      }
   }

   private boolean inView(Player player, float partial, Vec3 eye) {
      double dx = this.anchorX - eye.x;
      double dy = this.anchorY - eye.y;
      double dz = this.anchorZ - eye.z;
      double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (len < 0.001) {
         return false;
      }
      Vec3 look = player.getViewVector(partial);
      double cos = (dx * look.x + dy * look.y + dz * look.z) / len;
      return cos >= Math.cos(Math.toRadians(this.viewCone.getValue()));
   }
}
