class_name ChanceCard
extends Resource

var id: String
var is_good: bool
var title: String
var description: String
var effect: ChanceData.Effect
var params: Dictionary

func _init(data: Dictionary) -> void:
	id = data.get("id", "")
	is_good = data.get("is_good", true)
	title = data.get("title", "Chance")
	description = data.get("description", "")
	effect = data.get("effect", ChanceData.Effect.COLLECT_FROM_SIDE_OWNERS)
	params = data.get("params", {})

func execute(player: PlayerData, board: Board) -> void:
	print("Do card effect")
	print(title)
	#match effect:
		#ChanceData.Effect.REPAIR_REBATE:
			#var payout: int = (player.house_count * params["per_house"]) + (player.hotel_count * params["per_hotel"])
			#player.add_money(payout)
		#ChanceData.Effect.SUBPOENA_JAIL:
			#board.send_to_jail_as_witness(player, params["skip_turns"])
		# Handle remaining effects...
