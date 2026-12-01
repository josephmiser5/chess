package server;

import com.google.gson.Gson;
import dataaccess.*;
import dataaccess.sql.DatabaseAuthDAO;
import dataaccess.sql.DatabaseGameDAO;
import dataaccess.sql.DatabaseUserDAO;
import io.javalin.*;

import request.*;
import result.*;
import service.ClearService;
import service.GamePlay;
import service.GameService;
import service.UserService;
import service.exception.AlreadyTakenException;
import service.exception.BadRequestException;
import service.exception.UnauthorizedException;
import websocket.commands.MakeMove;
import websocket.commands.UserGameCommand;
import websocket.messages.Error;
import websocket.messages.ServerMessage;

import java.util.Map;

public class Server {

    private final Javalin javalin;

    public Server() {


        javalin = Javalin.create(config -> config.staticFiles.add("web"));
        // Register your endpoints and exception handlers here.

        UserDAO userDAO;
        AuthDAO authDAO;
        GameDAO gameDAO;
        try {
            userDAO = new DatabaseUserDAO();
            authDAO = new DatabaseAuthDAO();
            gameDAO = new DatabaseGameDAO();
        } catch (DataAccessException e) {
            throw new RuntimeException(e);
        }
        UserService userService = new UserService(userDAO, authDAO);
        GameService gameService = new GameService(userDAO, authDAO, gameDAO);
        ClearService clearService = new ClearService(userDAO, authDAO, gameDAO);
        GamePlay gamePlay = new GamePlay(authDAO, gameDAO);

        Gson gson = new Gson();


        javalin.post("/user", ctx -> {
            RegisterRequest req = gson.fromJson(ctx.body(), RegisterRequest.class);
            RegisterResult res = userService.register(req);
            ctx.status(200);
            ctx.result(gson.toJson(res));
        });

        javalin.post("/session", ctx -> {
            LoginRequest req = gson.fromJson(ctx.body(), LoginRequest.class);
            LoginResult res = userService.login(req);
            ctx.status(200);
            ctx.result(gson.toJson(res));
        });

        javalin.delete("/session", ctx -> {
            LogoutRequest req = new LogoutRequest(ctx.header("authorization"));
            LogoutResult res = userService.logout(req);
            ctx.status(200);
            ctx.result(gson.toJson(res));
        });

        javalin.get("/game", ctx -> {
            ListGamesRequest req = new ListGamesRequest(ctx.header("authorization"));
            ListGamesResult res = gameService.listGames(req);
            ctx.status(200);
            ctx.json(gson.toJson(res));
        });

        javalin.post("/game/", ctx -> {
            String authToken = ctx.header("authorization");
            CreateGameRequest body = gson.fromJson(ctx.body(), CreateGameRequest.class);
            CreateGameRequest req = new CreateGameRequest(authToken, body.gameName());
            CreateGameResult res = gameService.createGame(req);
            ctx.status(200);
            ctx.result(gson.toJson(res));
        });

        javalin.put("/game", ctx -> {
            String authToken = ctx.header("authorization");
            JoinGameRequest body = gson.fromJson(ctx.body(), JoinGameRequest.class);
            JoinGameRequest req = new JoinGameRequest(authToken, body.playerColor(), body.gameID());
            gameService.joinGame(req);
            ctx.status(200);
            ctx.result("{}");
        });

        javalin.delete("/db", ctx -> {
            clearService.clear();
            ctx.status(200);
            ctx.result("{}");
        });

        javalin.ws("/ws", ws -> {
            ws.onConnect(ctx -> {
                ctx.enableAutomaticPings();
                System.out.println("WebSocket connected");
            });
            ws.onMessage(ctx -> {
                    try {
                        UserGameCommand command = gson.fromJson(ctx.message(), UserGameCommand.class);
                        switch (command.getCommandType()) {
                            case CONNECT -> {
                                gamePlay.connect(command, ctx);
                                return;
                            }
                            case MAKE_MOVE -> {
                                MakeMove move = gson.fromJson(ctx.message(), MakeMove.class);
                                gamePlay.move(move, ctx);
                                return;
                            }
                            case LEAVE -> {
                                gamePlay.leave(command, ctx);
                                return;
                            }
                            case RESIGN -> {
                                gamePlay.resign(command);
                                return;
                            }
                        }
                    } catch (Exception e) {
                        String error;
                        if (e.getMessage() == null) {
                            error = "Error: Something went wrong.";
                        } else {
                            String startsWith = e.getMessage().toLowerCase();
                            if (startsWith.startsWith("error")) {
                                error = e.getMessage();
                            } else {
                                error = "Error: " + e.getMessage();
                            }
                        }
                        ServerMessage message = new Error(error);
                        ctx.send(gson.toJson(message));
                    }
                    });
            ws.onClose(ctx -> {
                gamePlay.onClose(ctx);
                System.out.println("Websocket closed");
            });
        });

        javalin.exception(BadRequestException.class, (e, ctx) -> {
            ctx.status(400);
            ctx.result(gson.toJson(Map.of("message", e.getMessage())));
        });


        javalin.exception(UnauthorizedException.class, (e, ctx) -> {
            ctx.status(401);
            ctx.result(gson.toJson(Map.of("message", e.getMessage())));
        });

        javalin.exception(AlreadyTakenException.class, (e, ctx) -> {
            ctx.status(403);
            ctx.result(gson.toJson(Map.of("message", e.getMessage())));
        });

        javalin.exception(Exception.class, (e, ctx) -> {
            ctx.status(500);
            ctx.result(gson.toJson(Map.of("message", "Error: " + e.getMessage())));
        });
    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }
}
