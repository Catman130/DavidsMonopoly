class_name Game
extends Node2D

@onready var roll_controller = $RollController
@onready var turn_manager = $TurnManager
@onready var player_top_panel_grid = $PlayerTopPanelGrid
@onready var board = $Board

var game_data := GameData.new()

func _ready() -> void:
	roll_controller.roll_completed.connect(_on_roll_completed)
	
	# Test to add player to game for testing purposes
	var newPlayer = game_data.add_player("Bob", PlayerToken.Token.dog)
	board.add_player_token(newPlayer.id, newPlayer.token_id)
	
	player_top_panel_grid.bind(newPlayer)
	
	turn_manager.start_game()
	#turn_manager.change_state(TurnState.State.START_TURN)
	
func get_current_player() -> PlayerData:
	return game_data.get_current_player()
	
func _on_roll_completed():
	turn_manager.change_state(TurnState.State.ROLL_DICE_ANIMATION_DONE)
