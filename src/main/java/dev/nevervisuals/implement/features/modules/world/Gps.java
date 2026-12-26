package dev.nevervisuals.implement.features.modules.world;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import lombok.Generated;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.CameraType;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.GroupSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.api.system.animation.Animation;
import dev.nevervisuals.api.system.animation.Direction;
import dev.nevervisuals.api.system.animation.implement.DecelerateAnimation;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.localization.LocalizationManager;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.api.system.shape.implement.Image;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.base.util.render.WaypointVisuals;
import dev.nevervisuals.base.util.render.compat.GLCompat;
import dev.nevervisuals.base.util.render.compat.GuiMatrixCompat;

public class Gps extends Module {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Type WAYPOINT_LIST_TYPE = new TypeToken<List<Waypoint>>() {}.getType();
   private static final List<Waypoint> WAYPOINTS = new ArrayList<>();
   private static boolean waypointsLoaded = false;

   private record Card(float x, float y, float w) {
      boolean overlaps(Card b) {
         return Math.abs(this.y - b.y) < 33.0F && this.x < b.x + b.w + 4.0F && this.x + this.w + 4.0F > b.x;
      }
   }

   private final Animation radiusAnim = new DecelerateAnimation().setMs(150).setValue(12.0);
   private BlockPos targetPos = null;
   private boolean ignoreY = false;
   private String activeWaypointName = null;

   private final SelectSetting anchorType = new SelectSetting("setting.gps.anchor.name", "setting.gps.anchor.desc")
      .value("Point", "Crosshair")
      .selected("Point");
   private final SelectSetting arrowType = new SelectSetting("setting.gps.arrowtype.name", "setting.gps.arrowtype.desc")
      .value("Fill", "Outline")
      .selected("Fill");
   private final ValueSetting arrowSize = new ValueSetting("setting.gps.arrowsize.name", "setting.gps.arrowsize.desc").setValue(16.0F).range(8, 32);
   private final ValueSetting radiusSetting = new ValueSetting("setting.gps.arrowradius.name", "setting.gps.arrowradius.desc")
      .setValue(50.0F)
      .range(30, 100)
      .visible(() -> this.anchorType.isSelected("Crosshair"));
   private final ValueSetting markerSize = new ValueSetting("setting.gps.markersize.name", "setting.gps.markersize.desc")
      .setValue(16.0F)
      .range(8, 32)
      .visible(this::isMarkerVisible);
   private final BooleanSetting showDistance = new BooleanSetting("setting.gps.showdistance.name", "setting.gps.showdistance.desc").setValue(true);
   private final SelectSetting distancePosition = new SelectSetting("setting.gps.distanceposition.name", "setting.gps.distanceposition.desc")
      .value("Arrow", "Location Icon", "Both")
      .selected("Both");
   private final SelectSetting distanceTextPosition = new SelectSetting("setting.gps.distancetextposition.name", "setting.gps.distancetextposition.desc")
      .value("Above", "Follow", "Bottom")
      .selected("Bottom")
      .visible(() -> this.showDistance.isValue() && (this.distancePosition.isSelected("Arrow") || this.distancePosition.isSelected("Both")) && this.anchorType.isSelected("Point"));
   private final ColorSetting distanceColor = new ColorSetting("setting.gps.distancecolor.name", "setting.gps.distancecolor.desc").value(-1);
   private final BooleanSetting showBeam = new BooleanSetting("setting.gps.showbeam.name", "setting.gps.showbeam.desc").setValue(true);
   private final BooleanSetting showWaypointLabels = new BooleanSetting("setting.waypoints.distance.name", "setting.waypoints.distance.desc").setValue(true);
   private final BooleanSetting showOffscreen = new BooleanSetting("setting.gps.offscreen.name", "setting.gps.offscreen.desc").setValue(true);
   private final BooleanSetting showCrossDim = new BooleanSetting("setting.gps.crossdim.name", "setting.gps.crossdim.desc").setValue(true);
   private final BooleanSetting autoDelete = new BooleanSetting("setting.gps.autodelete.name", "setting.gps.autodelete.desc").setValue(false);
   private final ValueSetting autoDeleteDistance = new ValueSetting("setting.gps.autodeletedistance.name", "setting.gps.autodeletedistance.desc")
      .setValue(5.0F)
      .range(1, 10)
      .visible(this.autoDelete::isValue);

   public static Gps getInstance() {
      return Instance.get(Gps.class);
   }

   private boolean isMarkerVisible() {
      return this.showBeam.isValue();
   }

