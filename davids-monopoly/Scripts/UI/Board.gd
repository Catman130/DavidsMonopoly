class_name Board
extends Node2D

signal token_passed_go
signal token_done_moving

@onready var bottom_right_corner_ref = $ReferencePositions/BottomLeftCorner

@export var token_scene: PackedScene = preload("res://Scenes/PlayerToken.tscn")
@export var board_size: int = 36
@export var deck: Array[ChanceCard] = []
@export var player_tokens: Array[Node2D]

const SQUARES_PER_SIDE: int = 9
const TOTAL_SQUARES: int = SQUARES_PER_SIDE * 4
const SPACE_BETWEEN_SQUARES: float = 55.0

const CORNERS: Array[Vector2] = [Vector2(0, 0), Vector2(-1, 0), Vector2(-1, -1), Vector2(0, -1)]
const DIRS: Array[Vector2] = [Vector2.LEFT, Vector2.UP, Vector2.RIGHT, Vector2.DOWN]

#---------------------------------- 
#		Chance Deck Functions 
#----------------------------------

func build_deck() -> void:
	deck.clear()
	for card_data in ChanceData.CARDS:
		deck.append(ChanceCard.new(card_data))
	deck.shuffle()
	
func draw_card() -> ChanceCard:
	if deck.is_empty():
		build_deck()
	return deck.pop_back()

#---------------------------------- 
#		Player Token Functions 
#----------------------------------

func add_player_token(player_id: int, token_id: int):
	var new_token: PlayerToken = token_scene.instantiate() as PlayerToken
	add_child(new_token)
	new_token.setup(token_id, bottom_right_corner_ref.global_position)
	player_tokens.append(new_token)
	
	player_tokens[player_id].connect("token_passed_go", token_moved_pass_go)
	player_tokens[player_id].connect("movement_finished", done_moving)
	
func move_player(player_id: int, start_position: int, squares_to_move: int) -> void:
	var placesToMove: Array[Vector2]
	for i in range(start_position, start_position + squares_to_move):
		placesToMove.append(get_board_position(i))
	player_tokens[player_id].animate_to_positions(placesToMove)

func get_board_position(position_number: int) -> Vector2:
	position_number = posmod(position_number + 1, TOTAL_SQUARES)
	
	var side: int = position_number / SQUARES_PER_SIDE
	var step: int = position_number % SQUARES_PER_SIDE
	var grid_offset: Vector2 = (CORNERS[side] * SQUARES_PER_SIDE) + (DIRS[side] * step)
	
	return bottom_right_corner_ref.global_position + (grid_offset * SPACE_BETWEEN_SQUARES)

#---------------------------------- 
#		Signal Functions 
#----------------------------------

func token_moved_pass_go():
	token_passed_go.emit()

func done_moving():
	token_done_moving.emit()
