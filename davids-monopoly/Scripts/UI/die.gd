extends Node2D
class_name Dice

signal roll_finished(value)

@onready var sprite = $Sprite2D
@onready var timer = $Timer
#@onready var label = $Label

var dice_logic := DiceLogic.new()

var dice_faces = []

var rolling := false
var elapsed_time := 0.0

const ROLL_DURATION := 1.0
const ANIMATION_SPEED := 0.08

var final_value := 1

func _ready():
	timer.timeout.connect(_on_timer_timeout)

	randomize()

	dice_faces = [
		preload("res://Images/DiceImages/Dice1.png"),
		preload("res://Images/DiceImages/Dice2.png"),
		preload("res://Images/DiceImages/Dice3.png"),
		preload("res://Images/DiceImages/Dice4.png"),
		preload("res://Images/DiceImages/Dice5.png"),
		preload("res://Images/DiceImages/Dice6.png")
	]

	sprite.texture = dice_faces[0]

func roll_die():
	if rolling:
		return

	rolling = true
	elapsed_time = 0.0

	# Get final result from logic
	final_value = dice_logic.roll()

	timer.wait_time = ANIMATION_SPEED
	timer.start()

func _on_timer_timeout():

	# Display random faces during animation
	var fake_roll = randi_range(1, 6)
	sprite.texture = dice_faces[fake_roll - 1]

	elapsed_time += timer.wait_time

	if elapsed_time >= ROLL_DURATION:
		finish_roll()

func finish_roll():
	timer.stop()

	# Display actual result
	sprite.texture = dice_faces[final_value - 1]

	#label.text = str(final_value)
	
	rolling = false

	emit_signal("roll_finished", final_value)
