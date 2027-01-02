package dev.nevervisuals.implement.features.modules.client.scripts;

import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.implement.features.modules.client.scripts.ai.AiAuthManager;
import dev.nevervisuals.implement.features.modules.client.scripts.ai.AiChatAgent;
import dev.nevervisuals.implement.features.modules.client.scripts.ai.AiProvider;
import dev.nevervisuals.implement.features.modules.client.scripts.mcp.ScriptMcpServer;
import dev.nevervisuals.implement.menu.styled.NeverStyledScreen;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import dev.nevervisuals.implement.menu.styled.UiPalette;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Theme-synced NeverVisuals AI Scripts Studio.
 * Works smoothly on both PC and Android (FCL) with 1-tap clipboard copy/paste buttons,
 * OpenRouter PKCE OAuth login, multi-provider AI Chat (DeepSeek, Gemini, ChatGPT, Claude, Groq, Local),
 * built-in MCP server, 6 bundled presets, and code/console viewer.
 */
public class ScriptsScreen extends NeverStyledScreen {
   public enum Tab {
      SCRIPTS("Скрипты"),
      AI_CHAT("Чат с ИИ"),
      MCP("MCP"),
      PRESETS("Примеры / Код");

      final String label;
      Tab(String label) { this.label = label; }
   }

   private static final String[] MCP_CLIENTS = {
      "Claude Code", "Antigravity", "Codex", "Cursor", "VS Code", "LM Studio", "Другое"
   };
   private static final int[] COLOR_SWATCHES = {
      0xFFA855F7, 0xFF38BDF8, 0xFF22C55E, 0xFFFACC15, 0xFFFF6B4A, 0xFFFF4D8D, 0xFFFFFFFF
   };
   private static final String[] STARTER_PROMPTS = {
      "Сделай счётчик комбо, который трясётся, меняет цвет и горит",
      "Сделай два вращающихся неоновых кольца вокруг цели",
      "Сделай плавный радужный след кометы за игроком",
      "Сделай красивые анимированные сердечки здоровья"
   };
   private static final String SAMPLE_MCP_PROMPT =
      "Напиши скрипт для моего клиента NeverVisuals: счётчик комбо, который трясётся и меняет цвет";

   private Tab activeTab;
   private boolean showCodeView = false;
   private boolean showKeyPanel = false;
   private String mcpClient = "Claude Code";
   private String editingFileName = null;
   private ScriptInstance selectedEditorScript = null;

   private float scriptsScroll = 0.0F;
   private float scriptsMaxScroll = 0.0F;
   private float chatScroll = 0.0F;
   private float chatMaxScroll = 0.0F;
   private float presetsScroll = 0.0F;
   private float presetsMaxScroll = 0.0F;
   private float editorScroll = 0.0F;
   private int lastChatCount = -1;

   private long copiedFeedbackMs = 0L;
   private String copiedLabel = "";
   private String toastMsg = "";
   private long toastUntilMs = 0L;

   private float curMouseX = 0.0F;
   private ScriptSetting draggingSlider = null;
   private float dragSliderX = 0.0F;
   private float dragSliderW = 1.0F;

   // Inputs
   private final TextField chatInput = new TextField("", "Напиши, какой скрипт сделать или изменить...", 500);
   private final TextField keyInput = new TextField("", "Вставь API-ключ сюда...", 240);
   private final TextField localUrlInput = new TextField("", "http://127.0.0.1:1234/v1/chat/completions", 200);
   private final TextField localModelInput = new TextField("", "qwen2.5-coder", 100);
   private final TextField newFileInput = new TextField("my_script.lua", "имя_файла.lua", 48);

   public ScriptsScreen(Screen parent) {
      this(parent, Tab.SCRIPTS);
   }

   public ScriptsScreen(Screen parent, Tab initialTab) {
      super(parent, "Scripts Studio");
      this.activeTab = initialTab != null ? initialTab : Tab.SCRIPTS;
      ScriptManager.getInstance().init();
      AiAuthManager auth = AiAuthManager.getInstance();
      auth.ensureLoaded();
      this.localUrlInput.value = auth.getLocalEndpoint();
      this.localModelInput.value = auth.getLocalModel();
   }

   private void showToast(String msg) {
      this.toastMsg = msg;
      this.toastUntilMs = System.currentTimeMillis() + 2600L;
   }

   private void copyToClipboard(String text, String label) {
      if (this.minecraft != null && text != null) {
         this.minecraft.keyboardHandler.setClipboard(text);
         this.copiedLabel = label;
         this.copiedFeedbackMs = System.currentTimeMillis() + 2000L;
         showToast("Скопировано: " + label);
      }
   }

   private String readClipboard() {
      if (this.minecraft == null) return "";
      String c = this.minecraft.keyboardHandler.getClipboard();
      return c == null ? "" : c;
   }

