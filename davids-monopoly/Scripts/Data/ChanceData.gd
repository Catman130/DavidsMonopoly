class_name ChanceData
extends RefCounted # Or Resource / Node depending on how you instantiate it

enum Effect {
	COLLECT_FROM_SIDE_OWNERS,
	HALF_PRICE_ANY_UNOWNED,
	ADVANCE_NEAREST_UNOWNED,
	PORTFOLIO_DIVIDEND,
	HOSTILE_TAKEOVER,
	SQUATTER_PENALTY,
	DISTRICT_REZONING_FEE,
	EMINENT_DOMAIN,
	SUBPOENA_JAIL,
	TITLE_DISPUTE
}

const CARDS: Array[Dictionary] = [
	# --- GOOD CARDS ---
	{
		"id": "viral_performer",
		"is_good": true,
		"title": "Viral Street Performer",
		"description": "Collect $25 from every player who owns a property on the same side of the board you are on.",
		"effect": Effect.COLLECT_FROM_SIDE_OWNERS,
		"params": { "amount_per_player": 25 }
	},
	{
		"id": "urban_renewal",
		"is_good": true,
		"title": "Urban Renewal Grant",
		"description": "Buy any unowned property on the board for half price, or collect $120 if all are owned.",
		"effect": Effect.HALF_PRICE_ANY_UNOWNED,
		"params": { "discount_multiplier": 0.5, "fallback_cash": 120 }
	},
	{
		"id": "express_shuttle",
		"is_good": true,
		"title": "Express Shuttle",
		"description": "Advance to the nearest unowned property. If you buy it, take another turn. Otherwise advance to GO.",
		"effect": Effect.ADVANCE_NEAREST_UNOWNED,
		"params": { "extra_turn_on_buy": true }
	},
	{
		"id": "portfolio_dividend",
		"is_good": true,
		"title": "Portfolio Dividend",
		"description": "Collect $25 for every property you own, plus $50 for each completed color set.",
		"effect": Effect.PORTFOLIO_DIVIDEND,
		"params": { "per_property": 25, "per_monopoly": 50 }
	},
	{
		"id": "hostile_takeover",
		"is_good": true,
		"title": "Hostile Takeover Bid",
		"description": "Force any opponent to sell you 1 non-monopoly property of your choice for 1.5x its board price.",
		"effect": Effect.HOSTILE_TAKEOVER,
		"params": { "price_multiplier": 1.5 }
	},

	# --- BAD CARDS ---
	{
		"id": "squatters_rights",
		"is_good": false,
		"title": "Squatter's Rights",
		"description": "Pick one property you own. Until your next turn, collect no rent and pay $50 to the next visitor.",
		"effect": Effect.SQUATTER_PENALTY,
		"params": { "payout": 50, "turns": 1 }
	},
	{
		"id": "district_rezoning",
		"is_good": false,
		"title": "District Rezoning Fee",
		"description": "Pay $35 for each property you own on your most-owned side of the board, or $60 if you own none.",
		"effect": Effect.DISTRICT_REZONING_FEE,
		"params": { "per_property": 35, "fallback_fee": 60 }
	},
	{
		"id": "eminent_domain",
		"is_good": false,
		"title": "Eminent Domain",
		"description": "The city seizes your lowest-value property for half its mortgage value.",
		"effect": Effect.EMINENT_DOMAIN,
		"params": { "mortgage_multiplier": 0.5 }
	},
	{
		"id": "subpoena_witness",
		"is_good": false,
		"title": "Subpoenaed as a Witness",
		"description": "Move directly to Jail without paying a fine. Skip your next turn and collect no rent.",
		"effect": Effect.SUBPOENA_JAIL,
		"params": { "skip_turns": 1, "block_rent": true }
	},
	{
		"id": "title_dispute",
		"is_good": false,
		"title": "Title Dispute",
		"description": "Your highest-value property is frozen until your next turn and collects no rent.",
		"effect": Effect.TITLE_DISPUTE,
		"params": { "frozen_turns": 1 }
	}
]
