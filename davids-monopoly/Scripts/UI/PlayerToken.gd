class_name PlayerToken
extends Node2D

signal token_passed_go
signal movement_finished

enum Token {
	car,
	dog,
	duck,
	hat
}

var token_images = [
		preload("res://Images/Tokens/car.png"),
		preload("res://Images/Tokens/dog.png"),
		preload("res://Images/Tokens/duck.png"),
		preload("res://Images/Tokens/hat.png"),
	]

@onready var sprite := $Sprite2D

func setup(token_id: int, start_position: Vector2) -> void:
	sprite.texture = token_images[token_id]
	global_position = start_position

func animate_to_positions(
	positions: Array[Vector2]
) -> void:
	await get_tree().create_timer(0.35).timeout
	for board_pos in positions:
		
		#Check to see if player passed go
		if board_pos == Vector2(602.0, 587.0):
			token_passed_go.emit()
		
		position = board_pos
		await get_tree().create_timer(0.35).timeout

	movement_finished.emit()
