package dev.nevervisuals.implement.features.modules.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.ChannelAccess.ChannelHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import dev.nevervisuals.api.event.EventHandler;
import dev.nevervisuals.api.event.events.player.TickEvent;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.event.events.world.PlayerJoinWorldEvent;
import dev.nevervisuals.api.feature.module.Module;
import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.setting.implement.BooleanSetting;
import dev.nevervisuals.api.feature.module.setting.implement.ValueSetting;
import dev.nevervisuals.base.util.other.Instance;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.base.util.sound.AcousticMaterials;
import dev.nevervisuals.base.util.sound.SoundEffectsProcessor;
import dev.nevervisuals.mixins.accessor.ChannelAccessor;

public class DynamicSurroundings extends Module {
   private static final Identifier BLOOM = Identifier.fromNamespaceAndPath("nevervisuals", "textures/fx/bloom.png");
   private static final int MAX_FIREFLIES = 25;

   private final BooleanSetting reverb = new BooleanSetting("setting.dynamicsurroundings.reverb.name", "setting.dynamicsurroundings.reverb.desc")
      .setValue(true);
   private final ValueSetting reverbStrength = new ValueSetting("setting.dynamicsurroundings.reverbstrength.name", "setting.dynamicsurroundings.reverbstrength.desc")
      .setValue(1.0F)
      .range(0.1F, 2.0F)
      .visible(this.reverb::isValue);
   private final BooleanSetting occlusion = new BooleanSetting("setting.dynamicsurroundings.occlusion.name", "setting.dynamicsurroundings.occlusion.desc")
      .setValue(true);
   private final BooleanSetting underwaterMuffle = new BooleanSetting("setting.dynamicsurroundings.liquid.name", "setting.dynamicsurroundings.liquid.desc")
      .setValue(true);
   private final BooleanSetting fireflies = new BooleanSetting("setting.dynamicsurroundings.fireflies.name", "setting.dynamicsurroundings.fireflies.desc")
      .setValue(true);
   private final BooleanSetting rainSplashes = new BooleanSetting("setting.dynamicsurroundings.splashes.name", "setting.dynamicsurroundings.splashes.desc")
      .setValue(true);

   private final Set<Identifier> ignoredEvents = parseIds(AcousticMaterials.IGNORED_EVENTS);
   private final Set<Identifier> heavyObstruction = parseIds(AcousticMaterials.HIGH_OBSTRUCTION);
   private final Map<SoundInstance, Float> obstructions = new HashMap<>();
   private final List<DynamicSurroundings.Firefly> flies = new ArrayList<>();
   private final Random random = new Random();

   private volatile SoundEffectsProcessor.ReverbValues reverbValues = SoundEffectsProcessor.ReverbValues.off();
   private ChannelAccess channels;
   private Object lastWorld;
   private float liquidGain = 1.0F;
   private float liquidGainHF = 1.0F;
   private float prevDecay;
   private float prevRoom;
   private float prevSky;
   private int scanTicks;
   private int soundTicks;
   private int visualTicks;

   public static DynamicSurroundings getInstance() {
      return Instance.get(DynamicSurroundings.class);
   }

   public DynamicSurroundings() {
      super("module.dynamicsurroundings.name", ModuleCategory.WORLD);
      this.setup(this.reverb, this.reverbStrength, this.occlusion, this.underwaterMuffle, this.fireflies, this.rainSplashes);
   }

   @Override
   public void activate() {
      super.activate();
      this.resetWorld();
   }

   @Override
   public void deactivate() {
      super.deactivate();
      this.resetWorld();
      this.detachAudio();
   }

   @EventHandler
   public void onWorldJoin(PlayerJoinWorldEvent event) {
      this.resetWorld();
      if (this.isEnabled()) {
         this.detachAudio();
      }
   }

