package dev.nevervisuals.implement.menu.styled;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.lwjgl.glfw.GLFW;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.setting.Setting;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.MultiSelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.TextSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.other.StringUtil;

/**
 * Interactive widget renderer and input dispatcher for all NeverVisuals module settings.
 */
public final class SettingWidgets implements QuickImports {
   private static final int[] HUE_COLORS = new int[]{
      0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000
   };
   private static final int[] PRESET_COLORS = new int[]{
      0xFFFFFFFF, 0xFF7B61FF, 0xFF38BDF8, 0xFF4ADE80, 0xFFFACC15, 0xFFFF4D6D
   };

   private final Set<Setting> expandedGroups = new HashSet<>();
   private final Set<Setting> expandedDropdowns = new HashSet<>();
   private ColorSetting openColorSetting;
   private MultiColorSetting openMultiColorSetting;
   private int activeMultiColorIndex;

   private ValueSetting draggingSlider;
   private float dragSliderX;
   private float dragSliderW;

   private ColorSetting draggingColor;
   private int dragColorPart; // 1=SV, 2=Hue, 3=Alpha
   private float dragColorX;
   private float dragColorY;
   private float dragColorW;
   private float dragColorH;

   private TextSetting focusedText;
   private BindSetting listeningBindSetting;
   private Module listeningModuleBind;
   private final UiAnim.Registry anims = new UiAnim.Registry();
   private long lastAnimNanos = 0L;
   private float animDt = 0.016F;

   private record HitArea(float x, float y, float w, float h, int action, Object payload, Object extra) {
      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private static final int ACT_BOOL = 1;
   private static final int ACT_SLIDER = 2;
   private static final int ACT_SELECT_TOGGLE = 3;
   private static final int ACT_SELECT_OPT = 4;
   private static final int ACT_MULTI_TOGGLE = 5;
   private static final int ACT_MULTI_OPT = 6;
   private static final int ACT_COLOR_TOGGLE = 7;
   private static final int ACT_MULTICOLOR_SWATCH = 8;
   private static final int ACT_COLOR_SV = 9;
   private static final int ACT_COLOR_HUE = 10;
   private static final int ACT_COLOR_ALPHA = 11;
   private static final int ACT_COLOR_PRESET = 12;
   private static final int ACT_GROUP_EXPAND = 13;
   private static final int ACT_TEXT = 15;
   private static final int ACT_BIND = 16;
   private static final int ACT_BUTTON = 17;

   private final List<HitArea> hitAreas = new ArrayList<>();

   public void clearTransientFocus() {
      this.focusedText = null;
      this.listeningBindSetting = null;
      this.listeningModuleBind = null;
      this.draggingSlider = null;
      this.draggingColor = null;
   }

   public boolean isCapturingInput() {
      return this.focusedText != null || this.listeningBindSetting != null || this.listeningModuleBind != null;
   }

   public void startModuleBind(Module module) {
      this.focusedText = null;
      this.listeningBindSetting = null;
      this.listeningModuleBind = this.listeningModuleBind == module ? null : module;
   }

   public Module getListeningModuleBind() {
      return this.listeningModuleBind;
   }

   public void resetHitAreas() {
      this.hitAreas.clear();
   }

   public float measureSettingsHeight(List<Setting> settings, float w) {
      float total = 0.0F;
      int vis = 0;
      for (Setting s : settings) {
         if (s != null && s.isVisible()) {
            total += this.measureSettingHeight(s, w);
            vis++;
         }
      }
      if (vis > 1) {
         total += (vis - 1) * 1.0F;
      }
      return total;
   }

   public float measureSettingsHeight(List<Setting> settings) {
      return this.measureSettingsHeight(settings, 190.0F);
   }

   private boolean canInlineSelect(SelectSetting sel, float w) {
      List<String> raw = sel.getList();
      if (raw == null || raw.size() < 2 || raw.size() > 3) {
         return false;
      }
      List<String> loc = sel.getListLocalized();
      FontRenderer sf = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      float total = 4.0F;
      for (int i = 0; i < raw.size(); i++) {
         String label = loc != null && i < loc.size() ? loc.get(i) : raw.get(i);
         total += sf.getStringWidth(label) + 12.0F;
      }
      return total <= Math.max(76.0F, w * 0.62F);
   }

