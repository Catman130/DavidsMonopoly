package com.example.davidsmonopoly.data

import com.example.davidsmonopoly.model.BoardTile
import com.example.davidsmonopoly.model.EventCard
import com.example.davidsmonopoly.model.EventDeckType
import com.example.davidsmonopoly.model.EventEffect
import com.example.davidsmonopoly.model.PropertyIconType

object BoardCatalog {

    const val BOARD_TILE_COUNT = 40
    const val START_TILE_INDEX = 0
    const val STASIS_BAY_INDEX = 10
    const val FREE_DRIFT_INDEX = 20
    const val GO_TO_STASIS_INDEX = 30
    const val PASS_START_REWARD = 200
    const val STASIS_BAIL_AMOUNT = 50

    /**
     * Indices where classic Railroads (5, 15, 25, 35) and Utilities (12, 28) used to be.
     * All 6 are Safe Areas in Nebula Frontier.
     */
    val SAFE_AREA_INDICES: Set<Int> = setOf(5, 12, 15, 25, 28, 35)

    fun createBoardTiles(): List<BoardTile> = listOf(
        // Bottom row: 0 (bottom-right) -> 10 (bottom-left)
        BoardTile.StartTile(
            index = 0,
            name = "Launchpad Alpha",
            shortName = "LAUNCH",
            passReward = PASS_START_REWARD,
        ),
        BoardTile.PropertyTile(
            index = 1,
            name = "Scrapyard Belt",
            shortName = "Scrapyard",
            sectorCode = "S-01",
            purchasePrice = 80,
            upgradeCost = 50,
            rentByLevel = listOf(8, 22, 55, 110, 175, 260),
            iconType = PropertyIconType.SALVAGE_BELT,
        ),
        BoardTile.EventTile(
            index = 2,
            name = "Starlight Signal",
            shortName = "Signal",
            deckType = EventDeckType.SIGNAL,
        ),
        BoardTile.PropertyTile(
            index = 3,
            name = "Dustmoon Outpost",
            shortName = "Dustmoon",
            sectorCode = "S-03",
            purchasePrice = 90,
            upgradeCost = 55,
            rentByLevel = listOf(10, 26, 65, 125, 195, 290),
            iconType = PropertyIconType.MOON_OUTPOST,
        ),
        BoardTile.TaxTile(
            index = 4,
            name = "Orbital Customs",
            shortName = "Customs",
            amount = 150,
        ),
        BoardTile.SafeAreaTile(
            index = 5,
            name = "Tranquility Dock",
            shortName = "Tranquility",
            description = "Neutral orbital berth. No rent, taxes, or docking charges apply here.",
        ),
        BoardTile.PropertyTile(
            index = 6,
            name = "Redline Refinery",
            shortName = "Redline",
            sectorCode = "S-06",
            purchasePrice = 110,
            upgradeCost = 60,
            rentByLevel = listOf(12, 32, 78, 150, 230, 340),
            iconType = PropertyIconType.REFINERY,
        ),
        BoardTile.EventTile(
            index = 7,
            name = "Quantum Anomaly",
            shortName = "Anomaly",
            deckType = EventDeckType.ANOMALY,
        ),
        BoardTile.PropertyTile(
            index = 8,
            name = "Ion Foundry",
            shortName = "Ion Foundry",
            sectorCode = "S-08",
            purchasePrice = 120,
            upgradeCost = 65,
            rentByLevel = listOf(14, 36, 86, 165, 250, 370),
            iconType = PropertyIconType.ION_FOUNDRY,
        ),
        BoardTile.PropertyTile(
            index = 9,
            name = "Solaris Array",
            shortName = "Solaris",
            sectorCode = "S-09",
            purchasePrice = 140,
            upgradeCost = 70,
            rentByLevel = listOf(16, 42, 98, 185, 285, 410),
            iconType = PropertyIconType.SOLAR_ARRAY,
        ),
        BoardTile.StasisBayTile(
            index = 10,
            name = "Stasis Bay",
            shortName = "STASIS",
            bailAmount = STASIS_BAIL_AMOUNT,
        ),

        // Left column: 11 (bottom-left) -> 20 (top-left)
        BoardTile.PropertyTile(
            index = 11,
            name = "Crater Dome",
            shortName = "Crater Dome",
            sectorCode = "W-11",
            purchasePrice = 160,
            upgradeCost = 85,
            rentByLevel = listOf(18, 48, 112, 210, 320, 460),
            iconType = PropertyIconType.CRATER_DOME,
        ),
        BoardTile.SafeAreaTile(
            index = 12,
            name = "Zero-G Oasis",
            shortName = "Zero-G Oasis",
            description = "Protected gravity lounge. Pilots may rest here safely at no cost.",
        ),
        BoardTile.PropertyTile(
            index = 13,
            name = "Helios Spire",
            shortName = "Helios",
            sectorCode = "W-13",
            purchasePrice = 170,
            upgradeCost = 90,
            rentByLevel = listOf(20, 52, 120, 225, 345, 495),
            iconType = PropertyIconType.HELIOS_SPIRE,
        ),
        BoardTile.PropertyTile(
            index = 14,
            name = "Cryo Labs",
            shortName = "Cryo Labs",
            sectorCode = "W-14",
            purchasePrice = 180,
            upgradeCost = 95,
            rentByLevel = listOf(22, 56, 130, 245, 370, 530),
            iconType = PropertyIconType.CRYO_LAB,
        ),
        BoardTile.SafeAreaTile(
            index = 15,
            name = "Nebula Sanctuary",
            shortName = "Sanctuary",
            description = "Deep-space refuge beacon. Completely safe from rents and hazards.",
        ),
        BoardTile.PropertyTile(
            index = 16,
            name = "Plasma Conduit",
            shortName = "Plasma",
            sectorCode = "W-16",
            purchasePrice = 200,
            upgradeCost = 105,
            rentByLevel = listOf(24, 64, 148, 275, 410, 585),
            iconType = PropertyIconType.PLASMA_CONDUIT,
        ),
        BoardTile.EventTile(
            index = 17,
            name = "Starlight Signal",
            shortName = "Signal",
            deckType = EventDeckType.SIGNAL,
        ),
        BoardTile.PropertyTile(
            index = 18,
            name = "Bio-Dome Nine",
            shortName = "Bio-Dome",
            sectorCode = "W-18",
            purchasePrice = 210,
            upgradeCost = 110,
            rentByLevel = listOf(26, 68, 158, 290, 435, 620),
            iconType = PropertyIconType.BIODOME,
        ),
        BoardTile.PropertyTile(
            index = 19,
            name = "Photon Market",
            shortName = "Photon Mkt",
            sectorCode = "W-19",
            purchasePrice = 220,
            upgradeCost = 115,
            rentByLevel = listOf(28, 74, 170, 315, 470, 670),
            iconType = PropertyIconType.PHOTON_MARKET,
        ),
        BoardTile.FreeDriftTile(
            index = 20,
            name = "Free Drift Zone",
            shortName = "DRIFT",
        ),

        // Top row: 21 (top-left) -> 30 (top-right)
        BoardTile.PropertyTile(
            index = 21,
            name = "Comet Ridge",
            shortName = "Comet Ridge",
            sectorCode = "N-21",
            purchasePrice = 240,
            upgradeCost = 125,
            rentByLevel = listOf(30, 80, 185, 340, 510, 720),
            iconType = PropertyIconType.COMET_RIDGE,
        ),
        BoardTile.EventTile(
            index = 22,
            name = "Quantum Anomaly",
            shortName = "Anomaly",
            deckType = EventDeckType.ANOMALY,
        ),
        BoardTile.PropertyTile(
            index = 23,
            name = "Gravity Well",
            shortName = "Gravity Well",
            sectorCode = "N-23",
            purchasePrice = 250,
            upgradeCost = 130,
            rentByLevel = listOf(32, 86, 198, 365, 545, 770),
            iconType = PropertyIconType.GRAVITY_WELL,
        ),
        BoardTile.PropertyTile(
            index = 24,
            name = "Valkyrie Orbital",
            shortName = "Valkyrie",
            sectorCode = "N-24",
            purchasePrice = 260,
            upgradeCost = 135,
            rentByLevel = listOf(34, 92, 212, 390, 580, 820),
            iconType = PropertyIconType.ORBITAL_RING,
        ),
        BoardTile.SafeAreaTile(
            index = 25,
            name = "Starport Haven",
            shortName = "Starport",
            description = "Peaceful transit hub protected by Galactic Treaty. Safe landing zone.",
        ),
        BoardTile.PropertyTile(
            index = 26,
            name = "Aether Shipyard",
            shortName = "Aether Yard",
            sectorCode = "N-26",
            purchasePrice = 280,
            upgradeCost = 145,
            rentByLevel = listOf(38, 100, 230, 420, 625, 880),
            iconType = PropertyIconType.SHIPYARD,
        ),
        BoardTile.PropertyTile(
            index = 27,
            name = "Pulsar Terrace",
            shortName = "Pulsar",
            sectorCode = "N-27",
            purchasePrice = 290,
            upgradeCost = 150,
            rentByLevel = listOf(40, 106, 245, 445, 660, 930),
            iconType = PropertyIconType.PULSAR,
        ),
        BoardTile.SafeAreaTile(
            index = 28,
            name = "Aurora Refuge",
            shortName = "Aurora",
            description = "Shielded magnetic aurora sanctuary. Enjoy a penalty-free stopover.",
        ),
        BoardTile.PropertyTile(
            index = 29,
            name = "Titanium Citadel",
            shortName = "Titanium",
            sectorCode = "N-29",
            purchasePrice = 310,
            upgradeCost = 160,
            rentByLevel = listOf(44, 115, 265, 480, 710, 995),
            iconType = PropertyIconType.CITADEL,
        ),
        BoardTile.GoToStasisTile(
            index = 30,
            name = "Containment Lock",
            shortName = "LOCKDOWN",
        ),

        // Right column: 31 (top-right) -> 39 (bottom-right)
        BoardTile.PropertyTile(
            index = 31,
            name = "Hyperion Vault",
            shortName = "Hyperion",
            sectorCode = "E-31",
            purchasePrice = 330,
            upgradeCost = 175,
            rentByLevel = listOf(48, 126, 290, 520, 770, 1080),
            iconType = PropertyIconType.QUANTUM_VAULT,
        ),
        BoardTile.PropertyTile(
            index = 32,
            name = "Chrono Nexus",
            shortName = "Chrono",
            sectorCode = "E-32",
            purchasePrice = 350,
            upgradeCost = 185,
            rentByLevel = listOf(52, 136, 312, 560, 830, 1160),
            iconType = PropertyIconType.CHRONO_NEXUS,
        ),
        BoardTile.EventTile(
            index = 33,
            name = "Starlight Signal",
            shortName = "Signal",
            deckType = EventDeckType.SIGNAL,
        ),
        BoardTile.PropertyTile(
            index = 34,
            name = "Astral Pavilion",
            shortName = "Astral",
            sectorCode = "E-34",
            purchasePrice = 370,
            upgradeCost = 195,
            rentByLevel = listOf(56, 148, 340, 610, 900, 1260),
            iconType = PropertyIconType.ASTRAL_PAVILION,
        ),
        BoardTile.SafeAreaTile(
            index = 35,
            name = "Horizon Rest",
            shortName = "Horizon",
            description = "Quiet edge-of-system observatory. Always a safe area.",
        ),
        BoardTile.EventTile(
            index = 36,
            name = "Quantum Anomaly",
            shortName = "Anomaly",
            deckType = EventDeckType.ANOMALY,
        ),
        BoardTile.PropertyTile(
            index = 37,
            name = "Singularity Gate",
            shortName = "Singularity",
            sectorCode = "E-37",
            purchasePrice = 400,
            upgradeCost = 215,
            rentByLevel = listOf(62, 165, 380, 680, 1000, 1400),
            iconType = PropertyIconType.SINGULARITY,
        ),
        BoardTile.TaxTile(
            index = 38,
            name = "Dark Matter Levy",
            shortName = "Levy",
            amount = 100,
        ),
        BoardTile.PropertyTile(
            index = 39,
            name = "Celestial Prime",
            shortName = "Celestial",
            sectorCode = "E-39",
            purchasePrice = 450,
            upgradeCost = 240,
            rentByLevel = listOf(72, 190, 440, 780, 1150, 1600),
            iconType = PropertyIconType.CELESTIAL_PRIME,
        ),
    )

