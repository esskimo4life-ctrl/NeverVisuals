package dev.nevervisuals.implement.features.modules.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.packet.PacketEvent;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.DrawEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.event.events.world.PlayerLeaveWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ColorSetting;
import dev.nevervisuals.api.feature.module.setting.implement.SelectSetting;
import dev.nevervisuals.api.system.font.FontRenderer;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.base.util.color.ColorUtil;
import dev.nevervisuals.base.util.math.ProjectionUtil;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.HudStyleRenderer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix4f;

public class StructureInfo extends Module {
   private static final double MAX_RENDER_DISTANCE = 100.0;

   private static final class LazyBlocks {
      static final Set<Block> TRACKED_BLOCKS = buildTrackedBlocks();

      private static Set<Block> buildTrackedBlocks() {
         Set<Block> blocks = new HashSet<>();
         for (TrapType t : TrapType.values()) {
            blocks.addAll(t.blocks);
         }
         for (SlabType s : SlabType.values()) {
            blocks.addAll(s.primaryBlocks);
            blocks.addAll(s.optionalBlocks);
         }
         for (HolyWorldTrapType hw : HolyWorldTrapType.values()) {
            blocks.addAll(hw.blocks);
         }
         return Set.copyOf(blocks);
      }
   }

   private static final class LazyIcons {
      static final ItemStack ICON_TRAP = Items.NETHERITE_SCRAP.getDefaultInstance();
      static final ItemStack ICON_EXP_TRAP = Items.FIRE_CHARGE.getDefaultInstance();
      static final ItemStack ICON_SLAB = Items.DRIED_KELP.getDefaultInstance();
      static final ItemStack ICON_STAN = Items.NETHER_STAR.getDefaultInstance();
   }

   private static final int[][] BOX_FACES = {
      {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}
   };
   private static final int[][] BOX_EDGES = {
      {0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}
   };

   public final SelectSetting server = new SelectSetting("setting.structureinfo.server.name", "setting.structureinfo.server.desc")
      .value("Авто", "FunTime/SpookyTime", "HolyWorld")
      .selected("Авто");
   public final BooleanSetting showBossBar = new BooleanSetting("setting.structureinfo.bossbar.name", "setting.structureinfo.bossbar.desc")
      .setValue(true);
   public final BooleanSetting showBox = new BooleanSetting("setting.structureinfo.box.name", "setting.structureinfo.box.desc")
      .setValue(true);
   public final BooleanSetting showTag = new BooleanSetting("setting.structureinfo.tag.name", "setting.structureinfo.tag.desc")
      .setValue(true);
   public final SelectSetting colorMode = new SelectSetting("setting.structureinfo.colormode.name", "setting.structureinfo.colormode.desc")
      .value("Client", "Custom")
      .selected("Client");
   public final ColorSetting color = new ColorSetting("setting.structureinfo.color.name", "setting.structureinfo.color.desc")
      .setColor(0xFF7C6CF6)
      .visible(() -> this.colorMode.isSelected("Custom"));

   private final ConcurrentHashMap<BlockPos, ActiveStructure> activeStructures = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<BlockPos, Block> pendingBlocks = new ConcurrentHashMap<>();
   private final Set<BlockPos> pendingAirBlocks = ConcurrentHashMap.newKeySet();
   private volatile long pendingStartMs = 0L;
   private final Set<UUID> managedBossBars = new HashSet<>();
   private ClientLevel lastLevel;

   private boolean isHolyWorldMode() {
      if (this.server.isSelected("HolyWorld")) {
         return true;
      }
      if (this.server.isSelected("FunTime/SpookyTime")) {
         return false;
      }
      if (mc.getCurrentServer() != null && mc.getCurrentServer().ip != null) {
         String host = mc.getCurrentServer().ip.toLowerCase(Locale.ROOT);
         return host.contains("holyworld") || host.contains("hw.");
      }
      return false;
   }

   @Override
   public java.util.List<net.minecraft.resources.Identifier> getMenuIcons() {
      return java.util.List.of(dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_FUNTIME, dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_HOLYWORLD);
   }

   @Override
   public net.minecraft.resources.Identifier getIcon() {
      return isHolyWorldMode()
         ? dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_HOLYWORLD
         : dev.nevervisuals.implement.menu.styled.UiIcons.SERVER_FUNTIME;
   }

   public static StructureInfo getInstance() {
      return Instance.get(StructureInfo.class);
   }

   public StructureInfo() {
      super("module.structureinfo.name", ModuleCategory.WORLD);
      this.setup(this.server, this.showBossBar, this.showBox, this.showTag, this.colorMode, this.color);
   }

   @Override
   public void activate() {
      super.activate();
      this.resetAll();
   }

   @Override
   public void deactivate() {
      this.resetAll();
      super.deactivate();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.resetAll();
   }

   @EventHandler
   public void onWorldLeave(PlayerLeaveWorldEvent event) {
      this.resetAll();
   }

   private void resetAll() {
      this.activeStructures.clear();
      this.pendingBlocks.clear();
      this.pendingAirBlocks.clear();
      this.pendingStartMs = 0L;
      this.clearManagedBossBars();
   }

