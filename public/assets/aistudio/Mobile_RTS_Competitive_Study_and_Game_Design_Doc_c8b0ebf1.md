# Mobile RTS: Competitive Study and Game Design Doc

Dec 7, 2026 · @Remix

## Summary

The four games share one formula: a Total Annihilation or Command & Conquer style base-builder with factories, tech tiers and large armies, controlled through touch shortcuts. The two best-rated on Google Play, Rusted Warfare and Machines at War 3 (both 4.6), are sold once with no ads and no gameplay purchases.

- **Biggest gap to fill:** touch control. Land Air Sea Warfare's auto-assigned land, air and sea groups and Rusted Warfare's minimap orders and strategic zoom are worth copying. Art of War 2's PC-style box selection is the pattern to avoid.
- **Economy:** Art of War 2 removes harvesting and pays income automatically. Machines at War 3 and Land Air Sea Warfare pair ore with power, and Rusted Warfare runs on credits from extractors.
- **Scale:** battles range from a 50-unit cap (Art of War 2) to 5,000 units (Machines at War 3).
- **Recommendation:** build a premium, offline-first RTS with land and air units, three tech tiers, auto-groups and strategic zoom, and ship a skirmish-versus-AI slice before any campaign.

## The four games at a glance

Rusted Warfare and Machines at War 3 are premium games rated 4.6 on Google Play, Land Air Sea Warfare is free with ads and rates 3.9, and Art of War 2 is the oldest and smallest.

