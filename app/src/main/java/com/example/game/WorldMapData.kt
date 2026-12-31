package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.data.CharacterId
import com.example.ui.theme.MarcusGreen
import com.example.ui.theme.RexOrange
import com.example.ui.theme.VincentBlue

object WorldMapData {
    const val WORLD_WIDTH = 4800f
    const val WORLD_HEIGHT = 3600f
    const val OCEAN_WIDTH = 560f
    const val BEACH_WIDTH = 280f

    val characters: Map<CharacterId, CharacterSpec> = mapOf(
        CharacterId.MARCUS to CharacterSpec(
            id = CharacterId.MARCUS,
            accent = MarcusGreen,
            specialName = "BULLET DRIFT",
            specialDesc = "Laser cornering + nitro burst",
            outfitColor = Color(0xFF1F7A4C),
            homeSpawn = Vec2(3160f, 2720f)
        ),
        CharacterId.VINCENT to CharacterSpec(
            id = CharacterId.VINCENT,
            accent = VincentBlue,
            specialName = "FOCUS TIME",
            specialDesc = "Tactical aim + slow enemies",
            outfitColor = Color(0xFF234D7A),
            homeSpawn = Vec2(1380f, 760f)
        ),
        CharacterId.REX to CharacterSpec(
            id = CharacterId.REX,
            accent = RexOrange,
            specialName = "FURY SURGE",
            specialDesc = "Heavy shield + ramming overdrive",
            outfitColor = Color(0xFFA85428),
            homeSpawn = Vec2(3960f, 760f)
        )
    )

    val vehicleSpecs: List<VehicleSpec> = listOf(
        VehicleSpec(
            id = "veloce_gt",
            name = "Veloce GT",
            vClass = VehicleClass.COUPE,
            price = 0L,
            maxSpeed = 590f,
            accel = 490f,
            turnRate = 3.2f,
            maxHealth = 115f,
            width = 30f,
            length = 56f,
            defaultColor = Color(0xFF2DC66D),
            stripeColor = Color(0xFFF5F8FA),
            tagline = "Starter street coupe • Agile & loud"
        ),
        VehicleSpec(
            id = "apex_muscle",
            name = "Dominator V8",
            vClass = VehicleClass.MUSCLE,
            price = 45000L,
            maxSpeed = 620f,
            accel = 540f,
            turnRate = 2.9f,
            maxHealth = 135f,
            width = 32f,
            length = 58f,
            defaultColor = Color(0xFFEA580C),
            stripeColor = Color(0xFF111827),
            tagline = "Burnout classic built for city drifts"
        ),
        VehicleSpec(
            id = "sol_suv",
            name = "Paladin SUV",
            vClass = VehicleClass.SUV,
            price = 75000L,
            maxSpeed = 540f,
            accel = 440f,
            turnRate = 2.6f,
            maxHealth = 195f,
            width = 36f,
            length = 64f,
            defaultColor = Color(0xFFDC2626),
            tagline = "Vinecrest mansion favorite • Heavy bumper"
        ),
        VehicleSpec(
            id = "sand_buggy",
            name = "Dune Reaper",
            vClass = VehicleClass.BUGGY,
            price = 95000L,
            maxSpeed = 635f,
            accel = 610f,
            turnRate = 3.8f,
            maxHealth = 125f,
            width = 30f,
            length = 50f,
            defaultColor = Color(0xFFF5B72F),
            stripeColor = Color(0xFF1F2937),
            tagline = "Sandy Flats terror • Razor steering"
        ),
        VehicleSpec(
            id = "heist_van",
            name = "Phantom Van",
            vClass = VehicleClass.VAN,
            price = 120000L,
            maxSpeed = 520f,
            accel = 410f,
            turnRate = 2.4f,
            maxHealth = 230f,
            width = 38f,
            length = 68f,
            defaultColor = Color(0xFF334155),
            tagline = "Crew vault carrier • Spacious & tough"
        ),
        VehicleSpec(
            id = "sol_spyder",
            name = "Centauri R",
            vClass = VehicleClass.HYPERCAR,
            price = 280000L,
            maxSpeed = 740f,
            accel = 670f,
            turnRate = 3.6f,
            maxHealth = 140f,
            width = 32f,
            length = 60f,
            defaultColor = Color(0xFF38BDF8),
            stripeColor = Color(0xFFFFFFFF),
            tagline = "Downtown exotic • Outruns any cruiser"
        ),
        VehicleSpec(
            id = "kuruma_armored",
            name = "Bastion Armored",
            vClass = VehicleClass.ARMORED,
            price = 450000L,
            maxSpeed = 610f,
            accel = 530f,
            turnRate = 2.8f,
            maxHealth = 360f,
            width = 36f,
            length = 64f,
            defaultColor = Color(0xFF1E293B),
            stripeColor = Color(0xFFF5B72F),
            tagline = "Bullet-resistant heist getaway beast"
        ),
        VehicleSpec(
            id = "ares_hyper",
            name = "Ares Hyper X",
            vClass = VehicleClass.HYPERCAR,
            price = 950000L,
            maxSpeed = 820f,
            accel = 760f,
            turnRate = 3.9f,
            maxHealth = 190f,
            width = 32f,
            length = 62f,
            defaultColor = Color(0xFFFACC15),
            stripeColor = Color(0xFF0A0D12),
            tagline = "Ultimate Depository escape rocket"
        ),
        VehicleSpec(
            id = "police_cruiser",
            name = "SSPD Cruiser",
            vClass = VehicleClass.POLICE,
            price = 0L,
            maxSpeed = 590f,
            accel = 500f,
            turnRate = 3.1f,
            maxHealth = 135f,
            width = 31f,
            length = 57f,
            defaultColor = Color(0xFF111827),
            stripeColor = Color(0xFFF8FAFC),
            tagline = "Patrol interceptor"
        )
    )

