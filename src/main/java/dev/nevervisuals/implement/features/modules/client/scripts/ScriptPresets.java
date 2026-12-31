package dev.nevervisuals.implement.features.modules.client.scripts;

import java.util.List;

/**
 * Bundled example Lua scripts users can install in one click.
 */
public final class ScriptPresets {
   public record Preset(String id, String fileName, String title, String subtitle, String code) {}

   public static final List<Preset> ALL = List.of(
      new Preset(
         "combo_counter",
         "combo_counter.lua",
         "Счётчик комбо",
         "Трясётся, меняет цвет и горит на серии ударов",
         """
         local m = module({
           name = "Счётчик комбо",
           description = "Трясётся, меняет цвет и горит с каждым ударом",
           author = "NeverVisuals"
         })

         local hold = m:slider("Пауза", 2.5, 1.0, 6.0, 0.1, "с")
         local force = m:slider("Тряска", 1.0, 0.0, 2.5, 0.1)
         local step = m:slider("Смена цвета", 38, 10, 120, 2)
         local flames = m:toggle("Огонь с x3", true)
         local bar = m:toggle("Полоска времени", true)

         local combo = 0
         local lastHit = -100
         local shown = spring(0, 3.2, 0.9)
         local jump = spring(1, 3.6, 0.45)
         local shake = spring(0, 2.0, 0.55)
         local hue = spring(0.28, 3.0, 0.95)

         m:on("enable", function()
           combo = 0
           shown:set(0)
           lastHit = -100
         end)

         m:on("attack", function(t, crit)
           if clock() - lastHit > hold() then
             combo = 0
           end
           combo = combo + 1
           lastHit = clock()
           jump:push(crit and 14 or 9)
           shake:set(1.0)
           hue:target(((combo - 1) * step() + 95) % 360 / 360.0)
         end)

         m:widget({
           name = "Счётчик комбо",
           width = 136,
           height = 72,
           anchor = "center",
           y = -118,
           draw = function(g, w, h, dt)
             local rem = 1.0 - (clock() - lastHit) / hold()
             shown:target((combo > 0 and rem > 0) and 1.0 or 0.0)
             if rem <= 0 and shown() < 0.03 then
               combo = 0
               return
             end
             local a = clamp(shown(), 0, 1)
             if a <= 0.02 then return end

             local col = hsv(hue() % 1.0, 0.85, 1.0, a)
             local jOff = (shake() * force() * 5.0) * math.sin(clock() * 68.0)
             local cx = w * 0.5 + jOff
             local cy = h * 0.5 - (jump() - 1.0) * 1.4
             local size = math.floor(24 + math.min(10, combo * 0.8))

             if flames() and combo >= 3 then
               local inten = clamp((combo - 2) * 0.25, 0.4, 1.4) * a
               g:flame(cx, cy + 8, 20 + math.min(12, combo), inten)
             end

             g:glow(cx - 26, cy - 16, 52, 30, hsv(hue() % 1.0, 0.9, 1.0, 0.24 * a), 14, 10)
             g:text_center("x" .. tostring(combo), cx, cy - 18, col, size, true)
             g:text_center("КОМБО", cx, cy + 8, rgba(245, 245, 255, 0.88 * a), 9, true)

             if bar() then
               g:progress_bar(cx - 28, cy + 20, 56, 3.2, clamp(rem, 0, 1), rgba(15, 15, 22, 0.55 * a), col, 1.6)
             end
           end
         })
         """
      ),
      new Preset(
         "target_halo",
         "target_halo.lua",
         "Ореол цели",
         "Два наклонных неоновых 3D-кольца вокруг цели",
         """
         local m = module({
           name = "Ореол цели",
           description = "Два светящихся вращающихся кольца вокруг последней цели",
           author = "NeverVisuals"
         })

         local radius = m:slider("Радиус", 0.95, 0.4, 2.0, 0.05)
         local speed = m:slider("Скорость", 2.0, 0.3, 6.0, 0.1)
         local rainbow = m:toggle("Радуга", false)
         local pulse = spring(0, 3.0, 0.6)

         m:on("attack", function(t, crit)
           pulse:push(crit and 8.0 or 4.5)
         end)

         m:on("render3d", function(r3d, dt)
           if not target.exists() then return end
           local tx, ty, tz = target.x(), target.y() + target.height() * 0.55, target.z()
           local t = clock() * speed()
           local r = radius() + math.max(0, pulse() * 0.12)
           local c1 = rainbow() and hsv((t * 0.18) % 1.0, 0.85, 1.0, 0.95) or theme_color(0.95)
           local c2 = rainbow() and hsv((t * 0.18 + 0.35) % 1.0, 0.85, 1.0, 0.72) or hsv(0.55, 0.75, 1.0, 0.72)

           r3d:ring_tilted(tx, ty, tz, r, 26, t * 85, 42, c1, 2.4, true)
           r3d:ring_tilted(tx, ty, tz, r * 0.86, -32, -t * 68, 38, c2, 1.8, true)

           local ox = math.cos(t * 2.2) * r
           local oz = math.sin(t * 2.2) * r
           r3d:star(tx + ox, ty + math.sin(t * 2.2) * 0.35, tz + oz, 0.28, c1, true)
         end)
         """
      ),
      new Preset(
         "comet_trail",
         "comet_trail.lua",
         "След кометы",
         "Плавный неоновый 3D-шлейф и искры за игроком",
         """
         local m = module({
           name = "След кометы",
           description = "Оставляет светящийся след и звёзды при движении",
           author = "NeverVisuals"
         })

         local length = m:slider("Длина", 28, 8, 60, 2)
         local rainbow = m:toggle("Радуга", false)
         local sparks = m:toggle("Искры", true)

         local pts = {}

         m:on("enable", function() pts = {} end)

         m:on("render3d", function(r3d, dt)
           if not player.exists() then return end
           local px, py, pz = player.x(), player.y() + 0.45, player.z()
           local n = #pts
           if n == 0 or math.abs(px - pts[n].x) + math.abs(py - pts[n].y) + math.abs(pz - pts[n].z) > 0.08 then
             table.insert(pts, { x = px, y = py, z = pz, t = clock() })
           end
           local maxPts = math.floor(length())
           while #pts > maxPts do
             table.remove(pts, 1)
           end

           local total = #pts
           if total < 2 then return end
           for i = 2, total do
             local a = i / total
             local p1, p2 = pts[i - 1], pts[i]
             local col = rainbow()
               and hsv((clock() * 0.25 + i * 0.03) % 1.0, 0.85, 1.0, a * 0.85)
               or theme_color(a * 0.85)
             r3d:line(p1.x, p1.y, p1.z, p2.x, p2.y, p2.z, col, 2.2 * a + 0.6, true)
             r3d:line(p1.x, p1.y + 0.28, p1.z, p2.x, p2.y + 0.28, p2.z, col, 1.4 * a, true)
             if sparks() and i % 4 == 0 then
               r3d:spark(p2.x, p2.y + 0.14, p2.z, 0.18 * a + 0.08, col, true)
             end
           end
         end)
         """
      ),
      new Preset(
         "custom_hearts",
         "custom_hearts.lua",
         "Свои сердечки",
         "Стильные анимированные сердечки здоровья на экране",
         """
         local m = module({
           name = "Свои сердечки",
           description = "Кастомный HUD-индикатор сердечек с цветом темы",
           author = "NeverVisuals"
         })

         local size = m:slider("Размер", 11, 8, 18, 1)
         local useTheme = m:toggle("Цвет темы", true)
         local pulse = spring(0, 3.0, 0.65)
         local lastHp = 20

         m:widget({
           name = "Свои сердечки",
           width = 164,
           height = 28,
           anchor = "bottom",
           y = -48,
           draw = function(g, w, h, dt)
             if not player.exists() then return end
             local hp = player.hp()
             local maxHp = math.max(2, player.max_hp())
             if hp < lastHp then
               pulse:push(9.0)
             end
             lastHp = hp

             local hs = size()
             local gap = hs + 2.5
             local count = math.min(10, math.ceil(maxHp / 2.0))
             local totalW = count * gap - 2.5
             local startX = (w - totalW) * 0.5
             local baseY = (h - hs) * 0.5 - math.max(0, pulse() * 0.7)

             g:rect(startX - 7, baseY - 5, totalW + 14, hs + 10, rgba(12, 11, 18, 0.72), 8)
             g:rect_outline(startX - 7, baseY - 5, totalW + 14, hs + 10, theme_color(0.32), 8, 0.8)

             local fill = useTheme() and theme_color(1.0) or hex("#FF4D8D")
             if hp <= 6 then
               local blink = math.sin(clock() * 10.0) * 0.5 + 0.5
               fill = lerp(hex("#FF3355"), hex("#FF8899"), blink)
             end

             for i = 0, count - 1 do
               local frac = clamp((hp - i * 2.0) / 2.0, 0.0, 1.0)
               g:heart(startX + i * gap, baseY, hs, fill, rgba(255, 255, 255, 0.14), frac)
             end
           end
         })
         """
      ),
      new Preset(
         "landing_wave",
         "landing_wave.lua",
         "Волна приземления",
         "Расширяющееся 3D-кольцо при приземлении с высоты",
         """
         local m = module({
           name = "Волна приземления",
           description = "Рисует светящуюся волну под ногами при приземлении",
           author = "NeverVisuals"
         })

         local maxR = m:slider("Радиус", 2.4, 1.0, 5.0, 0.1)
         local life = m:slider("Длительность", 0.75, 0.3, 2.0, 0.05, "с")
         local waves = {}

         m:on("land", function(fallDist)
           if not player.exists() then return end
           local mult = clamp(0.65 + (fallDist or 0) * 0.18, 0.65, 1.8)
           table.insert(waves, {
             x = player.x(), y = player.y() + 0.06, z = player.z(),
             born = clock(), r = maxR() * mult
           })
         end)

         m:on("render3d", function(r3d, dt)
           local now = clock()
           local dur = life()
           for i = #waves, 1, -1 do
             local w = waves[i]
             local p = (now - w.born) / dur
             if p >= 1.0 then
               table.remove(waves, i)
             else
               local ease = 1.0 - (1.0 - p) * (1.0 - p)
               local rad = 0.25 + w.r * ease
               local alpha = (1.0 - p) * 0.92
               r3d:ring(w.x, w.y, w.z, rad, 40, theme_color(alpha), 2.5 * (1.0 - p) + 0.8, true)
               r3d:ring(w.x, w.y + 0.05, w.z, rad * 0.72, 32, theme_color(alpha * 0.55), 1.4, true)
             end
           end
         end)
         """
      ),
      new Preset(
         "friend_beam",
         "friend_beam.lua",
         "Луч друга",
         "Светящийся вертикальный 3D-луч над друзьями",
         """
         local m = module({
           name = "Луч друга",
           description = "Подсвечивает ближайших друзей вертикальным лучом",
           author = "NeverVisuals"
         })

         local height = m:slider("Высота", 22, 6, 48, 2)
         local radius = m:slider("Толщина", 0.16, 0.06, 0.45, 0.02)

         m:on("render3d", function(r3d, dt)
           local friends = world.friends()
           if not friends then return end
           local cTop = theme_color(0.08)
           local cBot = theme_color(0.55)
           for i = 1, #friends do
             local f = friends[i]
             r3d:beam(f.x, f.y, f.z, height(), radius(), cBot, cTop, true)
             r3d:ring(f.x, f.y + 0.08, f.z, 0.7, 24, theme_color(0.8), 1.8, true)
           end
         end)
         """
      )
   );

   public static Preset findById(String id) {
      if (id == null) return null;
      for (Preset p : ALL) {
         if (p.id().equalsIgnoreCase(id) || p.fileName().equalsIgnoreCase(id)) {
            return p;
         }
      }
      return null;
   }

   private ScriptPresets() {}
}