   @EventHandler
   public void onPacket(PacketEvent event) {
      if (!this.isEnabled() || event.getType() != PacketEvent.Type.RECEIVE || mc.level == null || mc.player == null) {
         return;
      }

      boolean hwMode = this.isHolyWorldMode();
      if (event.getPacket() instanceof ClientboundSectionBlocksUpdatePacket packet) {
         mc.execute(() -> {
            if (!this.isEnabled() || mc.level == null) {
               return;
            }
            packet.runUpdates((pos, state) -> {
               if (state.isAir()) {
                  if (hwMode) {
                     if (this.pendingBlocks.isEmpty() && this.pendingAirBlocks.isEmpty()) {
                        this.pendingStartMs = System.currentTimeMillis();
                     }
                     this.pendingAirBlocks.add(pos.immutable());
                  }
               } else if (hwMode ? !state.liquid() : LazyBlocks.TRACKED_BLOCKS.contains(state.getBlock())) {
                  if (this.pendingBlocks.isEmpty() && this.pendingAirBlocks.isEmpty()) {
                     this.pendingStartMs = System.currentTimeMillis();
                  }
                  this.pendingBlocks.put(pos.immutable(), state.getBlock());
               }
            });
         });
      } else if (event.getPacket() instanceof ClientboundBlockUpdatePacket packet) {
         var state = packet.getBlockState();
         Block block = state.getBlock();
         if (state.isAir()) {
            if (hwMode) {
               BlockPos immutablePos = packet.getPos().immutable();
               mc.execute(() -> {
                  if (this.isEnabled() && mc.level != null) {
                     if (this.pendingBlocks.isEmpty() && this.pendingAirBlocks.isEmpty()) {
                        this.pendingStartMs = System.currentTimeMillis();
                     }
                     this.pendingAirBlocks.add(immutablePos);
                  }
               });
            }
         } else if (hwMode ? !state.liquid() : LazyBlocks.TRACKED_BLOCKS.contains(block)) {
            BlockPos immutablePos = packet.getPos().immutable();
            mc.execute(() -> {
               if (this.isEnabled() && mc.level != null) {
                  if (this.pendingBlocks.isEmpty() && this.pendingAirBlocks.isEmpty()) {
                     this.pendingStartMs = System.currentTimeMillis();
                  }
                  this.pendingBlocks.put(immutablePos, block);
               }
            });
         }
      } else if (hwMode && event.getPacket() instanceof ClientboundSoundPacket packet) {
         String soundId = packet.getSound().value().location().toString();
         if (soundId.contains("block.beacon.deactivate") || soundId.contains("block.beacon.activate")) {
            BlockPos pos = new BlockPos((int)Math.floor(packet.getX()), (int)Math.floor(packet.getY()), (int)Math.floor(packet.getZ()));
            mc.execute(() -> {
               if (!this.isEnabled() || mc.level == null) {
                  return;
               }
               // Skip duplicate Stun within 4 blocks of an active Stun
               for (ActiveStructure existing : this.activeStructures.values()) {
                  if (existing.holyWorld && "Стан".equals(existing.name) && existing.centerPos.closerThan(pos, 4.0)) {
                     return;
                  }
               }
               // Exact 30x30x30 Stun cube
               AABB stunBox = new AABB(
                  pos.getX() - 15.0, pos.getY() - 15.0, pos.getZ() - 15.0,
                  pos.getX() + 15.0, pos.getY() + 15.0, pos.getZ() + 15.0
               );
               this.activeStructures.put(pos, new ActiveStructure(pos, "Стан", LazyIcons.ICON_STAN, 15000L, stunBox, true));
            });
         }
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         return;
      }

      if (mc.level != this.lastLevel) {
         this.lastLevel = mc.level;
         this.resetAll();
      }

      long now = System.currentTimeMillis();
      this.activeStructures.entrySet().removeIf(entry -> now - entry.getValue().startMs > entry.getValue().durationMs);

      this.syncBossBars(now);

      if (!this.pendingBlocks.isEmpty() || !this.pendingAirBlocks.isEmpty()) {
         // Wait a short 2-tick window (90ms) so multi-packet traps merge cleanly
         if (this.pendingStartMs > 0L && now - this.pendingStartMs < 90L && this.pendingBlocks.size() + this.pendingAirBlocks.size() < 40) {
            return;
         }
         boolean hwMode = this.isHolyWorldMode();
         if (this.pendingBlocks.size() >= 2) {
            Set<Block> blockSet = new HashSet<>(this.pendingBlocks.values());
            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            int maxZ = Integer.MIN_VALUE;

            for (BlockPos p : this.pendingBlocks.keySet()) {
               minX = Math.min(minX, p.getX());
               minY = Math.min(minY, p.getY());
               minZ = Math.min(minZ, p.getZ());
               maxX = Math.max(maxX, p.getX() + 1);
               maxY = Math.max(maxY, p.getY() + 1);
               maxZ = Math.max(maxZ, p.getZ() + 1);
            }

            AABB box = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
            BlockPos center = BlockPos.containing(box.getCenter());
            boolean isSpooky = mc.getCurrentServer() != null
               && mc.getCurrentServer().ip != null
               && mc.getCurrentServer().ip.toLowerCase(Locale.ROOT).contains("spooky");

            if (hwMode) {
               HolyWorldTrapType matchedHw = matchHolyWorldTrap(blockSet);
               double sx = box.getXsize();
               double sy = box.getYsize();
               double sz = box.getZsize();
               boolean compactBurst = this.pendingBlocks.size() >= 10 && sx >= 3.0 && sx <= 9.0 && sz >= 3.0 && sz <= 9.0 && sy >= 2.0 && sy <= 9.0;
               boolean explosiveBurst = (sx >= 6.5 || sz >= 6.5) && sy >= 2.0 && sy <= 9.0 && this.pendingBlocks.size() >= 8;
               if (explosiveBurst) {
                  this.activeStructures.put(center, new ActiveStructure(center, "Взрывная трапка", LazyIcons.ICON_EXP_TRAP, 15000L, box, true));
               } else if (matchedHw != null && (this.pendingBlocks.size() >= 6 || compactBurst)) {
                  this.activeStructures.put(center, new ActiveStructure(center, matchedHw.displayName, LazyIcons.ICON_TRAP, 15000L, box, true));
               } else if (compactBurst) {
                  this.activeStructures.put(center, new ActiveStructure(center, "Трапка", LazyIcons.ICON_TRAP, 15000L, box, true));
               }
            } else {
               TrapType matchedTrap = null;
               for (TrapType trap : TrapType.values()) {
                  if (trap.blocks.equals(blockSet)) {
                     matchedTrap = trap;
                     break;
                  }
               }

               SlabType matchedSlab = null;
               if (matchedTrap == null) {
                  for (SlabType slab : SlabType.values()) {
                     if (slab.primaryBlocks.equals(blockSet)) {
                        matchedSlab = slab;
                        break;
                     }
                     if (!slab.optionalBlocks.isEmpty()) {
                        Set<Block> combined = new HashSet<>(slab.primaryBlocks);
                        combined.addAll(slab.optionalBlocks);
                        if (combined.equals(blockSet)) {
                           matchedSlab = slab;
                           break;
                        }
                     }
                  }
               }

               // Overlap fallback (>= 2 matched blocks & >= 60% ratio)
               if (matchedTrap == null && matchedSlab == null) {
                  double bestRatio = 0.0;
                  for (TrapType trap : TrapType.values()) {
                     int hits = countOverlap(blockSet, trap.blocks);
                     double ratio = (double)hits / Math.max(1, blockSet.size());
                     if (hits >= 2 && ratio >= 0.60 && ratio > bestRatio) {
                        bestRatio = ratio;
                        matchedTrap = trap;
                     }
                  }
                  if (matchedTrap == null) {
                     for (SlabType slab : SlabType.values()) {
                        Set<Block> all = new HashSet<>(slab.primaryBlocks);
                        all.addAll(slab.optionalBlocks);
                        int hits = countOverlap(blockSet, all);
                        double ratio = (double)hits / Math.max(1, blockSet.size());
                        if (hits >= 2 && ratio >= 0.60 && ratio > bestRatio) {
                           bestRatio = ratio;
                           matchedSlab = slab;
                        }
                     }
                  }
               }

               if (matchedTrap != null) {
                  this.activeStructures.put(center, new ActiveStructure(center, matchedTrap.displayName, LazyIcons.ICON_TRAP, matchedTrap.durationMs, box, false));
               } else if (matchedSlab != null) {
                  long durationMs = matchedSlab == SlabType.DRAGON && isSpooky
                     ? 20000L
                     : (box.getYsize() <= 2.0 ? 60000L : 20000L);
                  this.activeStructures.put(center, new ActiveStructure(center, matchedSlab.displayName, LazyIcons.ICON_SLAB, durationMs, box, false));
               }
            }
         }

         if (hwMode && this.pendingBlocks.size() < 6 && this.pendingAirBlocks.size() >= 12) {
            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            int maxZ = Integer.MIN_VALUE;
            for (BlockPos p : this.pendingAirBlocks) {
               minX = Math.min(minX, p.getX());
               minY = Math.min(minY, p.getY());
               minZ = Math.min(minZ, p.getZ());
               maxX = Math.max(maxX, p.getX() + 1);
               maxY = Math.max(maxY, p.getY() + 1);
               maxZ = Math.max(maxZ, p.getZ() + 1);
            }
            AABB airBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
            double ax = airBox.getXsize();
            double ay = airBox.getYsize();
            double az = airBox.getZsize();
            if (ax >= 3.0 && ax <= 9.0 && az >= 3.0 && az <= 9.0 && ay >= 2.0 && ay <= 9.0) {
               BlockPos center = BlockPos.containing(airBox.getCenter());
               this.activeStructures.put(center, new ActiveStructure(center, "Взрывная трапка", LazyIcons.ICON_EXP_TRAP, 15000L, airBox, true));
            }
         }

         this.pendingBlocks.clear();
         this.pendingAirBlocks.clear();
         this.pendingStartMs = 0L;
      }
   }

