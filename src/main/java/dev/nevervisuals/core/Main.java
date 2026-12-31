package dev.nevervisuals.core;

import com.mojang.blaze3d.vertex.PoseStack;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import lombok.Generated;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.joml.Matrix4f;
import dev.nevervisuals.api.NeverAPI;
import dev.nevervisuals.api.addon.NeverAddon;
import dev.nevervisuals.api.event.EventManager;
import dev.nevervisuals.api.event.events.render.WorldRenderEvent;
import dev.nevervisuals.api.feature.draggable.AbstractDraggable;
import dev.nevervisuals.api.feature.draggable.DraggableRepository;
import dev.nevervisuals.api.feature.module.ModuleProvider;
import dev.nevervisuals.api.feature.module.ModuleRepository;
import dev.nevervisuals.api.feature.module.ModuleSwitcher;
import dev.nevervisuals.api.file.DirectoryCreator;
import dev.nevervisuals.api.file.FileController;
import dev.nevervisuals.api.file.FileRepository;
import dev.nevervisuals.api.file.exception.FileProcessingException;
import dev.nevervisuals.api.repository.box.BoxRepository;
import dev.nevervisuals.api.repository.config.ConfigManager;
import dev.nevervisuals.api.repository.config.ConfigUtils;
import dev.nevervisuals.api.system.activity.ActivityManager;
import dev.nevervisuals.api.system.discord.DiscordManager;
import dev.nevervisuals.api.system.localization.LocalizationManager;
import dev.nevervisuals.api.system.sound.SoundManager;
import dev.nevervisuals.base.util.compat.ModCompatibility;
import dev.nevervisuals.base.util.logger.LoggerUtil;
import dev.nevervisuals.base.util.other.RoleCache;
import dev.nevervisuals.base.util.render.Render3DUtil;
import dev.nevervisuals.base.util.render.ScissorManager;
import dev.nevervisuals.base.util.render.compat.LegacyRenderLayers;
import dev.nevervisuals.base.util.render.compat.LegacyShaderProgram;
import dev.nevervisuals.base.util.render.compat.RawGlState;
import dev.nevervisuals.core.client.ClientInfo;
import dev.nevervisuals.core.client.ClientInfoProvider;
import dev.nevervisuals.core.listener.ListenerRepository;
import dev.nevervisuals.implement.menu.MenuScreen;

public class Main implements ModInitializer, NeverAPI {
   public static final boolean DEBUG = false;
   public static Minecraft mc;
   static Main instance;
   private EventManager eventManager = new EventManager();
   private ModuleRepository moduleRepository;
   private List<NeverAddon> loadedAddons = new ArrayList<>();
   private ModuleSwitcher moduleSwitcher;
   private ModuleProvider moduleProvider;
   private DraggableRepository draggableRepository;
   private BoxRepository boxRepository;
   private DiscordManager discordManager;
   private ActivityManager activityManager;
   private FileRepository fileRepository;
   private FileController fileController;
   private ScissorManager scissorManager = new ScissorManager();
   private ClientInfoProvider clientInfoProvider;
   private ListenerRepository listenerRepository;
   private ConfigManager configManager;
   private boolean initialized;
   private int live_time = 3600;

   public void onInitialize() {
      instance = this;
      mc = Minecraft.getInstance();
      EventManager.setInstance(this.eventManager);
      ModCompatibility.printCompatibilityInfo();
      this.initLocalization();
      this.initClientInfoProvider();
      this.initModules();
      this.initDraggable();
      this.initBox();
      this.initConfigManager();
      this.initFileManager();
      dev.nevervisuals.implement.features.modules.client.scripts.ScriptManager.getInstance().init();
      this.initListeners();
      this.initDiscordRPC();
      this.initActivityManager();
      SoundManager.init();
      MenuScreen menuScreen = new MenuScreen();
      menuScreen.initialize();
      this.initialized = true;
      this.loadAddons();
      Runtime.getRuntime().addShutdownHook(new Thread(() -> {
         if (this.configManager != null) {
            LoggerUtil.info("Shutting down ConfigManager...");
            this.configManager.shutdown();
         }

         if (this.activityManager != null) {
            LoggerUtil.info("Saving activity data...");
            this.activityManager.saveToFile();
         }

         LoggerUtil.info("Shutting down RoleCache...");
         RoleCache.shutdown();
         if (this.discordManager != null) {
            this.discordManager.stopRPC();
         }
         dev.nevervisuals.implement.features.modules.client.scripts.mcp.ScriptMcpServer.getInstance().stop();
         dev.nevervisuals.implement.features.modules.client.scripts.ai.AiAuthManager.getInstance().stopOAuthServer();
         this.disableAddons();
      }, "NeverVisuals-Shutdown"));
   }

