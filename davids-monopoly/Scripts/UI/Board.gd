class_name Board
extends Node2D

signal token_done_moving

const MOVE_DURATION := 1.0

@export var token_scene: PackedScene = preload("res://Scenes/PlayerToken.tscn")

@export var board_size: int = 36
@export var player_tokens: Array[Node2D]

var elapsed_time := 0.0

func add_player_token(player_id: int, token_id: int):
	var new_token: PlayerToken = token_scene.instantiate() as PlayerToken
	add_child(new_token)
	new_token.setup(token_id, Vector2(50,50))
	player_tokens.append(new_token)
	
func move_player(player_id: int, start_position: int, end_position: int) -> void:
	#position = (position + spaces) % board_size
	var placesToMove: Array[Vector2]
	for i in range(start_position, end_position):
		print("Need to get actual board positions")
		#placesToMove.append(Vector2(start_position + (10 * i), 200))

func DoneMoving():
	print("Done")