   @Override
   protected void renderStyled(GuiGraphics g, UiPalette p, int mouseX, int mouseY, float partialTick) {
      this.computeWindow(604.0F, 386.0F);
      this.curMouseX = mouseX;
      Object m = g.pose();

      int enabledCount = (int) ScriptManager.getInstance().getScripts().stream().filter(s -> s.enabled).count();
      String sub = "Lua скрипты · Активно: " + enabledCount + " · ИИ + MCP (ПК и телефон)";
      this.drawWindowShell(m, p, "Scripts Studio", sub, UiIcons.ICON_MISC);

      // Top tab strip
      float tabY = this.winY + 44.0F;
      float tabH = 22.0F;
      float tx = this.winX + 10.0F;
      FontRenderer tf = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      for (Tab t : Tab.values()) {
         float tw = Math.max(68.0F, tf.getStringWidth(t.label) + 18.0F);
         boolean active = this.activeTab == t;
         this.drawPillButton(m, p, tx, tabY, tw, tabH, t.label, active, false, () -> {
            this.activeTab = t;
            this.focusedField = null;
         });
         tx += tw + 5.0F;
      }

      // Live MCP badge on right of tab bar
      ScriptMcpServer mcp = ScriptMcpServer.getInstance();
      String mcpBadge = mcp.isRunning()
         ? (mcp.isClientRecentlyActive() ? "● " + mcp.getConnectedClient() : "● MCP :" + mcp.getPort())
         : "○ MCP выкл";
      float mbW = Math.max(78.0F, tf.getStringWidth(mcpBadge) + 14.0F);
      float mbX = this.winX + this.winW - mbW - 10.0F;
      int badgeCol = mcp.isRunning() ? (mcp.isClientRecentlyActive() ? 0xFF4ADE80 : 0xFFFACC15) : p.textMuted;
      rectangle.render(
         ShapeProperties.create(m, mbX, tabY, mbW, tabH)
            .round(6.5F).thickness(0.65F)
            .outlineColor(mcp.isRunning() ? UiPalette.withAlpha(badgeCol, 0.55F) : p.ctrlBorder)
            .color(p.ctrlBg).build()
      );
      tf.drawCenteredInRow(m, mcpBadge, mbX, tabY, mbW, tabH, badgeCol);
      this.registerHit(mbX, tabY, mbW, tabH, () -> this.activeTab = Tab.MCP);

      // Content area
      float cx = this.winX + 10.0F;
      float cy = tabY + tabH + 8.0F;
      float cw = this.winW - 20.0F;
      float ch = this.winY + this.winH - cy - 10.0F;

      switch (this.activeTab) {
         case SCRIPTS -> renderScriptsTab(m, p, cx, cy, cw, ch);
         case AI_CHAT -> renderAiChatTab(m, p, cx, cy, cw, ch);
         case MCP -> renderMcpTab(m, p, cx, cy, cw, ch);
         case PRESETS -> renderPresetsOrEditorTab(m, p, cx, cy, cw, ch);
      }

      // Floating toast notification at bottom center
      if (!this.toastMsg.isEmpty() && System.currentTimeMillis() < this.toastUntilMs) {
         FontRenderer bf = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
         float tw = Math.min(cw, bf.getStringWidth(this.toastMsg) + 20.0F);
         float bx = this.winX + (this.winW - tw) * 0.5F;
         float by = this.winY + this.winH - 28.0F;
         rectangle.render(
            ShapeProperties.create(m, bx, by, tw, 18.0F)
               .round(6.0F).thickness(0.8F).outlineColor(p.accent)
               .color(0xEE111018).build()
         );
         bf.drawCenteredInRow(m, this.toastMsg, bx, by, tw, 18.0F, p.textPrimary);
      }
   }

   // ========================== TAB 1: SCRIPTS ==========================

   private void renderScriptsTab(Object m, UiPalette p, float x, float y, float w, float h) {
      ScriptManager sm = ScriptManager.getInstance();
      List<ScriptInstance> list = sm.getScripts();

      // Quick action bar
      float barH = 22.0F;
      float bx = x;
      bx += this.drawPillButton(m, p, bx, y, 96.0F, barH, "+ Создать с ИИ", true, false, () -> this.activeTab = Tab.AI_CHAT) + 5.0F;
      bx += this.drawPillButton(m, p, bx, y, 80.0F, barH, "Примеры (6)", false, false, () -> {
         this.activeTab = Tab.PRESETS;
         this.showCodeView = false;
      }) + 5.0F;
      bx += this.drawPillButton(m, p, bx, y, 88.0F, barH, "Перезагрузить", false, false, () -> {
         sm.reloadAll();
         showToast("Скрипты перезагружены");
      }) + 5.0F;

      FontRenderer infoF = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      String folderHint = "NeverVisuals/scripts/";
      infoF.drawLeftInRow(m, folderHint, x + w - infoF.getStringWidth(folderHint), y, barH, p.textMuted);

      float listY = y + barH + 7.0F;
      float listH = h - barH - 7.0F;

      if (list.isEmpty()) {
         rectangle.render(
            ShapeProperties.create(m, x, listY, w, listH)
               .round(8.0F).thickness(0.7F).outlineColor(p.cardBorder).color(p.cardBg).build()
         );
         Fonts.getSize(13, Fonts.Type.INTER_BOLD).drawCenteredInRow(m, "Пока нет установленных скриптов", x, listY + listH * 0.25F, w, 20.0F, p.textPrimary);
         Fonts.getSize(10, Fonts.Type.INTER_DEFAULT).drawCenteredInRow(
            m, "Создай свой скрипт через Чат с ИИ или установи готовый пример в 1 клик", x, listY + listH * 0.36F, w, 16.0F, p.textSecondary
         );
         float btnW = 148.0F;
         float cx = x + (w - btnW * 2.0F - 10.0F) * 0.5F;
         this.drawPillButton(m, p, cx, listY + listH * 0.50F, btnW, 24.0F, "Открыть Чат с ИИ", true, false, () -> this.activeTab = Tab.AI_CHAT);
         this.drawPillButton(m, p, cx + btnW + 10.0F, listY + listH * 0.50F, btnW, 24.0F, "Установить примеры", false, false, () -> {
            this.activeTab = Tab.PRESETS;
            this.showCodeView = false;
         });
         return;
      }

      this.pushScissor(m, x, listY, w, listH);
      float curY = listY - this.scriptsScroll;
      float totalH = 0.0F;

      for (ScriptInstance s : new ArrayList<>(list)) {
         float cardH = 44.0F;
         if (s.expanded && !s.settings.isEmpty()) {
            cardH += 8.0F + s.settings.size() * 26.0F;
         }
         if (s.lastError != null && !s.lastError.isEmpty()) {
            cardH += 16.0F;
         }

         if (curY + cardH >= listY - 4.0F && curY <= listY + listH + 4.0F) {
            boolean hasErr = s.lastError != null && !s.lastError.isEmpty();
            rectangle.render(
               ShapeProperties.create(m, x, curY, w, cardH)
                  .round(8.0F).thickness(0.7F)
                  .outlineColor(hasErr ? 0x99FF5566 : (s.enabled ? UiPalette.withAlpha(p.accent, 0.45F) : p.cardBorder))
                  .color(s.enabled ? p.cardActiveBg : p.cardBg).build()
            );

            // Title & subtitle
            Fonts.getSize(11, Fonts.Type.INTER_BOLD).drawLeftInRow(m, s.name, x + 10.0F, curY + 4.0F, 18.0F, p.textPrimary);
            Fonts.getSize(9, Fonts.Type.INTER_DEFAULT).drawLeftInRow(
               m, s.description.isEmpty() ? s.fileName : s.description, x + 10.0F, curY + 21.0F, 14.0F, p.textMuted
            );

            // Controls on right: [ИИ] [Код] [Настр] [Toggle] [×]
            float ry = curY + 11.0F;
            float rx = x + w - 8.0F;

            rx -= 22.0F;
            this.drawPillButton(m, p, rx, ry, 22.0F, 20.0F, "×", false, true, () -> {
               sm.deleteScript(s);
               showToast("Удалён " + s.fileName);
            });

            rx -= 48.0F + 4.0F;
            this.drawPillButton(m, p, rx, ry, 48.0F, 20.0F, s.enabled ? "ВКЛ" : "ВЫКЛ", s.enabled, false, () -> {
               sm.setEnabled(s, !s.enabled);
            });

            if (!s.settings.isEmpty()) {
               rx -= 58.0F + 4.0F;
               this.drawPillButton(m, p, rx, ry, 58.0F, 20.0F, s.expanded ? "Скрыть" : "Настр.", s.expanded, false, () -> s.expanded = !s.expanded);
            }

            rx -= 36.0F + 4.0F;
            this.drawPillButton(m, p, rx, ry, 36.0F, 20.0F, "Код", false, false, () -> {
               this.selectedEditorScript = s;
               this.activeTab = Tab.PRESETS;
               this.showCodeView = true;
            });

            rx -= 34.0F + 4.0F;
            this.drawPillButton(m, p, rx, ry, 34.0F, 20.0F, "ИИ", false, false, () -> {
               this.editingFileName = s.fileName;
               this.activeTab = Tab.AI_CHAT;
               showToast("Редактируем через ИИ: " + s.fileName);
            });

            float innerY = curY + 42.0F;
            if (hasErr) {
               Fonts.getSize(9, Fonts.Type.INTER_BOLD).drawLeftInRow(
                  m, "Ошибка: " + truncate(s.lastError, 85), x + 10.0F, innerY, 13.0F, 0xFFFF6B7A
               );
               innerY += 15.0F;
            }

            if (s.expanded && !s.settings.isEmpty()) {
               rectangle.render(ShapeProperties.create(m, x + 10.0F, innerY, w - 20.0F, 0.6F).color(p.divider).build());
               innerY += 6.0F;
               for (ScriptSetting st : s.settings) {
                  renderInlineSetting(m, p, s, st, x + 12.0F, innerY, w - 24.0F, listY, listY + listH);
                  innerY += 26.0F;
               }
            }
         }
         curY += cardH + 6.0F;
         totalH += cardH + 6.0F;
      }

      this.popScissor();
      this.scriptsMaxScroll = Math.max(0.0F, totalH - listH);
      this.scriptsScroll = Math.clamp(this.scriptsScroll, 0.0F, this.scriptsMaxScroll);
   }

