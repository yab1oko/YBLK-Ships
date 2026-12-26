# YBLK Ships 1.4 — Deck movement, wakes and shipbuilding

Changes since 1.3 for Minecraft **1.20.1** (Forge and Fabric) and **1.21.1** (NeoForge and Fabric).

## At the shipyard

- **Frames still accept planks without a hammer.** Right-click a flat or angled frame with planks. To take a plank back, empty both hands and right-click the frame.
- **Fitting out the hull now requires the Shipwright’s Hammer.** Hold it in your main hand and the current material in your off hand. Each right-click uses one item from your off hand. The hammer no longer searches your inventory for supplies.
- In Creative mode, hold the hammer and material the same way. You keep your supplies. A new hint shows which hand to use.
- Look for the purple **Name and colours** tab in the **Shipwright’s Handbook**. It explains how to use name tags, paint and wash the hull, choose sail colours and apply patterns at the chart table on the Drakkar, Coaster and Brig.

## Sailing performance

- Optimised wake rendering while keeping the curved foam trail through turns. The Brig, Coaster and Drakkar also reuse sail and spar calculations within each frame.
- To keep splashes but disable foam, press **K**, turn off **Wake foam** and click **Done**. Foam is on by default. Ship settings are also available from the Mods list on Forge and NeoForge or through Mod Menu on Fabric.

## Life on deck

- Fixed a multiplayer issue where a delayed boarding confirmation could drop you into the water behind a moving ship, even on an undamaged Fishing Launch.
- The Rowboat and Pillager Sloop now carry standing players through turns. Your walking animation stops when you stand still on deck, even under full sail.
- Improved footing near narrow bows, sterns and cabin steps. Walls, ceilings, closed doors and masts now block movement more reliably. Collision follows the Fishing Launch’s mast as it folds.
- Mobs pursuing a target can navigate around obstacles and through open cabin doors. Mobs and animals now turn their heads and bodies in the direction they walk, fixing the spinning seen on moving decks.

## Models and world changes

- Closed gaps in the Coaster’s stern deck and railing. The steps appear with the deck, and the door frame appears with the cabin.
- Fixed overlapping ladder parts on the Coaster, Brig and Pillager Brig. Updated the Fishing Launch’s metal fittings.
- Unfinished rowboats and sloops no longer generate in new chunks. Ocean wrecks still generate, and existing shipyard projects stay in place.
- Fixed a dedicated server startup issue involving wind updates on Forge and NeoForge.