   private float measureSettingHeight(Setting s, float w) {
      if (s instanceof BooleanSetting || s instanceof BindSetting || s instanceof ButtonSetting) {
         return 18.0F;
      }
      if (s instanceof ValueSetting) {
         return 24.0F;
      }
      if (s instanceof TextSetting) {
         return 26.0F;
      }
      if (s instanceof SelectSetting sel) {
         if (this.canInlineSelect(sel, w)) {
            return 18.0F;
         }
         float h = 18.0F;
         if (this.expandedDropdowns.contains(sel) && sel.getList() != null) {
            int count = sel.getList().size();
            h += ((count + 1) / 2) * 18.0F + 3.0F;
         }
         return h;
      }
      if (s instanceof MultiSelectSetting ms) {
         float h = 18.0F;
         if (this.expandedDropdowns.contains(ms) && ms.getList() != null) {
            int rows = Math.max(1, (ms.getList().size() + 1) / 2);
            h += rows * 14.0F + 3.0F;
         }
         return h;
      }
      if (s instanceof ColorSetting cs) {
         return this.openColorSetting == cs ? 104.0F : 18.0F;
      }
      if (s instanceof MultiColorSetting mcs) {
         return this.openMultiColorSetting == mcs ? 108.0F : 19.0F;
      }
      if (s instanceof GroupSetting gs) {
         float h = 18.0F;
         if (this.expandedGroups.contains(gs)) {
            h += this.measureSettingsHeight(gs.getSubSettings(), w - 6.0F) + 3.0F;
         }
         return h;
      }
      return 18.0F;
   }

   public float renderSettings(
      Object matrix, List<Setting> settings, float x, float y, float w, UiPalette p, int mouseX, int mouseY
   ) {
      long now = System.nanoTime();
      this.animDt = this.lastAnimNanos == 0L ? 0.016F : Math.clamp((now - this.lastAnimNanos) * 1.0E-9F, 0.001F, 0.05F);
      this.lastAnimNanos = now;
      float curY = y;
      int rendered = 0;
      for (Setting s : settings) {
         if (s != null && s.isVisible()) {
            if (rendered > 0) {
               rectangle.render(ShapeProperties.create(matrix, x, curY, w, 0.55F).color(p.divider).build());
               curY += 1.0F;
            }
            curY += this.renderSetting(matrix, s, x, curY, w, p, mouseX, mouseY);
            rendered++;
         }
      }
      return curY - y;
   }

