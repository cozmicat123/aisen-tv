package com.aisen.remote;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

final class AdbClient {
    private static final int A_CNXN = 0x4e584e43;
    private static final int A_AUTH = 0x48545541;
    private static final int A_OPEN = 0x4e45504f;
    private static final int A_OKAY = 0x59414b4f;
    private static final int A_CLSE = 0x45534c43;
    private static final int A_WRTE = 0x45545257;
    private static final int VERSION = 0x01000000;
    private static final int MAXDATA = 256 * 1024;

    interface StatusListener {
        void onDisconnect(String reason);
    }

    private static final class Msg {
        final int cmd, arg0, arg1;
        final byte[] data;
        Msg(int cmd, int arg0, int arg1, byte[] data) {
            this.cmd = cmd;
            this.arg0 = arg0;
            this.arg1 = arg1;
            this.data = data;
        }
    }

    private Socket socket;
    private DataInputStream in;
    private OutputStream out;
    private final Object connLock = new Object();
    private final Object txLock = new Object();
    private final Object flowLock = new Object();
    private volatile boolean connected;
    private volatile boolean rootActive;
    private volatile String currentHost = "";
    private int shellLocalId = 10;
    private int shellRemoteId = 0;
    private boolean writeReady = false;
    private int nextLocalId = 20;
    private StatusListener listener;

    boolean isConnected() {
        return connected;
    }

    boolean isRoot() {
        return rootActive;
    }

    String getCurrentHost() {
        return currentHost;
    }