    val vehicleSpecMap: Map<String, VehicleSpec> = vehicleSpecs.associateBy { it.id }

    val districts: List<District> = listOf(
        District(
            id = "beach",
            name = "Sol Beach & Pier",
            minX = 560f, minY = 0f, maxX = 1120f, maxY = 2300f,
            groundColor = Color(0xFFD8BE8B),
            labelCenter = Vec2(820f, 1280f)
        ),
        District(
            id = "hills",
            name = "Vinecrest Hills",
            minX = 1120f, minY = 0f, maxX = 2900f, maxY = 1120f,
            groundColor = Color(0xFF53754C),
            labelCenter = Vec2(1880f, 520f)
        ),
        District(
            id = "desert",
            name = "Sandy Flats",
            minX = 2900f, minY = 0f, maxX = 4800f, maxY = 1480f,
            groundColor = Color(0xFFB59264),
            labelCenter = Vec2(3940f, 540f)
        ),
        District(
            id = "downtown",
            name = "Downtown Financial",
            minX = 1120f, minY = 1120f, maxX = 2900f, maxY = 2420f,
            groundColor = Color(0xFF474E58),
            labelCenter = Vec2(2020f, 1740f)
        ),
        District(
            id = "grove",
            name = "Grove South",
            minX = 2900f, minY = 1480f, maxX = 4800f, maxY = 3600f,
            groundColor = Color(0xFF54634A),
            labelCenter = Vec2(3620f, 2560f)
        ),
        District(
            id = "port",
            name = "Port Santos",
            minX = 560f, minY = 2300f, maxX = 2900f, maxY = 3600f,
            groundColor = Color(0xFF4B525C),
            labelCenter = Vec2(1680f, 2940f)
        )
    )

    // Wide, super-clean avenues aligned on predictable coordinates so traffic & GPS glide seamlessly
    val roadVerticalXs = listOf(1080f, 1760f, 2440f, 3120f, 3840f, 4440f)
    val roadHorizontalYs = listOf(420f, 1120f, 1780f, 2460f, 3120f)
    const val ROAD_WIDTH = 136f
    const val HIGHWAY_WIDTH = 172f

    val roads: List<RoadLine> = buildList {
        roadVerticalXs.forEach { rx ->
            add(RoadLine(rx, 80f, rx, WORLD_HEIGHT - 80f, if (rx == 1080f || rx == 3120f) HIGHWAY_WIDTH else ROAD_WIDTH, isHighway = rx == 1080f || rx == 3120f))
        }
        roadHorizontalYs.forEach { ry ->
            add(RoadLine(920f, ry, WORLD_WIDTH - 80f, ry, if (ry == 1120f || ry == 2460f) HIGHWAY_WIDTH else ROAD_WIDTH, isHighway = ry == 1120f || ry == 2460f))
        }
        // Beach boardwalk pier extending into the ocean
        add(RoadLine(220f, 1540f, 1080f, 1540f, 96f, isHighway = false))
    }

