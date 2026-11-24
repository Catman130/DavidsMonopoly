class_name RollManager
extends Node

signal roll_completed()

@onready var die1 = $"/root/Game/Dice/Die1"
@onready var die2 = $"/root/Game/Dice/Die2"

var die1_result = 0
var die2_result = 0

var completed_rolls = 0

func _ready():
	die1.roll_finished.connect(_on_die1_finished)
	die2.roll_finished.connect(_on_die2_finished)

func roll_dice():
	completed_rolls = 0

	die1.roll_die()
	die2.roll_die()

func _on_die1_finished(value):
	die1_result = value
	completed_rolls += 1
	_check_roll_complete()

func _on_die2_finished(value):
	die2_result = value
	completed_rolls += 1
	_check_roll_complete()

func _check_roll_complete():
	if completed_rolls < 2:
		return

	emit_signal("roll_completed")
	
func _get_total_roll_number() -> int:
	print("DIce 1: " + str(die1_result))
	return die1_result + die2_result
