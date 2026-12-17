"""Check packaged translations, test isolation and Forge channel directions."""
from pathlib import Path
import json
import re
from zipfile import ZipFile
from check_fleet import check_fleet

ROOT = Path(__file__).resolve().parents[1]
VERSION = json.loads((ROOT / "fabric/src/main/resources/fabric.mod.json").read_bytes())["version"]


def placeholders(text):
    return sorted(re.findall(r"%(?:\d+\$)?[sd%]", text))


def check_resources(archive):
    """Check resources as packaged, including virtual sprites cut from another texture."""
    root = "assets/yblk_ships/"
    names = set(archive.namelist())
    sprites = set()
    atlas = json.loads(archive.read("assets/minecraft/atlases/blocks.json"))
    for source in atlas["sources"]:
        if source["type"] not in ("minecraft:single", "minecraft:unstitch"):
            continue
        resource = source["resource"]
        if resource.startswith("yblk_ships:"):
            assert root + "textures/" + resource.split(":")[1] + ".png" in names, resource
        for region in source.get("regions", []):
            sprites.add(region["sprite"])

    def unique(pairs):
        obj = dict(pairs)
        assert len(obj) == len(pairs), f"Duplicate JSON key in {name}"
        return obj

    for name in sorted(names):
        if not name.endswith(".json") or not name.startswith((root, "data/yblk_ships/")):
            continue
        model = json.loads(archive.read(name), object_pairs_hook=unique)
        if not name.startswith(root + "models/"):
            continue
        parent = model.get("parent", "")
        if parent.startswith("yblk_ships:"):
            assert root + "models/" + parent.split(":")[1] + ".json" in names, (name, parent)
        for texture in model.get("textures", {}).values():
            if texture.startswith("yblk_ships:") and texture not in sprites:
                assert root + "textures/" + texture.split(":")[1] + ".png" in names, (name, texture)


def check_shipyard_items(archive):
    root = "assets/yblk_ships/"

    def model(name):
        return json.loads(archive.read(root + "models/item/" + name + ".json"))

    for item, sprite in (("icon/oar", "oar"), ("cleat", "cleat"), ("oarlock", "oarlock"),
                         ("icon/anchor", "anchor"), ("ship_wheel", "helm"), ("cannonball", "cannonball")):
        assert model(item)["textures"]["layer0"] == "yblk_ships:item/" + sprite, item
        archive.getinfo(root + "textures/item/" + sprite + ".png")

    # Keep the on-deck models separate from their inventory icons.
    for name in ("anchor", "ship_wheel"):
        for override in model(name)["overrides"]:
            path = override["model"].split(":", 1)[1]
            archive.getinfo(root + "models/" + path + ".json")

    hammer = model("shipwright_hammer")
    assert hammer["textures"]["hammer"] == "yblk_ships:item/shipwright_hammer"
    archive.getinfo(root + "textures/item/shipwright_hammer.png")
    assert hammer["elements"]
    for element in hammer["elements"]:
        for face in element["faces"].values():
            assert face["texture"] == "#hammer" and all(0 <= uv <= 16 for uv in face["uv"]), face
            # The hologram uses the unculled quads from the inventory model.
            assert "cullface" not in face


