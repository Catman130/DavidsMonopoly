class_name PlayerToken
extends Node2D

signal movement_finished

func animate_to_positions(
	positions: Array[Vector2]
) -> void:
	for board_pos in positions:
		var tween: Tween = create_tween()

		tween.tween_property(
			self,
			"position",
			board_pos,
			0.15
		)

		await tween.finished

	movement_finished.emit()
