package dev.nevervisuals.api.feature.module;

import java.util.ArrayList;
import java.util.List;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.implement.features.modules.client.AccountManager;
import dev.nevervisuals.implement.features.modules.client.AuctionHelper;
import dev.nevervisuals.implement.features.modules.client.AutoReconnect;
import dev.nevervisuals.implement.features.modules.client.AutoRespawn;
import dev.nevervisuals.implement.features.modules.client.AutoSprint;
import dev.nevervisuals.implement.features.modules.client.BetterMinecraft;
import dev.nevervisuals.implement.features.modules.client.ChatHelper;
import dev.nevervisuals.implement.features.modules.client.CheatDetector;
import dev.nevervisuals.implement.features.modules.client.ClickFriend;
import dev.nevervisuals.implement.features.modules.client.CommandSystem;
import dev.nevervisuals.implement.features.modules.client.DeathCoords;
import dev.nevervisuals.implement.features.modules.client.DiscordRpc;
import dev.nevervisuals.implement.features.modules.client.FunTimeHelper;
import dev.nevervisuals.implement.features.modules.client.HolyWorldHelper;
import dev.nevervisuals.implement.features.modules.client.ItemScroller;
import dev.nevervisuals.implement.features.modules.client.KeyBind;
import dev.nevervisuals.implement.features.modules.client.Language;
import dev.nevervisuals.implement.features.modules.client.LockSlot;
import dev.nevervisuals.implement.features.modules.client.MacroManager;
import dev.nevervisuals.implement.features.modules.client.NameProtect;
import dev.nevervisuals.implement.features.modules.client.Optimizations;
import dev.nevervisuals.implement.features.modules.client.Party;
import dev.nevervisuals.implement.features.modules.client.PvpAlerts;
import dev.nevervisuals.implement.features.modules.client.RwHelper;
import dev.nevervisuals.implement.features.modules.client.ScoreboardHP;
import dev.nevervisuals.implement.features.modules.client.StreamerMode;
import dev.nevervisuals.implement.features.modules.client.Theme;
import dev.nevervisuals.implement.features.modules.client.ToggleSneak;
import dev.nevervisuals.implement.features.modules.cosmetics.Cape;
import dev.nevervisuals.implement.features.modules.cosmetics.FakePlayer;
import dev.nevervisuals.implement.features.modules.cosmetics.Halo;
import dev.nevervisuals.implement.features.modules.cosmetics.Hats;
import dev.nevervisuals.implement.features.modules.cosmetics.Pet;
import dev.nevervisuals.implement.features.modules.cosmetics.Wings;
import dev.nevervisuals.implement.features.modules.effects.Afterimage;
import dev.nevervisuals.implement.features.modules.effects.AmbientParticles;
import dev.nevervisuals.implement.features.modules.effects.Comets;
import dev.nevervisuals.implement.features.modules.effects.Cubes;
import dev.nevervisuals.implement.features.modules.effects.DamageIndicator;
import dev.nevervisuals.implement.features.modules.effects.ElytraTrails;
import dev.nevervisuals.implement.features.modules.effects.HitBubbles;
import dev.nevervisuals.implement.features.modules.effects.HitMarker;
import dev.nevervisuals.implement.features.modules.effects.HitParticles;
import dev.nevervisuals.implement.features.modules.effects.HitWaves;
import dev.nevervisuals.implement.features.modules.effects.JumpCircles;
import dev.nevervisuals.implement.features.modules.effects.KillEffect;
import dev.nevervisuals.implement.features.modules.effects.LineGlyphes;
import dev.nevervisuals.implement.features.modules.effects.ShootingStars;
import dev.nevervisuals.implement.features.modules.effects.Souls;
import dev.nevervisuals.implement.features.modules.effects.ThunderShatter;
import dev.nevervisuals.implement.features.modules.effects.TntTimer;
import dev.nevervisuals.implement.features.modules.effects.Trails;
import dev.nevervisuals.implement.features.modules.hud.Armor;
import dev.nevervisuals.implement.features.modules.hud.ClickGuiEditor;
import dev.nevervisuals.implement.features.modules.hud.CoolDowns;
import dev.nevervisuals.implement.features.modules.hud.HotBar;
import dev.nevervisuals.implement.features.modules.hud.Inventory;
import dev.nevervisuals.implement.features.modules.hud.Keystrokes;
import dev.nevervisuals.implement.features.modules.hud.NowPlaying;
import dev.nevervisuals.implement.features.modules.hud.PlayerInfo;
import dev.nevervisuals.implement.features.modules.hud.Potions;
import dev.nevervisuals.implement.features.modules.hud.ScoreBoard;
import dev.nevervisuals.implement.features.modules.hud.TabList;
import dev.nevervisuals.implement.features.modules.hud.TargetHud;
import dev.nevervisuals.implement.features.modules.hud.UseTracker;
import dev.nevervisuals.implement.features.modules.hud.Watermark;
import dev.nevervisuals.implement.features.modules.visuals.AspectRatio;
import dev.nevervisuals.implement.features.modules.visuals.BlockHighLight;
import dev.nevervisuals.implement.features.modules.visuals.CrossHair;
import dev.nevervisuals.implement.features.modules.visuals.CustomF5;
import dev.nevervisuals.implement.features.modules.visuals.FreeLook;
import dev.nevervisuals.implement.features.modules.visuals.FriendsTargetRender;
import dev.nevervisuals.implement.features.modules.visuals.HandTweaks;
import dev.nevervisuals.implement.features.modules.visuals.HitColor;
import dev.nevervisuals.implement.features.modules.visuals.HitRange;
import dev.nevervisuals.implement.features.modules.visuals.ItemPhysics;
import dev.nevervisuals.implement.features.modules.visuals.MotionBlur;
import dev.nevervisuals.implement.features.modules.visuals.NameTags;
import dev.nevervisuals.implement.features.modules.visuals.NoRender;
import dev.nevervisuals.implement.features.modules.visuals.SeeInvisibles;
import dev.nevervisuals.implement.features.modules.visuals.ShulkerViewer;
import dev.nevervisuals.implement.features.modules.visuals.TargetRender;
import dev.nevervisuals.implement.features.modules.visuals.Trajectories;
import dev.nevervisuals.implement.features.modules.visuals.WorldLyrics;
import dev.nevervisuals.implement.features.modules.visuals.Zoom;
import dev.nevervisuals.implement.features.modules.world.Atmosphere;
import dev.nevervisuals.implement.features.modules.world.Bright;
import dev.nevervisuals.implement.features.modules.world.DynamicSurroundings;
import dev.nevervisuals.implement.features.modules.world.Fog;
import dev.nevervisuals.implement.features.modules.world.Gps;
import dev.nevervisuals.implement.features.modules.world.Light;
import dev.nevervisuals.implement.features.modules.world.Rtx;
import dev.nevervisuals.implement.features.modules.world.Time;
import dev.nevervisuals.implement.features.modules.world.WorldTheme;