    val payNSprays: List<PayNSpray> = listOf(
        PayNSpray("pns_downtown", 2100f, 2240f, "Sol Customs Downtown"),
        PayNSpray("pns_grove", 3480f, 2940f, "Grove Respray"),
        PayNSpray("pns_desert", 3480f, 920f, "Sandy Garage")
    )

    // Landmark buildings carefully positioned inside blocks (never overlapping road corridors!)
    val buildings: List<Building> = listOf(
        // Vinecrest Hills (North-West luxury villas)
        Building("v_villa", 1220f, 560f, 400f, 230f, 38f, Color(0xFFE7DFD1), Color(0xFFB5A894), Color(0xFF38BDF8), BuildingStyle.MANSION, "VINCENT VILLA"),
        Building("v_mansion2", 1900f, 560f, 380f, 210f, 34f, Color(0xFFEADFCC), Color(0xFFAC9D89), Color(0xFFF5B72F), BuildingStyle.MANSION, "VINECREST ESTATE"),
        Building("v_club", 2580f, 560f, 380f, 220f, 30f, Color(0xFFD6CEC2), Color(0xFF9C9283), Color(0xFF2DC66D), BuildingStyle.MANSION),
        Building("v_north1", 1240f, 120f, 380f, 170f, 36f, Color(0xFFDED4C3), Color(0xFF9E9281), style = BuildingStyle.MANSION),
        Building("v_north2", 1920f, 120f, 380f, 170f, 40f, Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF38BDF8), BuildingStyle.GLASS_TOWER),
        Building("v_north3", 2580f, 120f, 360f, 170f, 32f, Color(0xFFDED2BE), Color(0xFF9F917C), style = BuildingStyle.MANSION),

        // Sandy Flats (North-East desert & airstrip hangar)
        Building("d_hangar1", 3280f, 120f, 420f, 190f, 34f, Color(0xFF8C7B65), Color(0xFF5A4E3E), Color(0xFFFB923C), BuildingStyle.HANGAR, "SANDY HANGAR"),
        Building("d_motel", 3280f, 580f, 340f, 180f, 26f, Color(0xFFC2956D), Color(0xFF7D5D42), Color(0xFFEF4444), BuildingStyle.SHOP, "DESERT MOTEL"),
        Building("d_tower", 3980f, 120f, 320f, 170f, 48f, Color(0xFF94A3B8), Color(0xFF475569), Color(0xFFF5B72F), BuildingStyle.HANGAR, "AIRSTRIP OPS"),
        Building("d_bunker", 3980f, 560f, 340f, 230f, 28f, Color(0xFF7C6F64), Color(0xFF4A423A), Color(0xFFFB923C), BuildingStyle.WAREHOUSE, "OUTPOST"),
        Building("d_depot", 3280f, 1260f, 380f, 240f, 30f, Color(0xFF6E7780), Color(0xFF3F464D), style = BuildingStyle.WAREHOUSE),
        Building("d_outpost2", 3980f, 1260f, 340f, 220f, 28f, Color(0xFF8C6D46), Color(0xFF59442A), style = BuildingStyle.WAREHOUSE),

        // Downtown Financial (Center tall skyscrapers, Jewelers & Union Depository!)
        Building("dt_maze", 1900f, 1260f, 400f, 360f, 120f, Color(0xFF334155), Color(0xFF1E293B), Color(0xFF38BDF8), BuildingStyle.GLASS_TOWER, "SOL TOWER"),
        Building("dt_union", 2580f, 1260f, 380f, 360f, 88f, Color(0xFF475569), Color(0xFF283548), Color(0xFFF5B72F), BuildingStyle.BANK_VAULT, "UNION DEPOSITORY"),
        Building("dt_jewel", 1220f, 1260f, 390f, 210f, 54f, Color(0xFF3B4A5E), Color(0xFF1E293B), Color(0xFFFACC15), BuildingStyle.BANK_VAULT, "SOL JEWELERS"),
        Building("dt_dealer", 1220f, 1920f, 400f, 210f, 42f, Color(0xFF2D3A4B), Color(0xFF161F2C), Color(0xFF2DC66D), BuildingStyle.DEALERSHIP, "AUTO REPO"),
        Building("dt_plaza", 1900f, 1920f, 400f, 210f, 92f, Color(0xFF3E4C5E), Color(0xFF1C2530), Color(0xFFFB923C), BuildingStyle.SKYSCRAPER, "ARCADE PLAZA"),
        Building("dt_west", 2580f, 1920f, 380f, 340f, 76f, Color(0xFF334155), Color(0xFF19222E), Color(0xFF38BDF8), BuildingStyle.GLASS_TOWER, "METRO BANK"),

