package com.exemplo.climafacens;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.gson.Gson;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int PERMISSAO_GPS = 200;

    private TextView txtLatitude, txtLongitude, txtTemperatura,
            txtCondicao, txtSensacao, txtVento, txtStatus;
    private EditText edtObservacao;
    private CheckBox chkFavorito;
    private Button btnLocalizar, btnConsultar, btnSalvar, btnHistorico;

    private FusedLocationProviderClient gps;
    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private Location localizacao;
    private ClimaResposta.DadosAtuais climaAtual;
    private double latitudeConsulta, longitudeConsulta;
    private boolean autenticado = false;
    private boolean autenticando = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        txtLatitude = findViewById(R.id.txtLatitude);
        txtLongitude = findViewById(R.id.txtLongitude);
        txtTemperatura = findViewById(R.id.txtTemperatura);
        txtCondicao = findViewById(R.id.txtCondicao);
        txtSensacao = findViewById(R.id.txtSensacao);
        txtVento = findViewById(R.id.txtVento);
        txtStatus = findViewById(R.id.txtStatus);
        edtObservacao = findViewById(R.id.edtObservacao);
        chkFavorito = findViewById(R.id.chkFavorito);
        btnLocalizar = findViewById(R.id.btnLocalizar);
        btnConsultar = findViewById(R.id.btnConsultar);
        btnSalvar = findViewById(R.id.btnSalvar);
        btnHistorico = findViewById(R.id.btnHistorico);

        gps = LocationServices.getFusedLocationProviderClient(this);
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        btnHistorico.setEnabled(false);
        btnLocalizar.setOnClickListener(v -> pedirPermissaoLocalizacao());
        btnConsultar.setOnClickListener(v -> consultarClima());
        btnSalvar.setOnClickListener(v -> salvarConsulta());
        btnHistorico.setOnClickListener(v ->
                startActivity(new Intent(this, HistoricoActivity.class)));

        entrarNoFirebase();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Permite nova tentativa se a primeira autenticação falhou por falta de internet.
        if (auth != null && !autenticado && !autenticando) {
            entrarNoFirebase();
        }
    }

    private void entrarNoFirebase() {
        if (autenticando || autenticado) return;

        if (auth.getCurrentUser() != null) {
            autenticado = true;
            btnHistorico.setEnabled(true);
            btnSalvar.setEnabled(climaAtual != null);
            return;
        }

        autenticando = true;
        auth.signInAnonymously().addOnCompleteListener(tarefa -> {
            autenticando = false;
            if (tarefa.isSuccessful()) {
                autenticado = true;
                btnHistorico.setEnabled(true);
                btnSalvar.setEnabled(climaAtual != null);
            } else {
                avisar("Falha ao conectar ao Firebase. Verifique a internet e abra o app novamente.");
            }
        });
    }

    // Aula 09: permissao em tempo de execucao e FusedLocationProviderClient.
    private void pedirPermissaoLocalizacao() {
        boolean precisaPermissao = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED;

        if (precisaPermissao) {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, PERMISSAO_GPS);
        } else {
            capturarLocalizacao();
        }
    }

    @Override
    public void onRequestPermissionsResult(int codigo, @NonNull String[] permissoes,
                                           @NonNull int[] resultados) {
        super.onRequestPermissionsResult(codigo, permissoes, resultados);
        if (codigo != PERMISSAO_GPS) return;

        boolean autorizou = false;
        for (int resultado : resultados) {
            if (resultado == PackageManager.PERMISSION_GRANTED) {
                autorizou = true;
            }
        }

        if (autorizou) {
            capturarLocalizacao();
        } else {
            avisar("Localização negada. Autorize o GPS nas configurações do aparelho.");
        }
    }

    private void capturarLocalizacao() {
        boolean precisa = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED;
        if (precisa) {
            avisar("Permissão de localização necessária.");
            return;
        }

        btnLocalizar.setEnabled(false);
        btnConsultar.setEnabled(false);
        btnSalvar.setEnabled(false);
        localizacao = null;
        climaAtual = null;
        txtLatitude.setText("Latitude: --");
        txtLongitude.setText("Longitude: --");
        txtStatus.setText("Obtendo coordenadas do aparelho...");
        limparClima();

        boolean localizacaoPrecisa = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        int prioridade = localizacaoPrecisa
                ? Priority.PRIORITY_HIGH_ACCURACY
                : Priority.PRIORITY_BALANCED_POWER_ACCURACY;

        try {
            // getCurrentLocation busca posicao recente. A aula usa getLastLocation.
            gps.getCurrentLocation(prioridade, new CancellationTokenSource().getToken())
                    .addOnSuccessListener(local -> {
                        if (local != null) {
                            usarLocalizacao(local);
                        } else {
                            ultimaLocalizacaoRecente();
                        }
                    })
                    .addOnFailureListener(erro -> {
                        btnLocalizar.setEnabled(true);
                        avisar("Não foi possível obter GPS: " + erro.getMessage());
                    });
        } catch (SecurityException erro) {
            btnLocalizar.setEnabled(true);
            avisar("Sem permissão para acessar a localização.");
        }
    }

    // Mesma ideia da Aula 09, com limite de 2 minutos para evitar posicao antiga.
    private void ultimaLocalizacaoRecente() {
        try {
            gps.getLastLocation()
                    .addOnSuccessListener(local -> {
                        if (local != null && System.currentTimeMillis() - local.getTime() < 120000L) {
                            usarLocalizacao(local);
                        } else {
                            btnLocalizar.setEnabled(true);
                            avisar("Sem localização recente. Ative a localização e tente novamente.");
                        }
                    })
                    .addOnFailureListener(erro -> {
                        btnLocalizar.setEnabled(true);
                        avisar("Falha ao acessar a localização.");
                    });
        } catch (SecurityException erro) {
            btnLocalizar.setEnabled(true);
            avisar("Permissão de localização não concedida.");
        }
    }

    private void usarLocalizacao(Location local) {
        localizacao = local;
        txtLatitude.setText(String.format(Locale.US, "Latitude: %.6f", local.getLatitude()));
        txtLongitude.setText(String.format(Locale.US, "Longitude: %.6f", local.getLongitude()));
        btnLocalizar.setEnabled(true);
        btnConsultar.setEnabled(true);
        txtStatus.setText("Localização obtida. Agora consulte o clima.");
    }

    // Aula 11: Thread + HttpURLConnection + BufferedReader + Gson + runOnUiThread.
    private void consultarClima() {
        if (localizacao == null) {
            avisar("Obtenha a localização antes de consultar.");
            return;
        }
        if (!temInternet()) {
            avisar("Sem conexão de internet para consultar a API.");
            return;
        }

        final double latitude = localizacao.getLatitude();
        final double longitude = localizacao.getLongitude();
        btnConsultar.setEnabled(false);
        btnLocalizar.setEnabled(false);
        btnSalvar.setEnabled(false);
        climaAtual = null;
        limparClima();
        txtStatus.setText("Consultando API Open-Meteo...");

        new Thread(() -> {
            HttpURLConnection conexao = null;
            try {
                String endereco = String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.6f&longitude=%.6f"
                                + "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m"
                                + "&timezone=auto", latitude, longitude);
                URL url = new URL(endereco);
                conexao = (HttpURLConnection) url.openConnection();
                conexao.setRequestMethod("GET");
                conexao.setConnectTimeout(10000);
                conexao.setReadTimeout(10000);

                if (conexao.getResponseCode() != 200) {
                    throw new Exception("Código HTTP " + conexao.getResponseCode());
                }

                StringBuilder json = new StringBuilder();
                try (BufferedReader leitor = new BufferedReader(new InputStreamReader(
                        conexao.getInputStream(), StandardCharsets.UTF_8))) {
                    String linha;
                    while ((linha = leitor.readLine()) != null) {
                        json.append(linha);
                    }
                }

                Gson gson = new Gson();
                ClimaResposta resposta = gson.fromJson(json.toString(), ClimaResposta.class);
                if (resposta == null || resposta.getCurrent() == null) {
                    throw new Exception("Resposta da API sem dados atuais");
                }

                runOnUiThread(() -> {
                    climaAtual = resposta.getCurrent();
                    latitudeConsulta = latitude;
                    longitudeConsulta = longitude;
                    txtTemperatura.setText(String.format(Locale.getDefault(),
                            "%.1f °C", climaAtual.getTemperatura()));
                    txtSensacao.setText(String.format(Locale.getDefault(),
                            "Sensação térmica: %.1f °C", climaAtual.getSensacao()));
                    txtVento.setText(String.format(Locale.getDefault(),
                            "Vento: %.1f km/h", climaAtual.getVento()));
                    txtCondicao.setText("Condição: " + nomeDoTempo(climaAtual.getCodigoTempo()));
                    txtStatus.setText("Consulta concluída. Escreva uma observação e salve.");
                    btnConsultar.setEnabled(true);
                    btnLocalizar.setEnabled(true);
                    btnSalvar.setEnabled(autenticado);
                });

            } catch (Exception erro) {
                runOnUiThread(() -> {
                    btnConsultar.setEnabled(true);
                    btnLocalizar.setEnabled(true);
                    btnSalvar.setEnabled(false);
                    avisar("Falha na consulta ao clima: " + erro.getMessage());
                });
            } finally {
                if (conexao != null) conexao.disconnect();
            }
        }).start();
    }

    private boolean temInternet() {
        ConnectivityManager gerenciador = (ConnectivityManager)
                getSystemService(Context.CONNECTIVITY_SERVICE);
        if (gerenciador == null) return false;
        Network rede = gerenciador.getActiveNetwork();
        if (rede == null) return false;
        NetworkCapabilities capacidade = gerenciador.getNetworkCapabilities(rede);
        return capacidade != null &&
                capacidade.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    // Aula 13: salvar objeto no Cloud Firestore.
    private void salvarConsulta() {
        if (!autenticado || auth.getCurrentUser() == null) {
            avisar("Ainda não conectado ao Firebase.");
            return;
        }
        if (climaAtual == null) {
            avisar("Consulte o clima antes de salvar.");
            return;
        }
        if (!temInternet()) {
            avisar("Sem internet para salvar no Firebase.");
            return;
        }
        String observacao = edtObservacao.getText().toString().trim();
        if (observacao.isEmpty()) {
            edtObservacao.setError("Informe uma observação.");
            edtObservacao.requestFocus();
            return;
        }

        Consulta consulta = new Consulta();
        consulta.setDataHora(System.currentTimeMillis());
        consulta.setLatitude(latitudeConsulta);
        consulta.setLongitude(longitudeConsulta);
        consulta.setTemperatura(climaAtual.getTemperatura());
        consulta.setSensacao(climaAtual.getSensacao());
        consulta.setVento(climaAtual.getVento());
        consulta.setCondicao(nomeDoTempo(climaAtual.getCodigoTempo()));
        consulta.setObservacao(observacao);
        consulta.setFavorito(chkFavorito.isChecked());

        btnSalvar.setEnabled(false);
        String uid = auth.getCurrentUser().getUid();
        db.collection("usuarios").document(uid).collection("consultas")
                .add(consulta)
                .addOnSuccessListener(documento -> {
                    edtObservacao.setText("");
                    chkFavorito.setChecked(false);
                    btnSalvar.setEnabled(true);
                    txtStatus.setText("Consulta salva no Firestore com sucesso.");
                    Toast.makeText(this, "Consulta salva!", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(erro -> {
                    btnSalvar.setEnabled(true);
                    avisar("Erro ao salvar no Firebase: " + erro.getMessage());
                });
    }

    private String nomeDoTempo(int codigo) {
        if (codigo == 0) return "Céu limpo";
        if (codigo >= 1 && codigo <= 3) return "Nublado / parcialmente nublado";
        if (codigo == 45 || codigo == 48) return "Nevoeiro";
        if (codigo >= 51 && codigo <= 57) return "Garoa";
        if (codigo >= 61 && codigo <= 67) return "Chuva";
        if (codigo >= 71 && codigo <= 77) return "Neve";
        if (codigo >= 80 && codigo <= 82) return "Pancadas de chuva";
        if (codigo == 85 || codigo == 86) return "Pancadas de neve";
        if (codigo >= 95 && codigo <= 99) return "Tempestade";
        return "Condição " + codigo;
    }

    private void limparClima() {
        txtTemperatura.setText("-- °C");
        txtCondicao.setText("Condição do tempo: --");
        txtSensacao.setText("Sensação térmica: --");
        txtVento.setText("Vento: --");
    }

    private void avisar(String mensagem) {
        txtStatus.setText(mensagem);
        Toast.makeText(this, mensagem, Toast.LENGTH_LONG).show();
    }
}