   private void renderInlineSetting(
      Object m, UiPalette p, ScriptInstance s, ScriptSetting st, float x, float y, float w, float clipMinY, float clipMaxY
   ) {
      switch (st.type) {
         case SLIDER -> {
            this.drawSliderRow(m, p, x, y, w, st.name, (float) st.numValue, (float) st.min, (float) st.max,
               st.step >= 1.0 ? "%.0f" + st.suffix : "%.1f" + st.suffix);
            this.registerClippedHit(x, y + 6.0F, w, 16.0F, x, clipMinY, x + w, clipMaxY, () -> {
               this.draggingSlider = st;
               this.dragSliderX = x;
               this.dragSliderW = w;
               updateSliderFromMouse(this.curMouseX);
            }, null);
         }
         case TOGGLE -> {
            Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawLeftInRow(m, st.name, x, y, 18.0F, p.textSecondary);
            float swX = x + w - 44.0F;
            this.drawPillButton(m, p, swX, y + 1.0F, 44.0F, 16.0F, st.boolValue ? "ВКЛ" : "ВЫКЛ", st.boolValue, false, null);
            this.registerClippedHit(swX, y + 1.0F, 44.0F, 16.0F, x, clipMinY, x + w, clipMaxY, () -> {
               st.boolValue = !st.boolValue;
               ScriptManager.getInstance().saveStateJson();
            }, null);
         }
         case MODE -> {
            Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawLeftInRow(m, st.name, x, y, 18.0F, p.textSecondary);
            float mw = Math.max(66.0F, Fonts.getSize(10, Fonts.Type.INTER_BOLD).getStringWidth(st.modeValue) + 18.0F);
            float mx = x + w - mw;
            this.drawPillButton(m, p, mx, y + 1.0F, mw, 16.0F, st.modeValue, false, false, null);
            this.registerClippedHit(mx, y + 1.0F, mw, 16.0F, x, clipMinY, x + w, clipMaxY, () -> {
               st.cycleMode();
               ScriptManager.getInstance().saveStateJson();
            }, null);
         }
         case COLOR -> {
            Fonts.getSize(10, Fonts.Type.INTER_BOLD).drawLeftInRow(m, st.name, x, y, 18.0F, p.textSecondary);
            float sx = x + w - COLOR_SWATCHES.length * 16.0F;
            for (int c : COLOR_SWATCHES) {
               boolean sel = (st.colorValue & 0xFFFFFF) == (c & 0xFFFFFF);
               rectangle.render(
                  ShapeProperties.create(m, sx, y + 3.0F, 12.0F, 12.0F)
                     .round(6.0F).thickness(sel ? 1.4F : 0.6F)
                     .outlineColor(sel ? 0xFFFFFFFF : 0x55000000).color(c).build()
               );
               final int chosen = c;
               this.registerClippedHit(sx - 1.0F, y + 2.0F, 14.0F, 14.0F, x, clipMinY, x + w, clipMaxY, () -> {
                  st.colorValue = chosen;
                  ScriptManager.getInstance().saveStateJson();
               }, null);
               sx += 16.0F;
            }
         }
      }
   }

   // ========================== TAB 2: AI CHAT ==========================

