package dev.nevervisuals.implement.features.modules.client;

import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.entity.EntityDamageEvent;
import dev.nevervisuals.api.event.events.entity.EntityDeathEvent;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.player.EventAttack;
import dev.nevervisuals.api.event.events.player.JumpEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.implement.features.modules.client.scripts.ScriptManager;
import dev.nevervisuals.implement.features.modules.client.scripts.ScriptsScreen;
import dev.nevervisuals.implement.features.modules.client.scripts.mcp.ScriptMcpServer;

/**
 * Sandboxed Lua Scripts Engine + Multi-Provider AI Chat + Built-in MCP Server.
 */
public class Scripts extends Module {
   public final ButtonSetting openStudio = new ButtonSetting("setting.scripts.open.name", "setting.scripts.open.desc")
      .onClick(() -> {
         if (mc != null) mc.setScreen(new ScriptsScreen(mc.screen, ScriptsScreen.Tab.SCRIPTS));
      });
   public final ButtonSetting openAiChat = new ButtonSetting("setting.scripts.aichat.name", "setting.scripts.aichat.desc")
      .onClick(() -> {
         if (mc != null) mc.setScreen(new ScriptsScreen(mc.screen, ScriptsScreen.Tab.AI_CHAT));
      });
   public final ButtonSetting openMcp = new ButtonSetting("setting.scripts.mcp.name", "setting.scripts.mcp.desc")
      .onClick(() -> {
         if (mc != null) mc.setScreen(new ScriptsScreen(mc.screen, ScriptsScreen.Tab.MCP));
      });
   public final BindSetting studioBind = new BindSetting("setting.scripts.bind.name", "setting.scripts.bind.desc");
   public final BooleanSetting mcpAutoStart = new BooleanSetting("setting.scripts.mcpauto.name", "setting.scripts.mcpauto.desc")
      .setValue(false);

   public static Scripts getInstance() {
      return Instance.get(Scripts.class);
   }

   public Scripts() {
      super("module.scripts.name", ModuleCategory.SCRIPTS);
      this.setup(this.openStudio, this.openAiChat, this.openMcp, this.studioBind, this.mcpAutoStart);
      this.setStateSilent(true);
   }

   @Override
   public void activate() {
      super.activate();
      ScriptManager.getInstance().init();
      if (this.mcpAutoStart.isValue()) {
         ScriptMcpServer.getInstance().start();
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled()) return;
      ScriptManager.getInstance().onTick();
   }

   @EventHandler
   public void onAttack(EventAttack event) {
      if (!this.isEnabled() || event.isPre()) return;
      ScriptManager.getInstance().onAttack(event);
   }

   @EventHandler
   public void onDamage(EntityDamageEvent event) {
      if (!this.isEnabled()) return;
      ScriptManager.getInstance().onDamage(event);
   }

   @EventHandler
   public void onDeath(EntityDeathEvent event) {
      if (!this.isEnabled()) return;
      ScriptManager.getInstance().onDeath(event);
   }

   @EventHandler
   public void onJump(JumpEvent event) {
      if (!this.isEnabled()) return;
      ScriptManager.getInstance().onJump(event);
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (mc == null || mc.screen != null) return;
      int k = this.studioBind.getKey();
      if (k > 0 && event.isKeyDown(k)) {
         mc.setScreen(new ScriptsScreen(null, ScriptsScreen.Tab.AI_CHAT));
         return;
      }
      if (!this.isEnabled()) return;
      ScriptManager.getInstance().onKey(event);
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled()) return;
      ScriptManager.getInstance().onDraw2D(event);
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled()) return;
      ScriptManager.getInstance().onWorldRender(event);
   }
}
