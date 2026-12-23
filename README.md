# Hanging Bridges

<img src="https://cdn.modrinth.com/data/cached_images/41a9831b8bbd7e048a1623ded10d9efce4a14b96.png" alt="Vanilla Friendly: no new blocks or items, made to feel like vanilla, quality of life first" width="720">

<img src="https://raw.githubusercontent.com/JahelCuadrado/hanging-bridges/main/docs/media/mark-the-ends.webp" alt="Mark the start and the end: the mod works out the shape" width="100%">

**Mark the start and the end: the mod works out the shape**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/hanging-bridges/main/docs/media/bridge-types.webp" alt="Pick a bridge type: hanging, humpback or arch" width="100%">

**Pick a bridge type: hanging, humpback or arch**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/hanging-bridges/main/docs/media/shape-it.webp" alt="Shape it: lower it, slide its lowest point, add rows" width="100%">

**Shape it: lower it, slide its lowest point, add rows**

<br>

<img src="https://raw.githubusercontent.com/JahelCuadrado/hanging-bridges/main/docs/media/litematica.webp" alt="Save it as a Litematica schematic, placed right where it goes" width="100%">

**Save it as a Litematica schematic, placed right where it goes**

<br>

Plan bridges that look right: hanging rope bridges, humpbacks and stone arches. Mark the block at
each end with a wooden shovel and a ghost plan shows the deck, which slab, stair or block goes in
every column, even between ends at different heights or on a diagonal. Shape it from an on-screen
panel, pick its block and send it to Litematica.

Building a bridge by eye is hard: drop too fast and it looks like a ramp, too slow and it looks
flat, and with one end higher than the other the lowest point is never where you expect. Let the
plan do the maths and just follow it.

## How to use
The bridge tool is a **wooden shovel** in your main hand. The bottom-left corner shows its mode;
**Ctrl + scroll** changes it.
1. **Mark start:** right-click the block at one end of the bridge.
2. **Mark end:** right-click the block on the other side, in any direction (diagonals too: the
   deck steps sideways and every piece touches the next by a side). The plan appears: a white outline for each slab (in the lower or upper half of its block) and
   green for the two ends. The plan never asks for a jump: you can always walk across.
3. **Modify:** right-click to open the edit panel. The game keeps running and the plan stays in
   view, so every click shows its result:
   - **Type** switches between a **hanging** deck, a **humpback** one, which arches over the
     gap instead of sagging into it, and an **arch**: a straight deck (a ramp when the ends differ
     in height) on solid fill that rests on a stone-bridge arch, drawn in blue.
   - **↑ / ↓** raise or lower its middle, **← / →** slide its lowest point (or its peak) along the
     bridge (the arrow keys do the same). Where slabs alone would need a jump, stairs take over (if
     the block has stairs), so the bridge can hang much deeper; ↓ stops where the deck would stop
     being one smooth curve. On an arch, ↑ / ↓ make the arch shallower or deeper, ← / → slide its
     crown, and **Curve − +** bends the deck up.
   - **Left − +** and **Right − +** add or remove rows on that side of the marked line, as seen on
     screen, with no limit.
   - The list picks the block: every slab that has a matching full block. Type to search.
   - With [Litematica](https://modrinth.com/mod/litematica) installed, **Save and place** saves the
     bridge in Litematica's schematics folder and places it right where it goes.
   - **Remove bridge** clears the plan; right-click outside the panel, Escape or "Done" closes it.
4. Build along the outlines. A key to clear the plan can be bound in Controls.

While the shovel is in hand its right-click (making paths) does nothing; left-click still works.

## Features
- **Three kinds of bridge:** a rope bridge that hangs, a humpback that arches over the gap, and a
  stone-bridge arch with a solid fill under its deck.
- **Ghost plan:** an outline for every piece, so you only have to follow it.
- **Always walkable:** the plan never asks for a jump. Where it gets steep, stairs take over, so a
  bridge can hang twice as deep as with slabs alone.
- **Any direction:** straight or diagonal at any angle; the deck steps sideways so every piece
  touches the next and you still walk straight across.
- **Edit panel that keeps the game running:** make it hang lower or higher, slide its lowest point,
  curve an arch's deck, and watch the plan change behind the panel.
- **Any width and any block:** add rows on either side and pick the deck's block from a searchable
  list.
- **Litematica:** "Save and place" saves the bridge as a schematic and places it right where it goes.
- **Lightweight:** client only, works on any server; drawing the plan costs a few microseconds a frame.

## Good to know
- **Beta:** please report anything odd on GitHub.
- Up to 128 blocks long (measured straight across).
- Languages: English and Español (España).

## Requirements
Minecraft 26.3 or 26.4 · Fabric Loader 0.19.5+ (0.20.1+ on 26.4) · Fabric API · Java 25. Litematica optional.

## Limits
- Up to 128 blocks long (measured straight across, diagonals too) and 64 blocks of height between
  the ends.
- A hanging bridge stays one smooth curve: with slabs it sinks at most an eighth of its length
  (6 blocks on a 48-block one); with stairs, a quarter (12 blocks).
- The plan lives on your screen only and is forgotten when you leave the world.

## License
MIT

---

<a href="https://ko-fi.com/jahelcuadrado"><img src="https://raw.githubusercontent.com/JahelCuadrado/hanging-bridges/main/docs/media/link-ko-fi.png" alt="Support me on Ko-fi" width="172"></a>
<a href="https://github.com/JahelCuadrado"><img src="https://raw.githubusercontent.com/JahelCuadrado/hanging-bridges/main/docs/media/link-github.png" alt="GitHub" width="172"></a>
<a href="https://github.com/JahelCuadrado/hanging-bridges/issues"><img src="https://raw.githubusercontent.com/JahelCuadrado/hanging-bridges/main/docs/media/link-report-bug.png" alt="Report a bug" width="172"></a>
<a href="https://modrinth.com/user/Einstein"><img src="https://raw.githubusercontent.com/JahelCuadrado/hanging-bridges/main/docs/media/link-more-mods.png" alt="More mods" width="172"></a>

## More mods by JahelCuadrado

| | |
|:-:|:--|
| <a href="https://modrinth.com/mod/ghast-glide"><img src="https://cdn.modrinth.com/data/vWgmebD2/7a9070ab014571a430a2fabcb903c11bb52b78e5.png" alt="Ghast Glide" width="64"></a> | **[Ghast Glide](https://modrinth.com/mod/ghast-glide)**<br>The Happy Ghast as it always should have been: smooth creative-style flight, even through blocks while you build. |
| <a href="https://modrinth.com/mod/shulker-toolkit"><img src="https://cdn.modrinth.com/data/Ee5CCEtH/b5e8c628a39484c37c658477d9d620ee83be5187.png" alt="Shulker Toolkit" width="64"></a> | **[Shulker Toolkit](https://modrinth.com/mod/shulker-toolkit)**<br>Live out of shulker boxes: see inside them, move items in and out, craft and refill without placing them. |
| <a href="https://modrinth.com/mod/handy-tables"><img src="https://cdn.modrinth.com/data/LMvcJYaa/b3a928a44dac22e5bc84b559b0ae18cf77edb860.png" alt="Handy Tables" width="64"></a> | **[Handy Tables](https://modrinth.com/mod/handy-tables)**<br>Open your crafting table, stonecutter, loom, anvil and more straight from your inventory. |