   @EventHandler
   public void onTick(TickEvent event) {
      if (!this.isEnabled() || mc.level == null || mc.player == null || !mc.isRunning()) {
         this.resetWorld();
         return;
      }

      if (this.lastWorld != mc.level) {
         this.resetWorld();
         this.lastWorld = mc.level;
      }

      if (!this.underwaterMuffle.isValue()) {
         this.liquidGain = 1.0F;
         this.liquidGainHF = 1.0F;
      } else {
         BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
         FluidState fluid = mc.level.getFluidState(eye);
         float targetGain = fluid.is(FluidTags.WATER) ? 0.80F : (fluid.is(FluidTags.LAVA) ? 0.50F : 1.0F);
         float targetGainHF = fluid.is(FluidTags.WATER) ? 0.30F : (fluid.is(FluidTags.LAVA) ? 0.10F : 1.0F);
         this.liquidGain = clamp((this.liquidGain + targetGain) * 0.5F, 0.0F, 1.0F);
         this.liquidGainHF = clamp((this.liquidGainHF + targetGainHF) * 0.5F, 0.0F, 1.0F);
      }

      if (!this.reverb.isValue()) {
         this.reverbValues = SoundEffectsProcessor.ReverbValues.off();
         this.scanTicks = 0;
      } else if (++this.scanTicks >= 20) {
         this.scanTicks = 0;
         this.scanReverb();
      }

      if (!this.occlusion.isValue()) {
         this.obstructions.clear();
      }

      this.tickVisuals();
   }

   @EventHandler
   public void onWorldRender(WorldRenderEvent event) {
      if (!this.isEnabled() || !this.fireflies.isValue() || this.flies.isEmpty()) {
         return;
      }

      long nowNanos = System.nanoTime();
      for (DynamicSurroundings.Firefly fly : this.flies) {
         double frac = (double)(nowNanos - fly.birth) / fly.lifetime;
         if (frac < 0.0 || frac >= 1.0) {
            continue;
         }
         double t = (nowNanos - fly.birth) / 1.0E9;
         double pulse = 0.6 + 0.4 * Math.sin(t * 7.2 + fly.phase);
         double fade = Math.min(1.0, Math.min(frac * 6.0, (1.0 - frac) * 5.0));
         float alpha = (float)Math.max(0.0, Math.min(0.75, fade * pulse * 0.65));
         Vec3 pos = fly.start.add(
            Math.sin(t * 0.84 + fly.phase) * 0.22,
            Math.sin(t * 0.63 + fly.phase * 2.0) * 0.18,
            Math.cos(t * 0.77 + fly.phase) * 0.22
         );
         Render3DUtil.drawBillboardAdditive(BLOOM, pos, 0.22F, (Math.round(alpha * 255.0F) << 24) | 0xFFE57E, true);
         Render3DUtil.drawBillboardAdditive(BLOOM, pos, 0.08F, (Math.min(255, Math.round(alpha * 255.0F) + 45) << 24) | 0xFFF9DA, true);
      }
   }

   public void onSoundStarted(SoundInstance soundInstance, ChannelHandle channelHandle) {
      if (!this.isEnabled() || soundInstance == null || channelHandle == null) {
         return;
      }
      this.apply(soundInstance, channelHandle);
   }

   public void onSoundTick(Map<SoundInstance, ChannelHandle> lookup, ChannelAccess channelAccess) {
      this.channels = channelAccess;
      if (!this.isEnabled() || mc.level == null || mc.player == null) {
         return;
      }

      this.obstructions.keySet().retainAll(lookup.keySet());
      for (Entry<SoundInstance, ChannelHandle> entry : lookup.entrySet()) {
         ChannelHandle handle = entry.getValue();
         if (handle == null || handle.isStopped()) {
            continue;
         }
         SoundInstance sound = entry.getKey();
         if (!this.ignoredEvents.contains(sound.getIdentifier())
            && this.occlusion.isValue()
            && sound.getAttenuation() == Attenuation.LINEAR
            && !sound.isRelative()) {
            float prev = this.obstructions.getOrDefault(sound, 0.0F);
            float measured = this.scanObstruction(sound);
            this.obstructions.put(sound, (prev * 3.0F + measured) * 0.25F);
         }
         this.apply(sound, handle);
      }

      if (++this.soundTicks % 20 == 0 && channelAccess != null) {
         channelAccess.executeOnChannels(stream -> {
            Set<Integer> active = new HashSet<>();
            stream.forEach(ch -> active.add(((ChannelAccessor)ch).never$getSource()));
            SoundEffectsProcessor.prune(active);
         });
      }
   }

