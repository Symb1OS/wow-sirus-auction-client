package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.net.Socket;

@Slf4j
public class ConnectionValidator implements Filter {

    @Override
    public boolean isValid() {
        try (Socket socket = new Socket(Config.getInstance().getHost(), Config.getInstance().getPort())) {
            return socket.isConnected();
        } catch (Exception e) {
            log.error("Host {}:{} is not available", Config.getInstance().getHost(), Config.getInstance().getPort());
            return false;
        }
    }
}