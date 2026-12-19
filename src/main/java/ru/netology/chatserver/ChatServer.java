package ru.netology.chatserver;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.netology.chatcommon.ChatMessage;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class ChatServer implements Broadcaster {
    private static final Logger log = LoggerFactory.getLogger(ChatServer.class);
    private static final List<Socket> clientSockets = new CopyOnWriteArrayList<>();
    private static final Map<String, ClientHandler> handlerByName = new ConcurrentHashMap<>();

    final int port;
    public ChatServer(int port) {
        this.port = port;
    }

    public void start() {
        log.info("Сервер запущен на порту {}", port);
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            while (true) {
                Socket socket = null;
                try {
                    socket = serverSocket.accept();
                } catch (IOException e) {
                    log.error("Ошибка при подключении клиента к серверу", e);
                }
                if (socket == null) {
                    log.error("Неизвестная ошибка при подключении клиента к серверу");
                } else {
                    new Thread(new ClientHandler(socket, this)).start();
                    log.info("Подключается новый клиент : {}", socket.getRemoteSocketAddress());
                }
            }
        } catch (IOException e) {
            log.error("Ошибка при открытии сокета на сервере", e);
        }
    }

    // отключаемся
    public void shutdown() {
        for (Socket socket : clientSockets) {
            if (!socket.isClosed()) {
                try {
                    socket.close();
                } catch (IOException e) {
                    // все равно продолжаем
                }
            }
        }
    }

    // рассылка всем клиентам
    public void broadcast(String from, String content) {
        ChatMessage msg = new ChatMessage(from, content);
        String str = msg.formatForBroadcast();
        for (ClientHandler handler: handlerByName.values()) {
            PrintWriter pw = handler.getOut();

            if (pw != null)
                pw.println(str);
            else
                log.error("Ошибка при получении потока вывода " + handler.getName());
        }
    }

    @Override
    public synchronized boolean registerClient(ClientHandler clienthandler) {
        String name = clienthandler.getName();
        ClientHandler old = handlerByName.putIfAbsent(name, clienthandler);
        if (old == null)
            return true;
        else
            return false;
    }

    @Override
    public synchronized boolean unregisterClient(ClientHandler clienthandler) {
        if (handlerByName.values().contains(clienthandler)) {
            String name = clienthandler.getName();
            return handlerByName.remove(name) != null;
        }
        return false;
    }


}