    fun createSignalDeck(): List<EventCard> = listOf(
        EventCard(
            id = "sig_dividend",
            deckType = EventDeckType.SIGNAL,
            title = "Fusion Grid Dividend",
            description = "Your orbital solar bonds paid out early. Collect ₵150.",
            effect = EventEffect.GainCredits(150),
        ),
        EventCard(
            id = "sig_salvage",
            deckType = EventDeckType.SIGNAL,
            title = "Derelict Cargo Found",
            description = "Recovered rare titanium alloy in deep drift. Collect ₵100.",
            effect = EventEffect.GainCredits(100),
        ),
        EventCard(
            id = "sig_grant",
            deckType = EventDeckType.SIGNAL,
            title = "Galactic Exploration Grant",
            description = "Every other pilot contributes ₵35 toward your frontier survey.",
            effect = EventEffect.CollectFromEachPlayer(35),
        ),
        EventCard(
            id = "sig_pass",
            deckType = EventDeckType.SIGNAL,
            title = "Override Clearance Key",
            description = "Keep this pass to exit Stasis Bay free of charge.",
            effect = EventEffect.GainStasisPass,
        ),
        EventCard(
            id = "sig_launchpad",
            deckType = EventDeckType.SIGNAL,
            title = "Priority Flight Corridor",
            description = "Advance directly to Launchpad Alpha and collect ₵200.",
            effect = EventEffect.MoveToTile(START_TILE_INDEX, collectStartBonus = true),
        ),
        EventCard(
            id = "sig_dock_fee",
            deckType = EventDeckType.SIGNAL,
            title = "Hull Recalibration",
            description = "Mandatory thruster maintenance at orbital drydock. Pay ₵75.",
            effect = EventEffect.PayCredits(75),
        ),
        EventCard(
            id = "sig_shield_audit",
            deckType = EventDeckType.SIGNAL,
            title = "Upgrade Safety Audit",
            description = "Pay ₵25 for each property upgrade level you own.",
            effect = EventEffect.RepairPerUpgrade(25),
        ),
        EventCard(
            id = "sig_safe_haven",
            deckType = EventDeckType.SIGNAL,
            title = "Sanctuary Beacon",
            description = "Navigate to the nearest Safe Area ahead to rest.",
            effect = EventEffect.MoveToNearestSafeArea,
        ),
    )

