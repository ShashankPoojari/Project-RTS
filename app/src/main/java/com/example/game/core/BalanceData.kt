package com.example.game.core

data class UnitDefinition(
    val type: UnitType,
    val domain: Domain,
    val armorClass: ArmorClass,
    val weaponClass: WeaponClass,
    val maxHp: Float,
    val armor: Float,
    val speed: Float,           // world units per second
    val turnSpeed: Float,       // radians per second
    val attackRange: Float,     // world units
    val sightRange: Float,      // world units
    val attackDamage: Float,
    val attackCooldown: Float,  // seconds
    val splashRadius: Float,
    val projectileSpeed: Float,
    val canHitGround: Boolean,
    val canHitAir: Boolean,
    val creditCost: Int,
    val buildTime: Float,       // seconds
    val radius: Float,          // collision & art base radius
    val isBuilder: Boolean = false,
    val buildRange: Float = 0f,
    val buildPower: Float = 0f,
    val isRepairer: Boolean = false,
    val repairRate: Float = 0f,
    val producedBy: BuildingType,
    val requiresRareOre: Boolean = false,
    val maxPerFaction: Int = 999,
    val roleSummary: String
)

data class BuildingDefinition(
    val type: BuildingType,
    val maxHp: Float,
    val armor: Float,
    val creditCost: Int,
    val buildTime: Float,
    val powerDelta: Int,        // positive = generates, negative = consumes
    val creditIncomePerSec: Float,
    val sightRange: Float,
    val tileSize: Int,          // 1, 2, or 3 tiles wide
    val radius: Float,
    val isDefense: Boolean = false,
    val attackRange: Float = 0f,
    val attackDamage: Float = 0f,
    val attackCooldown: Float = 1f,
    val weaponClass: WeaponClass = WeaponClass.NONE,
    val canHitGround: Boolean = false,
    val canHitAir: Boolean = false,
    val projectileSpeed: Float = 18f,
    val shieldRadius: Float = 0f,
    val maxShield: Float = 0f,
    val shieldRegenPerSec: Float = 0f,
    val requiresResourcePool: Boolean = false,
    val requiresRareOrePool: Boolean = false,
    val canUpgradeToTier: Int = 1,
    val tier2UpgradeCost: Int = 0,
    val tier3UpgradeCost: Int = 0,
    val description: String
)

object BalanceData {
    const val TILE_SIZE = 32f
    const val HQ_RECOVERY_INCOME_PER_SEC = 7.5f
    const val LOW_POWER_EFFICIENCY_FLOOR = 0.42f
    const val CANCEL_REFUND_RATIO = 0.80f

    // Anti-turret-spam configurable limits
    const val MAX_DEFENSES_PER_BUILDER_ZONE = 6
    const val DEFENSE_ZONE_CHECK_RADIUS = 190f
    const val MAX_TOTAL_DEFENSES_PER_FACTION = 24

    // Superweapon config
    const val MISSILE_CHARGE_TIME_SEC = 95f
    const val MISSILE_BLAST_RADIUS = 175f
    const val MISSILE_DAMAGE = 950f
    const val MISSILE_FLIGHT_SPEED = 240f

    // Mega Project victory hold duration
    const val MEGA_PROJECT_HOLD_SECONDS = 60f
    const val ARMS_RACE_REQUIRED_UNITS = 25

