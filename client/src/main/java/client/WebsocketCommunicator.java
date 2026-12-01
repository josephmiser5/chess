package client;
import com.google.gson.Gson;
import jakarta.websocket.*;
import websocket.commands.UserGameCommand;
import websocket.messages.Error;
import websocket.messages.LoadGame;
import websocket.messages.Notification;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.net.URI;

public class WebsocketCommunicator extends Endpoint {

    public Session session;
    Gson gson = new Gson();
    public ServerMessageObserver client;
    public WebsocketCommunicator(String port, ServerMessageObserver client) throws Exception {
        URI uri = new URI("ws://" + port + "/ws");
        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        this.client = client;
        this.session = container.connectToServer(this, uri);
    }

    public void send(UserGameCommand command) throws Exception {
        this.session.getBasicRemote().sendText(gson.toJson(command));
    }

    public void close() throws IOException {
        if (!session.isOpen()) {
            return;
        }
        session.close();
    }

    private void handleMessage(String message) {
        try {
            ServerMessage.ServerMessageType type = gson.fromJson(message, ServerMessage.class).getServerMessageType();
            switch (type) {
                case LOAD_GAME -> {
                    LoadGame game = gson.fromJson(message, LoadGame.class);
                    client.notify(game);
                }
                case NOTIFICATION -> {
                    Notification notification = gson.fromJson(message, Notification.class);
                    client.notify(notification);
                }
                case ERROR -> {
                    Error error = gson.fromJson(message, Error.class);
                    client.notify(error);
                }
            }
        } catch (Throwable t) {
            System.out.println("Error: could not process a message from the server.");
        }
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
        session.addMessageHandler(String.class, this::handleMessage);
    }
}
