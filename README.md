<p align="center">
  <img src="common/src/main/resources/icon.png" width="112" alt="YBLK Ships">
</p>

<h1 align="center">YBLK Ships</h1>

<p align="center">
  Build your ship plank by plank. Take the helm or walk the deck while a friend steers.
</p>

<p align="center">
  <strong>Minecraft Java 1.20.1</strong> · Forge &amp; Fabric · Client &amp; Server<br>
  <a href="https://github.com/yab1oko/YBLK-Ships/releases/tag/v1.0"><strong>Download 1.0</strong></a> ·
  <a href="README.ru.md">По-русски</a> ·
  <a href="https://discord.gg/tXMBWwSuRp">Discord</a>
</p>

![A brig with turquoise sails passing the lighthouse at sunset](docs/images/01-brig.jpg)

## Installation

Choose the file for your loader. Use **Java 17** and install the same mod version in the `mods` folder on the client and server.

| Loader for Minecraft 1.20.1 | Download | Required mods |
| --- | --- | --- |
| Forge 47.1.3+ | [YBLK Ships 1.0 for Forge](https://github.com/yab1oko/YBLK-Ships/releases/download/v1.0/yblk_ships-forge-1.20.1-1.0.jar) | None |
| Fabric Loader 0.16.9+ | [YBLK Ships 1.0 for Fabric](https://github.com/yab1oko/YBLK-Ships/releases/download/v1.0/yblk_ships-fabric-1.20.1-1.0.jar) | [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |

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

### Optional integrations

**JEI** shows shipyard plans. **Jade** adds compartment tooltips on Forge. **Aquaculture 2**, **Tide**, **Upgrade Aquatic** and **Hybrid Aquatic** add compatible catches where available for your loader. **Physics Mod** can move ships with its ocean waves.

## Build from source

Use JDK 17. Run the Gradle wrapper for each loader from the repository root.

```sh
./forge/gradlew -p forge build
./fabric/gradlew -p fabric build
python qa/check_release.py
```

On Windows use `forge\gradlew.bat` and `fabric\gradlew.bat`. The builds go to `forge/build/libs/` and `fabric/build/libs/`. The Python check reads both JARs and validates their packaged assets, translations and loader metadata.

## Support and credits

[Report a bug](https://github.com/yab1oko/YBLK-Ships/issues) with your loader, mod version and steps to reproduce it, or join [yab1oko mods on Discord](https://discord.gg/tXMBWwSuRp).

[MIT license](common/src/main/resources/LICENSE.txt) · [Contributors and translators](common/src/main/resources/NOTICE.txt)