   private void initLocalization() {
      LocalizationManager.getInstance();
   }

   private void initDraggable() {
      this.draggableRepository = new DraggableRepository();
      this.draggableRepository.setup();
      DraggableRepository.setInstance(this.draggableRepository);
      AbstractDraggable.setSaveCallback(() -> {
         if (this.configManager != null) {
            this.configManager.scheduleSave();
         }
      });
   }

   private void initBox() {
      this.boxRepository = new BoxRepository(this.eventManager);
   }

   private void initModules() {
      this.moduleRepository = new ModuleRepository();
      this.moduleRepository.setup();
      this.moduleProvider = new ModuleProvider(this.moduleRepository.modules());
      this.moduleSwitcher = new ModuleSwitcher(this.moduleRepository.modules(), this.eventManager);
      ModuleProvider.setInstance(this.moduleProvider);
   }

   private void initDiscordRPC() {
      this.discordManager = new DiscordManager();
      this.discordManager.init();
   }

   private void initClientInfoProvider() {
      File clientDirectory = new File(Minecraft.getInstance().gameDirectory, "NeverVisuals");
      File filesDirectory = new File(clientDirectory, "files");
      File moduleFilesDirectory = new File(filesDirectory, "config");
      this.clientInfoProvider = new ClientInfo(clientDirectory, filesDirectory, moduleFilesDirectory);
   }

   private void initConfigManager() {
      this.configManager = new ConfigManager(this.moduleRepository);
      this.configManager.setDraggableRepository(this.draggableRepository);
      ConfigUtils.initializeConfigManager(this.configManager);
   }

   private void initFileManager() {
      DirectoryCreator directoryCreator = new DirectoryCreator();
      directoryCreator.createDirectories(this.clientInfoProvider.clientDir(), this.clientInfoProvider.filesDir());
      this.fileRepository = new FileRepository();
      this.fileRepository.setup(this);
      this.fileController = new FileController(this.fileRepository.getClientFiles(), this.clientInfoProvider.filesDir(), this.clientInfoProvider.configsDir());

      try {
         this.fileController.loadFiles();
         this.fileController.startAutoSave();
      } catch (FileProcessingException e) {
         LoggerUtil.error("Error occurred while loading files: " + e.getMessage() + " " + e.getCause());
      }
   }

   private void initListeners() {
      this.listenerRepository = new ListenerRepository();
      this.listenerRepository.setup();
   }

   private void initActivityManager() {
      this.activityManager = new ActivityManager();
      this.activityManager.loadFromFile();
      this.activityManager.startSession();
   }

   public static void dispatchWorldRender(CameraRenderState camera, Matrix4f positionMatrix, Matrix4f projectionMatrix, DeltaTracker tickCounter) {
      if (camera != null && positionMatrix != null && projectionMatrix != null && tickCounter != null) {
         PoseStack legacyWorldStack = new PoseStack();
         legacyWorldStack.mulPose(positionMatrix);
         Render3DUtil.setLastProjMat(new Matrix4f(projectionMatrix));
         Render3DUtil.setLastWorldSpaceMatrix(legacyWorldStack.last());
         LegacyRenderLayers.setWorldPass(true);

         try (RawGlState ignored = RawGlState.capture()) {
            EventManager.callEvent(WorldRenderEvent.INSTANCE.set(legacyWorldStack, tickCounter.getGameTimeDeltaPartialTick(false)));
            Render3DUtil.onWorldRender();
         } finally {
            LegacyShaderProgram.restoreEngineProgram();
            LegacyRenderLayers.setWorldPass(false);
         }
      }
   }

   private void loadAddons() {
      FabricLoader loader = FabricLoader.getInstance();
      List<NeverAddon> entrypoints = loader.getEntrypoints("nevervisuals:addon", NeverAddon.class);

      for (NeverAddon addon : entrypoints) {
         try {
            addon.onInitialize(this);
            this.loadedAddons.add(addon);
            LoggerUtil.info("[Addon] Loaded: " + addon.getName() + " (" + addon.getId() + ")");
         } catch (Exception e) {
            LoggerUtil.error("[Addon] Failed to load: " + addon.getClass().getName(), e);
         }
      }

      if (!entrypoints.isEmpty()) {
         MenuScreen.INSTANCE.refreshModules();
         this.configManager.reloadAllModuleSettings();
      }
   }

