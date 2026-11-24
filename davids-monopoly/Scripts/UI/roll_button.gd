extends Button

@onready var roll_controller = $"/root/Game/RollController"

# Called when the node enters the scene tree for the first time.
func _ready() -> void:
	pressed.connect(_on_roll_button_pressed)
	
func _on_roll_button_pressed():
	roll_controller.roll_dice()
