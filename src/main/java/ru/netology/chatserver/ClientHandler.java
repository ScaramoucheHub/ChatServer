package ru.netology.chatserver;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.netology.chatcommon.ChatMessage;
import ru.netology.chatcommon.ChatMessageFormatException;
import ru.netology.chatcommon.Protocol;
import ru.netology.chatcommon.Validation;

import java.io.*;
import java.net.Socket;

public class ClientHandler implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(ClientHandler.class);

    private final Socket socket;
    private Broadcaster broadcaster;
    private PrintWriter out;
    private String userName;

    public ClientHandler(Socket socket, Broadcaster broadcaster) {
        this.socket = socket;
        this.broadcaster = broadcaster;
    }

    @Override
    public void run() {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), Protocol.CHARSET));
        ) {
            out = new PrintWriter(new OutputStreamWriter(
                    socket.getOutputStream(), Protocol.CHARSET), true);

            // получаем первое сообщение от клиента (представление)
            String str = in.readLine();

            // проверяем сообщение
            String validateMsg = Validation.validateMessage(str, Protocol.MESSAGE_MAX_SIZE);
            if (!Protocol.OK.equals(validateMsg)) {
                ChatMessage errMsg = new ChatMessage("Server", validateMsg);
                String strMsg = errMsg.formatForBroadcast();
                out.println(strMsg);
                out.flush();
                log.error("Получено некорректное сообщение {}", str);
                return;
            }

            ChatMessage msg = null;
            try {
                msg = Protocol.parseMessage(str);
            } catch (ChatMessageFormatException e) {
                String err = e.getMessage();
                ChatMessage errMsg = new ChatMessage("Server", err);
                String strMsg = errMsg.formatForBroadcast();
                out.println(strMsg);
                out.flush();
                log.error("Получено некорректное сообщение {}", str);
                return;
            }

            userName = Protocol.parseName(msg.getText());

            boolean isRegistered = broadcaster.registerClient(this);
            if (!isRegistered) {
                ChatMessage errMsg = new ChatMessage("Server", Protocol.ERR_USERNAME_TAKEN );
                String strMsg = errMsg.formatForBroadcast();
                out.println(strMsg);
                out.flush();
                log.error("Пользователь с именем {} уже существует", userName);
                return;
            } else {
                ChatMessage answerMsgMsg = new ChatMessage("Server", msg.getText() + " " + Protocol.OK);
                String strAnswer = answerMsgMsg.formatForBroadcast();
                out.println(strAnswer);
                out.flush();
            }

            log.info("Подключен клиент: {}", userName);
            broadcaster.broadcast("Сервер", "Подключился новый пользователь: " + userName );

            String strMsg;
            while (!Thread.currentThread().isInterrupted() && (strMsg = in.readLine()) != null) {
                ChatMessage chatMessage = null;
                try {
                    chatMessage = Protocol.parseMessage(strMsg);
                } catch (ChatMessageFormatException e) {
                    log.error("Ошибка {} при парсинге сообщения {} ", e.getMessage(), userName);
                }

                if ("/exit".equals(chatMessage.getText())) {
                    broadcaster.unregisterClient(this);
                    broadcaster.broadcast("Сервер", "Клиент " + userName + " выходит из чата");
                    break;
                }

                log.info("Получено сообщение: {}", chatMessage.formatForLog(Protocol.RECEIVED));
                broadcaster.broadcast(userName, chatMessage.getText());
            }
        } catch (UnsupportedEncodingException e) {
            log.error("Ошибка при работе с клиентом {} ", userName, e);
        } catch (IOException e) {
            log.error("Ошибка при работе с клиентом {} ", userName, e);
        } finally {
            broadcaster.unregisterClient(this);
            if (out != null) out.close();
            try { socket.close(); } catch (IOException ignored) {}
            log.info("Клиент {} выходит из чата", userName);
            broadcaster.broadcast("Сервер", userName + " выходит из чата");
        }
    }

    public String getName() {
        return userName;
    }

    public PrintWriter getOut() {
        return out;
    }
}