    static String discoverTvHost(int port) {
        List<String> localIps = getLocalIpv4Addresses();
        if (localIps.isEmpty()) {
            return null;
        }
        AtomicReference<String> exactMatch = new AtomicReference<>(null);
        AtomicReference<String> anyOpenAdb = new AtomicReference<>(null);
        ExecutorService pool = Executors.newFixedThreadPool(32);

        for (String localIp : localIps) {
            int lastDot = localIp.lastIndexOf('.');
            if (lastDot < 0) continue;
            final String prefix = localIp.substring(0, lastDot + 1);
            final int selfOctet;
            try {
                selfOctet = Integer.parseInt(localIp.substring(lastDot + 1));
            } catch (NumberFormatException ignored) {
                continue;
            }
            for (int i = 1; i <= 254; i++) {
                if (i == selfOctet) continue;
                final String candidate = prefix + i;
                pool.execute(() -> {
                    if (exactMatch.get() != null) return;
                    String banner = probeBanner(candidate, port, 260, 700);
                    if (banner != null) {
                        if (isTargetTvBanner(banner)) {
                            exactMatch.compareAndSet(null, candidate);
                        } else {
                            anyOpenAdb.compareAndSet(null, candidate);
                        }
                    }
                });
            }
        }

        pool.shutdown();
        try {
            long deadline = System.currentTimeMillis() + 3800;
            while (!pool.isTerminated() && exactMatch.get() == null && System.currentTimeMillis() < deadline) {
                pool.awaitTermination(80, TimeUnit.MILLISECONDS);
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } finally {
            pool.shutdownNow();
        }
        return exactMatch.get() != null ? exactMatch.get() : anyOpenAdb.get();
    }

    private static boolean isTargetTvBanner(String banner) {
        String low = banner.toLowerCase();
        return low.contains("cloudtv518") || low.contains("mt5862") || low.contains("cvt_aisen");
    }

    private static List<String> getLocalIpv4Addresses() {
        List<String> preferred = new ArrayList<>();
        List<String> others = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface nif = ifaces.nextElement();
                if (!nif.isUp() || nif.isLoopback()) continue;
                String name = nif.getName() != null ? nif.getName().toLowerCase() : "";
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress() && !addr.isLoopbackAddress()) {
                        String ip = addr.getHostAddress();
                        if (name.startsWith("wlan") || name.startsWith("eth")) {
                            preferred.add(ip);
                        } else {
                            others.add(ip);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        preferred.addAll(others);
        return preferred;
    }

    static String probeBanner(String host, int port, int connectMs, int readMs) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(host, port), connectMs);
            s.setTcpNoDelay(true);
            s.setSoTimeout(readMs);
            OutputStream os = s.getOutputStream();
            DataInputStream is = new DataInputStream(s.getInputStream());
            byte[] payload = "host::aisen-probe\0".getBytes(StandardCharsets.UTF_8);
            int sum = 0;
            for (byte b : payload) sum += (b & 0xFF);
            ByteBuffer hdr = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
            hdr.putInt(A_CNXN).putInt(VERSION).putInt(MAXDATA)
               .putInt(payload.length).putInt(sum).putInt(A_CNXN ^ 0xFFFFFFFF);
            os.write(hdr.array());
            os.write(payload);
            os.flush();

            byte[] rhdr = new byte[24];
            is.readFully(rhdr);
            ByteBuffer bb = ByteBuffer.wrap(rhdr).order(ByteOrder.LITTLE_ENDIAN);
            int cmd = bb.getInt();
            bb.getInt();
            bb.getInt();
            int len = bb.getInt();
            bb.getInt();
            bb.getInt();
            if (cmd != A_CNXN || len < 0 || len > 8192) {
                return null;
            }
            byte[] data = new byte[len];
            if (len > 0) {
                is.readFully(data);
            }
            return new String(data, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            return null;
        } finally {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    void connect(String host, int port, StatusListener listener) throws IOException {
        synchronized (connLock) {
            close();
            this.listener = listener;
            openTransport(host, port);

            String idOut = execOnce("shell:id\0");
            if (!idOut.contains("uid=0")) {
                try {
                    execOnce("root:\0");
                } catch (IOException ignored) {
                }
                closeQuiet();
                IOException lastErr = null;
                for (int attempt = 0; attempt < 3; attempt++) {
                    try {
                        Thread.sleep(attempt == 0 ? 1500 : 1000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new IOException("Interrupted waiting for adbd root restart");
                    }
                    try {
                        openTransport(host, port);
                        lastErr = null;
                        break;
                    } catch (IOException e) {
                        lastErr = e;
                    }
                }
                if (lastErr != null) {
                    throw lastErr;
                }
                idOut = execOnce("shell:id\0");
            }
            rootActive = idOut.contains("uid=0");

            shellLocalId = nextLocalId++;
            writeMsg(A_OPEN, shellLocalId, 0, "shell:\0".getBytes(StandardCharsets.UTF_8));
            while (true) {
                Msg m = readMsg();
                if (m.cmd == A_OKAY && m.arg1 == shellLocalId) {
                    shellRemoteId = m.arg0;
                    synchronized (flowLock) {
                        writeReady = true;
                    }
                    break;
                }
                if (m.cmd == A_CLSE && m.arg1 == shellLocalId) {
                    throw new IOException("TV rejected shell stream");
                }
            }
            currentHost = host;
            connected = true;
            Thread reader = new Thread(this::readerLoop, "adb-reader");
            reader.setDaemon(true);
            reader.start();
        }
    }

    private void openTransport(String host, int port) throws IOException {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, port), 1800);
        s.setTcpNoDelay(true);
        s.setSoTimeout(3000);
        socket = s;
        in = new DataInputStream(s.getInputStream());
        out = s.getOutputStream();

        writeMsg(A_CNXN, VERSION, MAXDATA, "host::aisen-remote\0".getBytes(StandardCharsets.UTF_8));
        Msg m = readMsg();
        if (m.cmd == A_AUTH) {
            closeQuiet();
            throw new IOException("TV requested ADB auth (expected ro.adb.secure=0)");
        }
        if (m.cmd != A_CNXN) {
            closeQuiet();
            throw new IOException("Unexpected ADB handshake cmd=0x" + Integer.toHexString(m.cmd));
        }
        s.setSoTimeout(0);
    }

    private String execOnce(String dest) throws IOException {
        int lid = nextLocalId++;
        writeMsg(A_OPEN, lid, 0, dest.getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int rid = 0;
        socket.setSoTimeout(3500);
        try {
            while (true) {
                Msg m = readMsg();
                if (m.cmd == A_OKAY && m.arg1 == lid) {
                    rid = m.arg0;
                } else if (m.cmd == A_WRTE && m.arg1 == lid) {
                    rid = m.arg0;
                    buf.write(m.data);
                    writeMsg(A_OKAY, lid, rid, new byte[0]);
                } else if (m.cmd == A_CLSE && m.arg1 == lid) {
                    if (rid != 0) {
                        try {
                            writeMsg(A_CLSE, lid, rid, new byte[0]);
                        } catch (IOException ignored) {
                        }
                    }
                    break;
                }
            }
        } finally {
            if (socket != null) {
                socket.setSoTimeout(0);
            }
        }
        return buf.toString("UTF-8");
    }

    private void readerLoop() {
        String reason = "closed";
        try {
            while (connected) {
                Msg m = readMsg();
                if (m.cmd == A_WRTE && m.arg1 == shellLocalId) {
                    writeMsg(A_OKAY, shellLocalId, m.arg0, new byte[0]);
                } else if (m.cmd == A_OKAY && m.arg1 == shellLocalId) {
                    synchronized (flowLock) {
                        writeReady = true;
                        flowLock.notifyAll();
                    }
                } else if (m.cmd == A_CLSE && m.arg1 == shellLocalId) {
                    reason = "shell closed by TV";
                    break;
                }
            }
        } catch (IOException e) {
            reason = e.getMessage() != null ? e.getMessage() : "connection lost";
        } finally {
            boolean wasConnected = connected;
            connected = false;
            rootActive = false;
            synchronized (flowLock) {
                flowLock.notifyAll();
            }
            closeQuiet();
            if (wasConnected && listener != null) {
                listener.onDisconnect(reason);
            }
        }
    }

    void sendShellLine(String command) throws IOException {
        if (!connected) {
            throw new IOException("ADB not connected");
        }
        synchronized (flowLock) {
            long deadline = System.currentTimeMillis() + 2500;
            while (!writeReady && connected) {
                long rem = deadline - System.currentTimeMillis();
                if (rem <= 0) {
                    throw new IOException("ADB shell flow timeout");
                }
                try {
                    flowLock.wait(rem);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted");
                }
            }
            if (!connected) {
                throw new IOException("ADB disconnected");
            }
            writeReady = false;
        }
        byte[] payload = (command + "\n").getBytes(StandardCharsets.UTF_8);
        writeMsg(A_WRTE, shellLocalId, shellRemoteId, payload);
    }

    void sendScancode(int code) throws IOException {
        sendShellLine(
            "sendevent /dev/input/event0 1 " + code + " 1;"
            + "sendevent /dev/input/event0 0 0 0;"
            + "sendevent /dev/input/event0 1 " + code + " 0;"
            + "sendevent /dev/input/event0 0 0 0"
        );
    }

    void sendText(String raw) throws IOException {
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\r') continue;
            if (c == '\n') c = ' ';
            if (c >= 0x20 && c <= 0x7E) {
                clean.append(c);
            }
        }
        if (clean.length() == 0) {
            return;
        }
        String encoded = clean.toString().replace(" ", "%s").replace("'", "'\\''");
        sendShellLine("input text '" + encoded + "' >/dev/null 2>&1");
    }

    void openSmartTubeQueryOrUrl(String raw) throws IOException {
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return;
        String url;
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            url = trimmed;
        } else {
            url = "https://www.youtube.com/results?search_query=" + URLEncoder.encode(trimmed, "UTF-8");
        }
        String safeUrl = url.replace("'", "'\\''");
        sendShellLine("am start -a android.intent.action.VIEW -d '" + safeUrl + "' -p org.smarttube.stable >/dev/null 2>&1 &");
    }

