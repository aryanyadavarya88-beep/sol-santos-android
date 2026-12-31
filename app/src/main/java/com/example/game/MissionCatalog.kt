package com.example.game

import com.example.data.CharacterId

object MissionCatalog {
    val allMissions: List<MissionDef> = listOf(
        MissionDef(
            id = "m01_cold_escape",
            order = 1,
            title = "Cold Escape",
            inspiredTag = "PROLOGUE HEIST",
            lead = CharacterId.VINCENT,
            crewSummary = "Vincent • Rex",
            briefing = "Vault alarm is tripped! Grab the cash cases inside the bank corridor, jump in the getaway van, shake the cops, and reach the chopper extraction point.",
            cashReward = 35000L,
            respectReward = 250L,
            goldTimeSeconds = 75,
            silverTimeSeconds = 115,
            startLocation = Vec2(2440f, 1120f),
            spawnVehicleSpecId = "heist_van",
            isSnowPrologue = true,
            stages = listOf(
                MissionStage(
                    title = "GRAB THE VAULT BAGS",
                    instruction = "Collect both cash bags before the lockdown tightens.",
                    type = MissionObjectiveType.COLLECT_CRATES,
                    targetPoints = listOf(Vec2(2440f, 1340f), Vec2(2440f, 1540f)),
                    itemLabel = "CASH BAG",
                    triggerWantedStars = 1
                ),
                MissionStage(
                    title = "OUTRUN THE BLOCKADE",
                    instruction = "Lose the 2-star patrol heat across the highway.",
                    type = MissionObjectiveType.ESCAPE_WANTED,
                    triggerWantedStars = 2
                ),
                MissionStage(
                    title = "REACH RENDEZVOUS",
                    instruction = "Deliver the crew to the north airfield drop zone.",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(3840f, 420f)),
                    timeLimitSeconds = 75f
                )
            )
        ),
        MissionDef(
            id = "m02_repo_run",
            order = 2,
            title = "Repo Run",
            inspiredTag = "STREET RECOVERY",
            lead = CharacterId.MARCUS,
            crewSummary = "Marcus",
            briefing = "Simeon wants two overdue exotic coupes back at the Downtown dealership. Race across town, snatch the keys, and park clean inside the bay.",
            cashReward = 45000L,
            respectReward = 300L,
            goldTimeSeconds = 65,
            silverTimeSeconds = 100,
            startLocation = Vec2(1080f, 1780f),
            spawnVehicleSpecId = "veloce_gt",
            stages = listOf(
                MissionStage(
                    title = "HEAD TO BEACH LOT",
                    instruction = "Pick up the repo tracker along Sol Beach boulevard.",
                    type = MissionObjectiveType.REACH_POINT,
                    targetPoints = listOf(Vec2(1080f, 1120f))
                ),
                MissionStage(
                    title = "RECOVER KEY FOBS",
                    instruction = "Collect both exotic coupe contracts before rival drivers bolt.",
                    type = MissionObjectiveType.COLLECT_CRATES,
                    targetPoints = listOf(Vec2(1760f, 1120f), Vec2(1760f, 2460f)),
                    itemLabel = "KEY FOB",
                    triggerWantedStars = 1
                ),
                MissionStage(
                    title = "DELIVER TO AUTO REPO",
                    instruction = "Return the hot coupes to the dealership bay.",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(1080f, 2020f)),
                    timeLimitSeconds = 65f
                )
            )
        ),
        MissionDef(
            id = "m03_driveway_repo",
            order = 3,
            title = "Driveway Repo",
            inspiredTag = "MANSION INFILTRATION",
            lead = CharacterId.MARCUS,
            crewSummary = "Marcus • Vincent",
            briefing = "High-end yellow SUV sitting behind Vinecrest Hills gates. Slip past the hillside guards, grab the vehicle papers, and run it down to the garage.",
            cashReward = 55000L,
            respectReward = 350L,
            goldTimeSeconds = 70,
            silverTimeSeconds = 110,
            startLocation = Vec2(1760f, 420f),
            spawnVehicleSpecId = "sol_suv",
            stages = listOf(
                MissionStage(
                    title = "CLEAR MANSION SECURITY",
                    instruction = "Neutralize the 2 hillside guards blocking the driveway.",
                    type = MissionObjectiveType.INTERCEPT_TARGETS,
                    targetPoints = listOf(Vec2(1660f, 640f), Vec2(1860f, 640f)),
                    spawnTargetsAsGuards = true
                ),
                MissionStage(
                    title = "GRAB THE TITLE",
                    instruction = "Secure the vehicle deed inside the courtyard.",
                    type = MissionObjectiveType.COLLECT_CRATES,
                    targetPoints = listOf(Vec2(1760f, 840f)),
                    itemLabel = "DEED",
                    triggerWantedStars = 1
                ),
                MissionStage(
                    title = "DROP AT DEALERSHIP",
                    instruction = "Drive cleanly down to Downtown Auto Repo.",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(1420f, 2180f))
                )
            )
        ),
        MissionDef(
            id = "m04_yacht_rescue",
            order = 4,
            title = "Coastal Chase",
            inspiredTag = "HIGHWAY PURSUIT",
            lead = CharacterId.VINCENT,
            crewSummary = "Vincent • Marcus",
            briefing = "Thieves hitched the family yacht trailer and bolted south on the coastal highway! Catch the flatbed hauler and force it to stop before they reach Port Santos.",
            cashReward = 70000L,
            respectReward = 400L,
            goldTimeSeconds = 70,
            silverTimeSeconds = 115,
            startLocation = Vec2(1080f, 680f),
            spawnVehicleSpecId = "apex_muscle",
            stages = listOf(
                MissionStage(
                    title = "INTERCEPT THE HAULER",
                    instruction = "Ram or stun the fleeing highway pickup!",
                    type = MissionObjectiveType.INTERCEPT_TARGETS,
                    targetPoints = listOf(Vec2(1080f, 1520f)),
                    spawnTargetsAsVehicles = true,
                    timeLimitSeconds = 70f
                ),
                MissionStage(
                    title = "RETURN TO VINECREST",
                    instruction = "Bring the recovered gear safely back north to the villa.",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(1420f, 420f))
                )
            )
        ),
        MissionDef(
            id = "m05_villa_takedown",
            order = 5,
            title = "Hillside Takedown",
            inspiredTag = "HILLS PURSUIT",
            lead = CharacterId.VINCENT,
            crewSummary = "Vincent • Marcus",
            briefing = "A shady broker fled up Vinecrest Hills with sensitive intel. Chase down both escort sedans, shake the patrol heat, and lay low in Downtown.",
            cashReward = 85000L,
            respectReward = 450L,
            goldTimeSeconds = 85,
            silverTimeSeconds = 125,
            startLocation = Vec2(2440f, 420f),
            spawnVehicleSpecId = "sol_spyder",
            stages = listOf(
                MissionStage(
                    title = "STOP ESCORT SEDANS",
                    instruction = "Intercept both fleeing sedans in the hills.",
                    type = MissionObjectiveType.INTERCEPT_TARGETS,
                    targetPoints = listOf(Vec2(2440f, 820f), Vec2(3120f, 620f)),
                    spawnTargetsAsVehicles = true,
                    triggerWantedStars = 2
                ),
                MissionStage(
                    title = "LOSE THE COPS",
                    instruction = "Break line of sight and clear your 2-star wanted level.",
                    type = MissionObjectiveType.ESCAPE_WANTED
                ),
                MissionStage(
                    title = "LAY LOW",
                    instruction = "Park at Sol Tower underground plaza.",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(2100f, 1780f))
                )
            )
        ),
        MissionDef(
            id = "m06_port_recon",
            order = 6,
            title = "Port Recon",
            inspiredTag = "DOCKYARD SCOUTING",
            lead = CharacterId.VINCENT,
            crewSummary = "Vincent",
            briefing = "Before the big coastal jobs, scout Port Santos container bays. Scan three cargo manifests, slip past the dock security, and drive out clean.",
            cashReward = 95000L,
            respectReward = 500L,
            goldTimeSeconds = 75,
            silverTimeSeconds = 115,
            startLocation = Vec2(1080f, 2460f),
            spawnVehicleSpecId = "heist_van",
            stages = listOf(
                MissionStage(
                    title = "SCAN CARGO BAYS",
                    instruction = "Photograph 3 shipping manifests along the docks.",
                    type = MissionObjectiveType.COLLECT_CRATES,
                    targetPoints = listOf(
                        Vec2(1400f, 3120f),
                        Vec2(2100f, 3120f),
                        Vec2(2760f, 3120f)
                    ),
                    itemLabel = "MANIFEST",
                    triggerWantedStars = 1
                ),
                MissionStage(
                    title = "EXIT PORT SANTOS",
                    instruction = "Slip past the checkpoint to Downtown Customs.",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(2100f, 2460f)),
                    timeLimitSeconds = 60f
                )
            )
        ),
        MissionDef(
            id = "m07_jewel_vault",
            order = 7,
            title = "The Jewel Vault",
            inspiredTag = "FIRST MAJOR HEIST",
            lead = CharacterId.VINCENT,
            crewSummary = "Marcus • Vincent",
            briefing = "It's go time. Smash into Sol Jewelers in Downtown, sweep all 4 diamond display cases in under 90 seconds, then blast through the alleys to lose a 3-star chase!",
            cashReward = 350000L,
            respectReward = 900L,
            goldTimeSeconds = 95,
            silverTimeSeconds = 140,
            startLocation = Vec2(1080f, 1400f),
            spawnVehicleSpecId = "sol_spyder",
            stages = listOf(
                MissionStage(
                    title = "SWEEP THE DISPLAYS",
                    instruction = "Grab all 4 diamond cases around Sol Jewelers!",
                    type = MissionObjectiveType.COLLECT_CRATES,
                    targetPoints = listOf(
                        Vec2(1180f, 1180f),
                        Vec2(1480f, 1180f),
                        Vec2(1660f, 1380f),
                        Vec2(1380f, 1560f)
                    ),
                    itemLabel = "DIAMONDS",
                    triggerWantedStars = 3,
                    timeLimitSeconds = 90f
                ),
                MissionStage(
                    title = "LOSE 3-STAR HEAT",
                    instruction = "Outrun SSPD cruisers or hit a Pay 'N' Spray!",
                    type = MissionObjectiveType.ESCAPE_WANTED
                ),
                MissionStage(
                    title = "GROVE SAFEHOUSE DROP",
                    instruction = "Deliver the jewels to the crew garage in Grove South.",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(3460f, 2180f))
                )
            )
        ),
        MissionDef(
            id = "m08_desert_hangar",
            order = 8,
            title = "Desert Hangar Raid",
            inspiredTag = "REX INTRO",
            lead = CharacterId.REX,
            crewSummary = "Rex",
            briefing = "Rivals moved onto Rex's turf in Sandy Flats. Tear across the dunes, clear 3 outpost guards, reclaim the supply crates, and lock down the hangar.",
            cashReward = 140000L,
            respectReward = 650L,
            goldTimeSeconds = 85,
            silverTimeSeconds = 125,
            startLocation = Vec2(3120f, 420f),
            spawnVehicleSpecId = "sand_buggy",
            stages = listOf(
                MissionStage(
                    title = "CLEAR RIVAL OUTPOST",
                    instruction = "Take out the 3 guards holding Sandy Flats.",
                    type = MissionObjectiveType.INTERCEPT_TARGETS,
                    targetPoints = listOf(
                        Vec2(3840f, 660f),
                        Vec2(4160f, 760f),
                        Vec2(4440f, 660f)
                    ),
                    spawnTargetsAsGuards = true,
                    triggerWantedStars = 2
                ),
                MissionStage(
                    title = "CLAIM SUPPLY CRATES",
                    instruction = "Load both desert cargo crates into the buggy.",
                    type = MissionObjectiveType.COLLECT_CRATES,
                    targetPoints = listOf(Vec2(3840f, 420f), Vec2(4440f, 420f)),
                    itemLabel = "CRATE"
                ),
                MissionStage(
                    title = "SECURE THE HANGAR",
                    instruction = "Return to Rex's Sandy Hangar runway.",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(3480f, 420f))
                )
            )
        ),
        MissionDef(
            id = "m09_cargo_convoy",
            order = 9,
            title = "Cargo Convoy",
            inspiredTag = "HIGHWAY AMBUSH",
            lead = CharacterId.REX,
            crewSummary = "Rex",
            briefing = "Two heavily guarded freight trucks are hauling high-value tech across the Sandy Flats highway loop. Intercept both before they leave the county!",
            cashReward = 175000L,
            respectReward = 750L,
            goldTimeSeconds = 95,
            silverTimeSeconds = 140,
            startLocation = Vec2(4440f, 1120f),
            spawnVehicleSpecId = "apex_muscle",
            stages = listOf(
                MissionStage(
                    title = "DISABLE CONVOY TRUCKS",
                    instruction = "Stop both armored highway transports!",
                    type = MissionObjectiveType.INTERCEPT_TARGETS,
                    targetPoints = listOf(Vec2(3840f, 1120f), Vec2(3120f, 1120f)),
                    spawnTargetsAsVehicles = true,
                    triggerWantedStars = 3,
                    timeLimitSeconds = 95f
                ),
                MissionStage(
                    title = "SHAKE THE SIRENS",
                    instruction = "Evade the highway patrol swarm.",
                    type = MissionObjectiveType.ESCAPE_WANTED
                ),
                MissionStage(
                    title = "DELIVER TO AIRSTRIP",
                    instruction = "Bring the score back to Sandy Hangar.",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(3480f, 420f))
                )
            )
        ),
        MissionDef(
            id = "m10_blitz_takedown",
            order = 10,
            title = "The Blitz Takedown",
            inspiredTag = "ARMORED CAR JOB",
            lead = CharacterId.MARCUS,
            crewSummary = "Marcus • Vincent • Rex",
            briefing = "All three leads unite! Ambush the armored cash carrier rolling through Downtown, recover the 3 bearer-bond bags, and survive a blistering 4-star lockdown!",
            cashReward = 480000L,
            respectReward = 1100L,
            goldTimeSeconds = 105,
            silverTimeSeconds = 155,
            startLocation = Vec2(1760f, 1780f),
            spawnVehicleSpecId = "kuruma_armored",
            stages = listOf(
                MissionStage(
                    title = "STOP ARMORED CARRIER",
                    instruction = "Ram and disable the Downtown security truck!",
                    type = MissionObjectiveType.INTERCEPT_TARGETS,
                    targetPoints = listOf(Vec2(2100f, 1780f)),
                    spawnTargetsAsVehicles = true,
                    triggerWantedStars = 3
                ),
                MissionStage(
                    title = "RECOVER BEARER BONDS",
                    instruction = "Snatch all 3 spilled vault bags under fire.",
                    type = MissionObjectiveType.COLLECT_CRATES,
                    targetPoints = listOf(
                        Vec2(1760f, 1480f),
                        Vec2(2440f, 1780f),
                        Vec2(2440f, 2120f)
                    ),
                    itemLabel = "BONDS",
                    triggerWantedStars = 4
                ),
                MissionStage(
                    title = "ESCAPE 4-STAR LOCKDOWN",
                    instruction = "Break out of Downtown and lose every cruiser!",
                    type = MissionObjectiveType.ESCAPE_WANTED
                )
            )
        ),
        MissionDef(
            id = "m11_coastal_score",
            order = 11,
            title = "Coastal Armored Job",
            inspiredTag = "HEAVY VAULT SCORE",
            lead = CharacterId.REX,
            crewSummary = "Marcus • Vincent • Rex",
            briefing = "Full crew, heavy plates. Hit the north coast bank depot, crack all 3 reserve chests, push through the 4-star blockade, and extract at the Port Santos pier.",
            cashReward = 750000L,
            respectReward = 1500L,
            goldTimeSeconds = 115,
            silverTimeSeconds = 165,
            startLocation = Vec2(1080f, 420f),
            spawnVehicleSpecId = "kuruma_armored",
            stages = listOf(
                MissionStage(
                    title = "RAID COASTAL VAULT",
                    instruction = "Sweep all 3 bullion lockers on the north avenue.",
                    type = MissionObjectiveType.COLLECT_CRATES,
                    targetPoints = listOf(
                        Vec2(1080f, 160f),
                        Vec2(1760f, 420f),
                        Vec2(2440f, 420f)
                    ),
                    itemLabel = "BULLION",
                    triggerWantedStars = 4
                ),
                MissionStage(
                    title = "FIGHT PAST GUARDS",
                    instruction = "Clear the 2 blockade guards on the south ramp.",
                    type = MissionObjectiveType.INTERCEPT_TARGETS,
                    targetPoints = listOf(Vec2(1080f, 1980f), Vec2(1080f, 2240f)),
                    spawnTargetsAsGuards = true,
                    triggerWantedStars = 4
                ),
                MissionStage(
                    title = "EXTRACT AT PIER",
                    instruction = "Deliver the haul to Port Santos Dock 4!",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(1420f, 3120f)),
                    timeLimitSeconds = 95f
                )
            )
        ),
        MissionDef(
            id = "m12_big_depository",
            order = 12,
            title = "The Big Depository",
            inspiredTag = "GRAND FINALE HEIST",
            lead = CharacterId.VINCENT,
            crewSummary = "Marcus • Vincent • Rex",
            briefing = "The score of a lifetime. Hit the Union Depository in the heart of Downtown, haul out all 5 gold bullion crates, survive a 5-star citywide chase, and fly rich from Sandy Hangar!",
            cashReward = 2500000L,
            respectReward = 3500L,
            goldTimeSeconds = 135,
            silverTimeSeconds = 200,
            startLocation = Vec2(2440f, 1780f),
            spawnVehicleSpecId = "ares_hyper",
            isFinale = true,
            stages = listOf(
                MissionStage(
                    title = "CRACK THE DEPOSITORY",
                    instruction = "Collect all 5 gold bullion crates around Union Depository!",
                    type = MissionObjectiveType.COLLECT_CRATES,
                    targetPoints = listOf(
                        Vec2(2440f, 1280f),
                        Vec2(2760f, 1120f),
                        Vec2(3120f, 1460f),
                        Vec2(2900f, 1780f),
                        Vec2(2440f, 1580f)
                    ),
                    itemLabel = "GOLD BAR",
                    triggerWantedStars = 5,
                    timeLimitSeconds = 110f
                ),
                MissionStage(
                    title = "BREAK 5-STAR MANHUNT",
                    instruction = "Outrun the entire SSPD force across Sol Santos!",
                    type = MissionObjectiveType.ESCAPE_WANTED
                ),
                MissionStage(
                    title = "GRAND EXTRACTION",
                    instruction = "Bring the gold to Sandy Flats Hangar to complete the story!",
                    type = MissionObjectiveType.DELIVER_TO_ZONE,
                    targetPoints = listOf(Vec2(3480f, 420f)),
                    timeLimitSeconds = 85f
                )
            )
        )
    )

    fun byId(id: String): MissionDef? = allMissions.firstOrNull { it.id == id }
}
