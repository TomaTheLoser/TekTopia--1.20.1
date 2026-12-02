# TekTopia port: 1.12.2 -> Forge 1.20.1 (47.3.0, Gradle 8.1.1, official mappings)
Original: Tango Tek (gave permission, source lost). Reference: `tektopia-1.12.2-src.zip` (`src/tangotek/tektopia/...`), `tektopia-1_1_0.jar` (assets).
Port by Toma. Package `net.tangotek.tektopia`. Assistant nickname: Clawn.

## Rules for any AI (read first)
- User is on a phone (Termux). Cannot run the game. Builds with `bash gradlew build --no-daemon`, replies "Compiles" or pastes last 20 lines of errors. Fix errors first.
- Be concise and simple. Send ONLY a zip of changed files (paths kept) + updated PROGRESS.md. Complete files, no partial patches.
- Don't guess; verify against the original source. Add new features in NEW files next to existing code; edit existing files only when unavoidable.
- No IP names in code. No hardcoded names. Shortest working code.
- Stub approach: the original is one dependency loop (240 of 255 files). Keep trimmed classes + small stubs so every step compiles. Add real features back one at a time.
- Animations: own CraftStudio loader (see Rendering). GeckoLib not used.

## Ported (real code)
- Core: Tektopia (mod class), ProfessionType, VillagerRole, ModAttributes (hunger/happy/intelligence), ModSoundEvents, ItemTagType, EntityTagType, VillageItemTags
- Village, VillageManager (item-frame scan, not saved), caps/VillageData
- pathing: PathingCell, PathingNode, BasePathingNode, PathingCellMap, PathingGraph (graph grown from Town Hall door; edge nodes; villager positions), PathStep, VillagerPathFinder, VillagerNavigation
- structures: VillageStructure (+Factory, Type), TownHall (starting-gift chest), Library, Butcher, Kitchen, Blacksmith
- entities: EntityVillagerTek (lean: hunger, happy, intelligence, skills, inventory, NBT, basic goals), EntityNitwit
- storage/VillagerInventory, tickjob/TickJob(+Queue)
- items: ItemHeart, ItemStructureToken, ItemProfessionToken (data only); ModItems (all tokens, beer, hammer, nitwit egg)
- client: ClientEvents + RenderVillagerTek (vanilla villager model)
- Resources: lang, models, sounds, loot table, some recipes, item textures

## Added in this update (spawn fix)
- Cause of "nothing spawns": only the nitwit egg could spawn anything; profession tokens did nothing; villagers never joined a village; `textures/entity/*` were missing.
- NEW `ModProfessions` + `entities/EntityProfession`: one entity type per profession (all except NITWIT in ModEntities, and CAPTAIN).
- NEW `ProfessionEvents`: right-click villager with profession token converts it (copies name, hunger, happy, intelligence, skills, items). Villagers attach to the village they stand in (`getVillageAt`).
- NEW `client/RenderProfession` + `ClientProfessions`: renderers (child/nomad use `child0`/`nomad0` textures).
- Entity textures copied from the original jar.
- Edited `Tektopia.java`: lines `ModProfessions.register(bus); ModEggs.register(bus); ModTab.register(bus);`
- NEW `ModEggs` (spawn egg per profession), `ModTab` (one "TekTopia" creative tab with all items+eggs). Spawn eggs + models `item/<prof>_spawn_egg.json`.
- Deviation: original needs the villager to already be in a village to convert; here it works anywhere (tokens bound to ANOTHER village are still refused).
- Test: give nitwit egg -> spawn -> right-click with a profession token (creative tab Tools & Utilities).

## Rendering (CraftStudio port, no GeckoLib needed)
- Original textures use CraftStudio models, NOT the vanilla villager layout (old note was wrong). Models + animations copied to `assets/tektopia/craftstudio/{models,animations}/entity/` (.csjsmodel / .csjsmodelanim, JSON).
- NEW `client/cs/CsModel` (loads .csjsmodel -> ModelPart tree), `client/cs/CsAnim` (keyframes, slerp), `client/RenderCs` (per-profession config from old Render* classes), `ClientProfessions` registers it (nitwit too). `ClientEvents` is now empty. `RenderVillagerTek` and `RenderProfession` are unused (can be deleted).
- Space mapping: CS is Y up, Z forward, child frame origin = parent box centre; MC part space is Y down, Z back. Position (x,-y,-z), rotation (x,-y,-z) degrees, order ZYX. Animation values are deltas on the base pose. Verified offline (stand/sit/walk).
- Done: model, textures (male/female, child/nomad variants), walk animation driven by limbSwing (one cycle = 9.43 swing units, so it follows real speed) (child uses child_walk), head follows look direction.
- Not done: other animations (sleep, sit, eat, hoe...) need AI states; held item layer, armor layer, rancher hat, bard flute, guard armor; entity swim/sleep poses.