    void close() {
        connected = false;
        rootActive = false;
        synchronized (flowLock) {
            flowLock.notifyAll();
        }
        closeQuiet();
    }

    private void closeQuiet() {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            socket = null;
        }
    }

    private void writeMsg(int cmd, int arg0, int arg1, byte[] data) throws IOException {
        int sum = 0;
        for (byte b : data) {
            sum += (b & 0xFF);
        }
        ByteBuffer hdr = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
        hdr.putInt(cmd);
        hdr.putInt(arg0);
        hdr.putInt(arg1);
        hdr.putInt(data.length);
        hdr.putInt(sum);
        hdr.putInt(cmd ^ 0xFFFFFFFF);
        synchronized (txLock) {
            if (out == null) throw new IOException("Socket closed");
            out.write(hdr.array());
            if (data.length > 0) {
                out.write(data);
            }
            out.flush();
        }
    }

    private Msg readMsg() throws IOException {
        byte[] hdr = new byte[24];
        in.readFully(hdr);
        ByteBuffer bb = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN);
        int cmd = bb.getInt();
        int arg0 = bb.getInt();
        int arg1 = bb.getInt();
        int len = bb.getInt();
        bb.getInt();
        bb.getInt();
        if (len < 0 || len > MAXDATA) {
            throw new IOException("Invalid ADB payload len=" + len);
        }
        byte[] data = new byte[len];
        if (len > 0) {
            in.readFully(data);
        }
        return new Msg(cmd, arg0, arg1, data);
    }
}
