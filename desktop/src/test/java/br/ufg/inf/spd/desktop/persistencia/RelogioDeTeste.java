package br.ufg.inf.spd.desktop.persistencia;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Relógio que só anda quando o teste manda, para conferir datas exatas. */
final class RelogioDeTeste extends Clock {

    private Instant agora;

    RelogioDeTeste(Instant inicio) {
        this.agora = inicio;
    }

    void avancar(Duration intervalo) {
        agora = agora.plus(intervalo);
    }

    @Override
    public Instant instant() {
        return agora;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
