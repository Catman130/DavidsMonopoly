class_name PlayerData
extends Resource

signal money_changed(amount: int)
signal position_changed(position: int)

@export var id: int
@export var player_name: String
@export var token_id: int
@export var money: int = 1500
@export var position: int = 0

func _init(
	p_id: int,
	p_name: String,
	p_token_id: int
) -> void:
	id = p_id
	player_name = p_name
	token_id = p_token_id

func get_position() -> int:
	return position

func change_position(amount_to_change: int) -> void:
	position += amount_to_change

func add_money(amount: int) -> void:
	money += amount
	money_changed.emit(money)

func remove_money(amount: int) -> void:
	money -= amount
	money_changed.emit(money)
