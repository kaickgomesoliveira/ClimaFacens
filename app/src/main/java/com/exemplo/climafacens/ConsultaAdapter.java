package com.exemplo.climafacens;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

// Adapter de RecyclerView, como na aula 13.
public class ConsultaAdapter extends RecyclerView.Adapter<ConsultaAdapter.ConsultaViewHolder> {

    public interface AoClicar {
        void cliqueCurto(Consulta consulta);
        void cliqueLongo(Consulta consulta);
    }

    private final List<Consulta> consultas;
    private final AoClicar listener;

    public ConsultaAdapter(List<Consulta> consultas, AoClicar listener) {
        this.consultas = consultas;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ConsultaViewHolder onCreateViewHolder(@NonNull ViewGroup pai, int tipo) {
        View view = LayoutInflater.from(pai.getContext())
                .inflate(R.layout.item_consulta, pai, false);
        return new ConsultaViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ConsultaViewHolder holder, int position) {
        Consulta consulta = consultas.get(position);
        String estrela = consulta.isFavorito() ? "★  " : "";

        holder.txtClima.setText(String.format(Locale.getDefault(),
                "%s%.1f °C • %s", estrela, consulta.getTemperatura(), consulta.getCondicao()));

        String data = new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("pt", "BR"))
                .format(consulta.getDataHora());
        holder.txtData.setText(data);
        holder.txtCoordenadas.setText(String.format(Locale.US,
                "Lat: %.5f  |  Lon: %.5f", consulta.getLatitude(), consulta.getLongitude()));
        holder.txtObservacao.setText("Observação: " + consulta.getObservacao());

        holder.itemView.setOnClickListener(v -> listener.cliqueCurto(consulta));
        holder.itemView.setOnLongClickListener(v -> {
            listener.cliqueLongo(consulta);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return consultas.size();
    }

    static class ConsultaViewHolder extends RecyclerView.ViewHolder {
        TextView txtClima, txtData, txtCoordenadas, txtObservacao;

        ConsultaViewHolder(@NonNull View itemView) {
            super(itemView);
            txtClima = itemView.findViewById(R.id.txtItemClima);
            txtData = itemView.findViewById(R.id.txtItemData);
            txtCoordenadas = itemView.findViewById(R.id.txtItemCoordenadas);
            txtObservacao = itemView.findViewById(R.id.txtItemObservacao);
        }
    }
}