    val units: Map<UnitType, UnitDefinition> = mapOf(
        // === TIER 1 ===
        UnitType.ENGINEER_TRUCK to UnitDefinition(
            type = UnitType.ENGINEER_TRUCK,
            domain = Domain.GROUND,
            armorClass = ArmorClass.LIGHT,
            weaponClass = WeaponClass.REPAIR_BEAM,
            maxHp = 135f, armor = 2f, speed = 58f, turnSpeed = 5.5f,
            attackRange = 0f, sightRange = 175f, attackDamage = 0f, attackCooldown = 1f,
            splashRadius = 0f, projectileSpeed = 0f, canHitGround = false, canHitAir = false,
            creditCost = 140, buildTime = 5.0f, radius = 11f,
            isBuilder = true, buildRange = 155f, buildPower = 1.0f, isRepairer = true, repairRate = 18f,
            producedBy = BuildingType.HQ,
            roleSummary = "Constructs base structures and repairs within range"
        ),
        UnitType.SCOUT_BUGGY to UnitDefinition(
            type = UnitType.SCOUT_BUGGY,
            domain = Domain.GROUND,
            armorClass = ArmorClass.LIGHT,
            weaponClass = WeaponClass.CANNON,
            maxHp = 95f, armor = 1f, speed = 104f, turnSpeed = 7.5f,
            attackRange = 115f, sightRange = 275f, attackDamage = 13f, attackCooldown = 0.65f,
            splashRadius = 0f, projectileSpeed = 320f, canHitGround = true, canHitAir = false,
            creditCost = 110, buildTime = 3.5f, radius = 9f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Fast ground recon; punishes exposed artillery"
        ),
        UnitType.SCOUT_PLANE to UnitDefinition(
            type = UnitType.SCOUT_PLANE,
            domain = Domain.AIR,
            armorClass = ArmorClass.AIRCRAFT,
            weaponClass = WeaponClass.CANNON,
            maxHp = 85f, armor = 0f, speed = 138f, turnSpeed = 6.0f,
            attackRange = 95f, sightRange = 350f, attackDamage = 8f, attackCooldown = 0.8f,
            splashRadius = 0f, projectileSpeed = 340f, canHitGround = true, canHitAir = true,
            creditCost = 135, buildTime = 4.0f, radius = 10f,
            producedBy = BuildingType.AIR_FACTORY,
            roleSummary = "High-speed aerial scout with wide fog-of-war vision"
        ),
        UnitType.LIGHT_TANK to UnitDefinition(
            type = UnitType.LIGHT_TANK,
            domain = Domain.GROUND,
            armorClass = ArmorClass.LIGHT,
            weaponClass = WeaponClass.CANNON,
            maxHp = 215f, armor = 5f, speed = 68f, turnSpeed = 4.8f,
            attackRange = 135f, sightRange = 195f, attackDamage = 26f, attackCooldown = 1.05f,
            splashRadius = 0f, projectileSpeed = 290f, canHitGround = true, canHitAir = false,
            creditCost = 190, buildTime = 5.5f, radius = 11.5f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Versatile frontline armour; beats light vehicles & artillery"
        ),

        // === TIER 2 ===
        UnitType.HEAVY_ENGINEER to UnitDefinition(
            type = UnitType.HEAVY_ENGINEER,
            domain = Domain.GROUND,
            armorClass = ArmorClass.HEAVY,
            weaponClass = WeaponClass.REPAIR_BEAM,
            maxHp = 290f, armor = 8f, speed = 52f, turnSpeed = 4.2f,
            attackRange = 0f, sightRange = 205f, attackDamage = 0f, attackCooldown = 1f,
            splashRadius = 0f, projectileSpeed = 0f, canHitGround = false, canHitAir = false,
            creditCost = 310, buildTime = 7.5f, radius = 13f,
            isBuilder = true, buildRange = 195f, buildPower = 1.85f, isRepairer = true, repairRate = 32f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Armored builder with rapid construction & extended reach"
        ),
        UnitType.HEAVY_TANK to UnitDefinition(
            type = UnitType.HEAVY_TANK,
            domain = Domain.GROUND,
            armorClass = ArmorClass.HEAVY,
            weaponClass = WeaponClass.HEAVY_CANNON,
            maxHp = 490f, armor = 14f, speed = 48f, turnSpeed = 3.4f,
            attackRange = 165f, sightRange = 210f, attackDamage = 58f, attackCooldown = 1.45f,
            splashRadius = 12f, projectileSpeed = 270f, canHitGround = true, canHitAir = false,
            creditCost = 420, buildTime = 9.0f, radius = 14f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Main battle tank; crushes light vehicles and enemy armor"
        ),
        UnitType.HOVER_TANK to UnitDefinition(
            type = UnitType.HOVER_TANK,
            domain = Domain.HOVER,
            armorClass = ArmorClass.LIGHT,
            weaponClass = WeaponClass.CANNON,
            maxHp = 280f, armor = 7f, speed = 82f, turnSpeed = 5.6f,
            attackRange = 150f, sightRange = 215f, attackDamage = 34f, attackCooldown = 1.0f,
            splashRadius = 0f, projectileSpeed = 300f, canHitGround = true, canHitAir = false,
            creditCost = 340, buildTime = 7.0f, radius = 12f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Amphibious hovercraft; crosses water and flanks choke points"
        ),
        UnitType.FLAK_TRUCK to UnitDefinition(
            type = UnitType.FLAK_TRUCK,
            domain = Domain.GROUND,
            armorClass = ArmorClass.LIGHT,
            weaponClass = WeaponClass.ANTI_AIR,
            maxHp = 195f, armor = 4f, speed = 72f, turnSpeed = 5.5f,
            attackRange = 195f, sightRange = 235f, attackDamage = 28f, attackCooldown = 0.55f,
            splashRadius = 18f, projectileSpeed = 380f, canHitGround = false, canHitAir = true,
            creditCost = 250, buildTime = 6.0f, radius = 11f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Rapid-fire mobile anti-air flak screen"
        ),
        UnitType.MISSILE_LAUNCHER to UnitDefinition(
            type = UnitType.MISSILE_LAUNCHER,
            domain = Domain.GROUND,
            armorClass = ArmorClass.LIGHT,
            weaponClass = WeaponClass.ANTI_AIR,
            maxHp = 230f, armor = 5f, speed = 56f, turnSpeed = 4.5f,
            attackRange = 265f, sightRange = 275f, attackDamage = 62f, attackCooldown = 1.6f,
            splashRadius = 14f, projectileSpeed = 340f, canHitGround = true, canHitAir = true,
            creditCost = 360, buildTime = 7.5f, radius = 12f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Long-range SAM launcher; shreds bombers and gunships"
        ),
        UnitType.MOBILE_ARTILLERY to UnitDefinition(
            type = UnitType.MOBILE_ARTILLERY,
            domain = Domain.GROUND,
            armorClass = ArmorClass.ARTILLERY,
            weaponClass = WeaponClass.ARTILLERY_SHELL,
            maxHp = 185f, armor = 3f, speed = 44f, turnSpeed = 3.2f,
            attackRange = 310f, sightRange = 205f, attackDamage = 82f, attackCooldown = 2.8f,
            splashRadius = 38f, projectileSpeed = 200f, canHitGround = true, canHitAir = false,
            creditCost = 410, buildTime = 8.5f, radius = 12.5f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Long-range siege artillery; outranges turrets, fragile up close"
        ),
        UnitType.GUNSHIP to UnitDefinition(
            type = UnitType.GUNSHIP,
            domain = Domain.AIR,
            armorClass = ArmorClass.AIRCRAFT,
            weaponClass = WeaponClass.AIR_STRIKE,
            maxHp = 260f, armor = 5f, speed = 94f, turnSpeed = 5.0f,
            attackRange = 165f, sightRange = 245f, attackDamage = 36f, attackCooldown = 0.85f,
            splashRadius = 10f, projectileSpeed = 310f, canHitGround = true, canHitAir = true,
            creditCost = 390, buildTime = 8.0f, radius = 12.5f,
            producedBy = BuildingType.AIR_FACTORY,
            roleSummary = "Hovering attack gunship; melts tanks without AA cover"
        ),
        UnitType.BOMBER to UnitDefinition(
            type = UnitType.BOMBER,
            domain = Domain.AIR,
            armorClass = ArmorClass.AIRCRAFT,
            weaponClass = WeaponClass.AIR_STRIKE,
            maxHp = 240f, armor = 4f, speed = 114f, turnSpeed = 4.2f,
            attackRange = 140f, sightRange = 260f, attackDamage = 115f, attackCooldown = 2.6f,
            splashRadius = 42f, projectileSpeed = 220f, canHitGround = true, canHitAir = false,
            creditCost = 460, buildTime = 9.0f, radius = 13.5f,
            producedBy = BuildingType.AIR_FACTORY,
            roleSummary = "Tactical strike bomber; punishes artillery and heavy armor"
        ),
        UnitType.REPAIR_VEHICLE to UnitDefinition(
            type = UnitType.REPAIR_VEHICLE,
            domain = Domain.GROUND,
            armorClass = ArmorClass.LIGHT,
            weaponClass = WeaponClass.REPAIR_BEAM,
            maxHp = 220f, armor = 6f, speed = 64f, turnSpeed = 5.0f,
            attackRange = 130f, sightRange = 185f, attackDamage = 0f, attackCooldown = 0.5f,
            splashRadius = 0f, projectileSpeed = 0f, canHitGround = false, canHitAir = false,
            creditCost = 280, buildTime = 6.5f, radius = 11.5f,
            isRepairer = true, repairRate = 38f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Field support unit; continuously repairs damaged friendly forces"
        ),

        // === TIER 3 ===
        UnitType.SIEGE_WALKER to UnitDefinition(
            type = UnitType.SIEGE_WALKER,
            domain = Domain.GROUND,
            armorClass = ArmorClass.HEAVY,
            weaponClass = WeaponClass.HEAVY_CANNON,
            maxHp = 980f, armor = 22f, speed = 42f, turnSpeed = 2.8f,
            attackRange = 215f, sightRange = 240f, attackDamage = 112f, attackCooldown = 1.55f,
            splashRadius = 24f, projectileSpeed = 280f, canHitGround = true, canHitAir = false,
            creditCost = 880, buildTime = 14.0f, radius = 16.5f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Heavy bipedal assault mech; breaks fortified battle lines"
        ),
        UnitType.ROCKET_BATTERY to UnitDefinition(
            type = UnitType.ROCKET_BATTERY,
            domain = Domain.GROUND,
            armorClass = ArmorClass.ARTILLERY,
            weaponClass = WeaponClass.ARTILLERY_SHELL,
            maxHp = 320f, armor = 6f, speed = 38f, turnSpeed = 2.6f,
            attackRange = 390f, sightRange = 230f, attackDamage = 145f, attackCooldown = 3.6f,
            splashRadius = 56f, projectileSpeed = 220f, canHitGround = true, canHitAir = false,
            creditCost = 840, buildTime = 13.5f, radius = 14.5f,
            producedBy = BuildingType.LAND_FACTORY,
            roleSummary = "Saturation rocket artillery; obliterates static defenses"
        ),
        UnitType.HEAVY_BOMBER to UnitDefinition(
            type = UnitType.HEAVY_BOMBER,
            domain = Domain.AIR,
            armorClass = ArmorClass.AIRCRAFT,
            weaponClass = WeaponClass.AIR_STRIKE,
            maxHp = 540f, armor = 10f, speed = 96f, turnSpeed = 3.2f,
            attackRange = 170f, sightRange = 290f, attackDamage = 215f, attackCooldown = 3.1f,
            splashRadius = 64f, projectileSpeed = 215f, canHitGround = true, canHitAir = false,
            creditCost = 960, buildTime = 15.0f, radius = 17f,
            producedBy = BuildingType.AIR_FACTORY,
            roleSummary = "Strategic heavy bomber; devastating payload vs bases & armor"
        ),
        UnitType.COLOSSUS_WALKER to UnitDefinition(
            type = UnitType.COLOSSUS_WALKER,
            domain = Domain.GROUND,
            armorClass = ArmorClass.MEGA,
            weaponClass = WeaponClass.MEGA_BEAM,
            maxHp = 3400f, armor = 32f, speed = 32f, turnSpeed = 2.0f,
            attackRange = 285f, sightRange = 320f, attackDamage = 240f, attackCooldown = 1.65f,
            splashRadius = 52f, projectileSpeed = 360f, canHitGround = true, canHitAir = true,
            creditCost = 2400, buildTime = 26.0f, radius = 23f,
            producedBy = BuildingType.LAND_FACTORY,
            requiresRareOre = true,
            maxPerFaction = 1,
            roleSummary = "Experimental Tier 3 mega walker; requires Rare-Ore Mine (max 1)"
        )
    )

