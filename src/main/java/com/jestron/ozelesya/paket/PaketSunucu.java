package com.jestron.ozelesya.paket;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Paketi dagitan kucuk HTTP sunucusu. Diskten hicbir sey okumaz: bellekteki tek zip disinda her istege 404 doner.
 */
public final class PaketSunucu {

    private static final int EN_COK_BAGLANTI = 256;

    private static final class Yayin {
        final String yol;
        final byte[] veri;

        Yayin(String yol, byte[] veri) {
            this.yol = yol;
            this.veri = veri;
        }
    }

    private final HttpServer sunucu;
    private final ThreadPoolExecutor havuz;
    private volatile Yayin yayin;

    public PaketSunucu(String arayuz, int port) throws IOException {
        InetSocketAddress a = arayuz == null || arayuz.isEmpty() || arayuz.equals("0.0.0.0")
                ? new InetSocketAddress(port) : new InetSocketAddress(arayuz, port);
        sunucu = HttpServer.create(a, 32);
        AtomicInteger no = new AtomicInteger();
        havuz = new ThreadPoolExecutor(0, EN_COK_BAGLANTI, 30, TimeUnit.SECONDS, new SynchronousQueue<>(), r -> {
            Thread t = new Thread(r, "OzelEsya-Paket-" + no.incrementAndGet());
            t.setDaemon(true);
            return t;
        }, new ThreadPoolExecutor.AbortPolicy());
        sunucu.setExecutor(havuz);
        sunucu.createContext("/", this::isle);
        // Dinleyici thread'i, baslatan thread'in turunu alir: daemon olsun ki sunucunun kapanmasini asla bekletmesin.
        Thread b = new Thread(sunucu::start, "OzelEsya-Paket-Baslat");
        b.setDaemon(true);
        b.start();
        try {
            b.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public void yayinla(String sha1, byte[] zip) {
        yayin = new Yayin("/" + sha1 + ".zip", zip);
    }

    public int port() {
        return sunucu.getAddress().getPort();
    }

    private void isle(HttpExchange x) throws IOException {
        try {
            Yayin y = yayin;
            String m = x.getRequestMethod();
            boolean bas = m.equals("HEAD");
            if (!bas && !m.equals("GET")) {
                x.sendResponseHeaders(405, -1);
                return;
            }
            if (y == null || !y.yol.equals(x.getRequestURI().getPath())) {
                x.sendResponseHeaders(404, -1);
                return;
            }
            x.getResponseHeaders().set("Content-Type", "application/zip");
            x.getResponseHeaders().set("Cache-Control", "public, max-age=31536000, immutable");
            if (bas) {
                x.getResponseHeaders().set("Content-Length", String.valueOf(y.veri.length));
                x.sendResponseHeaders(200, -1);
                return;
            }
            x.sendResponseHeaders(200, y.veri.length);
            try (OutputStream o = x.getResponseBody()) {
                o.write(y.veri);
            }
        } finally {
            x.close();
        }
    }

    public void kapat() {
        sunucu.stop(0);
        havuz.shutdownNow();
    }
}