    fun createAnomalyDeck(): List<EventCard> = listOf(
        EventCard(
            id = "ano_slingshot",
            deckType = EventDeckType.ANOMALY,
            title = "Gravitational Slingshot",
            description = "Boost forward 3 sectors through a subspace wake!",
            effect = EventEffect.MoveRelative(3),
        ),
        EventCard(
            id = "ano_drift_back",
            deckType = EventDeckType.ANOMALY,
            title = "Ion Backwash",
            description = "Magnetic turbulence pushes your craft back 2 sectors.",
            effect = EventEffect.MoveRelative(-2),
        ),
        EventCard(
            id = "ano_safe_jump",
            deckType = EventDeckType.ANOMALY,
            title = "Emergency Warp-Out",
            description = "Auto-pilot guides you forward to the nearest Safe Area.",
            effect = EventEffect.MoveToNearestSafeArea,
        ),
        EventCard(
            id = "ano_bounty",
            deckType = EventDeckType.ANOMALY,
            title = "Nebula Data Bounty",
            description = "Charted an unknown wormhole. Collect ₵175.",
            effect = EventEffect.GainCredits(175),
        ),
        EventCard(
            id = "ano_surge",
            deckType = EventDeckType.ANOMALY,
            title = "Subspace Surge",
            description = "Replace overloaded relays: pay ₵30 per upgrade level you own.",
            effect = EventEffect.RepairPerUpgrade(30),
        ),
        EventCard(
            id = "ano_celestial",
            deckType = EventDeckType.ANOMALY,
            title = "Wormhole to Celestial Prime",
            description = "Advance straight to Celestial Prime!",
            effect = EventEffect.MoveToTile(39, collectStartBonus = true),
        ),
        EventCard(
            id = "ano_fine",
            deckType = EventDeckType.ANOMALY,
            title = "Warp Speeding Citation",
            description = "Exceeded orbital velocity limits. Pay ₵90.",
            effect = EventEffect.PayCredits(90),
        ),
        EventCard(
            id = "ano_stasis",
            deckType = EventDeckType.ANOMALY,
            title = "Containment Field Snare",
            description = "Sent directly to Stasis Bay. Do not collect Launchpad credits.",
            effect = EventEffect.SendToStasis,
        ),
    )
}
