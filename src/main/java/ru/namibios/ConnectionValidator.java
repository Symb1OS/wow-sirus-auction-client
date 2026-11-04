package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

@Slf4j
public class ConnectionValidator implements Filter {

    /**
     * A socket created with {@code new Socket(host, port)} waits for the operating system to give up,
     * which on an unreachable host is minutes - long enough for the client to look hung at startup.
     */
    private static final int CONNECT_TIMEOUT_MS = 5_000;

    @Override
    public boolean isValid() {
        Config config = Config.getInstance();

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(config.getHost(), config.getPort()), CONNECT_TIMEOUT_MS);
            return socket.isConnected();
        } catch (IOException e) {
            log.error("Host {}:{} is not available: {}", config.getHost(), config.getPort(), e.toString());
            return false;
        }
    }
}