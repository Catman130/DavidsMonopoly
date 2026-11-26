class_name PlayerToken
extends Node2D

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
		position = board_pos
		await get_tree().create_timer(0.35).timeout

	movement_finished.emit()
