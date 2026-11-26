extends Button
@onready var board = $"/root/Game/Board" as Board
@onready var game = $"/root/Game" as Game

# Called when the node enters the scene tree for the first time.
func _ready() -> void:
	pressed.connect(button_press)
	
func button_press():
	var currentPlayer: PlayerData = game.get_current_player()
	currentPlayer.change_position(14)
	board.move_player(currentPlayer.id, 12, 2)
