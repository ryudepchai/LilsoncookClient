# lilsoncook-ksmp client 0.13.0 feature status

## Implemented
- Right Shift opens the ClickGUI (ESC closes it); HUD modules are grouped into Position, Facing, Motion, Input, Time, Status and Player Stats panels
- Client: Watermark, ArrayList
- Waypoints (V save, B clear, saved between sessions); Nether Coords, Memory Usage, Held Item, Health, Hunger, XP Level, Light Level, Looking At, Target Distance, Offhand Item, Air Supply HUD; Free Slots, Item Count HUD; HUD color presets (button in the GUI); panel layout is saved; GUI toolbar buttons: HUD color, Reset layout, All off; Armor Status, Totem Counter, Speed, Biome, Durability HUD readouts; Zoom (hold C)
- ~70 read-only HUD readouts: coordinates, chunk/region, speed, yaw/pitch, input state, CPS, keystrokes,
  clock/date, session timer, FPS/ping status, window/screen state, and more
- Module on/off states are saved to `config/ryucacclient.properties`

## Catalog only (shown as SOON, not functional)
- Combat, Movement, Player, Render, World and Misc entries are only names in the GUI.
  They do nothing and cannot be toggled.

## Notes
- Source was restored from a decompiled 0.5.0 archive and converted back to Yarn names.
- Not compiled in this environment; run the GitHub build to confirm.
