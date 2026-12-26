package dev.nevervisuals.base.util.render;

import dev.nevervisuals.api.feature.module.ModuleCategory;
import dev.nevervisuals.api.feature.module.ModuleProvider;
import dev.nevervisuals.api.system.font.Fonts;
import dev.nevervisuals.api.system.shape.ShapeProperties;
import dev.nevervisuals.base.QuickImports;
import dev.nevervisuals.implement.features.modules.client.AutoEvents;
import dev.nevervisuals.implement.features.modules.hud.Watermark;
import dev.nevervisuals.implement.menu.styled.UiIcons;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;


public final class CompactHud implements QuickImports {
   private CompactHud() {}
   public static final int BLUE=0xFFA6C6FF;
   public static boolean active() { return Watermark.compact(); }
   public static float unit() {
      return Math.clamp(Math.min(window.getGuiScaledWidth() / 680.0F, window.getGuiScaledHeight() / 390.0F), 0.96F, 1.45F);
   }
   public static void box(Object matrix,float x,float y,float w,float h,float radius,int color) {
      rectangle.render(ShapeProperties.create(matrix,x,y,w,h).round(radius).color(color).build());
   }
   public static void ring(Object m,float x,float y,float radius,float ratio,int color) {
      int steps=radius>7?40:24;
      for(int i=0;i<steps;i++) {
         double t=i*Math.PI*2/steps;
         box(m,x+(float)Math.sin(t)*radius-.78F,y-(float)Math.cos(t)*radius-.78F,1.56F,1.56F,.78F,
            i<steps*ratio ? color : 0x44FFFFFF);
      }
   }

   public static void status(Object m,float x,float y) {
      var player=mc.player;
      float hp=player.getHealth()+player.getAbsorptionAmount();
      int food=player.getFoodData().getFoodLevel();
      float air=(float)player.getAirSupply()/Math.max(1,player.getMaxAirSupply());
      var font=Fonts.getSize(13,Fonts.Type.INTER_DEFAULT);
      HudStyleRenderer.drawPanel(m,x,y,182,12);
      float[] values={hp/Math.max(1,player.getMaxHealth()),air<1?air:player.experienceProgress,food/20F};
      int[] colors={0xFFF38E99,air<1?BLUE:0xFF90D6AF,0xFFFFCF71};
      for(int i=0;i<3;i++) {
         float bx=x+(i==0?13:i==1?91:136), w=i==0?44:i==1?23:36;
         box(m,bx,y+5,w,1.8F,.9F,0x33FFFFFF);
         box(m,bx,y+5,Math.max(.01F,w*Math.clamp(values[i],0F,1F)),1.8F,.9F,colors[i]);
      }
      font.drawLeftInRow(m,"♥",x+4,y,12,colors[0]);
      font.drawLeftInRow(m,""+Math.round(hp),x+61,y,12,-1);
      font.drawLeftInRow(m,""+player.experienceLevel,x+79,y,12,colors[1]);
      font.drawLeftInRow(m,""+food,x+121,y,12,-1);
      box(m,x+175,y+4,4,4,2,colors[2]);
   }

   private record Row(String name,String value,int color) {}
   private static final List<Row> staff=new ArrayList<>();
   private static final List<String> enabled=new ArrayList<>();
   private static long refresh;
   private static Object connection;
   private static final String[] ROLES={"админ","admin","модер","moder","хелпер","helper"};
   private static void collect() {
      long now=System.currentTimeMillis();
      if (connection==mc.getConnection() && now<refresh) return;
      connection=mc.getConnection();
      refresh=now+500;
      staff.clear();
      enabled.clear();
      for(var module:ModuleProvider.getInstance().getModules()) {
         if (!module.isEnabled() || module.getCategory()==ModuleCategory.HUD || !module.isCanBind()) continue;
         enabled.add(module.getVisibleName());
      }
      var font=Fonts.getSize(15,Fonts.Type.INTER_DEFAULT);
      enabled.sort((a,b)->Float.compare(font.getStringWidth(b),font.getStringWidth(a)));
      if (mc.getConnection()==null) return;
      for(var info:mc.getConnection().getOnlinePlayers()) {
         var label=info.getTabListDisplayName();
         if (label==null) continue;
         String name=info.getProfile().name();
         String prefix=label.getString().replace(name,"").toLowerCase(Locale.ROOT);
         for(int i=0;i<ROLES.length;i++) {
            if (!prefix.contains(ROLES[i])) continue;
            staff.add(new Row(name,i<2?"Админ":i<4?"Модер":"Хелпер",i<2?0xFFFF9292:i<4?0xFFFFD18C:0xFF9AD8B3));
            break;
         }
         if(staff.size()>=4) break;
      }
   }