## Model fix: vertexCoords (compiled, works)
- Bug: teacher glasses (and child shirt, druid crown/cowl, necromancer parts, rancher hat) were drawn at `size`, but CraftStudio `size` only lays out the texture; real geometry = bounding box of `vertexCoords`.
- `CsModel.add`: cube grown by `CubeDeformation((vertexDim - size)/2)` per axis and centred on the vertex box; UVs still use `size`.
- Test: teacher glasses ~8.5 wide (slightly wider than head), child shirt/druid cowl/rancher hat look normal.

## Chair block (compiled)
- NEW `blocks/ChairBlock` (walk-through, facing from placer, needs sturdy block below, drops itself), NEW `ModBlocks` (DeferredRegister + chair BlockItem in `ModItems.ITEMS`, so it shows in the TekTopia tab), loot table `loot_tables/blocks/chair.json`. Blockstate/models/lang/recipes already existed.
- Edited `Tektopia.java`: `ModBlocks.register(bus);` before `ModItems.register(bus);`.
- Edited `VillageStructure`: `scanSpecialBlock` registers chairs, `tryVillagerSit` ported (was stub). Nothing calls sit yet (needs wander/school AI + sit animation).
- Deviation: shape 8x7.2x8 px like the original box; no neighbour-break check (original had none either).
- Test: craft/place chair (any facing) on a floor, walk through it, break it (drops chair). In a Town Hall room it is listed as a special block.

## Homes, beds, sleep (needs compile + test)
- NEW `structures/VillageStructureHome` (HOME2/4/6 creators added in `VillageStructureType`): bed foot scan (max beds 2/4/6), residents, evict, `canSleepAt`, `addResident/removeResident`. Special-block key for all bed colours = `Blocks.RED_BED` (`VillageStructureHome.BED_KEY`).
- NEW `entities/ai/VillagerMoveToGoal` (port of EntityAIMoveToBlock: graph walk, stuck check, `findWalkPos`) = base for all later AI. NEW `entities/ai/SleepGoal` (port of EntityAISleep), priority 3.
- `EntityVillagerTek`: `bedPos/homeFrame/sleepOffset`, `bedCheck` job (assigns home+bed, re-claims after load), `getHome/setHome/clearHome/copyHomeFrom`, `shouldSleep/isSleepingTime` (16000..24000 + offset), `isBedValid`, `onStartSleep/onStopSleep`, `isAITick`, `MovementMode` (WALK/SKIP/RUN/SULK), `getAIMoveSpeed`, `updateMovement`, `resetMovement`; `homeFrame` saved in NBT (bed is re-claimed by bedCheck, as original). Frees its bed when leaving the village/removed.
- `Village`: `getAvailableHome`, `enemySeenRecently` (stub false), static `isTimeOfDay/getTimeOfDay`. `ProfessionEvents.copyData` keeps the home.
- Deviations: (1) sleeping uses vanilla `startSleeping(head block)` pose (renderer lays the model flat); CS `villager_sleep` animation not used. Wakes via vanilla `stopSleeping` (stand-up spot beside bed). (2) Bed recolour: see "Bed colours + player sleep" below. (3) Hunger drain moved from every tick (1/50, far too fast) to `updateMovement` like the original (1/50 per 40 walking ticks) - hunger now only drops while a move-to goal walks, plus action costs later. (4) `updateFacing` of the base goal skipped (MoveControl turns the mob). (5) No thought bubbles (BED/INSOMNIA), no `checkSpawnHeart`, no tavern +4000 delay, `Village.canSleepAt` (player vs claimed bed) not ported.
- Not ported: Barracks (needs guards).
- Test: build a Home (token frame + door, 1-2 beds inside), `/time set 17000`, villager in the village walks to its bed and lies down; `/time set 0` wakes it. Breaking the bed wakes it and frees the home slot. Villager on the home's bed count: beds beyond the max are ignored.