   public Gps() {
      super("module.gps.name", ModuleCategory.WORLD);
      GroupSetting arrowGroup = new GroupSetting("group.gps.arrow.name", "group.gps.arrow.desc", false)
         .settings(this.arrowType, this.arrowSize, this.radiusSetting);
      GroupSetting markerGroup = new GroupSetting("group.gps.marker.name", "group.gps.marker.desc", false)
         .settings(this.showBeam, this.markerSize, this.showWaypointLabels, this.showOffscreen, this.showCrossDim);
      GroupSetting distanceGroup = new GroupSetting("group.gps.distance.name", "group.gps.distance.desc", false)
         .settings(this.showDistance, this.distancePosition, this.distanceTextPosition, this.distanceColor);
      GroupSetting autoDeleteGroup = new GroupSetting("group.gps.autodelete.name", "group.gps.autodelete.desc", false)
         .settings(this.autoDelete, this.autoDeleteDistance);
      this.setup(this.anchorType, arrowGroup, markerGroup, distanceGroup, autoDeleteGroup);
      this.setStateSilent(true);
      ensureWaypointsLoaded();
      this.registerCommands();
   }

   private static Path waypointsPath() {
      return FabricLoader.getInstance().getConfigDir().resolve("nevervisuals").resolve("waypoints.json");
   }