def check_archive(loader):
    path = ROOT / loader / "build/libs" / f"yblk_ships-{loader}-1.20.1-{VERSION}.jar"
    with ZipFile(path) as archive:
        assert archive.testzip() is None, path
        assert not any("/gametest/" in n or n.endswith(("/water_test.nbt","/harbour.nbt")) for n in archive.namelist())
        for ship_class in ("CaptainApi", "CaptainHelm", "FleetCourse"):
            archive.getinfo(f"com/yab1oko/yblkships/drakkar/{ship_class}.class")
        paired = {"CaptainTests", "CaptainVoyages", "FleetPassage", "MixedFleet", "FleetRun", "FleetFilm", "PortTrials", "EncounterTrial", "PortFilm",
                  "DeckOrdersTrial", "CrossingFilm", "FilmClock"}
        assert not any(Path(n).stem.split("$")[0] in paired for n in archive.namelist())
        check_resources(archive)
        check_shipyard_items(archive)
        check_fleet(archive)
        advancements = {Path(n).stem for n in archive.namelist()
                        if n.startswith("data/yblk_ships/advancements/") and n.count("/") == 3 and n.endswith(".json")}
        assert advancements == {"under_sail", "colours", "net"}, advancements
        assert not any(n.endswith(("/PhotoTest.class", "/HintStudy.class", "/ForgeProbe.class", "/FabricProbe.class", "/Transit.class")) for n in archive.namelist())
        assert b"BLADE " not in archive.read("com/yab1oko/yblkships/client/OarRipples.class")
        # Server GameTests never load the renderer. Both loaders ship manual
        # refmaps, so check the client hooks against the packaged classes too.
        mixins = json.loads(archive.read("yblk_ships.deck.mixins.json" if loader == "fabric" else "yblk_ships.mixins.json"))
        refmap = json.loads(archive.read(mixins["refmap"]))
        if loader == "fabric":
            entry = "com/yab1oko/yblkships/mixins/deck/HullBlast"
            assert "HullBlast" in mixins["mixins"]
            assert refmap["mappings"][entry]["explode"] == "Lnet/minecraft/class_1927;method_8348()V"
            assert refmap["data"]["named:intermediary"][entry] == refmap["mappings"][entry]
            assert b"method_46406" in archive.read(entry + ".class")
        for short, required in (("CrewHands", ("render(",)), ("DeckStride", ("calculateEntityAnimation",)), ("DeckStance", ("render(", ";setupAnim("))):
            entry = "com/yab1oko/yblkships/mixins/deck/" + short
            assert entry.replace("/", ".").removeprefix(mixins["package"] + ".") in mixins["client"], entry
            mappings = refmap["mappings"][entry]
            bytecode = archive.read(entry + ".class")
            for target in required:
                assert any(target in key and key.encode() in bytecode for key in mappings), (entry, target)
            assert all(data.get(entry) == mappings for data in refmap["data"].values()), entry
        root = "assets/yblk_ships/"
        sounds = json.loads(archive.read(root + "sounds.json"))
        assert "yblk_ships:ship/rope2" not in sounds["ship.rope"]["sounds"]
        assert len(sounds["ship.wind"]["sounds"]) == 2
        for voice in ["lap", "canvas", "rope", "creak"]:
            variants = sounds["ship." + voice]["sounds"]
            assert len(set(variants)) >= 2
            for key in variants:
                audio = archive.read(root + "sounds/" + key.split(":")[1] + ".ogg")
                assert audio.startswith(b"OggS") and b"\x01vorbis\x00\x00\x00\x00\x01" in audio[:80], key
        assert b"CC0" in archive.read(root + "sounds/ship/credits.txt")
        obsolete = {
            "data/yblk_ships/dimension/cabins.json",
            "assets/yblk_ships/textures/gui/icons/compartment_icons.png",
            "assets/yblk_ships/textures/gui/icons/sailing_icons.png",
            "assets/yblk_ships/textures/gui/icons/speedometer_icons.png",
        }
        leaked = obsolete.intersection(archive.namelist())
        assert not leaked, (path, leaked)
        assert "data/yblk_ships/recipes/shipyard.json" not in archive.namelist(), "Test recipe leaked into release"
        for name in archive.namelist():
            if name == "NOTICE.txt" or name.endswith((".png", ".ogg")):
                continue
            assert not re.search(rb"aleki|nifty[ _-]*ships|firma: civilization", name.encode() + archive.read(name), re.I), name
        assert "LICENSE.txt" in archive.namelist() and "NOTICE.txt" in archive.namelist()
        if loader == "fabric":
            meta = json.loads(archive.read("fabric.mod.json"))
            assert meta["version"] == VERSION
            assert "fabric-gametest" not in meta["entrypoints"]
            assert not any(n.endswith("Tests.class") for n in archive.namelist())
        else:
            assert f"Implementation-Version: {VERSION}" in archive.read("META-INF/MANIFEST.MF").decode()
        languages = {Path(name).stem: json.loads(archive.read(name)) for name in archive.namelist()
                     if name.startswith("assets/yblk_ships/lang/") and name.endswith(".json")}
        assert {"en_us", "ru_ru", "pl_pl", "cs_cz"} <= languages.keys()
        for locale, strings in languages.items():
            for key, value in languages["en_us"].items():
                assert strings.get(key, "").strip(), (locale, key)
                assert placeholders(value) == placeholders(strings[key]), (locale, key)
        print(loader, VERSION, len(languages), "languages checked")


def check_directions():
    source = ROOT / "forge/src/main/java/com/yab1oko/yblkships/network/PacketHandler.java"
    calls = re.findall(r"CHANNEL\.messageBuilder\(([^)]+)\)", source.read_text(encoding="utf-8"))
    assert calls, "No registrations found"
    for call in calls:
        name = call.split(".class")[0]
        direction = "CLIENT" if name.startswith("Client") or name in {"DeckPose", "Haul", "WindUpdate"} else "SERVER"
        assert call.strip().endswith("NetworkDirection.PLAY_TO_" + direction), call
    print(len(calls), "Forge packet directions checked")


if __name__ == "__main__":
    check_directions()
    for loader in ("fabric", "forge"):
        check_archive(loader)