    val buildings: Map<BuildingType, BuildingDefinition> = mapOf(
        BuildingType.HQ to BuildingDefinition(
            type = BuildingType.HQ,
            maxHp = 2600f, armor = 18f, creditCost = 0, buildTime = 1f,
            powerDelta = 25, creditIncomePerSec = HQ_RECOVERY_INCOME_PER_SEC,
            sightRange = 310f, tileSize = 3, radius = 34f,
            attackRange = 180f, attackDamage = 24f, attackCooldown = 1.1f,
            weaponClass = WeaponClass.CANNON, canHitGround = true, canHitAir = true,
            description = "Command nexus. Provides passive recovery credits and builds Engineers."
        ),
        BuildingType.EXTRACTOR to BuildingDefinition(
            type = BuildingType.EXTRACTOR,
            maxHp = 520f, armor = 8f, creditCost = 220, buildTime = 6.5f,
            powerDelta = -5, creditIncomePerSec = 14f,
            sightRange = 170f, tileSize = 2, radius = 22f,
            requiresResourcePool = true,
            description = "Extracts steady credits from resource deposits."
        ),
        BuildingType.RARE_ORE_MINE to BuildingDefinition(
            type = BuildingType.RARE_ORE_MINE,
            maxHp = 760f, armor = 12f, creditCost = 520, buildTime = 11f,
            powerDelta = -18, creditIncomePerSec = 26f,
            sightRange = 200f, tileSize = 2, radius = 24f,
            requiresRareOrePool = true,
            description = "High-yield rare ore mine. Required to build the Colossus Walker."
        ),
        BuildingType.GENERATOR to BuildingDefinition(
            type = BuildingType.GENERATOR,
            maxHp = 420f, armor = 6f, creditCost = 180, buildTime = 5.5f,
            powerDelta = 40, creditIncomePerSec = 0f,
            sightRange = 160f, tileSize = 2, radius = 21f,
            description = "Generates +40 Power for factories, radar, and defenses."
        ),
        BuildingType.LAND_FACTORY to BuildingDefinition(
            type = BuildingType.LAND_FACTORY,
            maxHp = 1150f, armor = 12f, creditCost = 420, buildTime = 9.0f,
            powerDelta = -15, creditIncomePerSec = 0f,
            sightRange = 220f, tileSize = 3, radius = 30f,
            canUpgradeToTier = 3, tier2UpgradeCost = 580, tier3UpgradeCost = 1150,
            description = "Produces land & hover units. Upgrade in place to unlock Tier 2 & 3."
        ),
        BuildingType.AIR_FACTORY to BuildingDefinition(
            type = BuildingType.AIR_FACTORY,
            maxHp = 980f, armor = 10f, creditCost = 540, buildTime = 10.5f,
            powerDelta = -22, creditIncomePerSec = 0f,
            sightRange = 250f, tileSize = 3, radius = 30f,
            canUpgradeToTier = 3, tier2UpgradeCost = 0, tier3UpgradeCost = 1050,
            description = "Produces recon planes, gunships, and bombers. Upgrade to Tier 3."
        ),
        // === 5 DEFENSIVE STRUCTURES ===
        BuildingType.GUN_TURRET to BuildingDefinition(
            type = BuildingType.GUN_TURRET,
            maxHp = 520f, armor = 12f, creditCost = 210, buildTime = 5.5f,
            powerDelta = -12, creditIncomePerSec = 0f,
            sightRange = 225f, tileSize = 1, radius = 17f,
            isDefense = true, attackRange = 210f, attackDamage = 32f, attackCooldown = 0.85f,
            weaponClass = WeaponClass.CANNON, canHitGround = true, canHitAir = false,
            projectileSpeed = 320f,
            description = "Automated ground defense cannon. Vulnerable to long-range artillery."
        ),
        BuildingType.WALL to BuildingDefinition(
            type = BuildingType.WALL,
            maxHp = 780f, armor = 22f, creditCost = 70, buildTime = 2.5f,
            powerDelta = 0, creditIncomePerSec = 0f,
            sightRange = 115f, tileSize = 1, radius = 15f,
            isDefense = true,
            description = "Reinforced barrier blocking ground advances and choke points."
        ),
        BuildingType.AA_TURRET to BuildingDefinition(
            type = BuildingType.AA_TURRET,
            maxHp = 480f, armor = 10f, creditCost = 260, buildTime = 6.5f,
            powerDelta = -16, creditIncomePerSec = 0f,
            sightRange = 290f, tileSize = 1, radius = 17f,
            isDefense = true, attackRange = 280f, attackDamage = 52f, attackCooldown = 0.9f,
            weaponClass = WeaponClass.ANTI_AIR, canHitGround = false, canHitAir = true,
            projectileSpeed = 390f,
            description = "High-velocity SAM emplacement targeting enemy aircraft."
        ),
        BuildingType.RADAR to BuildingDefinition(
            type = BuildingType.RADAR,
            maxHp = 400f, armor = 6f, creditCost = 290, buildTime = 7.0f,
            powerDelta = -20, creditIncomePerSec = 0f,
            sightRange = 540f, tileSize = 2, radius = 20f,
            isDefense = true,
            description = "Long-range sensor array clearing huge sectors of fog of war."
        ),
        BuildingType.SHIELD_TOWER to BuildingDefinition(
            type = BuildingType.SHIELD_TOWER,
            maxHp = 650f, armor = 12f, creditCost = 620, buildTime = 11.0f,
            powerDelta = -35, creditIncomePerSec = 0f,
            sightRange = 220f, tileSize = 2, radius = 22f,
            isDefense = true, shieldRadius = 155f, maxShield = 950f, shieldRegenPerSec = 22f,
            description = "Projects a regenerating energy dome absorbing incoming fire."
        ),
        // === OPTIONAL SUPERWEAPON ===
        BuildingType.MISSILE_SILO to BuildingDefinition(
            type = BuildingType.MISSILE_SILO,
            maxHp = 1400f, armor = 16f, creditCost = 1650, buildTime = 18.0f,
            powerDelta = -45, creditIncomePerSec = 0f,
            sightRange = 240f, tileSize = 3, radius = 28f,
            isDefense = false,
            description = "Tactical ballistic missile silo. Charges a devastating warhead."
        )
    )