   private static int countOverlap(Set<Block> a, Set<Block> b) {
      int hits = 0;
      for (Block blk : a) {
         if (b.contains(blk)) {
            hits++;
         }
      }
      return hits;
   }

   private static HolyWorldTrapType matchHolyWorldTrap(Set<Block> blockSet) {
      HolyWorldTrapType best = null;
      int bestHits = 0;
      double bestRatio = 0.0;
      for (HolyWorldTrapType hw : HolyWorldTrapType.values()) {
         int hits = countOverlap(blockSet, hw.blocks);
         if (hits < 2) {
            continue;
         }
         double ratio = (double)hits / Math.max(1, blockSet.size());
         if (ratio >= 0.60 && (ratio > bestRatio || (ratio == bestRatio && hits > bestHits))) {
            bestRatio = ratio;
            bestHits = hits;
            best = hw;
         }
      }
      return best;
   }

   private void syncBossBars(long now) {
      if (mc.gui == null || mc.gui == null) {
         return;
      }

      Map<UUID, LerpingBossEvent> events = mc.gui.getBossOverlay().events;
      if (!this.showBossBar.isValue()) {
         this.clearManagedBossBars();
         return;
      }

      Set<UUID> keep = new HashSet<>();
      for (ActiveStructure structure : this.activeStructures.values()) {
         if (structure.box != null && isPlayerInside(structure.box)) {
            long remaining = Math.max(0L, structure.durationMs - (now - structure.startMs));
            String timer = formatTime(remaining);
            String dim = formatDimensions(structure.box);
            Component label = Component.literal(structure.name + " " + dim + " · ")
               .withStyle(ChatFormatting.WHITE)
               .append(Component.literal(timer).withStyle(ChatFormatting.LIGHT_PURPLE));
            float progress = Mth.clamp((float)remaining / (float)structure.durationMs, 0.0F, 1.0F);

            LerpingBossEvent bar = events.get(structure.bossBarId);
            if (bar == null) {
               bar = new LerpingBossEvent(
                  structure.bossBarId,
                  label,
                  progress,
                  BossEvent.BossBarColor.PURPLE,
                  BossEvent.BossBarOverlay.PROGRESS,
                  false,
                  false,
                  false
               );
               events.put(structure.bossBarId, bar);
            } else {
               bar.setName(label);
               bar.setProgress(progress);
            }
            keep.add(structure.bossBarId);
            this.managedBossBars.add(structure.bossBarId);
         }
      }

      this.managedBossBars.removeIf(uuid -> {
         if (keep.contains(uuid)) {
            return false;
         }
         events.remove(uuid);
         return true;
      });
   }

