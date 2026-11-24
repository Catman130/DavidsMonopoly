class_name Game
extends Node2D

@onready var roll_controller = $RollController
@onready var turn_manager = $TurnManager

var game_state := GameState.new()

func _ready() -> void:
	roll_controller.roll_completed.connect(_on_roll_completed)
	
func _on_roll_completed():
	turn_manager.change_state(TurnState.State.ROLL_DICE_ANIMATION_DONE)