   private static synchronized void ensureWaypointsLoaded() {
      if (waypointsLoaded) {
         return;
      }
      waypointsLoaded = true;
      Path p = waypointsPath();
      if (Files.isRegularFile(p)) {
         try {
            List<Waypoint> loaded = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), WAYPOINT_LIST_TYPE);
            if (loaded != null) {
               WAYPOINTS.clear();
               for (Waypoint wp : loaded) {
                  if (wp != null && wp.name != null && !wp.name.isBlank()) {
                     int col = wp.color != 0 ? wp.color : WaypointVisuals.resolveDefaultWaypointColor(wp.name, 0xFF8B5CF6);
                     String dim = wp.dimension != null ? wp.dimension : "minecraft:overworld";
                     String srv = wp.server != null ? wp.server : "local";
                     WAYPOINTS.add(new Waypoint(wp.name, wp.x, wp.y, wp.z, dim, srv, col));
                  }
               }
            }
         } catch (Exception ignored) {
         }
      }
   }

   private static void saveWaypointsAsync() {
      final String json;
      synchronized (WAYPOINTS) {
         json = GSON.toJson(new ArrayList<>(WAYPOINTS), WAYPOINT_LIST_TYPE);
      }
      CompletableFuture.runAsync(() -> {
         try {
            Path p = waypointsPath();
            Files.createDirectories(p.getParent());
            Files.writeString(p, json, StandardCharsets.UTF_8);
         } catch (IOException ignored) {
         }
      });
   }

   public static void addWaypoint(String name, double x, double y, double z, int color) {
      addWaypoint(name, x, y, z, color, true);
   }

   public static void addWaypoint(String name, double x, double y, double z, int color, boolean trackWithArrow) {
      if (name == null || name.isBlank()) {
         return;
      }
      ensureWaypointsLoaded();
      String clean = name.trim();
      String dim = currentDimension();
      String srv = currentServer();
      int resolvedColor = (color == 0 || color == ColorUtil.getClientColor())
         ? WaypointVisuals.resolveDefaultWaypointColor(clean, color)
         : color;
      WAYPOINTS.removeIf(w -> w.name.equalsIgnoreCase(clean) && w.dimension.equals(dim) && w.server.equals(srv));
      WAYPOINTS.add(new Waypoint(clean, x, y, z, dim, srv, resolvedColor));
      saveWaypointsAsync();
      Gps gps = getInstance();
      if (gps != null) {
         if (trackWithArrow) {
            gps.setTarget(BlockPos.containing(x, y, z), false, clean);
         } else if (!gps.isEnabled()) {
            gps.setState(true);
         }
      }
   }

   public static boolean removeWaypoint(String name) {
      if (name == null || name.isBlank()) {
         return false;
      }
      ensureWaypointsLoaded();
      String clean = name.trim();
      Gps gps = getInstance();
      boolean removedAny = false;
      Iterator<Waypoint> it = WAYPOINTS.iterator();
      while (it.hasNext()) {
         Waypoint wp = it.next();
         if (wp.name.equalsIgnoreCase(clean)) {
            it.remove();
            removedAny = true;
            if (gps != null && gps.matchesActiveTarget(wp)) {
               gps.targetPos = null;
               gps.ignoreY = false;
               gps.activeWaypointName = null;
            }
         }
      }
      if (removedAny) {
         saveWaypointsAsync();
         if (gps != null && gps.activeWaypointName != null && gps.activeWaypointName.equalsIgnoreCase(clean)) {
            gps.targetPos = null;
            gps.ignoreY = false;
            gps.activeWaypointName = null;
         }
      }
      return removedAny;
   }

   public static void clearWaypoints() {
      ensureWaypointsLoaded();
      WAYPOINTS.clear();
      saveWaypointsAsync();
      Gps gps = getInstance();
      if (gps != null) {
         gps.targetPos = null;
         gps.ignoreY = false;
         gps.activeWaypointName = null;
      }
   }

   private boolean matchesActiveTarget(Waypoint wp) {
      if (this.activeWaypointName != null && wp.name.equalsIgnoreCase(this.activeWaypointName)) {
         return true;
      }
      if (this.targetPos == null) {
         return false;
      }
      return Math.abs(Math.round(wp.x) - this.targetPos.getX()) <= 1
         && Math.abs(Math.round(wp.z) - this.targetPos.getZ()) <= 1
         && (this.ignoreY || Math.abs(Math.round(wp.y) - this.targetPos.getY()) <= 1);
   }

   public static List<Waypoint> listWaypoints() {
      ensureWaypointsLoaded();
      return Collections.unmodifiableList(WAYPOINTS);
   }

   public static boolean trackWaypoint(String name) {
      if (name == null || name.isBlank()) {
         return false;
      }
      String dim = currentDimension();
      String srv = currentServer();
      for (Waypoint wp : WAYPOINTS) {
         if (wp.name.equalsIgnoreCase(name.trim()) && wp.dimension.equals(dim) && wp.server.equals(srv)) {
            Gps gps = getInstance();
            if (gps != null) {
               gps.setTarget(BlockPos.containing(wp.x, wp.y, wp.z), false, wp.name);
            }
            return true;
         }
      }
      return false;
   }

   private static String currentDimension() {
      return mc.level != null ? mc.level.dimension().identifier().toString() : "unknown";
   }

   private static String currentServer() {
      return mc.getCurrentServer() != null ? mc.getCurrentServer().ip : "local";
   }

   private void registerCommands() {
      ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
         ClientCommandManager.literal("gps")
            .then(ClientCommandManager.literal("clear").executes(context -> {
               this.setTarget(null, false);
               String message = LocalizationManager.getInstance().get("message.gps.cleared");
               ((FabricClientCommandSource)context.getSource()).sendFeedback(Component.nullToEmpty("§a" + message));
               return 1;
            }))
            .then(ClientCommandManager.literal("list").executes(context -> {
               FabricClientCommandSource src = (FabricClientCommandSource)context.getSource();
               if (WAYPOINTS.isEmpty()) {
                  src.sendFeedback(Component.nullToEmpty("§7Вейпоинты не заданы."));
               } else {
                  for (Waypoint wp : WAYPOINTS) {
                     src.sendFeedback(Component.nullToEmpty(String.format(Locale.US, "§b%s: §f%.0f %.0f %.0f", wp.name(), wp.x(), wp.y(), wp.z())));
                  }
               }
               return 1;
            }))
            .then(ClientCommandManager.literal("del")
               .then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(context -> {
                  String name = StringArgumentType.getString(context, "name");
                  boolean ok = removeWaypoint(name);
                  ((FabricClientCommandSource)context.getSource()).sendFeedback(Component.nullToEmpty(ok ? "§eМетка удалена: §f" + name : "§cМетка не найдена."));
                  return 1;
               }))
            )
            .then(ClientCommandManager.literal("add")
               .then(ClientCommandManager.argument("name", StringArgumentType.word())
                  .executes(context -> {
                     String name = StringArgumentType.getString(context, "name");
                     double x = mc.player != null ? mc.player.getX() : 0.0;
                     double y = mc.player != null ? mc.player.getY() : 64.0;
                     double z = mc.player != null ? mc.player.getZ() : 0.0;
                     addWaypoint(name, x, y, z, ColorUtil.getClientColor(), true);
                     ((FabricClientCommandSource)context.getSource()).sendFeedback(Component.nullToEmpty("§aМетка добавлена: §f" + name));
                     return 1;
                  })
                  .then(ClientCommandManager.argument("x", IntegerArgumentType.integer())
                     .then(ClientCommandManager.argument("y", IntegerArgumentType.integer())
                        .then(ClientCommandManager.argument("z", IntegerArgumentType.integer()).executes(context -> {
                           String name = StringArgumentType.getString(context, "name");
                           int x = IntegerArgumentType.getInteger(context, "x");
                           int y = IntegerArgumentType.getInteger(context, "y");
                           int z = IntegerArgumentType.getInteger(context, "z");
                           addWaypoint(name, x + 0.5, y, z + 0.5, ColorUtil.getClientColor(), true);
                           ((FabricClientCommandSource)context.getSource()).sendFeedback(Component.nullToEmpty("§aМетка добавлена: §f" + name));
                           return 1;
                        }))
                     )
                  )
               )
            )
            .then(ClientCommandManager.argument("x", IntegerArgumentType.integer())
               .then(ClientCommandManager.argument("y", IntegerArgumentType.integer())
                  .then(ClientCommandManager.argument("z", IntegerArgumentType.integer()).executes(context -> {
                     int x = IntegerArgumentType.getInteger(context, "x");
                     int y = IntegerArgumentType.getInteger(context, "y");
                     int z = IntegerArgumentType.getInteger(context, "z");
                     this.setTarget(new BlockPos(x, y, z), false);
                     String message = LocalizationManager.getInstance().getFormatted("message.gps.set", x, y, z);
                     ((FabricClientCommandSource)context.getSource()).sendFeedback(Component.nullToEmpty("§a" + message));
                     return 1;
                  }))
                  .executes(context -> {
                     int x = IntegerArgumentType.getInteger(context, "x");
                     int z = IntegerArgumentType.getInteger(context, "y");
                     this.setTarget(new BlockPos(x, 0, z), true);
                     String message = LocalizationManager.getInstance().getFormatted("message.gps.setnoheight", x, z);
                     ((FabricClientCommandSource)context.getSource()).sendFeedback(Component.nullToEmpty("§a" + message));
                     return 1;
                  })
               )
            )
      ));
   }

   @EventHandler
   public void onTick(TickEvent e) {
      if (mc.player == null) {
         return;
      }
      this.radiusAnim.setDirection(mc.player.isSprinting() ? Direction.FORWARDS : Direction.BACKWARDS);
         if (this.autoDelete.isValue() && this.targetPos != null) {
            float distance = this.getDistanceToTarget();
            if (distance <= this.autoDeleteDistance.getValue()) {
               this.targetPos = null;
               this.ignoreY = false;
               this.activeWaypointName = null;
               String message = LocalizationManager.getInstance().get("message.gps.targetreached");
               mc.player.displayClientMessage(Component.nullToEmpty("§a" + message), false);
            }
         }
   }

   private Vec3 resolveRenderPos(Waypoint wp, String currentDim) {
      if (wp.dimension.equals(currentDim)) {
         return new Vec3(wp.x, wp.y, wp.z);
      }
      if (!this.showCrossDim.isValue()) {
         return null;
      }
      if ("minecraft:overworld".equals(currentDim) && "minecraft:the_nether".equals(wp.dimension)) {
         return new Vec3(wp.x * 8.0, wp.y, wp.z * 8.0);
      }
      if ("minecraft:the_nether".equals(currentDim) && "minecraft:overworld".equals(wp.dimension)) {
         return new Vec3(wp.x / 8.0, wp.y, wp.z / 8.0);
      }
      return null;
   }

   private static String dimBadge(String dim, boolean crossDim) {
      if (!crossDim) {
         return "";
      }
      if ("minecraft:the_nether".equals(dim)) {
         return "Незер";
      }
      if ("minecraft:the_end".equals(dim)) {
         return "Энд";
      }
      return "Мир";
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || !this.showBeam.isValue() || mc.level == null) {
         return;
      }
      ensureWaypointsLoaded();
      String dim = currentDimension();
      String srv = currentServer();
      Pose entry = event.getStack().last();
      long now = System.currentTimeMillis();
      boolean matchedTarget = false;

      for (Waypoint wp : new ArrayList<>(WAYPOINTS)) {
         if (!wp.server.equals(srv)) {
            continue;
         }
         Vec3 base = this.resolveRenderPos(wp, dim);
         if (base == null) {
            continue;
         }
         if (this.matchesActiveTarget(wp)) {
            matchedTarget = true;
         }
         int beamColor = wp.color != 0 ? wp.color : ColorUtil.getClientColor();
         WaypointVisuals.drawWorldBeacon(entry, base, beamColor, 96.0F, now);
      }

      if (this.targetPos != null && !matchedTarget) {
         double ty = this.ignoreY && mc.player != null ? mc.player.getY() : this.targetPos.getY();
         Vec3 base = new Vec3(this.targetPos.getX() + 0.5, ty, this.targetPos.getZ() + 0.5);
         WaypointVisuals.drawWorldBeacon(entry, base, ColorUtil.getClientColor(), 96.0F, now);
      }
   }

   @EventHandler
   public void onDraw(DrawEvent e) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         return;
      }
      ensureWaypointsLoaded();
      GuiGraphics ctx = e.getDrawContext();
      Matrix3x2fStack matrix = ctx.pose();

      // 1. Render unified glass 2D waypoint cards
      this.renderWaypoints2D(ctx);

      // 2. Render directional GPS arrow + location card for active targetPos
      if (this.targetPos != null) {
         float middleW = mc.getWindow().getGuiScaledWidth() / 2.0F;
         float middleH = mc.getWindow().getGuiScaledHeight() / 2.0F;
         float size = this.arrowSize.getValue();
         float anchorX;
         float anchorY;
         float posY;
         if (this.anchorType.isSelected("Point")) {
            anchorX = middleW;
            anchorY = middleH / 2.0F;
            posY = anchorY;
         } else {
            anchorX = middleW;
            anchorY = middleH;
            float radius = this.radiusSetting.getValue() + this.radiusAnim.getOutput().floatValue();
            posY = anchorY - radius;
         }

         if (!mc.options.hideGui && mc.options.getCameraType().equals(CameraType.FIRST_PERSON)) {
            float yaw = this.getRotationToTarget() - this.getInterpolatedYaw();
            GLCompat.enableBlend();
            GLCompat.disableCull();
            GLCompat.disableDepthTest();
            GLCompat.defaultBlendFunc();
            GLCompat.setShaderTexture(0, this.getArrowTexture());
            GLCompat.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int color = ColorUtil.getClientColor();
            matrix.pushMatrix();
            matrix.translate(anchorX, anchorY);
            matrix.rotate((float)Math.toRadians(yaw));
            matrix.translate(-anchorX, -anchorY);
            Matrix4f matrix4f = GuiMatrixCompat.positionMatrix(matrix);
            buffer.addVertex(matrix4f, anchorX - size / 2.0F, posY + size, 0.0F)
               .setUv(0.0F, 1.0F)
               .setColor(ColorUtil.multAlpha(ColorUtil.multDark(color, 0.4F), 0.5F));
            buffer.addVertex(matrix4f, anchorX + size / 2.0F, posY + size, 0.0F)
               .setUv(1.0F, 1.0F)
               .setColor(ColorUtil.multAlpha(ColorUtil.multDark(color, 0.4F), 0.5F));
            buffer.addVertex(matrix4f, anchorX + size / 2.0F, posY, 0.0F).setUv(1.0F, 0.0F).setColor(color);
            buffer.addVertex(matrix4f, anchorX - size / 2.0F, posY, 0.0F).setUv(0.0F, 0.0F).setColor(color);
            BufferRenderer.drawWithGlobalProgram(buffer.buildOrThrow());
            GLCompat.enableDepthTest();
            GLCompat.enableCull();
            GLCompat.defaultBlendFunc();
            GLCompat.disableBlend();
            if (this.showDistance.isValue() && (this.distancePosition.isSelected("Arrow") || this.distancePosition.isSelected("Both"))) {
               this.renderDistanceOnArrow(matrix, anchorX, anchorY, posY, size, yaw);
            }

            matrix.popMatrix();
         }

         if (this.showBeam.isValue()) {
            this.renderLocationIcon(ctx);
         }
      }
   }

   private void renderWaypoints2D(GuiGraphics context) {
      String dim = currentDimension();
      String srv = currentServer();
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      Vec3 playerPos = mc.player.position();
      List<Card> placed = new ArrayList<>();

      List<Waypoint> active = new ArrayList<>();
      for (Waypoint wp : new ArrayList<>(WAYPOINTS)) {
         if (wp.server.equals(srv) && this.resolveRenderPos(wp, dim) != null) {
            active.add(wp);
         }
      }
      active.sort(Comparator.comparingDouble(wp -> {
         Vec3 p = this.resolveRenderPos(wp, dim);
         return p == null ? Double.MAX_VALUE : p.distanceToSqr(playerPos);
      }));

      for (Waypoint wp : active) {
         Vec3 targetPosVec = this.resolveRenderPos(wp, dim);
         if (targetPosVec == null) {
            continue;
         }
         boolean crossDim = !wp.dimension.equals(dim);
         boolean isDeath = WaypointVisuals.resolveWaypointItem(wp.name).is(Items.SKELETON_SKULL);
         Vec3 screen = ProjectionUtil.worldSpaceToScreenSpace(targetPosVec.add(0.0, 2.2, 0.0));
         boolean off = screen.z <= 0.0 || screen.z >= 1.0 || screen.x < 4.0 || screen.x > sw - 4.0 || screen.y < 4.0 || screen.y > sh - 4.0;
         if (off && !this.showOffscreen.isValue()) {
            continue;
         }

         int dist = (int)Math.round(playerPos.distanceTo(targetPosVec));
         int wpColor = wp.color != 0 ? wp.color : ColorUtil.getClientColor();
         double dx = targetPosVec.x - playerPos.x;
         double dz = targetPosVec.z - playerPos.z;
         float angle = (float)(Math.atan2(-dx, dz) - Math.toRadians(mc.gameRenderer.getMainCamera().yRot()));

         String badge = crossDim ? dimBadge(wp.dimension, true) : (isDeath ? "СМЕРТЬ" : (this.matchesActiveTarget(wp) ? "GPS" : ""));
         String subline = this.showWaypointLabels.isValue()
            ? String.format(Locale.US, "%dм · %d, %d, %d", dist, Math.round(targetPosVec.x), Math.round(targetPosVec.y), Math.round(targetPosVec.z))
            : (dist + "м");

         float h = 29.0F;
         float w = Math.min(sw - 28.0F, WaypointVisuals.measureCardWidth(wp.name, badge, subline));
         if (w < 48.0F || sh < 44.0F) {
            break;
         }
         float x = off
            ? (Math.sin(angle) < 0 ? 14.0F : sw - w - 14.0F)
            : Math.clamp((float)screen.x - w * 0.5F, 6.0F, sw - w - 6.0F);
         float y = off
            ? Math.clamp(sh * 0.5F + 24.0F, 6.0F, sh - h - 8.0F)
            : Math.clamp((float)screen.y - h - 6.0F, 6.0F, sh - h - 10.0F);

         Card slot = null;
         for (int i = 0; i <= placed.size() * 2; i++) {
            float yy = y + ((i + 1) / 2) * (i % 2 == 1 ? -33.0F : 33.0F);
            if (yy < 4.0F || yy > sh - h - 8.0F) {
               continue;
            }
            Card candidate = new Card(x, yy, w);
            if (placed.stream().noneMatch(candidate::overlaps)) {
               slot = candidate;
               break;
            }
         }
         if (slot == null) {
            continue;
         }
         placed.add(slot);

         ItemStack icon = WaypointVisuals.resolveWaypointItem(wp.name);
         int subCol = ColorUtil.replAlpha(ColorUtil.lighter(wpColor, 2), 0.96F);
         WaypointVisuals.drawMarkerCard(
            context, slot.x, slot.y, w, h, wpColor, icon, wp.name, badge, subline, subCol, -1.0F, off, angle, !off
         );
      }
   }

   private void renderDistanceOnArrow(Matrix3x2fStack matrix, float anchorX, float anchorY, float posY, float size, float yaw) {
      int distance = Math.max(0, Math.round(this.getDistanceToTarget()));
      String distanceText = distance + " бл.";
      FontRenderer font = Fonts.getSize(12, Fonts.Type.INTER_BOLD);
      float textWidth = font.getStringWidth(distanceText);
      float padX = 4.0F;
      float pillW = textWidth + padX * 2.0F;
      float pillH = 12.0F;
      if (this.anchorType.isSelected("Point")) {
         float textX = anchorX - textWidth / 2.0F;
         switch (this.distanceTextPosition.getSelected()) {
            case "Above": {
               float textY = posY - 13.0F;
               rectangle.render(ShapeProperties.create(matrix, anchorX - pillW / 2.0F, textY - 1.5F, pillW, pillH).round(3.5F).color(0xAA0D0E14).build());
               font.drawCenteredInRow(matrix, distanceText, anchorX - pillW / 2.0F, textY - 1.5F, pillW, pillH, this.distanceColor.getColor());
               break;
            }
            case "Follow": {
               float textY = posY + size + 3.0F;
               rectangle.render(ShapeProperties.create(matrix, anchorX - pillW / 2.0F, textY - 1.5F, pillW, pillH).round(3.5F).color(0xAA0D0E14).build());
               font.drawCenteredInRow(matrix, distanceText, anchorX - pillW / 2.0F, textY - 1.5F, pillW, pillH, this.distanceColor.getColor());
               break;
            }
            case "Bottom": {
               matrix.popMatrix();
               float textY = posY + size + 3.0F;
               rectangle.render(ShapeProperties.create(matrix, anchorX - pillW / 2.0F, textY - 1.5F, pillW, pillH).round(3.5F).color(0xAA0D0E14).build());
               font.drawCenteredInRow(matrix, distanceText, anchorX - pillW / 2.0F, textY - 1.5F, pillW, pillH, this.distanceColor.getColor());
               matrix.pushMatrix();
               matrix.translate(anchorX, anchorY);
               matrix.rotate((float)Math.toRadians(yaw));
               matrix.translate(-anchorX, -anchorY);
               break;
            }
         }
      } else {
         matrix.popMatrix();
         double rad = Math.toRadians(yaw);
         float offsetDist = this.radiusSetting.getValue() + this.radiusAnim.getOutput().floatValue() + size * 0.65F + 7.0F;
         float labelX = anchorX + (float)Math.sin(rad) * offsetDist;
         float labelY = anchorY - (float)Math.cos(rad) * offsetDist;
         rectangle.render(ShapeProperties.create(matrix, labelX - pillW / 2.0F, labelY - pillH / 2.0F, pillW, pillH).round(3.5F).color(0xAA0D0E14).build());
         font.drawCenteredInRow(matrix, distanceText, labelX - pillW / 2.0F, labelY - pillH / 2.0F, pillW, pillH, this.distanceColor.getColor());
         matrix.pushMatrix();
         matrix.translate(anchorX, anchorY);
         matrix.rotate((float)rad);
         matrix.translate(-anchorX, -anchorY);
      }
   }

   private void renderLocationIcon(GuiGraphics context) {
      String dim = currentDimension();
      String srv = currentServer();
      for (Waypoint wp : WAYPOINTS) {
         if (wp.dimension.equals(dim) && wp.server.equals(srv) && this.matchesActiveTarget(wp)) {
            return;
         }
      }

      float yOffset = mc.player.getBbHeight() / 2.0F;
      double targetY;
      if (this.ignoreY) {
         targetY = Mth.lerp(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false), mc.player.yo + yOffset, mc.player.getY() + yOffset);
      } else {
         targetY = this.targetPos.getY() + 0.5;
      }

      Vec3 targetWorldPos = new Vec3(this.targetPos.getX() + 0.5, targetY + 1.5, this.targetPos.getZ() + 0.5);
      Vec3 screenPos = ProjectionUtil.worldSpaceToScreenSpace(targetWorldPos);
      if (screenPos.z > 0.0 && screenPos.z < 1.0) {
         int screenWidth = mc.getWindow().getGuiScaledWidth();
         int screenHeight = mc.getWindow().getGuiScaledHeight();
         if (screenPos.x >= -60.0 && screenPos.x <= screenWidth + 60.0 && screenPos.y >= -60.0 && screenPos.y <= screenHeight + 60.0) {
            int color = ColorUtil.getClientColor();
            boolean showDist = this.showDistance.isValue() && (this.distancePosition.isSelected("Location Icon") || this.distancePosition.isSelected("Both"));
            int dist = Math.max(0, Math.round(this.getDistanceToTarget()));
            String subline = showDist
               ? (this.ignoreY
                  ? String.format(Locale.US, "%dм · %d, ~, %d", dist, this.targetPos.getX(), this.targetPos.getZ())
                  : String.format(Locale.US, "%dм · %d, %d, %d", dist, this.targetPos.getX(), this.targetPos.getY(), this.targetPos.getZ()))
               : (this.ignoreY
                  ? String.format(Locale.US, "%d, ~, %d", this.targetPos.getX(), this.targetPos.getZ())
                  : String.format(Locale.US, "%d, %d, %d", this.targetPos.getX(), this.targetPos.getY(), this.targetPos.getZ()));
            float h = 29.0F;
            float w = WaypointVisuals.measureCardWidth("GPS", "ЦЕЛЬ", subline);
            float bx = Math.clamp((float)screenPos.x - w * 0.5F, 6.0F, screenWidth - w - 6.0F);
            float by = Math.clamp((float)screenPos.y - h - 6.0F, 6.0F, screenHeight - h - 10.0F);
            WaypointVisuals.drawMarkerCard(
               context,
               bx,
               by,
               w,
               h,
               color,
               WaypointVisuals.resolveWaypointItem("gps"),
               "GPS",
               "ЦЕЛЬ",
               subline,
               ColorUtil.replAlpha(ColorUtil.lighter(color, 2), 0.96F),
               -1.0F,
               false,
               0.0F,
               true
            );
         }
      }
   }

   private void drawWaypointBeaconIcon(Matrix3x2fStack matrix, float cx, float cy, float size, int color) {
      float outerHalo = size * 1.45F;
      float diamond = size * 0.92F;
      float core = size * 0.38F;

      // Subtle glowing vertical pin stem below the diamond
      rectangle.render(
         ShapeProperties.create(matrix, cx - 1.0F, cy + size * 0.42F, 2.0F, size * 0.55F)
            .round(1.0F)
            .color(ColorUtil.multAlpha(color, 0.85F), ColorUtil.multAlpha(color, 0.85F), ColorUtil.multAlpha(color, 0.08F), ColorUtil.multAlpha(color, 0.08F))
            .build()
      );

      matrix.pushMatrix();
      matrix.translate(cx, cy);
      matrix.rotate((float)(Math.PI * 0.25));

      rectangle.render(
         ShapeProperties.create(matrix, -outerHalo * 0.5F, -outerHalo * 0.5F, outerHalo, outerHalo)
            .round(outerHalo * 0.28F)
            .color(ColorUtil.multAlpha(color, 0.28F))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, -diamond * 0.5F, -diamond * 0.5F, diamond, diamond)
            .round(diamond * 0.24F)
            .color(ColorUtil.replAlpha(color, 0.96F))
            .build()
      );
      rectangle.render(
         ShapeProperties.create(matrix, -core * 0.5F, -core * 0.5F, core, core)
            .round(core * 0.25F)
            .color(0xFFFFFFFF)
            .build()
      );

      matrix.popMatrix();
   }

   private float getRotationToTarget() {
      float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
      double playerX = Mth.lerp(tickDelta, mc.player.xo, mc.player.getX());
      double playerZ = Mth.lerp(tickDelta, mc.player.zo, mc.player.getZ());
      double x = this.targetPos.getX() - playerX;
      double z = this.targetPos.getZ() - playerZ;
      return (float)(-(Math.atan2(x, z) * (180.0 / Math.PI)));
   }

   private float getInterpolatedYaw() {
      float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
      return Mth.lerp(tickDelta, mc.player.yRotO, mc.player.getYRot());
   }

   private float getDistanceToTarget() {
      float tickDelta = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
      double playerX = Mth.lerp(tickDelta, mc.player.xo, mc.player.getX());
      double playerZ = Mth.lerp(tickDelta, mc.player.zo, mc.player.getZ());
      double dx = this.targetPos.getX() - playerX;
      double dz = this.targetPos.getZ() - playerZ;
      return (float)Math.sqrt(dx * dx + dz * dz);
   }

   public Identifier getArrowTexture() {
      return switch (this.arrowType.getSelected()) {
         case "Fill" -> Identifier.parse("textures/arrows/arrow_fill.png");
         case "Outline" -> Identifier.parse("textures/arrows/arrow_outline.png");
         default -> null;
      };
   }

   public void setTarget(BlockPos targetPos, boolean ignoreY) {
      this.setTarget(targetPos, ignoreY, null);
   }

   public void setTarget(BlockPos targetPos, boolean ignoreY, String waypointName) {
      this.targetPos = targetPos;
      this.ignoreY = ignoreY;
      this.activeWaypointName = targetPos != null ? waypointName : null;
      if (targetPos != null && !this.isEnabled()) {
         this.setState(true);
      }
   }

   @Generated
   public Animation getRadiusAnim() {
      return this.radiusAnim;
   }

   @Generated
   public BlockPos getTargetPos() {
      return this.targetPos;
   }

   @Generated
   public boolean isIgnoreY() {
      return this.ignoreY;
   }

   @Generated
   public SelectSetting getAnchorType() {
      return this.anchorType;
   }

   @Generated
   public SelectSetting getArrowType() {
      return this.arrowType;
   }

   @Generated
   public ValueSetting getArrowSize() {
      return this.arrowSize;
   }

   @Generated
   public ValueSetting getRadiusSetting() {
      return this.radiusSetting;
   }

   @Generated
   public ValueSetting getMarkerSize() {
      return this.markerSize;
   }

   @Generated
   public BooleanSetting getShowDistance() {
      return this.showDistance;
   }

   @Generated
   public SelectSetting getDistancePosition() {
      return this.distancePosition;
   }

   @Generated
   public SelectSetting getDistanceTextPosition() {
      return this.distanceTextPosition;
   }

   @Generated
   public ColorSetting getDistanceColor() {
      return this.distanceColor;
   }

   @Generated
   public BooleanSetting getShowBeam() {
      return this.showBeam;
   }

   @Generated
   public BooleanSetting getShowWaypointLabels() {
      return this.showWaypointLabels;
   }

   @Generated
   public BooleanSetting getAutoDelete() {
      return this.autoDelete;
   }

   @Generated
   public ValueSetting getAutoDeleteDistance() {
      return this.autoDeleteDistance;
   }

   public record Waypoint(String name, double x, double y, double z, String dimension, String server, int color) {
   }
}
