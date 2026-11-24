extends Node2D

@onready var roll_controller = $RollController

# Called when the node enters the scene tree for the first time.
func _ready() -> void:
	roll_controller.roll_completed.connect(_on_roll_completed)
	
func _on_roll_completed(total):
	print("Roll amount:" + str(total))
	#call player manager to move players
	
