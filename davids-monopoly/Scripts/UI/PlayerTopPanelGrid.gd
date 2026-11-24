class_name PlayerTopPanelGrid
extends Node2D

@onready var name_label: Label = $NameLabel
@onready var money_label: Label = $MoneyLabel

func bind(player: PlayerData) -> void:
	name_label.text = player.player_name

	player.money_changed.connect(
		_on_money_changed
	)

	_on_money_changed(player.money)

func _on_money_changed(
	amount: int
) -> void:
	money_label.text = "$%d" % amount
