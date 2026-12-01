package com.exemplo.climafacens;

import android.content.Context;
import android.content.DialogInterface;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.text.InputFilter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HistoricoActivity extends AppCompatActivity {

    private final List<Consulta> todas = new ArrayList<>();
    private final List<Consulta> exibidas = new ArrayList<>();
    private ConsultaAdapter adapter;
    private CheckBox chkSomenteFavoritos;
    private TextView txtVazio;
    private CollectionReference consultasRef;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historico);

        chkSomenteFavoritos = findViewById(R.id.chkSomenteFavoritos);
        txtVazio = findViewById(R.id.txtVazio);
        RecyclerView recycler = findViewById(R.id.recyclerConsultas);
        recycler.setLayoutManager(new LinearLayoutManager(this));

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Toast.makeText(this, "Conecte-se ao Firebase primeiro.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        consultasRef = FirebaseFirestore.getInstance()
                .collection("usuarios").document(uid).collection("consultas");

        adapter = new ConsultaAdapter(exibidas, new ConsultaAdapter.AoClicar() {
            @Override
            public void cliqueCurto(Consulta consulta) {
                editarConsulta(consulta);
            }

            @Override
            public void cliqueLongo(Consulta consulta) {
                confirmarExclusao(consulta);
            }
        });
        recycler.setAdapter(adapter);

        chkSomenteFavoritos.setOnCheckedChangeListener((botao, marcado) -> filtrar());
        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());
        carregarConsultas();
    }

    // Aula 13: consulta Firestore + atualizacao do RecyclerView.
    private void carregarConsultas() {
        txtVazio.setText("Carregando consultas...");
        consultasRef.orderBy("dataHora", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(resultado -> {
                    todas.clear();
                    for (QueryDocumentSnapshot documento : resultado) {
                        Consulta consulta = documento.toObject(Consulta.class);
                        consulta.setId(documento.getId());
                        todas.add(consulta);
                    }
                    filtrar();
                })
                .addOnFailureListener(erro ->
                        txtVazio.setText("Falha ao carregar histórico: " + erro.getMessage()));
    }

    private void filtrar() {
        exibidas.clear();
        for (Consulta consulta : todas) {
            if (!chkSomenteFavoritos.isChecked() || consulta.isFavorito()) {
                exibidas.add(consulta);
            }
        }
        adapter.notifyDataSetChanged();
        txtVazio.setText(exibidas.isEmpty() ? "Nenhuma consulta encontrada." : "");
    }

    // Clique curto: visualizar os dados e editar a observacao / favorito.
    private void editarConsulta(Consulta consulta) {
        String data = new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("pt", "BR"))
                .format(consulta.getDataHora());

        String detalhes = String.format(Locale.getDefault(),
                "Data: %s\nTemperatura: %.1f °C\nSensação: %.1f °C"
                        + "\nCondição: %s\nVento: %.1f km/h\nLatitude: %.6f\nLongitude: %.6f",
                data, consulta.getTemperatura(), consulta.getSensacao(),
                consulta.getCondicao(), consulta.getVento(),
                consulta.getLatitude(), consulta.getLongitude());

        LinearLayout formulario = new LinearLayout(this);
        formulario.setOrientation(LinearLayout.VERTICAL);
        int margem = (int) (20 * getResources().getDisplayMetrics().density);
        formulario.setPadding(margem, 6, margem, 0);

        EditText edtObservacao = new EditText(this);
        edtObservacao.setHint("Observação");
        edtObservacao.setText(consulta.getObservacao());
        edtObservacao.setMinLines(2);
        edtObservacao.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});
        formulario.addView(edtObservacao);

        CheckBox chkFavorito = new CheckBox(this);
        chkFavorito.setText("Favorita");
        chkFavorito.setChecked(consulta.isFavorito());
        formulario.addView(chkFavorito);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Consulta salva")
                .setMessage(detalhes)
                .setView(formulario)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar edição", null)
                .create();

        dialog.setOnShowListener(v -> dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setOnClickListener(botao -> {
                    String novaObservacao = edtObservacao.getText().toString().trim();
                    if (novaObservacao.isEmpty()) {
                        edtObservacao.setError("Informe uma observação.");
                        return;
                    }
                    if (!temInternet()) {
                        Toast.makeText(this, "Sem internet para editar.", Toast.LENGTH_LONG).show();
                        return;
                    }

                    dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);
                    consultasRef.document(consulta.getId())
                            .update("observacao", novaObservacao, "favorito", chkFavorito.isChecked())
                            .addOnSuccessListener(nada -> {
                                dialog.dismiss();
                                Toast.makeText(this, "Consulta atualizada!", Toast.LENGTH_SHORT).show();
                                carregarConsultas();
                            })
                            .addOnFailureListener(erro -> {
                                dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(true);
                                Toast.makeText(this, "Erro na edição: " + erro.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            });
                }));
        dialog.show();
    }

    // Clique longo: pede confirmacao antes de excluir definitivamente.
    private void confirmarExclusao(Consulta consulta) {
        new AlertDialog.Builder(this)
                .setTitle("Excluir consulta?")
                .setMessage("A consulta será apagada do Firebase.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir", (dialog, qual) -> {
                    if (!temInternet()) {
                        Toast.makeText(this, "Sem internet para excluir.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    consultasRef.document(consulta.getId())
                            .delete()
                            .addOnSuccessListener(nada -> {
                                Toast.makeText(this, "Consulta excluída.", Toast.LENGTH_SHORT).show();
                                carregarConsultas();
                            })
                            .addOnFailureListener(erro -> Toast.makeText(this,
                                    "Erro ao excluir: " + erro.getMessage(), Toast.LENGTH_LONG).show());
                }).show();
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
}
