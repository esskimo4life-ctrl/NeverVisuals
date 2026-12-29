package dev.nevervisuals.api.event;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import dev.nevervisuals.api.event.events.Event;
import dev.nevervisuals.api.event.events.EventStoppable;
import dev.nevervisuals.api.event.events.render.TextFactoryEvent;
import dev.nevervisuals.api.event.types.Priority;
import dev.nevervisuals.api.feature.module.exception.ModuleException;
import dev.nevervisuals.api.system.logger.implement.ConsoleLogger;
import dev.nevervisuals.api.system.logger.implement.MinecraftLogger;
import dev.nevervisuals.base.util.logger.LoggerUtil;

public final class EventManager {
   private static final Map<Class<? extends Event>, List<EventManager.MethodData>> REGISTRY_MAP = new HashMap<>();
   private static final Map<Class<? extends Event>, EventManager.MethodData[]> ARRAY_CACHE = new ConcurrentHashMap<>();
   private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();
   private static final EventManager.MethodData[] EMPTY_ARRAY = new EventManager.MethodData[0];
   private static volatile boolean textFactoryListenersActive = false;
   private static EventManager instance;

   public static EventManager getInstance() {
      return instance;
   }

   public static void setInstance(EventManager manager) {
      instance = manager;
   }

   public static boolean hasTextFactoryListeners() {
      return textFactoryListenersActive;
   }

   public void register(Object object) {
      synchronized (REGISTRY_MAP) {
         for (Method method : object.getClass().getDeclaredMethods()) {
            if (!isMethodBad(method)) {
               this.register(method, object);
            }
         }
      }
   }

   public void unregister(Object object) {
      synchronized (REGISTRY_MAP) {
         for (Entry<Class<? extends Event>, List<EventManager.MethodData>> entry : REGISTRY_MAP.entrySet()) {
            if (entry.getValue().removeIf(data -> data.source().equals(object))) {
               rebuildCache(entry.getKey(), entry.getValue());
            }
         }

         cleanMap(true);
      }
   }

   private void register(Method method, Object object) {
      Class<? extends Event> indexClass = (Class<? extends Event>)method.getParameterTypes()[0];
      if (!method.isAccessible()) {
         method.setAccessible(true);
      }
      MethodHandle handle = null;
      try {
         handle = LOOKUP.unreflect(method);
      } catch (IllegalAccessException ignored) {
      }
      final EventManager.MethodData data = new EventManager.MethodData(object, method, handle, method.getAnnotation(EventHandler.class).value());

      List<EventManager.MethodData> list = REGISTRY_MAP.get(indexClass);
      if (list != null) {
         if (!list.contains(data)) {
            list.add(data);
            sortListValue(indexClass);
         }
      } else {
         list = new CopyOnWriteArrayList<>();
         list.add(data);
         REGISTRY_MAP.put(indexClass, list);
         rebuildCache(indexClass, list);
      }
   }

   private static void rebuildCache(Class<? extends Event> indexClass, List<EventManager.MethodData> list) {
      EventManager.MethodData[] arr = list == null || list.isEmpty() ? EMPTY_ARRAY : list.toArray(EMPTY_ARRAY);
      ARRAY_CACHE.put(indexClass, arr);
      if (indexClass == TextFactoryEvent.class) {
         textFactoryListenersActive = arr.length > 0;
      }
   }

   public static void cleanMap(boolean onlyEmptyEntries) {
      Iterator<Entry<Class<? extends Event>, List<EventManager.MethodData>>> mapIterator = REGISTRY_MAP.entrySet().iterator();

      while (mapIterator.hasNext()) {
         Entry<Class<? extends Event>, List<EventManager.MethodData>> entry = mapIterator.next();
         if (!onlyEmptyEntries || entry.getValue().isEmpty()) {
            Class<? extends Event> key = entry.getKey();
            mapIterator.remove();
            ARRAY_CACHE.remove(key);
            if (key == TextFactoryEvent.class) {
               textFactoryListenersActive = false;
            }
         }
      }
   }

