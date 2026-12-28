# Starling: flight and laser on the client

## Where things are
- `client/flight/FlightControl`: V, all movement, `mode(player)` = how somebody flies. Ask that and not `FormState.flight()`: for the own player it is right in the same tick.
- `client/flight/FlightView`: camera roll, wider view, thrusters and wind of every player. `pace()` = own blocks per second.
- `client/ability/CutterBeam`: R, `on(player)`, target, sparks, hum. `CutterDrawing`: the boxes. `java tools/CutterArt.java` paints the texture.
- `client/flight/FlightSynth`: all sounds of the flight, worked out while they are heard, so the loops have no seam. The files named in `sounds.json` are only stand-ins that
  the sound engine wants to find; `getStream` never opens them. Volume and fading: `FlightView.Drone`.
- `client/hud/FlightHud`: time and speed beside the power number (`beside`, called by `TechPanel` and `PlainPanel`), beeps. Nothing is written below the crosshair any more: low power and power cut stand in the panel. `TechPanel.Look`: the colours of each suit. `bash tools/hud_art.sh` paints both.

## Movement
- `MovementInputUpdateEvent` is fired inside the tick, after the keys were read and before anything moves. There the speed of this very tick is set.
- Vanilla adds something for W A S D, jump and sneak afterwards. `FlightControl.added` takes exactly that off first, so 20 blocks per second are 20, and the saved fly speed is never touched.
- What walls held back is seen from the way really made since the last tick. Blows are what changed the speed between two ticks.
- Vanilla ends a flight in the tick that touches the ground, so the jump start leaves the ground first and switches flying on one tick later. Out of a fall it also waits a tick:
  the server refuses LAUNCH from someone who is already flying.
- Turning: 9 degrees a tick, 5 while boosting (curves of 6 and 21 blocks). Sprinting works hungry, because vanilla lets everybody sprint who may fly.
- The camera rolls to the right for a positive value (`ComputeCameraAngles.setRoll`).

## Laser
- `Cutter.aim` runs once a tick for the target. Each frame only looks where the line from the interpolated eye ends, or the spot trembles on the wall in flight.
- The own beam is seen at once. It goes out if the server ends it, or has not agreed after 40 ticks.
- The key must be pressed again after a boost, open vents, no power, and any screen.
- Texture: 4 tiles in violet, below them the same in grey, which a painted suit tints with its lamp colour.
- `CutterDrawing.Pen` works with plain numbers: a beam is up to some 200 boxes in every frame.

## Look at it
`bash photo.sh starlingFlight 240` (100 s, measures speeds and prices), `bash photo.sh cutter 240`, `bash lan.sh lanStarling lanStarlingGuest`.

## Fixed after the review
- The laser is never switched off on the client without telling the server (`CutterBeam.tick`). The server's last word can still be about the press before this one; its laser went on burning after a quick double press.
- `FlightControl.mode` calls it a power cut only if the server said just before that this player flies with the suit. Spectators and people who fly by other means were pushed down.
- `photo.sh starlingFlight`, `cutter`, `starlingCall`: if another window takes the keyboard, `Keys` lets go of R and V on purpose, and a check such as "boosts" can fail.