        // Grove South (South-East neighborhood & Marcus's safehouse)
        Building("g_home", 3280f, 1920f, 360f, 210f, 26f, Color(0xFF567D5B), Color(0xFF354F38), Color(0xFF2DC66D), BuildingStyle.HOUSE, "GROVE SAFE"),
        Building("g_apt1", 3980f, 1920f, 340f, 260f, 52f, Color(0xFF7B6B5C), Color(0xFF4D4238), Color(0xFFF5B72F), BuildingStyle.SKYSCRAPER),
        Building("g_shop1", 3280f, 2620f, 340f, 190f, 28f, Color(0xFF6B7280), Color(0xFF374151), Color(0xFF2DC66D), BuildingStyle.SHOP, "GROVE MART"),
        Building("g_block2", 3980f, 2620f, 340f, 320f, 38f, Color(0xFF8C7D6B), Color(0xFF574C40), style = BuildingStyle.HOUSE),
        Building("g_south1", 3280f, 3260f, 400f, 200f, 28f, Color(0xFF5B6B58), Color(0xFF384236), style = BuildingStyle.HOUSE),
        Building("g_south2", 3980f, 3260f, 340f, 200f, 32f, Color(0xFF6B5D51), Color(0xFF41372F), style = BuildingStyle.SHOP),

        // Port Santos (South-West shipping docks & cargo warehouses)
        Building("p_dock1", 1220f, 2600f, 380f, 320f, 36f, Color(0xFF52606D), Color(0xFF2D3748), Color(0xFFEA7B2A), BuildingStyle.WAREHOUSE, "PORT DOCK 4"),
        Building("p_dock2", 1900f, 2600f, 400f, 320f, 38f, Color(0xFF4B5563), Color(0xFF1F2937), Color(0xFF38BDF8), BuildingStyle.WAREHOUSE, "CARGO BAY 7"),
        Building("p_dock3", 2580f, 2600f, 380f, 320f, 36f, Color(0xFF57534E), Color(0xFF292524), Color(0xFFF5B72F), BuildingStyle.WAREHOUSE, "CRANE DEPOT"),
        Building("p_south", 1220f, 3260f, 400f, 200f, 30f, Color(0xFF3F4A59), Color(0xFF1F2731), style = BuildingStyle.WAREHOUSE),
        Building("p_south2", 1900f, 3260f, 400f, 200f, 32f, Color(0xFF4A5568), Color(0xFF242C38), style = BuildingStyle.WAREHOUSE),
        Building("p_south3", 2580f, 3260f, 380f, 200f, 28f, Color(0xFF4E5B69), Color(0xFF29323C), style = BuildingStyle.WAREHOUSE)
    )

    val palmTrees: List<PalmTree> = buildList {
        // Beachfront palms
        for (i in 0 until 22) {
            val y = 160f + i * 145f
            if (kotlin.math.abs(y - 1540f) > 100f) {
                add(PalmTree(880f + (i % 3) * 32f, y, 0.9f + (i % 4) * 0.12f, i * 1.3f))
            }
        }
        // Vinecrest boulevard palms
        listOf(1180f, 1580f, 1860f, 2320f, 2540f, 2940f).forEachIndexed { idx, x ->
            add(PalmTree(x, 960f, 1.05f, idx * 2.1f))
            add(PalmTree(x, 1240f, 0.95f, idx * 1.7f))
        }
        // Downtown & Grove accents
        listOf(
            Vec2(3200f, 1860f), Vec2(3680f, 1860f), Vec2(3220f, 2560f), Vec2(3720f, 2560f),
            Vec2(1180f, 2240f), Vec2(1660f, 2240f), Vec2(2360f, 2240f), Vec2(3000f, 2240f),
            Vec2(960f, 960f), Vec2(960f, 2100f), Vec2(960f, 2880f)
        ).forEachIndexed { idx, p ->
            add(PalmTree(p.x, p.y, 1.0f, idx * 0.9f))
        }
    }

    fun districtAt(pos: Vec2): District {
        return districts.firstOrNull {
            pos.x in it.minX..it.maxX && pos.y in it.minY..it.maxY
        } ?: districts.first()
    }
}
