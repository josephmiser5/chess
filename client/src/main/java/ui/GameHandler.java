package ui;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import client.ServerFacade;

import java.util.HashSet;
import java.util.Locale;

import static ui.PrintStyles.*;

public class GameHandler {

    ServerFacade facade;

    public GameHandler(ServerFacade facade) {
        this.facade = facade;
    }

    public void move(int gameID, String[] tokens) {
        ChessMove move;
        try {
            move = parse(tokens);
        } catch (Exception e) {
            printError(e.getMessage());
            printPrompt("[IN_GAME]");
            return;
        }
        try {
            facade.move(gameID, move);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void leave(int gameID) {
        try {
            facade.leave(gameID);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void resign(int gameID) {
        try {
            facade.resign(gameID);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void redraw(ChessGame game, ChessGame.TeamColor color) {
        DrawBoard drawBoard = new DrawBoard(color, game);
        drawBoard.drawBoard();
    }

    private ChessMove parse(String[] tokens) throws Exception {
        if (tokens.length != 3 && tokens.length != 4) {
            throw new Exception("Please enter a starting and ending square. Example: move e1 e2");
        }
        ChessPosition start = parseSquare(tokens[1]);
        ChessPosition end = parseSquare(tokens[2]);
        ChessPiece.PieceType promo = null;
        if (tokens.length == 4) {
            promo = switch (tokens[3]) {
                case "q" -> ChessPiece.PieceType.QUEEN;
                case "r" -> ChessPiece.PieceType.ROOK;
                case "b" -> ChessPiece.PieceType.BISHOP;
                case "n" -> ChessPiece.PieceType.KNIGHT;
                default -> {
                    throw new Exception("Promotion piece must be q, r, b, n");
                }
            };
        }
        return new ChessMove(start, end, promo);
    }

    public ChessPosition parseSquare(String square) throws Exception {
        square = square.toLowerCase();
        if (square.length() != 2 || square.charAt(0) < 'a' || square.charAt(0) > 'h'
        || square.charAt(1) < '1' || square.charAt(1) > '8') {
            throw new Exception("Squares must be a letter a-h followed by a number 1-8, e.g. e3.");
        }
        return new ChessPosition(square.charAt(1) - '0', square.charAt(0) - 'a' + 1);
    }

    public void highlightMoves(String[] tokens, ChessGame game, ChessGame.TeamColor teamColor) throws Exception {
        if (tokens.length != 2) {
            printError("Please enter a starting and ending square. Example: move e1 e2");
            return;
        }
        ChessPosition position;

        try {
            position = parseSquare(tokens[1]);
        } catch (Exception e) {
            printError(e.getMessage());
            return;
        }

        if (game.getBoard().getPiece(position) == null) {
            printError("There is no piece on the selected square.");
            return;
        }
        HashSet<ChessMove> moveHashSet = new HashSet<>(game.validMoves(position));
        HashSet<ChessPosition> endHashSet = new HashSet<>();
        moveHashSet.forEach(move -> {
            endHashSet.add(move.getEndPosition());
        });
        endHashSet.add(position);
        DrawBoard drawBoard = new DrawBoard(teamColor, game, position, endHashSet);
        drawBoard.drawBoard();
    }
}