## Stubbed / missing (TODO in code)
- Re-path when graph nodes change, graph debug overlay/command, graph network packets
- Thought bubbles, network packets, GUI (villager screen), commands
- Capabilities for frame items, token price scaling
- All profession AI (farmer, miner, ...), desires, tavern, barracks
- Other entities: Child growth, Nomad, Merchant/Architect/Tradesman, Necromancer, spirit skulls
- Schedulers (nomad, merchant, raid), economy, world generation, potions
- Lang keys for the new profession entities (`entity.tektopia.<name>`)

## Pathing graph update (needs compile + test)
- Spawn fix update: compiled and tested OK.
- NEW `PathingEvents` (BlockEvent break/place -> `VillageManager.onBlockUpdate`, applied next tick). Other block changes (pistons, leaf decay, fluids) are not seen yet.
- `Village`: `pathingGraph`, seeded from Town Hall door, updated each tick, `getPathingGraph/onBlockUpdate/addVillagerPosition/getLastVillagerPos/getEdgeNode`.
- `EntityVillagerTek`: job every 50-150 ticks joins nearest village (<=360 blocks) only if standing on its graph, leaves if off it (replaces old `ProfessionEvents.onJoin`). `addVillagerPosition` while walking.
- Deviations: 4000 nodes/tick (orig 16000); graph never force-loads chunks (`hasChunkAt`).
- Test: build Town Hall (frame with token), spawn villager on the village ground. Villager should join (resident count). Villager on roof/off graph should not.

## Pathing graph (compiled, reported good)
- `PathingEvents` (block break/place -> graph update next tick; pistons, leaf decay, fluids not seen). `Village` owns the graph, seeded from Town Hall door.
- `EntityVillagerTek` job joins nearest village (<=360) only when standing on its graph, leaves when off it.
- Deviations: 4000 nodes/tick (orig 16000); graph never force-loads chunks.

## Navigation update (compiled status unknown: user did not report)
- NEW `pathing/PathStep`, `VillagerPathFinder` (hierarchical A* from original PathFinder), `VillagerNavigation` (GroundPathNavigation; overrides the 5-arg protected `createPath`).
- `EntityVillagerTek.createNavigation` returns it. Villager in a village: path along graph; no route or no village: vanilla pathing (TODO remove fallback when village goals only pick graph positions).
- `PathingNode.getParent(int)` restored.
- Deviations: 20000-node cap per level search; target may be 1 block above/below a graph node; no re-path on node change (original `updateTick`).
- Test: villagers wander inside the village without getting stuck; no lag spikes.

## Doors fix (compiled, works)
- Reported bug: villager opened the door to get IN but not OUT, and never closed it.
- Likely causes fixed: (1) distance was measured to the block CORNER (asymmetric, failed from the +x/+z side); now measured to block centre. (2) Required `horizontalCollision` to start; now opens when a closed door is within 1.5 blocks on the next path nodes (collision only as fallback on own block). (3) Vanilla fallback paths treated closed doors as walls: `VillagerNavigation` now `setCanOpenDoors(true)`. (4) Goals ticked every 2 ticks (close timers doubled); both goals now `requiresUpdateEveryTick()` = original timing.
- `UseDoorGoal`: only triggers on CLOSED wooden doors, checks feet+head block of nodes (next-1 .. next+1), always toggles the LOWER half, closes after 25 ticks when nobody is in the doorway (reopens if occupied).
- `OpenGateGoal`: same trigger rules (closed gates only).
- Deviation: no collision needed to open; a player-opened door is left alone.
- Test: villager walks out of a house through a closed door, door opens, then closes behind. Same for entering and for fence gates.

## Sleep fixes (needs compile + test)
- Legs hung out of the bed: sleep position was bed mid-point; vanilla renderer shifts sleepers back by eye height, so now head block centre +0.25 toward the pillow.
- Two villagers in one bed: `VillageStructureHome.addResident` also skips beds held by any nearby villager; `claimResident` re-registers a villager that already has a bed when the home object was rebuilt (called from `bedCheck`).
- Open: vendor figure seen lying/sitting near beds (vendors wander into any structure incl. homes; original did the same).