   private void clearManagedBossBars() {
      if (mc.gui != null && mc.gui != null && !this.managedBossBars.isEmpty()) {
         Map<UUID, LerpingBossEvent> events = mc.gui.getBossOverlay().events;
         for (UUID uuid : this.managedBossBars) {
            events.remove(uuid);
         }
      }
      this.managedBossBars.clear();
   }

   public void submitWorld(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camPos) {
      if (!this.isEnabled() || !this.showBox.isValue() || mc.player == null || mc.level == null || this.activeStructures.isEmpty()) {
         return;
      }

      Vec3 playerPos = mc.player.position();
      int baseColor = this.getEffectiveColor();
      List<BoxRenderEntry> toDraw = new ArrayList<>();

      for (ActiveStructure s : this.activeStructures.values()) {
         if (playerPos.distanceTo(s.centerVec) > MAX_RENDER_DISTANCE) {
            continue;
         }
         AABB targetBox;
         if (s.box != null) {
            targetBox = s.box;
         } else if (s.holyWorld) {
            targetBox = new AABB(
               s.centerPos.getX() - 15.0, s.centerPos.getY() - 15.0, s.centerPos.getZ() - 15.0,
               s.centerPos.getX() + 15.0, s.centerPos.getY() + 15.0, s.centerPos.getZ() + 15.0
            );
         } else {
            continue;
         }
         toDraw.add(new BoxRenderEntry(targetBox, s.holyWorld ? 0.14F : 0.16F, 0.60F));
      }

      if (toDraw.isEmpty()) {
         return;
      }

      float r = ColorUtil.redf(baseColor);
      float g = ColorUtil.greenf(baseColor);
      float b = ColorUtil.bluef(baseColor);

      poseStack.pushPose();
      poseStack.setIdentity();

      collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (BoxRenderEntry entry : toDraw) {
            float x0 = (float)(entry.box.minX - camPos.x);
            float y0 = (float)(entry.box.minY - camPos.y);
            float z0 = (float)(entry.box.minZ - camPos.z);
            float x1 = (float)(entry.box.maxX - camPos.x);
            float y1 = (float)(entry.box.maxY - camPos.y);
            float z1 = (float)(entry.box.maxZ - camPos.z);
            float[] xs = {x0, x1};
            float[] ys = {y0, y1};
            float[] zs = {z0, z1};
            for (int[] face : BOX_FACES) {
               for (int idx : face) {
                  vc.addVertex(mat, xs[idx >> 2], ys[(idx >> 1) & 1], zs[idx & 1]).setColor(r, g, b, entry.fillAlpha);
               }
            }
         }
      });

      collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
         Matrix4f mat = pose.pose();
         for (BoxRenderEntry entry : toDraw) {
            float x0 = (float)(entry.box.minX - camPos.x);
            float y0 = (float)(entry.box.minY - camPos.y);
            float z0 = (float)(entry.box.minZ - camPos.z);
            float x1 = (float)(entry.box.maxX - camPos.x);
            float y1 = (float)(entry.box.maxY - camPos.y);
            float z1 = (float)(entry.box.maxZ - camPos.z);
            float[] xs = {x0, x1};
            float[] ys = {y0, y1};
            float[] zs = {z0, z1};
            for (int[] edge : BOX_EDGES) {
               int a = edge[0];
               int c = edge[1];
               float ax = xs[a >> 2];
               float ay = ys[(a >> 1) & 1];
               float az = zs[a & 1];
               float bx = xs[c >> 2];
               float by = ys[(c >> 1) & 1];
               float bz = zs[c & 1];
               float nx = bx - ax;
               float ny = by - ay;
               float nz = bz - az;
               emitLineVertex(vc, pose, mat, ax, ay, az, r, g, b, entry.lineAlpha, nx, ny, nz);
               emitLineVertex(vc, pose, mat, bx, by, bz, r, g, b, entry.lineAlpha, nx, ny, nz);
            }
         }
      });

      poseStack.popPose();
   }

   private static void emitLineVertex(
      VertexConsumer vc,
      PoseStack.Pose pose,
      Matrix4f mat,
      float x,
      float y,
      float z,
      float r,
      float g,
      float b,
      float a,
      float nx,
      float ny,
      float nz
   ) {
      vc.addVertex(mat, x, y, z).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(1.5F);
   }

   @EventHandler
   public void onDraw(DrawEvent event) {
      if (!this.isEnabled() || !this.showTag.isValue() || mc.player == null || mc.level == null || this.activeStructures.isEmpty()) {
         return;
      }

      GuiGraphics context = event.getDrawContext();
      Matrix3x2fStack matrix = context.pose();
      FontRenderer font = Fonts.getSize(12);
      Vec3 playerPos = mc.player.position();
      long now = System.currentTimeMillis();
      int accent = this.getEffectiveColor();

      for (ActiveStructure s : this.activeStructures.values()) {
         if (playerPos.distanceTo(s.centerVec) > MAX_RENDER_DISTANCE) {
            continue;
         }

         boolean playerInside = s.box != null && isPlayerInside(s.box);
         if (playerInside && this.showBossBar.isValue()) {
            continue;
         }

         float alpha = this.computeTagAlpha(s, now);
         if (alpha < 0.02F) {
            continue;
         }

         Vec3 screen = ProjectionUtil.worldSpaceToScreenSpace(s.centerVec);
         if (screen.z <= 0.0 || screen.z >= 1.0) {
            continue;
         }

         long remaining = Math.max(0L, s.durationMs - (now - s.startMs));
         String timer = formatTime(remaining);
         String dim = s.box != null ? " " + formatDimensions(s.box) : (s.holyWorld ? " 30×30×30" : "");
         String tagName = s.name + dim;
         float nameW = font.getStringWidth(tagName);
         float timerW = font.getStringWidth(timer);
         float height = 16.0F;
         float width = 20.0F + nameW + 5.0F + timerW + 6.0F;
         float x = Math.round(((float)screen.x - width * 0.5F) * 2.0F) * 0.5F;
         float y = Math.round(((float)screen.y - height * 0.5F) * 2.0F) * 0.5F;

         HudStyleRenderer.drawPanel(matrix, x, y, width, height, 4.5F);
         matrix.pushMatrix();
         matrix.translate(x + 3.0F, y + 2.0F);
         matrix.scale(0.75F, 0.75F);
         context.renderItem(s.icon, 0, 0);
         matrix.popMatrix();

         int textCol = ColorUtil.multAlpha(0xFFFFFFFF, alpha);
         int timeCol = ColorUtil.multAlpha(accent, alpha);
         float textY = y + (height - font.getStringHeight(tagName)) * 0.5F;
         font.drawString(matrix, tagName, x + 18.0F, textY, textCol);
         font.drawString(matrix, timer, x + 22.0F + nameW, textY, timeCol);
      }
   }

   private float computeTagAlpha(ActiveStructure s, long now) {
      long elapsed = now - s.startMs;
      long remaining = s.durationMs - elapsed;
      float f = Math.min(Math.min(1.0F, (float)elapsed / 220.0F), Math.min(1.0F, (float)Math.max(0L, remaining) / 220.0F));
      return f * f * (3.0F - 2.0F * f);
   }

   private int getEffectiveColor() {
      return this.colorMode.isSelected("Custom") ? this.color.getColor() : ColorUtil.getClientColor();
   }

   private static boolean isPlayerInside(AABB box) {
      return mc.player.getX() >= box.minX
         && mc.player.getX() < box.maxX
         && mc.player.getZ() >= box.minZ
         && mc.player.getZ() < box.maxZ
         && mc.player.getY() >= box.minY - 1.0
         && mc.player.getY() < box.maxY + 1.0;
   }

   private static String formatTime(long remainingMs) {
      long sec = (remainingMs + 999L) / 1000L;
      return sec + "s";
   }

   private static String formatDimensions(AABB box) {
      if (box == null) {
         return "";
      }
      int dx = Math.max(1, (int)Math.round(box.getXsize()));
      int dy = Math.max(1, (int)Math.round(box.getYsize()));
      int dz = Math.max(1, (int)Math.round(box.getZsize()));
      return dx + "×" + dy + "×" + dz;
   }

   private record BoxRenderEntry(AABB box, float fillAlpha, float lineAlpha) {
   }

   private static final class ActiveStructure {
      final BlockPos centerPos;
      final Vec3 centerVec;
      final String name;
      final ItemStack icon;
      final long startMs;
      final long durationMs;
      final AABB box;
      final boolean holyWorld;
      final UUID bossBarId;

      ActiveStructure(BlockPos centerPos, String name, ItemStack icon, long durationMs, AABB box, boolean holyWorld) {
         this.centerPos = centerPos.immutable();
         this.centerVec = box == null ? Vec3.atCenterOf(centerPos) : box.getCenter();
         this.name = name;
         this.icon = icon;
         this.startMs = System.currentTimeMillis();
         this.durationMs = durationMs;
         this.box = box;
         this.holyWorld = holyWorld;
         this.bossBarId = UUID.randomUUID();
      }
   }

   private enum SlabType {
      DEFAULT("Обычный", Set.of(Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.DEAD_TUBE_CORAL_BLOCK), Set.of()),
      DRAGON(
         "Драконий",
         Set.of(
            Blocks.CHISELED_POLISHED_BLACKSTONE,
            Blocks.LODESTONE,
            Blocks.POLISHED_BASALT,
            Blocks.POLISHED_BLACKSTONE,
            Blocks.POLISHED_BLACKSTONE_BRICKS,
            Blocks.SMOOTH_STONE
         ),
         Set.of(Blocks.NETHERITE_BLOCK)
      ),
      PEARL("Жемчужный", Set.of(Blocks.DARK_PRISMARINE, Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS), Set.of()),
      MYSTIC("Мистический", Set.of(Blocks.END_STONE_BRICKS, Blocks.PURPLE_STAINED_GLASS, Blocks.PURPUR_BLOCK, Blocks.PURPUR_PILLAR), Set.of()),
      GHOST("Призрачный", Set.of(Blocks.CHISELED_QUARTZ_BLOCK, Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_QUARTZ, Blocks.WHITE_STAINED_GLASS), Set.of()),
      NIGHTMARISH("Кошмарный", Set.of(Blocks.BLACKSTONE, Blocks.BONE_BLOCK, Blocks.POLISHED_BASALT), Set.of()),
      SPOOKY(
         "Зловещий",
         Set.of(Blocks.INFESTED_CRACKED_STONE_BRICKS, Blocks.INFESTED_MOSSY_STONE_BRICKS, Blocks.INFESTED_STONE_BRICKS, Blocks.LODESTONE),
         Set.of(Blocks.INFESTED_CHISELED_STONE_BRICKS)
      ),
      LETHAL("Смертельный", Set.of(Blocks.CHISELED_NETHER_BRICKS, Blocks.MAGMA_BLOCK, Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS), Set.of()),
      CRUEL(
         "Жестокий",
         Set.of(Blocks.BLACKSTONE, Blocks.CRYING_OBSIDIAN, Blocks.GILDED_BLACKSTONE, Blocks.NETHERITE_BLOCK, Blocks.POLISHED_BLACKSTONE_BRICKS),
         Set.of()
      ),
      ICY("Ледяной", Set.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.SNOW_BLOCK), Set.of()),
      INSIDIOUS("Коварный", Set.of(Blocks.CHISELED_NETHER_BRICKS, Blocks.NETHER_BRICKS, Blocks.NETHER_WART_BLOCK, Blocks.RED_NETHER_BRICKS), Set.of()),
      CURSED(
         "Проклятый",
         Set.of(Blocks.BLACKSTONE, Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.CRYING_OBSIDIAN, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.RESPAWN_ANCHOR),
         Set.of()
      ),
      EXCRUCIATING("Мучительный", Set.of(Blocks.BLACKSTONE, Blocks.COAL_BLOCK, Blocks.NETHERITE_BLOCK, Blocks.POLISHED_BLACKSTONE_BRICKS), Set.of()),
      ROYAL(
         "Царский",
         Set.of(Blocks.DIORITE, Blocks.LIGHT_GRAY_STAINED_GLASS, Blocks.NETHERITE_BLOCK, Blocks.POLISHED_DIORITE),
         Set.of(Blocks.GILDED_BLACKSTONE)
      ),
      SINGULAR("Сингулярный", Set.of(Blocks.BLACK_CONCRETE, Blocks.COAL_BLOCK), Set.of()),
      UNVOIDABLE("Неизбежный", Set.of(Blocks.ANDESITE, Blocks.DEAD_TUBE_CORAL_BLOCK, Blocks.POLISHED_BASALT), Set.of());

      final String displayName;
      final Set<Block> primaryBlocks;
      final Set<Block> optionalBlocks;

      SlabType(String name, Set<Block> primaryBlocks, Set<Block> optionalBlocks) {
         this.displayName = name + " пласт";
         this.primaryBlocks = primaryBlocks;
         this.optionalBlocks = optionalBlocks;
      }
   }

   private enum TrapType {
      DEFAULT("Обычная", 15000L, Set.of(Blocks.ANDESITE, Blocks.ANDESITE_STAIRS, Blocks.COBBLESTONE, Blocks.DEAD_TUBE_CORAL_BLOCK)),
      DRAGON(
         "Драконья",
         30000L,
         Set.of(
            Blocks.CHISELED_POLISHED_BLACKSTONE,
            Blocks.LODESTONE,
            Blocks.NETHERITE_BLOCK,
            Blocks.POLISHED_BASALT,
            Blocks.POLISHED_BLACKSTONE,
            Blocks.POLISHED_BLACKSTONE_BRICK_SLAB,
            Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
            Blocks.POLISHED_BLACKSTONE_BRICKS,
            Blocks.RESPAWN_ANCHOR,
            Blocks.SMOOTH_STONE_SLAB
         )
      ),
      PEARL(
         "Жемчужная",
         15000L,
         Set.of(
            Blocks.DARK_PRISMARINE, Blocks.DARK_PRISMARINE_SLAB, Blocks.DARK_PRISMARINE_STAIRS, Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.SEA_LANTERN
         )
      ),
      MYSTIC(
         "Мистическая",
         15000L,
         Set.of(
            Blocks.END_STONE,
            Blocks.END_STONE_BRICK_WALL,
            Blocks.END_STONE_BRICKS,
            Blocks.PURPLE_STAINED_GLASS,
            Blocks.PURPUR_BLOCK,
            Blocks.PURPUR_PILLAR,
            Blocks.PURPUR_STAIRS
         )
      ),
      GHOST(
         "Призрачная",
         15000L,
         Set.of(
            Blocks.CHISELED_QUARTZ_BLOCK,
            Blocks.DIORITE,
            Blocks.QUARTZ_PILLAR,
            Blocks.QUARTZ_STAIRS,
            Blocks.SEA_LANTERN,
            Blocks.SMOOTH_QUARTZ_SLAB,
            Blocks.WHITE_STAINED_GLASS
         )
      ),
      NIGHTMARISH(
         "Кошмарная",
         15000L,
         Set.of(Blocks.BLACKSTONE, Blocks.BLACKSTONE_SLAB, Blocks.BONE_BLOCK, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.POLISHED_BASALT)
      ),
      SPOOKY(
         "Зловещая",
         15000L,
         Set.of(
            Blocks.INFESTED_CHISELED_STONE_BRICKS,
            Blocks.INFESTED_CRACKED_STONE_BRICKS,
            Blocks.INFESTED_MOSSY_STONE_BRICKS,
            Blocks.INFESTED_STONE_BRICKS,
            Blocks.LODESTONE,
            Blocks.STONE_BRICK_SLAB,
            Blocks.STONE_BRICK_STAIRS,
            Blocks.STONE_BRICK_WALL
         )
      ),
      LETHAL(
         "Смертельная",
         15000L,
         Set.of(
            Blocks.CHISELED_NETHER_BRICKS,
            Blocks.MAGMA_BLOCK,
            Blocks.NETHER_BRICKS,
            Blocks.RED_NETHER_BRICK_STAIRS,
            Blocks.RED_NETHER_BRICK_WALL,
            Blocks.RED_NETHER_BRICKS
         )
      ),
      CRUEL(
         "Жестокая",
         15000L,
         Set.of(
            Blocks.BLACKSTONE,
            Blocks.BLACKSTONE_SLAB,
            Blocks.CRYING_OBSIDIAN,
            Blocks.GILDED_BLACKSTONE,
            Blocks.NETHERITE_BLOCK,
            Blocks.POLISHED_BLACKSTONE_BRICK_SLAB,
            Blocks.POLISHED_BLACKSTONE_BRICKS
         )
      ),
      ICY("Ледяная", 15000L, Set.of(Blocks.ICE, Blocks.PACKED_ICE, Blocks.SNOW, Blocks.SNOW_BLOCK, Blocks.WHITE_CONCRETE)),
      INSIDIOUS(
         "Коварная",
         15000L,
         Set.of(
            Blocks.CHISELED_NETHER_BRICKS,
            Blocks.NETHER_BRICK_SLAB,
            Blocks.NETHER_BRICK_STAIRS,
            Blocks.NETHER_BRICKS,
            Blocks.NETHER_WART_BLOCK,
            Blocks.RED_NETHER_BRICK_STAIRS,
            Blocks.RED_NETHER_BRICKS
         )
      ),
      CURSED(
         "Проклятая",
         15000L,
         Set.of(
            Blocks.BLACKSTONE,
            Blocks.BLACKSTONE_SLAB,
            Blocks.BLACKSTONE_STAIRS,
            Blocks.CHISELED_POLISHED_BLACKSTONE,
            Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS,
            Blocks.CRYING_OBSIDIAN,
            Blocks.NETHERITE_BLOCK,
            Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
            Blocks.POLISHED_BLACKSTONE_BRICKS,
            Blocks.RESPAWN_ANCHOR
         )
      ),
      EXCRUCIATING(
         "Мучительная",
         15000L,
         Set.of(
            Blocks.BLACK_CONCRETE,
            Blocks.BLACKSTONE,
            Blocks.BLACKSTONE_STAIRS,
            Blocks.COAL_BLOCK,
            Blocks.NETHERITE_BLOCK,
            Blocks.POLISHED_BLACKSTONE_BRICK_SLAB,
            Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
            Blocks.POLISHED_BLACKSTONE_BRICKS,
            Blocks.POLISHED_BLACKSTONE_WALL
         )
      ),
      ROYAL(
         "Царская",
         15000L,
         Set.of(
            Blocks.DIORITE,
            Blocks.DIORITE_STAIRS,
            Blocks.DIORITE_WALL,
            Blocks.GILDED_BLACKSTONE,
            Blocks.LIGHT_GRAY_STAINED_GLASS,
            Blocks.NETHERITE_BLOCK,
            Blocks.POLISHED_DIORITE,
            Blocks.POLISHED_DIORITE_SLAB
         )
      ),
      SINGULAR("Сингулярная", 15000L, Set.of(Blocks.BLACK_CONCRETE, Blocks.BLACKSTONE_SLAB, Blocks.COAL_BLOCK)),
      UNVOIDABLE("Неизбежная", 15000L, Set.of(Blocks.ANDESITE, Blocks.ANDESITE_STAIRS, Blocks.DEAD_TUBE_CORAL_BLOCK, Blocks.POLISHED_BASALT));

      final String displayName;
      final long durationMs;
      final Set<Block> blocks;

      TrapType(String name, long durationMs, Set<Block> blocks) {
         this.displayName = name + " трапка";
         this.durationMs = durationMs;
         this.blocks = blocks;
      }
   }

   private enum HolyWorldTrapType {
      DEFAULT("Обычная", Set.of(Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.COBBLESTONE, Blocks.DEEPSLATE, Blocks.ANDESITE)),
      NETHER("Незер", Set.of(Blocks.NETHER_BRICKS, Blocks.NETHERRACK, Blocks.CHISELED_NETHER_BRICKS, Blocks.NETHER_BRICK_STAIRS, Blocks.NETHER_BRICK_SLAB)),
      RED_NETHER("Красный незер", Set.of(Blocks.RED_NETHER_BRICKS, Blocks.MAGMA_BLOCK, Blocks.NETHER_WART_BLOCK, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICK_SLAB)),
      BLACKSTONE("Чернит", Set.of(Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.GILDED_BLACKSTONE, Blocks.BASALT, Blocks.POLISHED_BASALT, Blocks.POLISHED_BLACKSTONE_BRICKS)),
      QUARTZ("Кварцевая", Set.of(Blocks.QUARTZ_BLOCK, Blocks.CHISELED_QUARTZ_BLOCK, Blocks.QUARTZ_PILLAR, Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_STAIRS, Blocks.QUARTZ_SLAB)),
      CRIMSON("Багровая", Set.of(Blocks.CRIMSON_PLANKS, Blocks.CRIMSON_STEM, Blocks.CRIMSON_HYPHAE, Blocks.CRIMSON_NYLIUM, Blocks.CRIMSON_STAIRS, Blocks.CRIMSON_SLAB)),
      WARPED("Искажённая", Set.of(Blocks.WARPED_PLANKS, Blocks.WARPED_STEM, Blocks.WARPED_HYPHAE, Blocks.WARPED_NYLIUM, Blocks.WARPED_STAIRS, Blocks.WARPED_SLAB)),
      PURPUR("Пурпурная", Set.of(Blocks.PURPUR_BLOCK, Blocks.PURPUR_PILLAR, Blocks.PURPUR_STAIRS, Blocks.PURPUR_SLAB, Blocks.END_STONE_BRICKS)),
      PRISMARINE("Призмариновая", Set.of(Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.SEA_LANTERN, Blocks.PRISMARINE_STAIRS, Blocks.PRISMARINE_SLAB)),
      RED_SANDSTONE("Песчаниковая", Set.of(Blocks.RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE, Blocks.CHISELED_RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.RED_SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_SLAB)),
      STONE_BRICK("Кирпичная", Set.of(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CHISELED_STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_WALL)),
      SPRUCE("Еловая", Set.of(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE)),
      END_STONE("Эндерняковая", Set.of(Blocks.END_STONE, Blocks.END_STONE_BRICKS, Blocks.END_STONE_BRICK_STAIRS, Blocks.END_STONE_BRICK_SLAB, Blocks.END_STONE_BRICK_WALL));

      final String displayName;
      final Set<Block> blocks;

      HolyWorldTrapType(String name, Set<Block> blocks) {
         this.displayName = name + " трапка";
         this.blocks = blocks;
      }
   }
}