   private float renderSetting(
      Object matrix, Setting s, float x, float y, float w, UiPalette p, int mouseX, int mouseY
   ) {
      FontRenderer labelFont = Fonts.getSize(11, Fonts.Type.INTER_BOLD);
      FontRenderer smallFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      String name = s.getName();

      if (s instanceof BooleanSetting bs) {
         labelFont.drawStringWithScroll(matrix, name, x, y + 4.5F, Math.max(20.0F, w - 30.0F), p.textSecondary);
         float tProg = this.anims.get("bool:" + System.identityHashCode(bs), bs.isValue() ? 1.0F : 0.0F, 18.0F);
         p.drawSwitchAnimated(matrix, x + w - 24.0F, y + 2.25F, tProg);
         this.hitAreas.add(new HitArea(x, y, w, 18.0F, ACT_BOOL, bs, null));
         return 18.0F;
      }

      if (s instanceof ValueSetting vs) {
         vs = dev.nevervisuals.api.feature.draggable.AbstractDraggable.scaleControl(vs);
         String valStr = vs.isInteger()
            ? String.valueOf(vs.getInt())
            : String.format(Locale.US, "%.2f", vs.getValue()).replaceAll("\\.?0+$", "");
         if (valStr.isEmpty()) {
            valStr = "0";
         }
         float trackW = Math.max(64.0F, w * 0.48F);
         float trackX = x + w - trackW;
         float trackY = y + 14.5F;
         float trackH = 2.6F;
         float valW = smallFont.getStringWidth(valStr);
         labelFont.drawStringWithScroll(matrix, name, x, y + 7.0F, Math.max(20.0F, trackX - x - 6.0F), p.textSecondary);
         Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawString(matrix, valStr, x + w - valW, y + 1.5F, p.textPrimary);

         float ratio = vs.getMax() > vs.getMin() ? Math.max(0.0F, Math.min(1.0F, (vs.getValue() - vs.getMin()) / (vs.getMax() - vs.getMin()))) : 0.0F;
         rectangle.render(ShapeProperties.create(matrix, trackX, trackY, trackW, trackH).round(trackH * 0.5F).color(0xFF23252E).build());
         float fillW = Math.max(trackH, trackW * ratio);
         rectangle.render(
            ShapeProperties.create(matrix, trackX, trackY, fillW, trackH)
               .round(trackH * 0.5F)
               .color(p.accent)
               .build()
         );
         float knobS = 6.5F;
         float knobX = trackX + Math.max(0.0F, Math.min(trackW - knobS, trackW * ratio - knobS * 0.5F));
         float knobY = trackY + trackH * 0.5F - knobS * 0.5F;
         rectangle.render(
            ShapeProperties.create(matrix, knobX, knobY, knobS, knobS)
               .round(knobS * 0.5F)
               .thickness(1.4F)
               .outlineColor(p.accent)
               .color(0xFF131419)
               .build()
         );
         this.hitAreas.add(new HitArea(trackX - 4.0F, y + 4.0F, trackW + 8.0F, 18.0F, ACT_SLIDER, vs, new float[]{trackX, trackW}));
         return 24.0F;
      }

      if (s instanceof SelectSetting sel) {
         List<String> raw = sel.getList();
         List<String> loc = sel.getListLocalized();
         if (this.canInlineSelect(sel, w)) {
            FontRenderer segFont = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
            float[] segWs = new float[raw.size()];
            float totalW = 4.0F;
            for (int i = 0; i < raw.size(); i++) {
               String label = loc != null && i < loc.size() ? loc.get(i) : raw.get(i);
               segWs[i] = segFont.getStringWidth(label) + 12.0F;
               totalW += segWs[i];
            }
            float boxX = x + w - totalW;
            float boxY = y + 2.0F;
            float boxH = 14.0F;
            labelFont.drawStringWithScroll(matrix, name, x, y + 4.5F, Math.max(20.0F, boxX - x - 6.0F), p.textSecondary);
            rectangle.render(
               ShapeProperties.create(matrix, boxX, boxY, totalW, boxH)
                  .round(5.5F)
                  .thickness(0.6F)
                  .outlineColor(0xFF252731)
                  .color(0xFF1A1B22)
                  .build()
            );
            float sx = boxX + 2.0F;
            for (int i = 0; i < raw.size(); i++) {
               String opt = raw.get(i);
               String label = loc != null && i < loc.size() ? loc.get(i) : opt;
               boolean active = opt.equals(sel.getSelected());
               if (active) {
                  rectangle.render(
                     ShapeProperties.create(matrix, sx, boxY + 1.5F, segWs[i], boxH - 3.0F)
                        .round(4.0F)
                        .color(p.accent)
                        .build()
                  );
               }
               segFont.drawCenteredInRow(matrix, label, sx, boxY + 1.5F, segWs[i], boxH - 3.0F, active ? UiPalette.contrastText(p.accent) : 0xFF7A7D8A);
               this.hitAreas.add(new HitArea(sx, boxY, segWs[i], boxH, ACT_SELECT_OPT, sel, opt));
               sx += segWs[i];
            }
            return 18.0F;
         }

         String selText = sel.getSelectedLocalized() != null ? sel.getSelectedLocalized() : "";
         float pillW = Math.min(w * 0.56F, Math.max(40.0F, smallFont.getStringWidth(selText) + 14.0F));
         float pillX = x + w - pillW;
         labelFont.drawStringWithScroll(matrix, name, x, y + 4.5F, Math.max(20.0F, w - pillW - 6.0F), p.textSecondary);
         boolean open = this.expandedDropdowns.contains(sel);
         float ctrlR = 6.0F;
         p.drawControl(matrix, pillX, y + 1.5F, pillW, 13.5F, ctrlR, open);
         smallFont.drawStringWithScroll(matrix, selText, pillX + 5.0F, y + 4.5F, pillW - 10.0F, p.textPrimary);
         this.hitAreas.add(new HitArea(pillX, y + 1.0F, pillW, 15.0F, ACT_SELECT_TOGGLE, sel, null));

         float used = 18.0F;
         if (open && raw != null) {
            if (!raw.isEmpty()) {
               int columns = Math.min(2, raw.size());
               float step = (w + 3.0F) / columns;
               for (int i = 0; i < raw.size(); i++) {
                  String option = raw.get(i);
                  String label = loc != null && i < loc.size() ? loc.get(i) : option;
                  float left = x + i % columns * step;
                  float top = y + 18.0F + i / columns * 18.0F;
                  boolean active = option.equals(sel.getSelected());
                  if (active) {
                     rectangle.render(ShapeProperties.create(matrix, left, top, step - 3, 15).round(5).color(p.accent).build());
                  } else {
                     p.drawControl(matrix, left, top, step - 3, 15, 5, false);
                  }
                  smallFont.drawStringWithScroll(matrix, label, left + 5, top + 4, step - 13, active ? UiPalette.contrastText(p.accent) : p.textSecondary);
                  this.hitAreas.add(new HitArea(left, top, step - 3, 15, ACT_SELECT_OPT, sel, option));
               }
               return used + ((raw.size() + 1) / 2) * 18.0F + 3.0F;
            }
            float optY = y + 17.0F;
            p.drawControl(matrix, x + 4.0F, optY, w - 4.0F, raw.size() * 13.0F + 2.0F, 7.0F, false);
            for (int i = 0; i < raw.size(); i++) {
               String rawOpt = raw.get(i);
               String dispOpt = loc != null && i < loc.size() ? loc.get(i) : rawOpt;
               boolean selected = rawOpt.equals(sel.getSelected());
               float rowY = optY + 1.0F + i * 13.0F;
               if (selected) {
                  rectangle.render(
                     ShapeProperties.create(matrix, x + 6.0F, rowY, w - 8.0F, 12.0F)
                        .round(5.0F)
                        .color(p.accent)
                        .build()
                  );
               }
               int rowCol = selected ? UiPalette.contrastText(p.accent) : p.textSecondary;
               smallFont.drawStringWithScroll(matrix, dispOpt, x + 10.0F, rowY + 3.0F, w - 16.0F, rowCol);
               this.hitAreas.add(new HitArea(x + 6.0F, rowY, w - 8.0F, 12.5F, ACT_SELECT_OPT, sel, rawOpt));
            }
            used += raw.size() * 13.0F + 3.0F;
         }
         return used;
      }

      if (s instanceof MultiSelectSetting ms) {
         int count = ms.getSelected() != null ? ms.getSelected().size() : 0;
         String badge = count + " выбр.";
         float pillW = Math.max(36.0F, smallFont.getStringWidth(badge) + 12.0F);
         float pillX = x + w - pillW;
         labelFont.drawStringWithScroll(matrix, name, x, y + 4.5F, Math.max(20.0F, w - pillW - 6.0F), p.textSecondary);
         boolean open = this.expandedDropdowns.contains(ms);
         p.drawControl(matrix, pillX, y + 1.5F, pillW, 13.5F, 4.0F, open);
         smallFont.drawCenteredInRow(matrix, badge, pillX, y + 1.5F, pillW, 13.5F, p.textPrimary);
         this.hitAreas.add(new HitArea(pillX, y + 1.0F, pillW, 15.0F, ACT_MULTI_TOGGLE, ms, null));

         float used = 18.0F;
         if (open && ms.getList() != null) {
            List<String> raw = ms.getList();
            List<String> loc = ms.getListLocalized();
            float chipW = (w - 6.0F) / 2.0F;
            float optY = y + 17.0F;
            for (int i = 0; i < raw.size(); i++) {
               int col = i % 2;
               int row = i / 2;
               float cx = x + 2.0F + col * (chipW + 2.0F);
               float cy = optY + row * 14.0F;
               String rawOpt = raw.get(i);
               String dispOpt = loc != null && i < loc.size() ? loc.get(i) : rawOpt;
               boolean on = ms.isSelected(rawOpt);
               p.drawControl(matrix, cx, cy, chipW, 12.0F, 3.5F, on);
               smallFont.drawStringWithScroll(matrix, dispOpt, cx + 4.0F, cy + 2.5F, chipW - 8.0F, on ? p.textPrimary : p.textSecondary);
               this.hitAreas.add(new HitArea(cx, cy, chipW, 12.5F, ACT_MULTI_OPT, ms, rawOpt));
            }
            int rows = Math.max(1, (raw.size() + 1) / 2);
            used += rows * 14.0F + 3.0F;
         }
         return used;
      }

      if (s instanceof ColorSetting cs) {
         labelFont.drawStringWithScroll(matrix, name, x, y + 4.5F, Math.max(20.0F, w - 26.0F), p.textSecondary);
         rectangle.render(
            ShapeProperties.create(matrix, x + w - 18.0F, y + 2.5F, 18.0F, 11.0F)
               .round(3.5F)
               .thickness(0.7F)
               .outlineColor(this.openColorSetting == cs ? p.accent : p.ctrlBorder)
               .color(cs.getColor())
               .build()
         );
         this.hitAreas.add(new HitArea(x, y, w, 16.0F, ACT_COLOR_TOGGLE, cs, null));
         if (this.openColorSetting == cs) {
            this.renderInlineColorPicker(matrix, cs, x, y + 18.0F, w, p);
            return 104.0F;
         }
         return 18.0F;
      }

      if (s instanceof MultiColorSetting mcs) {
         List<ColorSetting> list = mcs.getColors();
         float swatchesW = Math.min(w * 0.55F, list.size() * 14.0F);
         labelFont.drawStringWithScroll(matrix, name, x, y + 4.5F, Math.max(20.0F, w - swatchesW - 6.0F), p.textSecondary);
         float sx = x + w - list.size() * 13.0F;
         for (int i = 0; i < list.size(); i++) {
            ColorSetting c = list.get(i);
            boolean sel = this.openMultiColorSetting == mcs && this.activeMultiColorIndex == i;
            rectangle.render(
               ShapeProperties.create(matrix, sx + i * 13.0F, y + 3.0F, 11.0F, 11.0F)
                  .round(3.0F)
                  .thickness(sel ? 1.0F : 0.6F)
                  .outlineColor(sel ? p.accent : p.ctrlBorder)
                  .color(c.getColor())
                  .build()
            );
            this.hitAreas.add(new HitArea(sx + i * 13.0F, y + 2.0F, 12.0F, 13.0F, ACT_MULTICOLOR_SWATCH, mcs, i));
         }
         if (this.openMultiColorSetting == mcs && !list.isEmpty()) {
            int idx = Math.max(0, Math.min(this.activeMultiColorIndex, list.size() - 1));
            this.renderInlineColorPicker(matrix, list.get(idx), x, y + 19.0F, w, p);
            return 108.0F;
         }
         return 19.0F;
      }

      if (s instanceof GroupSetting gs) {
         boolean expanded = this.expandedGroups.contains(gs);
         p.drawControl(matrix, x, y + 1.0F, w, 15.0F, 4.5F, expanded);
         labelFont.drawStringWithScroll(matrix, name, x + 5.0F, y + 4.5F, Math.max(20.0F, w - 22.0F), p.textPrimary);
         smallFont.drawCenteredInRow(matrix, expanded ? "-" : "+", x + w - 14.0F, y + 1.0F, 14.0F, 15.0F, expanded ? p.accent : p.textSecondary);
         this.hitAreas.add(new HitArea(x, y + 1.0F, w, 15.0F, ACT_GROUP_EXPAND, gs, null));
         float used = 18.0F;
         if (expanded) {
            float subH = this.renderSettings(matrix, gs.getSubSettings(), x + 6.0F, y + 19.0F, w - 6.0F, p, mouseX, mouseY);
            rectangle.render(ShapeProperties.create(matrix, x + 2.0F, y + 19.0F, 1.0F, Math.max(4.0F, subH - 2.0F)).color(p.divider).build());
            used += subH + 3.0F;
         }
         return used;
      }

      if (s instanceof TextSetting ts) {
         boolean focused = this.focusedText == ts;
         labelFont.drawStringWithScroll(matrix, name, x, y + 2.0F, w, p.textSecondary);
         p.drawControl(matrix, x, y + 11.0F, w, 13.5F, 4.0F, focused);
         String txt = ts.getText() != null ? ts.getText() : "";
         String disp = focused && (System.currentTimeMillis() / 500L) % 2L == 0L ? txt + "|" : txt;
         smallFont.drawStringWithScroll(matrix, disp.isEmpty() ? "..." : disp, x + 4.5F, y + 14.0F, w - 9.0F, disp.isEmpty() ? p.textSecondary : p.textPrimary);
         this.hitAreas.add(new HitArea(x, y + 10.0F, w, 15.0F, ACT_TEXT, ts, null));
         return 26.0F;
      }

      if (s instanceof BindSetting bs) {
         boolean listening = this.listeningBindSetting == bs;
         String keyLabel = listening ? "..." : (bs.getKey() < 0 ? "Нет" : StringUtil.getBindName(bs.getKey()));
         float kw = Math.max(28.0F, smallFont.getStringWidth(keyLabel) + 10.0F);
         labelFont.drawStringWithScroll(matrix, name, x, y + 4.5F, Math.max(20.0F, w - kw - 6.0F), p.textSecondary);
         p.drawControl(matrix, x + w - kw, y + 1.5F, kw, 13.5F, 4.0F, listening);
         smallFont.drawCenteredInRow(matrix, keyLabel, x + w - kw, y + 1.5F, kw, 13.5F, listening ? p.accent : p.textPrimary);
         this.hitAreas.add(new HitArea(x + w - kw, y + 1.0F, kw, 15.0F, ACT_BIND, bs, null));
         return 18.0F;
      }

      if (s instanceof ButtonSetting btn) {
         String rawBtn = btn.getButtonName();
         String btnLabel = rawBtn != null && !rawBtn.isEmpty() ? rawBtn : name;
         if (rawBtn != null && !rawBtn.isEmpty() && !btnLabel.equals(name)) {
            float pillW = Math.min(w * 0.48F, Math.max(54.0F, smallFont.getStringWidth(btnLabel) + 18.0F));
            float pillX = x + w - pillW;
            boolean hovered = mouseX >= pillX && mouseX <= pillX + pillW && mouseY >= y + 1.0F && mouseY <= y + 16.0F;
            labelFont.drawStringWithScroll(matrix, name, x, y + 4.5F, Math.max(20.0F, w - pillW - 8.0F), p.textSecondary);
            p.drawControl(matrix, pillX, y + 1.5F, pillW, 14.0F, 4.5F, true);
            if (hovered) {
               rectangle.render(ShapeProperties.create(matrix, pillX, y + 1.5F, pillW, 14.0F).round(4.5F).color(0xFF20222C).build());
            }
            smallFont.drawCenteredInRow(matrix, btnLabel, pillX, y + 1.5F, pillW, 14.0F, hovered ? 0xFFFFFFFF : p.textPrimary);
            this.hitAreas.add(new HitArea(pillX, y + 1.0F, pillW, 15.0F, ACT_BUTTON, btn, null));
         } else {
            boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y + 1.5F && mouseY <= y + 15.5F;
            p.drawControl(matrix, x, y + 1.5F, w, 14.0F, 4.5F, hovered);
            smallFont.drawCenteredInRow(matrix, btnLabel, x, y + 1.5F, w, 14.0F, p.textPrimary);
            this.hitAreas.add(new HitArea(x, y + 1.5F, w, 14.0F, ACT_BUTTON, btn, null));
         }
         return 18.0F;
      }

      return 18.0F;
   }