## Town Hall vendors + village-only behaviour (needs compile + test)
- User report: frame glow compiled and works. Problems: no Architect/Tradesman ("2 chiefs") in Town Hall; villagers roamed with no Town Hall; villagers did nothing in the village by day.
- NEW `entities/EntityVendor` (extends EntityProfession, implements vanilla `Merchant`): Architect sells structure tokens, Tradesman sells profession tokens (emeralds, base cost, tagged VILLAGER + bound to village). Wanders inside its structure, despawns if outside one, no sleep/bed/hunger. `ProfessionType` + ARCHITECT, TRADESMAN (entity types come from `ModProfessions`, renderer cfg in `RenderCs`, no spawn eggs, lang keys added). `ProfessionEvents` ignores vendors.
- `VillageStructureTownHall`: job every ~200 ticks keeps exactly one Architect + one Tradesman inside (port of trySpawnVendor).
- Removed vanilla `WaterAvoidingRandomStrollGoal` (was why villagers walked around without a Town Hall). NEW `IdleCheckGoal` (priority 20) + `GenericMoveGoal` (priority 8): in work time, idle > 100 ticks -> walk to `village.getLastVillagerPos()` (as original). `EntityVillagerTek`: `getIdle/setIdle`.
- Deviations: no price scaling (`getCost(Village)`), no sales counter, no trade xp/restock, no tradesman advertisement text.
- Test: build Town Hall (token in frame + door + room). After ~10 s an Architect and a Tradesman appear inside; right-click opens trading (give emeralds). Villager spawned away from a village stands still. In a village by day villagers walk along village paths; at /time set 12000 they wander in their home.

## Frame glow fix (needs compile + test)
- Cause: port tagged the frame item in place (never synced to client) and `ItemStructureToken` had no glint. Fix: `VillageManager.processScanBoxes` sets a tagged COPY via `itemFrame.setItem`; `ItemStructureToken.isFoil` = framed + tagged STRUCTURE (original hasEffect).
- Glow = village accepted the structure. No glow = structure invalid (check door/room/beds). Villagers entering homes depends on this.
- "2 chiefs" of the Town Hall = Architect + Tradesman vendors (`trySpawnVendor` in original TownHall). Entities not ported yet. Needs own task.

## Home types fix
- `VillageStructureType`: HOME2/4/6 creators use static `home(...)` (enum self-reference error). 

## Wander + sit (needs compile + test)
- NEW `entities/ai/WanderStructureGoal` (port of EntityAIWanderStructure on `VillagerMoveToGoal`), priority 4 (above vanilla stroll). Villager with a home, outside work time: walks to a random floor tile of its home, or to a free chair (`tryVillagerSit`, Home 1/2 chance) and sits `getSitTime` ticks (100-399), happy +1 now and then, `happyChance` 12. Chair claim is released on stop and on entity removal.
- `EntityVillagerTek`: synced `SITTING`, `isSitting/onStartSit(chair, dir)/onStopSit/getSitOffset`, `isWorkTime` (500..11500 + sleepOffset, not when raining), `getCurrentStructure`, `isNoGravity` and `isPushable` handle sitting. Facing = opposite of chair FACING (as original).
- `CsModel.setupAnim`: sitting plays `villager_sit` (frame 0) instead of walk.
- Deviations: no tavern (`wantsTavern` = false); no forceAxis render rotation (entity yaw is set instead); no `villager_sit_cheer`/`sit_raise`; child `getSitOffset` 0.24 not applied yet (children not ported); no `EntityAIIdleCheck` / work-time generic move.
- Test: Home with 1-2 beds + a chair inside, villager living there. `/time set 12000` (after work time, before sleep). Villager walks around the home, sometimes sits on the chair facing away from the chair's back, stands up after 5-20 s. `/time set 17000` -> goes to bed (sit stops).

## Next
1. Compile + test homes/sleep and wander/sit.
2. Check why villagers do not enter homes (needs a home with beds, villager attached, time 12000..16000 for wander).
3. Per-profession AI, one profession at a time (farmer first), on top of `VillagerMoveToGoal`.
4. Render layers (held item, armor, hat, flute) and animation states (sit, work) once AI exists.