public class ModuleRepository {
   private final List<Module> modules = new ArrayList<>();

   public void setup() {
      this.register(
         // VISUALS
         new dev.nevervisuals.implement.features.modules.visuals.ArmorDurability(),
         new AspectRatio(),
         new BlockHighLight(),
         new CrossHair(),
         new CustomF5(),
         new dev.nevervisuals.implement.features.modules.visuals.CustomSwords(),
         new dev.nevervisuals.implement.features.modules.visuals.DynamicCamera(),
         new dev.nevervisuals.implement.features.modules.visuals.EnchantGlint(),
         new dev.nevervisuals.implement.features.modules.visuals.HandShaders(),
         new FreeLook(),
         new FriendsTargetRender(),
         new HandTweaks(),
         new HitColor(),
         new HitRange(),
         new ItemPhysics(),
         new MotionBlur(),
         new NameTags(),
         new NoRender(),
         new dev.nevervisuals.implement.features.modules.visuals.ScreenWeather(),
         new SeeInvisibles(),
         new ShulkerViewer(),
         new dev.nevervisuals.implement.features.modules.visuals.SmoothUI(),
         new dev.nevervisuals.implement.features.modules.visuals.SmoothChat(),
         new dev.nevervisuals.implement.features.modules.visuals.StyleHub(),
         new dev.nevervisuals.implement.features.modules.visuals.SwingEditor(),
         new TargetRender(),
         new Trajectories(),
         new WorldLyrics(),
         new Zoom(),

         // EFFECTS
         new Afterimage(),
         new AmbientParticles(),
         new Comets(),
         new Cubes(),
         new DamageIndicator(),
         new ElytraTrails(),
         new HitBubbles(),
         new HitMarker(),
         new HitParticles(),
         new HitWaves(),
         new JumpCircles(),
         new KillEffect(),
         new LineGlyphes(),
         new ShootingStars(),
         new Souls(),
         new ThunderShatter(),
         new TntTimer(),
         new Trails(),
         new dev.nevervisuals.implement.features.modules.effects.WorldSprays(),

         // WORLD
         new Atmosphere(),
         new Bright(),
         new DynamicSurroundings(),
         new Fog(),
         new Gps(),
         new Light(),
         new Rtx(),
         new dev.nevervisuals.implement.features.modules.world.Saturation(),
         new Time(),
         new WorldTheme(),

         // COSMETICS
         new dev.nevervisuals.implement.features.modules.cosmetics.BackItems(),
         new Cape(),
         new dev.nevervisuals.implement.features.modules.cosmetics.CustomTotem(),
         new dev.nevervisuals.implement.features.modules.cosmetics.EmoteEditor(),
         new dev.nevervisuals.implement.features.modules.cosmetics.Figura(),
         new FakePlayer(),
         new Halo(),
         new Hats(),
         new Pet(),
         new dev.nevervisuals.implement.features.modules.cosmetics.WeaponCharms(),
         new Wings(),

         // HUD
         new Armor(),
         new ClickGuiEditor(),
         new CoolDowns(),
         new dev.nevervisuals.implement.features.modules.hud.DynamicIsland(),
         new dev.nevervisuals.implement.features.modules.hud.HolyWorldEvents(),
         new HotBar(),
         new Inventory(),
         new dev.nevervisuals.implement.features.modules.hud.ItemCooldowns(),
         new Keystrokes(),
         new dev.nevervisuals.implement.features.modules.hud.Keybinds(),
         new dev.nevervisuals.implement.features.modules.hud.MaceIndicator(),
         new dev.nevervisuals.implement.features.modules.hud.NeverMinimap(),
         new NowPlaying(),
         new PlayerInfo(),
         new Potions(),
         new ScoreBoard(),
         new dev.nevervisuals.implement.features.modules.hud.SessionAchievements(),
         new dev.nevervisuals.implement.features.modules.hud.SmoothHotbar(),
         new TabList(),
         new TargetHud(),
         new dev.nevervisuals.implement.features.modules.hud.TopCompass(),
         new UseTracker(),
         new Watermark(),

         // CLIENT
         new AccountManager(),
         new AuctionHelper(),
         new dev.nevervisuals.implement.features.modules.client.AuctionPrices(),
         new dev.nevervisuals.implement.features.modules.client.AutoEvents(),
         new AutoReconnect(),
         new AutoRespawn(),
         new dev.nevervisuals.implement.features.modules.client.AutoSettings(),
         new AutoSprint(),
         new BetterMinecraft(),
         new ChatHelper(),
         new CheatDetector(),
         new ClickFriend(),
         new CommandSystem(),
         new DeathCoords(),
         new DiscordRpc(),
         new FunTimeHelper(),
         new HolyWorldHelper(),
         new ItemScroller(),
         new KeyBind(),
         new Language(),
         new LockSlot(),
         new MacroManager(),
         new NameProtect(),
         new dev.nevervisuals.implement.features.modules.client.NeverConnectingScreen(),
         new Optimizations(),
         new Party(),
         new PvpAlerts(),
         new RwHelper(),
         new ScoreboardHP(),
         new dev.nevervisuals.implement.features.modules.client.Scripts(),
         new StreamerMode(),
         new Theme(),
         new ToggleSneak()
      );
      dev.nevervisuals.implement.features.modules.client.scripts.ScriptBridgeModule.registerPresets(this.modules);
   }

   public void register(Module... module) {
      for (Module m : module) {
         if (!m.isSetupCalled()) {
            LoggerUtil.warn(
               "[NeverVisuals] Module '"
                  + m.getIdentifier()
                  + "' was registered without calling setup(). Settings will not be saved or shown in the menu. Call setup(setting1, setting2, ...) at the end of the constructor."
            );
         }
      }

      this.modules.addAll(List.of(module));
   }

   public List<Module> modules() {
      return this.modules;
   }
}
