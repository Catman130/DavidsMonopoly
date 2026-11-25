class_name GameData
extends Resource

@export var players: Array[PlayerData] = []
#var properties: Array[PropertyData] = []
@export var current_player_index: int = 0
@export var round_number: int = 1

func add_player(player_name: String, token_id: int) -> PlayerData:
	# Add new player to the list of players
	var new_id := players.size()
	var player := PlayerData.new(new_id, player_name, token_id)
	players.append(player)
	return player

func get_current_player() -> PlayerData:
	return players[current_player_index]

func advance_turn() -> PlayerData:
	current_player_index = (current_player_index + 1) % players.size()
	return get_current_player()