## Bed colours + player sleep (needs compile + test)
- Found by comparing original `VillageStructureHome` / `TekVillager` with the port: two original behaviours were missing.
- `VillageStructureHome`: beds recolour like the original. GREEN = taken by a resident, YELLOW = free, RED = more beds than the home allows. All beds go RED when the home is destroyed. 1.20 beds are one block per colour, so foot + head are swapped for the colour block (facing/part/occupied kept, flags 2|16 = no shape update). Rescan job (every ~6 s) fixes colours after a resident leaves, as the original.
- NEW `SleepEvents` (port of `TekVillager.onPlayerSleepEvent`): a player cannot sleep in a bed a villager is sleeping in (NOT_POSSIBLE_HERE).
- Deviation: broken green/yellow beds drop that colour (original dropped the tile-entity colour too).
- Still different from the original (not changed): vanilla sleep pose instead of `villager_sleep` animation at the foot block; no BED/INSOMNIA thought bubbles; no +4000 tavern delay; no `checkSpawnHeart`.
- Test: Home with 2 beds, spawn 1 villager: its bed turns green within ~6 s, the other stays yellow. A 3rd bed in a 2-bed home is red. Spawn a 2nd villager: both green. At night, villager sleeps; player right-click on that bed does nothing. Break the Town Hall frame item/home: beds go red.
- NOT verified: compile; `PlayerSleepInBedEvent.getPos()` signature checked against Forge 1.20.1 source only.

## Sleep: closed eyes + sound (needs compile + test)
- Original: `villager_sleep` animation moves node `EyeLids` (+0.6 z) in front of the eyes, twitches `Nose`, lays `BodyInner` flat. Port lays the body flat with the vanilla sleeping pose, so ONLY `EyeLids` + `Nose` of that animation are applied now (`CsAnim.apply(parts, tick, only)`, used in `CsModel.setupAnim` when `isSleeping()`).
- Original played `villagerSleep` sound 50% of ambient ticks while sleeping; port never did. `EntityVillagerTek.getAmbientSound` added.
- All villager models have `EyeLids` (checked); necromancer and rancher_hat do not (they do not sleep / are an accessory).
- Deviations: no breathing `stretch` (0.03 on BodyInner, not supported by `CsAnim`); body pose still vanilla, not the original forceAxis + animation.
- Test: villager asleep shows eyelids (skin-coloured bar over the eyes) and sleep sounds now and then; awake = eyes visible again.
- NOT verified: compile; eyelid look in game.

## Sleep fixes 2: shared bed + body in bed (needs compile + test)
- User report (screenshot): eyes closed works. Two villagers sometimes sleep in one bed (also in the original); body sinks into the bed.
- Shared bed: `EntityVillagerTek.bedHeldByOther` (called first in `bedCheck`, every 40-100 ticks): if another living villager within 64 blocks has the same `bedPos`, one drops it (sleeper beats non-sleeper, then lower entity id keeps it). The loser's `clearHome` -> `bedCheck` assigns another free bed; a sleeping loser wakes (`SleepGoal` stops when the bed is invalid). Existing guards in `VillageStructureHome.addResident/claimResident` unchanged. Root cause of how the duplicate arises is NOT found; this makes it self-heal within seconds.
- Body in bed: lying body axis was 0.6875 above the bed base; the head is 8px deep so 2px went into the bed (top = 0.5625). Now `SLEEP_Y = 0.8125` (one constant in `EntityVillagerTek`). Body (6px deep) floats ~1px above the sheet.
- Sounds: all sounds used by the code ported so far are in (sleep, happy, angry, heart twinkle, vendor yes/no). The other original sounds belong to unported features: eat chomp/burp (eat AI), beer cheer + socialize (tavern), enchant/heal/bless (cleric, druid, enchanter), flute (bard), grunt/afraid (guard/flee AI), slam/courage (guard), necromancer sounds, earth rumble (miner/earth AI), egg/milk/shear (farm AI). Each comes back with its feature.
- Test: 2 villagers + 1 bed in a 1-bed home is impossible by design; check 2 homes with 1 bed each: each sleeps in its own bed. If two ever overlap, within ~5 s one gets up and walks to another free bed (or none). Look at the lying body: no part inside the mattress; tell me if it floats.
- NOT verified: compile; the real cause of duplicates; exact float height.

## Status
- Town Hall vendors (Architect + Tradesman) and village-only behaviour: done (user confirmed). The old "town hall spawns only the chest / villagers work without a town hall" note was stale and is removed.
- Homes/sleep, sleep fixes, wander/sit: compile/test result not reported in this file.
