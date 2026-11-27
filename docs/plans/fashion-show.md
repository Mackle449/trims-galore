# Fashion show + YouTube showcase (user, 2026-11-26; unscheduled)

## Fashion show
Friends design their own trims (station designs, tuner dusts) and show them off in a multiplayer event.
Decision (user, 2026-11-26): nothing extra; played in an ordinary world with the mod as is. Ideas kept for later:
- Venue: a premade runway world/structure (catwalk, audience seats, lighting, backstage armor stands) shipped as a
  datapack or save, like the workshop world.
- Rules/rounds: themes per round, time limit, materials (creative vs survival budget), one outfit per player.
- Judging: audience vote (command or item ballot, one vote each, no self-votes), live tally/reveal, winner title or
  trophy item; or host judges.
- Show tools: spotlight/stage effects, walk order queue, nameplate showing the designer + dust/design names.
- Multiplayer readiness: dedicated server or LAN host test, designs/dusts sync to all clients.

## YouTube trailer / showcase
- Shots: every style (incl. special), the tuner and station in use, mortar grinding, journal, the fashion show.
- Capture help: a clean showcase world (armor stand gallery per style), commands to pose/spin armor stands,
  hide HUD (F1), effects on, fixed time/weather; maybe a camera-path helper (or an existing replay mod).
- Use the fashion show footage as the trailer's finale.

## Trailer research (2026-11-26; from video metadata/descriptions, not watched)
- Length: main trailer 60-120 s + 15-30 s single-feature teasers (Create's 25 s Clipboard teaser ~100k views).
- Shot list (~90 s): hook <3 s (vanilla trim ignites into lava on a beat); styles montage with orbit shots + short
  text tags; before/after wipe; make-your-own (tuner live, station draw sped up, mortar, journal; big GUI scale);
  fashion show runway finale; end card (Fabric version, Modrinth/CurseForge).
- Tools: Flashback (Fabric, keyframed camera) or ReplayMod; OBS for GUI; CC-BY or credited music.
- Caveats: Iris shader packs draw vanilla's portal for Voided and may break custom pipelines -> test every style
  under Iris or film without shaders; journal animates on wall-clock time (won't match replays); Voided pause clock
  under replay unchecked -> 2-minute test recording before the shoot.
- Examples: Supplementaries pirate trailer, Create Coasters (1:31), Simply Swords, Wilder Wild, Mojang drop trailers.

## Open questions
- Trailer: research existing trailers of similar-size mods first (user, 2026-11-26), then plan shots and tools.

## Reference breakdowns (frames only, no audio; 2026-11-26)
- Create: Coasters (91 s, 28 shots, avg 3.3 s): ~8.7 s black logo intro + title text, then a fast world flyover
  (1-1.6 s shots), building/tool demo first-person with HUD and on-screen hints (2-3 s), ride POV shots, extra
  features (balloons, claw machine) late, a big title card at 66 s ("Early Access Now!") over the world, 15 s
  Ko-fi/support outro aerial. Vanilla look, no shaders. Lesson: lead with the spectacle, show the real UI, 1-3 s cuts.
- Create Clipboard teaser (25 s, 6 shots): one feature in ~13 s (in-world -> GUI close-up -> use with on-screen
  hint text -> GUI again), then a 12 s logo/end card. Dim interior lighting; GUI fills the frame. Lesson: one
  feature, three angles, then the logo.
- Supplementaries pirate trailer (5:53, ~36 hard cuts but long continuous takes up to 90 s): no logo first; opens on a
  pirate town establishing shot, then a story with actors (pirates raid a town, heist through a dungeon, throne room,
  escape by boat) where every mod item appears as a story prop (cannons, items, traps, decorations) instead of being
  presented. Fast 1-2 s cuts in the action opening, then long tracking shots following the actors; dark interiors;
  ends with a castle wide shot, "And thank you, viewer.", outtakes, and a Bedrock add-on card. Lesson: a story makes
  features feel natural, but needs actors, builds and ~6 min; our fashion show is a ready-made story.
- Mojang "The Garden Awakens" (43 s, 14 shots, avg 3 s): a pre-rendered cinematic (animated faces/eyes; "Cinematic
  trailer" disclaimer), not in-game footage. One mood (dark pale garden, glowing eyeblossoms), a tiny story (players
  sneak, creaking chases, chicken gag, fall into a bright punchline cut), shallow focus, close-ups on faces and the
  new block; no text until an 11 s logo end card ("Expect the unexpected"). Lesson: one mood, one joke, glow in the
  dark sells light effects; we'd copy the mood/pacing in-game, not the animation.
- Functional Trims showcase (4:00, 80 shots, avg 3 s; a YouTuber covering two trim mods, not an official trailer):
  hook = the problem ("trims literally have no purpose") over a lone trimmed player; burned-in bold captions on every
  line (voiceover); mod title cards (CurseForge-style card); trim->effect lookup tables as overlays; side-by-side
  speed tests with timers; meme inserts; ends with combat (warden fight). Shaders throughout (Complementary-like).
  Lesson: trim mods get covered as "what does each trim do"; our pitch is the look, so show it, and give showcasers a
  clear list of styles/features (description + a style chart image) they can reuse.
