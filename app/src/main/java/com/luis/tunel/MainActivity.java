package com.luis.tunel;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView estado;
    private Button boton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }

        LinearLayout capa = new LinearLayout(this);
        capa.setOrientation(LinearLayout.VERTICAL);
        capa.setGravity(Gravity.CENTER);
        capa.setPadding(40, 40, 40, 40);

        TextView titulo = new TextView(this);
        titulo.setText("Tunel_De_Red");
        titulo.setTextSize(28);
        titulo.setGravity(Gravity.CENTER);
        capa.addView(titulo);

        estado = new TextView(this);
        estado.setTextSize(16);
        estado.setGravity(Gravity.CENTER);
        estado.setPadding(0, 40, 0, 40);
        capa.addView(estado);

        boton = new Button(this);
        boton.setTextSize(18);
        boton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                alternar();
            }
        });
        capa.addView(boton);

        TextView ayuda = new TextView(this);
        ayuda.setTextSize(14);
        ayuda.setPadding(0, 40, 0, 0);
        ayuda.setText("En la PC (con el movil conectado por USB):\n"
                + "1) adb forward tcp:1080 tcp:1080\n"
                + "2) Proxy SOCKS5 en 127.0.0.1 puerto 1080");
        capa.addView(ayuda);

        setContentView(capa);
        actualizar();
    }

    @Override
    protected void onResume() {
        super.onResume();
        actualizar();
    }

    private void alternar() {
        Intent i = new Intent(this, ProxyService.class);
        if (ProxyService.running) {
            stopService(i);
            ProxyService.running = false;
        } else {
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(i);
            } else {
                startService(i);
            }
            ProxyService.running = true;
        }
        actualizar();
    }

    private void actualizar() {
        if (ProxyService.running) {
            estado.setText("ACTIVO\nProxy SOCKS5 en el puerto " + ProxyService.PORT);
            estado.setTextColor(Color.rgb(0, 140, 0));
            boton.setText("Detener");
        } else {
            estado.setText("DETENIDO");
            estado.setTextColor(Color.rgb(180, 0, 0));
            boton.setText("Iniciar");
        }
    }
}