    /**
     * Counter matrix encoding the GDD's combat rules:
     * - Tanks (CANNON/HEAVY_CANNON) beat light vehicles & artillery at close range
     * - Air strikes (AIR_STRIKE) punish heavy armor & artillery without AA
     * - Anti-air (ANTI_AIR) shreds aircraft
     * - Artillery (ARTILLERY_SHELL) punishes turrets/structures and slow heavy armor
     */
    fun counterMultiplier(weapon: WeaponClass, armorClass: ArmorClass): Float {
        return when (weapon) {
            WeaponClass.CANNON -> when (armorClass) {
                ArmorClass.LIGHT -> 1.15f
                ArmorClass.ARTILLERY -> 1.35f
                ArmorClass.HEAVY -> 0.72f
                ArmorClass.STRUCTURE -> 0.85f
                ArmorClass.MEGA -> 0.60f
                ArmorClass.AIRCRAFT -> 0.85f
            }
            WeaponClass.HEAVY_CANNON -> when (armorClass) {
                ArmorClass.LIGHT -> 1.25f
                ArmorClass.ARTILLERY -> 1.45f
                ArmorClass.HEAVY -> 1.10f
                ArmorClass.STRUCTURE -> 1.10f
                ArmorClass.MEGA -> 0.90f
                ArmorClass.AIRCRAFT -> 0.65f
            }
            WeaponClass.ANTI_AIR -> when (armorClass) {
                ArmorClass.AIRCRAFT -> 1.85f
                ArmorClass.LIGHT -> 0.65f
                else -> 0.45f
            }
            WeaponClass.ARTILLERY_SHELL -> when (armorClass) {
                ArmorClass.STRUCTURE -> 1.65f
                ArmorClass.HEAVY -> 1.25f
                ArmorClass.MEGA -> 1.15f
                ArmorClass.LIGHT -> 0.80f
                ArmorClass.ARTILLERY -> 1.10f
                ArmorClass.AIRCRAFT -> 0.25f
            }
            WeaponClass.AIR_STRIKE -> when (armorClass) {
                ArmorClass.HEAVY -> 1.45f
                ArmorClass.ARTILLERY -> 1.55f
                ArmorClass.STRUCTURE -> 1.25f
                ArmorClass.MEGA -> 1.20f
                ArmorClass.LIGHT -> 1.05f
                ArmorClass.AIRCRAFT -> 0.90f
            }
            WeaponClass.MEGA_BEAM -> when (armorClass) {
                ArmorClass.STRUCTURE -> 1.35f
                ArmorClass.HEAVY -> 1.30f
                else -> 1.15f
            }
            else -> 1.0f
        }
    }

