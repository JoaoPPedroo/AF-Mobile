package com.facens.af;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.util.Log;
import android.widget.*;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.*;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.FirebaseApp;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";

    // Firebase
    private FirebaseFirestore db;
    private CollectionReference viagensRef;

    // UI
    private EditText etTitulo, etDescricao, etData, etCategoria;
    private CheckBox cbFavorito;
    private TextView tvLatitude, tvLongitude, tvTemperatura, tvClima;
    private Button btnSalvar, btnLocalizacao, btnMapa, btnVerLista;

    // GPS
    private FusedLocationProviderClient fusedLocationClient;
    private static final int LOCATION_PERMISSION_CODE = 100;

    private double latitude = 0.0;
    private double longitude = 0.0;

    // Controle de estado
    private boolean climaCarregado = false;
    private String editandoId = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        FirebaseFirestore.getInstance().setFirestoreSettings(
                new FirebaseFirestoreSettings.Builder()
                        .setPersistenceEnabled(false)
                        .build()
        );

        db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), "viagens");
        viagensRef = db.collection("viagens");

        etTitulo      = findViewById(R.id.etTitulo);
        etDescricao   = findViewById(R.id.etDescricao);
        etData        = findViewById(R.id.etData);
        etCategoria   = findViewById(R.id.etCategoria);
        cbFavorito    = findViewById(R.id.cbFavorito);
        tvLatitude    = findViewById(R.id.tvLatitude);
        tvLongitude   = findViewById(R.id.tvLongitude);
        tvTemperatura = findViewById(R.id.tvTemperatura);
        tvClima       = findViewById(R.id.tvClima);
        btnSalvar     = findViewById(R.id.btnSalvar);
        btnLocalizacao= findViewById(R.id.btnLocalizacao);
        btnMapa       = findViewById(R.id.btnMapa);
        btnVerLista   = findViewById(R.id.btnVerLista);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        Intent intent = getIntent();
        if (intent != null && intent.hasExtra("editId")) {
            editandoId = intent.getStringExtra("editId");
            etTitulo.setText(intent.getStringExtra("titulo"));
            etDescricao.setText(intent.getStringExtra("descricao"));
            etData.setText(intent.getStringExtra("data"));
            etCategoria.setText(intent.getStringExtra("categoria"));
            cbFavorito.setChecked(intent.getBooleanExtra("favorito", false));
            latitude  = intent.getDoubleExtra("latitude", 0.0);
            longitude = intent.getDoubleExtra("longitude", 0.0);
            tvLatitude.setText("Latitude: " + latitude);
            tvLongitude.setText("Longitude: " + longitude);
            tvTemperatura.setText(intent.getStringExtra("temperatura"));
            tvClima.setText(intent.getStringExtra("clima"));
            climaCarregado = true;
            btnSalvar.setText("Atualizar Viagem");
        }

        btnLocalizacao.setOnClickListener(v -> obterLocalizacao());
        btnSalvar.setOnClickListener(v -> salvar());
        btnMapa.setOnClickListener(v -> abrirMapa());
        btnVerLista.setOnClickListener(v ->
                startActivity(new Intent(this, ListaViagensActivity.class)));
    }

    private void obterLocalizacao() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_CODE);
            return;
        }

        climaCarregado = false;
        btnLocalizacao.setEnabled(false);
        btnLocalizacao.setText("Obtendo localização...");
        btnSalvar.setEnabled(false);

        LocationRequest locationRequest = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, 5000)
                .setMaxUpdates(1)
                .build();

        fusedLocationClient.requestLocationUpdates(locationRequest,
                new LocationCallback() {
                    @Override
                    public void onLocationResult(@NonNull LocationResult result) {
                        fusedLocationClient.removeLocationUpdates(this);
                        android.location.Location loc = result.getLastLocation();
                        if (loc != null) {
                            latitude  = loc.getLatitude();
                            longitude = loc.getLongitude();
                            runOnUiThread(() -> {
                                tvLatitude.setText("Latitude: " + latitude);
                                tvLongitude.setText("Longitude: " + longitude);
                                btnLocalizacao.setEnabled(true);
                                btnLocalizacao.setText("Obter Localização");
                                buscarClima(latitude, longitude);
                            });
                        } else {
                            runOnUiThread(() -> {
                                Toast.makeText(MainActivity.this,
                                        "Não foi possível obter localização.", Toast.LENGTH_SHORT).show();
                                btnLocalizacao.setEnabled(true);
                                btnLocalizacao.setText("Obter Localização");
                                btnSalvar.setEnabled(true);
                            });
                        }
                    }
                },
                Looper.getMainLooper());
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_CODE
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            obterLocalizacao();
        } else {
            Toast.makeText(this, "Permissão de localização negada.", Toast.LENGTH_SHORT).show();
            btnSalvar.setEnabled(true);
        }
    }

    private void buscarClima(double lat, double lon) {
        tvTemperatura.setText("Temperatura: buscando...");
        tvClima.setText("Clima: buscando...");

        new Thread(() -> {
            try {
                String urlStr = "https://api.open-meteo.com/v1/forecast"
                        + "?latitude=" + lat
                        + "&longitude=" + lon
                        + "&current_weather=true";

                HttpURLConnection conn = (HttpURLConnection)
                        new URL(urlStr).openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);

                BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONObject json    = new JSONObject(sb.toString());
                JSONObject current = json.getJSONObject("current_weather");
                double temp    = current.getDouble("temperature");
                int    wCode   = current.getInt("weathercode");
                String desc    = weatherCodeToDescription(wCode);

                runOnUiThread(() -> {
                    tvTemperatura.setText("Temperatura: " + temp + " °C");
                    tvClima.setText("Clima: " + desc);
                    climaCarregado = true;
                    btnSalvar.setEnabled(true);
                });

            } catch (Exception e) {
                Log.e(TAG, "Erro clima: " + e.getMessage());
                runOnUiThread(() -> {
                    tvTemperatura.setText("Temperatura: indisponível");
                    tvClima.setText("Clima: indisponível");
                    climaCarregado = true;
                    btnSalvar.setEnabled(true);
                    Toast.makeText(this, "Erro ao buscar clima.", Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private String weatherCodeToDescription(int code) {
        if (code == 0)  return "Céu limpo";
        if (code <= 2)  return "Parcialmente nublado";
        if (code == 3)  return "Nublado";
        if (code <= 49) return "Névoa / neblina";
        if (code <= 57) return "Garoa";
        if (code <= 67) return "Chuva";
        if (code <= 77) return "Neve";
        if (code <= 82) return "Pancadas de chuva";
        if (code <= 86) return "Pancadas de neve";
        if (code <= 99) return "Trovoada";
        return "Condição desconhecida";
    }

    private void salvar() {
        String titulo    = etTitulo.getText().toString().trim();
        String descricao = etDescricao.getText().toString().trim();
        String data      = etData.getText().toString().trim();
        String categoria = etCategoria.getText().toString().trim();

        if (titulo.isEmpty()) {
            etTitulo.setError("Informe o título");
            etTitulo.requestFocus();
            return;
        }
        if (data.isEmpty()) {
            etData.setError("Informe a data");
            etData.requestFocus();
            return;
        }
        if (latitude == 0.0 && longitude == 0.0) {
            Toast.makeText(this, "Obtenha a localização antes de salvar.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!climaCarregado) {
            Toast.makeText(this, "Aguarde o clima ser carregado.", Toast.LENGTH_SHORT).show();
            return;
        }

        btnSalvar.setEnabled(false);
        btnSalvar.setText("Salvando...");

        Map<String, Object> mapa = new HashMap<>();
        mapa.put("titulo",      titulo);
        mapa.put("descricao",   descricao);
        mapa.put("data",        data);
        mapa.put("categoria",   categoria);
        mapa.put("latitude",    latitude);
        mapa.put("longitude",   longitude);
        mapa.put("temperatura", tvTemperatura.getText().toString());
        mapa.put("clima",       tvClima.getText().toString());
        mapa.put("favorito",    cbFavorito.isChecked());

        if (editandoId != null) {
            viagensRef.document(editandoId)
                    .update(mapa)
                    .addOnSuccessListener(unused -> {
                        Log.d(TAG, "Documento atualizado: " + editandoId);
                        Toast.makeText(this, "Atualizado!", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Erro ao atualizar: " + e.getMessage());
                        btnSalvar.setEnabled(true);
                        btnSalvar.setText("Atualizar Viagem");
                        Toast.makeText(this, "Erro: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
        } else {
            viagensRef.add(mapa)
                    .addOnSuccessListener(doc -> {
                        Log.d(TAG, "Documento criado: " + doc.getId());
                        Toast.makeText(this, "Salvo!", Toast.LENGTH_SHORT).show();
                        limparCampos();
                        btnSalvar.setEnabled(true);
                        btnSalvar.setText("Salvar Viagem");
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Erro ao salvar: " + e.getMessage());
                        btnSalvar.setEnabled(true);
                        btnSalvar.setText("Salvar Viagem");
                        Toast.makeText(this, "Erro: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
        }
    }

    private void limparCampos() {
        etTitulo.setText("");
        etDescricao.setText("");
        etData.setText("");
        etCategoria.setText("");
        cbFavorito.setChecked(false);
        tvLatitude.setText("Latitude: -");
        tvLongitude.setText("Longitude: -");
        tvTemperatura.setText("Temperatura: -");
        tvClima.setText("Clima: -");
        latitude       = 0.0;
        longitude      = 0.0;
        climaCarregado = false;
    }

    private void abrirMapa() {
        if (latitude != 0.0 && longitude != 0.0) {
            String uri = "geo:" + latitude + "," + longitude
                    + "?q=" + latitude + "," + longitude;
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri)));
        } else {
            Toast.makeText(this, "Obtenha a localização primeiro.", Toast.LENGTH_SHORT).show();
        }
    }
}