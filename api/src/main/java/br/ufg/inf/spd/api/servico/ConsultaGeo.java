package br.ufg.inf.spd.api.servico;

import org.springframework.data.geo.Circle;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.mongodb.core.query.Criteria;

/**
 * Consultas por distância sobre os campos GeoJSON com índice {@code 2dsphere}.
 *
 * <p>Usa {@code $geoWithin} com {@code $centerSphere}: o raio em quilômetros vira radianos
 * pela {@link Metrics#KILOMETERS}. Diferente de {@code $nearSphere}, esse operador pode ser
 * combinado com outros filtros (como o período das observações) e com ordenação.</p>
 */
final class ConsultaGeo {

    /** Raio médio da Terra em km, usado só para ordenar os resultados por distância. */
    private static final double RAIO_TERRA_KM = 6371.0088;

    private ConsultaGeo() {
    }

    /**
     * Critério "dentro do círculo".
     *
     * @param campo     campo GeoJSON com índice 2dsphere
     * @param latitude  latitude do centro, em graus
     * @param longitude longitude do centro, em graus
     * @param raioKm    raio em quilômetros
     * @return o critério
     */
    static Criteria dentroDoRaio(String campo, double latitude, double longitude, double raioKm) {
        // Point é (x, y) = (longitude, latitude), como o GeoJSON
        Circle circulo = new Circle(new Point(longitude, latitude), new Distance(raioKm, Metrics.KILOMETERS));
        return Criteria.where(campo).withinSphere(circulo);
    }

    /**
     * Distância de círculo máximo (fórmula de haversine).
     *
     * @param lat1 latitude do primeiro ponto, em graus
     * @param lon1 longitude do primeiro ponto, em graus
     * @param lat2 latitude do segundo ponto, em graus
     * @param lon2 longitude do segundo ponto, em graus
     * @return distância em quilômetros
     */
    static double distanciaKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * RAIO_TERRA_KM * Math.asin(Math.min(1, Math.sqrt(a)));
    }
}
