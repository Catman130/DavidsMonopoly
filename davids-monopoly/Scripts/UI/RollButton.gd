extends Button

@onready var turn_manager = $"/root/Game/TurnManager"

# Called when the node enters the scene tree for the first time.
func _ready() -> void:
	pressed.connect(_on_roll_button_pressed)
	
func _on_roll_button_pressed():
	turn_manager.change_state(TurnState.State.ROLL_DICE)