   private void disableAddons() {
      for (NeverAddon addon : this.loadedAddons) {
         try {
            addon.onDisable();
            LoggerUtil.info("[Addon] Disabled: " + addon.getName());
         } catch (Exception e) {
            LoggerUtil.error("[Addon] Failed to disable: " + addon.getClass().getName(), e);
         }
      }

      this.loadedAddons.clear();
   }

   @Generated
   @Override
   public EventManager getEventManager() {
      return this.eventManager;
   }

   @Generated
   @Override
   public ModuleRepository getModuleRepository() {
      return this.moduleRepository;
   }

   @Generated
   public List<NeverAddon> getLoadedAddons() {
      return this.loadedAddons;
   }

   @Generated
   public ModuleSwitcher getModuleSwitcher() {
      return this.moduleSwitcher;
   }

   @Generated
   @Override
   public ModuleProvider getModuleProvider() {
      return this.moduleProvider;
   }

   @Generated
   @Override
   public DraggableRepository getDraggableRepository() {
      return this.draggableRepository;
   }

   @Generated
   public BoxRepository getBoxRepository() {
      return this.boxRepository;
   }

   @Generated
   public DiscordManager getDiscordManager() {
      return this.discordManager;
   }

   @Generated
   public ActivityManager getActivityManager() {
      return this.activityManager;
   }

   @Generated
   public FileRepository getFileRepository() {
      return this.fileRepository;
   }

   @Generated
   public FileController getFileController() {
      return this.fileController;
   }

   @Generated
   public ScissorManager getScissorManager() {
      return this.scissorManager;
   }

   @Generated
   public ClientInfoProvider getClientInfoProvider() {
      return this.clientInfoProvider;
   }

   @Generated
   public ListenerRepository getListenerRepository() {
      return this.listenerRepository;
   }

   @Generated
   public ConfigManager getConfigManager() {
      return this.configManager;
   }

   @Generated
   public boolean isInitialized() {
      return this.initialized;
   }

   @Generated
   public int getLive_time() {
      return this.live_time;
   }

   @Generated
   public void setEventManager(EventManager eventManager) {
      this.eventManager = eventManager;
   }

   @Generated
   public void setModuleRepository(ModuleRepository moduleRepository) {
      this.moduleRepository = moduleRepository;
   }

   @Generated
   public void setLoadedAddons(List<NeverAddon> loadedAddons) {
      this.loadedAddons = loadedAddons;
   }

   @Generated
   public void setModuleSwitcher(ModuleSwitcher moduleSwitcher) {
      this.moduleSwitcher = moduleSwitcher;
   }

   @Generated
   public void setModuleProvider(ModuleProvider moduleProvider) {
      this.moduleProvider = moduleProvider;
   }

   @Generated
   public void setDraggableRepository(DraggableRepository draggableRepository) {
      this.draggableRepository = draggableRepository;
   }

   @Generated
   public void setBoxRepository(BoxRepository boxRepository) {
      this.boxRepository = boxRepository;
   }

   @Generated
   public void setDiscordManager(DiscordManager discordManager) {
      this.discordManager = discordManager;
   }

   @Generated
   public void setActivityManager(ActivityManager activityManager) {
      this.activityManager = activityManager;
   }

   @Generated
   public void setFileRepository(FileRepository fileRepository) {
      this.fileRepository = fileRepository;
   }

   @Generated
   public void setFileController(FileController fileController) {
      this.fileController = fileController;
   }

   @Generated
   public void setScissorManager(ScissorManager scissorManager) {
      this.scissorManager = scissorManager;
   }

   @Generated
   public void setClientInfoProvider(ClientInfoProvider clientInfoProvider) {
      this.clientInfoProvider = clientInfoProvider;
   }

   @Generated
   public void setListenerRepository(ListenerRepository listenerRepository) {
      this.listenerRepository = listenerRepository;
   }

   @Generated
   public void setConfigManager(ConfigManager configManager) {
      this.configManager = configManager;
   }

   @Generated
   public void setInitialized(boolean initialized) {
      this.initialized = initialized;
   }

   @Generated
   public void setLive_time(int live_time) {
      this.live_time = live_time;
   }

   @Generated
   public static Main getInstance() {
      return instance;
   }
}