   private void renderInlineColorPicker(Object matrix, ColorSetting cs, float x, float y, float w, UiPalette p) {
      float svH = 44.0F;
      int pureHue = Color.HSBtoRGB(cs.getHue(), 1.0F, 1.0F) | 0xFF000000;
      rectangle.render(
         ShapeProperties.create(matrix, x, y, w, svH)
            .round(4.0F)
            .color(0xFF000000, 0xFFFFFFFF, 0xFF000000, pureHue)
            .build()
      );
      float curX = x + cs.getSaturation() * w;
      float curY = y + (1.0F - cs.getBrightness()) * svH;
      rectangle.render(
         ShapeProperties.create(matrix, curX - 2.5F, curY - 2.5F, 5.0F, 5.0F)
            .round(2.5F)
            .thickness(0.8F)
            .outlineColor(0xFF000000)
            .color(0xFFFFFFFF)
            .build()
      );
      this.hitAreas.add(new HitArea(x, y, w, svH, ACT_COLOR_SV, cs, new float[]{x, y, w, svH}));

      float hueY = y + svH + 4.0F;
      float segW = w / 6.0F;
      for (int i = 0; i < 6; i++) {
         int c1 = HUE_COLORS[i];
         int c2 = HUE_COLORS[i + 1];
         rectangle.render(
            ShapeProperties.create(matrix, x + i * segW, hueY, segW + 0.5F, 6.0F)
               .color(c1, c1, c2, c2)
               .build()
         );
      }
      float hx = x + Math.max(0.0F, Math.min(w - 3.0F, cs.getHue() * w - 1.5F));
      rectangle.render(ShapeProperties.create(matrix, hx, hueY - 1.0F, 3.0F, 8.0F).round(1.5F).color(0xFFFFFFFF).build());
      this.hitAreas.add(new HitArea(x, hueY - 1.0F, w, 8.0F, ACT_COLOR_HUE, cs, new float[]{x, hueY, w, 6.0F}));

      float alphaY = hueY + 9.0F;
      int rgbZero = cs.getColorWithAlpha() & 0x00FFFFFF;
      int rgbFull = rgbZero | 0xFF000000;
      rectangle.render(
         ShapeProperties.create(matrix, x, alphaY, w, 6.0F)
            .round(2.5F)
            .color(rgbZero, rgbZero, rgbFull, rgbFull)
            .build()
      );
      float ax = x + Math.max(0.0F, Math.min(w - 3.0F, cs.getAlpha() * w - 1.5F));
      rectangle.render(ShapeProperties.create(matrix, ax, alphaY - 1.0F, 3.0F, 8.0F).round(1.5F).color(0xFFFFFFFF).build());
      this.hitAreas.add(new HitArea(x, alphaY - 1.0F, w, 8.0F, ACT_COLOR_ALPHA, cs, new float[]{x, alphaY, w, 6.0F}));

      float presetY = y + svH + 22.0F;
      float gap = 3.0F;
      float swW = (w - gap * (PRESET_COLORS.length - 1)) / PRESET_COLORS.length;
      for (int i = 0; i < PRESET_COLORS.length; i++) {
         int pc = PRESET_COLORS[i];
         float px = x + i * (swW + gap);
         boolean active = (cs.getColor() & 0xFFFFFF) == (pc & 0xFFFFFF);
         rectangle.render(
            ShapeProperties.create(matrix, px, presetY, swW, 11.0F)
               .round(3.0F)
               .thickness(active ? 1.0F : 0.6F)
               .outlineColor(active ? p.accent : p.ctrlBorder)
               .color(pc)
               .build()
         );
         this.hitAreas.add(new HitArea(px, presetY, swW, 11.0F, ACT_COLOR_PRESET, cs, pc));
      }
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (this.listeningBindSetting != null) {
         if (button > 1) {
            this.listeningBindSetting.setKey(button);
         }
         this.listeningBindSetting = null;
         return true;
      }
      if (this.listeningModuleBind != null) {
         if (button > 1) {
            this.listeningModuleBind.setKey(button);
         }
         this.listeningModuleBind = null;
         return true;
      }

      for (int i = this.hitAreas.size() - 1; i >= 0; i--) {
         HitArea area = this.hitAreas.get(i);
         if (!area.contains(mouseX, mouseY)) {
            continue;
         }
         switch (area.action) {
            case ACT_BOOL -> {
               BooleanSetting bs = (BooleanSetting)area.payload;
               bs.setValue(!bs.isValue());
               this.focusedText = null;
               return true;
            }
            case ACT_SLIDER -> {
               ValueSetting vs = (ValueSetting)area.payload;
               float[] b = (float[])area.extra;
               this.draggingSlider = vs;
               this.dragSliderX = b[0];
               this.dragSliderW = b[1];
               this.updateSliderValue(mouseX);
               this.focusedText = null;
               return true;
            }
            case ACT_SELECT_TOGGLE -> {
               SelectSetting sel = (SelectSetting)area.payload;
               if (!this.expandedDropdowns.remove(sel)) {
                  this.expandedDropdowns.add(sel);
               }
               this.focusedText = null;
               return true;
            }
            case ACT_SELECT_OPT -> {
               SelectSetting sel = (SelectSetting)area.payload;
               sel.setSelected((String)area.extra);
               this.expandedDropdowns.remove(sel);
               return true;
            }
            case ACT_MULTI_TOGGLE -> {
               MultiSelectSetting ms = (MultiSelectSetting)area.payload;
               if (!this.expandedDropdowns.remove(ms)) {
                  this.expandedDropdowns.add(ms);
               }
               this.focusedText = null;
               return true;
            }
            case ACT_MULTI_OPT -> {
               MultiSelectSetting ms = (MultiSelectSetting)area.payload;
               String opt = (String)area.extra;
               List<String> updated = ms.getSelected() != null ? new ArrayList<>(ms.getSelected()) : new ArrayList<>();
               if (updated.contains(opt)) {
                  updated.remove(opt);
               } else {
                  updated.add(opt);
               }
               ms.selected(updated.toArray(new String[0]));
               return true;
            }
            case ACT_COLOR_TOGGLE -> {
               ColorSetting cs = (ColorSetting)area.payload;
               this.openMultiColorSetting = null;
               this.openColorSetting = this.openColorSetting == cs ? null : cs;
               this.focusedText = null;
               return true;
            }
            case ACT_MULTICOLOR_SWATCH -> {
               MultiColorSetting mcs = (MultiColorSetting)area.payload;
               int idx = (Integer)area.extra;
               this.openColorSetting = null;
               if (this.openMultiColorSetting == mcs && this.activeMultiColorIndex == idx) {
                  this.openMultiColorSetting = null;
               } else {
                  this.openMultiColorSetting = mcs;
                  this.activeMultiColorIndex = idx;
               }
               this.focusedText = null;
               return true;
            }
            case ACT_COLOR_SV -> {
               float[] b = (float[])area.extra;
               this.startColorDrag((ColorSetting)area.payload, 1, b[0], b[1], b[2], b[3], mouseX, mouseY);
               return true;
            }
            case ACT_COLOR_HUE -> {
               float[] b = (float[])area.extra;
               this.startColorDrag((ColorSetting)area.payload, 2, b[0], b[1], b[2], b[3], mouseX, mouseY);
               return true;
            }
            case ACT_COLOR_ALPHA -> {
               float[] b = (float[])area.extra;
               this.startColorDrag((ColorSetting)area.payload, 3, b[0], b[1], b[2], b[3], mouseX, mouseY);
               return true;
            }
            case ACT_COLOR_PRESET -> {
               ColorSetting cs = (ColorSetting)area.payload;
               cs.setColor((Integer)area.extra);
               return true;
            }
            case ACT_GROUP_EXPAND -> {
               GroupSetting gs = (GroupSetting)area.payload;
               if (!this.expandedGroups.remove(gs)) {
                  this.expandedGroups.add(gs);
               }
               this.focusedText = null;
               return true;
            }
            case ACT_TEXT -> {
               this.focusedText = (TextSetting)area.payload;
               this.listeningBindSetting = null;
               this.listeningModuleBind = null;
               return true;
            }
            case ACT_BIND -> {
               BindSetting bs = (BindSetting)area.payload;
               this.listeningBindSetting = this.listeningBindSetting == bs ? null : bs;
               this.listeningModuleBind = null;
               this.focusedText = null;
               return true;
            }
            case ACT_BUTTON -> {
               ButtonSetting btn = (ButtonSetting)area.payload;
               if (btn.getRunnable() != null) {
                  btn.getRunnable().run();
               }
               this.focusedText = null;
               return true;
            }
         }
      }

      this.focusedText = null;
      return false;
   }

