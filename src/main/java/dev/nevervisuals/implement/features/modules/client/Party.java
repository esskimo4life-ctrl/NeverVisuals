package dev.nevervisuals.implement.features.modules.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.keyboard.KeyEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BindSetting;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ButtonSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import dev.nevervisuals.implement.features.modules.client.party.PartyScreen;
import dev.nevervisuals.implement.features.modules.client.party.PartyWaypointManager;

public class Party extends Module {
   private static final File SAVE_FILE = new File("./NeverVisuals/files/party.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   private final ButtonSetting openPartyUi = new ButtonSetting("setting.party.ui.name", "setting.party.ui.desc")
      .onClick(() -> {
         if (mc != null) {
            mc.setScreen(new PartyScreen(mc.screen, this));
         }
      });
   private final BooleanSetting showHud = new BooleanSetting("setting.party.showhud.name", "setting.party.showhud.desc").setValue(true);
   private final BooleanSetting showWorldMarkers = new BooleanSetting("setting.party.worldmarkers.name", "setting.party.worldmarkers.desc").setValue(true);
   private final BooleanSetting treatAsFriends = new BooleanSetting("setting.party.friends.name", "setting.party.friends.desc").setValue(true);
   private final ColorSetting markerColor = new ColorSetting("setting.party.color.name", "setting.party.color.desc").setColor(0xFF38BDF8);
   private final BindSetting pingBind = new BindSetting("setting.party.pingbind.name", "setting.party.pingbind.desc");
   private final BindSetting helpCalloutBind = new BindSetting("setting.party.helpbind.name", "setting.party.helpbind.desc");
   private final ValueSetting waypointDuration = new ValueSetting("setting.party.duration.name", "setting.party.duration.desc")
      .setValue(15.0F).range(5.0F, 60.0F);

   private String partyName = "NeverParty";
   private boolean inParty = false;
   private final List<String> members = new ArrayList<>();
   private Vec3 pingPos = null;
   private long pingExpireMs = 0L;
   private String pingLabel = "Ping";

   public static Party getInstance() {
      return Instance.get(Party.class);
   }

   public Party() {
      super("module.party.name", ModuleCategory.CLIENT);
      this.setup(this.openPartyUi, this.showHud, this.showWorldMarkers, this.treatAsFriends, this.markerColor,
         this.pingBind, this.helpCalloutBind, this.waypointDuration);
      this.loadConfig();
   }

   public void saveConfig() {
      try {
         File parent = SAVE_FILE.getParentFile();
         if (parent != null && !parent.exists()) {
            parent.mkdirs();
         }
         JsonObject root = new JsonObject();
         root.addProperty("name", this.partyName);
         root.addProperty("inParty", this.inParty);
         JsonArray arr = new JsonArray();
         for (String m : this.members) {
            arr.add(m);
         }
         root.add("members", arr);
         Files.writeString(SAVE_FILE.toPath(), GSON.toJson(root), StandardCharsets.UTF_8);
      } catch (Throwable ignored) {
      }
   }

   public void loadConfig() {
      if (!SAVE_FILE.exists()) {
         return;
      }
      try {
         JsonObject root = JsonParser.parseString(Files.readString(SAVE_FILE.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
         if (root.has("name")) {
            this.partyName = root.get("name").getAsString();
         }
         if (root.has("inParty")) {
            this.inParty = root.get("inParty").getAsBoolean();
         }
         this.members.clear();
         if (root.has("members") && root.get("members").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("members")) {
               this.members.add(el.getAsString());
            }
         }
      } catch (Throwable ignored) {
      }
   }

   public void createParty(String name) {
      this.partyName = (name == null || name.isBlank()) ? "NeverParty" : name.trim();
      this.inParty = true;
      if (!this.isEnabled()) {
         this.setState(true);
      }
      this.saveConfig();
   }

   public boolean addMember(String nick) {
      if (nick == null || nick.isBlank()) {
         return false;
      }
      String clean = nick.trim();
      for (String m : this.members) {
         if (m.equalsIgnoreCase(clean)) {
            return false;
         }
      }
      this.members.add(clean);
      this.inParty = true;
      if (!this.isEnabled()) {
         this.setState(true);
      }
      this.saveConfig();
      return true;
   }

   public boolean removeMember(String nick) {
      if (nick == null || nick.isBlank()) {
         return false;
      }
      boolean removed = this.members.removeIf(m -> m.equalsIgnoreCase(nick.trim()));
      if (removed) {
         this.saveConfig();
      }
      return removed;
   }

   public void leaveParty() {
      this.inParty = false;
      this.members.clear();
      this.pingPos = null;
      this.pingExpireMs = 0L;
      PartyWaypointManager.clearAll();
      this.saveConfig();
   }

   public void disbandParty() {
      this.leaveParty();
      this.partyName = "NeverParty";
      this.saveConfig();
   }

   public void pingHere(String label) {
      if (mc.player == null) {
         return;
      }
      this.pingPos = mc.player.position().add(0.0, 1.0, 0.0);
      this.pingExpireMs = System.currentTimeMillis() + this.getWaypointDuration() * 1000L;
      this.pingLabel = (label == null || label.isBlank()) ? "Ping" : label.trim();
      this.inParty = true;
      PartyWaypointManager.addWaypoint(this.pingLabel, this.pingPos, this.markerColor.getColor(), this.getWaypointDuration(), false);
   }

   public int getMarkerColor() {
      return this.markerColor.getColor();
   }

   public int getWaypointDuration() {
      return Math.max(5, this.waypointDuration.getInt());
   }

   public List<String> getMembers() {
      return Collections.unmodifiableList(this.members);
   }

   public String getPartyName() {
      return this.partyName;
   }

   public boolean isInParty() {
      return this.inParty;
   }

   public boolean isTreatAsFriends() {
      return this.treatAsFriends.isValue();
   }

   public boolean isPartyMember(String nick) {
      if (nick == null || this.members.isEmpty()) {
         return false;
      }
      for (String m : this.members) {
         if (m.equalsIgnoreCase(nick)) {
            return true;
         }
      }
      return false;
   }

   @EventHandler
   public void onKey(KeyEvent event) {
      if (!this.isEnabled() || mc.player == null || mc.screen != null) {
         return;
      }
      int pKey = this.pingBind.getKey();
      if (pKey != -1 && event.isKeyDown(pKey)) {
         PartyWaypointManager.addPingAtLook("Ping", this.markerColor.getColor(), this.getWaypointDuration());
      }
      int hKey = this.helpCalloutBind.getKey();
      if (hKey != -1 && event.isKeyDown(hKey)) {
         PartyWaypointManager.addHelpCallout("HELP", this.getWaypointDuration());
      }
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || !this.showWorldMarkers.isValue()) {
         return;
      }
      PartyWaypointManager.renderWorld(event.getStack());
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || mc.player == null) {
         return;
      }

      Matrix3x2fStack matrix = event.getDrawContext().pose();
      FontRenderer titleFont = Fonts.getSize(13, Fonts.Type.INTER_BOLD);
      FontRenderer rowFont = Fonts.getSize(11, Fonts.Type.INTER_DEFAULT);
      int accent = this.markerColor.getColor();

      if (this.showWorldMarkers.isValue()) {
         PartyWaypointManager.renderHud(matrix);
         if (mc.level != null && !this.members.isEmpty()) {
            for (Player player : mc.level.players()) {
               if (player == mc.player) {
                  continue;
               }
               String name = player.getName().getString();
               if (!this.isPartyMember(name)) {
                  continue;
               }
               Vec3 pos = player.position().add(0.0, player.getBbHeight() + 0.65, 0.0);
               Vec3 projected = ProjectionUtil.worldSpaceToScreenSpace(pos);
               if (projected.z > 0.0 && projected.z < 1.0) {
                  int dist = (int)Math.round(mc.player.distanceTo(player));
                  int hp = Math.round(player.getHealth() + player.getAbsorptionAmount());
                  String badge = name + "  ·  " + hp + " HP  ·  " + dist + "m";
                  float tw = rowFont.getStringWidth(badge);
                  float bx = (float)projected.x - (tw + 10.0F) * 0.5F;
                  float by = (float)projected.y - 16.0F;
                  rectangle.render(
                     ShapeProperties.create(matrix, bx, by, tw + 10.0F, 14.0F)
                        .round(4.0F)
                        .color(ColorUtil.multAlpha(0xFF0E1118, 0.86F))
                        .outlineColor(ColorUtil.multAlpha(accent, 0.85F))
                        .thickness(1.0F)
                        .build()
                  );
                  rowFont.drawString(matrix, badge, bx + 5.0F, by + 3.0F, ColorUtil.overCol(0xFFFFFFFF, accent, 0.35F));
               }
            }
         }
      }

      if (this.showHud.isValue() && (this.inParty || !this.members.isEmpty())) {
         float x = 12.0F;
         float y = 58.0F;
         String header = "Party: " + this.partyName + " (" + this.members.size() + ")";
         float maxW = titleFont.getStringWidth(header) + 22.0F;
         List<String> rows = new ArrayList<>();
         if (this.members.isEmpty()) {
            rows.add(".party add <ник>");
         } else {
            for (String m : this.members) {
               Player found = this.findPlayer(m);
               String line;
               if (found != null) {
                  int hp = Math.round(found.getHealth() + found.getAbsorptionAmount());
                  int dist = (int)Math.round(mc.player.distanceTo(found));
                  line = String.format(Locale.US, "%s  %d❤  %dm", m, hp, dist);
               } else {
                  line = m + "  (вне зоны)";
               }
               rows.add(line);
               maxW = Math.max(maxW, rowFont.getStringWidth(line) + 20.0F);
            }
         }

         float w = Math.max(122.0F, maxW);
         float h = 22.0F + rows.size() * 13.0F;
         HudStyleRenderer.drawPanel(matrix, x, y, w, h);
         titleFont.drawString(matrix, header, x + 8.0F, y + 5.5F, HudStyleRenderer.getTextColor());
         float ry = y + 20.0F;
         for (String row : rows) {
            rowFont.drawString(matrix, row, x + 8.0F, ry, HudStyleRenderer.getSubTextColor());
            ry += 13.0F;
         }
      }
   }

   private Player findPlayer(String name) {
      if (mc.level == null) {
         return null;
      }
      for (Player p : mc.level.players()) {
         if (p.getName().getString().equalsIgnoreCase(name)) {
            return p;
         }
      }
      return null;
   }
}