    fun calculateDamage(rawDamage: Float, weapon: WeaponClass, targetArmor: Float, armorClass: ArmorClass): Float {
        val scaled = rawDamage * counterMultiplier(weapon, armorClass)
        val reduced = scaled - targetArmor * 0.45f
        return reduced.coerceAtLeast(rawDamage * 0.20f)
    }

    fun unitDef(type: UnitType): UnitDefinition = units.getValue(type)
    fun buildingDef(type: BuildingType): BuildingDefinition = buildings.getValue(type)

    fun unitsForFactory(factoryType: BuildingType, factoryTier: Int, groundOnly: Boolean, maxTechTier: Int): List<UnitDefinition> {
        val effectiveTier = factoryTier.coerceAtMost(maxTechTier)
        return units.values.filter { def ->
            def.producedBy == factoryType &&
                def.type.tier <= effectiveTier &&
                (!groundOnly || def.domain != Domain.AIR)
        }.sortedWith(compareBy({ it.type.tier }, { it.creditCost }))
    }

    fun buildableStructures(techTier: Int, groundOnly: Boolean, superweaponsEnabled: Boolean): List<BuildingDefinition> {
        return buildings.values.filter { def ->
            def.type != BuildingType.HQ &&
                def.type.tier <= techTier &&
                (!groundOnly || def.type != BuildingType.AIR_FACTORY) &&
                (superweaponsEnabled || def.type != BuildingType.MISSILE_SILO)
        }.sortedWith(compareBy({ it.type.tier }, { it.isDefense }, { it.creditCost }))
    }
}