   private void startColorDrag(ColorSetting cs, int part, float x, float y, float w, float h, double mx, double my) {
      this.draggingColor = cs;
      this.dragColorPart = part;
      this.dragColorX = x;
      this.dragColorY = y;
      this.dragColorW = w;
      this.dragColorH = h;
      this.updateColorDrag(mx, my);
   }

   public boolean mouseDragged(double mouseX, double mouseY) {
      if (this.draggingSlider != null) {
         this.updateSliderValue(mouseX);
         return true;
      }
      if (this.draggingColor != null) {
         this.updateColorDrag(mouseX, mouseY);
         return true;
      }
      return false;
   }

   public void mouseReleased() {
      this.draggingSlider = null;
      this.draggingColor = null;
   }

   private void updateSliderValue(double mouseX) {
      if (this.draggingSlider == null || this.dragSliderW <= 0.0F) {
         return;
      }
      float ratio = Math.max(0.0F, Math.min(1.0F, (float)(mouseX - this.dragSliderX) / this.dragSliderW));
      float raw = this.draggingSlider.getMin() + ratio * (this.draggingSlider.getMax() - this.draggingSlider.getMin());
      if (this.draggingSlider.isInteger()) {
         this.draggingSlider.setValue(Math.round(raw));
      } else {
         this.draggingSlider.setValue(Math.round(raw * 100.0F) / 100.0F);
      }
   }

