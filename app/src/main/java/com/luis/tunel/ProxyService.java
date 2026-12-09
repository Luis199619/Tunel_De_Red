package com.luis.tunel;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import java.io.DataInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ProxyService extends Service {

    public static final int PORT = 1080;
    public static volatile boolean running = false;

    private ServerSocket server;
    private ExecutorService pool;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification.Builder nb;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel canal = new NotificationChannel(
                    "tunel", "Tunel_De_Red", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE))
                    .createNotificationChannel(canal);
            nb = new Notification.Builder(this, "tunel");
        } else {
            nb = new Notification.Builder(this);
        }
        nb.setContentTitle("Tunel_De_Red activo");
        nb.setContentText("Proxy SOCKS5 en el puerto " + PORT);
        nb.setSmallIcon(android.R.drawable.stat_sys_upload);
        Notification n = nb.build();

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(1, n);
        }

        if (server == null) {
            running = true;
            pool = Executors.newCachedThreadPool();
            pool.execute(new Runnable() {
                @Override
                public void run() {
                    escuchar();
                }
            });
        }
        return START_STICKY;
    }

    private void escuchar() {
        try {
            server = new ServerSocket(PORT, 50, InetAddress.getByName("127.0.0.1"));
            while (running) {
                final Socket cliente = server.accept();
                pool.execute(new Runnable() {
                    @Override
                    public void run() {
                        atender(cliente);
                    }
                });
            }
        } catch (Exception e) {
            // servidor cerrado o puerto ocupado
        }
    }

    private void atender(Socket c) {
        Socket remoto = null;
        try {
            DataInputStream in = new DataInputStream(c.getInputStream());
            OutputStream out = c.getOutputStream();

            int ver = in.readUnsignedByte();
            if (ver != 5) {
                c.close();
                return;
            }
            int nMetodos = in.readUnsignedByte();
            byte[] metodos = new byte[nMetodos];
            in.readFully(metodos);
            out.write(new byte[]{5, 0});
            out.flush();

            in.readUnsignedByte();
            int cmd = in.readUnsignedByte();
            in.readUnsignedByte();
            int tipo = in.readUnsignedByte();

            String host;
            if (tipo == 1) {
                byte[] a = new byte[4];
                in.readFully(a);
                host = InetAddress.getByAddress(a).getHostAddress();
            } else if (tipo == 3) {
                int l = in.readUnsignedByte();
                byte[] d = new byte[l];
                in.readFully(d);
                host = new String(d, "UTF-8");
            } else if (tipo == 4) {
                byte[] a = new byte[16];
                in.readFully(a);
                host = InetAddress.getByAddress(a).getHostAddress();
            } else {
                responder(out, 8);
                c.close();
                return;
            }
            int puerto = in.readUnsignedShort();

            if (cmd != 1) {
                responder(out, 7);
                c.close();
                return;
            }

            remoto = new Socket();
            try {
                remoto.connect(new InetSocketAddress(host, puerto), 15000);
            } catch (Exception e) {
                responder(out, 4);
                c.close();
                remoto.close();
                return;
            }
            responder(out, 0);

            final Socket a = c;
            final Socket b = remoto;
            pool.execute(new Runnable() {
                @Override
                public void run() {
                    pasar(a, b);
                }
            });
            pasar(b, a);
        } catch (Exception e) {
            // conexion cortada
        } finally {
            cerrar(c);
            cerrar(remoto);
        }
    }

    private void responder(OutputStream out, int codigo) throws Exception {
        out.write(new byte[]{5, (byte) codigo, 0, 1, 0, 0, 0, 0, 0, 0});
        out.flush();
    }

    private void pasar(Socket origen, Socket destino) {
        try {
            InputStream in = origen.getInputStream();
            OutputStream out = destino.getOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                out.flush();
            }
        } catch (Exception e) {
            // fin de la conexion
        } finally {
            cerrar(origen);
            cerrar(destino);
        }
    }

    private void cerrar(Socket s) {
        try {
            if (s != null) s.close();
        } catch (Exception e) {
            // nada
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        try {
            if (server != null) server.close();
        } catch (Exception e) {
            // nada
        }
        server = null;
        if (pool != null) pool.shutdownNow();
        super.onDestroy();
    }
}
