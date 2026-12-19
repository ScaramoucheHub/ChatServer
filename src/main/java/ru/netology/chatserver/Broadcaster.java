package ru.netology.chatserver;

public interface Broadcaster {
    void broadcast(String from, String content);
    boolean registerClient(ClientHandler clienthandler);
    boolean unregisterClient(ClientHandler clienthandler);
}
