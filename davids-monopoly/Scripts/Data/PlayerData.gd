class_name PlayerData
extends RefCounted

signal money_changed(amount: int)
signal position_changed(position: int)

var id: int
var player_name: String
var money: int = 1500
var position: int = 0

func _init(
	p_id: int,
	p_name: String
) -> void:
	id = p_id
	player_name = p_name

func move_spaces(spaces: int, board_size: int) -> void:
	position = (position + spaces) % board_size
	position_changed.emit(position)

func add_money(amount: int) -> void:
	money += amount
	money_changed.emit(money)

func remove_money(amount: int) -> void:
	money -= amount
	money_changed.emit(money)
