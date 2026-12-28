# Abilities

## Where things are
- `ability/Abilities`: all numbers of section 11.6, ids of the cooldowns, `available` (right form, ready), `affordable`, `usable` (both, and no cooldown).
- `ability/Aim`: rays, half circle, "from behind", leap speed. The same code on both sides, so the client shows at once what the server will say.
- `ability/AbilityServer`: decides cost, heat, cooldown, range, sight, damage. `lance`, `leap`, `lash`, `pounce`, `tendril`, `echo` return false when refused.
- `ability/Motion`: what a player is in the middle of. An attachment that is neither saved nor sent.
- `ability/AbilityPayloads`: `Use` to the server (a wish, the look, a number), `Show` and `Reveal` back.
- `client/ability/AbilityClient`: keys, prediction, all movement. `key(Key, down, sneaking)` once per change, `charge(Key)` 0..1.
- `client/ability/AbilityEffects`: sounds and particles; `Acting`: what each player is seen doing; `AbilityDrawing`, `Strokes`, `Glow`: whips, cords, rings; `RepulsorDrawing`: the arc lance, see repulsor.md;
  `AbilityPoses`: bodies and the first person hand; `Echolocation`: outlines.
- `ability/Howl`: the blast, Resonance, Hush. `mixin/VibrationMixin` asks `Howl.hushed` for every vibration.
- `ability/Brood` and `ability/Broodling`: the creatures of the Brood: calling, whom they may hurt, when they go. `client/ability/BroodRenderer` draws them, `bash tools/brood_art.sh` paints them.
- `client/hud/StrandHud`: the Howler's ring and corners, the Brood's row of creatures, the Grappler's four claws and what they hold.
- `ability/Tentacles`: numbers of the Grappler, who may be grabbed, where there is a grip. Both sides ask it. `ability/Grapple`: the server's part (strike, slams, grab, throw, climbing). `ability/FarHands`: far blocks, Fetch, Four Hands, the next stack.
- `client/ability/GrappleControl`: the keys of the Grappler and its climbing.
- `bash tools/ability.sh` paints the textures. They are white or grey where the genome colour goes.

## Decisions
- The beam is white and amber like the lights of the suit. A charge that cannot be paid becomes a normal shot.
- A tap shoots when the key comes up. A charge counts if the server saw the key down for 16 of the 20 ticks, because packets bunch up.
- A whip hits over 4 ticks, from right to left, when it comes past. Thrown things go the way the whip goes.
- Pounce hurts on contact, not when it starts. It ends at the first creature or after 5 ticks. "Behind" means the target's head looks away by 60 degrees or less.
- A tendril into the air costs nothing. Up to 40 max health a creature flies to you, for at most 40 ticks; else you go to it. Hanging on a grip is free.
- A leap needs ground under the feet within the last 4 ticks.
- Night vision (`NightVision`) is free, for every tech suit with power, and exists only on the client, so milk and saved games have nothing to do with it. On at light 5, off at light 9,
  faded by `GameRendererMixin`.
- Lance: vibration of a shot. Whip, pounce, tendril and echo: "entity action", which sneaking does not hide. A Stalker's steps make none.
- A blast starts by a tap and goes off by itself. The server checks that the charge really took that long, less 4 ticks. It is paid when it goes off.
- Resonance only jumps to enemies: monsters, or whatever is after the player. Cows and villagers beside a fight stay unhurt.
- The Brood's creatures are never saved (`noSave`) and know their player only as an object on the server. They look every tick whether they may stay, and `Brood.tick` looks for those in chunks that do not tick.
- What they may hurt is asked in one place, `Brood.mayHurt`, for blows, arrows, bursts and thorns alike: other players only while they and the owner fight.
- A Behemoth does not count towards the limit; there is one at most.
- Own pets are passed by; other people's are not. Teams and the PvP rule count as for a sword.
- `lessFlashing` keeps the arcs of the beam still and dims the flashes.

## Grappler
- The player's own game climbs. The server looks for the grips itself (`Tentacles.canHang`) and allows the movement with `carry`; without grips it says no and the climb ends.
- Grips need two walls or ceilings at least 0.55 blocks apart. Close to a wall most rays end at the same spot, so `WAYS` has steep ones too.
- They act only while `GrappleControl.engaged`: a double tap of jump, read from the key itself in `listen`. `swallow` hides the second tap from the game, so no elytra opens. Who `mayFly` needs Sneak too. Only this client knows it; the server still checks every grip. Water, lava, riding, flying, gliding, sleeping and death end it.
- Walking on them is mode 3 (`Grapple.STRIDE`). `Tentacles.floor` evens steps out to a slope and bridges gaps. The server allows it only as far above ground as they reach (`canStride`) and not out of a hard fall, so it is neither flight nor a parachute. `GrappleControl` keeps one speed for ground, wall and ceiling; that is what makes the change smooth. What lies below is picked up by `Grapple.gather`.
- A held creature is moved in `EntityTickEvent.Post`, after its own AI. A held player is only sent a speed: their own game moves them.
- Held and thrown creatures are attachments that are not saved. Death, logout, another dimension, retracting and unloading let go.
- Mobs with `NoAI` cannot be grabbed: nothing would make them fall again.
- The cooldown of the grab begins when it lets go (`Forms.spend` pays without one).
- A ground slam hits `Tentacles.FALLS` ticks after the key, when the claws arrive.
- Far blocks are vanilla's reach made longer (`FormAttributes`), so claims and tool rules apply by themselves. Weapons keep their reach.

## Learned about this version
- `RenderTypes.lightning()` writes depth: a bright core cuts holes into the glow around it. `Glow` has its own pipeline, same shader, no depth writing, no culling.
  A pipeline must be registered in `RegisterRenderPipelinesEvent`, with `RenderPassLayouts.COLOR_DEPTH`.
- `SubmitCustomGeometryEvent` comes after the players were submitted, so a layer can report where the posed hand is, and the beam starts there in the same frame.
- `RenderHandEvent` gets one pose stack for both hands and nobody resets it: undo your changes when the off hand comes.
- The first person hand is drawn with a view of 70 degrees, the world with the player's own. Scale x and y by the ratio of the tangents to meet it.
- The first person hand also uses the avatar render state: a swing set there moves it. Skip your state changes in first person.
- `swimAmount` between 0 and 1 leans the whole body forward, on land too. At `walkAnimationPos` 25.99 both arms reach ahead.
- The server allows about 10 blocks per tick before "moved too quickly", so nothing here needs a teleport. `applyPostImpulseGraceTime` covers the rest.
- NoAI mobs do not move by velocity. For something to be pulled, use a mob with speed 0.
- In `PlayerTickEvent.Pre` on the server `onGround()` is what the client said. Later in the tick it is not.
- Sending a payload to a mock player throws; ask `connection.hasChannel(type)` first. `ReportedException: Ticking player` hides the real cause in `getCause()`.
- Several mock players at one spot hit each other. The test box has a lid, so a line straight up meets a block.

## Needs
- `META-INF/enumextensions.json` and `FormPoses`: one more arm pose, for a one-armed aim and a whip arm. Until then vanilla's bow and horn poses are used.

## Slow servers and long fights (Howler, Brood)
- The client counts the charge in its own ticks. A blast that reaches the server too early is kept in `Motion.blastDue` and goes off when the server has counted far enough.
- `Motion.foes` remembers players in a fight for 10 s. Vanilla's "last hurt by" holds one name only, and a creature or a zombie takes that place at once.
- `Show(HUSH)` carries its length; 0 means it ended early.
- The ender dragon is not pickable and its parts are not living: `Aim.dragons`.