   public static final class Panel extends dev.nevervisuals.api.feature.draggable.AbstractDraggable {
      private final List<Row> events=new ArrayList<>();

      public Panel(String name) { super(name,0,0,120,20,true); }

      @Override public boolean canDraw(dev.nevervisuals.api.feature.draggable.AbstractDraggable widget) {
         if (!active() || mc.player==null) return false;
         collect();
         boolean editing=mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen;
         if (getName().equals("ActiveList")) {
            var wm = Watermark.getInstance();
            if (wm == null || !wm.showModuleList.isValue()) return false;
            int lines=Math.min(8,enabled.size());
            var font=Fonts.getSize(15,Fonts.Type.INTER_DEFAULT);
            setWidth(lines==0 ? 96 : (int)Math.ceil(font.getStringWidth(enabled.getFirst())+21));
            setHeight((int)Math.ceil(14.5F*Math.max(1,lines)));
            return editing || lines>0;
         }
         boolean team=getName().equals("StaffList");
         if (!team) {
            events.clear();
            var module=AutoEvents.current;
            if (module!=null && module.isEnabled()) module.timers((name,time)->events.add(new Row(name,time,0xFFE3E8F4)));
         }
         var rows=team?staff:events;
         float width=team?118:147;
         var font=Fonts.getSize(15,Fonts.Type.INTER_DEFAULT);
         for(var row:rows) width=Math.max(width,font.getStringWidth(row.name)+font.getStringWidth(row.value)+36);
         setWidth((int)Math.ceil(width));
         setHeight(24+14*rows.size());
         return editing || !rows.isEmpty();
      }

      @Override public void drawDraggable(net.minecraft.client.gui.GuiGraphics context) {
         if (!active()) return;
         var m=context.pose();
         float y=getY(), right=getX()+getWidth();
         if (getName().equals("ActiveList")) {
            var font=Fonts.getSize(15,Fonts.Type.INTER_DEFAULT);
            int lines=0;
            for(String label:enabled.isEmpty()?List.of("Активные модули"):enabled) {
               float w=font.getStringWidth(label)+21;
               HudStyleRenderer.drawPanel(m,right-w,y,w,14);
               HudStyleRenderer.drawIcon(m,UiIcons.HUD_KEYBINDS,right-w+4,y+3,8,8,BLUE);
               font.drawLeftInRow(m,label,right-w+15,y,14,-1);
               y+=14.5F;
               if(++lines==8) break;
            }
         } else if (getName().equals("StaffList")) group(m,right,y,"Стафф",staff);
         else group(m,right,y,"Ивенты",events);
      }
   }

   private static float group(Object m,float right,float y,String title,List<Row> rows) {

      float w=title.equals("Стафф")?118:147;
      var font=Fonts.getSize(15,Fonts.Type.INTER_DEFAULT);
      for(Row row:rows) w=Math.max(w,font.getStringWidth(row.name)+font.getStringWidth(row.value)+36);
      float h=24+14*rows.size();
      HudStyleRenderer.drawList(m,right-w,y,w,h,title,title.equals("Стафф")?UiIcons.HUD_USER:UiIcons.HUD_TIME);
      float line=y+19;
      for(Row row:rows) {
         HudStyleRenderer.drawIcon(m,title.equals("Стафф")?UiIcons.HUD_USER:UiIcons.HUD_COORDS,right-w+7,line+3,8,8,BLUE);
         font.drawLeftInRow(m,row.name,right-w+20,line,14,-1);
         float v=font.getStringWidth(row.value);
         box(m,right-v-11,line+1,v+6,12,3,0x1FFFFFFF);
         font.drawLeftInRow(m,row.value,right-v-8,line,14,row.color);
         line+=14;
      }
      return y+h+5;
   }
}
