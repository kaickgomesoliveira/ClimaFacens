package com.exemplo.climafacens;

import com.google.gson.annotations.SerializedName;

// Classe correspondente ao JSON da API Open-Meteo (aula 11).
public class ClimaResposta {

    @SerializedName("current")
    private DadosAtuais current;

    public DadosAtuais getCurrent() {
        return current;
    }

    public static class DadosAtuais {
        @SerializedName("temperature_2m")
        private double temperatura;

        @SerializedName("apparent_temperature")
        private double sensacao;

        @SerializedName("weather_code")
        private int codigoTempo;

        @SerializedName("wind_speed_10m")
        private double vento;

        public double getTemperatura() {
            return temperatura;
        }

        public double getSensacao() {
            return sensacao;
        }

        public int getCodigoTempo() {
            return codigoTempo;
        }

        public double getVento() {
            return vento;
        }
    }
}
