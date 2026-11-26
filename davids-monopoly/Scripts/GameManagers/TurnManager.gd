class_name TurnManager
extends Node

@onready var roll_controller = $"/root/Game/RollController"
@onready var roll_button = $"/root/Game/RollButton"
@onready var game_manager = $"/root/Game" as Game
@onready var board = $"/root/Game/Board" as Board

signal state_changed(state)
signal player_changed(player)

#signal property_purchase_requested(property)

var current_state : TurnState.State

var landing_tile : TileData
#var landing_property : PropertyData


func start_game():
	board.connect("token_passed_go", player_passed_go)
	board.connect("token_done_moving", end_move_player)
	change_state(TurnState.State.START_TURN)


func change_state(new_state : TurnState.State):

	current_state = new_state

	state_changed.emit(current_state)

	match current_state:

		TurnState.State.START_TURN:
			enter_start_turn()

		TurnState.State.ROLL_DICE:
			enter_roll_dice()

		TurnState.State.MOVE_PLAYER:
			enter_move_player()

		TurnState.State.ROLL_DICE_ANIMATION_DONE:
			enter_roll_dice_animation_done()

		TurnState.State.RESOLVE_TILE:
			enter_resolve_tile()

		TurnState.State.PROPERTY_DECISION:
			enter_property_decision()

		TurnState.State.AUCTION:
			enter_auction()

		TurnState.State.END_TURN:
			enter_end_turn()


func enter_start_turn():

	var player = game_manager.get_current_player()

	player_changed.emit(player)

	print("")
	print("----- TURN START -----")
	print(player.player_name)

	roll_button.disabled = false

func enter_roll_dice():
	roll_dice()

func roll_dice():
	
	if not can_roll_dice():
		return
		
	roll_button.disabled = true
	roll_controller.roll_dice()

func enter_roll_dice_animation_done():
	# TEST PART OF FUNCTION
	change_state(TurnState.State.MOVE_PLAYER)

func enter_move_player():
	var roll_total: int = roll_controller._get_total_roll_number()
	print("Roll total: " + str(roll_total))
	
	var player = game_manager.get_current_player()
	var oldPostion = player.position
	
	player.change_position(roll_total)
	board.move_player(player.id, oldPostion, roll_total)
	
	
	
	
	#if player.board_position >= game_manager.board.size():
		#player.board_position -= game_manager.board.size()
		#player.money += 200

		#print("Passed GO")

	#landing_tile =
		#game_manager.board[player.board_position]

	#print(
		#"Landed on: ",
		#landing_tile.tile_name
	#)
	#change_state(TurnState.State.RESOLVE_TILE)

func player_passed_go():
	var player = game_manager.get_current_player()
	player.change_money(200)

func end_move_player():
	change_state(TurnState.State.RESOLVE_TILE)

func enter_resolve_tile():
	
	var player = game_manager.get_current_player()
	
	print ("player postion: " + str(player.position))
	
	match player.position:
		14:
			var chance_card: ChanceCard = board.draw_card()
			chance_card.execute(player, board)
	
	#match landing_tile.tile_type:

		#TileData.TileType.PROPERTY:
			#resolve_property()

		#TileData.TileType.TAX:
			#resolve_tax()

		#TileData.TileType.CHANCE:
			#resolve_chance()

		#TileData.TileType.GO_TO_JAIL:
			#resolve_go_to_jail()

		#_:
			#change_state(
				#TurnState.State.END_TURN
			#)


func resolve_property():
	pass
	#landing_property =
		#landing_tile.property_data

	#if landing_property.owner_id == -1:

		#change_state(
			#TurnState.State.PROPERTY_DECISION
		#)

		#return

	#if landing_property.owner_id ==
		#game_manager.current_player().player_id:

		#change_state(
			#TurnState.State.END_TURN
		#)

		#return

	#pay_rent(landing_property)

	change_state(
		TurnState.State.END_TURN
	)


func enter_property_decision():
	pass
	#property_purchase_requested.emit(
		#landing_property
	#)


func buy_property():

	#var player =
		#game_manager.current_player()

	#if player.money <
		#landing_property.purchase_price:

		#change_state(
			#TurnState.State.END_TURN
		#)

		#return

	#player.money -=
		#landing_property.purchase_price

	#player.properties.append(
		#landing_property.property_id
	#)

	#landing_property.owner_id =
		#player.player_id

	#print(
		#player.player_name,
		#" purchased ",
		#landing_property.name
	#)

	change_state(
		TurnState.State.END_TURN
	)


func decline_property():

	change_state(
		TurnState.State.AUCTION
	)


func enter_auction():

	print("Auction not implemented")

	change_state(
		TurnState.State.END_TURN
	)


#func pay_rent(property : PropertyData):

	#var tenant =
		#game_manager.current_player()

	#var owner =
		#game_manager.get_player(
			#property.owner_id
		#)

	#var rent =
		#property.base_rent

	#tenant.money -= rent
	#owner.money += rent

	#print(
		#tenant.player_name,
		#" paid ",
		#rent,
		#" to ",
		#owner.player_name
	#)


func resolve_tax():

	#var player =
		#game_manager.current_player()

	#player.money -= 200

	#print(
		#player.player_name,
		#" paid tax"
	#)

	change_state(
		TurnState.State.END_TURN
	)


func resolve_chance():

	print("Chance card not implemented")

	change_state(
		TurnState.State.END_TURN
	)


func resolve_go_to_jail():

	#var player =
		#game_manager.current_player()

	#player.board_position = 10
	#player.in_jail = true

	#print(
		#player.player_name,
		#" sent to jail"
	#)

	change_state(
		TurnState.State.END_TURN
	)


func enter_end_turn():

	game_manager.next_player()

	change_state(
		TurnState.State.START_TURN
	)

func can_roll_dice() -> bool:
	return current_state == TurnState.State.ROLL_DICE