   private void renderAiChatTab(Object m, UiPalette p, float x, float y, float w, float h) {
      AiAuthManager auth = AiAuthManager.getInstance();
      AiChatAgent agent = AiChatAgent.getInstance();
      AiProvider prov = auth.getActiveProvider();

      // Row 1: Provider chips (wrap to 2 rows instead of clipping LOCAL on smaller screens!)
      float py = y;
      float chipH = 19.0F;
      float px = x;
      FontRenderer pf = Fonts.getSize(9, Fonts.Type.INTER_BOLD);
      for (AiProvider pr : AiProvider.values()) {
         boolean authed = auth.isAuthenticated(pr);
         String lbl = (authed && pr != AiProvider.LOCAL ? "● " : "") + pr.label;
         float pw = Math.max(48.0F, pf.getStringWidth(lbl) + 12.0F);
         if (px > x && px + pw > x + w) {
            px = x;
            py += chipH + 3.0F;
         }
         this.drawPillButton(m, p, px, py, pw, chipH, lbl, prov == pr, false, () -> {
            auth.setActiveProvider(pr);
            this.showKeyPanel = (pr == AiProvider.LOCAL);
            this.keyInput.value = "";
            this.localUrlInput.value = auth.getLocalEndpoint();
            this.localModelInput.value = auth.getLocalModel();
            this.chatScroll = Float.MAX_VALUE;
         });
         px += pw + 4.0F;
      }

      // Row 2: Model switcher + Auth / Login status
      float r2y = py + chipH + 5.0F;
      float r2h = 21.0F;
      boolean canCycleLocal = prov == AiProvider.LOCAL && auth.getDiscoveredLocalModels().size() > 1;
      String modelLbl = "Модель: " + auth.getSelectedModelLabel(prov) + ((prov.models.size() > 1 || canCycleLocal) ? " ↻" : "");
      float mw = Math.min(w * 0.44F, Math.max(120.0F, pf.getStringWidth(modelLbl) + 18.0F));
      this.drawPillButton(m, p, x, r2y, mw, r2h, modelLbl, false, false, () -> {
         if (prov == AiProvider.LOCAL && !canCycleLocal) {
            this.showKeyPanel = !this.showKeyPanel;
         } else {
            auth.cycleModel(prov);
            this.localModelInput.value = auth.getLocalModel();
            showToast("Модель: " + auth.getSelectedModelLabel(prov));
         }
      });

      boolean authed = auth.isAuthenticated(prov);
      float rx = x + w;
      if (prov == AiProvider.LOCAL) {
         rx -= 88.0F;
         this.drawPillButton(m, p, rx, r2y, 88.0F, r2h, this.showKeyPanel ? "Скрыть URL" : "Настроить URL", this.showKeyPanel, false, () -> {
            this.showKeyPanel = !this.showKeyPanel;
         });
      } else if (authed) {
         rx -= 50.0F;
         this.drawPillButton(m, p, rx, r2y, 50.0F, r2h, "Выйти", false, true, () -> {
            auth.logout(prov);
            showToast("Выход из " + prov.label);
         });
         rx -= 76.0F + 4.0F;
         String conn = "● Подключён";
         rectangle.render(
            ShapeProperties.create(m, rx, r2y, 76.0F, r2h)
               .round(6.0F).thickness(0.65F).outlineColor(0x884ADE80).color(0x224ADE80).build()
         );
         pf.drawCenteredInRow(m, conn, rx, r2y, 76.0F, r2h, 0xFF4ADE80);
      } else if (prov.supportsOAuth) {
         rx -= 66.0F;
         this.drawPillButton(m, p, rx, r2y, 66.0F, r2h, "Ключ", this.showKeyPanel, false, () -> this.showKeyPanel = !this.showKeyPanel);
         rx -= 136.0F + 4.0F;
         String loginLbl = auth.isOAuthInProgress() ? "Ожидание..." : "Войти через OpenRouter";
         this.drawPillButton(m, p, rx, r2y, 136.0F, r2h, loginLbl, true, false, () -> {
            auth.startOpenRouterOAuth();
            showToast("Открыт вход OpenRouter (ссылку можно скопировать)");
         });
      } else {
         rx -= 72.0F;
         this.drawPillButton(m, p, rx, r2y, 72.0F, r2h, "Где ключ?", false, false, () -> {
            AiAuthManager.openUrlSafe(prov.keyUrl);
            copyToClipboard(prov.keyUrl, "ссылка ключа");
         });
         rx -= 96.0F + 4.0F;
         this.drawPillButton(m, p, rx, r2y, 96.0F, r2h, "Вставить ключ", true, false, () -> this.showKeyPanel = !this.showKeyPanel);
      }

      if (this.editingFileName != null && !this.editingFileName.isEmpty()) {
         float ex = x + mw + 6.0F;
         float ew = Math.max(40.0F, rx - ex - 6.0F);
         if (ew > 70.0F) {
            this.drawPillButton(m, p, ex, r2y, ew, r2h, "Правка: " + truncate(this.editingFileName, 14) + " ×", false, false, () -> {
               this.editingFileName = null;
            });
         }
      }

      float topY = r2y + r2h + 6.0F;

      // Optional OpenRouter pending OAuth helper bar (critical for Android/FCL!)
      if (prov == AiProvider.OPENROUTER && auth.isOAuthInProgress() && auth.getPendingAuthUrl() != null) {
         float barH = 26.0F;
         rectangle.render(
            ShapeProperties.create(m, x, topY, w, barH)
               .round(7.0F).thickness(0.75F).outlineColor(p.accent).color(UiPalette.withAlpha(p.accent, 0.14F)).build()
         );
         pf.drawLeftInRow(m, "Если браузер не открылся (телефон):", x + 8.0F, topY, barH, p.textPrimary);
         this.drawPillButton(m, p, x + w - 180.0F, topY + 3.0F, 114.0F, 20.0F, "Скопировать ссылку", true, false, () -> {
            copyToClipboard(auth.getPendingAuthUrl(), "ссылка входа");
         });
         this.drawPillButton(m, p, x + w - 61.0F, topY + 3.0F, 55.0F, 20.0F, "Отмена", false, true, auth::stopOAuthServer);
         topY += barH + 5.0F;
      }

      // Optional Key / Local URL input bar
      if (this.showKeyPanel) {
         if (prov == AiProvider.LOCAL) {
            float kh = 52.0F;
            rectangle.render(
               ShapeProperties.create(m, x, topY, w, kh)
                  .round(7.0F).thickness(0.7F).outlineColor(p.ctrlBorder).color(p.cardBg).build()
            );
            // Preset row: Ollama / LM Studio / llama.cpp / Jan + Discover button
            float bx = x + 5.0F;
            float by = topY + 4.0F;
            String[][] presets = {{"Ollama", "ollama"}, {"LM Studio", "lmstudio"}, {"llama.cpp", "llamacpp"}, {"Jan", "jan"}};
            for (String[] pr : presets) {
               float bw = Math.max(46.0F, pf.getStringWidth(pr[0]) + 10.0F);
               final String pid = pr[1];
               this.drawPillButton(m, p, bx, by, bw, 18.0F, pr[0], false, false, () -> {
                  auth.applyLocalPreset(pid);
                  this.localUrlInput.value = auth.getLocalEndpoint();
                  auth.discoverLocalModelsAsync();
                  showToast("Пресет " + pr[0] + " применён");
               });
               bx += bw + 4.0F;
            }
            float discW = 92.0F;
            this.drawPillButton(m, p, x + w - discW - 5.0F, by, discW, 18.0F, "Найти модели", true, false, () -> {
               auth.setLocalEndpoint(this.localUrlInput.value);
               this.localUrlInput.value = auth.getLocalEndpoint();
               auth.discoverLocalModelsAsync();
            });
            String dStatus = auth.getLocalDiscoveryStatus();
            if (!dStatus.isEmpty() && bx + 60.0F < x + w - discW - 8.0F) {
               pf.drawLeftInRow(m, truncate(dStatus, 28), bx + 4.0F, by, 18.0F, p.textMuted);
            }

            // Responsive input row: URL + Model + Paste + Save (zero overlap!)
            float iy = topY + 27.0F;
            float saveW = 66.0F;
            float pasteW = 46.0F;
            float gap = 4.0F;
            float avail = Math.max(80.0F, w - 10.0F - saveW - pasteW - gap * 3.0F);
            float urlW = Math.round(avail * 0.64F);
            float modW = avail - urlW;
            this.drawTextField(m, p, this.localUrlInput, x + 5.0F, iy, urlW, 20.0F);
            this.drawTextField(m, p, this.localModelInput, x + 5.0F + urlW + gap, iy, modW, 20.0F);
            this.drawPillButton(m, p, x + w - saveW - pasteW - gap - 5.0F, iy, pasteW, 20.0F, "Вст.", false, false, () -> {
               String clip = readClipboard().replace("\n", "").replace("\r", "").trim();
               if (!clip.isEmpty()) this.localUrlInput.value = clip;
            });
            this.drawPillButton(m, p, x + w - saveW - 5.0F, iy, saveW, 20.0F, "Сохранить", true, false, () -> {
               auth.setLocalEndpoint(this.localUrlInput.value);
               auth.setLocalModel(this.localModelInput.value);
               this.localUrlInput.value = auth.getLocalEndpoint();
               this.localModelInput.value = auth.getLocalModel();
               showToast("Локальный ИИ сохранён");
            });
            topY += kh + 5.0F;
         } else {
            float kh = 26.0F;
            rectangle.render(
               ShapeProperties.create(m, x, topY, w, kh)
                  .round(7.0F).thickness(0.7F).outlineColor(p.ctrlBorder).color(p.cardBg).build()
            );
            this.drawTextField(m, p, this.keyInput, x + 5.0F, topY + 3.0F, w - 154.0F, 20.0F);
            this.drawPillButton(m, p, x + w - 144.0F, topY + 3.0F, 68.0F, 20.0F, "Вставить", false, false, () -> {
               String clip = readClipboard().replace("\n", "").replace("\r", "").trim();
               if (!clip.isEmpty()) this.keyInput.value = clip;
            });
            this.drawPillButton(m, p, x + w - 71.0F, topY + 3.0F, 66.0F, 20.0F, "Сохранить", true, false, () -> {
               if (!this.keyInput.value.isBlank()) {
                  auth.setApiKey(prov, this.keyInput.value.trim());
                  this.keyInput.value = "";
                  this.showKeyPanel = false;
                  showToast(prov.label + " подключён!");
               }
            });
            topY += kh + 5.0F;
         }
      }

      // Bottom input bar
      float inputH = 26.0F;
      float inputY = y + h - inputH;
      float statusH = agent.isBusy() ? 18.0F : 0.0F;
      float chatH = Math.max(40.0F, inputY - topY - statusH - 6.0F);

      // Chat container
      rectangle.render(
         ShapeProperties.create(m, x, topY, w, chatH)
            .round(8.0F).thickness(0.7F).outlineColor(p.cardBorder).color(p.cardBg).build()
      );

      List<AiChatAgent.ChatEntry> history = agent.getHistory(prov);
      if (history.isEmpty()) {
         FontRenderer titleF = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
         FontRenderer subF = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
         String head = authed
            ? "Опиши визуал обычными словами — " + prov.label + " сам напишет и запустит скрипт"
            : "Войди в " + prov.label + " (твой аккаунт, бесплатно через OpenRouter Free)";
         titleF.drawCenteredInRow(m, head, x + 8.0F, topY + 18.0F, w - 16.0F, 18.0F, p.textPrimary);
         subF.drawCenteredInRow(m, "Используется только твой аккаунт или ключ — 0 ₽ для автора клиента", x + 8.0F, topY + 36.0F, w - 16.0F, 14.0F, p.textMuted);

         float sy = topY + 62.0F;
         for (String sp : STARTER_PROMPTS) {
            if (sy + 24.0F > topY + chatH - 8.0F) break;
            this.drawPillButton(m, p, x + 28.0F, sy, w - 56.0F, 22.0F, "✦  " + sp, false, false, () -> {
               this.chatInput.value = sp;
               if (auth.isAuthenticated(prov)) {
                  agent.sendPrompt(prov, sp, this.editingFileName);
                  this.chatInput.value = "";
               } else {
                  showToast("Сначала войди в " + prov.label + " или вставь ключ!");
               }
            });
            sy += 27.0F;
         }
      } else {
         if (history.size() != this.lastChatCount) {
            this.lastChatCount = history.size();
            this.chatScroll = Float.MAX_VALUE;
         }
         FontRenderer msgF = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);
         float maxBubbleW = w * 0.78F;
         List<List<String>> wrappedAll = new ArrayList<>(history.size());
         float totalH = 10.0F;
         for (AiChatAgent.ChatEntry e : history) {
            List<String> lines = wrapText(msgF, e.text(), maxBubbleW - 18.0F);
            wrappedAll.add(lines);
            totalH += lines.size() * 12.0F + 14.0F + 6.0F;
         }
         this.chatMaxScroll = Math.max(0.0F, totalH - chatH);
         this.chatScroll = Math.clamp(this.chatScroll, 0.0F, this.chatMaxScroll);

         this.pushScissor(m, x + 2.0F, topY + 2.0F, w - 4.0F, chatH - 4.0F);
         float my = topY + 6.0F - this.chatScroll;
         for (int i = 0; i < history.size(); i++) {
            AiChatAgent.ChatEntry e = history.get(i);
            List<String> lines = wrappedAll.get(i);
            float bw = 40.0F;
            for (String ln : lines) bw = Math.max(bw, msgF.getStringWidth(ln) + 18.0F);
            bw = Math.min(maxBubbleW, bw);
            float bh = lines.size() * 12.0F + 12.0F;
            float bx = e.user() ? x + w - bw - 8.0F : x + 8.0F;
            if (my + bh >= topY - 4.0F && my <= topY + chatH + 4.0F) {
               int bg = e.user() ? UiPalette.withAlpha(p.accent, 0.24F) : (e.error() ? 0x33FF4D66 : 0xFF1A1924);
               int border = e.user() ? UiPalette.withAlpha(p.accent, 0.55F) : (e.error() ? 0x99FF5566 : p.ctrlBorder);
               rectangle.render(ShapeProperties.create(m, bx, my, bw, bh).round(7.5F).thickness(0.65F).outlineColor(border).color(bg).build());
               float ly = my + 6.0F;
               for (String ln : lines) {
                  msgF.drawString(m, ln, bx + 9.0F, ly, e.error() ? 0xFFFF98A6 : p.textPrimary);
                  ly += 12.0F;
               }
            }
            my += bh + 6.0F;
         }
         this.popScissor();
      }

