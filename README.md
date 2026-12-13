# Hanging Bridges

Rope bridges that really hang. Mark the block at each end with a wooden shovel and a ghost plan
shows the deck: which slab or block goes in every column so the bridge sags in a smooth curve, even
between ends at different heights. Then make it hang lower or higher, slide its lowest point, make
it as wide as you like and pick its block from an on-screen panel, and send it to Litematica.

Building a hanging bridge by eye is hard: drop too fast and it looks like a ramp, too slow and it
looks flat, and with one end higher than the other the lowest point is never where you expect.
Let the plan do the maths and just follow it.

Fabric mod for Minecraft 26.3. Client only: works on any server.

## How to use
The bridge tool is a **wooden shovel** in your main hand. The bottom-left corner shows its mode;
**Ctrl + scroll** changes it.
1. **Mark start:** right-click the block at one end of the bridge.
2. **Mark end:** right-click the block on the other side, in a straight line (same X or same Z).
   The plan appears: a white outline for each slab (in the lower or upper half of its block) and
   green for the two ends. The plan never asks for a jump: you can always walk across.
3. **Modify:** right-click to open the edit panel. The game keeps running and the plan stays in
   view, so every click shows its result:
   - **↑ / ↓** make it hang higher or lower, **← / →** slide its lowest point along the bridge
     (the arrow keys do the same). They stop just before the deck would need a jump.
   - **Left − +** and **Right − +** add or remove rows on that side of the marked line, as seen on
     screen, with no limit.
   - The list picks the block: every slab that has a matching full block. Type to search.
   - With [Litematica](https://modrinth.com/mod/litematica) installed, **Save and place** saves the
     bridge in Litematica's schematics folder and places it right where it goes.
   - Right-click outside the panel, Escape or "Done" closes it.
4. Build along the outlines. A key to clear the plan can be bound in Controls.

While the shovel is in hand its right-click (making paths) does nothing; left-click still works.

## Limits
- Straight bridges only, up to 128 blocks long and 64 blocks of height between the ends.
- Since slabs only step half a block, a bridge sinks at most about a fifth of its length
  (5 blocks on a 24-block bridge, 10.5 on a 48-block one).
- The plan lives on your screen only and is forgotten when you leave the world.

## License
MIT
