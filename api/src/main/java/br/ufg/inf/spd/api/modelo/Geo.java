package br.ufg.inf.spd.api.modelo;

import org.springframework.data.mongodb.core.geo.GeoJsonPoint;

/**
 * Conversão de latitude e longitude para o ponto GeoJSON gravado no MongoDB.
 *
 * <p>O GeoJSON usa a ordem <b>(longitude, latitude)</b>, o contrário do costume. Trocar a ordem
 * não dá erro para pontos do Brasil: Goiânia (-16,68; -49,25) viraria (-49,25; -16,68), um
 * ponto válido no oceano, perto da Antártida. Por isso a conversão fica num lugar só.</p>
 */
final class Geo {

    private Geo() {
    }

    /**
     * Cria o ponto GeoJSON, ou nulo se faltar alguma coordenada.
     *
     * @param latitude  latitude em graus
     * @param longitude longitude em graus
     * @return ponto com x = longitude e y = latitude, ou nulo
     */
    static GeoJsonPoint ponto(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            return null;
        }
        return new GeoJsonPoint(longitude, latitude);
    }
}