| Game | Developer | Platforms | Price model | Rating | Modes |
| --- | --- | --- | --- | --- | --- |
| [Rusted Warfare](https://play.google.com/store/apps/details?id=com.corrodinggames.rts) | Corroding Games | Android, Windows, Mac, Linux | $1.99 on Google Play, $4.99 on [Steam](https://store.steampowered.com/app/647960/Rusted_Warfare__RTS/); no ads, no microtransactions | 4.6 (16.1K reviews); 96% positive on Steam | Campaign, skirmish, survival, challenges, sandbox, online multiplayer |
| [Land Air Sea Warfare RTS](https://play.google.com/store/apps/details?id=com.Isotope244LLC.LandAirSeaWarfareGame) | Isotope 244 | Android, iOS, Windows, Mac | Free with ads; an in-app purchase unlocks the full game | 3.9 (6.71K reviews) | Random-map skirmish against AI; no multiplayer |
| [Machines at War 3 RTS](https://play.google.com/store/apps/details?id=com.Isotope244LLC.MachinesatWar3&hl=en) | Isotope 244 | Android, Fire, iOS, Mac, Windows | $6.99 on Android, no in-app purchases | 4.6 (1.13K reviews) | 21-mission campaign, random-map skirmish, online multiplayer |
| [Art of War 2: Global Confederation](https://wap.herocraft.com/android/en/games/aow2/) | Gear Games, HeroCraft | Java phones; Android listing at HeroCraft | No price on HeroCraft's page | Pocket Gamer 3.5/5 (2010) | 7-mission campaign, scenarios, downloadable maps |

Ratings and prices are as shown on the linked pages and will have moved since.

## Units compared

Machines at War 3 has the largest roster at 130+ units and technologies, Land Air Sea Warfare is the most clearly organised by domain, and Rusted Warfare reaches a bigger audience with a smaller roster.

| Game | Roster | Domains | Tier system | Late-game payoff |
| --- | --- | --- | --- | --- |
| Rusted Warfare | 40+ units on Google Play, 50+ on Steam, with upgrades | Land, air, sea | Three tech levels, colour-coded in the build menu | Experimental units and nuclear missiles |
| Land Air Sea Warfare | 100+ structures and units; 30+ technologies | Land (6 units), amphibious (3), air (8), sea (7) | Research labs for land, air and sea upgrades; mega units need Tech 3 | Nine mega weapons, including ICBMs |
| Machines at War 3 | 130+ units and technologies | Infantry, land, air, sea | Three tiers plus experimentals | Seven mega units and nukes |
| Art of War 2 | Not itemised; unit cap of 50 | Not itemised | Research and per-unit upgrades paid from income | A loose rock-paper-scissors system |

- **Clear roles:** Land Air Sea Warfare gives each unit one job, so even the weakest aircraft stays useful as a fast recon vehicle.
- **Visible goal:** its mega units need Tech 3 plus a rare ore from special mines, which turns the late game into a target players can plan for.
- **Small-unit problem:** one Android reviewer found some units too small and fast to select on a 5-inch phone, and paused the game to select them.
- **Memorable detail:** in Machines at War 3, a doomed pilot parachutes out and becomes an infantry unit you control.

## Base building and economy compared

Machines at War 3 and Land Air Sea Warfare pair ore with power, Rusted Warfare runs on credits from extractors, and Art of War 2 removes harvesting entirely.

| Game | Income | Build and production | Defence and gating |
| --- | --- | --- | --- |
| Rusted Warfare | Credits; extractors sit on resource pools | Builder units construct and repair within a set range; factories feed rally points | Three tech levels; experimentals and nukes close the game |
| Land Air Sea Warfare | Ore from mines plus energy from generators | Land, air and sea factories; terrain limits what can be placed | Turrets, SAM sites, torpedo launchers, walls; mega units need Tech 3 and rare ore |
| Machines at War 3 | Ore from the HQ at set intervals and from mines on map deposits; power from power plants | Ground, air and sea factories; defences and walls | Three tiers plus experimentals |
| Art of War 2 | Command centres harvest automatically | Base construction around research and unit purchases | Research bought with income |

- **Map layout drives strategy:** Land Air Sea Warfare has eleven random map types, such as Islands, Choke Point and Center Point, and six resource types, so the terrain decides what you can build.
- **Automatic income saves taps:** Pocket Gamer says Art of War 2 matches mostly mean absorbing pressure, then sending one large group at the enemy.
- **AI trust is fragile:** reviewers accuse the AI of building next to their base without scouting (Machines at War 3, Land Air Sea Warfare) and of spawning extra troops (Art of War 2).
- **Turret spam:** one Rusted Warfare reviewer says massed turrets make a player nearly invincible.

## Controls compared

Touch control separates the games more than any other area: Land Air Sea Warfare and Rusted Warfare built mobile-first shortcuts, while Art of War 2 kept PC-style selection.

| Game | Selection | Groups and orders | Camera | Reported weakness |
| --- | --- | --- | --- | --- |
| Rusted Warfare | Multi-touch; USB keyboard and mouse also work | Unit groups, rally points, orders issued through the minimap | Strategic zoom out to the whole battlefield | A reviewer says the controls take time to learn |
| Land Air Sea Warfare | Tap; two-finger box drag; double-tap picks every unit of that kind | Four groups: land, air and sea fill automatically, the fourth is yours; shortcut buttons stay on the right edge | Fixed zoomed-out 2D view, no pinch-zoom | Small, fast units are hard to hit on small phones |
| Machines at War 3 | Not itemised in the sources read | Not itemised in the sources read | One zoom level | Awkward minimap position; units stuck on walls (PC review) |
| Art of War 2 | Tap once for one unit, three times for all on screen, or hold a key and drag | Quick-select groups on number keys | Not itemised in the sources read | Mixed unit types get selected together; few control shortcuts |

- **Worth copying:** auto-assigned land, air and sea groups, minimap orders, rally points and strategic zoom.
- **Worth adding:** a pause option. One reviewer paused Land Air Sea Warfare to select small units, and another used time compression to get through slow missions.
- **Worth avoiding:** key-based selection, a single zoom level and a minimap in an awkward corner.

## Monetization compared

Both 4.6-rated games are one-time purchases, and the free-with-ads game rates 3.9; four games make a pattern, not proof.

| Game | Model | Ads | In-app purchases | Free version |
| --- | --- | --- | --- | --- |
| Rusted Warfare | One-time purchase: $1.99 on Google Play, $4.99 on Steam; free with Play Pass | None | None; the listing says no microtransactions | None |
| Land Air Sea Warfare | Free download, full game unlocked by purchase | Yes | One purchase unlocks the full game; a restore option sits in settings | Yes; one reviewer found it very limited and wanted a clearer preview of the full game |
| Machines at War 3 | One-time purchase: $6.99 on Android, about $15 on PC | None listed | None | None found |
| Art of War 2 | Not stated on HeroCraft's page | Not stated | Not stated | Not stated |

- **Premium fits this audience:** Rusted Warfare charges $1.99 on Google Play and has 16.1K reviews at 4.6.
- **Extra life without extra spend:** Rusted Warfare adds a sandbox editor and Steam Workshop modding instead of paid content.
- **A free tier needs a fair preview:** the Land Air Sea Warfare complaint is about what the free version hides, not about the price.

## What to borrow and what to avoid

Borrow each game's strongest idea, and avoid the problems that appear in reviews of more than one game.

**Borrow**

- **Rusted Warfare:** strategic zoom, minimap orders, rally points, save and load, reconnecting dropped multiplayer games, a sandbox editor and a single fair price.
- **Land Air Sea Warfare:** auto-assigned land, air and sea groups; random maps that decide what you can build; seven victory conditions, including Assassination, Arms Race and The Mega Project; end-of-match statistics.
- **Machines at War 3:** random-map skirmishes with adjustable rules, such as ground-only games, and mega units as a late-game goal.
- **Art of War 2:** automatic income and a short, fixed seven-mission campaign.

**Avoid**

- A long campaign as the main mode: the Machines at War 3 reviewer found the early missions slow and said the campaign teaches bad habits, so he advised tutorial then skirmishes.
- PC-style selection and key shortcuts on a touch screen.
- Visible AI cheating, such as troops spawned from the map edge or buildings placed without scouting.
- Turret spam that wins games on its own.
- Friendly fire that kills allied units in team games.
- A free tier that hides what the full game offers.
- Unit voice lines on every tap: the same reviewer called Machines at War 3's chatter his biggest complaint.

## Game design: vision, pillars and player

From here on the document is a proposal, not research. Project Bastion (a placeholder name) is a touch-first, offline-first 2D RTS: build a base, field land and air armies, and win a skirmish in 10 to 20 minutes.

**Pillars**

1. **Touch first.** Every command works with one thumb and one finger; groups and zoom replace keyboard shortcuts.
2. **Readable battles.** A launch roster of about 20 units with distinct silhouettes, plus zoom-out icons so large armies stay legible.
3. **Short, replayable matches.** Random maps, a few victory rules and a 10 to 20 minute target length.
4. **Fair play, fair price.** An AI that obeys the player's rules, and a one-time price with no ads.

**Target player:** Android players who grew up on Total Annihilation or Command & Conquer, or who already play Rusted Warfare, and want a match that fits a commute.

**Platform:** Android phones and tablets in landscape, fully playable offline.

**Not in version 1:** naval units, online matchmaking, a story campaign and 3D graphics.

## Core loop and match flow

&#91;embedded content: match flow and core loop · 4 stages, 5-step loop\]

A match has four stages, and the middle stage is a loop of scouting, expanding, teching up, building and fighting that repeats until a victory rule is met.

## Factions and units

Version 1 ships one faction with 17 units and 5 defences across land and air; a second faction with different strengths follows after launch, since a Rusted Warfare reviewer asked for different armies and balancing two doubles the testing.

| Role | Tier 1 | Tier 2 | Tier 3 |
| --- | --- | --- | --- |
| Builder | Engineer truck | Heavy engineer | None |
| Recon | Scout buggy, scout plane | None | None |
| Land combat | Light tank | Heavy tank, hover tank (crosses water) | Siege walker |
| Anti-air | Flak truck | Missile launcher | None |
| Artillery | None | Mobile artillery | Rocket battery |
| Air strike | None | Gunship, bomber | Heavy bomber |
| Support | None | Repair vehicle | None |
| Experimental | None | None | Colossus walker (needs rare ore) |
| Defences | Gun turret, wall | Anti-air turret, radar | Shield tower |

**Counter rules**

- Tanks beat light vehicles and artillery at close range.
- Air strikes beat armour that lacks anti-air.
- Anti-air beats aircraft.
- Artillery beats turrets and slow units from range.
- Fast units and bombers punish artillery.

Hit points, damage and costs go into a balance spreadsheet after the first playable build.

## Base building and economy design

Two resources, one builder type and in-place factory upgrades keep the base simple enough to run with thumbs.

- **Resources:** credits from extractors placed on resource pools, and power from generators. Factories and turrets slow down when power runs short.
- **Starting income:** the HQ pays a small income trickle at set intervals, as in Machines at War 3, so a player who loses extractors can still rebuild.
- **Builders:** an engineer truck builds and repairs structures within its range, so the player taps a spot instead of steering the truck to it.
- **Factories:** land and air factories queue units and accept rally points. Upgrading a factory in place unlocks the next tier.
- **Turret limit:** turrets draw power and each builder range holds a limited number, which stops turret spam.
- **Mega unit:** one Colossus at a time, unlocked by Tier 3 and a rare-ore mine, as in Land Air Sea Warfare.
- **Superweapon:** an optional missile silo that match setup can switch off, as Rusted Warfare does for nukes.
- **Map layouts at launch:** four generated types: Mainland, Choke Point, Center Point and Outlands.

## Controls and UI design for touch

Every action in a match maps to one gesture, and most of them are borrowed from the games that already proved they work on phones.

| Action | Gesture | Borrowed from |
| --- | --- | --- |
| Select one unit | Tap | All four |
| Select several | Two-finger drag box | Land Air Sea Warfare |
| Select all of a kind | Double-tap a unit | Land Air Sea Warfare |
| Control groups | Land, air and builder groups fill automatically on the right edge; one custom group by long-press | Land Air Sea Warfare |
| Move or attack | Tap the ground or an enemy; a toggle button for attack-move | Original |
| Rally point | Long-press a factory, then tap the map | Rusted Warfare |
| Strategic zoom | Pinch out until units become icons | Rusted Warfare |
| Minimap | Tap to jump, drag to order; a setting swaps its side for left-handed play | Rusted Warfare; avoids the Machines at War 3 placement complaint |
| Pause and speed | Orders allowed while paused in single-player; 1x and 2x speed | Reviewer feedback on Land Air Sea Warfare and Machines at War 3 |

- **Tap targets:** at least 48 dp, and selection circles larger than the unit art so small units stay easy to hit.
- **Reach:** the production panel sits within thumb reach on the side opposite the minimap.
- **Later:** keyboard and mouse support for tablets, as Rusted Warfare offers.

## Modes, progression and pricing

Version 1 is a paid, offline skirmish game with about a dozen short challenge missions instead of a long campaign.

**Modes**

- **Skirmish:** a random map against up to three AI opponents, with rule options such as victory condition, ground-only and no superweapons.
- **Challenges:** about 12 hand-built missions of around 10 minutes, each teaching one idea: economy, groups, air power, mega units.
- **Multiplayer:** after launch, with save, load and reconnect as in Rusted Warfare.

**Progression:** every unit is available in every match. Finishing challenges unlocks maps and unit colours; nothing is gated by experience points.

**Pricing:** the default is a paid app with no ads, priced in the $1.99 to $4.99 range where Rusted Warfare sits. If a free tier is wanted, make it a demo with three maps and every tier visible, unlocked by one purchase.

| Option | Plan | Reason |
| --- | --- | --- |
| Base price | One-time purchase, $1.99 to $4.99 | Rusted Warfare charges $1.99 on Google Play and $4.99 on Steam |
| Ads | None | Neither 4.6-rated game runs ads |
| Demo | Optional; three maps, all tiers visible | Answers the Land Air Sea Warfare complaint about a hidden full game |
| Later purchases | Map packs or colour skins, nothing that changes combat | Keeps matches fair |

## Scope, version 1 and roadmap

Version 1 grows from a prototype through four gated steps, with the simulation kept separate from drawing so multiplayer and a second faction can be added later.

&#91;embedded content: roadmap · 5 phases, 4 gates\]

Phases are equal bands, not to scale; each gate is a pass-or-fail check before the next phase starts.

**Version 1 scope**

- **In:** skirmish and challenges, one faction (17 units, 5 defences), four map layouts, three tiers, auto-groups, strategic zoom, save and load, and a short tutorial.
- **Out:** naval units, multiplayer, a story campaign, a second faction and mod tools.

**Build approach**

- **Engine:** pick one before the prototype and keep it. Godot or Unity suit a first 2D RTS, and Kotlin with LibGDX suits code-first work.
- **Architecture:** keep units, orders and the economy separate from rendering and input, so replays and multiplayer stay possible.
- **Unit counts:** Art of War 2 caps at 50 and Machines at War 3 allows up to 5,000. Start with a few hundred and measure frame rate on a low-end phone.
- **AI:** write it as build orders and attack waves that obey fog of war and the same economy, since cheating AI was a repeated complaint.

## Sources

Every page below was opened. Google Play pages were stored copies, so review counts may lag. The Art of War 2 price is unverified because the App Store listing would not open, and no opened source details Machines at War 3's touch controls. The Rusted Warfare modding reference was read only up to its first 100,000 of 172,054 characters. Sections from the game design section onward are proposals, not sourced facts.

- [Rusted Warfare, Google Play](https://play.google.com/store/apps/details?id=com.corrodinggames.rts)
- [Rusted Warfare, Steam](https://store.steampowered.com/app/647960/Rusted_Warfare__RTS/)
- [Rusted Warfare Modding Reference (uploaded PDF)](https://pdfcoffee.com/download/rusted-warfare-modding-referencepdf-pdf-free.html)
- [Land Air Sea Warfare RTS, Google Play](https://play.google.com/store/apps/details?id=com.Isotope244LLC.LandAirSeaWarfareGame)
- [Land Air Sea Warfare, Wikipedia](https://en.wikipedia.org/wiki/Land_Air_Sea_Warfare)
- [Land Air Sea Warfare review, Pocket Gamer (28 May 2010)](https://www.pocketgamer.com/land-air-sea-warfare/review)
- [Land Air Sea Warfare review, Sirus Gaming (11 Mar 2015)](https://sirusgaming.com/land-air-sea-warfare-review)
- [Machines at War 3 RTS, Google Play](https://play.google.com/store/apps/details?id=com.Isotope244LLC.MachinesatWar3&hl=en)
- [Machines at War 3, Wikipedia](https://en.wikipedia.org/wiki/Machines_at_War_3)
- [Machines at War 3 review, Front Towards Gamer via Military.com (30 Aug 2014)](https://military.com/off-duty/games/2014/08/30/machines-at-war-3-review-pc.html)
- [Machines at War 3 Android release thread, TouchArcade forums (24 Mar 2016)](https://cdn.toucharcade.com/community/threads/machines-at-war-3-released-for-android.284476/)
- [Art of War 2: Global Confederation, HeroCraft](https://wap.herocraft.com/android/en/games/aow2/)
- [Art of War 2 review, Pocket Gamer (17 Jun 2010)](https://www.pocketgamer.com/art-of-war-2-global-confederation/review/)