      // Live status bar while AI writes/tests/fixes
      if (agent.isBusy()) {
         float sy = inputY - statusH - 3.0F;
         int pulse = (int) ((Math.sin(System.currentTimeMillis() * 0.009) * 0.5 + 0.5) * 100);
         rectangle.render(
            ShapeProperties.create(m, x, sy, w, statusH)
               .round(5.0F).color(UiPalette.withAlpha(p.accent, 0.14F + pulse * 0.001F)).build()
         );
         pf.drawLeftInRow(m, "⟳  " + agent.getStatusLabel(), x + 8.0F, sy, statusH, p.accent);
      }

      // Prompt input + [Вставить] + [Отправить] + [Очистить]
      float fieldW = w - 184.0F;
      this.drawTextField(m, p, this.chatInput, x, inputY, fieldW, inputH);
      this.drawPillButton(m, p, x + fieldW + 5.0F, inputY, 60.0F, inputH, "Вставить", false, false, () -> {
         String clip = readClipboard().replace("\n", " ").replace("\r", "").trim();
         if (!clip.isEmpty()) {
            this.chatInput.value = truncate(this.chatInput.value + clip, this.chatInput.maxLen);
         }
      });
      this.drawPillButton(m, p, x + fieldW + 69.0F, inputY, 72.0F, inputH, agent.isBusy() ? "..." : "Отправить", !agent.isBusy(), false, this::submitChatPrompt);
      this.drawPillButton(m, p, x + w - 39.0F, inputY, 39.0F, inputH, "×", false, true, () -> {
         agent.clearHistory(prov);
         this.lastChatCount = 0;
         showToast("Чат очищен");
      });
   }

   private void submitChatPrompt() {
      AiProvider prov = AiAuthManager.getInstance().getActiveProvider();
      AiChatAgent agent = AiChatAgent.getInstance();
      if (agent.isBusy() || this.chatInput.value.isBlank()) return;
      String text = this.chatInput.value;
      this.chatInput.value = "";
      agent.sendPrompt(prov, text, this.editingFileName);
      this.chatScroll = Float.MAX_VALUE;
   }

   // ========================== TAB 3: MCP ==========================

   private void renderMcpTab(Object m, UiPalette p, float x, float y, float w, float h) {
      ScriptMcpServer mcp = ScriptMcpServer.getInstance();
      FontRenderer bf = Fonts.getSize(10, Fonts.Type.INTER_BOLD);
      FontRenderer df = Fonts.getSize(10, Fonts.Type.INTER_DEFAULT);

      // Header card with Start/Stop toggle
      float headH = 44.0F;
      rectangle.render(
         ShapeProperties.create(m, x, y, w, headH)
            .round(8.0F).thickness(0.7F)
            .outlineColor(mcp.isRunning() ? UiPalette.withAlpha(0xFF4ADE80, 0.55F) : p.cardBorder)
            .color(p.cardBg).build()
      );
      String stTitle = mcp.isRunning()
         ? (mcp.isClientRecentlyActive() ? "ИИ подключён: " + mcp.getConnectedClient() : "Ожидание подключения ИИ...")
         : "Локальный MCP-сервер выключен";
      int stCol = mcp.isRunning() ? (mcp.isClientRecentlyActive() ? 0xFF4ADE80 : 0xFFFACC15) : p.textSecondary;
      Fonts.getSize(12, Fonts.Type.INTER_BOLD).drawLeftInRow(m, stTitle, x + 12.0F, y + 4.0F, 18.0F, stCol);
      Fonts.getSize(9, Fonts.Type.INTER_DEFAULT).drawLeftInRow(m, "Адрес: " + mcp.getUrl() + "  (работает на ПК и в Termux)", x + 12.0F, y + 22.0F, 16.0F, p.textMuted);

      this.drawPillButton(m, p, x + w - 98.0F, y + 11.0F, 86.0F, 22.0F, mcp.isRunning() ? "Остановить" : "Запустить", !mcp.isRunning(), mcp.isRunning(), () -> {
         if (mcp.isRunning()) {
            mcp.stop();
            showToast("MCP-сервер остановлен");
         } else {
            boolean ok = mcp.start();
            showToast(ok ? "MCP запущен на :" + mcp.getPort() : "Не удалось занять порт");
         }
      });

      // Client selector row
      float cy = y + headH + 10.0F;
      bf.drawString(m, "Где ты общаешься с ИИ:", x, cy, p.textSecondary);
      cy += 14.0F;
      float cx = x;
      for (String cl : MCP_CLIENTS) {
         float cw = Math.max(54.0F, bf.getStringWidth(cl) + 14.0F);
         if (cx + cw > x + w) break;
         this.drawPillButton(m, p, cx, cy, cw, 20.0F, cl, this.mcpClient.equals(cl), false, () -> this.mcpClient = cl);
         cx += cw + 4.0F;
      }

      // Command box
      cy += 28.0F;
      String cmd = mcp.getConnectionCommand(this.mcpClient);
      rectangle.render(
         ShapeProperties.create(m, x, cy, w, 46.0F)
            .round(8.0F).thickness(0.7F).outlineColor(p.ctrlBorder).color(0xFF0E0D15).build()
      );
      df.drawLeftInRow(m, truncate(cmd, 80), x + 10.0F, cy + 5.0F, 16.0F, p.accent);
      boolean copiedCmd = System.currentTimeMillis() < this.copiedFeedbackMs && this.mcpClient.equals(this.copiedLabel);
      this.drawPillButton(m, p, x + 10.0F, cy + 22.0F, 140.0F, 18.0F, copiedCmd ? "✓ Скопировано" : "Скопировать команду", true, false, () -> {
         copyToClipboard(cmd, this.mcpClient);
         if (!mcp.isRunning()) {
            showToast("Команда скопирована (нажми «Запустить» для старта MCP)");
         }
      });

      // 3-step guide + sample prompt
      cy += 58.0F;
      bf.drawString(m, "Как подключить (3 шага):", x, cy, p.textPrimary);
      cy += 14.0F;
      df.drawString(m, "1. Нажми «Запустить», затем «Скопировать команду» (с токеном доступа).", x, cy, p.textSecondary); cy += 13.0F;
      df.drawString(m, "2. Вставь её в свой ИИ (Claude Code / Antigravity / Codex / Cursor / Termux).", x, cy, p.textSecondary); cy += 13.0F;
      df.drawString(m, "3. Попроси обычными словами — ИИ напишет код, проверит ошибки и включит скрипт.", x, cy, p.textSecondary); cy += 20.0F;

      rectangle.render(
         ShapeProperties.create(m, x, cy, w, 44.0F)
            .round(8.0F).thickness(0.7F).outlineColor(p.cardBorder).color(p.cardBg).build()
      );
      bf.drawString(m, "Пример запроса:", x + 10.0F, cy + 6.0F, p.textMuted);
      df.drawString(m, SAMPLE_MCP_PROMPT, x + 10.0F, cy + 21.0F, p.textPrimary);
      this.drawPillButton(m, p, x + w - 92.0F, cy + 11.0F, 82.0F, 22.0F, "Копировать", false, false, () -> {
         copyToClipboard(SAMPLE_MCP_PROMPT, "пример запроса");
      });
   }

   // ========================== TAB 4: PRESETS & CODE EDITOR ==========================

   private void renderPresetsOrEditorTab(Object m, UiPalette p, float x, float y, float w, float h) {
      float subH = 22.0F;
      this.drawPillButton(m, p, x, y, 108.0F, subH, "Примеры (" + ScriptPresets.ALL.size() + ")", !this.showCodeView, false, () -> this.showCodeView = false);
      this.drawPillButton(m, p, x + 113.0F, y, 114.0F, subH, "Код и консоль", this.showCodeView, false, () -> this.showCodeView = true);

      float bodyY = y + subH + 7.0F;
      float bodyH = h - subH - 7.0F;

      if (!this.showCodeView) {
         float gap = 7.0F;
         float colW = (w - gap) * 0.5F;
         float cardH = 62.0F;
         List<ScriptPresets.Preset> all = ScriptPresets.ALL;
         int rows = (all.size() + 1) / 2;
         float totalH = rows * cardH + Math.max(0, rows - 1) * gap;
         this.presetsMaxScroll = Math.max(0.0F, totalH - bodyH + 6.0F);
         this.presetsScroll = Math.clamp(this.presetsScroll, 0.0F, this.presetsMaxScroll);

         this.pushScissor(m, x - 1.0F, bodyY, w + 2.0F, bodyH);
         for (int i = 0; i < all.size(); i++) {
            ScriptPresets.Preset pr = all.get(i);
            int col = i % 2;
            int row = i / 2;
            float cx = x + col * (colW + gap);
            float cy = bodyY + row * (cardH + gap) - this.presetsScroll;
            if (cy + cardH < bodyY - 4.0F || cy > bodyY + bodyH + 6.0F) continue;

            ScriptInstance installed = ScriptManager.getInstance().findScript(pr.fileName());
            rectangle.render(
               ShapeProperties.create(m, cx, cy, colW, cardH)
                  .round(8.0F).thickness(0.7F)
                  .outlineColor(installed != null && installed.enabled ? UiPalette.withAlpha(p.accent, 0.55F) : p.cardBorder)
                  .color(p.cardBg).build()
            );
            Fonts.getSize(11, Fonts.Type.INTER_BOLD).drawLeftInRow(m, pr.title(), cx + 10.0F, cy + 5.0F, 16.0F, p.textPrimary);
            Fonts.getSize(9, Fonts.Type.INTER_DEFAULT).drawLeftInRow(m, truncate(pr.subtitle(), 42), cx + 10.0F, cy + 21.0F, 14.0F, p.textMuted);

            String btnLbl = installed == null ? "Установить" : (installed.enabled ? "Переустановить" : "Включить");
            this.drawPillButton(m, p, cx + 10.0F, cy + 37.0F, 92.0F, 18.0F, btnLbl, installed == null || !installed.enabled, false, () -> {
               ScriptManager.getInstance().installPreset(pr, true);
               showToast("Установлен «" + pr.title() + "»");
            });
            this.drawPillButton(m, p, cx + 107.0F, cy + 37.0F, 52.0F, 18.0F, "Код", false, false, () -> {
               ScriptManager.getInstance().installPreset(pr, false);
               this.selectedEditorScript = ScriptManager.getInstance().findScript(pr.fileName());
               this.showCodeView = true;
            });
         }
         this.popScissor();
         return;
      }

      // Code + Console viewer
      ScriptManager sm = ScriptManager.getInstance();
      List<ScriptInstance> list = sm.getScripts();
      if (this.selectedEditorScript == null && !list.isEmpty()) {
         this.selectedEditorScript = list.get(0);
      }

      float topRow = bodyY;
      float rx = x;
      if (this.selectedEditorScript != null) {
         String curName = this.selectedEditorScript.fileName;
         this.drawPillButton(m, p, rx, topRow, 132.0F, 20.0F, curName + " ↻", false, false, () -> {
            if (list.size() > 1) {
               int idx = list.indexOf(this.selectedEditorScript);
               this.selectedEditorScript = list.get((idx + 1) % list.size());
               this.editorScroll = 0.0F;
            }
         });
         rx += 137.0F;
         this.drawPillButton(m, p, rx, topRow, 66.0F, 20.0F, "Копир.", false, false, () -> {
            copyToClipboard(this.selectedEditorScript.sourceCode, this.selectedEditorScript.fileName);
         });
         rx += 71.0F;
         this.drawPillButton(m, p, rx, topRow, 108.0F, 20.0F, "Вставить и запуск", true, false, () -> {
            String clip = readClipboard();
            if (!clip.isBlank()) {
               ScriptManager.LoadResult r = sm.loadOrReloadScript(this.selectedEditorScript.fileName, clip, true);
               this.selectedEditorScript = r.script();
               showToast(r.ok() ? "Загружено без ошибок!" : "Ошибка: " + truncate(r.error(), 36));
            }
         });
         rx += 113.0F;
      }

      // Quick create new script from clipboard
      this.drawTextField(m, p, this.newFileInput, x + w - 196.0F, topRow, 118.0F, 20.0F);
      this.drawPillButton(m, p, x + w - 73.0F, topRow, 73.0F, 20.0F, "+ Новый", false, false, () -> {
         String fn = ScriptManager.sanitizeFileName(this.newFileInput.value);
         String starter = "local m = module({ name = \"" + fn.replace(".lua", "") + "\", description = \"Мой скрипт\" })\n\n"
            + "m:on(\"render2d\", function(g, dt, sw, sh)\n"
            + "  g:text(\"Привет, NeverVisuals!\", 12, 12, theme_color(1.0), 12, true)\n"
            + "end)\n";
         ScriptManager.LoadResult r = sm.loadOrReloadScript(fn, starter, true);
         this.selectedEditorScript = r.script();
         showToast("Создан " + fn);
      });

      float codeY = bodyY + 26.0F;
      float consoleH = 74.0F;
      float codeH = Math.max(60.0F, bodyH - 26.0F - consoleH - 6.0F);

      // Source code pane
      rectangle.render(
         ShapeProperties.create(m, x, codeY, w, codeH)
            .round(7.0F).thickness(0.65F).outlineColor(p.ctrlBorder).color(0xFF0D0C14).build()
      );
      FontRenderer cf = Fonts.getSize(9, Fonts.Type.INTER_DEFAULT);
      if (this.selectedEditorScript != null) {
         String[] lines = this.selectedEditorScript.sourceCode.split("\\R");
         this.pushScissor(m, x + 3.0F, codeY + 3.0F, w - 6.0F, codeH - 6.0F);
         float ly = codeY + 6.0F - this.editorScroll;
         for (int i = 0; i < lines.length; i++) {
            if (ly >= codeY - 12.0F && ly <= codeY + codeH) {
               cf.drawString(m, String.format("%2d ", i + 1), x + 6.0F, ly, p.textMuted);
               cf.drawString(m, truncate(lines[i], 96), x + 26.0F, ly, p.textPrimary);
            }
            ly += 10.5F;
         }
         this.popScissor();
      } else {
         cf.drawCenteredInRow(m, "Нет выбранного скрипта. Создай новый или установи пример.", x, codeY, w, codeH, p.textMuted);
      }

      // Console output pane
      float conY = codeY + codeH + 6.0F;
      rectangle.render(
         ShapeProperties.create(m, x, conY, w, consoleH)
            .round(7.0F).thickness(0.65F).outlineColor(p.cardBorder).color(0xFF0A0910).build()
      );
      Fonts.getSize(9, Fonts.Type.INTER_BOLD).drawString(m, "Консоль:", x + 8.0F, conY + 5.0F, p.textMuted);
      List<String> logs = sm.getRecentLogs(6);
      float logY = conY + 18.0F;
      if (logs.isEmpty()) {
         cf.drawString(m, "(ошибок и сообщений нет)", x + 8.0F, logY, p.textMuted);
      } else {
         for (String l : logs) {
            boolean err = l.contains("ERROR");
            cf.drawString(m, truncate(l, 95), x + 8.0F, logY, err ? 0xFFFF6B7A : 0xFFB8B5C8);
            logY += 9.0F;
         }
      }
   }

   // ========================== INPUT & HELPERS ==========================

   private void updateSliderFromMouse(double mx) {
      if (this.draggingSlider == null) return;
      double ratio = Math.clamp((mx - this.dragSliderX) / Math.max(1.0F, this.dragSliderW), 0.0, 1.0);
      double val = this.draggingSlider.min + (this.draggingSlider.max - this.draggingSlider.min) * ratio;
      this.draggingSlider.setNumClamped(val);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (this.draggingSlider != null) {
         updateSliderFromMouse(event.x());
         return true;
      }
      return super.mouseDragged(event, dx, dy);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      if (this.draggingSlider != null) {
         this.draggingSlider = null;
         ScriptManager.getInstance().saveStateJson();
         return true;
      }
      return super.mouseReleased(event);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double hx, double vy) {
      float step = (float) (-vy * 22.0);
      if (this.activeTab == Tab.SCRIPTS) {
         this.scriptsScroll = Math.clamp(this.scriptsScroll + step, 0.0F, this.scriptsMaxScroll);
         return true;
      }
      if (this.activeTab == Tab.AI_CHAT) {
         this.chatScroll = Math.clamp(this.chatScroll + step, 0.0F, this.chatMaxScroll);
         return true;
      }
      if (this.activeTab == Tab.PRESETS && this.showCodeView) {
         this.editorScroll = Math.max(0.0F, this.editorScroll + step);
         return true;
      }
      if (this.activeTab == Tab.PRESETS && !this.showCodeView) {
         this.presetsScroll = Math.clamp(this.presetsScroll + step, 0.0F, this.presetsMaxScroll);
         return true;
      }
      return super.mouseScrolled(mx, my, hx, vy);
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (this.focusedField == this.chatInput && (event.input() == GLFW.GLFW_KEY_ENTER || event.input() == GLFW.GLFW_KEY_KP_ENTER)) {
         submitChatPrompt();
         return true;
      }
      if ((this.focusedField == this.localUrlInput || this.focusedField == this.localModelInput)
         && (event.input() == GLFW.GLFW_KEY_ENTER || event.input() == GLFW.GLFW_KEY_KP_ENTER)) {
         AiAuthManager auth = AiAuthManager.getInstance();
         auth.setLocalEndpoint(this.localUrlInput.value);
         auth.setLocalModel(this.localModelInput.value);
         this.focusedField = null;
         showToast("Локальный сервер сохранён");
         return true;
      }
      return super.keyPressed(event);
   }

   private static List<String> wrapText(FontRenderer f, String text, float maxW) {
      List<String> out = new ArrayList<>();
      if (text == null || text.isEmpty()) {
         out.add("");
         return out;
      }
      for (String paragraph : text.split("\\R")) {
         if (paragraph.isEmpty()) {
            out.add("");
            continue;
         }
         StringBuilder cur = new StringBuilder();
         for (String word : paragraph.split(" ")) {
            String cand = cur.isEmpty() ? word : cur + " " + word;
            if (f.getStringWidth(cand) <= maxW || cur.isEmpty()) {
               cur.setLength(0);
               cur.append(cand);
            } else {
               out.add(cur.toString());
               cur.setLength(0);
               cur.append(word);
            }
         }
         if (!cur.isEmpty()) out.add(cur.toString());
      }
      return out;
   }

   private static String truncate(String s, int max) {
      if (s == null) return "";
      String clean = s.replace("\r", " ").replace("\n", " ");
      return clean.length() > max ? clean.substring(0, max - 1) + "…" : clean;
   }
}
