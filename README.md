<p align="center">
  <img src="common/src/main/resources/icon.png" width="112" alt="YBLK Ships">
</p>

<h1 align="center">YBLK Ships</h1>

<p align="center">
  Build your ship plank by plank. Take the helm or walk the deck while a friend steers.
</p>

<p align="center">
  <strong>Minecraft Java 1.20.1 and 1.21.1</strong> · Forge, NeoForge &amp; Fabric · Client &amp; Server<br>
  <a href="https://github.com/yab1oko/YBLK-Ships/releases/tag/v1.2"><strong>Download 1.2</strong></a> ·
  <a href="README.ru.md">По-русски</a> ·
  <a href="https://discord.gg/tXMBWwSuRp">Discord</a>
</p>

![A brig with turquoise sails passing the lighthouse at sunset](docs/images/01-brig.jpg)

## Installation

For Ships 1.2, use **Java 17** with Minecraft 1.20.1 (Forge or Fabric) or **Java 21** with Minecraft 1.21.1 (NeoForge or Fabric). Choose the file for your loader and install the same mod version in the `mods` folder on the client and server.

| Minecraft / Loader | Download | Required mods |
| --- | --- | --- |
| 1.20.1 / Forge 47.1.3+ | [YBLK Ships 1.2 for Forge](https://github.com/yab1oko/YBLK-Ships/releases/download/v1.2/yblk_ships-forge-1.20.1-1.2.jar) | None |
| 1.20.1 / Fabric Loader 0.16.9+ | [YBLK Ships 1.2 for Fabric](https://github.com/yab1oko/YBLK-Ships/releases/download/v1.2/yblk_ships-fabric-1.20.1-1.2.jar) | [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| 1.21.1 / NeoForge 21.1.268+ | [YBLK Ships 1.2 for NeoForge](https://github.com/yab1oko/YBLK-Ships/releases/download/v1.2/yblk_ships-neoforge-1.21.1-1.2.jar) | None |
| 1.21.1 / Fabric Loader 0.16.14+ | [YBLK Ships 1.2 for Fabric](https://github.com/yab1oko/YBLK-Ships/releases/download/v1.2/yblk_ships-fabric-1.21.1-1.2.jar) | [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |

## From the shipyard to open water

1. **Lay out the frame.** Leave room at the water’s edge. With [Just Enough Items](https://www.curseforge.com/minecraft/mc-mods/jei) installed, look up Shipwright’s Scaffolding and open **Shipyard**. Switch between the frame and fitting views to see where each piece goes.
2. **Build in stages.** Use matching wood and follow the material prompts with the Shipwright’s Hammer. Fit the deck, rigging and equipment for your vessel.
3. **Set sail.** Check the wind on the compass. At the helm, press **G** for the mainsail and **H** for the jib where fitted. Both keys can be rebound in Controls under YBLK Ships. Drop anchor to stay in place with the sails up.

![A brig frame on the slipway beside a completed brig](docs/images/03-yard.jpg)

## Choose a vessel

| | |
| --- | --- |
| ![Rowing Dinghy](docs/images/10-dinghy.jpg) | ![Fishing Launch](docs/images/08-fishing.jpg) |
| **Rowing Dinghy** · Cross a river or explore the shallows under oar power. | **Fishing Launch** · Fit a barrel, tow the stern net and haul your catch into storage. |
| ![Sailing Sloop](docs/images/05-sloop.jpg) | ![Drakkar](docs/images/04-drakkar.jpg) |
| **Sailing Sloop** · Fly a flag and control the mainsail and jib independently. | **Drakkar** · Switch between sail and oars. Hang shields along the sides to strengthen the hull. |
| ![Coaster](docs/images/06-coaster.jpg) | ![Brig](docs/images/02-fleet.jpg) |
| **Coaster** · Carry supplies between ports with a cabin and cargo space aboard. | **Brig** · Lead a crew across the ocean on the largest ship in the fleet, with two masts and a walkable deck. |

## Life aboard

- **Bring a crew.** Walk around while another player steers, take animals aboard and fit storage or workstations in available bays.
- **Make it yours.** Choose the wood, dye the hull and add patterns to the sails. The brig has a separate accent colour. A water bucket washes the hull paint off.
- **Look after the ship.** Watch for hull damage, marine growth and pillager patrols. If a ship goes down, look for floating cargo among the wreckage.
- **Fish along the coast.** A net lasts for 36 fish. Raise it and use string to mend it. You may find junk mixed in with the catch.

| [On deck](docs/images/07-deck.jpg) | [Below the waterline](docs/images/09-catch.jpg) |
| --- | --- |
| ![Looking aft towards the cabin](docs/images/07-deck.jpg) | ![Fish caught in the stern net](docs/images/09-catch.jpg) |

### NPC captains

With YBLK Ships 1.2 and YBLK NPC 1.1, hire a YBLK NPC follower with AI enabled. Untie a finished vessel, leave a seat free, bring the follower within sight and 12 blocks of the vessel, and take the helm. Press **V**, choose the follower and open **Ship**. You can board a passenger or give them a destination directly. Enter X and Z on any of the six vessels, or select the chart pin on a brig or coaster. The captain takes over and stops at the destination. Use **Stop** to hold position or **Take helm** to swap back.

Orders work within 64 blocks of your follower. The captain checks the water ahead and steers around small obstacles. Use intermediate destinations for larger islands. Sailing pauses outside simulated chunks. Raider vessels cannot be delegated.

### Flotillas

1. At the helm of each escort, open **V → Ship → Assign captain and wait**. Leave the seat and repeat with a different hired follower on each vessel.
2. Take the helm of your flagship. Press **V**, select a captain and choose **Gather all** for captains within 64 blocks, or add them individually. Each player can have one flagship and up to six escorts. Assigning a new flagship regroups nearby captains.
3. Select **Wedge**, **Two columns**, **Line abreast** or **Single file**. Choose a spacing of 12–28 blocks. The longest hull sets the safe minimum. The crew, spacing, formation and pause setting are saved with the world.

Captains follow the flagship’s wake. They form a single file where the water narrows and resume the chosen formation once the last escort clears the passage. Keep a moderate pace, especially with a dinghy in the group. You can pause, resume or disband from the flagship within 256 blocks of a loaded member. Leaving the helm puts escorts on standby. Ships outside simulation distance wait for their chunks to tick again.

### Shore orders

In open water, raider brigs can turn parallel to an occupied brig, exchange fire, then close for boarding. Distance is measured between the two hulls. A hit from a raider brig costs a player brig up to a quarter of its hull strength. New brig crews wear armor, and the captain joins the guards in defending the deck.

The patrol needs forward motion to turn. A brig can pass around the bow of a stationary ship if it has enough sea room. Crew members face their assigned posts and turn toward the landing before crossing. On deck, a fighter keeps a nearby opponent in sight through a shove.

When your brig carries companions within 40 blocks of a raider brig, the **Survivors** panel shows companions in blue and raiders in red. Both crews stay on the roll while crossing or fighting on the other deck. Players and animals are excluded. The final counts stay visible for five seconds after either crew falls. The panel uses the helm instruments’ scale and opacity.

At the helm of your brig, select a hired passenger in **V → Ship**. **Fire cannon** requires a ready station at that passenger’s seat. When a raider brig comes alongside, **Board raiders** sends one passenger at a time to its deck. You keep the helm. Once aboard, crew members pursue surviving defenders across the moving deck. If the boarding party is defeated, the surviving guards can return to their stations.

**Faction battles.** Assign captains hired by different players to two untied ships. Set their factions to be enemies in both directions and enable combat and attacks on enemies. The captains engage on sight within 42 blocks. Brigs and coasters use installed cannons when the target is in their firing arc. Keep spare rounds in the ship’s chest or a crew member’s off hand. The ships close for boarding after exchanging fire. Drakkars can board without cannons. During a boarding order or faction encounter, a sailor grips a rope suspended from the yard, swings across the gap and braces on the other deck. A player at the helm keeps control.

**Decks and cabins.** Cannonballs punch through the planking at the point of impact. Another cannonball can pass through the opening. A hole in the deck or cabin alone does not flood the hold. Right-click the ship near the damage with a plank to close it.

**Crew response.** Put planks of any wood type in a chest or barrel in the hold of a brig or coaster. On a drakkar, use a cargo chest or barrel. A free sailor approaches the largest leak, takes out a hammer and holds a plank from the cargo in the other hand. Each strike lands at the hole and makes a sound. The second strike uses one plank. The sailor puts away the tools and returns to their post when the job is done. You only need to supply planks. The captain can step in if no other crew member is available. Once the leaks are sealed, the sailor repairs the deck and cabin, using one plank per hole. A new leak takes priority immediately.

Once the hold is full, the crew jump overboard if they lack the supplies or time to stop the flooding. They swim at the surface and can still take damage. To pick up a hired companion, steer another ship with a spare seat within 12 blocks. Keep the survivor in sight and stay at the helm. Press **V**, select the companion, then choose **Ship → Bring aboard**.

**Hammer repairs.** Hold the shipwright’s hammer in your main hand and planks in your off hand. Right-click a sound part of the deck, hull or cabin to restore up to 20 percentage points of hull strength per plank, including on ships with an iron bow. Sound timber costs nothing at full strength. Aim directly at a hole to patch it. A hull repair leaves leaks elsewhere open. Keep both items equipped and aim at the work until the second strike. Direct repairs with planks still work.

**Leaks and repairs.** Hits on a brig, coaster or drakkar can leave charred holes. Repeated hits in one spot widen the breach. Small, medium and large breaches fill 2%, 4% and 6% of the hold per second and require one, two or three planks respectively. Taking on water slows the ship. At 100% the ship starts to sink. Seal all waterline leaks within 16 seconds to save it. Right-click the hull near a breach with planks in hand. Each click uses one plank and reduces the leak. The broken fibres and the slightly lighter patches match the vessel’s timber regardless of the plank used. Water drains gradually once the last leak is sealed. After 10 dry seconds the scorch marks clear. The hull recovers five percentage points per second and the repairs blend into the hull after 30 dry seconds. Fresh damage restarts the timer. Only time in ticking chunks counts.

**Respawning.** Enable respawn at the death point for passengers who should return to a moving vessel. If the ship is still loaded and has room, the NPC rejoins it. Fixed spawn points keep their original coordinates.

In Creative, editors can Shift-right-click a board to set the quest pool, chances, number of papers, refill interval and whether jobs are shared. In Survival, right-click a posted note to take the job or Shift-right-click to preview it. Right-click the copy in your hand to read it. The letter and journal show where to turn in the job. Right-click the wooden frame for board returns.

In **V → Ship**, choose **Follow me by water** for a single captain following a player without a flagship. To send a captain from shore, open the YBLK NPC **V → Harbour office** menu after assigning a captain. Pick a captain within 64 blocks and enter water coordinates or choose a dock. Choose whether the crew stays aboard or disembarks. Dispatching a ship removes it from its formation. Hired crew only go ashore when there is room on dry ground.

### Optional integrations

**JEI** shows shipyard plans. **Jade** adds compartment tooltips on Forge. **Aquaculture 2**, **Tide**, **Upgrade Aquatic** and **Hybrid Aquatic** add compatible catches where available for your loader. **Physics Mod** can move ships with its ocean waves.

## Build from source

For Minecraft 1.20.1, use JDK 17. Run the Gradle wrapper for each loader from the repository root.

```sh
./forge/gradlew -p forge build
./fabric/gradlew -p fabric build
python qa/check_release.py
```

On Windows use `forge\gradlew.bat` and `fabric\gradlew.bat`. The builds go to `forge/build/libs/` and `fabric/build/libs/`. The Python check reads both JARs and validates their packaged assets, translations and loader metadata.

For Minecraft 1.21.1, use JDK 21 and run `./gradlew build` inside `mc1211/neoforge` or `mc1211/fabric`.

For the paired captain GameTest, build both YBLK NPC projects first. Set `NPC` to the NPC checkout. Each run uses a separate world under its loader’s build directory.

```sh
./forge/gradlew -p forge runGameTestServer "-PcaptainNpc=$NPC"
./fabric/gradlew -p fabric runGameTestServer "-PcaptainNpc=$NPC"
```

## Support and credits

[Report a bug](https://github.com/yab1oko/YBLK-Ships/issues) with your loader, mod version and steps to reproduce it, or join [yab1oko mods on Discord](https://discord.gg/tXMBWwSuRp).

[MIT license](common/src/main/resources/LICENSE.txt) · [Contributors and translators](common/src/main/resources/NOTICE.txt)
