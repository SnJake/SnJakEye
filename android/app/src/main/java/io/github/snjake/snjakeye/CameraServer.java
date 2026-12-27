package io.github.snjake.snjakeye;

import android.util.Log;

import java.io.Closeable;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLSocket;

final class CameraServer implements Closeable {
    interface Events {
        void waiting();
        void confirm(String code, CompletableFuture<Boolean> decision);
        void streaming();
        void switchCamera();
        void failed();
    }

    private static final int PORT = 49731;
    private final Events events;
    private final ArrayBlockingQueue<Frame> frames = new ArrayBlockingQueue<>(1);
    private volatile boolean closed;
    private volatile boolean streaming;
    private volatile ServerSocket listener;
    private volatile SSLSocket client;
    private final Thread worker;

    CameraServer(InetAddress address, Events events) {
        this.events = events;
        worker = new Thread(() -> listen(address), "camera-server");
        worker.start();
    }

    boolean needsFrames() {
        return streaming && !closed;
    }

    void publish(Frame frame) {
        if (frames.offer(frame)) return;
        frames.poll();
        frames.offer(frame);
    }

    private void listen(InetAddress address) {
        try (ServerSocket server = Pairing.context().getServerSocketFactory().createServerSocket()) {
            listener = server;
            if (closed) return;
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(address, PORT), 1);
            while (!closed) {
                events.waiting();
                try (SSLSocket socket = (SSLSocket) server.accept()) {
                    client = socket;
                    if (closed) return;
                    serve(socket);
                } catch (Exception e) {
                    if (!closed) Log.i("SnJakEye", "Client disconnected: " + e);
                } finally {
                    client = null;
                    streaming = false;
                    frames.clear();
                }
            }
        } catch (Exception e) {
            if (!closed) {
                Log.e("SnJakEye", "Cannot start listener", e);
                events.failed();
            }
        }
    }

    private void serve(SSLSocket socket) throws Exception {
        socket.setTcpNoDelay(true);
        socket.setSoTimeout(8000);
        socket.startHandshake();
        DataInputStream in = new DataInputStream(socket.getInputStream());
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 256 * 1024));
        CompletableFuture<Boolean> decision = new CompletableFuture<>();
        events.confirm(Pairing.code(socket, in), decision);
        boolean accepted = decision.get(35, TimeUnit.SECONDS);
        out.writeBoolean(accepted);
        out.flush();
        if (!accepted) return;
        streaming = true;
        events.streaming();
        while (!closed) {
            int request = in.read();
            if (request == 2) events.switchCamera();
            else if (request != 1) return;
            Frame frame = frames.poll(6, TimeUnit.SECONDS);
            if (frame == null) return;
            out.writeInt(frame.jpeg().length);
            out.writeByte(frame.rotation() / 90);
            out.writeBoolean(frame.front());
            out.write(frame.jpeg());
            out.flush();
        }
    }

    @Override public void close() {
        closed = true;
        worker.interrupt();
        closeSocket(listener);
        SSLSocket socket = client;
        if (socket != null) new Thread(() -> closeSocket(socket), "end-session").start();
    }

    private static void closeSocket(Closeable socket) {
        if (socket == null) return;
        try { socket.close(); } catch (IOException ignored) { }
    }
}