   private void apply(SoundInstance sound, ChannelHandle handle) {
      boolean bypass = !this.isEnabled()
         || mc.level == null
         || mc.player == null
         || sound.isRelative()
         || sound.getSource() == SoundSource.MASTER
         || sound.getSource() == SoundSource.UI
         || this.ignoredEvents.contains(sound.getIdentifier());
      float gain = !bypass && this.underwaterMuffle.isValue() ? this.liquidGain : 1.0F;
      float gainHF = !bypass && this.underwaterMuffle.isValue() ? this.liquidGainHF : 1.0F;
      float occ = !bypass && this.occlusion.isValue() ? this.obstructions.getOrDefault(sound, 0.0F) : 0.0F;
      gain *= 1.0F - occ;
      gainHF *= 1.0F - (float)Math.sqrt(occ);

      boolean useReverb = !bypass
         && this.reverb.isValue()
         && this.reverbStrength.getValue() > 0.0F
         && this.reverbValues.enabled()
         && (this.reverbValues.reflectionsDelay() > 0.0F || this.reverbValues.lateDelay() > 0.0F);

      SoundEffectsProcessor.ReverbValues rv = this.reverbValues;
      SoundEffectsProcessor.SourceValues sv = new SoundEffectsProcessor.SourceValues(clamp(gain, 0.0F, 1.0F), clamp(gainHF, 0.0F, 1.0F), useReverb, bypass);
      handle.execute(channel -> {
         int source = ((ChannelAccessor)channel).never$getSource();
         SoundEffectsProcessor.apply(source, sv, rv);
      });
   }

   private void scanReverb() {
      int maxScan = 512;
      BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
      int skyHits = 0;
      if (hasSky(eye)) {
         skyHits++;
      }
      for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
         BlockPos check = eye.relative(dir, this.random.nextInt(5) + 5);
         if (hasSky(check)) skyHits++;
         if (hasSky(check.above(5))) skyHits++;
      }
      if (skyHits >= 5) {
         this.prevDecay = this.prevRoom = this.prevSky = 0.0F;
         this.reverbValues = SoundEffectsProcessor.ReverbValues.off();
         return;
      }

      Set<BlockPos> visited = new HashSet<>();
      Set<BlockPos> frontierSet = new HashSet<>();
      List<BlockPos> frontier = new ArrayList<>();
      frontier.add(eye);
      frontierSet.add(eye);
      double lowCount = 0.0;
      double highCount = 0.0;
      double midCount = 0.0;