   private static void sortListValue(Class<? extends Event> indexClass) {
      List<EventManager.MethodData> sortedList = new CopyOnWriteArrayList<>();

      for (byte priority : Priority.VALUE_ARRAY) {
         for (EventManager.MethodData data : REGISTRY_MAP.get(indexClass)) {
            if (data.priority() == priority) {
               sortedList.add(data);
            }
         }
      }

      REGISTRY_MAP.put(indexClass, sortedList);
      rebuildCache(indexClass, sortedList);
   }

   private static boolean isMethodBad(Method method) {
      return method.getParameterTypes().length != 1 || !method.isAnnotationPresent(EventHandler.class);
   }

   public static Event callEvent(Event event) {
      EventManager.MethodData[] dataArr = ARRAY_CACHE.get(event.getClass());
      if (dataArr != null && dataArr.length > 0) {
         if (event instanceof EventStoppable stoppable) {
            for (int i = 0; i < dataArr.length; i++) {
               invoke(dataArr[i], event);
               if (stoppable.isStopped()) {
                  break;
               }
            }
         } else {
            for (int i = 0; i < dataArr.length; i++) {
               try {
                  invoke(dataArr[i], event);
               } catch (Exception e) {
                  LoggerUtil.error("Failed to invoke event handler", e);
               }
            }
         }
      }

      return event;
   }

   private static void invoke(EventManager.MethodData data, Event argument) {
      try {
         if (data.handle() != null) {
            data.handle().invoke(data.source(), argument);
         } else {
            data.target().invoke(data.source(), argument);
         }
      } catch (IllegalAccessException e) {
         ConsoleLogger consoleLogger = new ConsoleLogger();
         String errorMessage = "Illegal access to method. ";
         errorMessage = errorMessage + "Method: " + data.target().getName() + ", ";
         errorMessage = errorMessage + "Argument: " + argument.toString() + ", ";
         errorMessage = errorMessage + "Log: " + e.fillInStackTrace();
         consoleLogger.log(errorMessage);
      } catch (IllegalArgumentException e) {
         ConsoleLogger consoleLogger = new ConsoleLogger();
         String errorMessage = "Illegal arguments passed to method. ";
         errorMessage = errorMessage + "Method: " + data.target().getName() + ", ";
         errorMessage = errorMessage + "Argument: " + argument.toString() + ", ";
         errorMessage = errorMessage + "Log: " + e.getCause();
         consoleLogger.log(errorMessage);
      } catch (InvocationTargetException e) {
         handleCause(data, e.getCause());
      } catch (Throwable cause) {
         handleCause(data, cause);
      }
   }

   private static void handleCause(EventManager.MethodData data, Throwable cause) {
      MinecraftLogger minecraftLogger = new MinecraftLogger();
      if (cause instanceof ModuleException moduleException) {
         minecraftLogger.minecraftLog(Component.literal("[" + moduleException.getModuleName() + "] " + ChatFormatting.RED + moduleException.getMessage()));
      } else {
         String errorMessage = "Exception occurred within invoked method. ";
         errorMessage = errorMessage + "Source: " + data.source().getClass().getSimpleName() + ", ";
         errorMessage = errorMessage + "Method: " + data.target().getName() + ", ";
         errorMessage = errorMessage + "Cause: " + cause;
         LoggerUtil.error(errorMessage, cause);
      }
   }

   private record MethodData(Object source, Method target, MethodHandle handle, byte priority) {
      @Override
      public boolean equals(Object o) {
         if (this == o) return true;
         if (!(o instanceof EventManager.MethodData other)) return false;
         return this.priority == other.priority && this.source == other.source && this.target.equals(other.target);
      }

      @Override
      public int hashCode() {
         return 31 * (31 * System.identityHashCode(this.source) + this.target.hashCode()) + this.priority;
      }
   }
}
