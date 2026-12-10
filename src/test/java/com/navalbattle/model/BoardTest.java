package com.navalbattle.model;

import com.navalbattle.model.ai.Difficulty;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LEARNING NOTE: because the model has no Swing code, we can test the rules
 * automatically with JUnit 5. Run with: mvn test
 */
class BoardTest {

    @Test
    void shipCannotLeaveTheBoard() {
        Board board = new Board();
        assertFalse(board.canPlace(ShipType.AIRCRAFT_CARRIER, new Coordinate(0, 7), Orientation.HORIZONTAL));
        assertTrue(board.canPlace(ShipType.AIRCRAFT_CARRIER, new Coordinate(0, 5), Orientation.HORIZONTAL));
    }

    @Test
    void shipsCannotTouch() {
        Board board = new Board();
        board.place(ShipType.CRUISER, new Coordinate(0, 0), Orientation.HORIZONTAL);
        assertFalse(board.canPlace(ShipType.CRUISER, new Coordinate(1, 3), Orientation.HORIZONTAL),
                "diagonal contact is forbidden");
        assertTrue(board.canPlace(ShipType.CRUISER, new Coordinate(2, 0), Orientation.HORIZONTAL));
    }

    @Test
    void hittingEveryUnitSinksTheShip() {
        Board board = new Board();
        Ship ship = board.place(ShipType.CRUISER, new Coordinate(4, 4), Orientation.VERTICAL);
        assertEquals(ShotResult.HIT, board.receiveShot(new Coordinate(4, 4)).result());
        assertEquals(ShotResult.HIT, board.receiveShot(new Coordinate(5, 4)).result());
        assertEquals(ShotResult.ALREADY_TARGETED, board.receiveShot(new Coordinate(5, 4)).result());
        assertEquals(ShotResult.SUNK, board.receiveShot(new Coordinate(6, 4)).result());
        assertTrue(ship.isSunk());
        assertEquals(ShotResult.MISS, board.receiveShot(new Coordinate(0, 0)).result());
    }

    @Test
    void randomFleetIsCompleteAndLegal() {
        Board board = new Board();
        board.placeFleetRandomly(new Random(42));
        assertTrue(board.isFleetComplete());
        int cells = board.getFleet().stream().mapToInt(s -> s.getCells().size()).sum();
        assertEquals(ShipType.totalFleetCells(), cells);
    }

    @Test
    void sameFlagIsRejected() {
        Player a = new Player("Ana", Flag.FRANCE, Player.Camo.WOODLAND_GREEN, null);
        Player b = new Player("Bob", Flag.FRANCE, Player.Camo.DESERT_BROWN_GRAY, null);
        assertThrows(IllegalArgumentException.class, () -> new GameModel(GameMode.VS_FRIEND, a, b, false));
    }

    @Test
    void everyAiEventuallyWinsAgainstAStaticFleet() {
        for (Difficulty d : Difficulty.values()) {
            Random rnd = new Random(7);
            Player human = new Player("Human", Flag.ITALY, Player.Camo.WOODLAND_GREEN, null);
            Player bot = new Player("Bot", Flag.JAPAN, Player.Camo.DESERT_BROWN_GRAY, d.create(rnd));
            human.getBoard().placeFleetRandomly(rnd);
            bot.getBoard().placeFleetRandomly(rnd);
            GameModel game = new GameModel(GameMode.VS_COMPUTER, bot, human, false);
            game.startBattle();
            int guard = 0;
            while (game.getPhase() == GameModel.Phase.BATTLE && guard++ < 1000) {
                Player current = game.getCurrentPlayer();
                Coordinate shot = current.isComputer() ? current.getAi().nextShot() : new Coordinate(0, 0);
                if (!current.isComputer() && game.getOpponent().getBoard().isTargeted(shot)) {
                    // the dummy human keeps firing at A1; skip its turn with a free cell
                    shot = firstFree(game.getOpponent().getBoard());
                }
                game.fire(shot);
            }
            assertEquals(GameModel.Phase.OVER, game.getPhase(), d + " should finish the game");
            System.out.printf("%s fired %d shots%n", d, bot.getShotsFired());
        }
    }

    private static Coordinate firstFree(Board b) {
        for (int r = 0; r < Board.SIZE; r++)
            for (int c = 0; c < Board.SIZE; c++)
                if (!b.isTargeted(new Coordinate(r, c))) return new Coordinate(r, c);
        throw new IllegalStateException();
    }
}