      for (int i = 0; i < maxScan && !frontier.isEmpty(); i++) {
         BlockPos pos = frontier.remove(this.random.nextInt(frontier.size()));
         frontierSet.remove(pos);
         visited.add(pos);

         for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (!mc.level.hasChunkAt(next)) {
               continue;
            }
            BlockState bs = mc.level.getBlockState(next);
            if (!bs.isSolidRender()) {
               if (!visited.contains(next) && frontierSet.add(next)) {
                  frontier.add(next);
               }
               if (bs.isAir() || !bs.getFluidState().isEmpty()) {
                  continue;
               }
            }

            if (bs.getBlock() instanceof FlowerPotBlock || AcousticMaterials.LOW_REVERB.contains(bs.getSoundType())) {
               lowCount++;
            } else if (AcousticMaterials.HIGH_REVERB.contains(bs.getSoundType())) {
               highCount++;
            } else {
               midCount++;
            }
         }
      }

      float factor = mc.level.dimension().identifier().getPath().contains("nether") ? 0.65F : 0.0F;
      double totalMat = lowCount + highCount + midCount;
      if (totalMat > 0.0) {
         factor += (float)((highCount - lowCount) / totalMat);
      }
      factor = clamp(factor, 0.0F, 1.0F);
      float room = (float)visited.size() / maxScan;
      float skyFactor = 1.0F - skyHits / 9.0F;
      skyFactor *= skyFactor;

      factor = this.prevDecay = (factor + this.prevDecay) * 0.5F;
      room = this.prevRoom = (room + this.prevRoom) * 0.5F;
      skyFactor = this.prevSky = (skyFactor + this.prevSky) * 0.5F;

      float strength = this.reverbStrength.getValue();
      float decay = clamp(strength * 6.0F * factor * room * skyFactor, 0.1F, 20.0F);
      float reflGain = clamp(strength * (0.05F + 0.05F * room), 0.0F, 3.16F);
      float reflDelay = clamp(0.025F * room, 0.0F, 0.3F);
      float lateGain = clamp(strength * (1.26F + 0.1F * room), 0.0F, 10.0F);
      float lateDelay = clamp(0.01F * room, 0.0F, 0.1F);

      this.reverbValues = new SoundEffectsProcessor.ReverbValues(true, 0.2F, 0.6F, 0.15F, 0.8F, decay, 0.7F, reflGain, reflDelay, lateGain, lateDelay, 0.99F);
   }

   private float scanObstruction(SoundInstance sound) {
      Vec3 origin = new Vec3(sound.getX(), sound.getY(), sound.getZ());
      Vec3 eye = mc.player.getEyePosition();
      if (!Double.isFinite(origin.x) || !Double.isFinite(origin.y) || !Double.isFinite(origin.z)) {
         return 0.0F;
      }
      Vec3 delta = eye.subtract(origin);
      double len = delta.length();
      if (len < 0.001 || len > 160.0) {
         return 0.0F;
      }

      BlockPos start = BlockPos.containing(origin);
      BlockPos end = BlockPos.containing(eye);
      int x = start.getX(), y = start.getY(), z = start.getZ();
      int sx = (int)Math.signum(delta.x), sy = (int)Math.signum(delta.y), sz = (int)Math.signum(delta.z);
      double txDelta = sx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / delta.x);
      double tyDelta = sy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / delta.y);
      double tzDelta = sz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / delta.z);
      double txNext = sx == 0 ? Double.POSITIVE_INFINITY : ((sx > 0 ? x + 1 : x) - origin.x) / delta.x;
      double tyNext = sy == 0 ? Double.POSITIVE_INFINITY : ((sy > 0 ? y + 1 : y) - origin.y) / delta.y;
      double tzNext = sz == 0 ? Double.POSITIVE_INFINITY : ((sz > 0 ? z + 1 : z) - origin.z) / delta.z;

      double occ = 0.0;
      for (int step = 0; step < 96 && (x != end.getX() || y != end.getY() || z != end.getZ()); step++) {
         double tCur;
         if (txNext <= tyNext && txNext <= tzNext) {
            tCur = txNext; x += sx; txNext += txDelta;
         } else if (tyNext <= tzNext) {
            tCur = tyNext; y += sy; tyNext += tyDelta;
         } else {
            tCur = tzNext; z += sz; tzNext += tzDelta;
         }
         if (tCur >= 1.0) {
            break;
         }
         double tNext = Math.min(1.0, Math.min(txNext, Math.min(tyNext, tzNext)));
         BlockPos bp = new BlockPos(x, y, z);
         if (!mc.level.hasChunkAt(bp)) {
            break;
         }
         BlockState bs = mc.level.getBlockState(bp);
         if (bs.isCollisionShapeFullBlock(mc.level, bp)) {
            Identifier key = BuiltInRegistries.BLOCK.getKey(bs.getBlock());
            double mul = this.heavyObstruction.contains(key) ? 2.0 : 1.0;
            occ += 0.10 * mul * Math.max(0.0, tNext - tCur) * len;
            if (occ >= 0.96) {
               return 0.96F;
            }
         }
      }
      return (float)occ;
   }

   private void tickVisuals() {
      this.visualTicks++;
      long nowNanos = System.nanoTime();
      this.flies.removeIf(f -> (nowNanos - f.birth) >= f.lifetime);
      if (!this.fireflies.isValue()) {
         this.flies.clear();
      }

      if (!mc.level.dimension().identifier().getPath().equals("overworld")) {
         return;
      }

      BlockPos playerPos = mc.player.blockPosition();
      long dayTime = mc.level.getDayTime() % 24000L;
      boolean night = dayTime > 13000L && dayTime < 23000L;
      String biome = mc.level.getBiome(playerPos).unwrapKey().map(k -> k.identifier().getPath()).orElse("");
      boolean greenBiome = biome.contains("forest") || biome.contains("swamp") || biome.contains("jungle")
         || biome.contains("plains") || biome.contains("meadow") || biome.contains("grove");

      if (this.fireflies.isValue() && night && greenBiome && !mc.level.isRaining() && this.visualTicks % 5 == 0 && this.flies.size() < MAX_FIREFLIES) {
         double x = mc.player.getX() + (this.random.nextDouble() - 0.5) * 13.0;
         double z = mc.player.getZ() + (this.random.nextDouble() - 0.5) * 13.0;
         int h = mc.level.getHeight(Types.MOTION_BLOCKING, (int)Math.floor(x), (int)Math.floor(z));
         if (Math.abs(h - mc.player.getY()) < 5.0) {
            this.flies.add(
               new DynamicSurroundings.Firefly(
                  new Vec3(x, h + 0.4 + this.random.nextDouble() * 2.0, z),
                  nowNanos,
                  (long)((5.0 + this.random.nextDouble() * 4.0) * 1.0E9),
                  this.random.nextFloat() * 6.28318F
               )
            );
         }
      }

      if (this.rainSplashes.isValue() && mc.level.isRaining() && this.visualTicks % 3 == 0) {
         double x = mc.player.getX() + (this.random.nextDouble() - 0.5) * 14.0;
         double z = mc.player.getZ() + (this.random.nextDouble() - 0.5) * 14.0;
         int h = mc.level.getHeight(Types.MOTION_BLOCKING, (int)Math.floor(x), (int)Math.floor(z));
         BlockPos bp = new BlockPos((int)Math.floor(x), h, (int)Math.floor(z));
         if (mc.level.hasChunkAt(bp) && !mc.level.dimensionType().hasCeiling()) {
            mc.level.addParticle(ParticleTypes.SPLASH, x, bp.getY() + 0.02, z, 0.0, 0.015, 0.0);
         }
      }
   }

   private boolean hasSky(BlockPos pos) {
      return !mc.level.dimensionType().hasCeiling()
         && mc.level.hasChunkAt(pos)
         && mc.level.getHeight(Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY();
   }

   private void detachAudio() {
      ChannelAccess ca = this.channels;
      if (ca != null) {
         ca.executeOnChannels(stream -> {
            stream.forEach(ch -> SoundEffectsProcessor.detach(((ChannelAccessor)ch).never$getSource()));
            SoundEffectsProcessor.release();
         });
      }
   }

   private void resetWorld() {
      this.flies.clear();
      this.obstructions.clear();
      this.liquidGain = 1.0F;
      this.liquidGainHF = 1.0F;
      this.prevDecay = 0.0F;
      this.prevRoom = 0.0F;
      this.prevSky = 0.0F;
      this.scanTicks = 0;
      this.soundTicks = 0;
      this.visualTicks = 0;
      this.lastWorld = null;
      this.reverbValues = SoundEffectsProcessor.ReverbValues.off();
   }

   private static Set<Identifier> parseIds(String csv) {
      Set<Identifier> out = new HashSet<>();
      for (String s : csv.split("[,\\r\\n]+")) {
         Identifier id = Identifier.tryParse(s.trim());
         if (id != null) {
            out.add(id);
         }
      }
      return Set.copyOf(out);
   }

   private static float clamp(float val, float min, float max) {
      return Math.max(min, Math.min(max, val));
   }

   private record Firefly(Vec3 start, long birth, long lifetime, float phase) {
   }
}