   private void updateColorDrag(double mx, double my) {
      if (this.draggingColor == null) {
         return;
      }
      float nx = Math.max(0.0F, Math.min(1.0F, (float)(mx - this.dragColorX) / Math.max(1.0F, this.dragColorW)));
      float ny = Math.max(0.0F, Math.min(1.0F, (float)(my - this.dragColorY) / Math.max(1.0F, this.dragColorH)));
      float savedHue = this.draggingColor.getHue();
      if (this.dragColorPart == 1) {
         this.draggingColor.setSaturation(nx);
         this.draggingColor.setBrightness(1.0F - ny);
      } else if (this.dragColorPart == 2) {
         this.draggingColor.setHue(Math.min(0.999F, nx));
      } else if (this.dragColorPart == 3) {
         this.draggingColor.setAlpha(nx);
      }
      this.draggingColor.setColor(this.draggingColor.getColor());
      if (this.dragColorPart != 2) {
         this.draggingColor.setHue(savedHue);
      }
   }

   public boolean keyPressed(int keyCode, int modifiers) {
      if (this.listeningBindSetting != null) {
         int next = (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE) ? -1 : keyCode;
         this.listeningBindSetting.setKey(next);
         this.listeningBindSetting = null;
         return true;
      }
      if (this.listeningModuleBind != null) {
         int next = (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE) ? -1 : keyCode;
         this.listeningModuleBind.setKey(next);
         this.listeningModuleBind = null;
         return true;
      }
      if (this.focusedText != null) {
         String cur = this.focusedText.getText() != null ? this.focusedText.getText() : "";
         if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) {
            this.focusedText = null;
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_V && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            if (mc != null && mc.keyboardHandler != null) {
               String clip = mc.keyboardHandler.getClipboard();
               if (clip != null && !clip.isEmpty()) {
                  String clean = clip.replace("\r", "").replace("\n", " ");
                  String next = cur + clean;
                  if (next.length() > this.focusedText.getMax()) {
                     next = next.substring(0, this.focusedText.getMax());
                  }
                  this.focusedText.setText(next);
               }
            }
            return true;
         }
         if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !cur.isEmpty()) {
            this.focusedText.setText(cur.substring(0, cur.length() - 1));
            return true;
         }
      }
      return false;
   }

   public boolean charTyped(char chr) {
      if (this.focusedText != null && chr >= 32) {
         String cur = this.focusedText.getText() != null ? this.focusedText.getText() : "";
         if (cur.length() < this.focusedText.getMax()) {
            this.focusedText.setText(cur + chr);
         }
         return true;
      }
      return false;
   }
}
