package com.exemplo.climafacens;

import com.google.firebase.firestore.Exclude;

// Objeto salvo no Firestore (aula 13). O construtor vazio e necessario para o Firebase.
public class Consulta {
    private String id;
    private long dataHora;
    private double latitude;
    private double longitude;
    private double temperatura;
    private double sensacao;
    private double vento;
    private String condicao;
    private String observacao;
    private boolean favorito;

    public Consulta() {
    }

    @Exclude
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public long getDataHora() {
        return dataHora;
    }

    public void setDataHora(long dataHora) {
        this.dataHora = dataHora;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public double getTemperatura() {
        return temperatura;
    }

    public void setTemperatura(double temperatura) {
        this.temperatura = temperatura;
    }

    public double getSensacao() {
        return sensacao;
    }

    public void setSensacao(double sensacao) {
        this.sensacao = sensacao;
    }

    public double getVento() {
        return vento;
    }

    public void setVento(double vento) {
        this.vento = vento;
    }

    public String getCondicao() {
        return condicao;
    }

    public void setCondicao(String condicao) {
        this.condicao = condicao;
    }

    public String getObservacao() {
        return observacao;
    }

    public void setObservacao(String observacao) {
        this.observacao = observacao;
    }

    public boolean isFavorito() {
        return favorito;
    }

    public void setFavorito(boolean favorito) {
        this.favorito = favorito;
    }
}
