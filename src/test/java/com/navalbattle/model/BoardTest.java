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
                Coordinate shot = current.isComputer() ? game.chooseComputerTarget() : new Coordinate(0, 0);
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

    // ------------------------------------------------------------------ free placement

    private static FleetBuilder builder() {
        return new FleetBuilder(new Player("P", Flag.ITALY, Player.Camo.WOODLAND_GREEN, null));
    }

    @Test
    void anyShipCanBePlacedFirstInAnyOfTheFourHeadings() {
        FleetBuilder b = builder();
        b.select(ShipType.CRUISER);
        assertEquals(ShipType.CRUISER, b.nextShip());
        b.rotate();                                   // EAST -> SOUTH
        b.rotate();                                   // SOUTH -> WEST
        assertEquals(Heading.WEST, b.getHeading());
        assertTrue(b.placeAt(new Coordinate(0, 0)));
        Ship s = b.getBoard().getFleet().get(0);
        assertEquals(Orientation.HORIZONTAL, s.getOrientation());
        assertEquals(-1, s.getDirection(), "bow points west, so it will sail west");
        b.rotate();                                   // WEST -> NORTH
        assertTrue(b.placeAt(new Coordinate(5, 9)));  // the carrier, vertical
        assertEquals(Orientation.VERTICAL, b.getBoard().shipAt(new Coordinate(9, 9)).getOrientation());
    }

    @Test
    void shipsSnapInsideTheBoardNearTheEdges() {
        FleetBuilder b = builder();                   // carrier in hand, held by its middle unit
        assertEquals(new Coordinate(9, 5), b.anchorFor(new Coordinate(9, 9)), "slides left to fit");
        b.rotate();                                   // vertical
        assertEquals(new Coordinate(5, 9), b.anchorFor(new Coordinate(9, 9)), "slides up to fit");
        assertTrue(b.placeAt(b.anchorFor(new Coordinate(9, 9))));
    }

    @Test
    void aPlacedShipCanBeMovedAndTurned() {
        FleetBuilder b = builder();
        b.placeAt(new Coordinate(0, 0));              // carrier A1..A5
        assertTrue(b.pickUp(new Coordinate(0, 1)));  // grabbed by its 2nd unit
        assertTrue(b.getBoard().getFleet().isEmpty());
        assertEquals(ShipType.AIRCRAFT_CARRIER, b.nextShip());
        assertEquals(new Coordinate(4, 3), b.anchorFor(new Coordinate(4, 4)), "the grabbed unit stays under the pointer");
        assertTrue(b.placeAt(b.anchorFor(new Coordinate(4, 4))));
        assertTrue(b.rotatePlaced(new Coordinate(4, 4)));
        Ship carrier = b.getBoard().getFleet().get(0);
        assertEquals(Orientation.VERTICAL, carrier.getOrientation());
        assertTrue(carrier.occupies(new Coordinate(4, 4)), "turned around the clicked unit");
        assertEquals(ShipType.BATTLESHIP, b.nextShip(), "the ship in hand did not change");
    }

    @Test
    void touchingIsOptional() {
        FleetBuilder b = builder();
        b.placeAt(new Coordinate(0, 0));
        assertFalse(b.canPlaceAt(new Coordinate(1, 0)), "classic rule: one cell of water around ships");
        b.getBoard().setTouchingAllowed(true);
        assertTrue(b.canPlaceAt(new Coordinate(1, 0)));
        assertFalse(b.canPlaceAt(new Coordinate(0, 4)), "never overlapping");
    }

    // ------------------------------------------------------------------ moving fleets

    @Test
    void shipTurnsAroundAtTheEdge() {
        Board board = new Board();
        Ship s = board.place(ShipType.CRUISER, new Coordinate(0, 7), Orientation.HORIZONTAL);
        s.setDirection(1);
        board.moveFleet();
        assertEquals(new Coordinate(0, 7), s.getBow(), "waits while turning");
        assertEquals(-1, s.getDirection());
        board.moveFleet();
        assertEquals(new Coordinate(0, 6), s.getBow());
    }

    @Test
    void damageTravelsWithTheShip() {
        Board board = new Board();
        board.setMovingFleet(true);
        Ship s = board.place(ShipType.CRUISER, new Coordinate(5, 2), Orientation.HORIZONTAL);
        s.setDirection(1);
        assertEquals(ShotResult.HIT, board.receiveShot(new Coordinate(5, 2)).result());
        board.moveFleet();                       // ship now at C3..C5 (cols 3-5)
        assertTrue(s.isUnitHit(0));
        assertEquals(ShotResult.MISS, board.receiveShot(new Coordinate(5, 2)).result());
        assertEquals(ShotResult.HIT_AGAIN, board.receiveShot(new Coordinate(5, 3)).result());
        assertEquals(ShotResult.ALREADY_TARGETED, board.receiveShot(new Coordinate(5, 3)).result(),
                "same cell twice in one round is refused");
    }

    @Test
    void sameSizeShipsMeetingHeadOnBothTurnAround() {
        Board board = new Board();
        Ship a = board.place(ShipType.CRUISER, new Coordinate(4, 0), Orientation.HORIZONTAL); // cols 0-2
        Ship b = board.place(ShipType.CRUISER, new Coordinate(4, 4), Orientation.HORIZONTAL); // cols 4-6
        a.setDirection(1);
        b.setDirection(-1);
        board.moveFleet();
        assertEquals(new Coordinate(4, 0), a.getBow());
        assertEquals(new Coordinate(4, 4), b.getBow());
        assertEquals(-1, a.getDirection());
        assertEquals(1, b.getDirection());
    }

    @Test
    void biggerShipPassesFirstAtACrossing() {
        Board board = new Board();
        Ship carrier = board.place(ShipType.AIRCRAFT_CARRIER, new Coordinate(2, 0), Orientation.HORIZONTAL);
        Ship cruiser = board.place(ShipType.CRUISER, new Coordinate(4, 6), Orientation.VERTICAL);
        carrier.setDirection(1);
        cruiser.setDirection(-1);
        board.moveFleet(); // carrier cols 1-5, cruiser rows 3-5: no conflict yet
        board.moveFleet(); // both want cell C7 (row 2, col 6): the carrier wins
        assertEquals(new Coordinate(2, 2), carrier.getBow());
        assertEquals(new Coordinate(3, 6), cruiser.getBow(), "the cruiser waited");
    }

    @Test
    void sailingFleetsNeverOverlapOrLeaveTheSea() {
        for (int seed = 0; seed < 50; seed++) {
            Board board = new Board();
            Random rnd = new Random(seed);
            board.placeFleetRandomly(rnd);
            for (int step = 0; step < 300; step++) {
                if (step % 7 == 0) { // sink a ship now and then: wrecks become obstacles
                    Coordinate c = new Coordinate(rnd.nextInt(10), rnd.nextInt(10));
                    if (board.shipAt(c) != null) {
                        board.shipAt(c).getCells().forEach(board::receiveShot);
                    }
                }
                board.moveFleet();
                java.util.Set<Coordinate> seen = new java.util.HashSet<>();
                for (Ship s : board.getFleet()) {
                    for (Coordinate c : s.getCells()) {
                        assertTrue(Board.inBounds(c), "left the sea: " + s);
                        assertTrue(seen.add(c), "collision at " + c.label());
                    }
                }
            }
        }
    }

    @Test
    void everyAiStillWinsWhenShipsSail() {
        for (Difficulty d : Difficulty.values()) {
            double total = 0;
            for (int game = 0; game < 30; game++) {
                Random rnd = new Random(game);
                Board target = new Board();
                target.setMovingFleet(true);
                target.placeFleetRandomly(rnd);
                var ai = d.create(rnd);
                ai.setTargetsMove(true);
                int shots = 0;
                while (!target.isFleetDestroyed()) {
                    ai.seeFires(target.visibleFires()); // flames are visible at sea
                    ShotOutcome o = target.receiveShot(ai.nextShot());
                    assertTrue(o.result() != ShotResult.ALREADY_TARGETED, d + " fired at a refused cell");
                    ai.learn(o);
                    target.moveFleet();       // one shot per round, like a real game
                    ai.enemyFleetMoved();
                    assertTrue(++shots < 1500, d + " never finished");
                }
                total += shots;
            }
            System.out.printf("%s vs moving fleet: %.1f shots on average%n", d, total / 30);
        }
    }

    private static Coordinate firstFree(Board b) {
        for (int r = 0; r < Board.SIZE; r++)
            for (int c = 0; c < Board.SIZE; c++)
                if (!b.isTargeted(new Coordinate(r, c))) return new Coordinate(r, c);
        throw new IllegalStateException();
    }
}
